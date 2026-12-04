package vexlife.service

import java.nio.file.Path
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.companion.VexLifePromptPreparation
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.VexLifeConversationExecutionGate
import vexlife.conversation.VexLifeConversationHistoricalReachStore
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationNavigationOwner
import vexlife.conversation.VexLifeConversationRetirementExecution
import vexlife.conversation.VexLifeConversationSelection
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
    private val navigationObservationCounter =
        AtomicLong(
            0,
        )

    private val mutableNavigationObservationRevision =
        MutableStateFlow(
            0L,
        )

    val navigationObservationRevision: StateFlow<Long> =
        mutableNavigationObservationRevision.asStateFlow()

    fun publishNavigationObservation() {
        mutableNavigationObservationRevision.value =
            navigationObservationCounter.incrementAndGet()
    }

    private val conversationObservationCounter =
        AtomicLong(
            0,
        )

    private val mutableConversationObservationRevision =
        MutableStateFlow(
            0L,
        )

    val conversationObservationRevision: StateFlow<Long> =
        mutableConversationObservationRevision.asStateFlow()

    fun publishConversationObservation() {
        mutableConversationObservationRevision.value =
            conversationObservationCounter.incrementAndGet()
    }

    val turnHost =
        VexLifeConversationTurnServiceHost(
            promptPreparation = promptPreparation,
            followUpReadiness = followUpReadiness,
        )

    val retirementExecution =
        VexLifeConversationRetirementExecution(
            productHome = productHome,
            attachmentDraft = attachmentDraft,
            executionGate = executionGate,
            onCompleted = ::publishNavigationObservation,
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
            publishNavigationObservation()
        }
        return result
    }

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
