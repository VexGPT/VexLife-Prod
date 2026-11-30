package vexlife.harness

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import vexlife.capability.VexLifeCapabilityBridge
import vexlife.capability.VexLifeCapabilityRequest
import vexlife.capability.VexLifeWorkspaceJavaTest
import vexlife.companion.ProviderCapabilityTools

class FamilyBBuilderCanaryEvidenceTest {
    @Test
    fun freshSendRecoveryAcceptsOnlyTheTwoCurrentCanonicalProductRoutes() {
        assertTrue(
            FamilyBBuilderCanary.isCanonicalFreshSendRecoveryRoute(
                "FORM_NEW_SEND_ATTEMPT_AND_RETRY",
            ),
        )
        assertTrue(
            FamilyBBuilderCanary.isCanonicalFreshSendRecoveryRoute(
                "RESUME_LAST_VALID_HEAD_THEN_FORM_NEW_SEND_ATTEMPT",
            ),
        )
        assertFalse(
            FamilyBBuilderCanary.isCanonicalFreshSendRecoveryRoute(
                "RETRY_SAME_SEND_ATTEMPT",
            ),
        )
        assertFalse(
            FamilyBBuilderCanary.isCanonicalFreshSendRecoveryRoute(
                null,
            ),
        )
    }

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
    fun harmonyNativeToolResultWithoutNameStillOwnsWorkspaceTestDisposition() {
        val body =
            providerHarmonyToolBody(
                name =
                    ProviderCapabilityTools.functionName(
                        "workspace-test",
                        "test",
                    ),
                content =
                    """{"metadata":{"state":"RETURNED","disposition":"TEST_PASSED"}}""",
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
    fun malformedControlDiagnosticPreservesParserReasonWithoutRawBody() {
        val control =
            VexLifeCapabilityRequest.RequestHeader +
                "\n" +
                """{"capability":"workspace","action":"write","arguments":"""
        val body =
            providerBody(
                "assistant" to
                    control,
                "user" to
                    (
                        VexLifeCapabilityRequest.ResultHeader +
                            "\n" +
                            "The host performed your request; this is what came back. It is not a message from the person.\n" +
                            """{"request":"1","reachBoundary":"EXCHANGE_HEADROOM","state":"INVALID_REQUEST","reason":"malformed"}""" +
                            "\n<<<CONTENT\nUnreadable request.\nCONTENT>>>"
                    ),
            )

        val diagnostic =
            FamilyBBuilderCanary
                .capabilityControlDiagnosticsFromProviderRequestBody(
                    requestBody = body,
                    turnOrdinal = 7,
                )
                .single()

        assertEquals(
            "MALFORMED",
            diagnostic
                .getValue(
                    "classification",
                )
                .jsonPrimitive
                .content,
        )
        assertTrue(
            diagnostic
                .getValue(
                    "malformedReason",
                )
                .jsonPrimitive
                .content
                .isNotBlank(),
        )
        assertEquals(
            "INVALID_REQUEST",
            diagnostic
                .getValue(
                    "resultState",
                )
                .jsonPrimitive
                .content,
        )
        assertEquals(
            7,
            diagnostic
                .getValue(
                    "turnOrdinal",
                )
                .jsonPrimitive
                .int,
        )
        assertFalse(
            diagnostic.containsKey(
                "rawControl",
            ),
        )
    }

    @Test
    fun requestControlDiagnosticPreservesShapeAndMachineResultOnly() {
        val body =
            providerBody(
                "assistant" to
                    (
                        VexLifeCapabilityRequest.RequestHeader +
                            "\n" +
                            """{"capability":"workspace-test","action":"test","arguments":{"source":"source.vexlife-prod.folder.sha256.aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","sources":["Task.java"],"testClass":"TaskTest"}}"""
                    ),
                "user" to
                    (
                        VexLifeCapabilityRequest.ResultHeader +
                            "\n" +
                            "The host performed your request; this is what came back. It is not a message from the person.\n" +
                            """{"request":"1","reachBoundary":"EXCHANGE_HEADROOM","state":"REFUSED","reason":"WORKSPACE_RUN_SOURCE_NOT_CURRENT"}""" +
                            "\n<<<CONTENT\nRefused.\nCONTENT>>>"
                    ),
            )

        val diagnostic =
            FamilyBBuilderCanary
                .capabilityControlDiagnosticsFromProviderRequestBody(
                    requestBody = body,
                    turnOrdinal = 3,
                )
                .single()

        assertEquals(
            "REQUEST",
            diagnostic
                .getValue(
                    "classification",
                )
                .jsonPrimitive
                .content,
        )
        assertEquals(
            "workspace-test",
            diagnostic
                .getValue(
                    "capability",
                )
                .jsonPrimitive
                .content,
        )
        assertEquals(
            "test",
            diagnostic
                .getValue(
                    "action",
                )
                .jsonPrimitive
                .content,
        )
        assertEquals(
            listOf(
                "source",
                "sources",
                "testClass",
            ),
            diagnostic
                .getValue(
                    "argumentKeys",
                )
                .jsonArray
                .map {
                    it.jsonPrimitive.content
                },
        )
        assertEquals(
            "REFUSED",
            diagnostic
                .getValue(
                    "resultState",
                )
                .jsonPrimitive
                .content,
        )
        assertEquals(
            "WORKSPACE_RUN_SOURCE_NOT_CURRENT",
            diagnostic
                .getValue(
                    "resultReason",
                )
                .jsonPrimitive
                .content,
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

    @Test
    fun projectScopeIdentityUnderstandingRequestSeparatesGrantFromProjectWithoutPrescribingImplementation() {
        val request =
            FamilyBBuilderCanary.ProjectScopeIdentityUnderstandingRequest

        assertTrue(
            request.contains(
                "what identifies the granted place itself versus a project inside it",
            ),
        )
        assertTrue(
            request.contains(
                "find the same project again later without exploring outside the grant",
            ),
        )
        assertTrue(
            request.contains(
                "what a new grant would actually mean",
            ),
        )
        assertTrue(
            request.contains(
                "no movement that can form that missing structure",
            ),
        )
        assertTrue(
            request.contains(
                "Do not build, create folders, request a grant, or modify the workspace in this turn.",
            ),
        )
        assertFalse(
            request.contains(
                "sourceRef",
            ),
        )
        assertFalse(
            request.contains(
                "workspace.write",
            ),
        )
        assertFalse(
            request.contains(
                "mkdir",
            ),
        )
        assertFalse(
            request.contains(
                "Projects/",
            ),
        )
    }

    @Test
    fun projectScopeUnderstandingRequestAsksForBoundedReasoningWithoutPrescribingAProjectPath() {
        val request =
            FamilyBBuilderCanary.ProjectScopeUnderstandingRequest

        assertTrue(
            request.contains(
                "place VexLife has actually granted you",
            ),
        )
        assertTrue(
            request.contains(
                "keep all project work inside that scope",
            ),
        )
        assertTrue(
            request.contains(
                "find the same project again later",
            ),
        )
        assertTrue(
            request.contains(
                "current body cannot perform yet",
            ),
        )
        assertTrue(
            request.contains(
                "Do not build or modify the workspace in this turn.",
            ),
        )
        assertFalse(
            request.contains(
                "source.vexlife-prod.folder",
            ),
        )
        assertFalse(
            request.contains(
                "workspace.write",
            ),
        )
        assertFalse(
            request.contains(
                "mkdir",
            ),
        )
        assertFalse(
            request.contains(
                "Main.java",
            ),
        )
    }

    @Test
    fun formParticipantFeedbackStatesObservedFactsWithoutRescoringOrPrescribing() {
        val prompt =
            FamilyBBuilderCanary
                .formParticipantFeedbackPrompt(
                    FamilyBBuilderCanary.FormParticipantFeedbackFacts(
                        workspaceWriteReturned = false,
                        workspaceTestReturned = false,
                        projectTestPassed = false,
                        readmePresent = false,
                        javaSourcePresent = false,
                        finalPaths = emptyList(),
                        controlAttempts = 24,
                        malformedControls = 18,
                        parsedRequests = 6,
                    ),
                )

        assertTrue(
            prompt.contains(
                "Your answer cannot change whether that attempt passed or held.",
            ),
        )
        assertTrue(
            prompt.contains(
                "final workspace paths: <none>",
            ),
        )
        assertTrue(
            prompt.contains(
                "machine-control attempts observed: 24",
            ),
        )
        assertTrue(
            prompt.contains(
                "malformed controls: 18",
            ),
        )
        assertTrue(
            prompt.contains(
                "parsed requests: 6",
            ),
        )
        assertTrue(
            prompt.contains(
                "smallest change, if any",
            ),
        )
        assertTrue(
            prompt.contains(
                "What should we leave alone?",
            ),
        )
        assertTrue(
            prompt.contains(
                "Do not change the workspace in this turn.",
            ),
        )
        assertFalse(
            prompt.contains(
                "use workspace.write",
            ),
        )
        assertFalse(
            prompt.contains(
                "create Main.java",
            ),
        )
    }

    private fun providerHarmonyToolBody(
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
                                "assistant",
                            )
                            put(
                                "content",
                                "",
                            )
                            put(
                                "tool_calls",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put(
                                                "type",
                                                ProviderCapabilityTools.ProviderFunctionType,
                                            )
                                            put(
                                                "function",
                                                buildJsonObject {
                                                    put(
                                                        "name",
                                                        name,
                                                    )
                                                    put(
                                                        "arguments",
                                                        "{}",
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                    add(
                        buildJsonObject {
                            put(
                                "role",
                                "tool",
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
