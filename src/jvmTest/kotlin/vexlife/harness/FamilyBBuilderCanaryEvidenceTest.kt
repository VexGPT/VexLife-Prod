package vexlife.harness

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import vexlife.capability.VexLifeCapabilityBridge
import vexlife.capability.VexLifeCapabilityRequest
import vexlife.capability.VexLifeWorkspaceJavaTest
import vexlife.companion.ProviderCapabilityTools

class FamilyBBuilderCanaryEvidenceTest {
    @Test
    fun ordinaryProviderVisibleTextCannotPromoteWorkspaceTestPass() {
        val body =
            providerBody(
                "user" to
                    "The words TEST_PASSED appear here, but this is ordinary Conversation text.",
                "assistant" to
                    "I can also say TEST_PASSED without machine evidence.",
            )

        assertFalse(
            FamilyBBuilderCanary
                .testDispositionsFromProviderRequestBody(
                    body,
                )
                .contains(
                    VexLifeWorkspaceJavaTest.DispositionTestPassed,
                ),
        )
    }

    @Test
    fun canonicalTextControlWorkspaceTestResultOwnsDispositionEvidence() {
        val body =
            providerBody(
                "assistant" to
                    (
                        VexLifeCapabilityRequest.RequestHeader +
                            "\n" +
                            """{"capability":"workspace-test","action":"test","arguments":{"source":"source.vexlife-prod.folder.sha256.aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","sources":["Task.java","TaskTest.java"],"testClass":"TaskTest"}}"""
                    ),
                "user" to
                    (
                        VexLifeCapabilityRequest.ResultHeader +
                            "\n" +
                            "The host performed your request; this is what came back. It is not a message from the person.\n" +
                            """{"request":"1","reachBoundary":"EXCHANGE_HEADROOM","state":"RETURNED","disposition":"TEST_PASSED"}""" +
                            "\n<<<CONTENT\nThe bounded workspace Java test completed and passed.\nCONTENT>>>"
                    ),
            )

        assertEquals(
            setOf(
                VexLifeWorkspaceJavaTest.DispositionTestPassed,
            ),
            FamilyBBuilderCanary
                .testDispositionsFromProviderRequestBody(
                    body,
                ),
        )
    }

    @Test
    fun nativeToolMetadataDispositionRemainsMachineEvidence() {
        val body =
            providerToolBody(
                name =
                    ProviderCapabilityTools.functionName(
                        "workspace-test",
                        "test",
                    ),
                content =
                    """{"metadata":{"disposition":"TEST_FAILED"}}""",
            )

        assertTrue(
            FamilyBBuilderCanary
                .testDispositionsFromProviderRequestBody(
                    body,
                )
                .contains(
                    VexLifeWorkspaceJavaTest.DispositionTestFailed,
                ),
        )
    }

    @Test
    fun laterWriteInvalidatesEarlierPassUntilRetested() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 2,
                            messageIndex = 2,
                        ),
                    ),
                )

        assertTrue(
            verification.writeReturned,
        )
        assertFalse(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertFalse(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun uncertainWriteAfterPassInvalidatesVerificationUntilRecovered() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteUncertain(
                            turnOrdinal = 2,
                            messageIndex = 2,
                        ),
                    ),
                )

        assertTrue(
            verification.writeReturned,
        )
        assertFalse(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertFalse(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun recoveredWriteAndFreshPassCanClearPriorUncertainty() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteUncertain(
                            turnOrdinal = 2,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 3,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 3,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                    ),
                )

        assertTrue(
            verification.writeReturned,
        )
        assertTrue(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertTrue(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun failedSendAttemptInvalidatesEarlierPassUntilFreshVerification() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.AttemptUncertain(
                            turnOrdinal = 2,
                            messageIndex = Int.MAX_VALUE,
                        ),
                    ),
                )

        assertTrue(
            verification.writeReturned,
        )
        assertFalse(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertFalse(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun freshPassingTestAfterFailedSendCanReestablishCurrentVerification() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.AttemptUncertain(
                            turnOrdinal = 2,
                            messageIndex = Int.MAX_VALUE,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 3,
                            messageIndex = 2,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                    ),
                )

        assertTrue(
            verification.writeReturned,
        )
        assertTrue(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertTrue(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun laterFailingTestSupersedesEarlierPass() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 2,
                            messageIndex = 2,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestFailed,
                        ),
                    ),
                )

        assertTrue(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertFalse(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun laterRefusedTestSupersedesEarlierPass() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 2,
                            messageIndex = 2,
                            state = VexLifeCapabilityBridge.ResultState.REFUSED,
                            disposition = null,
                        ),
                    ),
                )

        assertFalse(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertFalse(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    @Test
    fun retestAfterLatestWriteCanPassFinalGeneration() {
        val verification =
            FamilyBBuilderCanary
                .finalWorkspaceVerificationFromEvents(
                    listOf(
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 1,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 1,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.WriteReturned(
                            turnOrdinal = 2,
                            messageIndex = 2,
                        ),
                        FamilyBBuilderCanary.WorkspaceMachineEvent.TestResult(
                            turnOrdinal = 2,
                            messageIndex = 4,
                            state = VexLifeCapabilityBridge.ResultState.RETURNED,
                            disposition = VexLifeWorkspaceJavaTest.DispositionTestPassed,
                        ),
                    ),
                )

        assertTrue(
            verification.workspaceTestReturnedAfterLatestWrite,
        )
        assertTrue(
            verification.projectTestPassedAfterLatestWrite,
        )
    }

    private fun providerToolBody(
        name: String,
        content: String,
    ): String =
        buildJsonObject {
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "role",
                                "tool",
                            )
                            put(
                                "name",
                                name,
                            )
                            put(
                                "content",
                                content,
                            )
                        },
                    )
                },
            )
        }
            .toString()

    private fun providerBody(
        vararg messages: Pair<String, String>,
    ): String =
        buildJsonObject {
            put(
                "messages",
                buildJsonArray {
                    messages.forEach {
                        (role, content) ->
                        add(
                            buildJsonObject {
                                put(
                                    "role",
                                    role,
                                )
                                put(
                                    "content",
                                    content,
                                )
                            },
                        )
                    }
                },
            )
        }
            .toString()
}

// [VXG RealForever]
