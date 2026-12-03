package vexlife.conversation

import java.nio.file.Path
import java.time.Instant

/**
 * First recovery-safe realization edge for whole-Conversation retirement.
 *
 * This owner prepares one content-free dependency receipt and then publishes RETIRED_BY_PERSON. It
 * deliberately does not move payload bytes, mutate selection, clear Memory, touch Trash, or claim
 * retirement completion. Quarantine realization later consumes the marker-bound prepared receipt.
 */
internal object VexLifeConversationRetirementOwner {
    const val StatePublished =
        "RETIREMENT_FRONTIER_PUBLISHED"
    const val StateAlreadyPublished =
        "RETIREMENT_FRONTIER_ALREADY_PUBLISHED"

    data class Result(
        val state: String,
        val effectPerformedNow: Boolean,
        val marker: VexLifeConversationRetirementFrontier.Marker,
        val planReceipt: VexLifeConversationRetirementFrontier.PlanReceipt,
    )

    fun beginNonSelected(
        productHome: Path,
        plan: VexLifeConversationRetirementPlan.Plan,
        effect: VexLifeConversationRetirementFamily.Effect.Retire,
        runtimeTurnState: VexLifeConversationTurnFamily.State,
        instanceRef: String,
        retirementRef: String,
        retiredAt: Instant = Instant.now(),
    ): Result {
        require(
            effect.address ==
                plan.scope.address
        ) {
            "Conversation retirement Effect differs from the exact planned Conversation"
        }

        val expectedReceipt =
            VexLifeConversationRetirementFrontier.formPlanReceipt(
                plan,
            )
        val existing =
            VexLifeConversationRetirementFrontier.readCurrent(
                productHome = productHome,
                threadRef =
                    plan.scope.address.threadRef,
            )
        if (
            existing !=
            null
        ) {
            require(
                existing.retirementRef ==
                    retirementRef &&
                    existing.homeRef ==
                    plan.scope.homeIdentity.homeRef &&
                    existing.deviceRef ==
                    plan.scope.homeIdentity.deviceRef &&
                    existing.companionLineageRef ==
                    plan.scope.homeIdentity.companionLineageRef &&
                    existing.threadRef ==
                    plan.scope.address.threadRef &&
                    existing.channelRef ==
                    plan.scope.address.channelRef &&
                    existing.sourceConversationHeadSha256 ==
                    plan.scope.currentConversationHeadSha256 &&
                    existing.planRef ==
                    expectedReceipt.planRef &&
                    existing.planSha256 ==
                    expectedReceipt.planSha256
            ) {
                "Conversation already has a different retirement frontier"
            }
            val persisted =
                requireNotNull(
                    VexLifeConversationRetirementFrontier.readPlanReceipt(
                        productHome = productHome,
                        marker = existing,
                    ),
                ) {
                    "published Conversation retirement frontier lost its prepared plan receipt"
                }
            require(
                persisted ==
                    expectedReceipt
            ) {
                "published Conversation retirement frontier binds a different prepared closure"
            }
            return Result(
                state =
                    StateAlreadyPublished,
                effectPerformedNow = false,
                marker = existing,
                planReceipt = persisted,
            )
        }

        require(
            runtimeTurnState ==
                VexLifeConversationTurnFamily.Ready
        ) {
            "Conversation retirement frontier requires runtime turn state READY"
        }
        require(
            !plan.scope.selected
        ) {
            "selected Conversation retirement requires replacement-selection transaction first"
        }
        require(
            plan.writerCustody.state ==
                "IDLE" &&
                !plan.writerCustody.recoveryRequired
        ) {
            "Conversation retirement frontier requires one idle durable thread writer"
        }
        require(
            !plan.destructiveRealizationAdmitted &&
                !plan.effectsPerformed
        ) {
            "read-only Conversation retirement plan must not already claim destructive effects"
        }

        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef =
                    plan.scope.address.threadRef,
                channelRef =
                    plan.scope.address.channelRef,
            )

        return store.withWriterLease(
            instanceRef =
                instanceRef,
        ) {
            val observed =
                VexLifeConversationRetirementPlan.form(
                    productHome = productHome,
                    address =
                        plan.scope.address,
                )
            require(
                observed.writerCustody.state ==
                    "ACTIVE" &&
                    observed.writerCustody.instanceRef ==
                    instanceRef &&
                    !observed.writerCustody.recoveryRequired
            ) {
                "Conversation retirement did not acquire exact durable writer custody"
            }
            require(
                observed.copy(
                    writerCustody =
                        plan.writerCustody,
                ) ==
                    plan
            ) {
                "Conversation retirement plan changed before frontier publication"
            }

            val prepared =
                VexLifeConversationRetirementFrontier.preparePlanReceipt(
                    productHome = productHome,
                    receipt =
                        expectedReceipt,
                )
            val marker =
                VexLifeConversationRetirementFrontier.form(
                    plan = plan,
                    planReceipt =
                        prepared,
                    retirementRef =
                        retirementRef,
                    retiredAt =
                        retiredAt,
                )
            val published =
                VexLifeConversationRetirementFrontier.publish(
                    productHome = productHome,
                    marker = marker,
                )

            Result(
                state =
                    StatePublished,
                effectPerformedNow = true,
                marker = published,
                planReceipt = prepared,
            )
        }
    }
}

// [VXG RealForever]
