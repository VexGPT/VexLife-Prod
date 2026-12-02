package vexlife.conversation

import kotlinx.serialization.Serializable
import vexlife.semantic.VexFamilyContract

/**
 * Product semantic owner for the human title of one exact direct Conversation.
 *
 * A title is optional descriptive metadata for the Conversation. It does not rename thread/channel
 * identity, select a Conversation, change historical reach, or authorize retirement.
 */
object VexLifeConversationTitleFamily :
    VexFamilyContract<
        VexLifeConversationTitleFamily,
        VexLifeConversationTitleFamily.State,
        VexLifeConversationTitleFamily.Control,
        VexLifeConversationTitleFamily.Effect,
    >() {
    const val MaximumTitleCharacters = 120

    @Serializable
    data class Address(
        val threadRef: String,
        val channelRef: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationTitleFamily> {
        init {
            requirePortableRef(threadRef, "threadRef")
            requirePortableRef(channelRef, "channelRef")
        }
    }

    @Serializable
    data class Title(
        val value: String,
    ) : VexFamilyContract.Parameter<VexLifeConversationTitleFamily> {
        init {
            require(
                value.isNotBlank() &&
                    value == value.trim() &&
                    value.length <= MaximumTitleCharacters &&
                    value.all { it.code !in 0..31 && it.code != 127 },
            ) {
                "Conversation title must be one trimmed, non-empty, bounded human label"
            }
        }
    }

    sealed interface State :
        VexFamilyContract.State<VexLifeConversationTitleFamily> {
        val address: Address
        val titleOrNull: Title?
    }

    data class Untitled(
        override val address: Address,
    ) : State {
        override val titleOrNull: Title? = null
    }

    data class Titled(
        override val address: Address,
        val title: Title,
    ) : State {
        override val titleOrNull: Title = title
    }

    sealed interface Control :
        VexFamilyContract.Control<VexLifeConversationTitleFamily> {
        val controlRef: String
        val address: Address
    }

    data class Rename(
        override val address: Address,
        val title: Title,
    ) : Control {
        override val controlRef: String = ControlRename
    }

    data class Clear(
        override val address: Address,
    ) : Control {
        override val controlRef: String = ControlClear
    }

    sealed interface Effect :
        VexFamilyContract.Effect<VexLifeConversationTitleFamily> {
        val address: Address

        data class Persist(
            override val address: Address,
            val titleOrNull: Title?,
        ) : Effect
    }

    override fun act(
        currentState: State,
        control: Control,
    ): Act<
        VexLifeConversationTitleFamily,
        State,
        Effect
    >? {
        if (currentState.address != control.address) {
            return null
        }
        val desired =
            when (control) {
                is Rename -> control.title
                is Clear -> null
            }
        if (currentState.titleOrNull == desired) {
            return null
        }
        return stay(
            Effect.Persist(
                address = control.address,
                titleOrNull = desired,
            ),
        )
    }

    const val ControlRename = "RENAME"
    const val ControlClear = "CLEAR_TITLE"

    val ControlRefs =
        setOf(
            ControlRename,
            ControlClear,
        )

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
