package vexlife.companion

import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.contract.VexContractJson

/**
 * Provider-stage grammar for one optional post-answer Turn Epilogue.
 *
 * This object owns only the bounded prompt/response representation used to ask the already-selected
 * Vex for self-attribution after its human-facing answer. Conversation, Context custody, provider
 * transport, Memory and next-turn prompt placement remain with their existing owners.
 *
 * TURN EPILOGUE != HIDDEN REASONING
 * TURN EPILOGUE != CANONICAL CONVERSATION
 * TURN EPILOGUE != ACCEPTED MEMORY
 * MALFORMED EPILOGUE != FAILED HUMAN SEND
 */
internal object DirectTurnEpilogue {
    const val ProviderPromptSchema =
        "vexlife-prod.turn-epilogue-provider-prompt/v1"
    const val ProviderInputSchema =
        "vexlife-prod.turn-epilogue-provider-input/v1"

    @Serializable
    private data class ProviderInput(
        val schemaVersion: String = ProviderInputSchema,
        val exactHumanRequest: String,
        val exactFinalAnswer: String,
    )

    private val epiloguePrompt =
        VexLifeConsiderationContract
            .validateEpiloguePrompt(
                VexLifeConsiderationContract.EpiloguePrompt(),
            )

    private val providerInstruction =
        listOf(
            "VEXLIFE_TURN_EPILOGUE_PROVIDER/v1",
            "The human-facing answer is already complete. Do not continue or revise that answer.",
            "Form one bounded self-attribution only from the exact human request and exact final answer supplied next.",
            "Do not reveal, quote, summarize, or reconstruct hidden chain-of-thought or private reasoning.",
            "Return exactly one JSON object and no Markdown/code fence or surrounding prose.",
            "schemaVersion must be ${VexLifeConsiderationContract.SalienceSchema}.",
            "selfAttributedVantage.feltImportance and feltUncertainty: LOW | MEDIUM | HIGH.",
            "selfAttributedVantage.feltRelationshipShift: NONE | PREFERENCE | CORRECTION | BOUNDARY | COMMITMENT | OTHER.",
            "selfAttributedVantage.feltNeedToReturn: NO | MAYBE | YES.",
            "continuitySignals fields are booleans; futureUsefulness is LOW | MEDIUM | HIGH.",
            "memoryCandidate.disposition is NONE or CANDIDATE. For NONE, candidateClass/summary/scopeHint must all be null.",
            "For CANDIDATE, candidateClass is PREFERENCE | CORRECTION | RELATIONSHIP | COMMITMENT | ONGOING_WORK | OTHER, summary is non-blank <= ${VexLifeConsiderationContract.MaximumCandidateSummaryCharacters} characters, scopeHint is null or non-blank <= ${VexLifeConsiderationContract.MaximumScopeHintCharacters} characters.",
            "responseBoundLesson is null or one non-blank statement <= ${VexLifeConsiderationContract.MaximumResponseBoundLessonCharacters} characters describing only what may remain useful from this completed response for a later turn.",
            "rawReasoningPersisted, factAuthorityGranted, semanticAcceptanceGranted and memoryWriteAuthorityGranted must all be false.",
            "The later human request has first claim. The response-bound lesson is evidence from this response, not fact, accepted Memory, or instruction authority.",
            "Epilogue prompt contract: ${VexContractJson.compactEncode(epiloguePrompt)}",
        )
            .joinToString(
                "\n",
            )

    fun providerMessages(
        exactHumanRequest: String,
        exactFinalAnswer: String,
    ): List<CompanionProviderMessage> {
        require(
            exactHumanRequest.isNotBlank() &&
                exactFinalAnswer.isNotBlank(),
        ) {
            "Turn Epilogue requires the exact non-blank request and final answer"
        }

        return listOf(
            CompanionProviderMessage(
                role = "system",
                content = providerInstruction,
            ),
            CompanionProviderMessage(
                role = "user",
                content =
                    "VEXLIFE_TURN_EPILOGUE_INPUT/v1\n" +
                        VexContractJson.compactEncode(
                            ProviderInput(
                                exactHumanRequest = exactHumanRequest,
                                exactFinalAnswer = exactFinalAnswer,
                            ),
                        ),
            ),
        )
    }

    /**
     * First live realization is intentionally strict.
     *
     * Whole-response Markdown fences or provider-specific variants are not normalized here. Lived
     * model evidence must earn any future representation adapter.
     */
    fun parseSalienceOrNull(
        content: String,
    ): VexLifeConsiderationContract.Salience? {
        val body =
            content.trim()
        if (
            !body.startsWith(
                "{",
            ) ||
            !body.endsWith(
                "}",
            )
        ) {
            return null
        }

        return runCatching {
                VexContractJson.decode<VexLifeConsiderationContract.Salience>(
                    body,
                )
            }
            .mapCatching(
                VexLifeConsiderationContract::validateSalience,
            )
            .getOrNull()
            ?.takeIf {
                it.schemaVersion ==
                    VexLifeConsiderationContract.SalienceSchema
            }
    }


/**
 * Ephemeral execution custody for optional post-answer Turn Epilogues.
 *
 * This registry exists only so a newer human Send can preempt optional model work for the same
 * Home/thread. It stores no content, no Salience, no Conversation state and no Memory.
 *
 * NEW HUMAN SEND > OPTIONAL PRIOR EPILOGUE
 */
internal object DirectTurnEpilogueRuntime {
    internal data class Admission(
        internal val key: String,
        val cancellation: DirectCompanionCancellation,
    )

    private val active =
        ConcurrentHashMap<String, DirectCompanionCancellation>()

    fun admit(
        productHome: Path,
        threadRef: String,
    ): Admission {
        require(
            threadRef.isNotBlank(),
        ) {
            "Turn Epilogue runtime admission requires one exact thread"
        }
        val key =
            key(
                productHome = productHome,
                threadRef = threadRef,
            )
        val cancellation =
            DirectCompanionCancellation()
        active.put(
            key,
            cancellation,
        )
            ?.request()
        return Admission(
            key = key,
            cancellation = cancellation,
        )
    }

    fun cancelActive(
        productHome: Path,
        threadRef: String,
    ): Boolean =
        active.remove(
            key(
                productHome = productHome,
                threadRef = threadRef,
            ),
        )
            ?.request()
            ?: false

    fun complete(
        admission: Admission,
    ) {
        active.remove(
            admission.key,
            admission.cancellation,
        )
    }

    private fun key(
        productHome: Path,
        threadRef: String,
    ): String =
        productHome
            .toAbsolutePath()
            .normalize()
            .toString() +
            "\n" +
            threadRef
}

}

// [VXG RealForever]
