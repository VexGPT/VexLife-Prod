package vexlife.continuity

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import vexlife.companion.DirectPromptContext
import vexlife.contract.VexContractJson
import vexlife.conversation.DirectConversationStore

/**
 * Provider-ready projection of exact canonical Conversation source returned from other threads.
 *
 * This owner serializes only A18 exact-reopened candidates. It does not perform another search,
 * select semantic authority, mutate Conversation/Memory, or choose prompt placement.
 *
 * Permanent:
 *
 * EXACT CROSS-THREAD SOURCE != MEMORY
 * MATCHED WORDING != ACCEPTED MEANING
 * PARTIAL SEARCH != NOT FOUND
 * TOKEN BOUND != SOURCE DELETION
 * PROVIDER-READY != PROVIDER-PLACED
 */
internal object VexLifeFederatedConversationSourceProjection {
    const val Schema =
        "vexlife-prod.federated-conversation-source-projection/v1"

    const val Header =
        "VEXLIFE_CROSS_THREAD_CONVERSATION_SOURCE/v1"

    @Serializable
    private data class ProviderEvent(
        val eventRef: String,
        val eventHash: String,
        val sequence: Long,
        val eventKind: String,
        val turnRef: String,
        val speakerRef: String,
        val recipientRefs: List<String>,
        val content: String,
    )

    @Serializable
    private data class ProviderTurn(
        val threadRef: String,
        val channelRef: String,
        val sourceLifecycleBindingRef: String,
        val historicalCurrentizedEventRefs: List<String>,
        val matchedTerms: List<String>,
        val request: ProviderEvent,
        val response: ProviderEvent,
    )

    @Serializable
    private data class ProviderFallback(
        val threadRef: String,
        val reason: String,
    )

    @Serializable
    private data class ProviderGap(
        val threadRef: String,
        val reason: String,
    )

    @Serializable
    private data class Payload(
        val schemaVersion: String,
        val truthClass: String,
        val searchState: String,
        val queryTerms: List<String>,
        val speakerScope: String,
        val scannedThreadRefs: List<String>,
        val frontierThreadRefs: List<String>,
        val frontierThreadCount: Int,
        val fallbacks: List<ProviderFallback>,
        val gaps: List<ProviderGap>,
        val turns: List<ProviderTurn>,
    )

    @Serializable
    private data class Core(
        val schemaVersion: String,
        val sourceSearchState: String,
        val queryTerms: List<String>,
        val speakerScope: String,
        val returnedTurnRefs: List<String>,
        val returnedThreadRefs: List<String>,
        val returnedSourceRefs: List<String>,
        val boundedOutTurnRefs: List<String>,
        val boundedOutThreadRefs: List<String>,
        val frontierThreadRefs: List<String>,
        val frontierThreadCount: Int,
        val fallbackThreadRefs: List<String>,
        val gapThreadRefs: List<String>,
        val availableTokens: Int,
        val contentSha256: String?,
        val estimatedSystemMessageTokens: Int,
    )

    private data class Candidate(
        val outcome: VexLifeFederatedContinuitySourceLocator.Found,
        val candidate: VexLifeContinuitySourceLocator.ResolvedCandidate,
    )

    data class Projection(
        val schemaVersion: String,
        val projectionRef: String,
        val semanticFingerprint: String,
        val sourceSearchState: String,
        val queryTerms: List<String>,
        val speakerScope: String,
        val returnedTurnRefs: List<String>,
        val returnedThreadRefs: List<String>,
        val returnedSourceRefs: List<String>,
        val boundedOutTurnRefs: List<String>,
        val boundedOutThreadRefs: List<String>,
        val frontierThreadRefs: List<String>,
        val frontierThreadCount: Int,
        val fallbackThreadRefs: List<String>,
        val gapThreadRefs: List<String>,
        val availableTokens: Int,
        val content: String?,
        val contentSha256: String?,
        val estimatedSystemMessageTokens: Int,
        val included: Boolean,
        val effectsPerformed: Boolean = false,
    )

    fun project(
        result: VexLifeFederatedContinuitySourceLocator.Result,
        availableTokens: Int,
    ): Projection {
        require(
            availableTokens in
                0..VexLifeContextRevisit.MaximumTokens
        ) {
            "federated Conversation source projection token budget is outside the admitted range"
        }
        require(
            !result.effectsPerformed
        ) {
            "federated Conversation source projection cannot consume an effectful search result"
        }

        val allCandidates =
            result.outcomes
                .filterIsInstance<VexLifeFederatedContinuitySourceLocator.Found>()
                .flatMap {
                    outcome ->
                    outcome.candidates.map {
                        candidate ->
                        Candidate(
                            outcome = outcome,
                            candidate = candidate,
                        )
                    }
                }

        when (
            result.state
        ) {
            VexLifeFederatedContinuitySourceLocator.StateReturned ->
                require(
                    allCandidates.isNotEmpty() &&
                        result.frontierThreadCount ==
                        0
                ) {
                    "RETURNED federated source search must contain exact source and no thread frontier"
                }

            VexLifeFederatedContinuitySourceLocator.StateNotFound ->
                require(
                    allCandidates.isEmpty() &&
                        result.frontierThreadCount ==
                        0 &&
                        result.outcomes.none {
                            it is
                                VexLifeFederatedContinuitySourceLocator.FallbackRequired ||
                                it is
                                VexLifeFederatedContinuitySourceLocator.Gap
                        }
                ) {
                    "NOT_FOUND federated source search must be exhaustive current misses"
                }

            VexLifeFederatedContinuitySourceLocator.StatePartial ->
                Unit

            else ->
                error(
                    "unsupported federated source search state",
                )
        }

        val selected =
            mutableListOf<Candidate>()
        val boundedOut =
            mutableListOf<String>()

        for (
            candidate in
            allCandidates
        ) {
            val attempted =
                selected +
                    candidate
            val attemptedContent =
                providerContent(
                    result = result,
                    selected = attempted,
                )
            if (
                DirectPromptContext.estimatedMessageTokens(
                    attemptedContent,
                ) <=
                availableTokens
            ) {
                selected +=
                    candidate
            } else {
                boundedOut +=
                    candidate.candidate.requestEvent.turnRef
            }
        }

        val content =
            selected
                .takeIf {
                    it.isNotEmpty()
                }
                ?.let {
                    providerContent(
                        result = result,
                        selected = it,
                    )
                }
        val estimated =
            content
                ?.let(
                    DirectPromptContext::estimatedMessageTokens,
                )
                ?: 0
        require(
            estimated <=
                availableTokens
        ) {
            "federated Conversation source projection exceeds its admitted token budget"
        }
        val returnedTurnRefs =
            selected
                .map {
                    it.candidate.requestEvent.turnRef
                }
        val returnedThreadRefs =
            selected
                .map {
                    it.outcome.threadRef
                }
                .distinct()
        val returnedSourceRefs =
            selected
                .flatMap {
                    listOf(
                        it.candidate.requestEvent.eventRef,
                        it.candidate.responseEvent.eventRef,
                    )
                }
        val fallbackThreadRefs =
            result.outcomes
                .filterIsInstance<VexLifeFederatedContinuitySourceLocator.FallbackRequired>()
                .map(
                    VexLifeFederatedContinuitySourceLocator.FallbackRequired::threadRef,
                )
        val gapThreadRefs =
            result.outcomes
                .filterIsInstance<VexLifeFederatedContinuitySourceLocator.Gap>()
                .map(
                    VexLifeFederatedContinuitySourceLocator.Gap::threadRef,
                )
        val contentSha256 =
            content
                ?.let(
                    ::sha256,
                )
        val boundedOutSet =
            boundedOut
                .toSet()
        val boundedOutThreadRefs =
            allCandidates
                .filter {
                    it.candidate.requestEvent.turnRef in
                        boundedOutSet
                }
                .map {
                    it.outcome.threadRef
                }
                .distinct()
        val core =
            Core(
                schemaVersion = Schema,
                sourceSearchState = result.state,
                queryTerms =
                    result.request.queryTerms,
                speakerScope =
                    result.request.speakerScope.name,
                returnedTurnRefs =
                    returnedTurnRefs,
                returnedThreadRefs =
                    returnedThreadRefs,
                returnedSourceRefs =
                    returnedSourceRefs,
                boundedOutTurnRefs =
                    boundedOut
                        .distinct(),
                boundedOutThreadRefs =
                    boundedOutThreadRefs,
                frontierThreadRefs =
                    result.frontierThreadRefs,
                frontierThreadCount =
                    result.frontierThreadCount,
                fallbackThreadRefs =
                    fallbackThreadRefs,
                gapThreadRefs =
                    gapThreadRefs,
                availableTokens =
                    availableTokens,
                contentSha256 =
                    contentSha256,
                estimatedSystemMessageTokens =
                    estimated,
            )
        val fingerprint =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )

        return Projection(
            schemaVersion = Schema,
            projectionRef =
                "projection.vexlife-prod.federated-conversation-source." +
                    fingerprint.take(
                        32,
                    ),
            semanticFingerprint =
                fingerprint,
            sourceSearchState =
                result.state,
            queryTerms =
                result.request.queryTerms,
            speakerScope =
                result.request.speakerScope.name,
            returnedTurnRefs =
                returnedTurnRefs,
            returnedThreadRefs =
                returnedThreadRefs,
            returnedSourceRefs =
                returnedSourceRefs,
            boundedOutTurnRefs =
                boundedOut
                    .distinct(),
            boundedOutThreadRefs =
                boundedOutThreadRefs,
            frontierThreadRefs =
                result.frontierThreadRefs,
            frontierThreadCount =
                result.frontierThreadCount,
            fallbackThreadRefs =
                fallbackThreadRefs,
            gapThreadRefs =
                gapThreadRefs,
            availableTokens =
                availableTokens,
            content =
                content,
            contentSha256 =
                contentSha256,
            estimatedSystemMessageTokens =
                estimated,
            included =
                content !=
                    null,
        )
    }

    private fun providerContent(
        result: VexLifeFederatedContinuitySourceLocator.Result,
        selected: List<Candidate>,
    ): String {
        require(
            selected.isNotEmpty()
        ) {
            "federated Conversation source provider content requires one exact source turn"
        }

        val payload =
            Payload(
                schemaVersion = Schema,
                truthClass =
                    "EXACT_SOURCE_THREAD_CONVERSATION",
                searchState =
                    result.state,
                queryTerms =
                    result.request.queryTerms,
                speakerScope =
                    result.request.speakerScope.name,
                scannedThreadRefs =
                    result.scannedThreadRefs,
                frontierThreadRefs =
                    result.frontierThreadRefs,
                frontierThreadCount =
                    result.frontierThreadCount,
                fallbacks =
                    result.outcomes
                        .filterIsInstance<VexLifeFederatedContinuitySourceLocator.FallbackRequired>()
                        .map {
                            ProviderFallback(
                                threadRef =
                                    it.threadRef,
                                reason =
                                    it.reason.name,
                            )
                        },
                gaps =
                    result.outcomes
                        .filterIsInstance<VexLifeFederatedContinuitySourceLocator.Gap>()
                        .map {
                            ProviderGap(
                                threadRef =
                                    it.threadRef,
                                reason =
                                    it.reason,
                            )
                        },
                turns =
                    selected.map {
                        value ->
                        ProviderTurn(
                            threadRef =
                                value.outcome.threadRef,
                            channelRef =
                                value.outcome.channelRef,
                            sourceLifecycleBindingRef =
                                value.outcome.sourceLifecycleBindingRef,
                            historicalCurrentizedEventRefs =
                                value.outcome.historicalCurrentizedEventRefs
                                    .sorted(),
                            matchedTerms =
                                value.candidate.matchedTerms,
                            request =
                                value.candidate.requestEvent.providerEvent(),
                            response =
                                value.candidate.responseEvent.providerEvent(),
                        )
                    },
            )

        return listOf(
            Header,
            "These are exact canonical Conversation sources reopened from other named threads. Matching source is not Memory and is not semantic acceptance.",
            "Preserve each source thread and lifecycle standing. PARTIAL means additional thread/source frontier remains; do not reinterpret it as exhaustive absence.",
            VexContractJson.compactEncode(
                payload,
            ),
        )
            .joinToString(
                "\n",
            )
    }

    private fun DirectConversationStore.Event.providerEvent():
        ProviderEvent =
        ProviderEvent(
            eventRef = eventRef,
            eventHash = eventHash,
            sequence = sequence,
            eventKind = eventKind,
            turnRef = turnRef,
            speakerRef = speakerRef,
            recipientRefs = recipientRefs,
            content = content,
        )

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    StandardCharsets.UTF_8,
                ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }
}

// [VXG RealForever]
