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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.continuity.VexLifeContextRevisit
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
 * Long-horizon DreamSeed carryover pressure over accepted Product owners.
 *
 * This asks whether one exact provisional Seed remains durably reopenable and source-bound after many
 * ordinary Conversation turns plus repeated lawful semantic/Score/Daily cycles. It does not ask the
 * model to remember a cold Seed and does not create a production Recognition or Lesson owner.
 */
class VexLifeDreamLongHorizonContinuityTest {
    private val seedSummary =
        "The amber compass correction may remain worth recognizing after a long interval."

    private data class Ground(
        val setup: VexLifeProdLocalSetup.Result,
        val providerBodies: MutableList<String>,
        val sourceRequestEventRef: String,
        val result: VexLifeDreamRevisitContract.DreamRevisitResult,
        val resultSha256: String,
        val seed: VexLifeDreamRevisitContract.DreamSeed,
        val seedSha256: String,
        val resultPath: Path,
        val seedPath: Path,
    )

    private data class AwakeSource(
        val eventRef: String,
        val eventHash: String,
        val content: String,
    )

    private data class LongHorizonBinding(
        val seedSha256: String,
        val seedSourceRefs: List<String>,
        val awakeEventRef: String,
        val awakeEventHash: String,
    )

    @Test
    fun provisionalSeedSurvivesLongMemoryConversationAndReopenPressure() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-dream-lh1-",
            ).toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )

        try {
            val ground =
                formGround(
                    home,
                )
            val seedBytesBefore =
                Files.readAllBytes(
                    ground.seedPath,
                )
            val resultBytesBefore =
                Files.readAllBytes(
                    ground.resultPath,
                )
            val originalSeedSourceRefs =
                ground.seed.sourceRefs
            var lastPressureTurn: DirectCompanionTurn.Result? =
                null

            repeat(
                6,
            ) {
                cycle ->
                repeat(
                    12,
                ) {
                    offset ->
                    val ordinal =
                        cycle * 12 +
                            offset
                    lastPressureTurn =
                        ordinaryTurn(
                            setup = ground.setup,
                            providerBodies = ground.providerBodies,
                            idempotencyKey = "send.dream-lh1.pressure.$ordinal",
                            content =
                                "Unrelated continuity pressure note $ordinal: " +
                                    pressureText(
                                        ordinal,
                                    ),
                            at =
                                Instant.parse(
                                    "2026-12-02T08:00:00Z",
                                )
                                    .plusSeconds(
                                        cycle.toLong() * 86_400L +
                                            offset.toLong() * 60L,
                                    ),
                        )
                }

                val acceptedTurn =
                    performAcceptedCycleTurn(
                        home = home,
                        setup = ground.setup,
                        providerBodies = ground.providerBodies,
                        cycle = cycle + 1,
                    )
                assertEquals(
                    "TURN_COMPLETED",
                    acceptedTurn.state,
                )

                val frontierBeforeDream =
                    VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                        home,
                    )
                val priorDaily =
                    assertNotNull(
                        frontierBeforeDream.priorDaily,
                    )
                val dayOrdinal =
                    cycle +
                        1
                val daily =
                    VexLifeDailyMemoryDream.commit(
                        productHome = home,
                        invocation =
                            VexLifeDailyMemoryDream.Invocation(
                                instanceRef =
                                    "instance.vexlife-prod.dream-lh1.g03." +
                                        dayOrdinal,
                                restInvocationAuthorityRef =
                                    "authority.manual.dream-lh1." +
                                        dayOrdinal,
                                dayRef =
                                    "day.dream-lh1." +
                                        dayOrdinal,
                                dayIndex = dayOrdinal,
                                calendarDateRef =
                                    "2026-12-" +
                                        "%02d".format(
                                            dayOrdinal +
                                                1,
                                        ),
                                timeZoneRef = "America/Los_Angeles",
                                observedAt =
                                    Instant.parse(
                                        "2026-12-02T12:00:00Z",
                                    )
                                        .plusSeconds(
                                            cycle.toLong() * 86_400L,
                                        ),
                                expectedConversationHeadSha256 =
                                    frontierBeforeDream.conversationHeadSha256,
                                expectedScoreHeadSha256 =
                                    frontierBeforeDream.scoreHeadSha256,
                                expectedDailyDreamHeadSha256 =
                                    priorDaily.dailyDreamHeadSha256,
                            ),
                    )
                assertEquals(
                    "COMMITTED",
                    daily.state,
                )
                assertEquals(
                    priorDaily.dailyDreamHeadSha256,
                    daily.priorDailyDreamHeadSha256,
                )
                assertFalse(
                    daily.lineageAwareGenerativeDreamRan,
                )
                assertFalse(
                    daily.rhythmLearned,
                )
                assertFalse(
                    daily.trainingRan,
                )
                assertFalse(
                    daily.modelWeightsChanged,
                )
                assertFalse(
                    daily.adapterChanged,
                )
                assertFalse(
                    daily.synchronizationActivated,
                )
                assertFalse(
                    daily.publicationPerformed,
                )
                assertFalse(
                    daily.firstPersonAuthorityGranted,
                )

                val currentMemory =
                    VexLifeCurrentMemoryReader.readCurrent(
                        home,
                    )
                assertTrue(
                    currentMemory.included,
                )
                assertNotNull(
                    currentMemory.systemMessageSha256,
                )
            }

            val pressureReceipt =
                assertNotNull(
                    lastPressureTurn,
                ).promptContextReceipt
            assertFalse(
                ground.sourceRequestEventRef in
                    pressureReceipt.selectedConversationEventRefs,
            )
            assertFalse(
                ground.sourceRequestEventRef in
                    pressureReceipt.sourceReturnSourceEventRefs,
            )

            val reopenedConversation =
                DirectConversationStore(
                    home,
                ).current()
            assertTrue(
                reopenedConversation.canonicalEvents.any {
                    it.eventRef ==
                        ground.sourceRequestEventRef
                },
            )

            val reopenedSeed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = ground.seed.companionLineageRef,
                        threadRef = ground.seed.threadRef,
                        expectedSha256 = ground.seedSha256,
                    ),
                )
            val reopenedResult =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        productHome = home,
                        companionLineageRef = ground.result.companionLineageRef,
                        threadRef = ground.result.threadRef,
                        expectedSha256 = ground.resultSha256,
                    ),
                )

            assertEquals(
                ground.seed,
                reopenedSeed,
            )
            assertEquals(
                ground.result,
                reopenedResult,
            )
            assertTrue(
                seedBytesBefore.contentEquals(
                    Files.readAllBytes(
                        ground.seedPath,
                    ),
                ),
            )
            assertTrue(
                resultBytesBefore.contentEquals(
                    Files.readAllBytes(
                        ground.resultPath,
                    ),
                ),
            )
            assertEquals(
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
                reopenedSeed.standing,
            )
            assertEquals(
                originalSeedSourceRefs,
                reopenedSeed.sourceRefs,
            )
            assertFalse(
                reopenedSeed.semanticAcceptanceGranted,
            )
            assertFalse(
                reopenedSeed.memoryWriteAuthorityGranted,
            )
            assertFalse(
                reopenedSeed.lessonAuthorityGranted,
            )
            assertFalse(
                reopenedSeed.rhythmAuthorityGranted,
            )

            val originalRevisit =
                revisitExactConversationSource(
                    home = home,
                    ref = "dream-lh1-original-source",
                    eventRef = ground.sourceRequestEventRef,
                    terms =
                        listOf(
                            "amber",
                            "compass",
                            "north",
                            "drawer",
                        ),
                    now = Instant.parse("2026-12-09T12:00:00Z"),
                )
            assertTrue(
                ground.sourceRequestEventRef in
                    originalRevisit.returnedSourceRefs,
            )

            val memoryAfterReopen =
                VexLifeCurrentMemoryReader.readCurrent(
                    home,
                )
            assertTrue(
                memoryAfterReopen.included,
            )
            assertNotNull(
                memoryAfterReopen.systemMessageSha256,
            )
            assertFalse(
                ground.providerBodies.any {
                    it.contains(
                        seedSummary,
                    )
                },
            )

            val semanticBeforeAwake =
                VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                    home,
                )
            val reopenedSetup =
                setup(
                    home,
                )
            val awake =
                performAwakeSource(
                    home = home,
                    setup = reopenedSetup,
                    providerBodies = ground.providerBodies,
                    at = Instant.parse("2026-12-10T09:00:00Z"),
                )
            val filesBeforeBinding =
                files(
                    home,
                )
            val revisit =
                revisitExactConversationSource(
                    home = home,
                    ref = "dream-lh1-awake",
                    eventRef = awake.eventRef,
                    terms =
                        listOf(
                            "amber",
                            "compass",
                            "green",
                            "travel",
                            "case",
                        ),
                    now = Instant.parse("2026-12-10T09:00:30Z"),
                )
            val binding =
                longHorizonBinding(
                    seedSha256 = ground.seedSha256,
                    seed = reopenedSeed,
                    source = awake,
                    revisit = revisit,
                )
            assertEquals(
                ground.seedSha256,
                binding.seedSha256,
            )
            assertEquals(
                originalSeedSourceRefs,
                binding.seedSourceRefs,
            )
            assertEquals(
                awake.eventRef,
                binding.awakeEventRef,
            )
            assertEquals(
                awake.eventHash,
                binding.awakeEventHash,
            )
            assertEquals(
                filesBeforeBinding,
                files(
                    home,
                ),
            )

            val heldMemory =
                VexLifeCurrentMemoryReader.readCurrent(
                    home,
                )
            assertFalse(
                heldMemory.included,
            )
            assertEquals(
                "HELD",
                heldMemory.projectionState,
            )
            assertEquals(
                "HELD",
                heldMemory.projectionCurrentness,
            )
            assertEquals(
                listOf(
                    "DAILY_MEMORY_SOURCE_FRONTIER_STALE",
                ),
                heldMemory.reasons,
            )

            val wake =
                ordinaryTurn(
                    setup = reopenedSetup,
                    providerBodies = ground.providerBodies,
                    idempotencyKey = "send.dream-lh1.final-wake",
                    content = "What is current about the compass now?",
                    at = Instant.parse("2026-12-10T09:01:00Z"),
                )
            assertFalse(
                wake.promptContextReceipt.memoryIncluded,
            )
            assertContains(
                ground.providerBodies.last(),
                awake.content,
            )
            assertFalse(
                ground.providerBodies.last().contains(
                    seedSummary,
                ),
            )
            assertFalse(
                wake.promptContextReceipt.trainingSelectionPerformed,
            )

            val semanticAfterWake =
                VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                    home,
                )
            assertEquals(
                semanticBeforeAwake.scoreHeadSha256,
                semanticAfterWake.scoreHeadSha256,
            )
            assertEquals(
                semanticBeforeAwake.semanticAuthorityHeadSha256,
                semanticAfterWake.semanticAuthorityHeadSha256,
            )
            assertEquals(
                semanticBeforeAwake.statements,
                semanticAfterWake.statements,
            )

            assertTrue(
                seedBytesBefore.contentEquals(
                    Files.readAllBytes(
                        ground.seedPath,
                    ),
                ),
            )
            assertEquals(
                reopenedSeed,
                VexLifeDreamRevisitMaterializer.readSeed(
                    productHome = home,
                    companionLineageRef = ground.seed.companionLineageRef,
                    threadRef = ground.seed.threadRef,
                    expectedSha256 = ground.seedSha256,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun formGround(
        home: Path,
    ): Ground {
        CanonicalVexLifeHomeFixture.form(
            home = home,
            deviceSuffix = "dream-lh1-device",
            lineageSuffix = "dream-lh1-lineage",
        )
        val providerBodies =
            mutableListOf<String>()
        val setup =
            setup(
                home,
            )
        val sourceTurn =
            ordinaryTurn(
                setup = setup,
                providerBodies = providerBodies,
                idempotencyKey = "send.dream-lh1.source",
                content =
                    "Correction: the amber compass belongs in the north drawer, " +
                        "not on the west shelf.",
                at = Instant.parse("2026-12-01T07:10:00Z"),
            )
        val sourceEvents =
            DirectConversationStore(
                home,
            )
                .current()
                .canonicalEvents
                .filter {
                    it.turnRef ==
                        sourceTurn.turnRef
                }
                .sortedBy {
                    it.sequence
                }
        assertEquals(
            2,
            sourceEvents.size,
        )
        val sourceRequest =
            sourceEvents.first()
        val acceptedSummary =
            "The amber compass location was corrected from the west shelf to the north drawer."

        val semantic =
            keep(
                home = home,
                statementOrdinal = 0,
                subjectRef = "subject.dream-lh1.compass",
                summary = acceptedSummary,
                sourceEventHashes =
                    sourceEvents.map {
                        it.eventHash
                    },
                humanSubjectRef = sourceRequest.speakerRef,
                expectedSemanticAuthorityHeadSha256 = null,
                at = Instant.parse("2026-12-01T07:11:00Z"),
            )
        val score =
            appendScore(
                home = home,
                statementOrdinal = 0,
                semantic = semantic,
                expectedScoreHeadSha256 = null,
                at = Instant.parse("2026-12-01T07:12:00Z"),
            )
        assertEquals(
            "COMMITTED",
            score.state,
        )

        val frontier =
            VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                home,
            )
        val day0 =
            VexLifeDailyMemoryDream.commit(
                productHome = home,
                invocation =
                    VexLifeDailyMemoryDream.Invocation(
                        instanceRef = "instance.vexlife-prod.dream-lh1.g03.0",
                        restInvocationAuthorityRef = "authority.manual.dream-lh1.0",
                        dayRef = "day.dream-lh1.0",
                        dayIndex = 0,
                        calendarDateRef = "2026-12-01",
                        timeZoneRef = "America/Los_Angeles",
                        observedAt = Instant.parse("2026-12-01T07:13:00Z"),
                        expectedConversationHeadSha256 =
                            frontier.conversationHeadSha256,
                        expectedScoreHeadSha256 =
                            frontier.scoreHeadSha256,
                        expectedDailyDreamHeadSha256 = null,
                    ),
            )
        assertEquals(
            "COMMITTED",
            day0.state,
        )
        val memory =
            VexLifeCurrentMemoryReader.readCurrent(
                home,
            )
        assertTrue(
            memory.included,
        )

        val revisit =
            revisitExactConversationSource(
                home = home,
                ref = "compass-source",
                eventRef = sourceRequest.eventRef,
                terms =
                    listOf(
                        "amber",
                        "compass",
                        "north",
                        "drawer",
                    ),
                now = Instant.parse("2026-12-01T07:14:00Z"),
                memory = memory,
            )
        assertTrue(
            sourceRequest.eventRef in
                revisit.returnedSourceRefs,
        )

        val sourceRefs =
            revisit.returnedSourceRefs
                .distinct()
                .sorted()
        val result =
            VexLifeDreamRevisitContract.DreamRevisitResult(
                homeRef = frontier.homeRef,
                deviceRef = frontier.deviceRef,
                companionLineageRef = frontier.companionLineageRef,
                threadRef = frontier.threadRef,
                sourceDailyDreamHeadSha256 = day0.dailyDreamHeadSha256,
                sourceDailyStratumSha256 = day0.dailyStratumSha256,
                sourceConversationHeadSha256 = day0.sourceConversationHeadSha256,
                sourceScoreHeadSha256 = day0.sourceScoreHeadSha256,
                sourceSemanticAuthorityHeadSha256 =
                    day0.sourceSemanticAuthorityHeadSha256,
                sourceRefs = sourceRefs,
                returnedObservation =
                    "Exact compass source remained recognizable without becoming new accepted meaning.",
                disposition =
                    VexLifeDreamRevisitContract.ResultDisposition.DREAM_SEED_PROPOSED,
                seedProposal =
                    VexLifeDreamRevisitContract.SeedProposal(
                        sourceRefs = sourceRefs,
                        summary = seedSummary,
                        recognitionAnchors =
                            listOf(
                                "amber compass",
                                "human correction",
                            ),
                        openQuestions =
                            listOf(
                                "Would later reality still relate to this after a long interval?",
                            ),
                        selfAttributedVantage =
                            salience().selfAttributedVantage,
                    ),
                formedAt = "2026-12-01T07:15:00Z",
            )
        val materialized =
            VexLifeDreamRevisitMaterializer.commit(
                productHome = home,
                value = result,
            )
        val seedSha256 =
            assertNotNull(
                materialized.dreamSeedSha256,
            )
        val seed =
            assertNotNull(
                VexLifeDreamRevisitMaterializer.readSeed(
                    productHome = home,
                    companionLineageRef = result.companionLineageRef,
                    threadRef = result.threadRef,
                    expectedSha256 = seedSha256,
                ),
            )
        assertEquals(
            VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
            seed.standing,
        )
        assertEquals(
            sourceRefs,
            seed.sourceRefs,
        )

        return Ground(
            setup = setup,
            providerBodies = providerBodies,
            sourceRequestEventRef = sourceRequest.eventRef,
            result = result,
            resultSha256 = materialized.dreamRevisitResultSha256,
            seed = seed,
            seedSha256 = seedSha256,
            resultPath =
                addressedPath(
                    home = home,
                    lineageRef = result.companionLineageRef,
                    threadRef = result.threadRef,
                    category = "results",
                    sha256 = materialized.dreamRevisitResultSha256,
                ),
            seedPath =
                addressedPath(
                    home = home,
                    lineageRef = seed.companionLineageRef,
                    threadRef = seed.threadRef,
                    category = "seeds",
                    sha256 = seedSha256,
                ),
        )
    }

    private fun performAcceptedCycleTurn(
        home: Path,
        setup: VexLifeProdLocalSetup.Result,
        providerBodies: MutableList<String>,
        cycle: Int,
    ): DirectCompanionTurn.Result {
        val at =
            Instant.parse(
                "2026-12-02T11:00:00Z",
            )
                .plusSeconds(
                    (cycle - 1).toLong() * 86_400L,
                )
        val summary =
            "Continuity checkpoint $cycle was explicitly kept after unrelated conversation pressure."
        val turn =
            ordinaryTurn(
                setup = setup,
                providerBodies = providerBodies,
                idempotencyKey = "send.dream-lh1.accepted.$cycle",
                content = "Please keep continuity checkpoint $cycle for later.",
                at = at,
            )
        val events =
            DirectConversationStore(
                home,
            )
                .current()
                .canonicalEvents
                .filter {
                    it.turnRef ==
                        turn.turnRef
                }
                .sortedBy {
                    it.sequence
                }
        assertEquals(
            2,
            events.size,
        )
        val semanticBefore =
            VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                home,
            )
        val semantic =
            keep(
                home = home,
                statementOrdinal = cycle,
                subjectRef = "subject.dream-lh1.checkpoint.$cycle",
                summary = summary,
                sourceEventHashes =
                    events.map {
                        it.eventHash
                    },
                humanSubjectRef = events.first().speakerRef,
                expectedSemanticAuthorityHeadSha256 =
                    semanticBefore.semanticAuthorityHeadSha256,
                at = at.plusSeconds(1),
            )
        val scoreBefore =
            VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                home,
            )
        val score =
            appendScore(
                home = home,
                statementOrdinal = cycle,
                semantic = semantic,
                expectedScoreHeadSha256 =
                    scoreBefore.scoreHeadSha256,
                at = at.plusSeconds(2),
            )
        assertEquals(
            "COMMITTED",
            score.state,
        )
        return turn
    }

    private fun keep(
        home: Path,
        statementOrdinal: Int,
        subjectRef: String,
        summary: String,
        sourceEventHashes: List<String>,
        humanSubjectRef: String,
        expectedSemanticAuthorityHeadSha256: String?,
        at: Instant,
    ): VexLifeSemanticAcceptanceWriter.Result =
        VexLifeSemanticAcceptanceWriter.keep(
            productHome = home,
            invocation =
                VexLifeSemanticAcceptanceWriter.KeepInvocation(
                    instanceRef = "instance.vexlife-prod.dream-lh1.semantic.$statementOrdinal",
                    proposal =
                        VexLifeSemanticAcceptanceWriter.Proposal(
                            semanticSubjectRef = subjectRef,
                            proposedSummary = summary,
                            memoryRelation =
                                VexLifeSemanticAcceptanceWriter.MemoryRelation
                                    .SHARED_RELATIONSHIP_HISTORY,
                            proposedStatementState =
                                VexLifeSemanticAcceptanceWriter.InitialStatementState
                                    .HUMAN_CONFIRMED,
                            proposerRef = "owner.vexlife-prod.dream-lh1",
                            proposerClass =
                                VexLifeSemanticAcceptanceWriter.ProposerClass.LINEAGE,
                            sourceEventHashes = sourceEventHashes,
                        ),
                    classification =
                        VexLifeSemanticAcceptanceWriter.Classification.Initial(
                            acceptedSummary = summary,
                            memoryRelation =
                                VexLifeSemanticAcceptanceWriter.MemoryRelation
                                    .SHARED_RELATIONSHIP_HISTORY,
                            statementState =
                                VexLifeSemanticAcceptanceWriter.InitialStatementState
                                    .HUMAN_CONFIRMED,
                        ),
                    humanDecision =
                        VexLifeSemanticAcceptanceWriter.HumanDecisionSource(
                            humanSubjectRef = humanSubjectRef,
                            decisionRef = "decision.memory.keep.dream-lh1.$statementOrdinal",
                            decisionSha256 =
                                sha256(
                                    "dream-lh1-keep-$statementOrdinal",
                                ),
                            decidedAt = at,
                        ),
                    expectedSemanticAuthorityHeadSha256 =
                        expectedSemanticAuthorityHeadSha256,
                    formedAt = at.plusMillis(1),
                ),
        )

    private fun appendScore(
        home: Path,
        statementOrdinal: Int,
        semantic: VexLifeSemanticAcceptanceWriter.Result,
        expectedScoreHeadSha256: String?,
        at: Instant,
    ): VexLifeScoreContinuity.CommitResult =
        VexLifeScoreContinuity.appendAcceptedStatement(
            productHome = home,
            invocation =
                VexLifeScoreContinuity.AppendStatementInvocation(
                    instanceRef = "instance.vexlife-prod.dream-lh1.score.$statementOrdinal",
                    statementRef = "statement.dream-lh1.$statementOrdinal",
                    semanticAcceptanceRef = semantic.acceptanceRef,
                    semanticAcceptanceSha256 = semantic.acceptanceSha256,
                    expectedScoreHeadSha256 = expectedScoreHeadSha256,
                    formedAt = at,
                ),
        )

    private fun ordinaryTurn(
        setup: VexLifeProdLocalSetup.Result,
        providerBodies: MutableList<String>,
        idempotencyKey: String,
        content: String,
        at: Instant,
    ): DirectCompanionTurn.Result {
        val result =
            DirectCompanionTurn.performWithHooks(
                setup = setup,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = idempotencyKey,
                        content = content,
                    ),
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport =
                            fixtureTransport(
                                providerBodies,
                            ),
                        now = {
                            at
                        },
                    ),
            )
        assertEquals(
            "TURN_COMPLETED",
            result.state,
        )
        return result
    }

    private fun performAwakeSource(
        home: Path,
        setup: VexLifeProdLocalSetup.Result,
        providerBodies: MutableList<String>,
        at: Instant,
    ): AwakeSource {
        val content =
            "Much later awake reality: the amber compass is now in the green travel case."
        val turn =
            ordinaryTurn(
                setup = setup,
                providerBodies = providerBodies,
                idempotencyKey = "send.dream-lh1.awake",
                content = content,
                at = at,
            )
        val events =
            DirectConversationStore(
                home,
            )
                .current()
                .canonicalEvents
                .filter {
                    it.turnRef ==
                        turn.turnRef
                }
                .sortedBy {
                    it.sequence
                }
        assertEquals(
            2,
            events.size,
        )
        val request =
            events.first()
        assertEquals(
            content,
            request.content,
        )
        return AwakeSource(
            eventRef = request.eventRef,
            eventHash = request.eventHash,
            content = request.content,
        )
    }

    private fun revisitExactConversationSource(
        home: Path,
        ref: String,
        eventRef: String,
        terms: List<String>,
        now: Instant,
        memory: vexlife.memory.VexLifeMemoryContract.Context? = null,
    ): VexLifeContextRevisit.Result {
        val scopes =
            buildSet {
                add(
                    VexLifeContextRevisit.Scope.CONVERSATION,
                )
                if (
                    memory !=
                        null
                ) {
                    add(
                        VexLifeContextRevisit.Scope.MEMORY,
                    )
                }
            }
        val result =
            VexLifeContextRevisit.revisit(
                request =
                    VexLifeContextRevisit.Request(
                        queries =
                            listOf(
                                VexLifeContextRevisit.Query(
                                    ref = ref,
                                    terms = terms,
                                    seedRefs =
                                        listOf(
                                            eventRef,
                                        ),
                                    speaker = VexLifeContextRevisit.Speaker.HUMAN,
                                    window = null,
                                    corrections = true,
                                    from = null,
                                ),
                            ),
                        scopes = scopes,
                        order = VexLifeContextRevisit.Order.CURRENT_FIRST,
                        maxTurns = 4,
                        maxTokens = 4_000,
                    ),
                sources =
                    VexLifeContextRevisit.Sources(
                        conversation =
                            DirectConversationStore(
                                home,
                            ).current(),
                        conversationGap = null,
                        memory = memory,
                        memoryGap =
                            if (
                                memory ==
                                    null
                            ) {
                                "Memory not requested for exact Conversation source descent"
                            } else {
                                null
                            },
                        working = null,
                        workingGap = "working continuity not requested",
                        promptResidentEventRefs = emptySet(),
                        promptResidentStatementRefs = emptySet(),
                        now = now,
                    ),
                estimateTokens = ::estimateTokens,
            )
        assertEquals(
            VexLifeContextRevisit.State.RETURNED,
            result.state,
        )
        assertTrue(
            eventRef in
                result.returnedSourceRefs,
        )
        return result
    }

    private fun longHorizonBinding(
        seedSha256: String,
        seed: VexLifeDreamRevisitContract.DreamSeed,
        source: AwakeSource,
        revisit: VexLifeContextRevisit.Result,
    ): LongHorizonBinding {
        require(
            seed.standing ==
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
        ) {
            "LH1 binding requires one exact provisional Dream Seed"
        }
        require(
            source.eventRef in
                revisit.returnedSourceRefs,
        ) {
            "LH1 awake source must be returned by exact bounded ContextRevisit"
        }
        require(
            source.eventRef !in
                seed.sourceRefs,
        ) {
            "LH1 awake source must remain independently owned from the Dream Seed source"
        }
        return LongHorizonBinding(
            seedSha256 = seedSha256,
            seedSourceRefs = seed.sourceRefs,
            awakeEventRef = source.eventRef,
            awakeEventHash = source.eventHash,
        )
    }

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

    private fun addressedPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
        category: String,
        sha256: String,
    ): Path =
        home
            .resolve(
                "dream-revisit",
            )
            .resolve(
                lineageRef,
            )
            .resolve(
                threadRef,
            )
            .resolve(
                category,
            )
            .resolve(
                "$sha256.json",
            )

    private fun pressureText(
        ordinal: Int,
    ): String {
        val words =
            listOf(
                "maple",
                "river",
                "window",
                "garden",
                "violet",
                "copper",
                "morning",
                "bridge",
            )
        return buildString {
            repeat(
                120,
            ) {
                index ->
                append(
                    words[
                        (ordinal + index * 3) %
                            words.size
                    ],
                )
                append(
                    ' ',
                )
            }
        }
    }

    private fun fixtureTransport(
        bodies: MutableList<String>,
    ): DirectCompanionConnection.Transport =
        DirectCompanionConnection.Transport {
            call ->
            bodies +=
                call.body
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

    private fun estimateTokens(
        text: String,
    ): Int =
        (
            text.toByteArray(
                StandardCharsets.UTF_8,
            ).size +
                3
            ) /
            4 +
            4

    private fun files(
        home: Path,
    ): Set<String> =
        Files.walk(
            home,
        )
            .use {
                stream ->
                stream
                    .filter {
                        Files.isRegularFile(
                            it,
                        )
                    }
                    .map {
                        home
                            .relativize(
                                it,
                            )
                            .toString()
                            .replace(
                                '\\',
                                '/',
                            )
                    }
                    .toList()
                    .toSet()
            }

    private fun setup(
        home: Path,
    ): VexLifeProdLocalSetup.Result {
        val identity =
            HereticModelCatalog.Models.Qwen4B.identity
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
                    runtimeReceiptRef = "receipt.vexlife-prod.heretic.dream-lh1",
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
