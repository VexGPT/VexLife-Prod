package vexlife.memory

import java.nio.file.Path
import vexlife.conversation.DirectConversationAddressDirectory

/**
 * Read-only observation of accepted semantic continuity across preserved direct Conversation threads.
 *
 * This component exists because thread-local semantic authority is not Vex-wide semantic authority.
 * It enumerates verified Conversation addresses and borrows each thread's already-validated
 * [VexLifeCurrentAcceptedSemanticProjection]. It stores nothing, mutates nothing, performs no prompt
 * placement, and never chooses one thread's meaning as globally current.
 *
 * Permanent:
 *
 * THREAD_LOCAL_CURRENT != VEX_WIDE_CURRENT
 * REPEATED_SUBJECT_REF != SAME_SEMANTIC_AUTHORITY_SUBJECT
 * SAME_SUMMARY_HASH != CONVERGED_MEANING
 * OBSERVATION != MEMORY
 * OBSERVATION != SEMANTIC_ACCEPTANCE
 *
 * Current Score subject fingerprints include sourceThreadRef, while the accepted-semantic projection
 * does not expose subjectScopeRef. Therefore [RepeatedSubjectRef] means only that the same source-authored
 * subjectRef appears in accepted statements from more than one thread. A later convergence owner must
 * decide whether those meanings are compatible, correcting, superseding, scoped apart, or unrelated.
 */
internal object VexLifeCrossThreadAcceptedSemanticObservation {
    const val TruthClass =
        "CROSS_THREAD_ACCEPTED_SEMANTIC_OBSERVATION"

    data class ThreadSource(
        val threadRef: String,
        val channelRef: String,
        val projectionRef: String,
        val projectionFingerprint: String,
        val statementRefs: List<String>,
    )

    data class StatementSource(
        val threadRef: String,
        val channelRef: String,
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

    data class RepeatedSubjectRef(
        val subjectRef: String,
        val threadRefs: List<String>,
        val statementRefs: List<String>,
        val semanticSubjectFingerprints: List<String>,
        val summaryHashes: List<String>,
    )

    data class Observation(
        val truthClass: String,
        val threadSources: List<ThreadSource>,
        val statementSources: List<StatementSource>,
        val repeatedSubjectRefs: List<RepeatedSubjectRef>,
        val effectsPerformed: Boolean = false,
    )

    fun observe(
        productHome: Path,
        limit: Int = 1000,
    ): Observation {
        val addresses =
            DirectConversationAddressDirectory.list(
                productHome = productHome,
                limit = limit,
            )
        val threadSources =
            mutableListOf<ThreadSource>()
        val statementSources =
            mutableListOf<StatementSource>()

        for (
            address in
            addresses
        ) {
            val projection =
                VexLifeCurrentAcceptedSemanticProjection.read(
                    productHome = productHome,
                    threadRef = address.threadRef,
                )
            threadSources +=
                ThreadSource(
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                    projectionRef = projection.projectionRef,
                    projectionFingerprint =
                        projection.semanticFingerprint,
                    statementRefs =
                        projection.statements
                            .map(
                                VexLifeCurrentAcceptedSemanticProjection.Statement::statementRef,
                            )
                            .sorted(),
                )
            projection.statements.forEach {
                statement ->
                statementSources +=
                    StatementSource(
                        threadRef = address.threadRef,
                        channelRef = address.channelRef,
                        statementRef = statement.statementRef,
                        subjectRef = statement.subjectRef,
                        semanticSubjectFingerprint =
                            statement.semanticSubjectFingerprint,
                        summary = statement.summary,
                        summaryHash = statement.summaryHash,
                        memoryRelation = statement.memoryRelation,
                        effectiveState = statement.effectiveState,
                        consentState = statement.consentState,
                        semanticAcceptanceRef =
                            statement.semanticAcceptanceRef,
                        semanticAcceptanceSha256 =
                            statement.semanticAcceptanceSha256,
                        semanticAuthorityHeadSha256 =
                            statement.semanticAuthorityHeadSha256,
                        sourceConversationHeadSha256 =
                            statement.sourceConversationHeadSha256,
                    )
            }
        }

        val repeated =
            statementSources
                .groupBy(
                    StatementSource::subjectRef,
                )
                .mapNotNull {
                    (
                        subjectRef,
                        members,
                    ),
                    ->
                    val threadRefs =
                        members
                            .map(
                                StatementSource::threadRef,
                            )
                            .distinct()
                            .sorted()
                    if (
                        threadRefs.size <
                        2
                    ) {
                        null
                    } else {
                        RepeatedSubjectRef(
                            subjectRef = subjectRef,
                            threadRefs = threadRefs,
                            statementRefs =
                                members
                                    .map(
                                        StatementSource::statementRef,
                                    )
                                    .sorted(),
                            semanticSubjectFingerprints =
                                members
                                    .map(
                                        StatementSource::semanticSubjectFingerprint,
                                    )
                                    .distinct()
                                    .sorted(),
                            summaryHashes =
                                members
                                    .map(
                                        StatementSource::summaryHash,
                                    )
                                    .distinct()
                                    .sorted(),
                        )
                    }
                }
                .sortedBy(
                    RepeatedSubjectRef::subjectRef,
                )

        return Observation(
            truthClass = TruthClass,
            threadSources =
                threadSources
                    .sortedBy(
                        ThreadSource::threadRef,
                    ),
            statementSources =
                statementSources
                    .sortedWith(
                        compareBy(
                            StatementSource::subjectRef,
                            StatementSource::threadRef,
                            StatementSource::statementRef,
                        ),
                    ),
            repeatedSubjectRefs = repeated,
        )
    }
}

// [VXG RealForever]
