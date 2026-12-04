package vexlife.service

import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationTitleFamily

/**
 * Read-only Product-service projection of the current Conversation navigation relationship.
 *
 * Navigation, title and historical-reach truth remain with their existing owners. This projector
 * only joins those already-observed truths for the service wire contract.
 */
internal class VexLifeConversationNavigationServiceProjection(
    private val host: VexLifeConversationServiceHost,
) {
    fun project():
        VexLifeProdServiceContract.ConversationNavigationProjection {
        val state =
            host.observeNavigation()
        val selected =
            state.address
        val addresses =
            host.addresses()

        return VexLifeProdServiceContract.ConversationNavigationProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationNavigationProjectionSchema,
            state =
                when (
                    state
                ) {
                    is VexLifeConversationNavigationFamily.Current ->
                        "CURRENT"

                    is VexLifeConversationNavigationFamily.Held ->
                        "HELD"
                },
            heldReason =
                (
                    state as?
                        VexLifeConversationNavigationFamily.Held
                    )
                    ?.reason,
            selectedThreadRef =
                selected.threadRef,
            selectedChannelRef =
                selected.channelRef,
            conversations =
                addresses.map {
                    address ->
                    VexLifeProdServiceContract.ConversationAddressProjection(
                        threadRef =
                            address.threadRef,
                        channelRef =
                            address.channelRef,
                        formedAt =
                            address.formedAt,
                        title =
                            host.titleStore
                                .read(
                                    VexLifeConversationTitleFamily.Address(
                                        threadRef =
                                            address.threadRef,
                                        channelRef =
                                            address.channelRef,
                                    ),
                                )
                                .titleOrNull,
                        addressSource =
                            address.source,
                        selected =
                            address.threadRef ==
                                selected.threadRef &&
                                address.channelRef ==
                                selected.channelRef,
                        historicalReachAllowed =
                            host.historicalReachStore
                                .read(
                                    address.threadRef,
                                )
                                .allowed,
                    )
                },
            effectsPerformed =
                false,
        )
    }
}

// [VXG RealForever]
