package vexlife.capability

import java.nio.charset.StandardCharsets
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import vexlife.contract.VexContractJson

class VexLifeCapabilityAtlasTest {
    private val allCapabilityRefs =
        listOf(
            "capability.vexlife.companion.local-inference",
            "capability.vexlife.context.browser-current",
            "capability.vexlife.context.memory-current",
            "capability.vexlife.context.working-continuity",
        )

    private val effectCapabilityRefs =
        listOf(
            VexLifeWorkingFocusDefinitions.CapabilityRef,
            VexLifeWorkspaceEffectDefinitions.WriteRef,
            VexLifeWorkspaceCheckDefinitions.CapabilityRef,
            VexLifeWorkspaceJavaTestDefinitions.CapabilityRef,
        )

    private val reachCapabilityRefs =
        listOf(
            "capability.vexlife.atlas.describe",
            "capability.vexlife.attachment.read",
            "capability.vexlife.continuity.revisit",
            "capability.vexlife.conversation.source-return",
            "capability.vexlife.home.read",
            "capability.vexlife.local-sources.read",
            "capability.vexlife.memory.recall",
            "capability.vexlife.repository.read",
            VexLifeReachDefinitions.BodyState.Ref,
            "capability.vexlife.web.read",
        )

    private fun currentContext() =
        VexLifeCapabilityAtlas.CurrentContext(
            homeRef =
                "home.vexlife-prod.test",
            companionLineageRef =
                "companion-lineage.vexlife.test",
            threadRef =
                "thread.self-development.open-conversation",
            currentRequestEventRef =
                "event.vexlife.request.capability-frame",
            promptReceiptRefOrNull =
                "receipt.vexlife.prompt-context.capability-frame",
            memoryContextRefOrNull =
                "memory-context.vexlife.prompt.capability-frame",
            browserContextRefOrNull =
                "browser-context.vexlife-prod.capability-frame",
            workingContinuityContextRefOrNull =
                "context.vexlife-prod.working-continuity-successor.capability-frame",
            runtimeObservationRefOrNull =
                "observation.vexlife-prod.model-runtime.capability-frame",
        )

    private fun resourceFacts(
        browser: VexLifeCapabilityAtlas.ResourceState =
            VexLifeCapabilityAtlas.ResourceState.AVAILABLE,
        memory: VexLifeCapabilityAtlas.ResourceState =
            VexLifeCapabilityAtlas.ResourceState.AVAILABLE,
        working: VexLifeCapabilityAtlas.ResourceState =
            VexLifeCapabilityAtlas.ResourceState.AVAILABLE,
        runtime: VexLifeCapabilityAtlas.ResourceState =
            VexLifeCapabilityAtlas.ResourceState.AVAILABLE,
    ) =
        listOf(
            VexLifeCapabilityAtlas.ResourceFact(
                resourceRef =
                    "resource.vexlife-prod.browser.current-context",
                state =
                    browser,
                sourceRefs =
                    listOf(
                        "source.browser.capability-frame",
                    ),
            ),
            VexLifeCapabilityAtlas.ResourceFact(
                resourceRef =
                    "resource.vexlife-prod.memory.current-context",
                state =
                    memory,
                sourceRefs =
                    listOf(
                        "source.memory.capability-frame",
                    ),
            ),
            VexLifeCapabilityAtlas.ResourceFact(
                resourceRef =
                    "resource.vexlife-prod.working-continuity.current-successor",
                state =
                    working,
                sourceRefs =
                    listOf(
                        "source.working.capability-frame",
                    ),
            ),
            VexLifeCapabilityAtlas.ResourceFact(
                resourceRef =
                    "resource.vexlife-prod.heretic.qualified-runtime",
                state =
                    runtime,
                sourceRefs =
                    listOf(
                        "source.runtime.capability-frame",
                    ),
            ),
        )

    private fun input(
        grants: List<String> =
            allCapabilityRefs,
        relevant: List<String> =
            allCapabilityRefs,
        roleRef: String =
            VexLifeCapabilityAtlas.CompanionRoleRef,
        platformRef: String =
            VexLifeCapabilityAtlas.MacPlatformRef,
        resources: List<VexLifeCapabilityAtlas.ResourceFact> =
            resourceFacts(),
        tokenBudget: Int =
            1_600,
    ) =
        VexLifeCapabilityAtlas.FrameInput(
            activeRoleRef =
                roleRef,
            platformRef =
                platformRef,
            projectGrantedCapabilityRefs =
                grants,
            relevantCapabilityRefs =
                relevant,
            permissionFacts =
                emptyList(),
            resourceFacts =
                resources,
            currentContext =
                currentContext(),
            sourceRefs =
                listOf(
                    "source.project-grant.capability-frame",
                    "source.role.capability-frame",
                ),
            tokenBudget =
                tokenBudget,
            formedAt =
                Instant.parse(
                    "2026-11-06T12:30:00Z",
                ),
        )

    private fun materializedFrameTokens(
        frame: VexLifeCapabilityAtlas.Frame,
    ): Int {
        val bytes =
            VexContractJson
                .canonicalEncode(
                    frame,
                )
                .toByteArray(
                    StandardCharsets.UTF_8,
                )
                .size
        return maxOf(
            1,
            (
                bytes +
                    3
            ) /
                4,
        ) +
            4
    }

    @Test
    fun registryContainsOnlyCurrentlyGroundedProductCapabilities() {
        val registry =
            VexLifeCapabilityAtlas.registry()

        assertEquals(
            VexLifeCapabilityAtlas.RegistrySchema,
            registry.schemaVersion,
        )
        assertFalse(
            registry.effectAuthorityGranted,
        )
        assertEquals(
            (allCapabilityRefs + reachCapabilityRefs + effectCapabilityRefs).sorted(),
            registry.definitions
                .map {
                    it.capabilityRef
                },
        )
        // Every registered capability names an owner that exists in this source tree.
        assertTrue(registry.definitions.all { java.nio.file.Files.exists(java.nio.file.Path.of(it.sourcePath)) })
        // Context already resident in the prompt has no callable action. Every reach route has
        // an explicit action schema, including Conversation Source Return.
        assertTrue(
            registry.definitions
                .filter { it.capabilityRef in allCapabilityRefs }
                .all { it.actions.isEmpty() },
        )
        assertTrue(
            registry.definitions
                .filter { it.capabilityRef in reachCapabilityRefs }
                .all { it.actions.isNotEmpty() && !it.effectClass.contains("WRITE") },
        )
        val workspaceWrite =
            registry.definitions.single {
                it.capabilityRef == VexLifeWorkspaceEffectDefinitions.WriteRef
            }
        assertEquals(
            "RECOVERY_GUARDED_LOCAL_WRITE",
            workspaceWrite.effectClass,
        )
        assertEquals(
            listOf("write"),
            workspaceWrite.actions.map { it.action },
        )
        assertTrue(
            VexLifeWorkspaceEffectDefinitions.WriteRef !in
                VexLifeReachDefinitions.ProviderToolCapabilityRefs,
            "W1 registers the effect meaning but W2 must earn ordinary-turn availability",
        )
        assertEquals(
            VexLifeReachDefinitions.ProviderToolCapabilityRefs.sorted(),
            registry.definitions
                .filter { it.capabilityRef in VexLifeReachDefinitions.ProviderToolCapabilityRefs }
                .map { it.capabilityRef }
                .sorted(),
        )
        assertTrue(
            registry.definitions.all {
                it.roleRefs ==
                    listOf(
                        VexLifeCapabilityAtlas.CompanionRoleRef,
                    )
            },
        )
        assertTrue(
            registry.definitions.all {
                it.platformRefs ==
                    listOf(
                        VexLifeCapabilityAtlas.MacPlatformRef,
                    )
            },
        )
        assertTrue(
            registry.definitions.all {
                it.sourcePath.startsWith(
                    "src/",
                )
            },
        )
        val bodyState =
            assertNotNull(
                VexLifeCapabilityAtlas.resolveHandle(
                    VexLifeReachDefinitions.BodyState.Scope,
                ),
            )
        assertEquals(
            VexLifeReachDefinitions.BodyState.Ref,
            bodyState.capabilityRef,
        )
        assertEquals(
            listOf(
                VexLifeReachDefinitions.BodyState.Relationship,
            ),
            bodyState.actions.map {
                it.action
            },
        )
        assertEquals(
            VexLifeReachDefinitions.BodyState.Ref,
            bodyState.relationships.single().ref,
        )

        registry.definitions
            .filter {
                it.actions.isNotEmpty()
            }
            .forEach {
                definition ->
                assertFalse(
                    "." in definition.handle,
                    "callable Vex-facing scope must stay one segment: ${definition.handle}",
                )
                definition.actions.forEach {
                    action ->
                    val relationship =
                        definition.relationship(
                            action,
                        )
                    assertEquals(
                        2,
                        relationship.ref.split(".").size,
                        "callable Vex-facing relationship must stay exactly scope.relationship: ${relationship.ref}",
                    )
                }
            }
    }

    @Test
    fun fullIntersectionProducesAvailableFrameWithoutEffectAuthority() {
        val frame =
            VexLifeCapabilityAtlas.formFrame(
                input(),
            )

        assertEquals(
            materializedFrameTokens(
                frame,
            ),
            frame.coverage.usedTokens,
        )
        assertTrue(
            frame.coverage.usedTokens <=
                frame.coverage.tokenBudget,
        )
        assertEquals(
            allCapabilityRefs,
            frame.availableCapabilityRefs,
        )
        assertTrue(
            frame.heldCapabilityEntries.isEmpty(),
        )
        assertTrue(
            frame.unavailableCapabilityRefs.isEmpty(),
        )
        assertTrue(
            frame.unknownCapabilityRefs.isEmpty(),
        )
        assertFalse(
            frame.effectAuthorityGranted,
        )
        assertTrue(
            frame.capabilityEntries.all {
                !it.effectAuthorityGranted &&
                    it.canonicalStage ==
                    VexLifeCapabilityAtlas.Stage.EXECUTABLE
            },
        )
        assertFalse(
            frame.coverage.truncated,
        )
    }

    @Test
    fun effectCapabilityAvailabilityStillDoesNotGrantEffectAuthority() {
        val frame =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    grants = listOf(VexLifeWorkspaceEffectDefinitions.WriteRef),
                    relevant = listOf(VexLifeWorkspaceEffectDefinitions.WriteRef),
                    resources =
                        listOf(
                            VexLifeCapabilityAtlas.ResourceFact(
                                resourceRef = VexLifeWorkspaceEffectDefinitions.ResourceRef,
                                state = VexLifeCapabilityAtlas.ResourceState.AVAILABLE,
                                sourceRefs = listOf("grant.vexlife-prod.workspace.test"),
                            )
                        ),
                    tokenBudget = 1_600,
                )
                    .copy(
                        permissionFacts =
                            listOf(
                                VexLifeCapabilityAtlas.PermissionFact(
                                    permissionRef = VexLifeWorkspaceEffectDefinitions.PermissionRef,
                                    state = VexLifeCapabilityAtlas.PermissionState.GRANTED,
                                    sourceRefs = listOf("grant.vexlife-prod.workspace.test"),
                                )
                            )
                    )
            )

        assertEquals(
            listOf(VexLifeWorkspaceEffectDefinitions.WriteRef),
            frame.availableCapabilityRefs,
        )
        val workspace =
            frame.capabilityEntries.single {
                it.capabilityRef == VexLifeWorkspaceEffectDefinitions.WriteRef
            }
        assertEquals("RECOVERY_GUARDED_LOCAL_WRITE", workspace.effectClass)
        assertFalse(workspace.effectAuthorityGranted)
        assertFalse(frame.effectAuthorityGranted)
    }

    @Test
    fun missingProjectGrantHoldsCapabilityWithoutChangingCanonicalMaturity() {
        val frame =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    grants =
                        allCapabilityRefs.filterNot {
                            it ==
                                "capability.vexlife.context.browser-current"
                        },
                ),
            )
        val browser =
            frame.capabilityEntries
                .single {
                    it.capabilityRef ==
                        "capability.vexlife.context.browser-current"
                }

        assertEquals(
            VexLifeCapabilityAtlas.FrameState.HELD,
            browser.state,
        )
        assertEquals(
            listOf(
                "PROJECT_GRANT_HELD",
            ),
            browser.reasonCodes,
        )
        assertEquals(
            VexLifeCapabilityAtlas.Stage.EXECUTABLE,
            browser.canonicalStage,
        )
    }

    @Test
    fun unknownResourceStaysUnknownAndUnavailableResourceIsHeld() {
        val frame =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    resources =
                        resourceFacts(
                            browser =
                                VexLifeCapabilityAtlas.ResourceState.UNKNOWN,
                            working =
                                VexLifeCapabilityAtlas.ResourceState.UNAVAILABLE,
                        ),
                ),
            )

        assertTrue(
            frame.unknownCapabilityRefs.contains(
                "capability.vexlife.context.browser-current",
            ),
        )
        assertTrue(
            frame.heldCapabilityEntries.any {
                it.capabilityRef ==
                    "capability.vexlife.context.working-continuity" &&
                    it.reasonCodes ==
                    listOf(
                        "RESOURCE_UNAVAILABLE",
                    )
            },
        )
    }

    @Test
    fun roleOrPlatformMismatchIsUnavailableRatherThanExecutable() {
        val roleMismatch =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    roleRef =
                        "role.vex.operations",
                ),
            )
        assertEquals(
            allCapabilityRefs,
            roleMismatch.unavailableCapabilityRefs,
        )

        val platformMismatch =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    platformRef =
                        "platform.browser",
                ),
            )
        assertEquals(
            allCapabilityRefs,
            platformMismatch.unavailableCapabilityRefs,
        )
    }

    @Test
    fun frameIdentityIsOrderingStableButChangesWithCurrentResourceTruth() {
        val first =
            VexLifeCapabilityAtlas.formFrame(
                input(),
            )
        val reordered =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    grants =
                        allCapabilityRefs.reversed(),
                    relevant =
                        allCapabilityRefs.reversed(),
                    resources =
                        resourceFacts().reversed(),
                ),
            )

        assertEquals(
            first,
            reordered,
        )

        val changed =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    resources =
                        resourceFacts(
                            runtime =
                                VexLifeCapabilityAtlas.ResourceState.UNKNOWN,
                        ),
                ),
            )

        assertNotEquals(
            first.semanticFingerprint,
            changed.semanticFingerprint,
        )
        assertTrue(
            changed.unknownCapabilityRefs.contains(
                "capability.vexlife.companion.local-inference",
            ),
        )
    }

    @Test
    fun boundedFrameTruncatesByCanonicalPriorityAndNeverExceedsBudget() {
        val full =
            VexLifeCapabilityAtlas.formFrame(
                input(),
            )
        val bounded =
            VexLifeCapabilityAtlas.formFrame(
                input(
                    tokenBudget =
                        full.coverage.usedTokens -
                            1,
                ),
            )

        assertEquals(
            materializedFrameTokens(
                bounded,
            ),
            bounded.coverage.usedTokens,
        )
        assertTrue(
            bounded.coverage.usedTokens <=
                bounded.coverage.tokenBudget,
        )
        assertTrue(
            bounded.coverage.truncated,
        )
        assertTrue(
            bounded.coverage.omittedCapabilityRefs.isNotEmpty(),
        )
        assertTrue(
            bounded.capabilityEntries.any {
                it.capabilityRef ==
                    "capability.vexlife.companion.local-inference"
            },
            "highest-priority current runtime capability should survive the first bounded cut",
        )
    }

    @Test
    fun unknownCapabilityAndTooSmallHeaderFailClosed() {
        assertFailsWith<IllegalArgumentException> {
            VexLifeCapabilityAtlas.formFrame(
                input(
                    relevant =
                        listOf(
                            "capability.vexlife.not-registered",
                        ),
                ),
            )
        }

        assertFailsWith<IllegalArgumentException> {
            VexLifeCapabilityAtlas.formFrame(
                input(
                    tokenBudget =
                        500,
                )
                    .copy(
                        currentContext =
                            currentContext()
                                .copy(
                                    promptReceiptRefOrNull =
                                        "receipt." +
                                            "x".repeat(
                                                900,
                                            ),
                                ),
                    ),
            )
        }
    }
}

// [VXG RealForever]
