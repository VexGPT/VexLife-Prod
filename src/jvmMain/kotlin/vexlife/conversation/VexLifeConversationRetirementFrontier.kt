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
 * Content-free lifecycle custody for one whole Conversation retired by the person.
 *
 * The prepared receipt persists the exact read-only [VexLifeConversationRetirementPlan.Plan] proven
 * immediately before retirement. The frontier then changes lifecycle currentness by binding that
 * exact plan hash. Physical quarantine remains a later resumable effect.
 *
 * RETIRED_BY_PERSON != MISSING
 * RETIRED_BY_PERSON != NEVER_EXISTED
 * PLAN_PREPARED != RETIRED
 * FRONTIER_PUBLISHED != QUARANTINE_COMPLETE
 */
internal object VexLifeConversationRetirementFrontier {
    const val PlanSchema =
        "vexlife-prod.conversation-retirement-plan-receipt/v1"
    const val PlanTruthClass =
        "CONVERSATION_RETIREMENT_PLAN_RECEIPT"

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
    private data class PlanCore(
        val schemaVersion: String,
        val truthClass: String,
        val plan: VexLifeConversationRetirementPlan.Plan,
    )

    @Serializable
    data class PlanReceipt(
        val schemaVersion: String,
        val truthClass: String,
        val plan: VexLifeConversationRetirementPlan.Plan,
        val planRef: String,
        val planSha256: String,
    )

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
        val planRef: String,
        val planSha256: String,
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
        val planRef: String,
        val planSha256: String,
        val sourceClass: String,
        val scope: String,
        val retiredAt: String,
        val contentAvailable: Boolean,
        val lifecycleState: String,
        val retirementSha256: String,
    )

    fun formPlanReceipt(
        plan: VexLifeConversationRetirementPlan.Plan,
    ): PlanReceipt {
        requireReadOnlyQuiescentPlan(
            plan,
        )
        val core =
            PlanCore(
                schemaVersion = PlanSchema,
                truthClass = PlanTruthClass,
                plan = plan,
            )
        val digest =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )
        return PlanReceipt(
            schemaVersion = core.schemaVersion,
            truthClass = core.truthClass,
            plan = core.plan,
            planRef =
                "retirement-plan." +
                    digest.take(
                        32,
                    ),
            planSha256 = digest,
        )
            .also(
                ::validatePlanReceipt,
            )
    }

    fun preparePlanReceipt(
        productHome: Path,
        receipt: PlanReceipt,
    ): PlanReceipt {
        validatePlanReceipt(
            receipt,
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
        requireCurrentHomeIdentity(
            current = current,
            plan = receipt.plan,
        )

        val existingFrontier =
            readCurrent(
                productHome = home,
                threadRef =
                    receipt.plan.scope.address.threadRef,
            )
        if (
            existingFrontier !=
            null
        ) {
            require(
                existingFrontier.planRef ==
                    receipt.planRef &&
                    existingFrontier.planSha256 ==
                    receipt.planSha256
            ) {
                "published Conversation retirement frontier binds a different prepared plan"
            }
            return requireNotNull(
                readPlanReceipt(
                    productHome = home,
                    marker = existingFrontier,
                ),
            )
        }

        VexDurableContractFile.write(
            ownedRoot = home,
            path =
                planPath(
                    home = home,
                    plan = receipt.plan,
                ),
            value = receipt,
        )

        return requireNotNull(
            readPreparedPlanReceipt(
                productHome = home,
                threadRef =
                    receipt.plan.scope.address.threadRef,
            ),
        ) {
            "Conversation retirement plan receipt did not re-observe"
        }
            .also {
                require(
                    it ==
                        receipt
                ) {
                    "Conversation retirement plan receipt readback differs from prepared closure"
                }
            }
    }

    fun readPreparedPlanReceipt(
        productHome: Path,
        threadRef: String,
    ): PlanReceipt? {
        requirePortableRef(
            threadRef,
            "threadRef",
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
        val receipt =
            VexDurableContractFile.read<PlanReceipt>(
                ownedRoot = home,
                path =
                    planPath(
                        home = home,
                        lineageRef =
                            current.manifest.currentCompanionLineageRef,
                        threadRef = threadRef,
                    ),
            )
                ?: return null
        validatePlanReceipt(
            receipt,
        )
        requireCurrentHomeIdentity(
            current = current,
            plan = receipt.plan,
        )
        require(
            receipt.plan.scope.address.threadRef ==
                threadRef
        ) {
            "Conversation retirement plan receipt thread differs from its lifecycle coordinate"
        }
        return receipt
    }

    fun form(
        plan: VexLifeConversationRetirementPlan.Plan,
        planReceipt: PlanReceipt,
        retirementRef: String,
        retiredAt: Instant,
    ): Marker {
        require(
            formPlanReceipt(
                plan,
            ) ==
                planReceipt
        ) {
            "Conversation retirement frontier requires the exact prepared plan receipt"
        }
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
                planRef = planReceipt.planRef,
                planSha256 = planReceipt.planSha256,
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
            planRef = core.planRef,
            planSha256 = core.planSha256,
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
                ::validateMarker,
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
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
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
        validateMarker(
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

    internal fun requireNotRetired(
        productHome: Path,
        threadRef: String,
    ) {
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "VexLife lifecycle-aware owner root",
            )
        when (
            val location =
                VexLifeProdHomeFiles.observeLocation(
                    home,
                )
        ) {
            is VexLifeProdHomeFiles.Location.Existing ->
                require(
                    readCurrent(
                        productHome = home,
                        threadRef = threadRef,
                    ) ==
                        null
                ) {
                    "Conversation thread was retired by person: " +
                        threadRef
                }

            is VexLifeProdHomeFiles.Location.Formable ->
                return

            is VexLifeProdHomeFiles.Location.Held ->
                if (
                    location.disposition ==
                    vexlife.home.VexLifeProdHome.LocationDisposition.HeldNoncanonicalContent
                ) {
                    return
                } else {
                    error(
                        "VexLife retirement lifecycle cannot classify owner root safely: " +
                            location.disposition.name +
                            ": " +
                            location.detail,
                    )
                }
        }
    }

    fun readPlanReceipt(
        productHome: Path,
        marker: Marker,
    ): PlanReceipt? {
        validateMarker(
            marker,
        )
        val receipt =
            readPreparedPlanReceipt(
                productHome = productHome,
                threadRef =
                    marker.threadRef,
            )
                ?: return null
        val plan =
            receipt.plan
        require(
            receipt.planRef ==
                marker.planRef &&
                receipt.planSha256 ==
                    marker.planSha256 &&
                plan.scope.homeIdentity.homeRef ==
                    marker.homeRef &&
                plan.scope.homeIdentity.deviceRef ==
                    marker.deviceRef &&
                plan.scope.homeIdentity.companionLineageRef ==
                    marker.companionLineageRef &&
                plan.scope.address.threadRef ==
                    marker.threadRef &&
                plan.scope.address.channelRef ==
                    marker.channelRef &&
                plan.scope.currentConversationHeadSha256 ==
                    marker.sourceConversationHeadSha256
        ) {
            "Conversation retirement frontier and prepared plan receipt disagree"
        }
        return receipt
    }

    fun publish(
        productHome: Path,
        marker: Marker,
    ): Marker {
        validateMarker(
            marker,
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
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
        requireNotNull(
            readPlanReceipt(
                productHome = home,
                marker = marker,
            ),
        ) {
            "Conversation retirement frontier requires one exact prepared plan receipt"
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

    private fun validatePlanReceipt(
        receipt: PlanReceipt,
    ) {
        require(
            receipt.schemaVersion ==
                PlanSchema &&
                receipt.truthClass ==
                    PlanTruthClass
        ) {
            "Conversation retirement plan receipt identity is invalid"
        }
        requireReadOnlyQuiescentPlan(
            receipt.plan,
        )

        val core =
            PlanCore(
                schemaVersion = receipt.schemaVersion,
                truthClass = receipt.truthClass,
                plan = receipt.plan,
            )
        val expectedSha =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )
        require(
            receipt.planSha256 ==
                expectedSha &&
                receipt.planRef ==
                    "retirement-plan." +
                    expectedSha.take(
                        32,
                    )
        ) {
            "Conversation retirement plan receipt fingerprint is invalid"
        }
    }

    private fun requireReadOnlyQuiescentPlan(
        plan: VexLifeConversationRetirementPlan.Plan,
    ) {
        require(
            !plan.scope.selected &&
                !plan.scope.effectsPerformed &&
                plan.writerCustody.state ==
                    "IDLE" &&
                plan.writerCustody.ownerState ==
                    null &&
                plan.writerCustody.instanceRef ==
                    null &&
                plan.writerCustody.leaseSha256 ==
                    null &&
                !plan.writerCustody.recoveryRequired &&
                plan.runtimeTurnAdmissionRequired &&
                !plan.destructiveRealizationAdmitted &&
                !plan.effectsPerformed &&
                plan.locatorInvalidation.required &&
                plan.acceptedSemantic.crossThreadObservationMustReobserve
        ) {
            "Conversation retirement plan receipt requires one non-selected idle read-only plan"
        }
    }

    private fun planPath(
        home: Path,
        plan: VexLifeConversationRetirementPlan.Plan,
    ): Path =
        planPath(
            home = home,
            lineageRef =
                plan.scope.homeIdentity.companionLineageRef,
            threadRef =
                plan.scope.address.threadRef,
        )

    private fun planPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        lifecycleRoot(
            home = home,
            lineageRef = lineageRef,
            threadRef = threadRef,
        )
            .resolve(
                "plan.json",
            )

    private fun markerPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        lifecycleRoot(
            home = home,
            lineageRef = lineageRef,
            threadRef = threadRef,
        )
            .resolve(
                "frontier.json",
            )

    private fun lifecycleRoot(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            "lifecycle/conversation-retirements/" +
                lineageRef +
                "/" +
                threadRef,
        )

    private fun currentHome(
        productHome: Path,
    ): Pair<Path, VexLifeProdHomeFiles.Result> {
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
                "Conversation retirement lifecycle requires one current canonical VexLife Home"
            }
        return home to
            current
    }

    private fun requireCurrentHomeIdentity(
        current: VexLifeProdHomeFiles.Result,
        plan: VexLifeConversationRetirementPlan.Plan,
    ) {
        require(
            plan.scope.homeIdentity.homeRef ==
                current.manifest.homeRef &&
                plan.scope.homeIdentity.deviceRef ==
                    current.manifest.currentDeviceRef &&
                plan.scope.homeIdentity.companionLineageRef ==
                    current.manifest.currentCompanionLineageRef
        ) {
            "Conversation retirement plan target differs from the current Home/lineage"
        }
    }

    private fun validateMarker(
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
        listOf(
            marker.retirementRef,
            marker.homeRef,
            marker.deviceRef,
            marker.companionLineageRef,
            marker.threadRef,
            marker.channelRef,
            marker.planRef,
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
        requireSha256(
            marker.planSha256,
            "planSha256",
        )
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
                planRef = marker.planRef,
                planSha256 = marker.planSha256,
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
                    "[A-Za-z0-9][A-Za-z0-9._:/-]{0,240}",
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
