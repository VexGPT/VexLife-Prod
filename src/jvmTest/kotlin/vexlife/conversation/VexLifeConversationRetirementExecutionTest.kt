package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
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
        val executor =
            Executors.newSingleThreadExecutor()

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
            val execution =
                VexLifeConversationRetirementExecution(
                    productHome = home,
                    attachmentDraft =
                        VexLifeAttachmentDraftRuntime(),
                    executionGate = gate,
                    executor = executor,
                    now = {
                        Instant.parse(
                            "2026-11-30T09:00:00Z",
                        )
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
                admitted.handle.future.get(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.COMPLETED,
                first.state,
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
                resumedAdmission.handle.future.get(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.COMPLETED,
                resumed.state,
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
            executor.shutdownNow()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun busyExecutionAndPreWorkCancellationPerformNoRetirementEffect() {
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
        val executor =
            Executors.newSingleThreadExecutor()
        val workerEntered =
            CountDownLatch(
                1,
            )
        val workerRelease =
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
                    executor = executor,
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

            executor.submit {
                workerEntered.countDown()
                workerRelease.await(
                    10,
                    TimeUnit.SECONDS,
                )
            }
            assertTrue(
                workerEntered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
            )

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
                accepted.handle.requestCancel(),
            )
            workerRelease.countDown()
            val cancelled =
                accepted.handle.future.get(
                    20,
                    TimeUnit.SECONDS,
                )
            assertEquals(
                VexLifeConversationRetirementExecution.State.CANCELLED,
                cancelled.state,
            )
            assertEquals(
                VexLifeConversationRetirementExecution.CompletedPhase.NONE,
                cancelled.completedPhase,
            )
            assertNull(
                cancelled.markerOrNull,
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
            assertNull(
                gate.observe(),
            )
        } finally {
            workerRelease.countDown()
            executor.shutdownNow()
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
