package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.companion.DirectCompanionTurn
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.companion.DirectPromptContext
import vexlife.context.VexLifeContextProfile
import vexlife.context.VexLifeContextProfileStore
import vexlife.continuity.VexLifePrivateConversation
import vexlife.continuity.VexLifePrivateModeFamily
import vexlife.conversation.DirectConversationAttemptIndex
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationExecutionGate
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.model.VexLifeInferenceSessionAdmission
import vexlife.model.VexLifeModels
import vexlife.model.VexLifeVisualInputQualification
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.local.VexLifeProdRuntimeSession
import vexlife.service.VexLifeProdLocalService.PartnerTurnExecutor
import vexlife.service.VexLifeProdLocalService.StreamingPartnerTurnExecutor
import vexlife.service.VexLifeProdLocalService.StreamingTurnExecutor
import vexlife.service.VexLifeProdLocalService.TurnExecutor

/**
 * Local HTTP realization of the existing Conversation Turn / Send relationship.
 *
 * Semantic State remains with VexLifeConversationTurnFamily. Active custody remains with the shared
 * Conversation execution gate + VexLifeConversationTurnServiceHost. Conversation/Context persistence,
 * Memory, Models, Partner currentness, attachment custody and provider execution keep their existing
 * owners. This adapter owns only service admission/orchestration and streaming presentation carriage.
 */
@DirectPersonalCompanionExperienceRef(
    DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
    DirectPersonalCompanionExperienceEdge.STOPPED_SEND_NEW_MESSAGE,
    DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED,
    DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
    DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_ARRIVES_AFTER_COMPLETION,
    DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS,
    DirectPersonalCompanionExperienceEdge.COMPLETION_WINS_AFTER_STOP,
    DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    DirectPersonalCompanionExperienceEdge.DRAINING_STALLS,
    DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN,
)
internal class VexLifeConversationTurnServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val productHome: Path,
    private val startupSetup: VexLifeProdRuntimeSession.Foundation,
    private val executor: ExecutorService,
    private val turnExecutor: TurnExecutor,
    private val streamingTurnExecutor: StreamingTurnExecutor?,
    private val partnerTurnExecutor: PartnerTurnExecutor?,
    private val streamingPartnerTurnExecutor: StreamingPartnerTurnExecutor?,
    private val models: VexLifeModels,
    private val partnerInference: VexLifeProdPartnerInference?,
    private val currentQualifiedRuntimeEvidence:
        () -> HereticModelConfiguration.QualifiedRuntimeEvidence,
    private val privateConversation: VexLifePrivateConversation,
    private val conversationExecutionGate: VexLifeConversationExecutionGate,
    private val conversationServiceHost: VexLifeConversationServiceHost,
    private val attachmentDraft: VexLifeAttachmentDraftRuntime,
    private val localArtifactStore: VexLifeLocalArtifactStore,
    private val currentVisualInputEvidenceOrNull:
        () -> VexLifeVisualInputQualification.QualifiedRuntimeEvidence?,
    private val conversationAttemptIndex: DirectConversationAttemptIndex?,
    private val conversationAttemptIndexForThread:
        ((String) -> DirectConversationAttemptIndex)?,
    private val contextProfiles: VexLifeContextProfileStore,
    private val productFoundationIdentity:
        () -> VexLifeContextProfile.ProductFoundationIdentity,
    private val personContext: () -> DirectPromptContext.PersonContext,
    private val conversationTurnResponseProjection:
        VexLifeConversationTurnResponseProjection,
) {
    private class PartnerServingNotCurrent(
        val reason: VexLifeInferenceSessionAdmission.HoldReason,
    ) : IllegalStateException(
            "Partner serving admission is not current: " +
                reason.name,
        )

    private fun conversationTurnState():
        VexLifeConversationTurnFamily.State =
        conversationServiceHost.turnHost.state()

    private fun conversationTurnProjection():
        VexLifeProdServiceContract.ConversationTurnProjection =
        conversationServiceHost.turnHost.projection()

    private fun currentPartnerTextTurnOrNull(): DirectCompanionTurn.PartnerTextTurn? {
        val serving =
            models.partnerServing()
                ?: return null
        val composition =
            requireNotNull(
                partnerInference,
            ) {
                "Partner serving truth requires one current Partner service realization"
            }
        val snapshot =
            composition.observe(
                local = models.projection(),
                stagedTarget = models.stagedInferenceTarget(),
                partnerServing = serving,
                localRuntimeEvidence =
                    runCatching {
                        currentQualifiedRuntimeEvidence()
                    }
                        .getOrNull(),
            )

        if (
            snapshot.admission.standing !=
            VexLifeInferenceSessionAdmission.Standing.QUALIFIED
        ) {
            throw PartnerServingNotCurrent(
                requireNotNull(
                    snapshot.admission.holdReason,
                ),
            )
        }
        require(
            snapshot.admission.qualified
                ?.coordinate ==
                serving.coordinate,
        ) {
            "Partner serving admission does not bind Models-owned serving truth"
        }

        return composition.partnerTextTurn(
            snapshot,
        )
    }


    fun handleConversationTurn(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = conversationTurnProjection(),
        )
    }

    fun handleConversationTurnEvents(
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
                conversationServiceHost.turnHost.observations.collect {
                    observation ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            conversationServiceHost.turnHost.projection(
                                observation,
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
            // A disconnected browser ends only this presentation subscription. Turn truth remains
            // in StateFlow and the next subscriber immediately receives the current value.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }


    fun handleConversationCancel(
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
            httpBoundary.jsonCodec.decodeFromString<VexLifeProdServiceContract.ConversationCancelRequest>(
                httpBoundary.requestText(
                    exchange,
                ),
            )
        val attempt =
            VexLifeConversationTurnFamily.Attempt(
                request.attemptRef,
            )
        val realized =
            conversationServiceHost.turnHost.requestCancel(
                attempt,
            )

        val projection =
            conversationTurnProjection()
        val outcome =
            if (
                realized
            ) {
                VexLifeProdServiceContract.ConversationControlOutcome.REALIZED
            } else {
                VexLifeProdServiceContract.ConversationControlOutcome.NOT_LAWFUL_NOW
            }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ConversationCancelResponse(
                    schemaVersion =
                        VexLifeProdServiceContract.ConversationCancelResponseSchema,
                    controlRef =
                        VexLifeConversationTurnFamily.ControlStop,
                    attemptRef = attempt.ref,
                    outcome = outcome,
                    turn = projection,
                    effectsPerformed = realized,
                ),
        )
    }


    private fun requestUsesStaticImage(
        attachments: List<VexLifeLocalArtifact.RequestAttachment>,
    ): Boolean =
        attachments.any {
            attachment ->
            when (
                requireNotNull(
                    localArtifactStore.requestProjection(
                        artifactRef = attachment.artifactRef,
                        projectionRef = attachment.projectionRef,
                    ),
                ) {
                    "READY request resource projection is not in exact Product custody"
                }
            ) {
                is VexLifeLocalArtifact.StaticImageProjection ->
                    true

                is VexLifeLocalArtifact.DerivedProjection ->
                    false
            }
        }


    private fun durableRequestAttachments(
        idempotencyKey: String,
        conversationAddress: VexLifeConversationSelection.Address,
    ): List<VexLifeLocalArtifact.RequestAttachment>? {
        val requestMessageRef =
            DirectCompanionTurn.requestMessageRefFor(
                idempotencyKey = idempotencyKey,
                address = conversationAddress,
            )
        val matchingIndex =
            conversationAttemptIndexForThread
                ?.invoke(
                    conversationAddress.threadRef,
                )
                ?: conversationAttemptIndex
                    ?.takeIf {
                        it.threadRef ==
                            conversationAddress.threadRef
                    }
        val conversation =
            matchingIndex
                ?.let {
                    index ->
                    DirectConversationStore(
                        productHome = productHome,
                        attemptIndex = index,
                        threadRef =
                            conversationAddress.threadRef,
                        channelRef =
                            conversationAddress.channelRef,
                    )
                }
                ?: DirectConversationStore(
                    productHome = productHome,
                    threadRef =
                        conversationAddress.threadRef,
                    channelRef =
                        conversationAddress.channelRef,
                )
        val request =
            conversation
                .requestEventForMessageRef(
                    requestMessageRef,
                )
                .requestEvent
                ?: return null

        return localArtifactStore
            .bindingFor(
                request.eventHash,
            )
            ?.attachments
            .orEmpty()
    }


    fun handleSend(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        if (
            models.switchInProgress()
        ) {
            httpBoundary.respondError(
                exchange,
                409,
                "MODEL_SWITCH_IN_PROGRESS",
                "Vex is switching local models; this message was not sent.",
            )
            return
        }
        if (
            models.switchHeld()
        ) {
            httpBoundary.respondError(
                exchange,
                409,
                "MODEL_SWITCH_HELD",
                "The last model switch did not complete. Retry the chosen model or choose the currently serving model.",
            )
            return
        }
        // A message written while Private mode is on must never reach canonical Conversation.
        if (privateConversation.state() is VexLifePrivateModeFamily.Private) {
            httpBoundary.respondError(exchange, 409, "PRIVATE_MODE_ON", "Private mode is on; this message was not kept.")
            return
        }
        httpBoundary.requireJson(
            exchange,
        )

        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.SendRequest>(exchange)

        val executionLease =
            conversationExecutionGate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.SEND,
                executionRef =
                    request.idempotencyKey,
            )
                ?: run {
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 409,
                        code = "CONVERSATION_SEND_NOT_LAWFUL_NOW",
                        message = "Another Conversation effect is already active.",
                    )
                    return
                }

        try {
        val conversationAddress =
            when (
                val navigation =
                    conversationServiceHost.observeNavigation()
            ) {
                is VexLifeConversationNavigationFamily.Current ->
                    navigation.address.selection()

                is VexLifeConversationNavigationFamily.Held -> {
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 409,
                        code =
                            "CONVERSATION_SELECTION_HELD",
                        message =
                            "The selected conversation is not currently available (" +
                                navigation.reason +
                                "). Select an available conversation before sending.",
                    )
                    return
                }
            }

        val partnerConnectionLease =
            if (
                models.partnerServing() !=
                null
            ) {
                requireNotNull(
                    partnerInference,
                ) {
                    "Partner serving requires one current Partner service realization"
                }
                    .currentConnectionLease()
            } else {
                null
            }

        try {
        val partnerTextTurn =
            try {
                currentPartnerTextTurnOrNull()
            } catch (
                held: PartnerServingNotCurrent,
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "PARTNER_SERVING_NOT_CURRENT",
                    message =
                        "The selected Partner model is no longer qualified for this Send (" +
                            held.reason.name +
                            "). Select or use a current model before sending.",
                )
                return
            }

        val draftLeaseAttachments =
            attachmentDraft.beginSend()
        if (
            draftLeaseAttachments ==
                null
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "ATTACHMENT_DRAFT_NOT_READY",
                message = "Finish or remove each selected file before sending.",
            )
            return
        }

        val durableAttachments =
            durableRequestAttachments(
                idempotencyKey =
                    request.idempotencyKey,
                conversationAddress =
                    conversationAddress,
            )
        val requestAttachments =
            if (
                durableAttachments !=
                    null &&
                draftLeaseAttachments.isEmpty()
            ) {
                durableAttachments
            } else {
                draftLeaseAttachments
            }

        if (
            durableAttachments ==
                null &&
                partnerTextTurn !=
                    null &&
                requestAttachments.isNotEmpty()
        ) {
            attachmentDraft.releaseSend(
                draftLeaseAttachments,
            )
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "PARTNER_TEXT_ATTACHMENTS_NOT_ADMITTED",
                message =
                    "The current Partner text stage does not accept selected Local Artifacts. The draft was preserved.",
            )
            return
        }

        if (
            durableAttachments ==
                null &&
                requestUsesStaticImage(
                    requestAttachments,
                ) &&
                currentVisualInputEvidenceOrNull() ==
                null
        ) {
            attachmentDraft.releaseSend(
                draftLeaseAttachments,
            )
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "ATTACHMENT_VISUAL_INPUT_NOT_CURRENT",
                message =
                    "Image interpretation is not currently available for the selected local model/runtime. The draft was preserved.",
            )
            return
        }

        val intent =
            sendIntent(
                request = request,
                requestAttachments = requestAttachments,
                conversationAddress =
                    conversationAddress,
            )
        val streaming =
            if (
                partnerTextTurn ==
                null
            ) {
                streamingTurnExecutor
            } else {
                val partnerExecutor =
                    requireNotNull(
                        streamingPartnerTurnExecutor,
                    ) {
                        "Partner serving requires one streaming Partner turn executor"
                    }
                StreamingTurnExecutor {
                    setup,
                    currentIntent,
                    observer,
                    cancellation,
                    ->
                    partnerExecutor.perform(
                        setup = setup,
                        intent = currentIntent,
                        partnerTextTurn = partnerTextTurn,
                        progressObserver = observer,
                        cancellation = cancellation,
                    )
                }
            }
        if (
            acceptsEventStream(
                exchange,
            ) &&
                streaming !=
                null
        ) {
            val attempt =
                VexLifeConversationTurnFamily.Attempt(
                    request.idempotencyKey,
                )
            val begin =
                VexLifeConversationTurnFamily.resolve(
                    currentState =
                        conversationTurnState(),
                    control =
                        VexLifeConversationTurnFamily.Send(
                            attempt,
                        ),
                )
                    ?.effect as?
                    VexLifeConversationTurnFamily.BeginTurn

            if (
                begin ==
                    null
            ) {
                attachmentDraft.releaseSend(
                    draftLeaseAttachments,
                )
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_SEND_NOT_LAWFUL_NOW",
                    message = "A new Conversation Send is not lawful in the current turn state.",
                )
                return
            }

            handleStreamingSend(
                exchange = exchange,
                intent = intent,
                draftLeaseAttachments = draftLeaseAttachments,
                begin = begin,
                localTurn =
                    partnerTextTurn ==
                    null,
                executor = streaming,
                executionLease = executionLease,
            )
            return
        }

        var draftCompleted =
            false
        try {
            // FirstLocalStart belongs to the first canonical Local Send, not merely the first
            // Conversation Send. A Partner turn must leave this one-way Local presentation fact
            // available for the first later Local turn.
            if (
                partnerTextTurn ==
                null
            ) {
                conversationServiceHost.turnHost.consumeInitialLocalStartPresentation()
            }
            val result =
                if (
                    partnerTextTurn ==
                    null
                ) {
                    turnExecutor.perform(
                        startupSetup,
                        intent,
                    )
                } else {
                    requireNotNull(
                        partnerTurnExecutor,
                    ) {
                        "Partner serving requires one Partner turn executor"
                    }
                        .perform(
                            setup = startupSetup,
                            intent = intent,
                            partnerTextTurn = partnerTextTurn,
                        )
                }
            check(
                attachmentDraft.completeSend(
                    draftLeaseAttachments,
                ),
            ) {
                "completed canonical Send did not own the exact attachment draft lease"
            }
            draftCompleted =
                true
            conversationServiceHost.publishConversationChange()

            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    sendResponse(
                        result,
                    ),
            )
        } finally {
            if (
                !draftCompleted
            ) {
                attachmentDraft.releaseSend(
                    draftLeaseAttachments,
                )
            }
        }
        } finally {
            partnerConnectionLease
                ?.close()
        }
        } finally {
            executionLease.close()
        }
    }

    private fun sendIntent(
        request: VexLifeProdServiceContract.SendRequest,
        requestAttachments: List<VexLifeLocalArtifact.RequestAttachment>,
        conversationAddress: VexLifeConversationSelection.Address,
    ): DirectCompanionTurn.Intent =
        DirectCompanionTurn.Intent(
            idempotencyKey = request.idempotencyKey,
            content = request.content,
            requestAttachments = requestAttachments,
            personContext = personContext(),
            contextProfile =
                contextProfiles.readActive(
                    productFoundationIdentity(),
                ),
            conversationAddress =
                conversationAddress,
            browserContext =
                request.browserContext
                    ?.let {
                        DirectPromptContext.BrowserContext(
                            pageUrl = it.pageUrl,
                            title = it.title,
                            text = it.text,
                            capture = it.capture,
                        )
                    },
        )

    private fun sendResponse(
        result: DirectCompanionTurn.Result,
    ): VexLifeProdServiceContract.SendResponse =
        conversationTurnResponseProjection.project(
            result,
        )

    private fun acceptsEventStream(
        exchange: HttpExchange,
    ): Boolean =
        exchange.requestHeaders[
            "accept"
        ]
            ?.any {
                it
                    .split(
                        ",",
                    )
                    .any {
                        value ->
                        value
                            .substringBefore(
                                ";",
                            )
                            .trim()
                            .equals(
                                "text/event-stream",
                                ignoreCase = true,
                            )
                    }
            } ==
            true


    private fun handleStreamingSend(
        exchange: HttpExchange,
        intent: DirectCompanionTurn.Intent,
        draftLeaseAttachments: List<VexLifeLocalArtifact.RequestAttachment>,
        begin: VexLifeConversationTurnFamily.BeginTurn,
        localTurn: Boolean,
        executor: StreamingTurnExecutor,
        executionLease: VexLifeConversationExecutionGate.Lease,
    ) {
        require(
            intent.idempotencyKey ==
                begin.attempt.ref,
        ) {
            "Conversation Send realization must preserve the Family attempt identity"
        }

        val streamingSession =
            conversationServiceHost.turnHost.beginStreamingSession(
                attempt = begin.attempt,
                localTurn = localTurn,
            )
                ?: run {
                    attachmentDraft.releaseSend(
                        draftLeaseAttachments,
                    )
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 409,
                        code = "CONVERSATION_SEND_NOT_LAWFUL_NOW",
                        message = "Another Conversation turn is already active.",
                    )
                    return
                }

        val cancellation =
            streamingSession.cancellation
        var draftCompleted =
            false

        fun retireActiveTurn() {
            streamingSession.retire()
            // Execution custody ends with the canonical turn, not with browser presentation
            // carriage. The terminal SSE may still be draining after ConversationTurn is READY.
            // Release this exact Send lease at the same boundary so exact-idempotency recovery (or
            // a later lawful Send) cannot be blocked by an abandoned presentation socket.
            executionLease.close()
        }

        try {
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

        // The browser is an observer of canonical turn progress, not part of provider execution
        // custody. DirectCompanionConnection consumes the provider stream synchronously, so writing
        // to the browser from its progress callback would let a slow/stalled browser socket
        // backpressure model-stream ingestion. Keep one bounded presentation queue and one separate
        // socket writer instead. Live deltas may be lost under presentation pressure; canonical
        // execution, durable Conversation truth, and the terminal result may not be stalled by it.
        val projectionQueue =
            LinkedBlockingQueue<VexLifeProdServiceContract.SendStreamEvent>(
                16_384,
            )
        val projectionOpen =
            AtomicBoolean(
                true,
            )
        val producerDone =
            AtomicBoolean(
                false,
            )

        fun write(
            event: VexLifeProdServiceContract.SendStreamEvent,
        ) {
            val payload =
                httpBoundary.jsonCodec.encodeToString(
                    event,
                )
            val bytes =
                (
                    "data: " +
                        payload +
                        "\n\n"
                )
                    .toByteArray(
                        StandardCharsets.UTF_8,
                    )
            exchange.responseBody.write(
                bytes,
            )
            exchange.responseBody.flush()
        }

        fun offerProgress(
            event: VexLifeProdServiceContract.SendStreamEvent,
        ) {
            if (
                projectionOpen.get()
            ) {
                // Progress is ephemeral presentation. Queue saturation must never become provider
                // backpressure; the final canonical response remains recoverable through the Send
                // idempotency contract.
                projectionQueue.offer(
                    event,
                )
            }
        }

        fun offerTerminal(
            event: VexLifeProdServiceContract.SendStreamEvent,
        ) {
            if (
                !projectionOpen.get()
            ) {
                return
            }

            // If an abandoned/slow browser filled the bounded queue, prefer the terminal projection
            // over old live deltas. This affects only what that browser observed, never turn truth.
            while (
                !projectionQueue.offer(
                    event,
                )
            ) {
                projectionQueue.poll()
            }
        }

        val writer =
            this.executor.submit {
                try {
                    while (
                        true
                    ) {
                        val event =
                            projectionQueue.poll(
                                50,
                                TimeUnit.MILLISECONDS,
                            )
                        if (
                            event !=
                                null
                        ) {
                            write(
                                event,
                            )
                            continue
                        }
                        if (
                            producerDone.get()
                        ) {
                            break
                        }
                    }

                    if (
                        projectionOpen.get()
                    ) {
                        exchange.responseBody.write(
                            "data: [DONE]\n\n"
                                .toByteArray(
                                    StandardCharsets.UTF_8,
                                ),
                        )
                        exchange.responseBody.flush()
                    }
                } catch (
                    _: Throwable,
                ) {
                    // Presentation transport failure is observational. It must not fail, retry, or
                    // replay the human turn.
                    projectionOpen.set(
                        false,
                    )
                    projectionQueue.clear()
                }
            }

        try {
            val result =
                executor.perform(
                    startupSetup,
                    intent,
                    DirectCompanionTurn.ProgressObserver {
                        progress ->
                        val event =
                            VexLifeConversationTurnStreamProjection.progress(
                                progress,
                            )
                        offerProgress(
                            event,
                        )
                    },
                    cancellation,
                )

            check(
                attachmentDraft.completeSend(
                    draftLeaseAttachments,
                ),
            ) {
                "completed streaming Send did not own the exact attachment draft lease"
            }
            draftCompleted =
                true
            conversationServiceHost.publishConversationChange()
            // Canonical completion already exists. Offer its terminal presentation projection to
            // the bounded local queue before releasing ConversationTurn custody. This does not wait
            // on browser IO; it only makes the normal causal order explicit:
            // durable completion -> terminal projection offered -> Family READY.
            offerTerminal(
                VexLifeConversationTurnStreamProjection.completed(
                    sendResponse(
                        result,
                    ),
                ),
            )
            retireActiveTurn()
        } catch (
            error: DirectCompanionTurn.TurnException,
        ) {
            conversationServiceHost.publishConversationChange()
            offerTerminal(
                VexLifeConversationTurnStreamProjection.failed(
                    error,
                ),
            )
            retireActiveTurn()
        } catch (
            _: Throwable,
        ) {
            offerTerminal(
                VexLifeConversationTurnStreamProjection.serviceFailure(),
            )
            retireActiveTurn()
        } finally {
            producerDone.set(
                true,
            )
            // The canonical turn is terminal now. Clear only the interrupt issued by this exact
            // human cancellation so the presentation writer can still deliver the terminal event.
            streamingSession.clearCancellationInterruptForPresentation()
            runCatching {
                    writer.get(
                        5,
                        TimeUnit.SECONDS,
                    )
                }
                .onFailure {
                    // Canonical execution is already terminal. Abandon only this presentation leg.
                    projectionOpen.set(
                        false,
                    )
                    writer.cancel(
                        true,
                    )
                    runCatching {
                        exchange.responseBody.close()
                    }
                }
        }
        } finally {
            if (
                !draftCompleted
            ) {
                attachmentDraft.releaseSend(
                    draftLeaseAttachments,
                )
            }
            streamingSession.close()
        }
    }


}

// [VXG RealForever]
