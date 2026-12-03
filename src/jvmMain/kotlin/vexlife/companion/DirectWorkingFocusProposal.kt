package vexlife.companion

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.capability.VexLifeWorkingFocusDefinitions
import vexlife.contract.VexContractJson
import vexlife.continuity.VexLifeWorkingFocus
import vexlife.continuity.VexLifeWorkingFocusOwner

/**
 * Post-completion bridge from one accepted model proposal to the existing Working Focus owner.
 *
 * Proposal acceptance happens inside a provider turn without mutating Working Focus. Only after the
 * Conversation response/head is durable may this bridge revalidate the exact prompt-bound focus
 * observation and ask the existing owner to currentize the proposal. Failure here never changes the
 * already-completed Conversation turn.
 */
internal object DirectWorkingFocusProposal {
    const val CauseOwnerRef =
        "owner.vexlife-prod.direct-working-focus-proposal.001"

    @Serializable
    private data class CompletedTurnBinding(
        val schemaVersion: String =
            "vexlife-prod.working-focus-completed-turn-binding/v1",
        val proposalRef: String,
        val lineageRef: String,
        val threadRef: String,
        val requestEventRef: String,
        val responseEventRef: String,
        val conversationHeadSha256: String,
    )

    data class Prepared(
        val proposal: VexLifeWorkingFocusDefinitions.Proposal,
        val lineageRef: String,
        val threadRef: String,
        val requestEventRef: String,
        val responseEventRef: String,
        val conversationHeadSha256: String,
        val observedFocus: DirectWorkingFocus.Observation,
        val completedTurnBindingRef: String,
    )

    fun prepare(
        proposal: VexLifeWorkingFocusDefinitions.Proposal,
        lineageRef: String,
        threadRef: String,
        requestEventRef: String,
        responseEventRef: String,
        conversationHeadSha256: String,
        observedFocus: DirectWorkingFocus.Observation,
    ): Prepared {
        require(
            conversationHeadSha256.matches(
                Regex(
                    "[0-9a-f]{64}",
                ),
            ),
        ) {
            "Working Focus proposal requires one exact completed Conversation head"
        }
        val binding =
            CompletedTurnBinding(
                proposalRef =
                    proposal.proposalRef,
                lineageRef =
                    lineageRef,
                threadRef =
                    threadRef,
                requestEventRef =
                    requestEventRef,
                responseEventRef =
                    responseEventRef,
                conversationHeadSha256 =
                    conversationHeadSha256,
            )
        return Prepared(
            proposal =
                proposal,
            lineageRef =
                lineageRef,
            threadRef =
                threadRef,
            requestEventRef =
                requestEventRef,
            responseEventRef =
                responseEventRef,
            conversationHeadSha256 =
                conversationHeadSha256,
            observedFocus =
                observedFocus,
            completedTurnBindingRef =
                "binding.vexlife-prod.working-focus-completed-turn." +
                    sha256(
                        VexContractJson.canonicalEncode(
                            binding,
                        ),
                    ),
        )
    }

    fun commitAfterCompletedTurn(
        productHome: Path,
        prepared: Prepared,
        formedAt: Instant,
    ): VexLifeWorkingFocusOwner.MutationResult {
        DirectWorkingFocus.requireCurrent(
            productHome =
                productHome,
            lineageRef =
                prepared.lineageRef,
            threadRef =
                prepared.threadRef,
            expected =
                prepared.observedFocus,
        )

        val owner =
            VexLifeWorkingFocusOwner(
                productHome,
            )

        return when (
            val proposal =
                prepared.proposal
        ) {
            is VexLifeWorkingFocusDefinitions.Proposal.Hold -> {
                require(
                    prepared.observedFocus.standing !=
                        DirectWorkingFocus.CurrentStanding.DISPLACED,
                ) {
                    "Working Focus proposal cannot replace a displaced focus"
                }
                val priorRevisionRefOrNull =
                    if (
                        !proposal.replaceCurrent &&
                        prepared.observedFocus.standing ==
                            DirectWorkingFocus.CurrentStanding.ACTIVE
                    ) {
                        requireNotNull(
                            prepared.observedFocus.revisionRefOrNull,
                        )
                    } else {
                        null
                    }

                owner.setCurrent(
                    draft =
                        VexLifeWorkingFocus.Draft(
                            lineageRef =
                                prepared.lineageRef,
                            threadRef =
                                prepared.threadRef,
                            formationRef =
                                proposal.proposalRef,
                            priorRevisionRefOrNull =
                                priorRevisionRefOrNull,
                            subjectScopeRefs =
                                listOf(
                                    prepared.threadRef,
                                ),
                            objective =
                                proposal.objective,
                            currentQuestionOrNull =
                                proposal.currentQuestionOrNull,
                            retainedRelationships =
                                emptyList(),
                            openEdges =
                                emptyList(),
                            nextProbeOrNull =
                                proposal.nextProbeOrNull,
                            sourceBindingRefs =
                                listOf(
                                    prepared.completedTurnBindingRef,
                                ),
                            sourceRefs =
                                listOf(
                                    prepared.requestEventRef,
                                    prepared.responseEventRef,
                                ),
                        ),
                    formedAt =
                        formedAt,
                )
            }

            is VexLifeWorkingFocusDefinitions.Proposal.Clear -> {
                require(
                    prepared.observedFocus.standing ==
                        DirectWorkingFocus.CurrentStanding.ACTIVE,
                ) {
                    "Working Focus clear proposal requires current ACTIVE focus"
                }
                owner.clear(
                    lineageRef =
                        prepared.lineageRef,
                    threadRef =
                        prepared.threadRef,
                    causeOwnerRef =
                        CauseOwnerRef,
                    causeRef =
                        proposal.proposalRef,
                    causeBindingRefs =
                        listOf(
                            prepared.completedTurnBindingRef,
                        ),
                    formedAt =
                        formedAt,
                )
            }
        }
    }

    private fun sha256(
        value: String,
    ): String =
        MessageDigest.getInstance(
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
                    it,
                )
            }
}

// [VXG RealForever]
