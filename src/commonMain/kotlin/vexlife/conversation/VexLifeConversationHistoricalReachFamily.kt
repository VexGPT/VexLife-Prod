package vexlife.conversation

import kotlinx.serialization.Serializable
import vexlife.semantic.VexFamilyContract

/**
 * Product semantic owner for whether one preserved direct Conversation may be automatically reopened
 * when it is not the conversation the person is currently inhabiting.
 *
 * This Family governs historical Conversation reach only.
 *
 * EXCLUDE HISTORICAL REACH
 * != DELETE CONVERSATION
 * != HIDE FROM ARCHIVES
 * != FORGET ACCEPTED MEMORY
 * != DISABLE CURRENT CONVERSATION
 */
object VexLifeConversationHistoricalReachFamily :
    VexFamilyContract<
        VexLifeConversationHistoricalReachFamily,
        VexLifeConversationHistoricalReachFamily.State,
        VexLifeConversationHistoricalReachFamily.Control,
        VexLifeConversationHistoricalReachFamily.Effect,
    >() {
    @Serializable
    data class ThreadRef(
        val value: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationHistoricalReachFamily> {
        init {
            requirePortableRef(
                value,
                "threadRef",
            )
        }
    }

    sealed interface State :
        VexFamilyContract.State<VexLifeConversationHistoricalReachFamily> {
        val threadRef: ThreadRef
        val allowed: Boolean
    }

    data class Allowed(
        override val threadRef: ThreadRef,
    ) : State {
        override val allowed: Boolean =
            true
    }

    data class Excluded(
        override val threadRef: ThreadRef,
    ) : State {
        override val allowed: Boolean =
            false
    }

    sealed interface Control :
        VexFamilyContract.Control<VexLifeConversationHistoricalReachFamily> {
        val controlRef: String
        val threadRef: ThreadRef
    }

    data class Allow(
        override val threadRef: ThreadRef,
    ) : Control {
        override val controlRef: String =
            ControlAllow
    }

    data class Exclude(
        override val threadRef: ThreadRef,
    ) : Control {
        override val controlRef: String =
            ControlExclude
    }

    sealed interface Effect :
        VexFamilyContract.Effect<VexLifeConversationHistoricalReachFamily> {
        val threadRef: ThreadRef
        val allowed: Boolean

        data class Persist(
            override val threadRef: ThreadRef,
            override val allowed: Boolean,
        ) : Effect
    }

    override fun act(
        currentState: State,
        control: Control,
    ): Act<
        VexLifeConversationHistoricalReachFamily,
        State,
        Effect
    >? {
        if (
            currentState.threadRef !=
            control.threadRef
        ) {
            return null
        }
        val allowed =
            control is
                Allow
        if (
            currentState.allowed ==
            allowed
        ) {
            return null
        }
        return stay(
            Effect.Persist(
                threadRef = control.threadRef,
                allowed = allowed,
            ),
        )
    }

    const val ControlAllow =
        "ALLOW"

    const val ControlExclude =
        "EXCLUDE"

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
