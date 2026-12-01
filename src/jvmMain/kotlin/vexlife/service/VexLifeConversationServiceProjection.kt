package vexlife.service

import java.nio.file.Path
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationContract
import vexlife.conversation.VexLifeConversationSelection

/**
 * Read-only Product service projection of canonical Conversation history.
 *
 * Conversation owns exact event words/lineage. Local Artifact RequestBinding owns which resources
 * were sent with a REQUEST. This projector composes those existing truths for the local service
 * without mutating either owner or inspecting artifact bytes/projections during timeline formation.
 */
object VexLifeConversationServiceProjection {
    fun observe(
        productHome: Path,
        address: VexLifeConversationSelection.Address =
            VexLifeConversationSelection.LegacyDirect,
    ): VexLifeProdServiceContract.ConversationProjection {
        val snapshot =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .current()
        val sentResources =
            VexLifeSentResourceReview(
                productHome = productHome,
                address = address,
            )

        return VexLifeProdServiceContract.ConversationProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationProjectionSchema,
            projectRef = DirectConversationIdentity.ProjectRef,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
            currentConversationHeadSha256 =
                snapshot.head
                    ?.conversationHeadSha256,
            messages =
                messagesProjection(
                    events = snapshot.canonicalEvents,
                    sentResources = sentResources,
                ),
            abandonedAttemptCount =
                snapshot.abandonedAttempts.size,
            effectsPerformed = false,
        )
    }

    internal fun observeWindow(
        productHome: Path,
        address: VexLifeConversationSelection.Address =
            VexLifeConversationSelection.LegacyDirect,
        maxCompletedTurns: Int,
        before: DirectConversationStore.CompletedTurnCoordinate? = null,
    ): VexLifeProdServiceContract.ConversationWindowProjection {
        require(
            maxCompletedTurns in
                1..VexLifeProdServiceContract.ConversationWindowMaximumCompletedTurns,
        ) {
            "Conversation window completed-turn limit is outside the admitted range"
        }
        val window =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .readConversationWindow(
                    maxCompletedTurns = maxCompletedTurns,
                    before = before,
                )
        val sentResources =
            VexLifeSentResourceReview(
                productHome = productHome,
                address = address,
            )

        return VexLifeProdServiceContract.ConversationWindowProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationWindowProjectionSchema,
            projectRef =
                DirectConversationIdentity.ProjectRef,
            threadRef =
                address.threadRef,
            channelRef =
                address.channelRef,
            currentConversationHeadSha256 =
                window.currentHead
                    ?.conversationHeadSha256,
            messages =
                messagesProjection(
                    events = window.events,
                    sentResources = sentResources,
                ),
            oldestReturned =
                window.oldestReturned
                    ?.let(
                        ::coordinateProjection,
                    ),
            newestReturned =
                window.newestReturned
                    ?.let(
                        ::coordinateProjection,
                    ),
            hasOlder =
                window.hasOlder,
            exactEventFileReadCount =
                window.exactEventFileReadCount,
            exactHeadFileReadCount =
                window.exactHeadFileReadCount,
            exactContextFileReadCount =
                window.exactContextFileReadCount,
            wholeHistoryEventEnumerationPerformed =
                window.wholeHistoryEventEnumerationPerformed,
            effectsPerformed =
                false,
        )
    }

    private fun coordinateProjection(
        coordinate: DirectConversationStore.CompletedTurnCoordinate,
    ): VexLifeProdServiceContract.ConversationCompletedTurnCoordinateProjection =
        VexLifeProdServiceContract.ConversationCompletedTurnCoordinateProjection(
            conversationHeadSha256 =
                coordinate.conversationHeadSha256,
            turnRef =
                coordinate.turnRef,
            responseSequence =
                coordinate.responseSequence,
        )

    private fun messagesProjection(
        events: List<DirectConversationStore.Event>,
        sentResources: VexLifeSentResourceReview,
    ): List<VexLifeProdServiceContract.ConversationMessage> =
        events.map {
            event ->
            val role =
                when (
                    event.eventKind
                ) {
                    VexLifeConversationContract.RequestKind ->
                        "human"

                    VexLifeConversationContract.ResponseKind ->
                        "vex"

                    else ->
                        error(
                            "canonical direct Conversation contains unsupported event kind",
                        )
                }

            val resourceObservation =
                if (
                    role ==
                        "human"
                ) {
                    sentResources.observeTimelineResources(
                        event,
                    )
                } else {
                    VexLifeSentResourceReview.TimelineObservation.Available(
                        emptyList(),
                    )
                }

            VexLifeProdServiceContract.ConversationMessage(
                eventRef = event.eventRef,
                eventSha256 = event.eventSha256,
                messageRef = event.messageRef,
                turnRef = event.turnRef,
                role = role,
                content = event.content,
                sequence = event.sequence,
                formedAt = event.formedAt,
                model = event.model,
                resources =
                    when (
                        resourceObservation
                    ) {
                        is VexLifeSentResourceReview.TimelineObservation.Available ->
                            resourceObservation.resources

                        VexLifeSentResourceReview.TimelineObservation.Unavailable ->
                            emptyList()
                    },
                resourceHistoryState =
                    when (
                        resourceObservation
                    ) {
                        is VexLifeSentResourceReview.TimelineObservation.Available ->
                            VexLifeProdServiceContract.ConversationResourceHistoryState.AVAILABLE

                        VexLifeSentResourceReview.TimelineObservation.Unavailable ->
                            VexLifeProdServiceContract.ConversationResourceHistoryState.UNAVAILABLE
                    },
            )
        }
}

// [VXG RealForever]
