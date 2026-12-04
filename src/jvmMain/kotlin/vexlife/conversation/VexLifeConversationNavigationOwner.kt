package vexlife.conversation

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.home.VexLifeProdHomeFiles

/**
 * Product realization owner for [VexLifeConversationNavigationFamily] Effects.
 *
 * This owner may:
 * - select one already-materialized direct Conversation address;
 * - materialize one deterministic fresh empty direct Conversation address and select it.
 *
 * It does not append Conversation messages, move Memory/Score/Daily state, transfer Working
 * Continuity, enable historical reach, form titles/projects/topics, or touch presentation.
 */
@DirectPersonalCompanionExperienceRef(
    DirectPersonalCompanionExperienceEdge.ARCHIVES_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.FRESH_CONVERSATION_READY,
    DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION,
)
internal object VexLifeConversationNavigationOwner {
    const val HeldSourceAbsent =
        "SELECTED_CONVERSATION_SOURCE_ABSENT"

    const val HeldAddressMismatch =
        "SELECTED_CONVERSATION_ADDRESS_MISMATCH"

    data class Result(
        val priorState: VexLifeConversationNavigationFamily.State,
        val effect: VexLifeConversationNavigationFamily.Effect?,
        val currentState: VexLifeConversationNavigationFamily.State,
        val sourceMutationPerformed: Boolean,
        val selectionMutationPerformed: Boolean,
    )

    fun observe(
        productHome: Path,
    ): VexLifeConversationNavigationFamily.State {
        val selected =
            VexLifeConversationSelectionStore(
                productHome,
            )
                .read()
        val selectedAddress =
            VexLifeConversationNavigationFamily.Address(
                threadRef = selected.threadRef,
                channelRef = selected.channelRef,
            )
        val source =
            DirectConversationAddressDirectory.resolve(
                productHome = productHome,
                threadRef = selected.threadRef,
            )
                ?: return VexLifeConversationNavigationFamily.Held(
                    address = selectedAddress,
                    reason = HeldSourceAbsent,
                )

        return if (
            source.channelRef ==
                selected.channelRef
        ) {
            VexLifeConversationNavigationFamily.Current(
                address = selectedAddress,
            )
        } else {
            VexLifeConversationNavigationFamily.Held(
                address = selectedAddress,
                reason = HeldAddressMismatch,
            )
        }
    }

    fun realize(
        productHome: Path,
        control: VexLifeConversationNavigationFamily.Control,
        formedAt: Instant = Instant.now(),
    ): Result {
        val prior =
            observe(
                productHome,
            )
        val act =
            VexLifeConversationNavigationFamily.resolve(
                currentState = prior,
                control = control,
            )
                ?: return Result(
                    priorState = prior,
                    effect = null,
                    currentState = prior,
                    sourceMutationPerformed = false,
                    selectionMutationPerformed = false,
                )
        val effect =
            requireNotNull(
                act.effect,
            ) {
                "Conversation navigation Act requires one realization Effect"
            }

        return when (
            effect
        ) {
            is VexLifeConversationNavigationFamily.Effect.SelectExisting ->
                selectExisting(
                    productHome = productHome,
                    prior = prior,
                    effect = effect,
                )

            is VexLifeConversationNavigationFamily.Effect.MaterializeFreshAndSelect ->
                materializeFreshAndSelect(
                    productHome = productHome,
                    prior = prior,
                    effect = effect,
                    formedAt = formedAt,
                )
        }
    }

    private fun selectExisting(
        productHome: Path,
        prior: VexLifeConversationNavigationFamily.State,
        effect: VexLifeConversationNavigationFamily.Effect.SelectExisting,
    ): Result {
        val target =
            effect.address
                .selection()
        val source =
            requireNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = productHome,
                    threadRef = target.threadRef,
                ),
            ) {
                "selected Conversation source does not exist"
            }
        require(
            source.channelRef ==
                target.channelRef
        ) {
            "selected Conversation channel differs from canonical address"
        }

        val selectionStore =
            VexLifeConversationSelectionStore(
                productHome,
            )
        val before =
            selectionStore.read()
        selectionStore.select(
            target,
        )
        val current =
            observe(
                productHome,
            )
        require(
            current is
                VexLifeConversationNavigationFamily.Current &&
                current.address ==
                effect.address
        ) {
            "Conversation selection did not converge to the exact requested address"
        }

        return Result(
            priorState = prior,
            effect = effect,
            currentState = current,
            sourceMutationPerformed = false,
            selectionMutationPerformed =
                before !=
                    target,
        )
    }

    private fun materializeFreshAndSelect(
        productHome: Path,
        prior: VexLifeConversationNavigationFamily.State,
        effect: VexLifeConversationNavigationFamily.Effect.MaterializeFreshAndSelect,
        formedAt: Instant,
    ): Result {
        val target =
            freshAddress(
                productHome = productHome,
                requestRef = effect.requestRef,
            )
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = target.threadRef,
                channelRef = target.channelRef,
            )
        val beforeAddress =
            store.readMaterializedAddress()
        store.withWriterLease(
            instanceRef =
                "instance.vexlife-prod.conversation-navigation." +
                    freshSuffix(
                        productHome = productHome,
                        requestRef = effect.requestRef,
                    ),
        ) {
            materializeAddress(
                formedAt = formedAt,
            )
        }

        val selectionStore =
            VexLifeConversationSelectionStore(
                productHome,
            )
        val beforeSelection =
            selectionStore.read()
        selectionStore.select(
            target.selection(),
        )

        val current =
            observe(
                productHome,
            )
        require(
            current is
                VexLifeConversationNavigationFamily.Current &&
                current.address ==
                target
        ) {
            "fresh Conversation did not converge to the exact materialized address"
        }

        return Result(
            priorState = prior,
            effect = effect,
            currentState = current,
            sourceMutationPerformed =
                beforeAddress ==
                    null,
            selectionMutationPerformed =
                beforeSelection !=
                    target.selection(),
        )
    }

    internal fun freshAddress(
        productHome: Path,
        requestRef: VexLifeConversationNavigationFamily.StartRequestRef,
    ): VexLifeConversationNavigationFamily.Address {
        val suffix =
            freshSuffix(
                productHome = productHome,
                requestRef = requestRef,
            )
        return VexLifeConversationNavigationFamily.Address(
            threadRef =
                "thread.self-development.conversation." +
                    suffix,
            channelRef =
                "channel.self-development.companion." +
                    suffix,
        )
    }

    private fun freshSuffix(
        productHome: Path,
        requestRef: VexLifeConversationNavigationFamily.StartRequestRef,
    ): String {
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    productHome,
                ),
            ) {
                "Conversation navigation requires one current canonical VexLife Home"
            }
        return sha256(
            listOf(
                "vexlife-prod.direct-conversation-start/v1",
                current.manifest.homeRef,
                current.manifest.currentCompanionLineageRef,
                requestRef.value,
            )
                .joinToString(
                    "\n",
                ),
        )
            .take(
                32,
            )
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
