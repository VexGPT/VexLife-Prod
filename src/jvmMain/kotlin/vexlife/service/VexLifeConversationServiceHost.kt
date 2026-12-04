package vexlife.service

import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.companion.VexLifePromptPreparation
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationExecutionGate
import vexlife.conversation.VexLifeConversationHistoricalReachStore
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationNavigationOwner
import vexlife.conversation.VexLifeConversationRetirementExecution
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationTitleFamily
import vexlife.conversation.VexLifeConversationTitleStore

/**
 * Service-lifetime construction container for the existing Conversation relationships.
 *
 * This host does not own Conversation semantic State. It keeps the exact service-side realizations
 * that share one Product Home and process lifetime discoverable together:
 *
 * - Turn sustained custody;
 * - whole-Conversation retirement execution;
 * - title persistence realization;
 * - historical-reach persistence realization;
 * - navigation observation/realization through the existing Navigation owner.
 *
 * Family meaning, durable Conversation content, Memory, provider/runtime and presentation remain
 * independently owned.
 */
internal class VexLifeConversationServiceHost(
    private val productHome: Path,
    attachmentDraft: VexLifeAttachmentDraftRuntime,
    executionGate: VexLifeConversationExecutionGate,
    promptPreparation: VexLifePromptPreparation?,
    followUpReadiness:
        (active: Boolean) -> VexLifeProdServiceContract.FollowUpReadinessProjection,
) {
    val turnHost =
        VexLifeConversationTurnServiceHost(
            promptPreparation = promptPreparation,
            followUpReadiness = followUpReadiness,
        )

    val titleStore =
        VexLifeConversationTitleStore(
            productHome,
        )

    val historicalReachStore =
        VexLifeConversationHistoricalReachStore(
            productHome,
        )

    fun observeNavigation():
        VexLifeConversationNavigationFamily.State =
        VexLifeConversationNavigationOwner.observe(
            productHome,
        )

    fun addresses():
        List<DirectConversationAddressDirectory.Binding> =
        DirectConversationAddressDirectory.list(
            productHome,
        )

    fun address(
        threadRef: String,
    ): DirectConversationAddressDirectory.Binding? =
        DirectConversationAddressDirectory.resolve(
            productHome = productHome,
            threadRef = threadRef,
        )

    fun navigationProjection():
        VexLifeProdServiceContract.ConversationNavigationProjection {
        val state =
            observeNavigation()
        val selected =
            state.address
        val addresses =
            addresses()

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
                            titleStore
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
                            historicalReachStore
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

    private val mutableNavigationProjections =
        MutableStateFlow(
            navigationProjection(),
        )

    val navigationProjections:
        StateFlow<VexLifeProdServiceContract.ConversationNavigationProjection> =
        mutableNavigationProjections.asStateFlow()

    fun publishNavigationProjection() {
        mutableNavigationProjections.value =
            navigationProjection()
    }

    private fun conversationChangeProjection():
        VexLifeProdServiceContract.ConversationChangeProjection {
        val selected =
            observeNavigation()
                .address
        val head =
            DirectConversationStore(
                productHome = productHome,
                threadRef = selected.threadRef,
                channelRef = selected.channelRef,
            )
                .currentHeadCoordinate()

        return VexLifeProdServiceContract.ConversationChangeProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationChangeProjectionSchema,
            threadRef =
                selected.threadRef,
            channelRef =
                selected.channelRef,
            currentConversationHeadSha256 =
                head
                    ?.conversationHeadSha256,
            priorConversationHeadSha256 =
                head
                    ?.priorConversationHeadSha256,
            currentConversationSequence =
                head
                    ?.sequence,
        )
    }

    private val mutableConversationChanges =
        MutableStateFlow(
            conversationChangeProjection(),
        )

    val conversationChanges:
        StateFlow<VexLifeProdServiceContract.ConversationChangeProjection> =
        mutableConversationChanges.asStateFlow()

    fun publishConversationChange() {
        mutableConversationChanges.value =
            conversationChangeProjection()
    }

    val retirementExecution =
        VexLifeConversationRetirementExecution(
            productHome = productHome,
            attachmentDraft = attachmentDraft,
            executionGate = executionGate,
            onCompleted = ::publishNavigationProjection,
        )

    fun realizeNavigation(
        control: VexLifeConversationNavigationFamily.Control,
    ): VexLifeConversationNavigationOwner.Result {
        val result =
            VexLifeConversationNavigationOwner.realize(
                productHome = productHome,
                control = control,
            )
        if (
            result.sourceMutationPerformed ||
            result.selectionMutationPerformed
        ) {
            publishNavigationProjection()
            publishConversationChange()
        }
        return result
    }

    fun retirementFrontier(
        threadRef: String,
    ): vexlife.conversation.VexLifeConversationRetirementFrontier.Marker? =
        vexlife.conversation.VexLifeConversationRetirementFrontier.readCurrent(
            productHome = productHome,
            threadRef = threadRef,
        )

    fun selectedAddressOrNull():
        VexLifeConversationSelection.Address? =
        when (
            val state =
                observeNavigation()
        ) {
            is VexLifeConversationNavigationFamily.Current ->
                state.address.selection()

            is VexLifeConversationNavigationFamily.Held ->
                null
        }
}

// [VXG RealForever]
