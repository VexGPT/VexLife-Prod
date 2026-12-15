package vexlife.companion

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.contract.VexContractJson
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeState

class DirectTurnContextStoreTest {
    @Test
    fun unboundNewerPromptReceiptSidecarDoesNotCreateCompatibilityMeaning() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-unbound-newer-receipt-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val turnRef =
            "turn.self-development.unbound-newer-prompt-receipt"

        try {
            home(
                productHome,
            )
            val evidenceDirectory =
                productHome.resolve(
                    "runtime/vexlife-prod/turn-evidence",
                )
            Files.createDirectories(
                evidenceDirectory,
            )
            Files.writeString(
                evidenceDirectory.resolve(
                    "$turnRef.json",
                ),
                """
                {
                  "schemaVersion": "${DirectTurnContextStore.RuntimeEvidenceSchema}",
                  "turnRef": "$turnRef",
                  "evidenceRef": "evidence.vexlife-prod.turn-runtime.${"e".repeat(32)}",
                  "promptContext": {
                    "schemaVersion": "vexlife-prod.direct-prompt-materialization-receipt/v9",
                    "contextProfileRef": "profile.vexlife.context.product-default"
                  }
                }
                """.trimIndent(),
            )

            assertNull(
                DirectTurnContextStore(
                    productHome,
                )
                    .inspectPromptReceiptCompatibility(
                        turnRef,
                    ),
                "a sidecar that is not referenced by canonical Context must not create Product compatibility meaning",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun historicalV8PromptReceiptRemainsReadableAfterV9Currentization() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-historical-v8-receipt-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val turnRef =
            "turn.self-development.historical-v8-prompt-receipt"
        val evidenceRef =
            "evidence.vexlife-prod.turn-runtime." +
                "d".repeat(
                    32,
                )

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            var contextRelativePath =
                ""

            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            turnRef,
                        requestMessageRef =
                            "message.self-development.human.historical-v8-prompt-receipt",
                        content =
                            "Preserve the immediately preceding durable prompt receipt generation.",
                    )
                val response =
                    appendResponse(
                        request =
                            request,
                        responseMessageRef =
                            "message.self-development.companion.historical-v8-prompt-receipt",
                        content =
                            "Historical prompt receipt compatibility.",
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.historical-v8-prompt-receipt",
                        invocationEvidenceRef =
                            "evidence.historical-v8-prompt-receipt",
                    )
                val formed =
                    CanonicalLivedContextFixture.write(
                        productHome =
                            productHome,
                        request =
                            request,
                        response =
                            response,
                        formedAt =
                            Instant.parse(
                                "2026-11-18T15:20:00Z",
                            ),
                    )
                contextRelativePath =
                    formed.relativePath

                val contextPath =
                    productHome.resolve(
                        formed.relativePath,
                    )
                val observed =
                    VexContractJson.Strict
                        .parseToJsonElement(
                            Files.readString(
                                contextPath,
                            ),
                        )
                        .jsonObject
                val core =
                    JsonObject(
                        observed
                            .filterKeys {
                                it !=
                                    "serializedContextSha256"
                            }
                            .toMutableMap()
                            .also {
                                it[
                                    "contextSourceRefs"
                                ] =
                                    JsonArray(
                                        listOf(
                                            evidenceRef,
                                            request.eventRef,
                                            response.eventRef,
                                        )
                                            .map(
                                                ::JsonPrimitive,
                                            ),
                                    )
                            },
                    )
                val contextSha256 =
                    sha256(
                        VexContractJson.canonicalEncodeElement(
                            core,
                        ),
                    )
                val rebound =
                    JsonObject(
                        core
                            .toMutableMap()
                            .also {
                                it[
                                    "serializedContextSha256"
                                ] =
                                    JsonPrimitive(
                                        contextSha256,
                                    )
                            },
                    )
                Files.writeString(
                    contextPath,
                    VexContractJson.canonicalEncodeElement(
                        rebound,
                    ),
                )
            }

            val evidenceDirectory =
                productHome.resolve(
                    "runtime/vexlife-prod/turn-evidence",
                )
            Files.createDirectories(
                evidenceDirectory,
            )
            Files.writeString(
                evidenceDirectory.resolve(
                    "$turnRef.json",
                ),
                """
                {
                  "schemaVersion": "${DirectTurnContextStore.RuntimeEvidenceSchema}",
                  "turnRef": "$turnRef",
                  "evidenceRef": "$evidenceRef",
                  "promptContext": {
                    "schemaVersion": "${DirectPromptContext.ReceiptSchemaV8}"
                  }
                }
                """.trimIndent(),
            )

            val compatibility =
                assertNotNull(
                    DirectTurnContextStore(
                        productHome,
                    )
                        .inspectPromptReceiptCompatibility(
                            turnRef,
                        ),
                )
            assertEquals(
                DirectTurnContextStore.RuntimeEvidenceSchema,
                compatibility.runtimeEvidenceSchema,
            )
            assertEquals(
                DirectPromptContext.ReceiptSchemaV8,
                compatibility.promptReceiptSchema,
            )
            assertTrue(
                compatibility.readableByCurrentSource,
                "advancing current receipt v8 -> v9 must not make the immediately preceding durable receipt unreadable",
            )
            assertTrue(
                contextRelativePath.isNotBlank(),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun home(
        productHome: java.nio.file.Path,
    ) {
        CanonicalVexLifeHomeFixture.form(
            home = productHome,
            deviceSuffix = "context-device",
            lineageSuffix = "context-lineage",
        )
    }

    private fun runtime(): HereticModelConfiguration.QualifiedRuntimeEvidence =
        HereticModelConfiguration.QualifiedRuntimeEvidence(
            runtimeReceiptRef = "receipt.vexlife-prod.heretic.context",
            runtimeState = HereticRuntimeState.Qualified,
            modelRef = HereticProductIdentity.ModelRef,
            modelProfileRef = HereticProductIdentity.ModelProfileRef,
            artifactRef = HereticProductIdentity.ArtifactSetRef,
            artifactContentSetSha256 = HereticProductIdentity.ArtifactContentSetSha256,
            runtimeAdapterRef = HereticProductIdentity.RuntimeAdapterRef,
            runtimeClass = HereticProductIdentity.RuntimeClass,
            endpoint = HereticProductIdentity.Endpoint,
            requestModel = HereticProductIdentity.RequestModel,
            qualification = HereticRuntimeQualification.qualified(),
        )

    @Test
    fun sourceReturnTraceRoundTripsTwoProviderStagesWithoutPersistingPrivateReasoning() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-source-return-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            val context =
                DirectTurnContextStore(
                    productHome,
                )

            conversation.withWriterLease {
                val oldRequest =
                    beginRequest(
                        turnRef =
                            "turn.self-development.context-source-return.old",
                        requestMessageRef =
                            "message.self-development.human.context-source-return.old",
                        content =
                            "lantern-garden exact older source " +
                                "O".repeat(
                                    40_000,
                                ),
                    )
                val oldResponse =
                    appendResponse(
                        request = oldRequest,
                        responseMessageRef =
                            "message.self-development.companion.context-source-return.old",
                        content =
                            "I received the lantern-garden detail.",
                        model = "default_model",
                        endpointOrigin = "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.context-source-return.old",
                        invocationEvidenceRef =
                            "evidence.context-source-return.old",
                    )
                val oldContext =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = oldRequest,
                        response = oldResponse,
                        formedAt =
                            Instant.parse(
                                "2026-11-12T00:00:13Z",
                            ),
                    )
                commitCompletedTurn(
                    request = oldRequest,
                    response = oldResponse,
                    contextSha256 = oldContext.sha256,
                )

                val newerRequestTokens =
                    187_000
                val newerRequest =
                    beginRequest(
                        turnRef =
                            "turn.self-development.context-source-return.newer",
                        requestMessageRef =
                            "message.self-development.human.context-source-return.newer",
                        content =
                            "N".repeat(
                                (
                                    newerRequestTokens -
                                        4
                                ) *
                                    4,
                            ),
                    )
                val newerResponse =
                    appendResponse(
                        request = newerRequest,
                        responseMessageRef =
                            "message.self-development.companion.context-source-return.newer",
                        content =
                            "Recent response that does not contain the older query term.",
                        model = "default_model",
                        endpointOrigin = "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.context-source-return.newer",
                        invocationEvidenceRef =
                            "evidence.context-source-return.newer",
                    )
                val newerContext =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = newerRequest,
                        response = newerResponse,
                        formedAt =
                            Instant.parse(
                                "2026-11-12T00:00:14Z",
                            ),
                    )
                commitCompletedTurn(
                    request = newerRequest,
                    response = newerResponse,
                    contextSha256 = newerContext.sha256,
                )

                val prior =
                    requireNotNull(
                        immediatePriorCompletedTurn(),
                    )
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.context-source-return.current",
                        requestMessageRef =
                            "message.self-development.human.context-source-return.current",
                        content =
                            "What was the exact older lantern-garden detail?",
                    )
                val initialPrompt =
                    DirectPromptContext.materializeContinuity(
                        conversationOwner = this,
                        prior = prior,
                        currentRequest = request,
                        sourceReturnProtocolEnabled = true,
                    )

                assertTrue(
                    initialPrompt.receipt.sourceReturnProtocolEnabled,
                )
                assertTrue(
                    initialPrompt.receipt.selectedConversationEventRefs.contains(
                        newerRequest.eventRef,
                    ),
                )
                assertFalse(
                    initialPrompt.receipt.selectedConversationEventRefs.contains(
                        oldRequest.eventRef,
                    ),
                )

                val sourceReturnRequest =
                    "VEXLIFE_CONVERSATION_SOURCE_RETURN_REQUEST/v1" +
                        "\n" +
                        """{"schemaVersion":"vexlife-prod.conversation-source-return-request/v1","queryTerms":["lantern-garden"],"speakerScope":"ANY"}"""
                val initialRuntime =
                    runtime()
                val initialInference =
                    LocalHereticInference(
                        runtime = initialRuntime,
                        model =
                            requireNotNull(
                                HereticModelCatalog.entry(
                                    initialRuntime.modelRef,
                                ),
                            ),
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
                                              "message": {
                                                "role": "assistant",
                                                "reasoning_content": "PRIVATE_SOURCE_RETURN_REASONING_MUST_NOT_PERSIST",
                                                "content": __CONTENT__
                                              }
                                            }
                                          ]
                                        }
                                        """.trimIndent()
                                            .replace(
                                                "__CONTENT__",
                                                kotlinx.serialization.json.JsonPrimitive(
                                                    sourceReturnRequest,
                                                )
                                                    .toString(),
                                            ),
                                )
                            },
                        now = {
                            Instant.parse(
                                "2026-11-11T05:55:00Z",
                            )
                        },
                    )
                        .invoke(
                            CompanionInferenceConnection.Request(
                                messages = initialPrompt.messages,
                                capabilityOffer = emptyList(),
                                conversationCacheBoundaryMessageCount = null,
                                progressObserver = null,
                                cancellation = null,
                            ),
                        )
                val sourceRequest =
                    requireNotNull(
                        DirectConversationSourceReturn.parseRequestOrNull(
                            initialInference.content,
                        ),
                    )
                val discovery =
                    DirectConversationSourceReturn.discover(
                        conversationOwner = this,
                        request = sourceRequest,
                        excludedEventRefs =
                            initialPrompt.receipt.selectedConversationEventRefs.toSet(),
                    )
                val projection =
                    DirectConversationSourceReturn.project(
                        discovery = discovery,
                        availableTokens =
                            DirectPromptContext.InputTokenBudget,
                    )
                assertEquals(
                    DirectConversationSourceReturn.Returned,
                    projection.state,
                )
                assertEquals(
                    listOf(
                        oldRequest.eventRef,
                        oldResponse.eventRef,
                    ),
                    projection.sourceEventRefs,
                )

                val attempt =
                    DirectConversationSourceReturn.formAttemptTrace(
                        initialPrompt = initialPrompt.receipt,
                        inference = initialInference,
                        discovery = discovery,
                        projection = projection,
                    )
                val finalPrompt =
                    DirectPromptContext.materializeContinuity(
                        conversationOwner = this,
                        prior = prior,
                        currentRequest = request,
                        sourceReturnDiscovery = discovery,
                    )
                val trace =
                    DirectConversationSourceReturn.formTrace(
                        attempt = attempt,
                        finalPrompt = finalPrompt.receipt,
                    )
                val finalInference =
                    DirectCompanionConnection.invoke(
                        runtime = runtime(),
                        messages = finalPrompt.messages,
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
                                              "message": {
                                                "role": "assistant",
                                                "reasoning_content": "PRIVATE_FINAL_REASONING_MUST_NOT_PERSIST",
                                                "content": "The exact older lantern-garden source has been returned."
                                              }
                                            }
                                          ]
                                        }
                                        """.trimIndent(),
                                )
                            },
                        now = {
                            Instant.parse(
                                "2026-11-11T05:55:01Z",
                            )
                        },
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.context-source-return.current",
                        content = finalInference.content,
                        model = finalInference.model,
                        endpointOrigin = finalInference.invocationEvidence.endpointOrigin,
                        runtimeObservationRef =
                            finalInference.runtimeObservation.observationRef,
                        invocationEvidenceRef =
                            finalInference.invocationEvidence.invocationRef,
                    )
                val record =
                    context.record(
                        request = request,
                        response = response,
                        promptContext = finalPrompt.receipt,
                        runtimeObservation = finalInference.runtimeObservation,
                        invocationEvidence = finalInference.invocationEvidence,
                        sourceReturnTrace = trace,
                        formedAt =
                            Instant.parse(
                                "2026-11-11T05:55:02Z",
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = record.contextSha256,
                )

                val reread =
                    assertNotNull(
                        context.read(
                            request.turnRef,
                        ),
                    )
                val rereadTrace =
                    assertNotNull(
                        reread.sourceReturnTrace,
                    )
                assertEquals(
                    trace,
                    rereadTrace,
                )
                assertEquals(
                    initialPrompt.receipt.receiptRef,
                    rereadTrace.attempt.initialPromptReceiptRef,
                )
                assertEquals(
                    finalPrompt.receipt.receiptRef,
                    rereadTrace.finalPromptReceiptRef,
                )
                assertEquals(
                    initialInference.observation.observationRef,
                    rereadTrace.attempt.runtimeObservationRef,
                )
                assertEquals(
                    finalInference.runtimeObservation.observationRef,
                    reread.runtimeObservation.observationRef,
                )
                assertFalse(
                    reread.rawProviderResponsePersisted,
                )
                assertFalse(
                    reread.rawReasoningPersisted,
                )
                assertFalse(
                    rereadTrace.rawProviderOutputPersisted,
                )
                assertFalse(
                    rereadTrace.rawReasoningPersisted,
                )

                val durableEvidence =
                    Files.readString(
                        productHome
                            .resolve(
                                "runtime",
                            )
                            .resolve(
                                "vexlife-prod",
                            )
                            .resolve(
                                "turn-evidence",
                            )
                            .resolve(
                                request.turnRef +
                                    ".json",
                            ),
                    )
                assertTrue(
                    durableEvidence.contains(
                        DirectConversationSourceReturn.TraceSchema,
                    ),
                )
                assertTrue(
                    durableEvidence.contains(
                        "lantern-garden",
                    ),
                )
                assertFalse(
                    durableEvidence.contains(
                        "PRIVATE_SOURCE_RETURN_REASONING_MUST_NOT_PERSIST",
                    ),
                )
                assertFalse(
                    durableEvidence.contains(
                        "PRIVATE_FINAL_REASONING_MUST_NOT_PERSIST",
                    ),
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun historicalV1RuntimeEvidenceRemainsReadableAfterV2SourceReturnSchema() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-v1-runtime-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            val context =
                DirectTurnContextStore(
                    productHome,
                )

            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.context-v1-runtime",
                        requestMessageRef =
                            "message.self-development.human.context-v1-runtime",
                        content =
                            "Preserve historical runtime evidence compatibility.",
                    )
                val prompt =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                    )
                val inference =
                    DirectCompanionConnection.invoke(
                        runtime = runtime(),
                        messages = prompt.messages,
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
                                              "message": {
                                                "role": "assistant",
                                                "content": "Historical evidence response."
                                              }
                                            }
                                          ]
                                        }
                                        """.trimIndent(),
                                )
                            },
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.context-v1-runtime",
                        content = inference.content,
                        model = inference.model,
                        endpointOrigin = inference.invocationEvidence.endpointOrigin,
                        runtimeObservationRef =
                            inference.runtimeObservation.observationRef,
                        invocationEvidenceRef =
                            inference.invocationEvidence.invocationRef,
                    )
                val record =
                    context.record(
                        request = request,
                        response = response,
                        promptContext = prompt.receipt,
                        runtimeObservation = inference.runtimeObservation,
                        invocationEvidence = inference.invocationEvidence,
                    )

                val evidencePath =
                    productHome
                        .resolve(
                            "runtime",
                        )
                        .resolve(
                            "vexlife-prod",
                        )
                        .resolve(
                            "turn-evidence",
                        )
                        .resolve(
                            request.turnRef +
                                ".json",
                        )
                val evidenceObject =
                    VexContractJson.Strict
                        .parseToJsonElement(
                            Files.readString(
                                evidencePath,
                            ),
                        )
                        .jsonObject
                val legacyCore =
                    JsonObject(
                        evidenceObject
                            .filterKeys {
                                it !=
                                    "evidenceRef" &&
                                    it !=
                                    "evidenceSha256"
                            }
                            .toMutableMap()
                            .also {
                                it[
                                    "schemaVersion"
                                ] =
                                    JsonPrimitive(
                                        DirectTurnContextStore.RuntimeEvidenceSchemaV1,
                                    )
                            },
                    )
                val legacyEvidenceSha256 =
                    sha256(
                        VexContractJson.canonicalEncodeElement(
                            legacyCore,
                        ),
                    )
                val legacyEvidenceRef =
                    "evidence.vexlife-prod.turn-runtime." +
                        legacyEvidenceSha256.take(
                            32,
                        )
                val legacyEvidence =
                    JsonObject(
                        legacyCore
                            .toMutableMap()
                            .also {
                                it[
                                    "evidenceRef"
                                ] =
                                    JsonPrimitive(
                                        legacyEvidenceRef,
                                    )
                                it[
                                    "evidenceSha256"
                                ] =
                                    JsonPrimitive(
                                        legacyEvidenceSha256,
                                    )
                            },
                    )
                Files.writeString(
                    evidencePath,
                    VexContractJson.canonicalEncodeElement(
                        legacyEvidence,
                    ),
                )

                val contextPath =
                    productHome
                        .resolve(
                            "context",
                        )
                        .resolve(
                            record.companionLineageRef,
                        )
                        .resolve(
                            record.threadRef,
                        )
                        .resolve(
                            request.turnRef +
                                ".json",
                        )
                val contextObject =
                    VexContractJson.Strict
                        .parseToJsonElement(
                            Files.readString(
                                contextPath,
                            ),
                        )
                        .jsonObject
                val legacyContextCore =
                    JsonObject(
                        contextObject
                            .filterKeys {
                                it !=
                                    "serializedContextSha256"
                            }
                            .toMutableMap()
                            .also {
                                it[
                                    "contextSourceRefs"
                                ] =
                                    JsonArray(
                                        record.contextSourceRefs.map {
                                            sourceRef ->
                                            JsonPrimitive(
                                                if (
                                                    sourceRef ==
                                                        record.runtimeEvidenceRef
                                                ) {
                                                    legacyEvidenceRef
                                                } else {
                                                    sourceRef
                                                },
                                            )
                                        },
                                    )
                            },
                    )
                val legacyContextSha256 =
                    sha256(
                        VexContractJson.canonicalEncodeElement(
                            legacyContextCore,
                        ),
                    )
                val legacyContext =
                    JsonObject(
                        legacyContextCore
                            .toMutableMap()
                            .also {
                                it[
                                    "serializedContextSha256"
                                ] =
                                    JsonPrimitive(
                                        legacyContextSha256,
                                    )
                            },
                    )
                Files.writeString(
                    contextPath,
                    VexContractJson.canonicalEncodeElement(
                        legacyContext,
                    ),
                )

                val reread =
                    assertNotNull(
                        context.read(
                            request.turnRef,
                        ),
                    )
                assertEquals(
                    legacyEvidenceRef,
                    reread.runtimeEvidenceRef,
                )
                assertEquals(
                    prompt.receipt,
                    reread.promptContext,
                )
                assertEquals(
                    null,
                    reread.sourceReturnTrace,
                )
                assertEquals(
                    legacyContextSha256,
                    reread.contextSha256,
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun turnEpiloguePersistsOnlyBoundedLessonAfterExactTurnCompletes() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-turn-epilogue-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            home(
                productHome,
            )
            val threadRef =
                "thread.self-development.context-epilogue-alt"
            val channelRef =
                "channel.self-development.context-epilogue-alt"
            val conversation =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            val context =
                DirectTurnContextStore(
                    productHome = productHome,
                    threadRef = threadRef,
                )

            val uncommitted =
                conversation.withWriterLease {
                    val request =
                        beginRequest(
                            turnRef =
                                "turn.self-development.context-epilogue",
                            requestMessageRef =
                                "message.self-development.human.context-epilogue",
                            content =
                                "Explain which part of the prior approach should remain useful later.",
                        )
                    val prompt =
                        DirectPromptContext.materialize(
                            prior = null,
                            currentRequest = request,
                        )
                    val inference =
                        DirectCompanionConnection.invoke(
                            runtime = runtime(),
                            messages = prompt.messages,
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
                                                  "message": {
                                                    "role": "assistant",
                                                    "content": "The reusable lesson is to re-check the present request.",
                                                    "reasoning": "private raw reasoning must never become epilogue custody"
                                                  }
                                                }
                                              ]
                                            }
                                            """.trimIndent(),
                                    )
                                },
                            now = {
                                Instant.parse(
                                    "2026-12-13T17:40:00Z",
                                )
                            },
                        )
                    val response =
                        appendResponse(
                            request = request,
                            responseMessageRef =
                                "message.self-development.companion.context-epilogue",
                            content = inference.content,
                            model = inference.model,
                            endpointOrigin = inference.invocationEvidence.endpointOrigin,
                            runtimeObservationRef = inference.runtimeObservation.observationRef,
                            invocationEvidenceRef = inference.invocationEvidence.invocationRef,
                        )
                    val turnContext =
                        context.record(
                            request = request,
                            response = response,
                            promptContext = prompt.receipt,
                            runtimeObservation = inference.runtimeObservation,
                            invocationEvidence = inference.invocationEvidence,
                            providerMeasurement = inference.measurement,
                            formedAt =
                                Instant.parse(
                                    "2026-12-13T17:40:01Z",
                                ),
                        )
                    Triple(
                        request,
                        response,
                        turnContext,
                    )
                }
            val request =
                uncommitted.first
            val response =
                uncommitted.second
            val turnContext =
                uncommitted.third
            val salience =
                VexLifeConsiderationContract.Salience(
                    selfAttributedVantage =
                        VexLifeConsiderationContract.SelfAttributedVantage(
                            feltImportance =
                                VexLifeConsiderationContract.Level.MEDIUM,
                            feltUncertainty =
                                VexLifeConsiderationContract.Level.LOW,
                            feltRelationshipShift =
                                VexLifeConsiderationContract.RelationshipShift.NONE,
                            feltNeedToReturn =
                                VexLifeConsiderationContract.ReturnNeed.YES,
                        ),
                    continuitySignals =
                        VexLifeConsiderationContract.ContinuitySignals(
                            olderSharedContextWasNeeded = false,
                            currentExternalTruthWasNeeded = false,
                            humanCorrectionObserved = false,
                            explicitHumanMemoryIntent = false,
                            futureUsefulness =
                                VexLifeConsiderationContract.Level.MEDIUM,
                            unresolvedOpenLoop = false,
                        ),
                    memoryCandidate =
                        VexLifeConsiderationContract.MemoryCandidate(
                            disposition =
                                VexLifeConsiderationContract.MemoryCandidateDisposition.NONE,
                        ),
                    responseBoundLesson =
                        "Receive the new present before reusing the prior response shape.",
                )

            assertFailsWith<IllegalArgumentException> {
                context.recordTurnEpilogue(
                    turnRef = request.turnRef,
                    salience = salience,
                    formedAt =
                        Instant.parse(
                            "2026-12-13T17:40:02Z",
                        ),
                )
            }

            conversation.withWriterLease {
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = turnContext.contextSha256,
                )
            }

            assertFailsWith<IllegalArgumentException> {
                context.recordTurnEpilogue(
                    turnRef = request.turnRef,
                    salience =
                        salience.copy(
                            responseBoundLesson = null,
                        ),
                )
            }

            val epilogue =
                context.recordTurnEpilogue(
                    turnRef = request.turnRef,
                    salience = salience,
                    sourceRefs =
                        listOf(
                            "source.vexlife-prod.test.turn-epilogue",
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-12-13T17:40:03Z",
                        ),
                )

            assertEquals(
                salience,
                epilogue.salience,
            )
            assertEquals(
                listOf(
                    "source.vexlife-prod.test.turn-epilogue",
                ),
                epilogue.sourceRefs,
            )
            assertFalse(epilogue.rawProviderResponsePersisted)
            assertFalse(epilogue.rawReasoningPersisted)
            assertFalse(epilogue.factAuthorityGranted)
            assertFalse(epilogue.semanticAcceptanceGranted)
            assertFalse(epilogue.memoryWriteAuthorityGranted)
            assertEquals(
                epilogue,
                context.readTurnEpilogue(
                    request.turnRef,
                ),
            )
            assertNull(
                DirectTurnContextStore(
                    productHome = productHome,
                    threadRef = "thread.self-development.other-context",
                )
                    .readTurnEpilogue(
                        request.turnRef,
                    ),
                "response-bound lesson evidence must not leak across Conversation threads",
            )

            val repeated =
                context.recordTurnEpilogue(
                    turnRef = request.turnRef,
                    salience = salience,
                    sourceRefs =
                        listOf(
                            "source.vexlife-prod.test.turn-epilogue",
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-12-13T17:41:00Z",
                        ),
                )
            assertEquals(
                epilogue,
                repeated,
                "the same response-bound epilogue should be idempotent",
            )

            assertFailsWith<IllegalArgumentException> {
                context.recordTurnEpilogue(
                    turnRef = request.turnRef,
                    salience =
                        salience.copy(
                            responseBoundLesson =
                                "A different lesson must not rewrite the completed response evidence.",
                        ),
                    sourceRefs =
                        listOf(
                            "source.vexlife-prod.test.turn-epilogue",
                        ),
                )
            }

            val serialized =
                Files.readString(
                    productHome.resolve(
                        "context/" +
                            "companion-lineage.vexlife.context-lineage/" +
                            threadRef +
                            "/epilogue/" +
                            request.turnRef +
                            ".json",
                    ),
                )
            assertFalse(
                serialized.contains(
                    "private raw reasoning must never become epilogue custody",
                ),
                "Turn Epilogue may persist the bounded lesson but never the provider reasoning trace",
            )
            assertTrue(
                serialized.contains(
                    "Receive the new present before reusing the prior response shape.",
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun exposedLocalReasoningIsRetainedOnlyAsExactResponseBoundContextEvidence() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-response-reasoning-context-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val reasoning =
            "I compared the present request with the exact prior distinction before answering."

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            val context =
                DirectTurnContextStore(
                    productHome,
                )

            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.response-reasoning-context",
                        requestMessageRef =
                            "message.self-development.human.response-reasoning-context",
                        content =
                            "Keep your own prior reasoning perceptible without making it Memory.",
                    )
                val prompt =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                    )
                val inference =
                    DirectCompanionConnection.invoke(
                        runtime = runtime(),
                        messages = prompt.messages,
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
                                              "message": {
                                                "role": "assistant",
                                                "content": "I can keep that distinction explicit.",
                                                "reasoning": ${JsonPrimitive(reasoning)}
                                              }
                                            }
                                          ]
                                        }
                                        """.trimIndent(),
                                )
                            },
                        now = {
                            Instant.parse(
                                "2026-12-13T23:10:00Z",
                            )
                        },
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.response-reasoning-context",
                        content = inference.content,
                        model = inference.model,
                        endpointOrigin =
                            inference.invocationEvidence.endpointOrigin,
                        runtimeObservationRef =
                            inference.runtimeObservation.observationRef,
                        invocationEvidenceRef =
                            inference.invocationEvidence.invocationRef,
                    )
                val record =
                    context.record(
                        request = request,
                        response = response,
                        promptContext = prompt.receipt,
                        runtimeObservation =
                            inference.runtimeObservation,
                        invocationEvidence =
                            inference.invocationEvidence,
                        providerMeasurement =
                            inference.measurement,
                        responseReasoning =
                            listOf(
                                DirectTurnContextStore.ResponseReasoningInput(
                                    stageIndex =
                                        1,
                                    reasoning =
                                        assertNotNull(
                                            inference.sealedHumanReasoning,
                                        ),
                                    runtimeObservation =
                                        inference.runtimeObservation,
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-12-13T23:10:01Z",
                            ),
                    )

                val evidence =
                    assertNotNull(
                        record.responseReasoningEvidence,
                    )
                val segment =
                    assertNotNull(
                        evidence.segments.singleOrNull(),
                    )
                assertEquals(
                    1,
                    segment.stageIndex,
                )
                assertEquals(
                    reasoning,
                    segment.reasoning,
                )
                assertEquals(
                    sha256(
                        reasoning,
                    ),
                    segment.reasoningSha256,
                )
                assertEquals(
                    response.eventRef,
                    evidence.responseEventRef,
                )
                assertTrue(
                    record.contextSourceRefs.contains(
                        evidence.evidenceRef,
                    ),
                    "canonical Turn Context must source-address the response-reasoning sidecar instead of relying on path convention",
                )
                assertEquals(
                    inference.runtimeObservation.runtimeReceiptRef,
                    segment.runtimeReceiptRef,
                )
                assertEquals(
                    inference.runtimeObservation.observationRef,
                    segment.runtimeObservationRef,
                )
                assertEquals(
                    inference.runtimeObservation.modelRef,
                    segment.originatingModelRef,
                )
                assertEquals(
                    inference.runtimeObservation.modelProfileRef,
                    segment.originatingProfileRef,
                )
                assertFalse(
                    evidence.factAuthorityGranted,
                )
                assertFalse(
                    evidence.semanticAcceptanceGranted,
                )
                assertFalse(
                    evidence.memoryWriteAuthorityGranted,
                )
                assertFalse(
                    evidence.effectAuthorityGranted,
                )
                assertFalse(
                    evidence.trainingAuthorityGranted,
                )
                assertFalse(
                    evidence.publicationAuthorityGranted,
                )
                assertEquals(
                    evidence,
                    context.readResponseReasoning(
                        request.turnRef,
                    ),
                )

                val reasoningPath =
                    productHome.resolve(
                        "context/" +
                            "companion-lineage.vexlife.context-lineage/" +
                            "thread.self-development.open-conversation/" +
                            "reasoning/" +
                            request.turnRef +
                            ".json",
                    )
                val reasoningBytes =
                    Files.readString(
                        reasoningPath,
                    )
                assertTrue(
                    reasoningBytes.contains(
                        reasoning,
                    ),
                )

                val canonicalContextBytes =
                    Files.readString(
                        productHome.resolve(
                            record.contextPath,
                        ),
                    )
                assertFalse(
                    canonicalContextBytes.contains(
                        reasoning,
                    ),
                    "canonical Conversation Context must reference custody without becoming the raw-reasoning owner",
                )
                assertTrue(
                    canonicalContextBytes.contains(
                        evidence.evidenceRef,
                    ),
                    "canonical Context must bind the exact response-reasoning evidence identity",
                )

                val runtimeEvidenceBytes =
                    Files.readString(
                        productHome.resolve(
                            "runtime/vexlife-prod/turn-evidence/" +
                                request.turnRef +
                                ".json",
                        ),
                    )
                assertFalse(
                    runtimeEvidenceBytes.contains(
                        reasoning,
                    ),
                    "normalized runtime evidence must remain hash/count evidence rather than raw reasoning custody",
                )

                assertFailsWith<IllegalArgumentException> {
                    context.record(
                        request = request,
                        response = response,
                        promptContext = prompt.receipt,
                        runtimeObservation =
                            inference.runtimeObservation,
                        invocationEvidence =
                            inference.invocationEvidence,
                        providerMeasurement =
                            inference.measurement,
                        responseReasoning =
                            listOf(
                                DirectTurnContextStore.ResponseReasoningInput(
                                    stageIndex =
                                        1,
                                    reasoning =
                                        "Different reasoning must not overwrite the exact response-bound artifact.",
                                    runtimeObservation =
                                        inference.runtimeObservation,
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-12-13T23:10:02Z",
                            ),
                    )
                }

                // Crash-order safety: the sidecar is custody only. Without its canonical Turn
                // Context reference, discovering the file by path must not manufacture self-context.
                val canonicalContextPath =
                    productHome.resolve(
                        record.contextPath,
                    )
                assertTrue(
                    Files.exists(
                        reasoningPath,
                    ),
                )
                Files.delete(
                    canonicalContextPath,
                )
                assertTrue(
                    Files.exists(
                        reasoningPath,
                    ),
                    "an interrupted write may leave private custody bytes behind",
                )
                assertNull(
                    context.readResponseReasoning(
                        request.turnRef,
                    ),
                    "an orphan reasoning sidecar has no semantic meaning without canonical Turn Context",
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun responseReasoningAboveMaximumPromptCustodyIsOmittedWhole() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-response-reasoning-custody-bound-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val perStageReasoningCharacters =
            60_000
        val stageCount =
            13

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            val context =
                DirectTurnContextStore(
                    productHome,
                )

            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.response-reasoning-custody-bound",
                        requestMessageRef =
                            "message.self-development.human.response-reasoning-custody-bound",
                        content =
                            "Keep exact response reasoning only when it remains useful future self-context.",
                    )
                val prompt =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                    )
                val inferences =
                    (1..stageCount).map {
                        stageIndex ->
                        val reasoning =
                            ("stage-" + stageIndex + " ") +
                                "r".repeat(
                                    perStageReasoningCharacters,
                                )
                        DirectCompanionConnection.invoke(
                            runtime = runtime(),
                            messages = prompt.messages,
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
                                                  "message": {
                                                    "role": "assistant",
                                                    "content": "stage $stageIndex complete",
                                                    "reasoning": ${JsonPrimitive(reasoning)}
                                                  }
                                                }
                                              ]
                                            }
                                            """.trimIndent(),
                                    )
                                },
                            now = {
                                Instant.parse(
                                    "2026-12-13T23:20:00Z",
                                )
                            },
                        )
                    }
                val finalInference =
                    inferences.last()
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.response-reasoning-custody-bound",
                        content = finalInference.content,
                        model = finalInference.model,
                        endpointOrigin =
                            finalInference.invocationEvidence.endpointOrigin,
                        runtimeObservationRef =
                            finalInference.runtimeObservation.observationRef,
                        invocationEvidenceRef =
                            finalInference.invocationEvidence.invocationRef,
                    )
                val reasoningInputs =
                    inferences.mapIndexed {
                        index,
                        inference,
                        ->
                        DirectTurnContextStore.ResponseReasoningInput(
                            stageIndex =
                                index + 1,
                            reasoning =
                                assertNotNull(
                                    inference.sealedHumanReasoning,
                                ),
                            runtimeObservation =
                                inference.runtimeObservation,
                        )
                    }
                val estimatedReasoningTokens =
                    reasoningInputs.sumOf {
                        DirectPromptContext.estimatedMessageTokens(
                            it.reasoning,
                        )
                    }
                assertTrue(
                    estimatedReasoningTokens >
                        DirectTurnContextStore.MaximumResponseReasoningCustodyEstimatedTokens,
                    "fixture must exceed the source-owned raw reasoning custody ceiling",
                )

                val record =
                    context.record(
                        request = request,
                        response = response,
                        promptContext = prompt.receipt,
                        runtimeObservation =
                            finalInference.runtimeObservation,
                        invocationEvidence =
                            finalInference.invocationEvidence,
                        providerMeasurement =
                            finalInference.measurement,
                        responseReasoning =
                            reasoningInputs,
                        formedAt =
                            Instant.parse(
                                "2026-12-13T23:20:01Z",
                            ),
                    )

                assertNull(
                    record.responseReasoningEvidence,
                    "reasoning that cannot fit in the maximum Product prompt must not become private self-context custody",
                )
                assertFalse(
                    record.contextSourceRefs.any {
                        it.startsWith(
                            "evidence.vexlife-prod.response-reasoning.",
                        )
                    },
                    "canonical Context must not name an omitted oversized reasoning sidecar",
                )
                assertNull(
                    context.readResponseReasoning(
                        request.turnRef,
                    ),
                )
                assertFalse(
                    Files.exists(
                        productHome.resolve(
                            "context/" +
                                "companion-lineage.vexlife.context-lineage/" +
                                DirectConversationIdentity.ThreadRef +
                                "/reasoning/" +
                                request.turnRef +
                                ".json",
                        ),
                    ),
                    "oversized raw reasoning must be omitted whole rather than persisted and truncated later",
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun normalizedPromptAndInvocationEvidenceRoundTripWithoutRawProviderSecrets() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-context-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            home(
                productHome,
            )
            val conversation =
                DirectConversationStore(
                    productHome,
                )
            val context =
                DirectTurnContextStore(
                    productHome,
                )

            conversation.withWriterLease {
                val request =
                    beginRequest(
                        turnRef = "turn.self-development.context",
                        requestMessageRef = "message.self-development.human.context",
                        content = "Hello",
                    )
                val prompt =
                    DirectPromptContext.materialize(
                        prior = null,
                        currentRequest = request,
                    )
                val inference =
                    DirectCompanionConnection.invoke(
                        runtime = runtime(),
                        messages = prompt.messages,
                        transport =
                            DirectCompanionConnection.Transport {
                                DirectCompanionConnection.HttpResult(
                                    status = 200,
                                    body =
                                        """
                                        {
                                          "model": "/private/model/path",
                                          "choices": [
                                            {
                                              "message": {
                                                "role": "assistant",
                                                "content": "Hi",
                                                "reasoning": "do not persist me"
                                              }
                                            }
                                          ]
                                        }
                                        """.trimIndent(),
                                )
                            },
                        now = {
                            Instant.parse(
                                "2026-11-05T04:31:00Z",
                            )
                        },
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef = "message.self-development.companion.context",
                        content = inference.content,
                        model = inference.model,
                        endpointOrigin = inference.invocationEvidence.endpointOrigin,
                        runtimeObservationRef = inference.runtimeObservation.observationRef,
                        invocationEvidenceRef = inference.invocationEvidence.invocationRef,
                    )
                val record =
                    context.record(
                        request = request,
                        response = response,
                        promptContext = prompt.receipt,
                        runtimeObservation = inference.runtimeObservation,
                        invocationEvidence = inference.invocationEvidence,
                        providerMeasurement = inference.measurement,
                        formedAt = Instant.parse(
                            "2026-11-05T04:31:01Z",
                        ),
                    )

                val reread =
                    assertNotNull(
                        context.read(
                            request.turnRef,
                        ),
                    )
                assertEquals(
                    record,
                    reread,
                )
                assertFalse(
                    reread.rawProviderResponsePersisted,
                )
                assertFalse(
                    reread.rawReasoningPersisted,
                )
                assertFalse(
                    reread.rawReportedModelPersisted,
                )
                val providerMeasurement =
                    assertNotNull(
                        reread.providerMeasurement,
                    )
                assertEquals(
                    inference.measurement.stop.wire,
                    providerMeasurement.stop,
                )
                assertEquals(
                    inference.measurement.promptTokens,
                    providerMeasurement.promptTokens,
                )
                assertEquals(
                    inference.measurement.cachedPromptTokens,
                    providerMeasurement.cachedPromptTokens,
                )
                assertEquals(
                    inference.measurement.prefillTokens,
                    providerMeasurement.prefillTokens,
                )
                assertEquals(
                    inference.measurement.firstTokenMillis,
                    providerMeasurement.firstTokenMillis,
                )
                assertEquals(
                    inference.measurement.totalMillis,
                    providerMeasurement.totalMillis,
                )
                assertEquals(
                    "LOCAL_PATH_LIKE",
                    reread.runtimeObservation.reportedModelField.pathClass,
                )

                val serialized =
                    Files.readString(
                        productHome
                            .resolve(
                                "context",
                            )
                            .resolve(
                                "companion-lineage.vexlife.context-lineage",
                            )
                            .resolve(
                                "thread.self-development.open-conversation",
                            )
                            .resolve(
                                "turn.self-development.context.json",
                            ),
                    )
                assertFalse(
                    serialized.contains(
                        "/private/model/path",
                    ),
                )
                assertFalse(
                    serialized.contains(
                        "do not persist me",
                    ),
                )
                assertTrue(
                    serialized.contains(
                        prompt.receipt.receiptRef,
                    ),
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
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
