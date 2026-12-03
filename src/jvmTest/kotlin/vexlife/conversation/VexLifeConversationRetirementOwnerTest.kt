package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationRetirementOwnerTest {
    @Test
    fun nonSelectedReadyIdleConversationPublishesMonotonicFrontierBeforePayloadMovement() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-retirement-owner-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val retiring =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.target",
                channelRef =
                    "channel.retirement-owner.target",
            )
        val surviving =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.surviving",
                channelRef =
                    "channel.retirement-owner.surviving",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-owner-device",
                lineageSuffix = "retirement-owner-lineage",
            )
            materialize(
                home = home,
                address = retiring,
                instanceRef =
                    "instance.retirement-owner.target.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:00:00Z",
                    ),
            )
            materialize(
                home = home,
                address = surviving,
                instanceRef =
                    "instance.retirement-owner.surviving.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:00:01Z",
                    ),
            )
            completeTurn(
                home = home,
                address = retiring,
                suffix = "target",
                baseTime =
                    Instant.parse(
                        "2026-11-30T05:01:00Z",
                    ),
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    surviving.selection(),
                )

            val plan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = retiring,
                )
            assertFalse(
                plan.scope.selected,
            )
            assertEquals(
                "IDLE",
                plan.writerCustody.state,
            )
            val conversationRoot =
                home.resolve(
                    plan.scope.canonicalSources.conversationRoot,
                )
            assertTrue(
                Files.isDirectory(
                    conversationRoot,
                ),
            )

            val effect =
                VexLifeConversationRetirementFamily.Effect.Retire(
                    retiring,
                )
            val first =
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = plan,
                    effect = effect,
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Ready,
                    instanceRef =
                        "instance.retirement-owner.frontier",
                    retirementRef =
                        "retirement.conversation.target.001",
                    retiredAt =
                        Instant.parse(
                            "2026-11-30T05:02:00Z",
                        ),
                )

            assertEquals(
                VexLifeConversationRetirementOwner.StatePublished,
                first.state,
            )
            assertTrue(
                first.effectPerformedNow,
            )
            assertEquals(
                VexLifeConversationRetirementFrontier.TruthClass,
                first.marker.truthClass,
            )
            assertFalse(
                first.marker.contentAvailable,
            )
            assertEquals(
                plan.scope.currentConversationHeadSha256,
                first.marker.sourceConversationHeadSha256,
            )
            assertEquals(
                first.planReceipt.planRef,
                first.marker.planRef,
            )
            assertEquals(
                first.planReceipt.planSha256,
                first.marker.planSha256,
            )
            assertEquals(
                plan.scope.canonicalSources.conversationRoot,
                first.planReceipt.plan.scope.canonicalSources.conversationRoot,
            )
            assertEquals(
                plan.requestResources.size,
                first.planReceipt.plan.requestResources.size,
            )
            assertEquals(
                first.planReceipt,
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = first.marker,
                ),
            )
            assertTrue(
                Files.isDirectory(
                    conversationRoot,
                ),
                "frontier publication must not pretend quarantine payload movement already happened",
            )
            assertNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = retiring.threadRef,
                ),
            )
            assertTrue(
                DirectConversationAddressDirectory
                    .list(
                        home,
                    )
                    .none {
                        it.threadRef ==
                            retiring.threadRef
                    },
            )
            assertNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = surviving.threadRef,
                ),
            )
            assertFailsWith<IllegalArgumentException> {
                DirectConversationStore(
                    productHome = home,
                    threadRef = retiring.threadRef,
                    channelRef = retiring.channelRef,
                )
                    .current()
            }

            val second =
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = plan,
                    effect = effect,
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Active(
                            VexLifeConversationTurnFamily.Attempt(
                                "attempt.unrelated.after-frontier",
                            ),
                        ),
                    instanceRef =
                        "instance.retirement-owner.retry",
                    retirementRef =
                        "retirement.conversation.target.001",
                    retiredAt =
                        Instant.parse(
                            "2026-11-30T05:03:00Z",
                        ),
                )
            assertEquals(
                VexLifeConversationRetirementOwner.StateAlreadyPublished,
                second.state,
            )
            assertFalse(
                second.effectPerformedNow,
            )
            assertEquals(
                first.marker,
                second.marker,
            )
            assertEquals(
                first.planReceipt,
                second.planReceipt,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun preparedReceiptCanBeReplacedAfterPreFrontierCrashAndSourceAdvance() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-retirement-owner-prepare-recovery-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.prepare-recovery",
                channelRef =
                    "channel.retirement-owner.prepare-recovery",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.prepare-recovery-selected",
                channelRef =
                    "channel.retirement-owner.prepare-recovery-selected",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-owner-prepare-device",
                lineageSuffix = "retirement-owner-prepare-lineage",
            )
            materialize(
                home = home,
                address = target,
                instanceRef =
                    "instance.retirement-owner.prepare.target",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:05:00Z",
                    ),
            )
            materialize(
                home = home,
                address = selected,
                instanceRef =
                    "instance.retirement-owner.prepare.selected",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:05:01Z",
                    ),
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )

            val firstPlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            val firstReceipt =
                VexLifeConversationRetirementFrontier.formPlanReceipt(
                    firstPlan,
                )
            assertEquals(
                firstReceipt,
                VexLifeConversationRetirementFrontier.preparePlanReceipt(
                    productHome = home,
                    receipt = firstReceipt,
                ),
            )
            assertNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
                "prepared closure alone must not retire current source",
            )
            assertNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )

            completeTurn(
                home = home,
                address = target,
                suffix = "prepare-recovery-advance",
                baseTime =
                    Instant.parse(
                        "2026-11-30T05:06:00Z",
                    ),
            )
            val secondPlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            val secondReceipt =
                VexLifeConversationRetirementFrontier.formPlanReceipt(
                    secondPlan,
                )
            assertTrue(
                firstReceipt.planSha256 !=
                    secondReceipt.planSha256,
            )
            assertEquals(
                secondReceipt,
                VexLifeConversationRetirementFrontier.preparePlanReceipt(
                    productHome = home,
                    receipt = secondReceipt,
                ),
            )
            assertEquals(
                secondReceipt,
                VexLifeConversationRetirementFrontier.readPreparedPlanReceipt(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
            assertNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
            assertNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun selectedOrRuntimeBusyConversationCannotPublishFrontier() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-retirement-owner-held-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.held",
                channelRef =
                    "channel.retirement-owner.held",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-owner-held-device",
                lineageSuffix = "retirement-owner-held-lineage",
            )
            materialize(
                home = home,
                address = target,
                instanceRef =
                    "instance.retirement-owner.held.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:10:00Z",
                    ),
            )

            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    target.selection(),
                )
            val selectedPlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            assertTrue(
                selectedPlan.scope.selected,
            )
            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = selectedPlan,
                    effect =
                        VexLifeConversationRetirementFamily.Effect.Retire(
                            target,
                        ),
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Ready,
                    instanceRef =
                        "instance.retirement-owner.held.selected",
                    retirementRef =
                        "retirement.conversation.held.selected",
                )
            }
            assertNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )

            val other =
                VexLifeConversationRetirementFamily.Address(
                    threadRef =
                        "thread.retirement-owner.other",
                    channelRef =
                        "channel.retirement-owner.other",
                )
            materialize(
                home = home,
                address = other,
                instanceRef =
                    "instance.retirement-owner.other.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:10:01Z",
                    ),
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    other.selection(),
                )
            val nonSelectedPlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            assertFalse(
                nonSelectedPlan.scope.selected,
            )
            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = nonSelectedPlan,
                    effect =
                        VexLifeConversationRetirementFamily.Effect.Retire(
                            target,
                        ),
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Active(
                            VexLifeConversationTurnFamily.Attempt(
                                "attempt.retirement-owner.busy",
                            ),
                        ),
                    instanceRef =
                        "instance.retirement-owner.held.runtime",
                    retirementRef =
                        "retirement.conversation.held.runtime",
                )
            }
            assertNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun stalePlanCannotPublishFrontier() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-retirement-owner-stale-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.stale",
                channelRef =
                    "channel.retirement-owner.stale",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-owner.stale-selected",
                channelRef =
                    "channel.retirement-owner.stale-selected",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-owner-stale-device",
                lineageSuffix = "retirement-owner-stale-lineage",
            )
            materialize(
                home = home,
                address = target,
                instanceRef =
                    "instance.retirement-owner.stale.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:20:00Z",
                    ),
            )
            materialize(
                home = home,
                address = selected,
                instanceRef =
                    "instance.retirement-owner.stale-selected.materialize",
                formedAt =
                    Instant.parse(
                        "2026-11-30T05:20:01Z",
                    ),
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )

            val stale =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            completeTurn(
                home = home,
                address = target,
                suffix = "stale-advance",
                baseTime =
                    Instant.parse(
                        "2026-11-30T05:21:00Z",
                    ),
            )

            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = stale,
                    effect =
                        VexLifeConversationRetirementFamily.Effect.Retire(
                            target,
                        ),
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Ready,
                    instanceRef =
                        "instance.retirement-owner.stale.frontier",
                    retirementRef =
                        "retirement.conversation.stale.001",
                )
            }
            assertNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
            assertNotNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun materialize(
        home: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        instanceRef: String,
        formedAt: Instant,
    ) {
        DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    instanceRef,
            ) {
                materializeAddress(
                    formedAt =
                        formedAt,
                )
            }
    }

    private fun completeTurn(
        home: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        suffix: String,
        baseTime: Instant,
    ) {
        DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.retirement-owner.turn." +
                        suffix,
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.retirement-owner." +
                                suffix,
                        requestMessageRef =
                            "message.retirement-owner.human." +
                                suffix,
                        content =
                            "Retirement owner request " +
                                suffix,
                        formedAt =
                            baseTime,
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.retirement-owner.vex." +
                                suffix,
                        content =
                            "Retirement owner response " +
                                suffix,
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.retirement-owner." +
                                suffix,
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.retirement-owner." +
                                suffix,
                        formedAt =
                            baseTime.plusSeconds(
                                1,
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = home,
                        request = request,
                        response = response,
                        formedAt =
                            baseTime.plusSeconds(
                                2,
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 =
                        context.sha256,
                    formedAt =
                        baseTime.plusSeconds(
                            3,
                        ),
                )
            }
    }
}

// [VXG RealForever]
