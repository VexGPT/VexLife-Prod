package vexlife.companion

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.capability.VexLifeCapabilityBridge
import vexlife.context.VexLifeContextProfile
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.foundational.VexLifeFoundationalField
import vexlife.home.CanonicalVexLifeHomeFixture

class DirectPromptContextProfileTest {
    private fun withHome(block: (Path) -> Unit) {
        val parent = Files.createTempDirectory("vexlife-context-profile-prompt-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        try {
            CanonicalVexLifeHomeFixture.form(home)
            block(home)
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    private fun profile(
        mode: VexLifeContextProfile.FoundationMode,
        text: String = "",
        fingerprint: Char = 'c',
        inputTokenBudget: Int? = null,
    ) =
        VexLifeContextProfile.Effective(
            profileRef = "profile.vexlife.context.test",
            revision = 1,
            definition =
                VexLifeContextProfile.Definition(
                    name = "Test profile",
                    foundationMode = mode,
                    foundationText = text,
                    inputTokenBudget = inputTokenBudget,
                ),
            basedOnProductFoundation =
                VexLifeContextProfile.ProductFoundationIdentity(
                    version = "0.5.2",
                    bodySha256 = "a".repeat(64),
                ),
            fingerprint = fingerprint.toString().repeat(64),
            formedAt = "2026-11-17T20:00:00Z",
            productDefault = false,
            productFoundationChangedSinceSave = false,
        )

    @Test
    fun extendKeepsProductFoundationFirstAndReceiptsThePersonalExtensionSeparately() =
        withHome { home ->
            DirectConversationStore(home).withWriterLease {
                val request =
                    beginRequest(
                        turnRef = "turn.context-profile.extend",
                        requestMessageRef = "message.context-profile.human.extend",
                        content = "How does this profile change your context?",
                    )
                val materialized =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                        foundationalField = VexLifeFoundationalField.readCurrent(),
                        contextProfile =
                            profile(
                                mode = VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT,
                                text = "Prefer explanations that make the causal relationship visible.",
                            ),
                    )

                val system = materialized.messages.first().content
                val productIndex = system.indexOf(VexLifeFoundationalField.ProviderHeader)
                val personalIndex = system.indexOf(DirectPromptContext.ContextProfileFoundationHeader)
                assertTrue(productIndex >= 0)
                assertTrue(personalIndex > productIndex)

                val receipt = materialized.receipt
                assertEquals("EXTEND_PRODUCT_DEFAULT", receipt.contextProfileFoundationMode)
                assertEquals("CARRIED", receipt.profileFoundationState)
                assertTrue(receipt.profileFoundationEstimatedSystemMessageTokens > 0)
                assertTrue(receipt.profileFoundationSourceCharacters > 0)
                assertTrue(receipt.foundationalField != null)

                val refs = receipt.contextComponents.map { it.componentRef }
                assertTrue(DirectPromptContext.ComponentRefs.FoundationalField in refs)
                assertTrue(DirectPromptContext.ComponentRefs.ContextProfileFoundation in refs)
                assertTrue(
                    refs.indexOf(DirectPromptContext.ComponentRefs.FoundationalField) <
                        refs.indexOf(DirectPromptContext.ComponentRefs.ContextProfileFoundation),
                )
            }
        }


    @Test
    fun personalFoundationReplacesTheShippedFoundationWithoutLosingItsProfileProvenance() =
        withHome { home ->
            DirectConversationStore(home).withWriterLease {
                val request =
                    beginRequest(
                        turnRef = "turn.context-profile.personal-foundation",
                        requestMessageRef =
                            "message.context-profile.human.personal-foundation",
                        content = "Use my revised Foundation.",
                    )
                val personal =
                    profile(
                        mode = VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION,
                        text =
                            "My current Foundation can revise earlier Product wording instead of only extending it.",
                    )
                val foundationalField =
                    VexLifeFoundationalField.readCurrent()
                val prepared =
                    DirectPromptContext.projectProviderPreparationPrefix(
                        foundationalField = foundationalField,
                        contextProfile = personal,
                        capabilityRequestsAdmitted = false,
                        providerNativeTools = false,
                    )
                val materialized =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                        foundationalField = foundationalField,
                        contextProfile = personal,
                    )

                val preparedSystem = prepared.messages.single().content
                val system = materialized.messages.first().content
                assertFalse(
                    VexLifeFoundationalField.ProviderHeader in preparedSystem,
                    "a full personal Foundation must not keep the shipped Product Foundation as a mandatory prefix",
                )
                assertTrue(
                    DirectPromptContext.ContextProfileFoundationHeader in preparedSystem,
                )
                assertFalse(
                    VexLifeFoundationalField.ProviderHeader in system,
                )
                assertTrue(
                    personal.definition.foundationText in system,
                )

                val receipt = materialized.receipt
                assertEquals(
                    "PERSONAL_FOUNDATION",
                    receipt.contextProfileFoundationMode,
                )
                assertNull(
                    receipt.foundationalField,
                    "the shipped Foundational Field was not supplied to this turn",
                )
                assertEquals(
                    "CARRIED",
                    receipt.profileFoundationState,
                )
                val refs =
                    receipt.contextComponents.map {
                        it.componentRef
                    }
                assertFalse(
                    DirectPromptContext.ComponentRefs.FoundationalField in refs,
                )
                assertTrue(
                    DirectPromptContext.ComponentRefs.ContextProfileFoundation in refs,
                )
            }
        }

    @Test
    fun personalFoundationAndPriorSelfReasoningComposeWithoutImpersonatingEachOther() =
        withHome { home ->
            DirectConversationStore(home).withWriterLease {
                val priorRequest =
                    beginRequest(
                        turnRef = "turn.context-profile.prior-self.prior",
                        requestMessageRef = "message.context-profile.human.prior-self.prior",
                        content = "Keep track of why you reached your answer.",
                    )
                val priorResponse =
                    appendResponse(
                        request = priorRequest,
                        responseMessageRef = "message.context-profile.vex.prior-self.prior",
                        content = "I reached a provisional answer.",
                        model = "default_model",
                        endpointOrigin = "http://127.0.0.1:8765",
                        runtimeObservationRef = "observation.context-profile.prior-self.prior",
                        invocationEvidenceRef = "evidence.context-profile.prior-self.prior",
                    )
                val priorContext =
                    CanonicalLivedContextFixture.write(
                        productHome = home,
                        request = priorRequest,
                        response = priorResponse,
                        formedAt = Instant.parse("2026-12-13T23:20:00Z"),
                    )
                commitCompletedTurn(
                    request = priorRequest,
                    response = priorResponse,
                    contextSha256 = priorContext.sha256,
                )

                val prior =
                    requireNotNull(
                        immediatePriorCompletedTurn(),
                    )
                val currentRequest =
                    beginRequest(
                        turnRef = "turn.context-profile.prior-self.current",
                        requestMessageRef = "message.context-profile.human.prior-self.current",
                        content = "Reconsider that answer using my current Foundation.",
                    )
                val reasoning =
                    "The prior answer depended on one assumption that the present request now asks me to reconsider."
                val evidenceRef =
                    "evidence.vexlife-prod.context-profile.prior-self"
                val observationRef =
                    "observation.vexlife-prod.context-profile.prior-self"
                val responseBoundReasoning =
                    DirectPromptContext.ResponseBoundReasoning(
                        turnRef = prior.head.turnRef,
                        responseEventRef = prior.responseEvent.eventRef,
                        evidenceRef = evidenceRef,
                        segments =
                            listOf(
                                DirectPromptContext.ResponseBoundReasoningSegment(
                                    stageIndex = 1,
                                    runtimeObservationRef = observationRef,
                                    reasoning = reasoning,
                                    reasoningSha256 = sha256(reasoning),
                                ),
                            ),
                        sourceRefs =
                            listOf(
                                evidenceRef,
                                observationRef,
                                prior.responseEvent.eventRef,
                            ).sorted(),
                    )
                val personal =
                    profile(
                        mode =
                            VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION,
                        text =
                            "My current Foundation asks Vex to stay open to revision while preserving why earlier conclusions were reached.",
                        fingerprint = 'f',
                    )

                val materialized =
                    DirectPromptContext.materializeContinuityAt(
                        conversationOwner = this,
                        prior = prior,
                        currentRequest = currentRequest,
                        responseBoundReasoning = responseBoundReasoning,
                        memoryAvailabilityContext = null,
                        memoryContextAtCap = null,
                        workingContinuityContext = null,
                        browserContext = null,
                        personContext = null,
                        runtimeEvidence = null,
                        sourceReturnProtocolEnabled = false,
                        sourceReturnDiscovery = null,
                        foundationalField = VexLifeFoundationalField.readCurrent(),
                        contextProfile = personal,
                        conversationExtentIncluded = false,
                        capabilityRequestsAdmitted = false,
                        providerNativeTools = false,
                        experimentEffectiveInputTokenBudget = null,
                    )

                val refs =
                    materialized.receipt.contextComponents.map {
                        it.componentRef
                    }
                assertEquals(
                    "PERSONAL_FOUNDATION",
                    materialized.receipt.contextProfileFoundationMode,
                )
                assertEquals(
                    "CARRIED",
                    materialized.receipt.profileFoundationState,
                )
                assertNull(
                    materialized.receipt.foundationalField,
                    "personal Foundation must replace rather than prepend the shipped Product Foundation",
                )
                assertTrue(
                    DirectPromptContext.ComponentRefs.ContextProfileFoundation in refs,
                )
                assertTrue(
                    DirectPromptContext.ComponentRefs.PriorSelfReasoning in refs,
                )
                assertFalse(
                    DirectPromptContext.ComponentRefs.FoundationalField in refs,
                )
                assertTrue(
                    materialized.messages.first().content.contains(
                        personal.definition.foundationText,
                    ),
                    "the complete personal Foundation must ground the same inference that receives Vex's prior reasoning",
                )
                assertTrue(
                    materialized.messages.any {
                        it.content.startsWith(
                            DirectPromptContext.PriorSelfReasoningHeader,
                        ) &&
                            reasoning in it.content
                    },
                    "eligible prior reasoning must remain separately perceivable beside the personal Foundation",
                )
            }
        }

    @Test
    fun productDefaultProfileKeepsProductFoundationAndAddsNoPersonalExtension() =
        withHome { home ->
            DirectConversationStore(home).withWriterLease {
                val request =
                    beginRequest(
                        turnRef = "turn.context-profile.default",
                        requestMessageRef = "message.context-profile.human.default",
                        content = "Use the Product foundation.",
                    )
                val materialized =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                        foundationalField = VexLifeFoundationalField.readCurrent(),
                        contextProfile =
                            profile(
                                mode = VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT,
                            ),
                    )

                assertTrue(
                    materialized.messages.any {
                        VexLifeFoundationalField.ProviderHeader in it.content
                    },
                )
                assertFalse(
                    materialized.messages.any {
                        DirectPromptContext.ContextProfileFoundationHeader in it.content
                    },
                )
                assertTrue(materialized.receipt.foundationalField != null)
                assertEquals(
                    "PRODUCT_DEFAULT",
                    materialized.receipt.contextProfileFoundationMode,
                )
                assertNull(materialized.receipt.profileFoundationState)
                assertTrue(
                    DirectPromptContext.ComponentRefs.FoundationalField in
                        materialized.receipt.contextComponents.map { it.componentRef },
                )
                assertFalse(
                    DirectPromptContext.ComponentRefs.ContextProfileFoundation in
                        materialized.receipt.contextComponents.map { it.componentRef },
                )
            }
        }


    @Test
    fun profileInputBudgetAppliesToTheNextTurnWithoutChangingTheProductCeiling() =
        withHome { home ->
            DirectConversationStore(home).withWriterLease {
                val request =
                    beginRequest(
                        turnRef = "turn.context-profile.input-budget",
                        requestMessageRef = "message.context-profile.human.input-budget",
                        content = "Use a smaller active context for this turn.",
                    )
                val configuredBudget =
                    64_000
                val materialized =
                    DirectPromptContext.materializeContinuity(
                        conversationOwner = this,
                        prior = null,
                        currentRequest = request,
                        contextProfile =
                            profile(
                                mode = VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT,
                                inputTokenBudget = configuredBudget,
                            ),
                        capabilityRequestsAdmitted = true,
                    )

                assertEquals(
                    configuredBudget -
                        VexLifeCapabilityBridge.ExchangeAllowanceTokens,
                    materialized.receipt.inputTokenBudget,
                )
                assertEquals(
                    DirectPromptContext.ReservedOutputTokens,
                    materialized.receipt.reservedOutputTokens,
                )
                assertEquals(
                    DirectPromptContext.HardTokenLimit,
                    materialized.receipt.hardTokenLimit,
                )
                assertNull(
                    materialized.receipt.experimentEffectiveInputTokenBudget,
                )

                assertFailsWith<IllegalArgumentException> {
                    DirectPromptContext.materializeContinuity(
                        conversationOwner = this,
                        prior = null,
                        currentRequest = request,
                        contextProfile =
                            profile(
                                mode = VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT,
                                fingerprint = 'd',
                                inputTokenBudget =
                                    DirectPromptContext.InputTokenBudget +
                                        1,
                            ),
                        capabilityRequestsAdmitted = true,
                    )
                }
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
