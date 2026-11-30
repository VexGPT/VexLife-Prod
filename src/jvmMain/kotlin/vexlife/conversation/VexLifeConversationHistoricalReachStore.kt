package vexlife.conversation

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Home-backed Product realization of historical Conversation reach.
 *
 * Absence means allowed for legacy compatibility. A persisted override changes only automatic
 * historical Conversation admission; it never mutates Conversation or Memory bytes.
 */
internal class VexLifeConversationHistoricalReachStore(
    productHome: Path,
) {
    companion object {
        const val Schema =
            "vexlife-prod.conversation-historical-reach/v1"

        const val RootRelativePath =
            "runtime/vexlife-prod/conversation/historical-reach"
    }

    @Serializable
    private data class Record(
        val schemaVersion: String,
        val homeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val allowed: Boolean,
        val changedAt: String,
    )

    data class Reading(
        val threadRef: String,
        val allowed: Boolean,
        val explicit: Boolean,
        val changedAt: String?,
    )

    private val home =
        VexOwnedPath.requireRoot(
            productHome,
            "canonical VexLife Home",
        )

    fun read(
        threadRef: String,
    ): Reading {
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "historical Conversation reach requires one current canonical VexLife Home"
            }
        val record =
            VexDurableContractFile.read<Record>(
                ownedRoot = home,
                path =
                    path(
                        threadRef,
                    ),
            )
                ?: return Reading(
                    threadRef = threadRef,
                    allowed = true,
                    explicit = false,
                    changedAt = null,
                )
        require(
            record.schemaVersion ==
                Schema &&
                record.homeRef ==
                current.manifest.homeRef &&
                record.companionLineageRef ==
                current.manifest.currentCompanionLineageRef &&
                record.threadRef ==
                threadRef
        ) {
            "historical Conversation reach record does not belong to the current Home/thread"
        }
        return Reading(
            threadRef = threadRef,
            allowed = record.allowed,
            explicit = true,
            changedAt = record.changedAt,
        )
    }

    fun state(
        threadRef: String,
    ): VexLifeConversationHistoricalReachFamily.State {
        val reading =
            read(
                threadRef,
            )
        val ref =
            VexLifeConversationHistoricalReachFamily.ThreadRef(
                threadRef,
            )
        return if (
            reading.allowed
        ) {
            VexLifeConversationHistoricalReachFamily.Allowed(
                ref,
            )
        } else {
            VexLifeConversationHistoricalReachFamily.Excluded(
                ref,
            )
        }
    }

    fun realize(
        control: VexLifeConversationHistoricalReachFamily.Control,
        changedAt: Instant = Instant.now(),
    ): Reading {
        val source =
            requireNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = control.threadRef.value,
                ),
            ) {
                "historical Conversation reach target has no verified direct Conversation source"
            }
        require(
            source.threadRef ==
                control.threadRef.value
        )

        val act =
            VexLifeConversationHistoricalReachFamily.resolve(
                currentState =
                    state(
                        control.threadRef.value,
                    ),
                control =
                    control,
            )
                ?: return read(
                    control.threadRef.value,
                )
        val effect =
            requireNotNull(
                act.effect,
            ) {
                "historical Conversation reach Control requires one persistence Effect"
            }
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            )
        VexDurableContractFile.write(
            ownedRoot = home,
            path =
                path(
                    effect.threadRef.value,
                ),
            value =
                Record(
                    schemaVersion = Schema,
                    homeRef = current.manifest.homeRef,
                    companionLineageRef =
                        current.manifest.currentCompanionLineageRef,
                    threadRef =
                        effect.threadRef.value,
                    allowed =
                        effect.allowed,
                    changedAt =
                        changedAt.toString(),
                ),
        )
        return read(
            effect.threadRef.value,
        )
    }

    internal fun retirementPath(
        threadRef: String,
    ): Path =
        path(
            threadRef,
        )

    private fun path(
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            RootRelativePath +
                "/" +
                sha256(
                    threadRef,
                )
                    .take(
                        32,
                    ) +
                ".json",
        )

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    StandardCharsets.UTF_8,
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
