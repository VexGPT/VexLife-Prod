package vexlife.dream

import kotlinx.serialization.Serializable
import vexlife.consideration.VexLifeConsiderationContract

/**
 * Portable DS0 contracts for one bounded Dream revisit and one optional unfinished Dream Seed.
 *
 * The result preserves what the bounded revisit actually returned. The Seed preserves only the
 * provisional recognition that may deserve later source re-entry. Neither contract owns accepted
 * Memory, Lesson, Rhythm, training, or model meaning.
 */
object VexLifeDreamRevisitContract {
    const val ResultSchema = "vexlife-prod.dream-revisit-result/v1"
    const val SeedSchema = "vexlife-prod.dream-seed/v1"

    const val MaximumSourceRefs = 24
    const val MaximumReturnedObservationCharacters = 2_000
    const val MaximumSeedSummaryCharacters = 640
    const val MaximumRecognitionAnchors = 12
    const val MaximumRecognitionAnchorCharacters = 160
    const val MaximumOpenQuestions = 8
    const val MaximumOpenQuestionCharacters = 320

    @Serializable
    enum class ResultDisposition {
        NO_DURABLE_OUTPUT,
        DREAM_SEED_PROPOSED,
    }

    @Serializable
    enum class SeedStanding {
        PROVISIONAL,
    }

    @Serializable
    data class Effects(
        val memorySemanticAcceptanceCreated: Boolean = false,
        val memoryWritePerformed: Boolean = false,
        val lessonMutationPerformed: Boolean = false,
        val rhythmMutationPerformed: Boolean = false,
        val trainingPerformed: Boolean = false,
        val adapterMutationPerformed: Boolean = false,
        val modelMutationPerformed: Boolean = false,
    )

    @Serializable
    data class SeedProposal(
        val sourceRefs: List<String>,
        val summary: String,
        val recognitionAnchors: List<String>,
        val openQuestions: List<String>,
        val selfAttributedVantage: VexLifeConsiderationContract.SelfAttributedVantage,
    )

    @Serializable
    data class DreamRevisitResult(
        val schemaVersion: String = ResultSchema,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val sourceDailyDreamHeadSha256: String,
        val sourceDailyStratumSha256: String,
        val sourceConversationHeadSha256: String,
        val sourceScoreHeadSha256: String,
        val sourceSemanticAuthorityHeadSha256: String,
        val sourceRefs: List<String>,
        val returnedObservation: String,
        val disposition: ResultDisposition,
        val seedProposal: SeedProposal? = null,
        val formedAt: String,
        val rawReasoningPersisted: Boolean = false,
        val effects: Effects = Effects(),
        val factAuthorityGranted: Boolean = false,
        val semanticAcceptanceGranted: Boolean = false,
        val memoryWriteAuthorityGranted: Boolean = false,
        val lessonAuthorityGranted: Boolean = false,
        val rhythmAuthorityGranted: Boolean = false,
    )

    @Serializable
    data class DreamSeed(
        val schemaVersion: String = SeedSchema,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val sourceDreamRevisitResultSha256: String,
        val sourceRefs: List<String>,
        val summary: String,
        val recognitionAnchors: List<String>,
        val openQuestions: List<String>,
        val selfAttributedVantage: VexLifeConsiderationContract.SelfAttributedVantage,
        val standing: SeedStanding = SeedStanding.PROVISIONAL,
        val formedAt: String,
        val effects: Effects = Effects(),
        val factAuthorityGranted: Boolean = false,
        val semanticAcceptanceGranted: Boolean = false,
        val memoryWriteAuthorityGranted: Boolean = false,
        val lessonAuthorityGranted: Boolean = false,
        val rhythmAuthorityGranted: Boolean = false,
    )

    fun validateResult(value: DreamRevisitResult): DreamRevisitResult {
        require(value.schemaVersion == ResultSchema) {
            "Dream revisit result schema mismatch"
        }
        requirePortableRef(value.homeRef, "homeRef")
        requirePortableRef(value.deviceRef, "deviceRef")
        requirePortableRef(value.companionLineageRef, "companionLineageRef")
        requirePortableRef(value.threadRef, "threadRef")
        listOf(
            value.sourceDailyDreamHeadSha256,
            value.sourceDailyStratumSha256,
            value.sourceConversationHeadSha256,
            value.sourceScoreHeadSha256,
            value.sourceSemanticAuthorityHeadSha256,
        ).forEach {
            requireSha256(it, "Dream revisit source hash")
        }
        requireRefs(value.sourceRefs, "Dream revisit sourceRefs")
        requireBoundedText(
            value.returnedObservation,
            MaximumReturnedObservationCharacters,
            "returnedObservation",
        )
        require(value.formedAt.isNotBlank()) {
            "Dream revisit formedAt must be non-empty"
        }
        require(!value.rawReasoningPersisted) {
            "Dream revisit result may preserve bounded observations, not raw reasoning"
        }
        requireNoAuthorityOrEffects(
            effects = value.effects,
            factAuthorityGranted = value.factAuthorityGranted,
            semanticAcceptanceGranted = value.semanticAcceptanceGranted,
            memoryWriteAuthorityGranted = value.memoryWriteAuthorityGranted,
            lessonAuthorityGranted = value.lessonAuthorityGranted,
            rhythmAuthorityGranted = value.rhythmAuthorityGranted,
            label = "Dream revisit result",
        )

        when (value.disposition) {
            ResultDisposition.NO_DURABLE_OUTPUT ->
                require(value.seedProposal == null) {
                    "NO_DURABLE_OUTPUT cannot carry one Dream Seed proposal"
                }

            ResultDisposition.DREAM_SEED_PROPOSED -> {
                val proposal =
                    requireNotNull(value.seedProposal) {
                        "DREAM_SEED_PROPOSED requires one Dream Seed proposal"
                    }
                validateSeedProposal(proposal)
                require(proposal.sourceRefs.all { it in value.sourceRefs }) {
                    "Dream Seed proposal source refs must be a subset of the revisit result sources"
                }
            }
        }

        return value
    }

    fun validateSeed(value: DreamSeed): DreamSeed {
        require(value.schemaVersion == SeedSchema) {
            "Dream Seed schema mismatch"
        }
        requirePortableRef(value.homeRef, "homeRef")
        requirePortableRef(value.deviceRef, "deviceRef")
        requirePortableRef(value.companionLineageRef, "companionLineageRef")
        requirePortableRef(value.threadRef, "threadRef")
        requireSha256(
            value.sourceDreamRevisitResultSha256,
            "sourceDreamRevisitResultSha256",
        )
        requireRefs(value.sourceRefs, "Dream Seed sourceRefs")
        requireBoundedText(
            value.summary,
            MaximumSeedSummaryCharacters,
            "Dream Seed summary",
        )
        requireBoundedTexts(
            value.recognitionAnchors,
            MaximumRecognitionAnchors,
            MaximumRecognitionAnchorCharacters,
            "Dream Seed recognition anchors",
        )
        requireBoundedTexts(
            value.openQuestions,
            MaximumOpenQuestions,
            MaximumOpenQuestionCharacters,
            "Dream Seed open questions",
        )
        require(
            value.recognitionAnchors.isNotEmpty() ||
                value.openQuestions.isNotEmpty(),
        ) {
            "Dream Seed requires at least one recognition anchor or open question"
        }
        require(value.standing == SeedStanding.PROVISIONAL) {
            "DS0 Dream Seed standing must remain provisional"
        }
        require(value.formedAt.isNotBlank()) {
            "Dream Seed formedAt must be non-empty"
        }
        requireNoAuthorityOrEffects(
            effects = value.effects,
            factAuthorityGranted = value.factAuthorityGranted,
            semanticAcceptanceGranted = value.semanticAcceptanceGranted,
            memoryWriteAuthorityGranted = value.memoryWriteAuthorityGranted,
            lessonAuthorityGranted = value.lessonAuthorityGranted,
            rhythmAuthorityGranted = value.rhythmAuthorityGranted,
            label = "Dream Seed",
        )
        return value
    }

    fun validateSeedAgainstResult(
        seed: DreamSeed,
        result: DreamRevisitResult,
        resultSha256: String,
    ): DreamSeed {
        validateResult(result)
        validateSeed(seed)
        requireSha256(resultSha256, "Dream revisit result SHA-256")
        val proposal =
            requireNotNull(result.seedProposal) {
                "Dream Seed requires one source result with a Seed proposal"
            }
        require(result.disposition == ResultDisposition.DREAM_SEED_PROPOSED) {
            "Dream Seed source result did not propose a Seed"
        }
        require(seed.sourceDreamRevisitResultSha256 == resultSha256) {
            "Dream Seed does not bind the exact Dream revisit result"
        }
        require(
            seed.homeRef == result.homeRef &&
                seed.deviceRef == result.deviceRef &&
                seed.companionLineageRef == result.companionLineageRef &&
                seed.threadRef == result.threadRef,
        ) {
            "Dream Seed identity differs from its Dream revisit result"
        }
        require(
            seed.sourceRefs == proposal.sourceRefs &&
                seed.summary == proposal.summary &&
                seed.recognitionAnchors == proposal.recognitionAnchors &&
                seed.openQuestions == proposal.openQuestions &&
                seed.selfAttributedVantage == proposal.selfAttributedVantage &&
                seed.formedAt == result.formedAt,
        ) {
            "Dream Seed changed the exact proposal returned by the Dream revisit"
        }
        return seed
    }

    private fun validateSeedProposal(value: SeedProposal) {
        requireRefs(value.sourceRefs, "Dream Seed proposal sourceRefs")
        requireBoundedText(
            value.summary,
            MaximumSeedSummaryCharacters,
            "Dream Seed proposal summary",
        )
        requireBoundedTexts(
            value.recognitionAnchors,
            MaximumRecognitionAnchors,
            MaximumRecognitionAnchorCharacters,
            "Dream Seed proposal recognition anchors",
        )
        requireBoundedTexts(
            value.openQuestions,
            MaximumOpenQuestions,
            MaximumOpenQuestionCharacters,
            "Dream Seed proposal open questions",
        )
        require(
            value.recognitionAnchors.isNotEmpty() ||
                value.openQuestions.isNotEmpty(),
        ) {
            "Dream Seed proposal requires at least one recognition anchor or open question"
        }
    }

    private fun requireRefs(values: List<String>, label: String) {
        require(values.isNotEmpty() && values.size <= MaximumSourceRefs) {
            "$label requires 1-$MaximumSourceRefs refs"
        }
        values.forEach {
            requirePortableRef(it, label)
        }
        require(values.distinct().size == values.size) {
            "$label must be unique"
        }
        require(values == values.sorted()) {
            "$label must be sorted for deterministic identity"
        }
    }

    private fun requireBoundedTexts(
        values: List<String>,
        maximumCount: Int,
        maximumCharacters: Int,
        label: String,
    ) {
        require(values.size <= maximumCount) {
            "$label exceeds the bounded count"
        }
        require(values.distinct().size == values.size) {
            "$label must be unique"
        }
        values.forEach {
            requireBoundedText(it, maximumCharacters, label)
        }
    }

    private fun requireBoundedText(
        value: String,
        maximumCharacters: Int,
        label: String,
    ) {
        require(value.isNotBlank() && value.length <= maximumCharacters) {
            "$label must be non-empty and at most $maximumCharacters characters"
        }
    }

    private fun requireNoAuthorityOrEffects(
        effects: Effects,
        factAuthorityGranted: Boolean,
        semanticAcceptanceGranted: Boolean,
        memoryWriteAuthorityGranted: Boolean,
        lessonAuthorityGranted: Boolean,
        rhythmAuthorityGranted: Boolean,
        label: String,
    ) {
        require(effects == Effects()) {
            "$label cannot perform Memory, Lesson, Rhythm, training, adapter, or model effects"
        }
        require(
            !factAuthorityGranted &&
                !semanticAcceptanceGranted &&
                !memoryWriteAuthorityGranted &&
                !lessonAuthorityGranted &&
                !rhythmAuthorityGranted,
        ) {
            "$label cannot grant fact, semantic, Memory-write, Lesson, or Rhythm authority"
        }
    }

    private fun requirePortableRef(value: String, label: String) {
        require(
            value.isNotBlank() &&
                value.length <= 512 &&
                value.none { it.isWhitespace() } &&
                !value.contains(".."),
        ) {
            "$label must be one bounded non-traversing portable ref"
        }
    }

    private fun requireSha256(value: String, label: String) {
        require(value.matches(Regex("[0-9a-f]{64}"))) {
            "$label must be one lowercase SHA-256"
        }
    }
}

// [VXG RealForever]
