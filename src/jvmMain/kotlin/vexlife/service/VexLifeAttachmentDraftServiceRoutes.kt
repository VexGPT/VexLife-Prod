package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.runBlocking
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactReader
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.attachment.VexLifeAttachmentDraftFamily
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.model.VexLifeVisualInputQualification
import vexlife.text.VexLifeText

/**
 * Local HTTP adapter for the unsent Composer attachment draft.
 *
 * The draft Family owns pre-Send meaning; the draft Runtime owns ephemeral staged-item state; Local
 * Artifact custody/conversion remains separate; canonical Conversation request-resource binding
 * remains in Send after the draft is leased.
 *
 * Permanent:
 *
 * STAGED != SENT
 * SENT != READ
 * READY DRAFT ITEM != REQUEST RESOURCE BINDING
 * REMOVE FROM DRAFT != DELETE ORIGINAL ARTIFACT
 */
internal class VexLifeAttachmentDraftServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val attachmentDraft: VexLifeAttachmentDraftRuntime,
    private val localArtifactStore: VexLifeLocalArtifactStore,
    private val draftMutableNow: () -> Boolean,
    private val currentVisualInputEvidence:
        () -> VexLifeVisualInputQualification.QualifiedRuntimeEvidence?,
) {
    private fun attachmentDraftProjection(
        state: VexLifeAttachmentDraftFamily.State =
            attachmentDraft.state(),
    ): VexLifeProdServiceContract.AttachmentDraftProjection {
        return VexLifeProdServiceContract.AttachmentDraftProjection(
            schemaVersion =
                VexLifeProdServiceContract.AttachmentDraftProjectionSchema,
            state = state.stateRef,
            display =
                VexLifeAttachmentDraftFamily.displayStateFor(
                    state,
                ),
            items = state.items,
            effectsPerformed = false,
        )
    }

    fun handleAttachmentDraftEvents(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        exchange.responseHeaders.set(
            "content-type",
            "text/event-stream; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.responseHeaders.set(
            "x-accel-buffering",
            "no",
        )
        exchange.sendResponseHeaders(
            200,
            0,
        )

        try {
            runBlocking {
                attachmentDraft.states.collect {
                    state ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            attachmentDraftProjection(
                                state,
                            ),
                        )
                    exchange.responseBody.write(
                        (
                            "data: " +
                                payload +
                                "\n\n"
                        )
                            .toByteArray(
                                StandardCharsets.UTF_8,
                            ),
                    )
                    exchange.responseBody.flush()
                }
            }
        } catch (
            interrupted: InterruptedException,
        ) {
            Thread.currentThread().interrupt()
        } catch (
            _: Throwable,
        ) {
            // A disconnected browser ends only this presentation subscription. Draft truth remains
            // with the existing runtime and the next subscriber receives its current projection.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    fun handleAttachmentDraft(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = attachmentDraftProjection(),
        )
    }

    fun handleAttachmentControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.AttachmentControlRequest>(
                exchange,
            )
        val control =
            requireNotNull(
                VexLifeAttachmentDraftFamily.controlForRef(
                    controlRef = request.controlRef,
                    draftRef = request.draftRef,
                ),
            )
        val effect =
            if (
                draftMutableNow()
            ) {
                VexLifeAttachmentDraftFamily.resolve(
                    currentState = attachmentDraft.state(),
                    control = control,
                )
                    ?.effect
            } else {
                null
            }

        val realized =
            when (
                effect
            ) {
                is VexLifeAttachmentDraftFamily.Effect.CancelStage ->
                    attachmentDraft.cancelStage(
                        effect.draftRef,
                    )

                is VexLifeAttachmentDraftFamily.Effect.RemoveFromDraft ->
                    attachmentDraft.remove(
                        effect.draftRef,
                    )

                VexLifeAttachmentDraftFamily.Effect.RequestFiles,
                null,
                ->
                    false
            }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.AttachmentControlResponse(
                    schemaVersion =
                        VexLifeProdServiceContract.AttachmentControlResponseSchema,
                    controlRef = request.controlRef,
                    draftRef = request.draftRef,
                    outcome =
                        if (
                            realized
                        ) {
                            VexLifeProdServiceContract.AttachmentControlOutcome.REALIZED
                        } else {
                            VexLifeProdServiceContract.AttachmentControlOutcome.NOT_LAWFUL_NOW
                        },
                    draft = attachmentDraftProjection(),
                    effectsPerformed = realized,
                ),
        )
    }

    fun handleAttachmentStage(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireContentType(
            exchange = exchange,
            expected = "application/octet-stream",
        )

        if (
            !draftMutableNow()
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "ATTACHMENT_DRAFT_NOT_EDITABLE_NOW",
                message = "Files can be changed only while the canonical Conversation Composer is ready.",
            )
            return
        }

        val draftRef =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.AttachmentDraftRefHeader,
                )
                ?.trim()
                .orEmpty()
        VexLifeProdServiceContract.requirePortableRef(
            draftRef,
            "draftRef",
        )

        val rawName =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.AttachmentNameHeader,
                )
                ?.let {
                    URLDecoder.decode(
                        it,
                        StandardCharsets.UTF_8,
                    )
                }
                .orEmpty()
        val contentLength =
            exchange.requestHeaders
                .getFirst(
                    "content-length",
                )
                ?.toLongOrNull()
                ?.takeIf {
                    it >
                        0
                }

        if (
            contentLength !=
                null &&
            contentLength >
                VexLifeLocalArtifact.MaximumOriginalBytes
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 413,
                code = "ATTACHMENT_TOO_LARGE",
                message =
                    "This file is larger than the current " +
                        (
                            VexLifeLocalArtifact.MaximumOriginalBytes /
                                (1024 * 1024)
                        ) +
                        " MB Local Artifacts bound.",
            )
            return
        }

        val admission =
            attachmentDraft.beginStage(
                draftRef = draftRef,
                rawName = rawName,
                totalBytesOrNull = contentLength,
            )
                ?: run {
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 409,
                        code = "ATTACHMENT_DRAFT_NOT_EDITABLE_NOW",
                        message = "Files cannot change while this draft is being sent or while its file limit is reached.",
                    )
                    return
                }
        val output =
            ByteArrayOutputStream()
        val buffer =
            ByteArray(
                64 * 1024,
            )
        var total =
            0L

        try {
            while (
                true
            ) {
                if (
                    attachmentDraft.cancellationRequested(
                        draftRef,
                    )
                ) {
                    attachmentDraft.cancelled(
                        draftRef,
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            VexLifeProdServiceContract.AttachmentStageResponse(
                                schemaVersion =
                                    VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                draftRef = draftRef,
                                outcome =
                                    VexLifeProdServiceContract.AttachmentStageOutcome.CANCELLED,
                                message =
                                    VexLifeText(
                                        "workspace.status.attachment-staging-cancelled",
                                    ),
                                draft = attachmentDraftProjection(),
                            ),
                    )
                    return
                }

                val read =
                    exchange.requestBody.read(
                        buffer,
                    )
                if (
                    read <
                    0
                ) {
                    break
                }

                total +=
                    read
                if (
                    total >
                    VexLifeLocalArtifact.MaximumOriginalBytes
                ) {
                    attachmentDraft.held(
                        draftRef = draftRef,
                        artifactRefOrNull = null,
                        reasonKey = "workspace.status.attachment-refused",
                        completedBytes =
                            VexLifeLocalArtifact.MaximumOriginalBytes.toLong(),
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            VexLifeProdServiceContract.AttachmentStageResponse(
                                schemaVersion =
                                    VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                draftRef = draftRef,
                                outcome =
                                    VexLifeProdServiceContract.AttachmentStageOutcome.HELD,
                                message =
                                    VexLifeText.text(
                                        "workspace.status.attachment-too-large",
                                        "name" to admission.displayName,
                                        "maximum" to
                                            (
                                                VexLifeLocalArtifact.MaximumOriginalBytes /
                                                    (1024 * 1024)
                                            ).toString(),
                                    ),
                                draft = attachmentDraftProjection(),
                            ),
                    )
                    return
                }

                output.write(
                    buffer,
                    0,
                    read,
                )
                attachmentDraft.progress(
                    draftRef = draftRef,
                    completedBytes = total,
                )
            }

            if (
                attachmentDraft.cancellationRequested(
                    draftRef,
                )
            ) {
                attachmentDraft.cancelled(
                    draftRef,
                )
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value =
                        VexLifeProdServiceContract.AttachmentStageResponse(
                            schemaVersion =
                                VexLifeProdServiceContract.AttachmentStageResponseSchema,
                            draftRef = draftRef,
                            outcome =
                                VexLifeProdServiceContract.AttachmentStageOutcome.CANCELLED,
                            message =
                                    VexLifeText(
                                        "workspace.status.attachment-staging-cancelled",
                                    ),
                            draft = attachmentDraftProjection(),
                        ),
                )
                return
            }

            val bytes =
                output.toByteArray()
            when (
                val staged =
                    VexLifeLocalArtifactReader.stage(
                        store = localArtifactStore,
                        rawName = admission.displayName,
                        bytes = bytes,
                    )
            ) {
                is VexLifeLocalArtifactReader.Result.Ready -> {
                    attachmentDraft.ready(
                        draftRef = draftRef,
                        artifactRef = staged.original.artifactRef,
                        projectionRef = staged.projection.projectionRef,
                        completedBytes = bytes.size.toLong(),
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            VexLifeProdServiceContract.AttachmentStageResponse(
                                schemaVersion =
                                    VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                draftRef = draftRef,
                                outcome =
                                    VexLifeProdServiceContract.AttachmentStageOutcome.READY,
                                draft = attachmentDraftProjection(),
                            ),
                    )
                }

                is VexLifeLocalArtifactReader.Result.ImageAdapted -> {
                    if (
                        currentVisualInputEvidence() !=
                        null
                    ) {
                        attachmentDraft.ready(
                            draftRef = draftRef,
                            artifactRef = staged.original.artifactRef,
                            projectionRef = staged.projection.projectionRef,
                            completedBytes = bytes.size.toLong(),
                        )
                        httpBoundary.respondJson(
                            exchange = exchange,
                            status = 200,
                            value =
                                VexLifeProdServiceContract.AttachmentStageResponse(
                                    schemaVersion =
                                        VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                    draftRef = draftRef,
                                    outcome =
                                        VexLifeProdServiceContract.AttachmentStageOutcome.READY,
                                    draft = attachmentDraftProjection(),
                                ),
                        )
                    } else {
                        attachmentDraft.held(
                            draftRef = draftRef,
                            artifactRefOrNull = staged.original.artifactRef,
                            reasonKey = staged.reasonKey,
                            completedBytes = bytes.size.toLong(),
                        )
                        httpBoundary.respondJson(
                            exchange = exchange,
                            status = 200,
                            value =
                                VexLifeProdServiceContract.AttachmentStageResponse(
                                    schemaVersion =
                                        VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                    draftRef = draftRef,
                                    outcome =
                                        VexLifeProdServiceContract.AttachmentStageOutcome.HELD,
                                    message = staged.message,
                                    draft = attachmentDraftProjection(),
                                ),
                        )
                    }
                }

                is VexLifeLocalArtifactReader.Result.Held -> {
                    attachmentDraft.held(
                        draftRef = draftRef,
                        artifactRefOrNull = staged.artifactRefOrNull,
                        reasonKey = staged.reasonKey,
                        completedBytes = bytes.size.toLong(),
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            VexLifeProdServiceContract.AttachmentStageResponse(
                                schemaVersion =
                                    VexLifeProdServiceContract.AttachmentStageResponseSchema,
                                draftRef = draftRef,
                                outcome =
                                    VexLifeProdServiceContract.AttachmentStageOutcome.HELD,
                                message = staged.message,
                                draft = attachmentDraftProjection(),
                            ),
                    )
                }
            }
        } catch (
            error: Throwable,
        ) {
            attachmentDraft.cancelled(
                draftRef,
            )
            throw error
        }
    }


}

// [VXG RealForever]
