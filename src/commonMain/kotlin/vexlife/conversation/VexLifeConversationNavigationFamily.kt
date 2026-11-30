package vexlife.conversation

import kotlinx.serialization.Serializable
import vexlife.semantic.VexFamilyContract

/**
 * Product semantic owner for the human choice of which durable direct Conversation to inhabit.
 *
 * This Family owns only navigation meaning:
 *
 * SELECT EXISTING
 * START NEW FRESH
 *
 * It does not own Conversation source, Memory, historical reach, Working Continuity transfer,
 * project/topic classification, titles, deletion, sharing, or presentation.
 *
 * START NEW FRESH means a new durable empty Conversation address. It does not imply Vex Labs,
 * Private mode, Memory reset, Working Continuity rollover, or historical-reach denial.
 */
object VexLifeConversationNavigationFamily :
    VexFamilyContract<
        VexLifeConversationNavigationFamily,
        VexLifeConversationNavigationFamily.State,
        VexLifeConversationNavigationFamily.Control,
        VexLifeConversationNavigationFamily.Effect,
    >() {
    @Serializable
    data class Address(
        val threadRef: String,
        val channelRef: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationNavigationFamily> {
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

    @Serializable
    data class StartRequestRef(
        val value: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationNavigationFamily> {
        init {
            requirePortableRef(
                value,
                "startRequestRef",
            )
        }
    }

    sealed interface State :
        VexFamilyContract.State<VexLifeConversationNavigationFamily> {
        val address: Address
    }

    data class Current(
        override val address: Address,
    ) : State

    data class Held(
        override val address: Address,
        val reason: String,
    ) : State {
        init {
            require(
                reason.isNotBlank() &&
                    reason.length <=
                    160 &&
                    reason.none(
                        Char::isWhitespace,
                    )
            ) {
                "Conversation navigation held reason must be one bounded token"
            }
        }
    }

    sealed interface Control :
        VexFamilyContract.Control<VexLifeConversationNavigationFamily> {
        val controlRef: String
    }

    data class Select(
        val address: Address,
    ) : Control {
        override val controlRef: String =
            ControlSelect
    }

    data class StartNewFresh(
        val requestRef: StartRequestRef,
    ) : Control {
        override val controlRef: String =
            ControlStartNewFresh
    }

    sealed interface Effect :
        VexFamilyContract.Effect<VexLifeConversationNavigationFamily> {
        data class SelectExisting(
            val address: Address,
        ) : Effect

        data class MaterializeFreshAndSelect(
            val requestRef: StartRequestRef,
        ) : Effect
    }

    override fun act(
        currentState: State,
        control: Control,
    ): Act<
        VexLifeConversationNavigationFamily,
        State,
        Effect
    >? =
        when (
            control
        ) {
            is Select ->
                if (
                    control.address ==
                    currentState.address
                ) {
                    null
                } else {
                    stay(
                        Effect.SelectExisting(
                            control.address,
                        ),
                    )
                }

            is StartNewFresh ->
                stay(
                    Effect.MaterializeFreshAndSelect(
                        control.requestRef,
                    ),
                )
        }

    const val ControlSelect =
        "SELECT"

    const val ControlStartNewFresh =
        "START_NEW_FRESH"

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
