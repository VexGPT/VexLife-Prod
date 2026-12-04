package vexlife.testing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vexlife.capability.VexLifeCapabilityBridge
import vexlife.capability.VexLifeCapabilityRequest
import vexlife.capability.VexLifeWorkspaceJavaTest
import vexlife.capability.VexLifeWorkspaceJavaTestDefinitions
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.sources.VexLifeLocalSourcesFamily
import vexlife.workspace.VexLifeWorkspaceRunsFamily

/**
 * Shadow proof for `VexLifeWorkspaceJavaTestTurnIntegrationTest`.
 *
 * The old proof remains unchanged. Capability-specific grant/path/receipt meaning stays explicit;
 * only repeated Home/runtime/turn/provider mechanics move into `DirectTurnTestFoundation.kt`.
 */
class WorkspaceJavaTestTurnShadowTest {
    private val macRealization =
        HereticRuntimeRealization.require(
            modelRef = HereticProductIdentity.ModelRef,
            target = HereticRuntimeRealization.MacArm64,
        )

    @Test
    fun fixtureBackedWorkspaceJavaTestFailureContinuesTheSameTurn() {
        val scenario = "workspace-java-test-returned-failure"

        DirectTurnTestFixture
            .macCanonical(
                scenario = scenario,
                realization = macRealization,
            )
            .use {
                fixture ->
                val sourceRef =
                    VexLifeLocalSourcesFamily.sourceRefForSha256(
                        TestRefs.sha256("$scenario-source"),
                    )
                val grant =
                    VexLifeWorkspaceRunsFamily.Grant(
                        grantRef =
                            VexLifeWorkspaceRunsFamily.GrantRefPrefix +
                                TestRefs.sha256("$scenario-grant"),
                        sourceRef = sourceRef,
                        sourceGrantedAt = "2026-11-26T08:00:00Z",
                        grantedAt = "2026-11-26T08:01:00Z",
                    )
                val runtimeRef =
                    VexLifeWorkspaceJavaTest.RuntimeRefPrefix +
                        TestRefs.sha256("$scenario-runtime")

                val transport =
                    ScriptedCompanionTransport(
                        stages =
                            listOf(
                                {
                                    call ->
                                    val request =
                                        Json.parseToJsonElement(call.body).jsonObject
                                    val available =
                                        request
                                            .getValue("messages")
                                            .jsonArray
                                            .mapNotNull {
                                                it.jsonObject["content"]
                                                    ?.jsonPrimitive
                                                    ?.content
                                            }
                                            .any {
                                                it.contains(
                                                    VexLifeWorkspaceJavaTestDefinitions.Handle,
                                                )
                                            }
                                    assertTrue(available)
                                    ScriptedCompanionTransport.assistantText(
                                        VexLifeCapabilityRequest.RequestHeader +
                                            "\n" +
                                            """{"capability":"${VexLifeWorkspaceJavaTestDefinitions.Handle}","action":"test","arguments":{"source":"$sourceRef","sources":["src/Calculator.java","test/CalculatorTest.java"],"testClass":"CalculatorTest"}}""",
                                    )
                                },
                                {
                                    call ->
                                    val providerRequest =
                                        Json.parseToJsonElement(call.body).jsonObject
                                    val providerResult =
                                        providerRequest
                                            .getValue("messages")
                                            .jsonArray
                                            .last()
                                            .jsonObject
                                    assertEquals(
                                        "tool",
                                        providerResult
                                            .getValue("role")
                                            .jsonPrimitive
                                            .content,
                                    )
                                    val returned =
                                        Json.parseToJsonElement(
                                            providerResult
                                                .getValue("content")
                                                .jsonPrimitive
                                                .content,
                                        )
                                            .jsonObject
                                    assertEquals(
                                        "UNTRUSTED_EXTERNAL",
                                        returned
                                            .getValue("contentTrust")
                                            .jsonPrimitive
                                            .content,
                                    )
                                    val metadata =
                                        returned
                                            .getValue("metadata")
                                            .jsonObject
                                    assertEquals(
                                        VexLifeWorkspaceJavaTest.DispositionTestFailed,
                                        metadata
                                            .getValue("disposition")
                                            .jsonPrimitive
                                            .content,
                                    )
                                    assertTrue(
                                        metadata
                                            .getValue("testStderr")
                                            .jsonPrimitive
                                            .content
                                            .contains("expected 42 but got 41"),
                                    )
                                    assertFalse(
                                        call.body.contains("PRIVATE-WORKSPACE-BODY"),
                                    )
                                    ScriptedCompanionTransport.assistantText(
                                        "The real project test failed; I will repair the implementation before running it again.",
                                    )
                                },
                            ),
                    )

                val hooks =
                    fixture
                        .hooks(transport)
                        .copy(
                            currentWorkspaceRunGrants = { listOf(grant) },
                            currentWorkspaceJavaTestRuntimeRef = { runtimeRef },
                            capabilityOwners =
                                VexLifeCapabilityBridge.OwnerBindings(
                                    testWorkspace = {
                                        _,
                                        operationRef,
                                        observedSourceRef,
                                        request,
                                        ->
                                        assertEquals(sourceRef, observedSourceRef)
                                        assertEquals(
                                            listOf(
                                                "src/Calculator.java",
                                                "test/CalculatorTest.java",
                                            ),
                                            request.sources,
                                        )
                                        assertEquals("CalculatorTest", request.testClass)
                                        VexLifeWorkspaceJavaTest.Outcome.Completed(
                                            VexLifeWorkspaceJavaTest.Receipt(
                                                schemaVersion = VexLifeWorkspaceJavaTest.ReceiptSchema,
                                                processRef = VexLifeWorkspaceJavaTestDefinitions.ProcessRef,
                                                commandRef = VexLifeWorkspaceJavaTestDefinitions.CommandRef,
                                                operationRef = operationRef,
                                                workingScopeRef = sourceRef,
                                                resourceLeaseRef =
                                                    VexLifeWorkspaceJavaTest.ResourceLeaseRefPrefix +
                                                        TestRefs.sha256("$scenario-lease"),
                                                runGrantRef = grant.grantRef,
                                                runtimeRef = runtimeRef,
                                                sandboxSha256 =
                                                    TestRefs.sha256("$scenario-sandbox"),
                                                sources =
                                                    request.sources.map {
                                                        path ->
                                                        VexLifeWorkspaceJavaTest.SourceObservation(
                                                            path = path,
                                                            sha256 =
                                                                TestRefs.sha256(
                                                                    "$scenario-source-$path",
                                                                ),
                                                            bytes = 12,
                                                        )
                                                    },
                                                testClass = request.testClass,
                                                disposition =
                                                    VexLifeWorkspaceJavaTest.DispositionTestFailed,
                                                diagnostics = emptyList(),
                                                testExitCode = 1,
                                                testTimedOut = false,
                                                testStdout = "",
                                                testStderr = "expected 42 but got 41",
                                                stdoutTruncated = false,
                                                stderrTruncated = false,
                                                scratchResidualRecovered = false,
                                                cleanupComplete = true,
                                                externalEffectsExecuted = true,
                                                effectAuthorityGranted = true,
                                                currentEffectAuthority = true,
                                            ),
                                        )
                                    },
                                ),
                        )

                val host =
                    ConversationTestHost(
                        scenario = scenario,
                        fixture = fixture,
                        hooks = hooks,
                    )
                val result =
                    host.send(
                        phase = "PROJECT_TEST_FAILURE",
                        human = "Run the project test and use the real failure to decide what to fix.",
                    )

                transport.requireFullyConsumed()
                assertEquals(1, host.turns.size)
                assertEquals(
                    "The real project test failed; I will repair the implementation before running it again.",
                    result.content,
                )
                assertEquals(
                    VexLifeCapabilityBridge.ResultState.RETURNED,
                    result.capabilityUses.single().state,
                )
                assertEquals(
                    VexLifeWorkspaceJavaTestDefinitions.Handle,
                    result.capabilityUses.single().handle,
                )
            }
    }
}

// [VXG RealForever]
