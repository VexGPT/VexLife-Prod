package vexlife.conversation

import java.nio.file.Path
import kotlinx.serialization.Serializable
import vexlife.continuity.VexLifeContinuity
import vexlife.home.VexLifeProdHomeFiles

/**
 * Read-only verified scope for one whole-Conversation retirement request.
 *
 * This component owns no retirement meaning and performs no effects. It binds the current canonical
 * Home/Companion generation, one verified Conversation address, its current head coordinate,
 * Product selection and existing canonical continuity coordinates into one source-readable value.
 *
 * It deliberately does not discover dependent owners yet. Historical Reach, Working Continuity,
 * Working Focus, locator generations, accepted semantic Memory and shared artifacts remain separate
 * owner questions for the later retirement-plan composition step.
 */
internal object VexLifeConversationRetirementScope {
    /**
     * Thread-local canonical coordinates only; retained Home/runtime/service substrate stays out.
     */
    @Serializable
    data class CanonicalSources(
        val conversationRoot: String,
        val contextRoot: String,
        val scoreRoot: String,
        val dailyMemoryRoot: String,
    )

    @Serializable
    data class Current(
        val homeIdentity: VexLifeContinuity.HomeIdentity,
        val address: VexLifeConversationRetirementFamily.Address,
        val addressSource: String,
        val addressFormedAt: String?,
        val currentConversationHeadSha256: String?,
        val priorConversationHeadSha256: String?,
        val conversationSequence: Long?,
        val selected: Boolean,
        val canonicalSources: CanonicalSources,
        val effectsPerformed: Boolean = false,
    )

    fun observe(
        productHome: Path,
        address: VexLifeConversationRetirementFamily.Address,
    ): Current {
        val currentHome =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    productHome,
                ),
            ) {
                "Conversation retirement scope requires one current canonical VexLife Home"
            }
        val verifiedAddress =
            requireNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = productHome,
                    threadRef = address.threadRef,
                ),
            ) {
                "Conversation retirement scope requires one verified Conversation source"
            }
        require(
            verifiedAddress.channelRef ==
                address.channelRef,
        ) {
            "Conversation retirement address differs from the canonical thread/channel source"
        }

        val homeIdentity =
            VexLifeContinuity.HomeIdentity(
                homeRef = currentHome.manifest.homeRef,
                familyRef = currentHome.manifest.familyRef,
                deviceRef = currentHome.manifest.currentDeviceRef,
                companionLineageRef = currentHome.manifest.currentCompanionLineageRef,
            )
        val currentHead =
            DirectConversationStore(
                productHome = productHome,
                threadRef = verifiedAddress.threadRef,
                channelRef = verifiedAddress.channelRef,
            )
                .currentHeadCoordinate()
        val selectedAddress =
            VexLifeConversationSelectionStore(
                productHome,
            )
                .read()

        val coordinates =
            VexLifeContinuity.coordinates(
                identity = homeIdentity,
                threadRef = address.threadRef,
            )

        return Current(
            homeIdentity = homeIdentity,
            address = address,
            addressSource = verifiedAddress.source,
            addressFormedAt = verifiedAddress.formedAt,
            currentConversationHeadSha256 =
                currentHead
                    ?.conversationHeadSha256,
            priorConversationHeadSha256 =
                currentHead
                    ?.priorConversationHeadSha256,
            conversationSequence =
                currentHead
                    ?.sequence,
            selected =
                selectedAddress ==
                    address.selection(),
            canonicalSources =
                CanonicalSources(
                    conversationRoot = coordinates.conversationRoot,
                    contextRoot = coordinates.contextRoot,
                    scoreRoot = coordinates.scoreRoot,
                    dailyMemoryRoot = coordinates.dailyMemoryRoot,
                ),
        )
    }
}

// [VXG RealForever]
