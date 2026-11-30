package vexlife.conversation

import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexExclusiveFileLease
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Home-backed realization of one Conversation's optional human title.
 *
 * The record lives inside the canonical Conversation root, so ordinary Conversation retirement
 * carries the title into Trash with the Conversation. The lock lives outside that movable root and
 * is shared with retirement quarantine so Rename and Delete cannot race.
 */
internal class VexLifeConversationTitleStore(
    productHome: Path,
) {
    companion object {
        const val Schema = "vexlife-prod.conversation-title/v1"
        const val TitleFilename = "title.json"
        const val LockRootRelativePath =
            "runtime/vexlife-prod/conversation/title-locks"
    }

    @Serializable
    private data class Record(
        val schemaVersion: String,
        val homeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val title: String,
        val changedAt: String,
    )

    data class Reading(
        val address: VexLifeConversationTitleFamily.Address,
        val titleOrNull: String?,
        val explicit: Boolean,
        val changedAt: String?,
    )

    private val home =
        VexOwnedPath.requireRoot(
            productHome,
            "canonical VexLife Home",
        )

    fun read(
        address: VexLifeConversationTitleFamily.Address,
    ): Reading {
        val current = currentHome()
        requireCurrentAddress(address)
        val record =
            VexDurableContractFile.read<Record>(
                ownedRoot = home,
                path = titlePath(current, address),
            )
                ?: return Reading(
                    address = address,
                    titleOrNull = null,
                    explicit = false,
                    changedAt = null,
                )
        require(
            record.schemaVersion == Schema &&
                record.homeRef == current.manifest.homeRef &&
                record.companionLineageRef ==
                    current.manifest.currentCompanionLineageRef &&
                record.threadRef == address.threadRef &&
                record.channelRef == address.channelRef,
        ) {
            "Conversation title record does not belong to the current Home/lineage/address"
        }
        val admitted =
            VexLifeConversationTitleFamily.Title(
                record.title,
            )
        Instant.parse(record.changedAt)
        return Reading(
            address = address,
            titleOrNull = admitted.value,
            explicit = true,
            changedAt = record.changedAt,
        )
    }

    fun state(
        address: VexLifeConversationTitleFamily.Address,
    ): VexLifeConversationTitleFamily.State {
        val reading = read(address)
        return reading.titleOrNull
            ?.let {
                VexLifeConversationTitleFamily.Titled(
                    address = address,
                    title =
                        VexLifeConversationTitleFamily.Title(
                            it,
                        ),
                )
            }
            ?: VexLifeConversationTitleFamily.Untitled(
                address,
            )
    }

    fun realize(
        control: VexLifeConversationTitleFamily.Control,
        changedAt: Instant = Instant.now(),
    ): Reading {
        val lockPath =
            retirementLockPath(
                control.address.threadRef,
            )
        VexOwnedPath.ensureParent(
            home,
            lockPath,
        )
        return VexExclusiveFileLease
            .acquire(
                lockPath,
            )
            .use {
                VexLifeConversationRetirementFrontier.requireNotRetired(
                    productHome = home,
                    threadRef = control.address.threadRef,
                )
                requireCurrentAddress(
                    control.address,
                )
                val act =
                    VexLifeConversationTitleFamily.resolve(
                        currentState =
                            state(
                                control.address,
                            ),
                        control = control,
                    )
                        ?: return@use read(
                            control.address,
                        )
                val effect =
                    requireNotNull(
                        act.effect,
                    ) {
                        "Conversation title Control requires one persistence Effect"
                    } as VexLifeConversationTitleFamily.Effect.Persist
                val current = currentHome()
                val path =
                    titlePath(
                        current,
                        effect.address,
                    )
                if (
                    effect.titleOrNull ==
                    null
                ) {
                    Files.deleteIfExists(
                        path,
                    )
                } else {
                    VexDurableContractFile.write(
                        ownedRoot = home,
                        path = path,
                        value =
                            Record(
                                schemaVersion = Schema,
                                homeRef = current.manifest.homeRef,
                                companionLineageRef =
                                    current.manifest.currentCompanionLineageRef,
                                threadRef =
                                    effect.address.threadRef,
                                channelRef =
                                    effect.address.channelRef,
                                title =
                                    effect.titleOrNull.value,
                                changedAt =
                                    changedAt.toString(),
                            ),
                    )
                }
                read(
                    effect.address,
                )
            }
    }

    internal fun retirementLockPath(
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            LockRootRelativePath +
                "/" +
                sha256(
                    threadRef,
                )
                    .take(
                        32,
                    ) +
                ".lock",
        )

    private fun titlePath(
        current: VexLifeProdHomeFiles.Result,
        address: VexLifeConversationTitleFamily.Address,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            "conversations/" +
                current.manifest.currentCompanionLineageRef +
                "/" +
                address.threadRef +
                "/" +
                TitleFilename,
        )

    private fun currentHome(): VexLifeProdHomeFiles.Result =
        requireNotNull(
            VexLifeProdHomeFiles.observeExisting(
                home,
            ),
        ) {
            "Conversation title requires one current canonical VexLife Home"
        }

    private fun requireCurrentAddress(
        address: VexLifeConversationTitleFamily.Address,
    ) {
        val source =
            requireNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = address.threadRef,
                ),
            ) {
                "Conversation title target has no verified direct Conversation source"
            }
        require(
            source.channelRef ==
                address.channelRef
        ) {
            "Conversation title target channel differs from canonical Conversation address"
        }
    }

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    Charsets.UTF_8,
                ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }
}

// [VXG RealForever]
