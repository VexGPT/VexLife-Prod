package vexlife.conversation

import java.nio.file.Path
import kotlinx.serialization.Serializable
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Home-backed Product owner for the currently selected direct Conversation address.
 *
 * Selection is Product runtime state only. Writing this record does not create a Conversation root,
 * append an event, move Memory/Score/Daily state, or transfer Working Continuity.
 */
class VexLifeConversationSelectionStore(
    productHome: Path,
) {
    companion object {
        const val Schema =
            "vexlife-prod.conversation-selection/v1"

        const val RelativePath =
            "runtime/vexlife-prod/conversation/active.json"
    }

    @Serializable
    private data class Record(
        val schemaVersion: String,
        val homeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
    )

    private val home =
        VexOwnedPath.requireRoot(
            productHome,
            "canonical VexLife Home",
        )

    fun read(): VexLifeConversationSelection.Address =
        readPersistedOrNull()
            ?: VexLifeConversationSelection.LegacyDirect

    fun readPersistedOrNull(): VexLifeConversationSelection.Address? {
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation selection requires one current canonical VexLife Home"
            }
        val record =
            VexDurableContractFile.read<Record>(
                ownedRoot = home,
                path = path(),
            )
                ?: return null
        require(
            record.schemaVersion ==
                Schema &&
                record.homeRef ==
                current.manifest.homeRef &&
                record.companionLineageRef ==
                current.manifest.currentCompanionLineageRef
        ) {
            "Conversation selection does not belong to the current Home/Companion lineage"
        }
        return VexLifeConversationSelection.Address(
            threadRef = record.threadRef,
            channelRef = record.channelRef,
        )
    }

    fun select(
        address: VexLifeConversationSelection.Address,
    ): VexLifeConversationSelection.Address {
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation selection requires one current canonical VexLife Home"
            }
        VexDurableContractFile.write(
            ownedRoot = home,
            path = path(),
            value =
                Record(
                    schemaVersion = Schema,
                    homeRef = current.manifest.homeRef,
                    companionLineageRef =
                        current.manifest.currentCompanionLineageRef,
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                ),
        )
        return read()
            .also {
                require(
                    it ==
                        address,
                ) {
                    "Conversation selection did not persist exactly"
                }
            }
    }

    fun restoreLegacyDirect(): VexLifeConversationSelection.Address =
        select(
            VexLifeConversationSelection.LegacyDirect,
        )

    internal fun path(): Path =
        VexOwnedPath.resolveInside(
            home,
            RelativePath,
        )
}

// [VXG RealForever]
