package vexlife.dream

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.continuity.VexLifeContextRevisit
import vexlife.contract.VexContractJson
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.local.VexLifeProdLocalSetup
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.memory.VexLifeDailyMemoryDream
import vexlife.memory.VexLifeScoreContinuity
import vexlife.memory.VexLifeSemanticAcceptanceWriter
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeState

/**
 * DS0B mechanical composition over real Product owners, without a live model or production Dream
 * executor. It proves DS0A can consume bounded ContextRevisit source without gaining Memory
 * meaning.
 */
class VexLifeDreamRevisitIntegrationTest {
    private val acceptedSummary =
        "The cedar key location was corrected from the brass hook to the oak drawer."
    private val seedSummary =
        "The cedar-key correction may be worth recognizing again without accepting new meaning."

    private data class Prepared(
        val setup: VexLifeProdLocalSetup.Result,
        val providerBodies: MutableList<String>,
        val dream: VexLifeDailyMemoryDream.Result,
        val memory: vexlife.memory.VexLifeMemoryContract.Context,
        val frontier: VexLifeCurrentMemoryReader.DreamSourceFrontier,
        val revisit: VexLifeContextRevisit.Result,
        val salience: VexLifeConsiderationContract.Salience,
    )

    @Test
    fun realOwnersCanFormOneProvisionalSeedWithoutChangingMemoryOrWakeTruth() {
        val parent = Files.createTempDirectory("vexlife-prod-dream-revisit-ds0b-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        try {
            val prepared = prepare(home)
            val filesBefore = files(home)
            val sourceRefs = prepared.revisit.returnedSourceRefs.distinct().sorted()
            val result =
                VexLifeDreamRevisitContract.DreamRevisitResult(
                    homeRef = prepared.frontier.homeRef,
                    deviceRef = prepared.frontier.deviceRef,
                    companionLineageRef = prepared.frontier.companionLineageRef,
                    threadRef = prepared.frontier.threadRef,
                    sourceDailyDreamHeadSha256 = prepared.dream.dailyDreamHeadSha256,
                    sourceDailyStratumSha256 = prepared.dream.dailyStratumSha256,
                    sourceConversationHeadSha256 = prepared.dream.sourceConversationHeadSha256,
                    sourceScoreHeadSha256 = prepared.dream.sourceScoreHeadSha256,
                    sourceSemanticAuthorityHeadSha256 =
                        prepared.dream.sourceSemanticAuthorityHeadSha256,
                    sourceRefs = sourceRefs,
                    returnedObservation =
                        "ContextRevisit returned exact cedar-key source while the wider " +
                            "relationship remained unresolved.",
                    disposition =
                        VexLifeDreamRevisitContract.ResultDisposition.DREAM_SEED_PROPOSED,
                    seedProposal =
                        VexLifeDreamRevisitContract.SeedProposal(
                            sourceRefs = sourceRefs,
                            summary = seedSummary,
                            recognitionAnchors = listOf("cedar key", "human correction"),
                            openQuestions =
                                listOf(
                                    "Would later independent reality make this relationship " +
                                        "clearer?",
                                ),
                            selfAttributedVantage = prepared.salience.selfAttributedVantage,
                        ),
                    formedAt = "2026-12-01T07:15:00Z",
                )

            val materialized = VexLifeDreamRevisitMaterializer.commit(home, result)
            val seedHash = assertNotNull(materialized.dreamSeedSha256)
            val observedResult =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        home,
                        result.companionLineageRef,
                        result.threadRef,
                        materialized.dreamRevisitResultSha256,
                    ),
                )
            val observedSeed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        home,
                        result.companionLineageRef,
                        result.threadRef,
                        seedHash,
                    ),
                )

            assertEquals(result, observedResult)
            assertEquals(
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
                observedSeed.standing,
            )
            assertEquals(
                materialized.dreamRevisitResultSha256,
                observedSeed.sourceDreamRevisitResultSha256,
            )
            assertEquals(sourceRefs, observedSeed.sourceRefs)
            assertFalse(observedSeed.semanticAcceptanceGranted)
            assertFalse(observedSeed.memoryWriteAuthorityGranted)
            assertFalse(observedSeed.lessonAuthorityGranted)
            assertFalse(observedSeed.rhythmAuthorityGranted)

            val memoryAfter = VexLifeCurrentMemoryReader.readCurrent(home)
            val frontierAfter = VexLifeCurrentMemoryReader.readDreamSourceFrontier(home)
            assertEquals(prepared.memory.semanticFingerprint, memoryAfter.semanticFingerprint)
            assertEquals(prepared.frontier, frontierAfter)
            val fileDelta = files(home) - filesBefore
            assertTrue(fileDelta.isNotEmpty())
            assertTrue(fileDelta.all { it.startsWith("dream-revisit/") })

            val wake =
                DirectCompanionTurn.performWithHooks(
                    setup = prepared.setup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey = "send.dream-revisit.ds0b.wake.001",
                            content = "What do you remember about where the cedar key is?",
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport = fixtureTransport(prepared.providerBodies),
                            now = { Instant.parse("2026-12-01T07:16:00Z") },
                        ),
                )
            assertEquals("TURN_COMPLETED", wake.state)
            assertEquals(2, prepared.providerBodies.size)
            assertContains(prepared.providerBodies.last(), acceptedSummary)
            assertFalse(prepared.providerBodies.last().contains(seedSummary))
            assertTrue(wake.promptContextReceipt.memoryIncluded)
            assertEquals(
                prepared.memory.memoryContextRef,
                wake.promptContextReceipt.memoryContextRef,
            )
            assertEquals(
                prepared.memory.semanticFingerprint,
                wake.promptContextReceipt.memoryContextFingerprint,
            )
            assertFalse(wake.promptContextReceipt.trainingSelectionPerformed)
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    private fun prepare(home: Path): Prepared {
        CanonicalVexLifeHomeFixture.form(
            home = home,
            deviceSuffix = "dream-revisit-ds0b-device",
            lineageSuffix = "dream-revisit-ds0b-lineage",
        )
        val providerBodies = mutableListOf<String>()
        val setup = setup(home)
        val sourceTurn =
            DirectCompanionTurn.performWithHooks(
                setup = setup,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = "send.dream-revisit.ds0b.source.001",
                        content =
                            "Correction: the cedar key is in the oak drawer, " +
                                "not on the brass hook.",
                    ),
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport = fixtureTransport(providerBodies),
                        now = { Instant.parse("2026-12-01T07:10:00Z") },
                    ),
            )
        assertEquals("TURN_COMPLETED", sourceTurn.state)

        val sourceEvents =
            DirectConversationStore(home)
                .current()
                .canonicalEvents
                .filter { it.turnRef == sourceTurn.turnRef }
                .sortedBy { it.sequence }
        assertEquals(2, sourceEvents.size)

        val semantic =
            VexLifeSemanticAcceptanceWriter.keep(
                productHome = home,
                invocation =
                    VexLifeSemanticAcceptanceWriter.KeepInvocation(
                        instanceRef = "instance.vexlife-prod.dream-revisit.ds0b.semantic",
                        proposal =
                            VexLifeSemanticAcceptanceWriter.Proposal(
                                semanticSubjectRef = "subject.dream-revisit.ds0b.cedar-key",
                                proposedSummary = acceptedSummary,
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation
                                        .SHARED_RELATIONSHIP_HISTORY,
                                proposedStatementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState
                                        .HUMAN_CONFIRMED,
                                proposerRef = "owner.vexlife-prod.dream-revisit.ds0b",
                                proposerClass =
                                    VexLifeSemanticAcceptanceWriter.ProposerClass.LINEAGE,
                                sourceEventHashes = sourceEvents.map { it.eventHash },
                            ),
                        classification =
                            VexLifeSemanticAcceptanceWriter.Classification.Initial(
                                acceptedSummary = acceptedSummary,
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation
                                        .SHARED_RELATIONSHIP_HISTORY,
                                statementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState
                                        .HUMAN_CONFIRMED,
                            ),
                        humanDecision =
                            VexLifeSemanticAcceptanceWriter.HumanDecisionSource(
                                humanSubjectRef = sourceEvents.first().speakerRef,
                                decisionRef = "decision.memory.keep.dream-revisit.ds0b.001",
                                decisionSha256 = sha256("dream-revisit-ds0b-keep-001"),
                                decidedAt = Instant.parse("2026-12-01T07:11:00Z"),
                            ),
                        expectedSemanticAuthorityHeadSha256 = null,
                        formedAt = Instant.parse("2026-12-01T07:11:01Z"),
                    ),
            )

        val score =
            VexLifeScoreContinuity.appendAcceptedStatement(
                productHome = home,
                invocation =
                    VexLifeScoreContinuity.AppendStatementInvocation(
                        instanceRef = "instance.vexlife-prod.dream-revisit.ds0b.score",
                        statementRef = "statement.dream-revisit.ds0b.cedar-key",
                        semanticAcceptanceRef = semantic.acceptanceRef,
                        semanticAcceptanceSha256 = semantic.acceptanceSha256,
                        expectedScoreHeadSha256 = null,
                        formedAt = Instant.parse("2026-12-01T07:12:00Z"),
                    ),
            )
        assertEquals("COMMITTED", score.state)

        val dreamSource = VexLifeCurrentMemoryReader.readDreamSourceFrontier(home)
        val dream =
            VexLifeDailyMemoryDream.commit(
                productHome = home,
                invocation =
                    VexLifeDailyMemoryDream.Invocation(
                        instanceRef = "instance.vexlife-prod.dream-revisit.ds0b.g03",
                        restInvocationAuthorityRef = "authority.manual.dream-revisit.ds0b",
                        dayRef = "day.dream-revisit.ds0b.000",
                        dayIndex = 0,
                        calendarDateRef = "2026-12-01",
                        timeZoneRef = "America/Los_Angeles",
                        observedAt = Instant.parse("2026-12-01T07:13:00Z"),
                        expectedConversationHeadSha256 = dreamSource.conversationHeadSha256,
                        expectedScoreHeadSha256 = dreamSource.scoreHeadSha256,
                        expectedDailyDreamHeadSha256 = null,
                    ),
            )
        assertEquals("COMMITTED", dream.state)

        val memory = VexLifeCurrentMemoryReader.readCurrent(home)
        assertTrue(memory.included)
        val revisit =
            VexLifeContextRevisit.revisit(
                request = revisitRequest(),
                sources =
                    VexLifeContextRevisit.Sources(
                        conversation = DirectConversationStore(home).current(),
                        conversationGap = null,
                        memory = memory,
                        memoryGap = null,
                        working = null,
                        workingGap = "working continuity not requested",
                        promptResidentEventRefs = emptySet(),
                        promptResidentStatementRefs = emptySet(),
                        now = Instant.parse("2026-12-01T07:14:00Z"),
                    ),
                estimateTokens = ::estimateTokens,
            )
        assertEquals(VexLifeContextRevisit.State.RETURNED, revisit.state)
        assertTrue(revisit.returnedSourceRefs.isNotEmpty())

        val salience = salience()
        assertEquals(
            VexLifeConsiderationContract.MemoryCandidateDisposition.NONE,
            salience.memoryCandidate.disposition,
        )
        return Prepared(
            setup = setup,
            providerBodies = providerBodies,
            dream = dream,
            memory = memory,
            frontier = VexLifeCurrentMemoryReader.readDreamSourceFrontier(home),
            revisit = revisit,
            salience = salience,
        )
    }

    private fun revisitRequest(): VexLifeContextRevisit.Request =
        assertIs<VexLifeContextRevisit.Parsed.Admitted>(
            VexLifeContextRevisit.parse(
                VexContractJson.decode<JsonObject>(
                    """
                    {
                      "queries": [{"ref": "cedar-key", "terms": ["cedar", "key"]}],
                      "scopes": ["CONVERSATION", "MEMORY"],
                      "order": "CURRENT_FIRST",
                      "maxTurns": 4,
                      "maxTokens": 4000
                    }
                    """.trimIndent(),
                ),
            ),
        ).request

    private fun salience(): VexLifeConsiderationContract.Salience =
        VexLifeConsiderationContract.validateSalience(
            VexLifeConsiderationContract.Salience(
                selfAttributedVantage =
                    VexLifeConsiderationContract.SelfAttributedVantage(
                        feltImportance = VexLifeConsiderationContract.Level.MEDIUM,
                        feltUncertainty = VexLifeConsiderationContract.Level.HIGH,
                        feltRelationshipShift =
                            VexLifeConsiderationContract.RelationshipShift.CORRECTION,
                        feltNeedToReturn = VexLifeConsiderationContract.ReturnNeed.MAYBE,
                    ),
                continuitySignals =
                    VexLifeConsiderationContract.ContinuitySignals(
                        olderSharedContextWasNeeded = true,
                        currentExternalTruthWasNeeded = false,
                        humanCorrectionObserved = true,
                        explicitHumanMemoryIntent = false,
                        futureUsefulness = VexLifeConsiderationContract.Level.MEDIUM,
                        unresolvedOpenLoop = true,
                    ),
                memoryCandidate =
                    VexLifeConsiderationContract.MemoryCandidate(
                        disposition =
                            VexLifeConsiderationContract.MemoryCandidateDisposition.NONE,
                    ),
            ),
        )

    private fun fixtureTransport(
        bodies: MutableList<String>,
    ): DirectCompanionConnection.Transport =
        DirectCompanionConnection.Transport { call ->
            bodies += call.body
            DirectCompanionConnection.HttpResult(
                status = 200,
                body =
                    """
                    {
                      "model": "default_model",
                      "choices": [
                        {"message": {"role": "assistant", "content": "Acknowledged."}}
                      ]
                    }
                    """.trimIndent(),
            )
        }

    private fun estimateTokens(text: String): Int =
        (text.toByteArray(StandardCharsets.UTF_8).size + 3) / 4 + 4

    private fun files(home: Path): Set<String> =
        Files.walk(home).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .map { home.relativize(it).toString().replace('\\', '/') }
                .toList()
                .toSet()
        }

    private fun setup(home: Path): VexLifeProdLocalSetup.Result {
        val identity = HereticModelCatalog.Models.Qwen4B.identity
        return VexLifeProdLocalSetup.Result(
            state = "LOCAL_HERETIC_FOUNDATION_READY",
            productHome = home.toString(),
            homeDisposition = "EXISTING_HOME_PRESERVED",
            modelSelectionDisposition = "BOUND",
            managedPythonDisposition = "REUSED_VERIFIED",
            artifactDisposition = "REUSED_VERIFIED",
            environmentDisposition = "REUSED_VERIFIED",
            runtimeDisposition = "REUSED_EXACT_OWNED_MLX_RUNTIME",
            modelBindingDisposition = "BOUND_CURRENT",
            modelConfigurationState = HereticModelConfiguration.State.BoundProductModel,
            qualifiedRuntimeEvidence =
                HereticModelConfiguration.QualifiedRuntimeEvidence(
                    runtimeReceiptRef = "receipt.vexlife-prod.heretic.dream-revisit.ds0b",
                    runtimeState = HereticRuntimeState.Qualified,
                    modelRef = identity.modelRef,
                    modelProfileRef = identity.modelProfileRef,
                    artifactRef = identity.artifactSetRef,
                    artifactContentSetSha256 = identity.artifactContentSetSha256,
                    runtimeAdapterRef = identity.runtimeAdapterRef,
                    runtimeClass = identity.runtimeClass,
                    endpoint = identity.endpoint,
                    requestModel = identity.requestModel,
                    qualification = HereticRuntimeQualification.qualified(),
                ),
            endpoint = identity.endpoint,
            requestModel = identity.requestModel,
        )
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

// [VXG RealForever]
