package vexlife.conversation

import kotlinx.serialization.Serializable
import vexlife.semantic.VexFamilyContract

/**
 * Product semantic owner for one person's request to retire one whole durable direct Conversation.
 *
 * DELETE CONVERSATION
 * != SELECT CONVERSATION
 * != START NEW FRESH
 * != EXCLUDE HISTORICAL REACH
 * != DELETE ONE MESSAGE
 * != CLEAR ALL CONVERSATIONS
 * != FACTORY RESET
 *
 * This Family owns only the human meaning of retiring one exact verified Conversation address. It
 * does not discover dependency closure, move/delete source, reconcile Memory, account for shared
 * resources, rotate Companion lineage, recycle runtime state, or own presentation. No destructive
 * realization is connected at this source stage.
 */
object VexLifeConversationRetirementFamily :
    VexFamilyContract<
        VexLifeConversationRetirementFamily,
        VexLifeConversationRetirementFamily.State,
        VexLifeConversationRetirementFamily.Control,
        VexLifeConversationRetirementFamily.Effect,
    >() {
    @Serializable
    data class Address(
        val threadRef: String,
        val channelRef: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationRetirementFamily> {
        init {
            requirePortableRef(
                threadRef,
                "threadRef",
            )
            requirePortableRef(
                channelRef,
                "channelRef",
            )
        }

        fun selection(): VexLifeConversationSelection.Address =
            VexLifeConversationSelection.Address(
                threadRef = threadRef,
                channelRef = channelRef,
            )
    }

    sealed interface State :
        VexFamilyContract.State<VexLifeConversationRetirementFamily> {
        val address: Address
    }

    /** One exact Conversation address has been verified as present in the current Home/lineage. */
    data class Observed(
        override val address: Address,
    ) : State

    sealed interface Control :
        VexFamilyContract.Control<VexLifeConversationRetirementFamily> {
        val controlRef: String
        val address: Address
    }

    data class Delete(
        override val address: Address,
    ) : Control {
        override val controlRef: String =
            ControlDelete
    }

    sealed interface Effect :
        VexFamilyContract.Effect<VexLifeConversationRetirementFamily> {
        val address: Address

        data class Retire(
            override val address: Address,
        ) : Effect
    }

    override fun act(
        currentState: State,
        control: Control,
    ): Act<
        VexLifeConversationRetirementFamily,
        State,
        Effect
    >? =
        if (
            currentState.address ==
                control.address
        ) {
            stay(
                Effect.Retire(
                    control.address,
                ),
            )
        } else {
            null
        }

    const val ControlDelete =
        "DELETE_CONVERSATION"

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
}

// [VXG RealForever]
