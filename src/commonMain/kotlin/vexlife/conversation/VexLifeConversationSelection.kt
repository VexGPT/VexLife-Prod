package vexlife.conversation

import kotlinx.serialization.Serializable

/**
 * The Product's currently selected durable Conversation address.
 *
 * This relationship answers only which canonical direct Conversation the Product should project and
 * serve when a human chooses among preserved conversations. It does not create Conversation source,
 * own messages, move Working Continuity, select Memory, classify a project/topic, or authorize
 * historical reach.
 *
 * Permanent:
 *
 * SELECTION != CONVERSATION
 * SELECTION != THREAD EXISTENCE
 * SELECTION != MEMORY
 * SELECTION != WORKING CONTINUITY
 * SELECTION != PROJECT / SUBJECT / TIME FILTER
 */
object VexLifeConversationSelection {
    @Serializable
    data class Address(
        val threadRef: String,
        val channelRef: String,
    ) {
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
    }

    val LegacyDirect =
        Address(
            threadRef =
                DirectConversationIdentity.ThreadRef,
            channelRef =
                DirectConversationIdentity.ChannelRef,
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
