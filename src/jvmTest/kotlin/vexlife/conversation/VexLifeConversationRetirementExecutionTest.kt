package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationRetirementExecutionTest {
    @Test
    fun nonSelectedRetirementRunsOffCallerThreadAndResumesFromDurableFrontier() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-execution-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-execution.target",
                channelRef =
                    "channel.retirement-execution.target",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-execution.selected",
                channelRef =
                    "channel.retirement-execution.selected",
            )
        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix =
                    "retirement-execution-device",
                lineageSuffix =
                    "retirement-execution-lineage",
            )
            materialize(
                home = home,
                address = target,
                suffix = "target",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )
            val expectedAddressDirectoryCount =
                DirectConversationAddressDirectory
                    .list(
                        home,
                    )
                    .size
            assertEquals(
                3,
                expectedAddressDirectoryCount,
                "current fixture directory is legacy direct identity + target + selected survivor",
            )

            val gate =
                VexLifeConversationExecutionGate()
            val observedCompletions =
                AtomicInteger(
                    0,
                )
            val execution =
                VexLifeConversationRetirementExecution(
                    productHome = home,
                    attachmentDraft =
                        VexLifeAttachmentDraftRuntime(),
                    executionGate = gate,
                    now = {
                        Instant.parse(
                            "2026-11-30T09:00:00Z",
                        )
                    },
                    onCompleted = {
                        observedCompletions.incrementAndGet()
                    },
                )
            val admitted =
                execution.submitNonSelected(
                    address = target,
                    instanceRef =
                        "instance.retirement-execution.001",
                    retirementRef =
                        "retirement.conversation.execution.001",
                ) as
                    VexLifeConversationRetirementExecution.Admission.Accepted
            val first =
                admitted.handle.await(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.COMPLETED,
                first.state,
            )
            assertEquals(
                1,
                observedCompletions.get(),
                "completed retirement must publish even though execution runs off the caller thread",
            )
            assertFalse(
                first.resumedFromFrontier,
            )
            assertEquals(
                VexLifeConversationRetirementExecution.CompletedPhase.RELATIONSHIP_QUARANTINED,
                first.completedPhase,
            )
            assertEquals(
                expectedAddressDirectoryCount,
                assertNotNull(
                    first.workloadOrNull,
                )
                    .addressDirectoryCount,
                "execution workload must report the exact pre-retirement planning directory",
            )
            assertTrue(
                first.timing.totalNanos >=
                    first.timing.planningNanos,
            )
            assertNull(
                gate.observe(),
            )
            assertNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
            val marker =
                assertNotNull(
                    first.markerOrNull,
                )
            assertNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            )

            val resumedAdmission =
                execution.submitNonSelected(
                    address = target,
                    instanceRef =
                        "instance.retirement-execution.002",
                    retirementRef =
                        "retirement.conversation.execution.001",
                ) as
                    VexLifeConversationRetirementExecution.Admission.Accepted
            val resumed =
                resumedAdmission.handle.await(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.COMPLETED,
                resumed.state,
            )
            assertEquals(
                2,
                observedCompletions.get(),
                "resumed terminal retirement must publish its completed Navigation change",
            )
            assertTrue(
                resumed.resumedFromFrontier,
            )
            assertEquals(
                marker,
                resumed.markerOrNull,
            )
            assertEquals(
                0L,
                resumed.timing.planningNanos,
            )
            assertNull(
                gate.observe(),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun busyExecutionAndCancellationAtFrontierBoundaryRemainRecoverySafe() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-execution-cancel-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-execution.cancel-target",
                channelRef =
                    "channel.retirement-execution.cancel-target",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-execution.cancel-selected",
                channelRef =
                    "channel.retirement-execution.cancel-selected",
            )
        val frontierEntered =
            CountDownLatch(
                1,
            )
        val frontierRelease =
            CountDownLatch(
                1,
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix =
                    "retirement-execution-cancel-device",
                lineageSuffix =
                    "retirement-execution-cancel-lineage",
            )
            materialize(
                home = home,
                address = target,
                suffix = "cancel-target",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "cancel-selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )

            val gate =
                VexLifeConversationExecutionGate()
            val sendLease =
                assertNotNull(
                    gate.tryAcquire(
                        kind =
                            VexLifeConversationExecutionGate.Kind.SEND,
                        executionRef =
                            "send.retirement-execution.busy",
                    ),
                )
            val execution =
                VexLifeConversationRetirementExecution(
                    productHome = home,
                    attachmentDraft =
                        VexLifeAttachmentDraftRuntime(),
                    executionGate = gate,
                    now = {
                        frontierEntered.countDown()
                        check(
                            frontierRelease.await(
                                10,
                                TimeUnit.SECONDS,
                            ),
                        ) {
                            "frontier-boundary cancellation test was not released"
                        }
                        Instant.parse(
                            "2026-11-30T09:10:00Z",
                        )
                    },
                )
            val busy =
                execution.submitNonSelected(
                    address = target,
                    instanceRef =
                        "instance.retirement-execution.busy",
                    retirementRef =
                        "retirement.conversation.execution.busy",
                ) as
                    VexLifeConversationRetirementExecution.Admission.Held
            assertEquals(
                "CONVERSATION_EXECUTION_BUSY",
                busy.reason,
            )
            sendLease.close()

            val accepted =
                execution.submitNonSelected(
                    address = target,
                    instanceRef =
                        "instance.retirement-execution.cancel",
                    retirementRef =
                        "retirement.conversation.execution.cancel",
                ) as
                    VexLifeConversationRetirementExecution.Admission.Accepted
            assertTrue(
                frontierEntered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
                "retirement never reached the frontier-publication boundary",
            )
            assertTrue(
                accepted.handle.requestCancel(),
            )
            frontierRelease.countDown()

            val cancelled =
                accepted.handle.await(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.CANCELLED,
                cancelled.state,
            )
            assertEquals(
                VexLifeConversationRetirementExecution.CompletedPhase.FRONTIER_PUBLISHED,
                cancelled.completedPhase,
            )
            val marker =
                assertNotNull(
                    cancelled.markerOrNull,
                )
            val receipt =
                assertNotNull(
                    VexLifeConversationRetirementFrontier.readPlanReceipt(
                        productHome = home,
                        marker = marker,
                    ),
                )
            assertNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = target.threadRef,
                ),
            )
            val conversationRoot =
                home.resolve(
                    receipt.plan.scope.canonicalSources.conversationRoot,
                )
            assertTrue(
                Files.isDirectory(
                    conversationRoot,
                ),
                "cooperative cancellation after frontier publication must not interrupt payload quarantine",
            )
            assertNull(
                gate.observe(),
            )

            val resumed =
                execution.submitNonSelected(
                    address = target,
                    instanceRef =
                        "instance.retirement-execution.resume-after-cancel",
                    retirementRef =
                        "retirement.conversation.execution.cancel",
                ) as
                    VexLifeConversationRetirementExecution.Admission.Accepted
            val completed =
                resumed.handle.await(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.COMPLETED,
                completed.state,
            )
            assertTrue(
                completed.resumedFromFrontier,
            )
            assertEquals(
                marker,
                completed.markerOrNull,
            )
            assertFalse(
                Files.exists(
                    conversationRoot,
                ),
                "resumed retirement must complete the already-published payload quarantine",
            )
            assertNull(
                gate.observe(),
            )
        } finally {
            frontierRelease.countDown()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun materialize(
        home: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        suffix: String,
    ) {
        DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.retirement-execution.materialize." +
                        suffix,
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-30T08:59:00Z",
                        ),
                )
            }
    }
}

// [VXG RealForever]
