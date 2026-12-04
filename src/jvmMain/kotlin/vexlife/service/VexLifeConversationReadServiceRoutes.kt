package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import vexlife.companion.DirectTurnContextStore
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationSelection

/**
 * Read-only local HTTP realization of canonical Conversation and completed-turn evidence.
 *
 * Conversation, Context, request-resource and navigation truth remain with their existing owners.
 * This adapter only selects the current Conversation, performs bounded read admission, and projects
 * already-owned truth through the stable Product service contract.
 */
internal class VexLifeConversationReadServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val productHome: Path,
    private val selectedAddress: () -> VexLifeConversationSelection.Address?,
    private val navigationProjection:
        () -> VexLifeProdServiceContract.ConversationNavigationProjection,
    private val conversationObservationRevision: StateFlow<Long>,
) {
    fun handleConversationEvents(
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
                conversationObservationRevision.collect {
                    revision ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            VexLifeProdServiceContract.ConversationChangeProjection(
                                schemaVersion =
                                    VexLifeProdServiceContract.ConversationChangeProjectionSchema,
                                revision = revision,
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
            // A disconnected browser ends only this change subscription. Canonical Conversation
            // remains durable and the next subscriber immediately receives the current revision.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    fun handleConversation(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val address =
            requireSelectedAddress(
                exchange,
            )
                ?: return
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeConversationServiceProjection.observe(
                    productHome = productHome,
                    address = address,
                ),
        )
    }

    fun handleConversationWindow(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val address =
            requireSelectedAddress(
                exchange,
            )
                ?: return
        val maxCompletedTurns =
            requireNotNull(
                exchange.requestHeaders
                    .getFirst(
                        VexLifeProdServiceContract.ConversationWindowTurnLimitHeader,
                    )
                    ?.toIntOrNull(),
            ) {
                "Conversation window requires one integer completed-turn limit header"
            }
        require(
            maxCompletedTurns in
                1..VexLifeProdServiceContract.ConversationWindowMaximumCompletedTurns
        ) {
            "Conversation window completed-turn limit is outside the admitted range"
        }

        val beforeHead =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.ConversationWindowBeforeHeadSha256Header,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )
        val beforeTurn =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.ConversationWindowBeforeTurnRefHeader,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )
        val beforeSequence =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.ConversationWindowBeforeResponseSequenceHeader,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )
                ?.toLongOrNull()
        val beforePartsPresent =
            listOf(
                beforeHead,
                beforeTurn,
                beforeSequence,
            )
                .count {
                    it !=
                        null
                }
        require(
            beforePartsPresent ==
                0 ||
                beforePartsPresent ==
                3
        ) {
            "Conversation window before boundary requires head, turn and response-sequence together"
        }
        val before =
            if (
                beforePartsPresent ==
                    3
            ) {
                DirectConversationStore.CompletedTurnCoordinate(
                    conversationHeadSha256 =
                        requireNotNull(
                            beforeHead,
                        ),
                    turnRef =
                        requireNotNull(
                            beforeTurn,
                        ),
                    responseSequence =
                        requireNotNull(
                            beforeSequence,
                        ),
                )
            } else {
                null
            }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeConversationServiceProjection.observeWindow(
                    productHome = productHome,
                    address = address,
                    maxCompletedTurns = maxCompletedTurns,
                    before = before,
                ),
        )
    }

    fun handleResourceMetadata(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val address =
            requireSelectedAddress(
                exchange,
            )
                ?: return
        val identity =
            resourceIdentity(
                exchange,
            )
        when (
            val lookup =
                VexLifeSentResourceReview(
                    productHome = productHome,
                    address = address,
                )
                    .metadata(
                        requestSequence = identity.requestSequence,
                        requestEventRef = identity.requestEventRef,
                        requestEventHash = identity.requestEventHash,
                        resourceRef = identity.resourceRef,
                    )
        ) {
            is VexLifeSentResourceReview.Lookup.Found ->
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value = lookup.value,
                )

            is VexLifeSentResourceReview.Lookup.NotFound ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 404,
                    code = "CONVERSATION_RESOURCE_NOT_FOUND",
                    message = lookup.reason,
                )

            is VexLifeSentResourceReview.Lookup.Refused ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_RESOURCE_NOT_ADMITTED",
                    message = lookup.reason,
                )
        }
    }

    fun handleResourceContent(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val address =
            requireSelectedAddress(
                exchange,
            )
                ?: return
        val identity =
            resourceIdentity(
                exchange,
            )
        when (
            val lookup =
                VexLifeSentResourceReview(
                    productHome = productHome,
                    address = address,
                )
                    .content(
                        requestSequence = identity.requestSequence,
                        requestEventRef = identity.requestEventRef,
                        requestEventHash = identity.requestEventHash,
                        resourceRef = identity.resourceRef,
                    )
        ) {
            is VexLifeSentResourceReview.Lookup.Found ->
                httpBoundary.respondBytes(
                    exchange = exchange,
                    status = 200,
                    bytes = lookup.value.bytes,
                    contentType = lookup.value.contentType,
                )

            is VexLifeSentResourceReview.Lookup.NotFound ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 404,
                    code = "CONVERSATION_RESOURCE_NOT_FOUND",
                    message = lookup.reason,
                )

            is VexLifeSentResourceReview.Lookup.Refused ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_RESOURCE_NOT_AVAILABLE",
                    message = lookup.reason,
                )
        }
    }

    fun handleContext(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val address =
            requireSelectedAddress(
                exchange,
            )
                ?: return
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                contextProjection(
                    address,
                ),
        )
    }

    private fun requireSelectedAddress(
        exchange: HttpExchange,
    ): VexLifeConversationSelection.Address? {
        val address =
            selectedAddress()
        if (
            address ==
                null
        ) {
            val navigation =
                navigationProjection()
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "CONVERSATION_SELECTION_HELD",
                message =
                    "The selected conversation is not currently available (" +
                        (
                            navigation.heldReason
                                ?: "UNKNOWN"
                            ) +
                        "). Select an available conversation.",
            )
        }
        return address
    }

    private data class ResourceIdentity(
        val requestSequence: Long,
        val requestEventRef: String,
        val requestEventHash: String,
        val resourceRef: String,
    )

    private fun resourceIdentity(
        exchange: HttpExchange,
    ): ResourceIdentity {
        fun requiredHeader(
            name: String,
        ): String =
            exchange.requestHeaders
                .getFirst(
                    name,
                )
                ?.trim()
                ?.takeIf(
                    String::isNotEmpty,
                )
                ?: throw IllegalArgumentException(
                    "historical resource review requires $name",
                )

        val requestSequence =
            requiredHeader(
                VexLifeProdServiceContract.ConversationResourceSequenceHeader,
            )
                .toLongOrNull()
                ?.takeIf {
                    it >=
                        0
                }
                ?: throw IllegalArgumentException(
                    "historical resource review requires one non-negative request sequence",
                )
        val requestEventRef =
            requiredHeader(
                VexLifeProdServiceContract.ConversationResourceEventRefHeader,
            )
        val requestEventHash =
            requiredHeader(
                VexLifeProdServiceContract.ConversationResourceEventHashHeader,
            )
        require(
            requestEventHash.matches(
                Regex(
                    "[0-9a-f]{64}",
                ),
            ),
        ) {
            "historical resource review request event hash must be one lowercase SHA-256"
        }
        val resourceRef =
            requiredHeader(
                VexLifeProdServiceContract.ConversationResourceRefHeader,
            )
        VexLifeProdServiceContract.requirePortableRef(
            resourceRef,
            "resourceRef",
        )

        return ResourceIdentity(
            requestSequence = requestSequence,
            requestEventRef = requestEventRef,
            requestEventHash = requestEventHash,
            resourceRef = resourceRef,
        )
    }

    private fun contextProjection(
        address: VexLifeConversationSelection.Address,
    ): VexLifeProdServiceContract.ContextProjection {
        val latestCompleted =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .latestCompletedTurn()
        val head =
            latestCompleted
                ?.head
                ?: return VexLifeProdServiceContract.ContextProjection(
                    schemaVersion =
                        VexLifeProdServiceContract.ContextProjectionSchema,
                    state =
                        VexLifeProdServiceContract.ContextStateEmpty,
                    currentConversationHeadSha256 = null,
                    turnRef = null,
                    contextPath = null,
                    promptContext = null,
                    effectsPerformed = false,
                )
        val contextStore =
            DirectTurnContextStore(
                productHome = productHome,
                threadRef = address.threadRef,
            )
        val compatibility =
            contextStore.inspectPromptReceiptCompatibility(
                head.turnRef,
            )
        if (
            compatibility !=
                null &&
                !compatibility.readableByCurrentSource
        ) {
            return VexLifeProdServiceContract.ContextProjection(
                schemaVersion =
                    VexLifeProdServiceContract.ContextProjectionSchema,
                state =
                    VexLifeProdServiceContract.ContextStateHeldUnsupportedDurablePromptReceipt,
                currentConversationHeadSha256 = head.conversationHeadSha256,
                turnRef = head.turnRef,
                contextPath = head.contextPath,
                promptContext = null,
                heldReason =
                    VexLifeProdServiceContract.ContextHeldReasonPromptReceiptSchemaUnsupported,
                durablePromptReceiptSchema = compatibility.promptReceiptSchema,
                effectsPerformed = false,
            )
        }
        val record =
            contextStore
                .read(
                    head.turnRef,
                )
                ?: return VexLifeProdServiceContract.ContextProjection(
                    schemaVersion =
                        VexLifeProdServiceContract.ContextProjectionSchema,
                    state =
                        VexLifeProdServiceContract.ContextStateHistoricalWithoutProductEvidence,
                    currentConversationHeadSha256 = head.conversationHeadSha256,
                    turnRef = head.turnRef,
                    contextPath = head.contextPath,
                    promptContext = null,
                    effectsPerformed = false,
                )
        require(
            record.turnRef ==
                head.turnRef &&
                record.contextSha256 ==
                head.contextSha256 &&
                record.contextPath ==
                head.contextPath &&
                record.requestEventSha256 ==
                head.requestEventSha256 &&
                record.responseEventSha256 ==
                head.responseEventSha256,
        ) {
            "current turn Context does not match the exact completed Conversation head"
        }

        return VexLifeProdServiceContract.ContextProjection(
            schemaVersion =
                VexLifeProdServiceContract.ContextProjectionSchema,
            state =
                VexLifeProdServiceContract.ContextStateAvailable,
            currentConversationHeadSha256 = head.conversationHeadSha256,
            turnRef = head.turnRef,
            contextPath = record.contextPath,
            promptContext =
                VexLifePromptContextServiceProjection.project(
                    record.promptContext,
                ),
            finalProviderRequestBodySha256 =
                record.invocationEvidence.requestBodySha256,
            effectsPerformed = false,
        )
    }
}

// [VXG RealForever]
