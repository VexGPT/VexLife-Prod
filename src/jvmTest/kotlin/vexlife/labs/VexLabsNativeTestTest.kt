package vexlife.labs

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.companion.DirectPromptContext
import vexlife.companion.DirectTurnContextStore
import vexlife.context.VexLifeContextProfile
import vexlife.context.VexLifeContextProfileStore
import vexlife.contract.VexContractJson
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationNavigationOwner
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationRetirementFrontier
import vexlife.conversation.VexLifeConversationRetirementOwner
import vexlife.conversation.VexLifeConversationRetirementPlan
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationSelectionStore
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.foundational.VexLifeFoundationalField
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.home.VexLifeProdHome
import vexlife.home.VexLifeProdHomeFiles
import vexlife.local.VexLifeProdRuntimeSession
import vexlife.logging.VexLogger
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeState
import vexlife.model.heretic.runtime.HereticExecutionTopology
import vexlife.service.VexLifeProdServiceContract

class VexLabsNativeTestTest {
    private val qwenLayerTypes =
        List(64) {
            index ->
            if (
                (index + 1) %
                4 ==
                0
            ) {
                "full_attention"
            } else {
                "linear_attention"
            }
        }

    private val qwenConfig =
        """
        {
          "architectures": ["Qwen3_5ForConditionalGeneration"],
          "model_type": "qwen3_5",
          "text_config": {
            "model_type": "qwen3_5_text",
            "max_position_embeddings": 262144,
            "num_hidden_layers": 64,
            "num_attention_heads": 24,
            "num_key_value_heads": 4,
            "head_dim": 256,
            "full_attention_interval": 4,
            "layer_types": [${qwenLayerTypes.joinToString(",") { "\"$it\"" }}],
            "use_cache": true
          }
        }
        """
            .trimIndent()

    // Architecture-only fixture from p-e-w/gpt-oss-20b-heretic-ara-v3 config.json,
    // revision 6724faaffb39375d935aeb8b1641d19edd3b4752. This is not the full
    // Product-pinned D8A MLX config; observe() still checks that artifact's exact size/hash.
    private val gptOssConfig =
        """
        {
          "architectures": ["GptOssForCausalLM"],
          "model_type": "gpt_oss",
          "max_position_embeddings": 131072,
          "num_hidden_layers": 24,
          "num_attention_heads": 64,
          "num_key_value_heads": 8,
          "head_dim": 64,
          "layer_types": [${List(12) { "\"sliding_attention\",\"full_attention\"" }.joinToString(",")}],
          "sliding_window": 128,
          "use_cache": true
        }
        """.trimIndent()

    private fun runtimeEvidence(): HereticModelConfiguration.QualifiedRuntimeEvidence =
        HereticModelConfiguration.QualifiedRuntimeEvidence(
            runtimeReceiptRef =
                "receipt.vexlife-prod.vex-labs.test",
            runtimeState =
                HereticRuntimeState.Qualified,
            modelRef =
                HereticProductIdentity.ModelRef,
            modelProfileRef =
                HereticProductIdentity.ModelProfileRef,
            artifactRef =
                HereticProductIdentity.ArtifactSetRef,
            artifactContentSetSha256 =
                HereticProductIdentity.ArtifactContentSetSha256,
            runtimeAdapterRef =
                HereticProductIdentity.RuntimeAdapterRef,
            runtimeClass =
                HereticProductIdentity.RuntimeClass,
            endpoint =
                HereticProductIdentity.Endpoint,
            requestModel =
                HereticProductIdentity.RequestModel,
            qualification =
                HereticRuntimeQualification.qualified(),
        )

    private fun activeProfile(): VexLifeContextProfile.Effective =
        VexLifeContextProfile.Effective(
            profileRef =
                VexLifeContextProfile.ProductDefaultRef,
            revision = 0,
            definition =
                VexLifeContextProfile.Definition(
                    name =
                        "VexLife Default",
                ),
            basedOnProductFoundation =
                VexLifeContextProfile.ProductFoundationIdentity(
                    version = null,
                    bodySha256 = null,
                ),
            fingerprint =
                "c".repeat(
                    64,
                ),
            formedAt = null,
            productDefault = true,
            productFoundationChangedSinceSave = false,
        )

    @Test
    fun nativeLabUsesScratchConversationAndTemporaryContextWithoutMutatingRealConversation() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-vex-labs-test-",
            )
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        CanonicalVexLifeHomeFixture.form(
            home,
        )
        val conversation =
            DirectConversationStore(
                home,
            )

        try {
            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.vex-labs.seed",
                        requestMessageRef =
                            "message.vex-labs.human.seed",
                        content =
                            "Historical regression PR488 context must stay outside a fresh Vex Labs conversation.",
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.vex-labs.companion.seed",
                        content =
                            "Canonical Product history remains canonical Product history.",
                        model =
                            HereticProductIdentity.RequestModel,
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vex-labs.seed",
                        invocationEvidenceRef =
                            "evidence.vex-labs.seed",
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = home,
                        request = request,
                        response = response,
                        formedAt =
                            Instant.parse(
                                "2026-11-19T08:00:00Z",
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 =
                        context.sha256,
                )
            }

            val realHeadBefore =
                conversation.current()
                    .head
                    ?.conversationHeadSha256
            val requestBodies =
                mutableListOf<String>()
            val topology =
                HereticExecutionTopology.project(
                    model =
                        HereticModelCatalog.Models.Qwen4B,
                    exactModelConfig =
                        qwenConfig,
                    modelConfigSourceRef =
                        "artifact.test.qwen4b.config",
                )
            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence =
                    ::runtimeEvidence,
                activeContextProfile =
                    ::activeProfile,
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations =
                            emptyList(),
                    )
                },
                currentProductConversationAddress = {
                    VexLifeConversationSelection.LegacyDirect
                },
                currentProductConversationHead = {
                    conversation.current()
                        .head
                        ?.conversationHeadSha256
                },
                transport =
                    DirectCompanionConnection.Transport {
                        call ->
                        requestBodies +=
                            call.body
                        val reply =
                            if (
                                requestBodies.size ==
                                    1
                            ) {
                                "This answer exists only in Vex Labs."
                            } else {
                                "The second Lab turn reused the shared Conversation engine."
                            }
                        DirectCompanionConnection.HttpResult(
                            status = 200,
                            body =
                                """
                                {
                                  "model": "default_model",
                                  "choices": [
                                    {
                                      "finish_reason": "stop",
                                      "message": {
                                        "role": "assistant",
                                        "content": "$reply",
                                        "reasoning": "I can use the scratch Conversation through DirectCompanionTurn."
                                      }
                                    }
                                  ]
                                }
                                """.trimIndent(),
                        )
                    },
                executionTopology = {
                    topology
                },
            )
                .use {
                    labs ->
                    val before =
                        labs.projection()
                    assertEquals(
                        38,
                        before.fields.size,
                    )
                    val profileBudget =
                        before.fields.single {
                            it.fieldRef ==
                                "field.vexlife-prod.context-profile.input-token-budget"
                        }
                    assertEquals(
                        "EDITABLE_LAB_ONLY",
                        profileBudget.labEditability,
                    )
                    assertEquals(
                        "workspace.label.execution-field-context-profile-input-token-budget",
                        profileBudget.label.key,
                    )
                    assertEquals(
                        "workspace.description.vex-labs-edit-context-profile-active",
                        profileBudget.labEditDetail.key,
                    )

                    val promptCache =
                        before.fields.single {
                            it.fieldRef ==
                                "field.vexlife-prod.runtime.prompt-cache-entries"
                        }
                    assertEquals(
                        "workspace.label.execution-field-runtime-prompt-cache-entries",
                        promptCache.label.key,
                    )
                    assertEquals(
                        "workspace.description.execution-field-runtime-prompt-cache-entries-increase",
                        promptCache.increaseConsequence?.key,
                    )
                    assertEquals(
                        0,
                        before.scratchConversationMessageCount,
                    )
                    assertEquals(
                        "EMPTY",
                        before.conversationPreset,
                    )
                    assertEquals(
                        "NONE",
                        before.memoryMode,
                    )
                    assertEquals(
                        null,
                        before.seedConversationHeadSha256,
                    )

                    val result =
                        labs.send(
                            VexLifeProdServiceContract.VexLabsSendRequest(
                                content =
                                    "What would you say with a smaller active context?",
                                inputTokenBudget =
                                    64_000,
                                maximumMemoryTokens =
                                    0,
                                memoryMode =
                                    "NONE",
                            ),
                        )

                    assertEquals(
                        "LAB_TURN_COMPLETED",
                        result.state,
                    )
                    assertEquals(
                        "This answer exists only in Vex Labs.",
                        result.reply,
                    )
                    assertFalse(
                        result.realConversationMutationPerformed,
                    )
                    assertFalse(
                        result.realMemoryMutationPerformed,
                    )
                    assertTrue(
                        result.labConversationMutationPerformed,
                    )
                    assertFalse(
                        result.memoryIncluded,
                    )
                    assertEquals(
                        2,
                        result.projection.scratchConversationMessageCount,
                    )
                    assertEquals(
                        1,
                        requestBodies.size,
                    )
                    assertFalse(
                        requestBodies.first().contains(
                            "Historical regression PR488 context must stay outside a fresh Vex Labs conversation.",
                        ),
                        "fresh Labs must not inherit canonical Conversation bytes by default",
                    )
                    assertTrue(
                        requestBodies.first().contains(
                            "priorCompletedExchanges=0",
                        ),
                        "fresh Labs must tell Vex that its disposable Conversation starts empty",
                    )
                    assertTrue(
                        requestBodies.first().contains(
                            "What would you say with a smaller active context?",
                        ),
                    )

                    val second =
                        labs.send(
                            VexLifeProdServiceContract.VexLabsSendRequest(
                                content =
                                    "And what about the next Lab turn?",
                                inputTokenBudget =
                                    64_000,
                                maximumMemoryTokens =
                                    0,
                                memoryMode =
                                    "NONE",
                            ),
                        )
                    assertEquals(
                        "The second Lab turn reused the shared Conversation engine.",
                        second.reply,
                    )
                    assertEquals(
                        4,
                        second.projection.scratchConversationMessageCount,
                    )
                    assertEquals(
                        2,
                        requestBodies.size,
                    )
                    assertTrue(
                        requestBodies.last().contains(
                            "This answer exists only in Vex Labs.",
                        ),
                        "the second Lab request should carry the first Lab response through the shared Conversation component",
                    )
                    assertTrue(
                        requestBodies.last().contains(
                            "And what about the next Lab turn?",
                        ),
                    )

                    assertEquals(
                        realHeadBefore,
                        conversation.current()
                            .head
                            ?.conversationHeadSha256,
                    )

                    val cleared =
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                controlRef =
                                    VexLabsNativeTest.ControlClearConversation,
                            ),
                        )
                    assertEquals(
                        0,
                        cleared.projection.scratchConversationMessageCount,
                    )
                    assertTrue(
                        cleared.projection.exchanges.isEmpty(),
                    )

                    val reloaded =
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                controlRef =
                                    VexLabsNativeTest.ControlReloadCurrentConversation,
                            ),
                        )
                    assertEquals(
                        2,
                        reloaded.projection.scratchConversationMessageCount,
                    )
                    assertEquals(
                        "CURRENT_SNAPSHOT",
                        reloaded.projection.conversationPreset,
                    )
                    assertEquals(
                        realHeadBefore,
                        reloaded.projection.seedConversationHeadSha256,
                    )

                    val restored =
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                controlRef =
                                    VexLabsNativeTest.ControlRestoreDefaults,
                            ),
                        )
                    assertEquals(
                        "EMPTY",
                        restored.projection.conversationPreset,
                    )
                    assertEquals(
                        "NONE",
                        restored.projection.memoryMode,
                    )
                    assertEquals(
                        0,
                        restored.projection.scratchConversationMessageCount,
                    )
                    assertEquals(
                        null,
                        restored.projection.seedConversationHeadSha256,
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun savedPersonalFoundationRevisionsGroundFreshLabSends() {
        val (parent, home) = newAddressedHome()
        val canonicalAddress = VexLifeConversationSelection.LegacyDirect
        val productFoundation = activeProfile().basedOnProductFoundation
        val firstFoundation =
            """
            Complete personal Foundation alpha.

            Keep the exact phrase "alpha-only-grounding" and its whole paragraph.
            This final sentence belongs only to the first saved revision.
            """.trimIndent()
        val secondFoundation =
            """
            Complete personal Foundation beta.

            Keep the exact phrase "beta-only-grounding" and its whole paragraph.
            This different final sentence belongs only to the second saved revision.
            """.trimIndent()
        val firstPrompt = "The first isolated Foundation experiment."
        val firstReply = "The first isolated Lab response."
        val firstReasoning = "Private reasoning from the first isolated Lab only."
        val requestBodies = mutableListOf<String>()

        try {
            completeAddressedTurn(
                home,
                canonicalAddress,
                "personal-foundation-canonical",
                "Canonical history must remain outside both Foundation experiments.",
            )
            VexLifeConversationSelectionStore(home).select(canonicalAddress)
            val canonicalHead = addressedHead(home, canonicalAddress)
            val profiles = VexLifeContextProfileStore(home)
            val firstSaved =
                profiles.save(
                    profileRef = null,
                    definition =
                        VexLifeContextProfile.Definition(
                            name = "Personal Foundation experiment",
                            description = "A complete saved Foundation, not a Product extension.",
                            foundationMode = VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION,
                            foundationText = firstFoundation,
                            inputTokenBudget = 96_000,
                        ),
                    productFoundation = productFoundation,
                )
            assertEquals(1, firstSaved.revision)
            profiles.restoreProductDefault(productFoundation)
            assertEquals(firstSaved, profiles.selectSaved(firstSaved.profileRef, productFoundation))
            assertEquals(firstSaved, VexLifeContextProfileStore(home).readActive(productFoundation))

            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence = ::runtimeEvidence,
                activeContextProfile = {
                    VexLifeContextProfileStore(home).readActive(productFoundation)
                },
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations = emptyList(),
                    )
                },
                currentProductConversationAddress = { selectedAddress(home) },
                currentProductConversationHead = { addressedHead(home, canonicalAddress) },
                transport =
                    DirectCompanionConnection.Transport {
                        call ->
                        requestBodies += call.body
                        val isFirst = requestBodies.size == 1
                        DirectCompanionConnection.HttpResult(
                            status = 200,
                            body =
                                """
                                {
                                  "model": "default_model",
                                  "choices": [{
                                    "finish_reason": "stop",
                                    "message": {
                                      "role": "assistant",
                                      "content": ${JsonPrimitive(if (isFirst) firstReply else "The fresh revised Lab response.")},
                                      "reasoning": ${JsonPrimitive(if (isFirst) firstReasoning else "Private reasoning from the revised Lab only.")}
                                    }
                                  }]
                                }
                                """.trimIndent(),
                        )
                    },
                executionTopology = {
                    HereticExecutionTopology.project(
                        model = HereticModelCatalog.Models.Qwen4B,
                        exactModelConfig = qwenConfig,
                        modelConfigSourceRef = "artifact.test.qwen4b.config",
                    )
                },
            ).use {
                labs ->
                fun assertSavedFoundationRequest(
                    saved: VexLifeContextProfile.Effective,
                    result: VexLifeProdServiceContract.VexLabsSendResult,
                ) {
                    assertEquals("LAB_TURN_COMPLETED", result.state)
                    assertEquals(requestBodies.last(), result.providerRequestBody)
                    val messages =
                        VexContractJson.decode<JsonObject>(requestBodies.last())
                            .getValue("messages").jsonArray.map { it.jsonObject }
                    val system =
                        messages.filter { it.getValue("role").jsonPrimitive.content == "system" }
                            .joinToString("\n") { it.getValue("content").jsonPrimitive.content }
                    assertTrue(saved.definition.foundationText in system)
                    assertFalse(VexLifeFoundationalField.ProviderHeader in system)
                    assertTrue("mode=PERSONAL_FOUNDATION" in system)

                    // Labs keeps its temporary identity; bind that identity to the whole saved
                    // definition at the temporary budget, not to an invented saved-revision receipt.
                    val labDefinition = saved.definition.copy(inputTokenBudget = 64_000)
                    val labFingerprint =
                        MessageDigest.getInstance("SHA-256")
                            .digest(VexContractJson.canonicalEncode(labDefinition).toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) }
                    assertTrue("profileRef=profile.vexlife.context.vex-labs-native-test" in system)
                    assertTrue("revision=0" in system)
                    assertTrue("profileFingerprint=$labFingerprint" in system)
                    val scratchRoot = scratchRootsFor(home).single()
                    val head = assertNotNull(DirectConversationStore(scratchRoot).current().head)
                    val receipt = assertNotNull(DirectTurnContextStore(scratchRoot).read(head.turnRef)).promptContext
                    assertEquals(labFingerprint, receipt.contextProfileFingerprint)
                    assertEquals("PERSONAL_FOUNDATION", receipt.contextProfileFoundationMode)
                    assertEquals("CARRIED", receipt.profileFoundationState)
                    assertNull(receipt.foundationalField)
                    assertEquals(64_000, result.promptInputTokenBudget)
                    assertEquals(saved, VexLifeContextProfileStore(home).readActive(productFoundation))
                    assertEquals(96_000, saved.definition.inputTokenBudget)
                    assertFalse(result.realConversationMutationPerformed)
                    assertFalse(result.realMemoryMutationPerformed)
                    assertFalse(result.memoryIncluded)
                    assertEquals(canonicalHead, addressedHead(home, canonicalAddress))
                    assertEquals(canonicalAddress, selectedAddress(home))
                    assertFalse(requestBodies.last().contains("Canonical history must remain outside both Foundation experiments."))
                }

                val first = sendAddressedLab(labs, firstPrompt)
                assertSavedFoundationRequest(firstSaved, first)
                assertEquals(1, requestBodies.size)
                assertEquals(firstReasoning, first.sealedHumanReasoning)
                assertEquals(2, first.projection.scratchConversationMessageCount)
                val firstScratchRoot = scratchRootsFor(home).single()

                val secondSaved =
                    profiles.save(
                        profileRef = firstSaved.profileRef,
                        definition = firstSaved.definition.copy(foundationText = secondFoundation),
                        productFoundation = productFoundation,
                    )
                assertEquals(firstSaved.profileRef, secondSaved.profileRef)
                assertEquals(2, secondSaved.revision)
                assertNotEquals(firstSaved.fingerprint, secondSaved.fingerprint)
                profiles.restoreProductDefault(productFoundation)
                assertEquals(secondSaved, profiles.selectSaved(secondSaved.profileRef, productFoundation))
                assertEquals(secondSaved, VexLifeContextProfileStore(home).readActive(productFoundation))

                val cleared =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlClearConversation,
                        ),
                    ).projection
                assertEquals("EMPTY", cleared.conversationPreset)
                assertEquals("NONE", cleared.memoryMode)
                assertEquals(0, cleared.scratchConversationMessageCount)
                assertTrue(cleared.exchanges.isEmpty())
                assertFalse(Files.exists(firstScratchRoot))

                val second = sendAddressedLab(labs, "The fresh experiment uses the revised Foundation.")
                assertSavedFoundationRequest(secondSaved, second)
                assertEquals(2, requestBodies.size)
                assertEquals(2, second.projection.scratchConversationMessageCount)
                assertEquals(1, second.projection.exchanges.size)
                assertTrue("priorCompletedExchanges=0" in requestBodies.last())
                listOf("alpha-only-grounding", firstPrompt, firstReply, firstReasoning).forEach {
                    prior ->
                    assertFalse(prior in requestBodies.last(), "a cleared Lab must not carry prior experiment content")
                }
                assertFalse(DirectPromptContext.PriorSelfReasoningHeader in requestBodies.last())
            }
            assertTrue(scratchRootsFor(home).isEmpty())
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun canonicalHomeIdentityChangeReformsDisposableScratchWithoutImportingConversation() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-vex-labs-home-currentness-test-",
            )
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        val replacementHome =
            parent.resolve(
                "Replacement-VexLife-Prod",
            )
        CanonicalVexLifeHomeFixture.form(
            home,
        )
        CanonicalVexLifeHomeFixture.form(
            replacementHome,
            deviceSuffix = "00000000-0000-0000-0000-000000000101",
            lineageSuffix = "00000000-0000-0000-0000-000000000102",
        )
        val conversation =
            DirectConversationStore(
                home,
            )
        val topology =
            HereticExecutionTopology.project(
                model =
                    HereticModelCatalog.Models.Qwen4B,
                exactModelConfig =
                    qwenConfig,
                modelConfigSourceRef =
                    "artifact.test.qwen4b.config",
            )

        try {
            val originalHome =
                requireNotNull(
                    VexLifeProdHomeFiles.observeExisting(
                        home,
                    ),
                )
            val replacement =
                requireNotNull(
                    VexLifeProdHomeFiles.observeExisting(
                        replacementHome,
                    ),
                )
            assertTrue(
                originalHome.manifest.homeRef !=
                    replacement.manifest.homeRef,
            )

            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence =
                    ::runtimeEvidence,
                activeContextProfile =
                    ::activeProfile,
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations =
                            emptyList(),
                    )
                },
                currentProductConversationAddress = {
                    VexLifeConversationSelection.LegacyDirect
                },
                currentProductConversationHead = {
                    conversation.current()
                        .head
                        ?.conversationHeadSha256
                },
                transport =
                    DirectCompanionConnection.Transport {
                        DirectCompanionConnection.HttpResult(
                            status = 200,
                            body =
                                """
                                {
                                  "model": "default_model",
                                  "choices": [
                                    {
                                      "finish_reason": "stop",
                                      "message": {
                                        "role": "assistant",
                                        "content": "Disposable Lab reply."
                                      }
                                    }
                                  ]
                                }
                                """.trimIndent(),
                        )
                    },
                executionTopology = {
                    topology
                },
            )
                .use {
                    labs ->
                    assertEquals(
                        0,
                        labs.projection()
                            .scratchConversationMessageCount,
                    )
                    val completed =
                        labs.send(
                            VexLifeProdServiceContract.VexLabsSendRequest(
                                content =
                                    "Create one disposable scratch exchange.",
                                inputTokenBudget =
                                    64_000,
                                maximumMemoryTokens =
                                    0,
                                memoryMode =
                                    "NONE",
                            ),
                        )
                    assertEquals(
                        2,
                        completed.projection.scratchConversationMessageCount,
                    )
                    assertEquals(
                        1,
                        completed.projection.exchanges.size,
                    )

                    Files.copy(
                        replacementHome.resolve(
                            VexLifeProdHome.HomeManifestRelativePath,
                        ),
                        home.resolve(
                            VexLifeProdHome.HomeManifestRelativePath,
                        ),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                    Files.copy(
                        replacementHome.resolve(
                            "devices/${replacement.manifest.currentDeviceRef}.json",
                        ),
                        home.resolve(
                            "devices/${replacement.manifest.currentDeviceRef}.json",
                        ),
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                    assertEquals(
                        replacement.manifest.homeRef,
                        requireNotNull(
                            VexLifeProdHomeFiles.observeExisting(
                                home,
                            ),
                        )
                            .manifest
                            .homeRef,
                    )

                    val realigned =
                        labs.projection()
                    assertEquals(
                        "EMPTY",
                        realigned.conversationPreset,
                    )
                    assertEquals(
                        0,
                        realigned.scratchConversationMessageCount,
                    )
                    assertEquals(
                        null,
                        realigned.seedConversationHeadSha256,
                    )
                    assertTrue(
                        realigned.exchanges.isEmpty(),
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }
    @Test
    fun lowContextBudgetIsHeldWithPromptOwnedMinimumInsteadOfCallingTheModel() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-vex-labs-admission-test-",
            )
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        CanonicalVexLifeHomeFixture.form(
            home,
        )
        val conversation =
            DirectConversationStore(
                home,
            )
        val realHeadBefore =
            conversation.current()
                .head
                ?.conversationHeadSha256
        var providerCalls =
            0
        val topology =
            HereticExecutionTopology.project(
                model =
                    HereticModelCatalog.Models.Qwen4B,
                exactModelConfig =
                    qwenConfig,
                modelConfigSourceRef =
                    "artifact.test.qwen4b.config",
            )

        try {
            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence =
                    ::runtimeEvidence,
                activeContextProfile =
                    ::activeProfile,
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations =
                            emptyList(),
                    )
                },
                currentProductConversationAddress = {
                    VexLifeConversationSelection.LegacyDirect
                },
                currentProductConversationHead = {
                    conversation.current()
                        .head
                        ?.conversationHeadSha256
                },
                transport =
                    DirectCompanionConnection.Transport {
                        providerCalls +=
                            1
                        error(
                            "provider must not be called when the Prompt owner holds admission",
                        )
                    },
                executionTopology = {
                    topology
                },
            )
                .use {
                    labs ->
                    lateinit var held: VexLifeProdServiceContract.VexLabsSendResult
                    VexLogger.capturing {
                        records ->
                        held =
                            labs.send(
                                VexLifeProdServiceContract.VexLabsSendRequest(
                                    content =
                                        "Can this tiny context fit one real Lab turn?",
                                    inputTokenBudget =
                                        1,
                                    maximumMemoryTokens =
                                        0,
                                    memoryMode =
                                        "NONE",
                                ),
                            )
                        val promptHeld =
                            records.single {
                                it.fact ==
                                    VexLogger.Fact.PromptAdmissionHeld.wire
                            }
                        assertEquals(
                            "prompt",
                            promptHeld.owner,
                        )
                        assertEquals(
                            "1",
                            promptHeld.refs["requestedInputTokens"],
                        )
                        assertTrue(
                            requireNotNull(
                                promptHeld.refs["minimumInputTokens"],
                            )
                                .toInt() >
                                1,
                        )
                        assertEquals(
                            null,
                            promptHeld.detail,
                        )
                    }

                    assertEquals(
                        0,
                        providerCalls,
                    )
                    assertEquals(
                        "HELD_CONTEXT_BUDGET",
                        held.state,
                    )
                    assertEquals(
                        null,
                        held.reply,
                    )
                    assertTrue(
                        requireNotNull(
                            held.admission,
                        )
                            .minimumInputTokenBudget >
                            held.promptInputTokenBudget,
                    )
                    assertEquals(
                        held.admission,
                        held.projection.lastAdmission,
                    )
                    assertEquals(
                        realHeadBefore,
                        conversation.current()
                            .head
                            ?.conversationHeadSha256,
                    )
                    assertTrue(
                        held.projection.fields.any {
                            it.fieldRef ==
                                "field.vexlife-prod.context-profile.input-token-budget" &&
                                it.labObservedMinimumValue ==
                                held.admission
                                    ?.minimumInputTokenBudget
                                    ?.toString()
                        },
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun lowContextDistinguishesMandatoryCurrentStateFromExactImmediatePriorFloor() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-vex-labs-prior-floor-test-",
            )
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        CanonicalVexLifeHomeFixture.form(
            home,
        )
        val conversation =
            DirectConversationStore(
                home,
            )

        try {
            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.vex-labs.large-seed",
                        requestMessageRef =
                            "message.vex-labs.human.large-seed",
                        content =
                            "x".repeat(
                                6_000,
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.vex-labs.companion.large-seed",
                        content =
                            "y".repeat(
                                6_000,
                            ),
                        model =
                            HereticProductIdentity.RequestModel,
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vex-labs.large-seed",
                        invocationEvidenceRef =
                            "evidence.vex-labs.large-seed",
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = home,
                        request = request,
                        response = response,
                        formedAt =
                            Instant.parse(
                                "2026-11-19T09:00:00Z",
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 =
                        context.sha256,
                )
            }

            val topology =
                HereticExecutionTopology.project(
                    model =
                        HereticModelCatalog.Models.Qwen4B,
                    exactModelConfig =
                        qwenConfig,
                    modelConfigSourceRef =
                        "artifact.test.qwen4b.config",
                )
            var providerCalls =
                0

            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence =
                    ::runtimeEvidence,
                activeContextProfile =
                    ::activeProfile,
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations =
                            emptyList(),
                    )
                },
                currentProductConversationAddress = {
                    VexLifeConversationSelection.LegacyDirect
                },
                currentProductConversationHead = {
                    conversation.current()
                        .head
                        ?.conversationHeadSha256
                },
                transport =
                    DirectCompanionConnection.Transport {
                        providerCalls +=
                            1
                        error(
                            "provider must not be called while the exact prior turn is outside the Lab budget",
                        )
                    },
                executionTopology = {
                    topology
                },
            )
                .use {
                    labs ->
                    val seeded =
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                controlRef =
                                    VexLabsNativeTest.ControlReloadCurrentConversation,
                            ),
                        )
                    assertEquals(
                        "CURRENT_SNAPSHOT",
                        seeded.projection.conversationPreset,
                    )
                    assertEquals(
                        2,
                        seeded.projection.scratchConversationMessageCount,
                    )

                    var requested =
                        1
                    var held =
                        labs.send(
                            VexLifeProdServiceContract.VexLabsSendRequest(
                                content =
                                    "Find the exact admission floor.",
                                inputTokenBudget =
                                    requested,
                                maximumMemoryTokens =
                                    0,
                                memoryMode =
                                    "NONE",
                            ),
                        )
                    assertEquals(
                        "CURRENT_TURN_FIXED_CONTEXT",
                        requireNotNull(
                            held.admission,
                        )
                            .reason,
                    )

                    var admissionSteps =
                        0
                    while (
                        held.admission
                            ?.reason !=
                            "IMMEDIATE_PRIOR_REQUIRED" &&
                        admissionSteps <
                            16
                    ) {
                        requested =
                            requireNotNull(
                                held.admission,
                            )
                                .minimumInputTokenBudget
                        held =
                            labs.send(
                                VexLifeProdServiceContract.VexLabsSendRequest(
                                    content =
                                        "Find the exact admission floor.",
                                    inputTokenBudget =
                                        requested,
                                    maximumMemoryTokens =
                                        0,
                                    memoryMode =
                                        "NONE",
                                ),
                            )
                        assertEquals(
                            "HELD_CONTEXT_BUDGET",
                            held.state,
                        )
                        admissionSteps +=
                            1
                    }

                    val priorAdmission =
                        requireNotNull(
                            held.admission,
                        )
                    assertEquals(
                        "IMMEDIATE_PRIOR_REQUIRED",
                        priorAdmission.reason,
                    )
                    assertTrue(
                        priorAdmission.immediatePriorTokens >
                            0,
                    )
                    assertTrue(
                        priorAdmission.minimumInputTokenBudget >
                            priorAdmission.fixedContextTokens,
                    )
                    assertEquals(
                        0,
                        providerCalls,
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun gptOssSelectedRuntimeProjectsFreshLab() {
        val (parent, home) = newAddressedHome()
        val model = HereticModelCatalog.Models.GptOss20B
        val runtime =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.vex-labs.gpt-oss-test",
                runtimeState = HereticRuntimeState.Qualified,
                modelRef = model.modelRef,
                modelProfileRef = model.identity.modelProfileRef,
                artifactRef = model.identity.artifactSetRef,
                artifactContentSetSha256 = model.identity.artifactContentSetSha256,
                runtimeAdapterRef = model.identity.runtimeAdapterRef,
                runtimeClass = model.identity.runtimeClass,
                endpoint = model.identity.endpoint,
                requestModel = model.identity.requestModel,
                qualification = HereticRuntimeQualification.qualified(),
            )
        val selected =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.gpt-oss-selected",
                "channel.vex-labs.gpt-oss-selected",
            )
        var modelRequests = 0
        try {
            completeAddressedTurn(home, selected, "gpt-oss-source", "Existing canonical Conversation.")
            VexLifeConversationSelectionStore(home).select(selected)
            val selectedHead = assertNotNull(addressedHead(home, selected))
            VexLabsNativeTest(
                productHome = home,
                currentRuntimeEvidence = { runtime },
                activeContextProfile = ::activeProfile,
                personContext = {
                    DirectPromptContext.PersonContext(
                        replyLanguage = "en",
                        replyLanguageName = "English",
                        privateConversations = emptyList(),
                    )
                },
                currentProductConversationAddress = { selectedAddress(home) },
                currentProductConversationHead = {
                    selectedAddress(home)?.let { addressedHead(home, it) }
                },
                transport =
                    DirectCompanionConnection.Transport {
                        modelRequests += 1
                        error("rendering a fresh Lab must not send a model request")
                    },
                executionTopology = {
                    HereticExecutionTopology.project(
                        model = requireNotNull(HereticModelCatalog.entry(runtime.modelRef)),
                        exactModelConfig = gptOssConfig,
                        modelConfigSourceRef = "artifact.test.gpt-oss-20b.architecture-only",
                    )
                },
            ).use {
                labs ->
                val projection = labs.projection()
                assertEquals("READY", projection.state)
                assertEquals(model.modelRef, projection.modelRef)
                assertEquals(model.identity.modelProfileRef, projection.modelProfileRef)
                assertEquals("EMPTY", projection.conversationPreset)
                assertEquals("NONE", projection.memoryMode)
                assertEquals("EMPTY", projection.defaults.conversationPreset)
                assertEquals("NONE", projection.defaults.memoryMode)
                assertEquals(0, projection.scratchConversationMessageCount)
                assertEquals(null, projection.seedConversationHeadSha256)
                assertEquals(selectedHead, projection.currentProductConversationHeadSha256)
                assertTrue(projection.exchanges.isEmpty())
                assertFalse(projection.effectsPerformed)
                val fields = projection.fields.associateBy { it.fieldRef }
                assertEquals("gpt_oss", fields.getValue("field.vexlife-prod.model.type").currentValue)
                assertEquals("12", fields.getValue("field.vexlife-prod.model.full-attention-layers").currentValue)
                assertEquals("0", fields.getValue("field.vexlife-prod.model.linear-attention-layers").currentValue)
                assertEquals(null, fields.getValue("field.vexlife-prod.model.full-attention-interval").currentValue)
            }
            assertEquals(0, modelRequests)
            assertEquals(selected, selectedAddress(home))
            assertEquals(selectedHead, addressedHead(home, selected))
            assertEquals(2, DirectConversationStore(home, selected.threadRef, selected.channelRef).current().canonicalEvents.size)
            assertTrue(scratchRootsFor(home).isEmpty())
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun scratchHomeIsOwnedByCanonicalHomeAndCleansOnlyItsChildren() {
        val (parent, home) = newAddressedHome()
        val scratchParent = home.resolve("runtime/vexlife-prod/labs")
        val sibling = scratchParent.resolve("unrelated-sibling.txt")
        val siblingText = "This sibling is not owned by the active Lab scratch."
        val canonicalManifest = home.resolve(VexLifeProdHome.HomeManifestRelativePath)
        val manifestBefore = Files.readAllBytes(canonicalManifest)
        val requests = mutableListOf<String>()
        val formedRoots = mutableListOf<Path>()
        try {
            assertFalse(Files.exists(scratchParent, LinkOption.NOFOLLOW_LINKS))
            addressedLab(home, requestBodies = requests).use {
                labs ->
                assertEquals("EMPTY", labs.projection().conversationPreset)
                val initial = scratchRootsFor(home).single()
                formedRoots.add(initial)
                assertEquals(scratchParent, initial.parent)
                assertTrue(initial.startsWith(home))
                assertTrue(
                    manifestBefore.contentEquals(
                        Files.readAllBytes(initial.resolve(VexLifeProdHome.HomeManifestRelativePath)),
                    ),
                )
                Files.writeString(sibling, siblingText)

                val cleared =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlClearConversation,
                        ),
                    ).projection
                val afterClear = scratchRootsFor(home).single()
                formedRoots.add(afterClear)
                assertEquals("EMPTY", cleared.conversationPreset)
                assertEquals(scratchParent, afterClear.parent)
                assertFalse(Files.exists(initial, LinkOption.NOFOLLOW_LINKS))
                assertEquals(siblingText, Files.readString(sibling))

                val restored =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlRestoreDefaults,
                        ),
                    ).projection
                val afterRestore = scratchRootsFor(home).single()
                formedRoots.add(afterRestore)
                assertEquals("EMPTY", restored.conversationPreset)
                assertEquals("NONE", restored.memoryMode)
                assertEquals(scratchParent, afterRestore.parent)
                assertFalse(Files.exists(afterClear, LinkOption.NOFOLLOW_LINKS))
                assertEquals(siblingText, Files.readString(sibling))
            }
            assertEquals(3, formedRoots.toSet().size)
            assertTrue(formedRoots.none { Files.exists(it, LinkOption.NOFOLLOW_LINKS) })
            assertTrue(scratchRootsFor(home).isEmpty())
            assertEquals(siblingText, Files.readString(sibling))
            assertTrue(manifestBefore.contentEquals(Files.readAllBytes(canonicalManifest)))
            assertTrue(requests.isEmpty(), "forming, clearing and restoring scratch must not send a model request")
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun retiredLegacyConversationDoesNotBlockFreshLabClearOrRestoreDefaults() {
        val (parent, home) = newAddressedHome()
        val legacy = VexLifeConversationSelection.LegacyDirect
        val selected =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.selected",
                "channel.vex-labs.selected",
            )
        try {
            completeAddressedTurn(home, legacy, "legacy", "Retired legacy history.")
            completeAddressedTurn(home, selected, "selected", "Canonical selected history.")
            VexLifeConversationSelectionStore(home).select(selected)
            val retiring =
                VexLifeConversationRetirementFamily.Address(
                    legacy.threadRef,
                    legacy.channelRef,
                )
            val plan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = retiring,
                )
            VexLifeConversationRetirementOwner.beginNonSelected(
                productHome = home,
                plan = plan,
                effect = VexLifeConversationRetirementFamily.Effect.Retire(retiring),
                runtimeTurnState = VexLifeConversationTurnFamily.Ready,
                instanceRef = "instance.vex-labs.retire-legacy",
                retirementRef = "retirement.vex-labs.legacy",
            )
            val frontier =
                assertNotNull(
                    VexLifeConversationRetirementFrontier.readCurrent(home, legacy.threadRef),
                )
            assertFailsWith<IllegalArgumentException> {
                DirectConversationStore(home).current()
            }
            val selectedHead = addressedHead(home, selected)
            val requests = mutableListOf<String>()
            addressedLab(home, requestBodies = requests).use {
                labs ->
                val initial = labs.projection()
                assertEquals("READY", initial.state)
                assertEquals("EMPTY", initial.conversationPreset)
                assertEquals("NONE", initial.memoryMode)
                assertEquals("EMPTY", initial.defaults.conversationPreset)
                assertEquals("NONE", initial.defaults.memoryMode)
                assertEquals(0, initial.scratchConversationMessageCount)
                assertEquals(null, initial.seedConversationHeadSha256)

                val sent = sendAddressedLab(labs, "Use only this fresh Lab request.")
                assertEquals(2, sent.projection.scratchConversationMessageCount)
                assertFalse(requests.single().contains("Retired legacy history."))
                assertFalse(requests.single().contains("Canonical selected history."))

                labs.control(
                    VexLifeProdServiceContract.VexLabsControlRequest(
                        VexLabsNativeTest.ControlUseCurrentMemory,
                    ),
                )
                val cleared =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlClearConversation,
                        ),
                    ).projection
                assertEquals("EMPTY", cleared.conversationPreset)
                assertEquals("CURRENT", cleared.memoryMode, "Clear preserves the explicit Memory choice")
                assertEquals(0, cleared.scratchConversationMessageCount)
                val restored =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlRestoreDefaults,
                        ),
                    ).projection
                assertEquals("EMPTY", restored.conversationPreset)
                assertEquals("NONE", restored.memoryMode)
                assertEquals("EMPTY", restored.defaults.conversationPreset)
                assertEquals("NONE", restored.defaults.memoryMode)
                assertEquals(0, restored.scratchConversationMessageCount)
                assertTrue(restored.exchanges.isEmpty())
            }
            assertEquals(selected, selectedAddress(home))
            assertEquals(selectedHead, addressedHead(home, selected))
            assertEquals(
                frontier,
                VexLifeConversationRetirementFrontier.readCurrent(home, legacy.threadRef),
                "forming or clearing the Lab must not restore retired Conversation source",
            )
            assertTrue(scratchRootsFor(home).isEmpty())
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun reloadCopiesSelectedConversationAndContinuesThatAddressOnlyInsideScratch() {
        val (parent, home) = newAddressedHome()
        val selected =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.selected-snapshot",
                "channel.vex-labs.selected-snapshot",
            )
        try {
            val unrelatedReasoning =
                "Unselected legacy reasoning must not enter the Lab snapshot."
            val unrelatedTurn =
                completeProductTurn(
                    home = home,
                    address = VexLifeConversationSelection.LegacyDirect,
                    suffix = "unselected-legacy",
                    content = "Unselected legacy text must not enter the Lab snapshot.",
                    reasoning = unrelatedReasoning,
                )
            val selectedReasoning =
                "Selected Product reasoning must remain available to the next Lab turn."
            val selectedTurn =
                completeProductTurn(
                    home = home,
                    address = selected,
                    suffix = "selected-snapshot",
                    content = "Selected source must enter the Lab snapshot.",
                    reasoning = selectedReasoning,
                )
            assertEquals(selectedReasoning, selectedTurn.humanReasoning)
            val sourceContext = DirectTurnContextStore(home, selected.threadRef)
            val sourceReasoning =
                assertNotNull(sourceContext.readResponseReasoning(selectedTurn.turnRef))
            VexLifeConversationSelectionStore(home).select(selected)
            val selectedHead = addressedHead(home, selected)
            val requests = mutableListOf<String>()
            addressedLab(home, requestBodies = requests).use {
                labs ->
                val reloaded =
                    labs.control(
                        VexLifeProdServiceContract.VexLabsControlRequest(
                            VexLabsNativeTest.ControlReloadCurrentConversation,
                        ),
                    ).projection
                assertEquals("CURRENT_SNAPSHOT", reloaded.conversationPreset)
                assertEquals("NONE", reloaded.memoryMode)
                assertEquals(selectedHead, reloaded.seedConversationHeadSha256)
                assertEquals(2, reloaded.scratchConversationMessageCount)
                val scratchRoot = scratchRootsFor(home).single()
                val scratchContext = DirectTurnContextStore(scratchRoot, selected.threadRef)
                val sourceRuntime = sourceContext.retirementRuntimeEvidencePath(selectedTurn.turnRef)
                val scratchRuntime = scratchContext.retirementRuntimeEvidencePath(selectedTurn.turnRef)
                assertTrue(Files.readAllBytes(sourceRuntime).contentEquals(Files.readAllBytes(scratchRuntime)))
                assertEquals(
                    setOf(selectedTurn.turnRef + ".json"),
                    Files.list(scratchRuntime.parent).use {
                        paths -> paths.map { it.fileName.toString() }.toList().toSet()
                    },
                    "Reload may copy only runtime sidecars bound by the selected completed turns",
                )
                assertFalse(Files.exists(scratchContext.retirementRuntimeEvidencePath(unrelatedTurn.turnRef)))
                assertEquals(sourceReasoning, scratchContext.readResponseReasoning(selectedTurn.turnRef))
                val sent = sendAddressedLab(labs, "Continue the selected snapshot in this Lab only.")
                assertEquals(4, sent.projection.scratchConversationMessageCount)
                assertTrue(requests.single().contains("Selected source must enter the Lab snapshot."))
                assertTrue(requests.single().contains(DirectPromptContext.PriorSelfReasoningHeader))
                assertTrue(requests.single().contains(selectedReasoning))
                assertFalse(requests.single().contains("Unselected legacy text must not enter the Lab snapshot."))
                assertFalse(requests.single().contains(unrelatedReasoning))
                assertEquals(selectedHead, addressedHead(home, selected))
                assertEquals(
                    2,
                    DirectConversationStore(home, selected.threadRef, selected.channelRef)
                        .current().canonicalEvents.size,
                )
                assertEquals(selected, selectedAddress(home))
            }
            assertTrue(scratchRootsFor(home).isEmpty())
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun reloadWithoutCurrentSelectionLeavesFreshLabIntactAndDoesNotFallBackToLegacy() {
        val (parent, home) = newAddressedHome()
        try {
            completeAddressedTurn(
                home,
                VexLifeConversationSelection.LegacyDirect,
                "available-legacy",
                "Existing legacy source is not a fallback for a missing selected Conversation.",
            )
            VexLifeConversationSelectionStore(home).select(
                VexLifeConversationSelection.Address(
                    "thread.vex-labs.not-present",
                    "channel.vex-labs.not-present",
                ),
            )
            assertEquals(null, selectedAddress(home))
            addressedLab(home).use {
                labs ->
                sendAddressedLab(labs, "Keep this existing fresh Lab exchange.")
                val before = labs.projection()
                val rootsBefore = scratchRootsFor(home)
                val error =
                    assertFailsWith<IllegalArgumentException> {
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                VexLabsNativeTest.ControlReloadCurrentConversation,
                            ),
                        )
                    }
                assertTrue(error.message.orEmpty().contains("selected current Conversation"))
                val after = labs.projection()
                assertEquals("EMPTY", after.conversationPreset)
                assertEquals(before.exchanges, after.exchanges)
                assertEquals(before.scratchConversationMessageCount, after.scratchConversationMessageCount)
                assertEquals(rootsBefore, scratchRootsFor(home))
                assertEquals(null, selectedAddress(home))
            }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun selectionChangeDuringSnapshotRejectsReplacementAndCleansItsScratch() {
        val (parent, home) = newAddressedHome()
        val selected =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.before-switch",
                "channel.vex-labs.before-switch",
            )
        val other =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.after-switch",
                "channel.vex-labs.after-switch",
            )
        try {
            completeAddressedTurn(home, selected, "before-switch", "Selected source before a concurrent switch.")
            completeAddressedTurn(home, other, "after-switch", "New source selected independently.")
            VexLifeConversationSelectionStore(home).select(selected)
            var sourceReads = 0
            var rootsDuringCopy = emptySet<Path>()
            addressedLab(
                home = home,
                sourceAddress = {
                    sourceReads += 1
                    if (sourceReads == 2) {
                        rootsDuringCopy = scratchRootsFor(home)
                        VexLifeConversationSelectionStore(home).select(other)
                    }
                    selectedAddress(home)
                },
            ).use {
                labs ->
                sendAddressedLab(labs, "Preserve this Lab if reloading becomes stale.")
                val before = labs.projection()
                val rootsBefore = scratchRootsFor(home)
                val error =
                    assertFailsWith<IllegalArgumentException> {
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                VexLabsNativeTest.ControlReloadCurrentConversation,
                            ),
                        )
                    }
                assertTrue(error.message.orEmpty().startsWith("selected Conversation changed"))
                assertEquals(1, (rootsDuringCopy - rootsBefore).size, "the rejected candidate had already been copied")
                assertEquals(rootsBefore, scratchRootsFor(home), "failed snapshot must remove only its candidate scratch")
                val after = labs.projection()
                assertEquals(before.conversationPreset, after.conversationPreset)
                assertEquals(before.exchanges, after.exchanges)
                assertEquals(before.scratchConversationMessageCount, after.scratchConversationMessageCount)
                assertEquals(other, selectedAddress(home), "Lab failure must not undo the person's independent selection")
            }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun sourceAdvanceDuringSnapshotRejectsReplacementAndKeepsExistingLab() {
        val (parent, home) = newAddressedHome()
        val selected =
            VexLifeConversationSelection.Address(
                "thread.vex-labs.advancing-source",
                "channel.vex-labs.advancing-source",
            )
        try {
            completeAddressedTurn(home, selected, "before-advance", "Source before a concurrent completed turn.")
            VexLifeConversationSelectionStore(home).select(selected)
            val priorSourceHead = addressedHead(home, selected)
            var sourceReads = 0
            var rootsDuringCopy = emptySet<Path>()
            addressedLab(
                home = home,
                sourceAddress = {
                    sourceReads += 1
                    if (sourceReads == 2) {
                        rootsDuringCopy = scratchRootsFor(home)
                        completeAddressedTurn(home, selected, "after-advance", "A new canonical turn arrived during snapshot.")
                    }
                    selectedAddress(home)
                },
            ).use {
                labs ->
                sendAddressedLab(labs, "Preserve this separate Lab exchange.")
                val before = labs.projection()
                val rootsBefore = scratchRootsFor(home)
                val error =
                    assertFailsWith<IllegalArgumentException> {
                        labs.control(
                            VexLifeProdServiceContract.VexLabsControlRequest(
                                VexLabsNativeTest.ControlReloadCurrentConversation,
                            ),
                        )
                    }
                assertTrue(error.message.orEmpty().startsWith("real Conversation changed"))
                assertEquals(1, (rootsDuringCopy - rootsBefore).size)
                assertEquals(rootsBefore, scratchRootsFor(home))
                val after = labs.projection()
                assertEquals(before.conversationPreset, after.conversationPreset)
                assertEquals(before.exchanges, after.exchanges)
                assertEquals(before.scratchConversationMessageCount, after.scratchConversationMessageCount)
                assertTrue(priorSourceHead != addressedHead(home, selected))
                assertEquals(
                    4,
                    DirectConversationStore(home, selected.threadRef, selected.channelRef)
                        .current().canonicalEvents.size,
                )
            }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    private var fixtureTurnIndex = 0L

    private fun newAddressedHome(): Pair<Path, Path> {
        val parent = Files.createTempDirectory("vexlife-labs-addressed-test-")
        val home = parent.resolve("VexLife-Prod")
        val identity = UUID.randomUUID().toString()
        CanonicalVexLifeHomeFixture.form(home, deviceSuffix = identity, lineageSuffix = identity)
        return parent to home
    }

    private fun selectedAddress(home: Path): VexLifeConversationSelection.Address? =
        (VexLifeConversationNavigationOwner.observe(home) as? VexLifeConversationNavigationFamily.Current)
            ?.address?.selection()

    private fun addressedHead(
        home: Path,
        address: VexLifeConversationSelection.Address,
    ): String? =
        DirectConversationStore(home, address.threadRef, address.channelRef)
            .currentHeadCoordinate()?.conversationHeadSha256

    private fun addressedLab(
        home: Path,
        sourceAddress: () -> VexLifeConversationSelection.Address? = { selectedAddress(home) },
        requestBodies: MutableList<String> = mutableListOf(),
    ): VexLabsNativeTest =
        VexLabsNativeTest(
            productHome = home,
            currentRuntimeEvidence = ::runtimeEvidence,
            activeContextProfile = ::activeProfile,
            personContext = {
                DirectPromptContext.PersonContext(
                    replyLanguage = "en",
                    replyLanguageName = "English",
                    privateConversations = emptyList(),
                )
            },
            currentProductConversationAddress = sourceAddress,
            currentProductConversationHead = {
                selectedAddress(home)?.let { addressedHead(home, it) }
            },
            transport =
                DirectCompanionConnection.Transport {
                    call ->
                    requestBodies += call.body
                    DirectCompanionConnection.HttpResult(
                        status = 200,
                        body =
                            """
                            {
                              "model": "default_model",
                              "choices": [{
                                "finish_reason": "stop",
                                "message": {
                                  "role": "assistant",
                                  "content": "Disposable addressed Lab reply."
                                }
                              }]
                            }
                            """.trimIndent(),
                    )
                },
            executionTopology = {
                HereticExecutionTopology.project(
                    model = HereticModelCatalog.Models.Qwen4B,
                    exactModelConfig = qwenConfig,
                    modelConfigSourceRef = "artifact.test.qwen4b.config",
                )
            },
        )

    private fun sendAddressedLab(
        labs: VexLabsNativeTest,
        content: String,
    ): VexLifeProdServiceContract.VexLabsSendResult =
        labs.send(
            VexLifeProdServiceContract.VexLabsSendRequest(
                content = content,
                inputTokenBudget = 64_000,
                maximumMemoryTokens = 0,
                memoryMode = "NONE",
            ),
        )

    private fun completeAddressedTurn(
        home: Path,
        address: VexLifeConversationSelection.Address,
        suffix: String,
        content: String,
    ) {
        val baseTime = Instant.parse("2026-12-14T12:00:00Z").plusSeconds(fixtureTurnIndex++ * 10)
        DirectConversationStore(home, address.threadRef, address.channelRef).withWriterLease {
            val request =
                beginRequest(
                    turnRef = "turn.vex-labs.$suffix",
                    requestMessageRef = "message.vex-labs.human.$suffix",
                    content = content,
                    formedAt = baseTime,
                )
            val response =
                appendResponse(
                    request = request,
                    responseMessageRef = "message.vex-labs.vex.$suffix",
                    content = "Canonical source response for $suffix.",
                    model = HereticProductIdentity.RequestModel,
                    endpointOrigin = "http://127.0.0.1:8765",
                    runtimeObservationRef = "observation.vex-labs.$suffix",
                    invocationEvidenceRef = "evidence.vex-labs.$suffix",
                    formedAt = baseTime.plusSeconds(1),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = home,
                    request = request,
                    response = response,
                    formedAt = baseTime.plusSeconds(2),
                )
            commitCompletedTurn(
                request = request,
                response = response,
                contextSha256 = context.sha256,
                formedAt = baseTime.plusSeconds(3),
            )
        }
    }

    private fun completeProductTurn(
        home: Path,
        address: VexLifeConversationSelection.Address,
        suffix: String,
        content: String,
        reasoning: String,
    ): DirectCompanionTurn.Result {
        val runtime = runtimeEvidence()
        return DirectCompanionTurn.performWithHooks(
            setup =
                VexLifeProdRuntimeSession.Foundation(
                    state = VexLifeProdRuntimeSession.ReadyState,
                    productHome = home.toString(),
                    qualifiedRuntimeEvidence = runtime,
                ),
            intent =
                DirectCompanionTurn.Intent(
                    idempotencyKey = "send.vex-labs.product.$suffix",
                    content = content,
                    conversationAddress = address,
                ),
            hooks =
                DirectCompanionTurn.Hooks(
                    currentRuntimeEvidence = { runtime },
                    reobserveSameRuntimeEvidence = { runtime },
                    turnPolicy =
                        DirectCompanionTurn.TurnPolicy(
                            sourceReturnAllowed = false,
                            capabilityRequestsAllowed = false,
                            maximumMemoryTokens = 0,
                        ),
                    transport =
                        DirectCompanionConnection.Transport {
                            DirectCompanionConnection.HttpResult(
                                status = 200,
                                body =
                                    """
                                    {
                                      "model": "default_model",
                                      "choices": [{
                                        "finish_reason": "stop",
                                        "message": {
                                          "role": "assistant",
                                          "content": "Canonical Product source response.",
                                          "reasoning": ${JsonPrimitive(reasoning)}
                                        }
                                      }]
                                    }
                                    """.trimIndent(),
                            )
                        },
                ),
        )
    }

    private fun scratchRootsFor(home: Path): Set<Path> {
        val homeRef = requireNotNull(VexLifeProdHomeFiles.observeExisting(home)).manifest.homeRef
        val scratchParent = home.resolve("runtime/vexlife-prod/labs")
        if (!Files.exists(scratchParent, LinkOption.NOFOLLOW_LINKS)) return emptySet()
        return Files.list(scratchParent).use {
            paths ->
            paths.filter {
                Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) &&
                    it.fileName.toString().startsWith("vexlife-labs-native-test-")
            }.filter {
                val manifest = it.resolve(VexLifeProdHome.HomeManifestRelativePath)
                Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS) &&
                    runCatching { Files.readString(manifest).contains(homeRef) }.getOrDefault(false)
            }.map {
                it.toAbsolutePath().normalize()
            }.toList().toSet()
        }
    }

}

// [VXG RealForever]
