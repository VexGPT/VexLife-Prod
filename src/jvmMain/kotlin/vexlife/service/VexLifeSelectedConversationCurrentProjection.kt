package vexlife.service

import java.nio.file.Path
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationSelectionStore
import vexlife.memory.VexLifeConversationMemoryProviderSelection
import vexlife.memory.VexLifeMemoryContract

/**
 * Read-only current composition for the direct Conversation selected by the Product.
 *
 * This component owns no semantic truth. It joins:
 *
 * Product selection
 * -> verified canonical Conversation address
 * -> bounded canonical head coordinate
 * -> bounded Memory selection for that receiving thread
 *
 * It deliberately does not read the full Conversation transcript.
 *
 * An absent or mismatched selected source is HELD. Selection failure never falls back to the legacy
 * direct Conversation because that would make presentation/runtime state silently change semantic
 * source.
 */
internal object VexLifeSelectedConversationCurrentProjection {
    const val StateCurrent =
        "CURRENT"

    const val StateHeld =
        "HELD"

    const val ReasonSelectedSourceAbsent =
        "SELECTED_CONVERSATION_SOURCE_ABSENT"

    const val ReasonSelectedAddressMismatch =
        "SELECTED_CONVERSATION_ADDRESS_MISMATCH"

    sealed interface Projection {
        val state: String
        val selection: VexLifeConversationSelection.Address
        val effectsPerformed: Boolean
    }

    data class Current(
        override val state: String =
            StateCurrent,
        override val selection: VexLifeConversationSelection.Address,
        val addressSource: String,
        val addressFormedAt: String?,
        val conversationHeadSha256: String?,
        val priorConversationHeadSha256: String?,
        val conversationSequence: Long?,
        val memorySelection: VexLifeConversationMemoryProviderSelection.Selection,
        override val effectsPerformed: Boolean = false,
    ) : Projection

    data class Held(
        override val state: String =
            StateHeld,
        override val selection: VexLifeConversationSelection.Address,
        val reason: String,
        val observedChannelRef: String?,
        override val effectsPerformed: Boolean = false,
    ) : Projection

    fun observe(
        productHome: Path,
        memoryTokenCap: Int =
            VexLifeMemoryContract.MaximumMemoryTokens,
    ): Projection {
        val selection =
            VexLifeConversationSelectionStore(
                productHome,
            )
                .read()
        val address =
            DirectConversationAddressDirectory.resolve(
                productHome = productHome,
                threadRef = selection.threadRef,
            )
                ?: return Held(
                    selection = selection,
                    reason =
                        ReasonSelectedSourceAbsent,
                    observedChannelRef = null,
                )

        if (
            address.channelRef !=
                selection.channelRef
        ) {
            return Held(
                selection = selection,
                reason =
                    ReasonSelectedAddressMismatch,
                observedChannelRef =
                    address.channelRef,
            )
        }

        val head =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .currentHeadCoordinate()
        val memorySelection =
            VexLifeConversationMemoryProviderSelection.read(
                productHome = productHome,
                receivingThreadRef = address.threadRef,
                memoryTokenCap = memoryTokenCap,
            )

        require(
            memorySelection.receivingThreadRef ==
                address.threadRef &&
                memorySelection.memoryTokenCap ==
                memoryTokenCap &&
                !memorySelection.effectsPerformed
        ) {
            "selected Conversation Memory projection does not bind the selected receiving thread"
        }

        return Current(
            selection = selection,
            addressSource = address.source,
            addressFormedAt = address.formedAt,
            conversationHeadSha256 =
                head
                    ?.conversationHeadSha256,
            priorConversationHeadSha256 =
                head
                    ?.priorConversationHeadSha256,
            conversationSequence =
                head
                    ?.sequence,
            memorySelection =
                memorySelection,
        )
    }
}

// [VXG RealForever]
