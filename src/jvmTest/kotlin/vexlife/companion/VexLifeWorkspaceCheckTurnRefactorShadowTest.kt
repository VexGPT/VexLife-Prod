package vexlife.companion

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
import vexlife.capability.VexLifeWorkspaceCheckDefinitions
import vexlife.capability.VexLifeWorkspaceTextCheck
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.sources.VexLifeLocalSourcesFamily
import vexlife.workspace.VexLifeWorkspaceChecksFamily

/**
 * Shadow proof for `VexLifeWorkspaceCheckTurnIntegrationTest`.
 *
 * The old proof remains unchanged. Capability-specific grant/path/receipt meaning stays explicit;
 * only repeated Home/runtime/turn/provider mechanics move into `DirectCompanionTurnFixture.kt`.
 */
class VexLifeWorkspaceCheckTurnRefactorShadowTest {
    private val macRealization =
        HereticRuntimeRealization.require(
            modelRef = HereticProductIdentity.ModelRef,
            target = HereticRuntimeRealization.MacArm64,
        )

    @Test
    fun fixtureBackedWorkspaceCheckFailureContinuesTheSameTurn() {
        val scenario = "workspace-check-returned-failure"

        DirectCompanionTurnFixture
            .macCanonical(
                scenario = scenario,
                realization = macRealization,
            )
            .use {
                fixture ->
                val sourceRef =
                    VexLifeLocalSourcesFamily.sourceRefForSha256(
                        DirectCompanionTestRefs.sha256("$scenario-source"),
                    )
                val grant =
                    VexLifeWorkspaceChecksFamily.Grant(
                        grantRef =
                            VexLifeWorkspaceChecksFamily.GrantRefPrefix +
                                DirectCompanionTestRefs.sha256("$scenario-grant"),
                        sourceRef = sourceRef,
                        sourceGrantedAt = "2026-11-25T04:00:00Z",
                        grantedAt = "2026-11-25T04:01:00Z",
                    )
                val checkRuntimeRef =
                    "image.vexlife-prod.private-service." +
                        DirectCompanionTestRefs.sha256("$scenario-runtime").take(32)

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
                                                    VexLifeWorkspaceCheckDefinitions.Handle,
                                                )
                                            }
                                    assertTrue(available)
                                    ScriptedCompanionTransport.assistantText(
                                        VexLifeCapabilityRequest.RequestHeader +
                                            "\n" +
                                            """{"capability":"${VexLifeWorkspaceCheckDefinitions.Handle}","action":"check","arguments":{"source":"$sourceRef","path":"README.md","required":["ready"]}}""",
                                    )
                                },
                                {
                                    call ->
                                    assertTrue(
                                        call.body.contains(
                                            VexLifeWorkspaceTextCheck.DispositionCheckFailed,
                                        ),
                                    )
                                    assertFalse(
                                        call.body.contains("PRIVATE-WORKSPACE-BODY"),
                                    )
                                    ScriptedCompanionTransport.assistantText(
                                        "The check ran and the required text was missing.",
                                    )
                                },
                            ),
                    )

                val hooks =
                    fixture
                        .hooks(transport)
                        .copy(
                            currentWorkspaceCheckGrants = { listOf(grant) },
                            currentWorkspaceCheckRuntimeRef = { checkRuntimeRef },
                            capabilityOwners =
                                VexLifeCapabilityBridge.OwnerBindings(
                                    checkWorkspace = {
                                        _,
                                        operationRef,
                                        observedSourceRef,
                                        request,
                                        ->
                                        assertEquals(sourceRef, observedSourceRef)
                                        assertEquals("README.md", request.relativePath)
                                        VexLifeWorkspaceTextCheck.Outcome.Completed(
                                            VexLifeWorkspaceTextCheck.Receipt(
                                                schemaVersion = VexLifeWorkspaceTextCheck.ReceiptSchema,
                                                processRef = VexLifeWorkspaceCheckDefinitions.ProcessRef,
                                                commandRef = VexLifeWorkspaceCheckDefinitions.CommandRef,
                                                operationRef = operationRef,
                                                workingScopeRef = sourceRef,
                                                resourceLeaseRef =
                                                    VexLifeWorkspaceTextCheck.ResourceLeaseRefPrefix +
                                                        DirectCompanionTestRefs.sha256("$scenario-lease"),
                                                checkGrantRef = grant.grantRef,
                                                runtimeRef = checkRuntimeRef,
                                                relativePath = request.relativePath,
                                                disposition =
                                                    VexLifeWorkspaceTextCheck.DispositionCheckFailed,
                                                exitCode = 0,
                                                timedOut = false,
                                                stdout = "",
                                                stderr = "",
                                                stdoutTruncated = false,
                                                stderrTruncated = false,
                                                observedSha256 =
                                                    DirectCompanionTestRefs.sha256("$scenario-observed"),
                                                bytes = 12,
                                                failures =
                                                    listOf(
                                                        VexLifeWorkspaceTextCheck.Failure(
                                                            VexLifeWorkspaceTextCheck.FailureRequiredMissing,
                                                            0,
                                                        ),
                                                    ),
                                                externalEffectsExecuted = true,
                                                effectAuthorityGranted = true,
                                                currentEffectAuthority = true,
                                            ),
                                        )
                                    },
                                ),
                        )

                val result =
                    fixture.performTurn(
                        human = "Check whether README.md says ready.",
                        hooks = hooks,
                    )

                transport.requireFullyConsumed()
                assertEquals(
                    "The check ran and the required text was missing.",
                    result.content,
                )
                assertEquals(
                    VexLifeCapabilityBridge.ResultState.RETURNED,
                    result.capabilityUses.single().state,
                )
                assertEquals(
                    VexLifeWorkspaceCheckDefinitions.Handle,
                    result.capabilityUses.single().handle,
                )
            }
    }
}

// [VXG RealForever]
