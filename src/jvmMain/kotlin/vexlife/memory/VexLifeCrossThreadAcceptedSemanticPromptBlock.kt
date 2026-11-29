package vexlife.memory

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import vexlife.companion.DirectPromptContext
import vexlife.contract.VexContractJson
import vexlife.conversation.DirectConversationIdentity

/**
 * Memory-side provider serialization for accepted continuity whose current semantic authority belongs
 * to a different direct Conversation thread.
 *
 * This block does not promote source-thread currentness into the receiving thread. It preserves the
 * exact source thread/channel, acceptance and authority coordinates and labels every included
 * statement [StandingAcceptedInSourceThread].
 *
 * The current shared Score consent materializer permits use.score.device-private-continuity and
 * prohibits first-person use. [VexLifeCurrentAcceptedSemanticProjection] already validates that
 * accepted statements satisfy that positive continuity consent before this serializer may see them.
 *
 * Permanent:
 *
 * SOURCE_THREAD_ACCEPTED != RECEIVING_THREAD_CURRENT
 * CROSS_THREAD_CONTEXT != SEMANTIC_CONVERGENCE
 * REPEATED_SUBJECT_REF != PICK_ONE
 * PROVIDER_BLOCK != MEMORY AUTHORITY
 * PROVIDER_BLOCK != PROMPT PLACEMENT
 */
internal object VexLifeCrossThreadAcceptedSemanticPromptBlock {
    const val Schema =
        "vexlife-prod.cross-thread-accepted-semantic-prompt-block/v1"

    const val Header =
        "VEXLIFE_CROSS_THREAD_ACCEPTED_SEMANTIC/v1"

    const val StandingAcceptedInSourceThread =
        "ACCEPTED_IN_SOURCE_THREAD"

    @Serializable
    private data class ProviderStatement(
        val standing: String,
        val sourceThreadRef: String,
        val sourceChannelRef: String,
        val statementRef: String,
        val subjectRef: String,
        val semanticSubjectFingerprint: String,
        val summary: String,
        val summaryHash: String,
        val memoryRelation: String,
        val effectiveState: String,
        val consentState: String,
        val semanticAcceptanceRef: String,
        val semanticAcceptanceSha256: String,
        val semanticAuthorityHeadSha256: String,
        val sourceConversationHeadSha256: String,
    )

    @Serializable
    private data class Payload(
        val schemaVersion: String,
        val truthClass: String,
        val receivingThreadRef: String,
        val sourceObservationTruthClass: String,
        val statements: List<ProviderStatement>,
    )

    @Serializable
    private data class Core(
        val schemaVersion: String,
        val receivingThreadRef: String,
        val statementRefs: List<String>,
        val sourceThreadRefs: List<String>,
        val excludedStatementRefs: List<String>,
        val boundedOutStatementRefs: List<String>,
        val tokenBoundedOutStatementRefs: List<String>,
        val memoryTokenCap: Int,
        val contentSha256: String?,
        val estimatedContentTokens: Int,
    )

    data class Block(
        val schemaVersion: String,
        val blockRef: String,
        val semanticFingerprint: String,
        val receivingThreadRef: String,
        val statementRefs: List<String>,
        val sourceThreadRefs: List<String>,
        val excludedStatementRefs: List<String>,
        val boundedOutStatementRefs: List<String>,
        val tokenBoundedOutStatementRefs: List<String>,
        val memoryTokenCap: Int,
        val content: String?,
        val contentSha256: String?,
        val estimatedContentTokens: Int,
        val sourceRefs: List<String>,
        val included: Boolean,
        val effectsPerformed: Boolean = false,
    )

    fun form(
        observation: VexLifeCrossThreadAcceptedSemanticObservation.Observation,
        receivingThreadRef: String =
            DirectConversationIdentity.ThreadRef,
        excludedStatementRefs: Set<String> =
            emptySet(),
        memoryTokenCap: Int =
            VexLifeMemoryContract.MaximumMemoryTokens,
    ): Block {
        requirePortableRef(
            receivingThreadRef,
            "receivingThreadRef",
        )
        require(
            memoryTokenCap in
                0..VexLifeMemoryContract.MaximumMemoryTokens
        ) {
            "cross-thread accepted semantic prompt token cap is outside the admitted Memory range"
        }
        require(
            observation.truthClass ==
                VexLifeCrossThreadAcceptedSemanticObservation.TruthClass &&
                !observation.effectsPerformed
        ) {
            "cross-thread accepted semantic observation identity is invalid for provider serialization"
        }

        val sourceStatements =
            observation.statementSources
                .filter {
                    it.threadRef !=
                        receivingThreadRef
                }
                .sortedWith(
                    compareBy(
                        VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::subjectRef,
                        VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::threadRef,
                        VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::statementRef,
                    ),
                )
        val sourceRefs =
            sourceStatements
                .map(
                    VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::statementRef,
                )
        require(
            sourceRefs.distinct().size ==
                sourceRefs.size
        ) {
            "cross-thread accepted semantic observation contains duplicate statement refs"
        }

        val excluded =
            excludedStatementRefs
                .filter {
                    it in
                        sourceRefs
                }
                .distinct()
                .sorted()
        val available =
            sourceStatements
                .filter {
                    it.statementRef !in
                        excluded
                }
        val pageSelected =
            available.take(
                VexLifeMemoryContract.MaximumPages,
            )
        val boundedOut =
            available
                .drop(
                    VexLifeMemoryContract.MaximumPages,
                )
                .map(
                    VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::statementRef,
                )
                .sorted()

        val includedStatements =
            mutableListOf<VexLifeCrossThreadAcceptedSemanticObservation.StatementSource>()
        val tokenBoundedOut =
            mutableListOf<String>()

        for (
            statement in
            pageSelected
        ) {
            val candidate =
                includedStatements +
                    statement
            val candidateContent =
                providerContent(
                    receivingThreadRef = receivingThreadRef,
                    statements = candidate,
                )
            if (
                DirectPromptContext.estimatedMessageTokens(
                    candidateContent,
                ) >
                memoryTokenCap
            ) {
                tokenBoundedOut +=
                    statement.statementRef
            } else {
                includedStatements +=
                    statement
            }
        }

        val content =
            includedStatements
                .takeIf {
                    it.isNotEmpty()
                }
                ?.let {
                    providerContent(
                        receivingThreadRef = receivingThreadRef,
                        statements = it,
                    )
                }
        val estimatedContentTokens =
            content
                ?.let(
                    DirectPromptContext::estimatedMessageTokens,
                )
                ?: 0
        require(
            estimatedContentTokens <=
                memoryTokenCap
        ) {
            "formed cross-thread accepted semantic provider block exceeds its Memory token cap"
        }
        val contentSha256 =
            content
                ?.let(
                    ::sha256,
                )
        val includedRefs =
            includedStatements
                .map(
                    VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::statementRef,
                )
        val sourceThreadRefs =
            includedStatements
                .map(
                    VexLifeCrossThreadAcceptedSemanticObservation.StatementSource::threadRef,
                )
                .distinct()
                .sorted()

        val core =
            Core(
                schemaVersion = Schema,
                receivingThreadRef = receivingThreadRef,
                statementRefs = includedRefs,
                sourceThreadRefs = sourceThreadRefs,
                excludedStatementRefs = excluded,
                boundedOutStatementRefs = boundedOut,
                tokenBoundedOutStatementRefs =
                    tokenBoundedOut
                        .distinct()
                        .sorted(),
                memoryTokenCap = memoryTokenCap,
                contentSha256 = contentSha256,
                estimatedContentTokens = estimatedContentTokens,
            )
        val fingerprint =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )

        val durableSourceRefs =
            buildList {
                includedStatements.forEach {
                    statement ->
                    add(
                        statement.statementRef,
                    )
                    add(
                        statement.semanticAcceptanceRef,
                    )
                    add(
                        "sha256:" +
                            statement.semanticAcceptanceSha256,
                    )
                    add(
                        "sha256:" +
                            statement.semanticAuthorityHeadSha256,
                    )
                    add(
                        "sha256:" +
                            statement.sourceConversationHeadSha256,
                    )
                }
            }
                .distinct()
                .sorted()

        return Block(
            schemaVersion = Schema,
            blockRef =
                "prompt-block.vexlife-prod.cross-thread-accepted-semantic." +
                    fingerprint.take(
                        32,
                    ),
            semanticFingerprint = fingerprint,
            receivingThreadRef = receivingThreadRef,
            statementRefs = includedRefs,
            sourceThreadRefs = sourceThreadRefs,
            excludedStatementRefs = excluded,
            boundedOutStatementRefs = boundedOut,
            tokenBoundedOutStatementRefs =
                tokenBoundedOut
                    .distinct()
                    .sorted(),
            memoryTokenCap = memoryTokenCap,
            content = content,
            contentSha256 = contentSha256,
            estimatedContentTokens = estimatedContentTokens,
            sourceRefs = durableSourceRefs,
            included =
                content !=
                    null,
        )
    }

    private fun providerContent(
        receivingThreadRef: String,
        statements: List<VexLifeCrossThreadAcceptedSemanticObservation.StatementSource>,
    ): String {
        require(
            statements.isNotEmpty()
        ) {
            "cross-thread accepted semantic provider content requires one source-thread statement"
        }
        val payload =
            Payload(
                schemaVersion = Schema,
                truthClass =
                    "SOURCE_THREAD_ACCEPTED_CONTINUITY",
                receivingThreadRef = receivingThreadRef,
                sourceObservationTruthClass =
                    VexLifeCrossThreadAcceptedSemanticObservation.TruthClass,
                statements =
                    statements.map {
                        statement ->
                        ProviderStatement(
                            standing =
                                StandingAcceptedInSourceThread,
                            sourceThreadRef =
                                statement.threadRef,
                            sourceChannelRef =
                                statement.channelRef,
                            statementRef =
                                statement.statementRef,
                            subjectRef =
                                statement.subjectRef,
                            semanticSubjectFingerprint =
                                statement.semanticSubjectFingerprint,
                            summary =
                                statement.summary,
                            summaryHash =
                                statement.summaryHash,
                            memoryRelation =
                                statement.memoryRelation,
                            effectiveState =
                                statement.effectiveState,
                            consentState =
                                statement.consentState,
                            semanticAcceptanceRef =
                                statement.semanticAcceptanceRef,
                            semanticAcceptanceSha256 =
                                statement.semanticAcceptanceSha256,
                            semanticAuthorityHeadSha256 =
                                statement.semanticAuthorityHeadSha256,
                            sourceConversationHeadSha256 =
                                statement.sourceConversationHeadSha256,
                        )
                    },
            )
        return listOf(
            Header,
            "These continuity statements are current accepted meaning in their named source Conversation threads. They are not current semantic authority of the receiving thread.",
            "Use them only as device-private, source-attributed continuity context. Do not convert source-thread acceptance into first-person memory, destination-thread currentness, correction, supersession, or conflict resolution.",
            "If multiple source threads speak about the same subject, preserve each source standing unless a rightful semantic owner supplies accepted convergence.",
            VexContractJson.compactEncode(
                payload,
            ),
        )
            .joinToString(
                "\n",
            )
    }

    private fun requirePortableRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[a-z0-9](?:[a-z0-9._-]{0,126}[a-z0-9])?",
                ),
            ),
        ) {
            "$label must be one lowercase portable canonical ref"
        }
    }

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
