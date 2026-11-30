package vexlife.conversation

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.contract.VexContractJson
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Content-free lifecycle frontier for one whole Conversation retired by the person.
 *
 * Publishing this marker changes lifecycle currentness only. It does not move payload bytes, delete
 * source, restore anything, or make Trash a current source. Physical quarantine is a later resumable
 * effect that consumes this exact frontier.
 *
 * RETIRED_BY_PERSON != MISSING
 * RETIRED_BY_PERSON != NEVER_EXISTED
 * FRONTIER_PUBLISHED != QUARANTINE_COMPLETE
 */
internal object VexLifeConversationRetirementFrontier {
    const val Schema =
        "vexlife-prod.conversation-retirement-frontier/v1"
    const val TruthClass =
        "CONVERSATION_RETIRED_BY_PERSON"
    const val SourceClass =
        "CONVERSATION"
    const val ScopeWholeThread =
        "WHOLE_THREAD"
    const val LifecycleState =
        "RETIREMENT_FRONTIER_PUBLISHED"

    @Serializable
    private data class Core(
        val schemaVersion: String,
        val truthClass: String,
        val retirementRef: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val sourceConversationHeadSha256: String?,
        val sourceClass: String,
        val scope: String,
        val retiredAt: String,
        val contentAvailable: Boolean,
        val lifecycleState: String,
    )

    @Serializable
    data class Marker(
        val schemaVersion: String,
        val truthClass: String,
        val retirementRef: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val sourceConversationHeadSha256: String?,
        val sourceClass: String,
        val scope: String,
        val retiredAt: String,
        val contentAvailable: Boolean,
        val lifecycleState: String,
        val retirementSha256: String,
    )

    fun form(
        plan: VexLifeConversationRetirementPlan.Plan,
        retirementRef: String,
        retiredAt: Instant,
    ): Marker {
        requirePortableRef(
            retirementRef,
            "retirementRef",
        )
        val scope =
            plan.scope
        val core =
            Core(
                schemaVersion = Schema,
                truthClass = TruthClass,
                retirementRef = retirementRef,
                homeRef = scope.homeIdentity.homeRef,
                deviceRef = scope.homeIdentity.deviceRef,
                companionLineageRef =
                    scope.homeIdentity.companionLineageRef,
                threadRef = scope.address.threadRef,
                channelRef = scope.address.channelRef,
                sourceConversationHeadSha256 =
                    scope.currentConversationHeadSha256,
                sourceClass = SourceClass,
                scope = ScopeWholeThread,
                retiredAt = retiredAt.toString(),
                contentAvailable = false,
                lifecycleState = LifecycleState,
            )
        return Marker(
            schemaVersion = core.schemaVersion,
            truthClass = core.truthClass,
            retirementRef = core.retirementRef,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef =
                core.companionLineageRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            sourceConversationHeadSha256 =
                core.sourceConversationHeadSha256,
            sourceClass = core.sourceClass,
            scope = core.scope,
            retiredAt = core.retiredAt,
            contentAvailable = core.contentAvailable,
            lifecycleState = core.lifecycleState,
            retirementSha256 =
                sha256(
                    VexContractJson.canonicalEncode(
                        core,
                    ),
                ),
        )
            .also(
                ::validate,
            )
    }

    fun readCurrent(
        productHome: Path,
        threadRef: String,
    ): Marker? {
        requirePortableRef(
            threadRef,
            "threadRef",
        )
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation retirement frontier requires one current canonical VexLife Home"
            }
        val marker =
            VexDurableContractFile.read<Marker>(
                ownedRoot = home,
                path =
                    markerPath(
                        home = home,
                        lineageRef =
                            current.manifest.currentCompanionLineageRef,
                        threadRef = threadRef,
                    ),
            )
                ?: return null
        validate(
            marker,
        )
        require(
            marker.homeRef ==
                current.manifest.homeRef &&
                marker.deviceRef ==
                    current.manifest.currentDeviceRef &&
                marker.companionLineageRef ==
                    current.manifest.currentCompanionLineageRef &&
                marker.threadRef ==
                    threadRef
        ) {
            "Conversation retirement frontier does not belong to the current Home/lineage/thread"
        }
        return marker
    }

    fun publish(
        productHome: Path,
        marker: Marker,
    ): Marker {
        validate(
            marker,
        )
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation retirement frontier requires one current canonical VexLife Home"
            }
        require(
            marker.homeRef ==
                current.manifest.homeRef &&
                marker.deviceRef ==
                    current.manifest.currentDeviceRef &&
                marker.companionLineageRef ==
                    current.manifest.currentCompanionLineageRef
        ) {
            "Conversation retirement frontier target differs from the current Home/lineage"
        }

        val existing =
            readCurrent(
                productHome = home,
                threadRef = marker.threadRef,
            )
        if (
            existing !=
            null
        ) {
            require(
                existing ==
                    marker
            ) {
                "Conversation retirement frontier already contains different lifecycle truth"
            }
            return existing
        }

        VexDurableContractFile.write(
            ownedRoot = home,
            path =
                markerPath(
                    home = home,
                    lineageRef =
                        marker.companionLineageRef,
                    threadRef =
                        marker.threadRef,
                ),
            value = marker,
        )

        return requireNotNull(
            readCurrent(
                productHome = home,
                threadRef = marker.threadRef,
            ),
        ) {
            "Conversation retirement frontier did not re-observe"
        }
            .also {
                require(
                    it ==
                        marker
                ) {
                    "Conversation retirement frontier readback differs from the published marker"
                }
            }
    }

    private fun markerPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            "lifecycle/conversation-retirements/" +
                lineageRef +
                "/" +
                threadRef +
                ".json",
        )

    private fun validate(
        marker: Marker,
    ) {
        require(
            marker.schemaVersion ==
                Schema &&
                marker.truthClass ==
                    TruthClass &&
                marker.sourceClass ==
                    SourceClass &&
                marker.scope ==
                    ScopeWholeThread &&
                marker.lifecycleState ==
                    LifecycleState &&
                !marker.contentAvailable
        ) {
            "Conversation retirement frontier identity is invalid"
        }
        requirePortableRef(
            marker.retirementRef,
            "retirementRef",
        )
        listOf(
            marker.homeRef,
            marker.deviceRef,
            marker.companionLineageRef,
            marker.threadRef,
            marker.channelRef,
        )
            .forEachIndexed {
                index,
                value,
                ->
                requirePortableRef(
                    value,
                    "markerRef[$index]",
                )
            }
        marker.sourceConversationHeadSha256
            ?.let {
                requireSha256(
                    it,
                    "sourceConversationHeadSha256",
                )
            }
        Instant.parse(
            marker.retiredAt,
        )

        val core =
            Core(
                schemaVersion = marker.schemaVersion,
                truthClass = marker.truthClass,
                retirementRef = marker.retirementRef,
                homeRef = marker.homeRef,
                deviceRef = marker.deviceRef,
                companionLineageRef =
                    marker.companionLineageRef,
                threadRef = marker.threadRef,
                channelRef = marker.channelRef,
                sourceConversationHeadSha256 =
                    marker.sourceConversationHeadSha256,
                sourceClass = marker.sourceClass,
                scope = marker.scope,
                retiredAt = marker.retiredAt,
                contentAvailable = marker.contentAvailable,
                lifecycleState = marker.lifecycleState,
            )
        require(
            marker.retirementSha256 ==
                sha256(
                    VexContractJson.canonicalEncode(
                        core,
                    ),
                )
        ) {
            "Conversation retirement frontier fingerprint is invalid"
        }
    }

    private fun requirePortableRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[A-Za-z0-9][A-Za-z0-9._:-]{0,220}",
                ),
            ),
        ) {
            "$label must be one portable stable ref"
        }
    }

    private fun requireSha256(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[0-9a-f]{64}",
                ),
            ),
        ) {
            "$label must be one SHA-256"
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
