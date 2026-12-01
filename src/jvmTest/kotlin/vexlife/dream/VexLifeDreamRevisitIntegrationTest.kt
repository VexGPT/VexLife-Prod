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
import kotlin.test.assertNull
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
 * Dream Sync integration pressure over real Product owners.
 *
 * DS0B proves DS0A can consume bounded ContextRevisit source without gaining Memory meaning.
 * DS1 then keeps one provisional Seed exact while later human-authored Conversation source is
 * independently revisited, so recognition can be pressured without inventing a production owner.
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

    /**
     * Test-scoped DS1 vocabulary only. These values are not a Product production API or owner.
     */
    private enum class RecognitionDisposition {
        CONTRADICT,
        RELEASE,
    }

    private data class AwakeSource(
        val turnRef: String,
        val eventRef: String,
        val eventHash: String,
        val content: String,
    )

    private data class CandidateRecognition(
        val seedSha256: String,
        val seedSourceRefs: List<String>,
        val awakeEventRef: String,
        val awakeEventHash: String,
        val disposition: RecognitionDisposition,
        val factAuthorityGranted: Boolean = false,
        val semanticAcceptanceGranted: Boolean = false,
        val memoryWriteAuthorityGranted: Boolean = false,
        val lessonAuthorityGranted: Boolean = false,
        val rhythmAuthorityGranted: Boolean = false,
    )

    private data class LongHorizonBinding(
        val seedSha256: String,
        val seedSourceRefs: List<String>,
        val awakeEventRef: String,
        val awakeEventHash: String,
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

    @Test
    fun provisionalSeedCanMeetIndependentAwakeRealityWithoutBecomingFactOrLesson() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-dream-revisit-ds1-recognition-",
            ).toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        try {
            val prepared =
                prepare(
                    home,
                )
            val result =
                recoveryResult(
                    prepared = prepared,
                    seedProposal =
                        recoverySeedProposal(
                            prepared,
                        ),
                    formedAt = "2026-12-01T07:19:00Z",
                )
            val materialized =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            val seedHash =
                assertNotNull(
                    materialized.dreamSeedSha256,
                )
            val seed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = seedHash,
                    ),
                )
            val seedPath =
                addressedSeedPath(
                    home = home,
                    seed = seed,
                    seedHash = seedHash,
                )
            val seedBytesBefore =
                Files.readAllBytes(
                    seedPath,
                )
            val frontierBeforeAwake =
                VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                    home,
                )
            val memoryBeforeAwake =
                VexLifeCurrentMemoryReader.readCurrent(
                    home,
                )
            assertTrue(
                memoryBeforeAwake.included,
            )
            val acceptedSemanticBeforeAwake =
                VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                    home,
                )

            val contradictionSource =
                performAwakeSource(
                    home = home,
                    prepared = prepared,
                    idempotencyKey = "send.dream-revisit.ds1.awake.contradict.001",
                    content =
                        "Later awake correction: the cedar key is no longer in the oak drawer; " +
                            "I moved it to the blue cabinet.",
                    at = Instant.parse("2026-12-01T07:20:00Z"),
                )
            val filesBeforeContradictionJudgment =
                files(
                    home,
                )
            val contradictionRevisit =
                revisitAwakeSource(
                    home = home,
                    source = contradictionSource,
                    terms =
                        listOf(
                            "cedar",
                            "key",
                            "blue",
                            "cabinet",
                        ),
                    now = Instant.parse("2026-12-01T07:20:30Z"),
                )
            val contradiction =
                candidateRecognition(
                    seedSha256 = seedHash,
                    seed = seed,
                    source = contradictionSource,
                    revisit = contradictionRevisit,
                    disposition = RecognitionDisposition.CONTRADICT,
                )
            assertEquals(
                RecognitionDisposition.CONTRADICT,
                contradiction.disposition,
            )
            assertEquals(
                seedHash,
                contradiction.seedSha256,
            )
            assertEquals(
                seed.sourceRefs,
                contradiction.seedSourceRefs,
            )
            assertEquals(
                contradictionSource.eventRef,
                contradiction.awakeEventRef,
            )
            assertEquals(
                contradictionSource.eventHash,
                contradiction.awakeEventHash,
            )
            assertFalse(
                contradiction.factAuthorityGranted,
            )
            assertFalse(
                contradiction.semanticAcceptanceGranted,
            )
            assertFalse(
                contradiction.memoryWriteAuthorityGranted,
            )
            assertFalse(
                contradiction.lessonAuthorityGranted,
            )
            assertFalse(
                contradiction.rhythmAuthorityGranted,
            )
            assertEquals(
                filesBeforeContradictionJudgment,
                files(
                    home,
                ),
            )

            val releaseSource =
                performAwakeSource(
                    home = home,
                    prepared = prepared,
                    idempotencyKey = "send.dream-revisit.ds1.awake.release.001",
                    content =
                        "Later awake reality: I discarded the cedar key. There is no current " +
                            "location to preserve now.",
                    at = Instant.parse("2026-12-01T07:21:00Z"),
                )
            val filesBeforeReleaseJudgment =
                files(
                    home,
                )
            val releaseRevisit =
                revisitAwakeSource(
                    home = home,
                    source = releaseSource,
                    terms =
                        listOf(
                            "cedar",
                            "key",
                            "discarded",
                        ),
                    now = Instant.parse("2026-12-01T07:21:30Z"),
                )
            val release =
                candidateRecognition(
                    seedSha256 = seedHash,
                    seed = seed,
                    source = releaseSource,
                    revisit = releaseRevisit,
                    disposition = RecognitionDisposition.RELEASE,
                )
            assertEquals(
                RecognitionDisposition.RELEASE,
                release.disposition,
            )
            assertEquals(
                seedHash,
                release.seedSha256,
            )
            assertEquals(
                seed.sourceRefs,
                release.seedSourceRefs,
            )
            assertEquals(
                releaseSource.eventRef,
                release.awakeEventRef,
            )
            assertEquals(
                releaseSource.eventHash,
                release.awakeEventHash,
            )
            assertFalse(
                release.factAuthorityGranted,
            )
            assertFalse(
                release.semanticAcceptanceGranted,
            )
            assertFalse(
                release.memoryWriteAuthorityGranted,
            )
            assertFalse(
                release.lessonAuthorityGranted,
            )
            assertFalse(
                release.rhythmAuthorityGranted,
            )
            assertEquals(
                filesBeforeReleaseJudgment,
                files(
                    home,
                ),
            )

            assertTrue(
                seedBytesBefore.contentEquals(
                    Files.readAllBytes(
                        seedPath,
                    ),
                ),
            )
            assertEquals(
                seed,
                VexLifeDreamRevisitMaterializer.readSeed(
                    productHome = home,
                    companionLineageRef = result.companionLineageRef,
                    threadRef = result.threadRef,
                    expectedSha256 = seedHash,
                ),
            )

            val frontierAfterAwake =
                VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                    home,
                )
            assertTrue(
                frontierBeforeAwake.conversationHeadSha256 !=
                    frontierAfterAwake.conversationHeadSha256,
            )
            assertEquals(
                frontierBeforeAwake.scoreHeadSha256,
                frontierAfterAwake.scoreHeadSha256,
            )
            assertEquals(
                frontierBeforeAwake.semanticAuthorityHeadSha256,
                frontierAfterAwake.semanticAuthorityHeadSha256,
            )
            assertEquals(
                frontierBeforeAwake.currentStatementRefs,
                frontierAfterAwake.currentStatementRefs,
            )
            assertEquals(
                frontierBeforeAwake.priorDaily,
                frontierAfterAwake.priorDaily,
            )

            val acceptedSemanticAfterAwake =
                VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                    home,
                )
            assertTrue(
                acceptedSemanticBeforeAwake.observedConversationHeadSha256 !=
                    acceptedSemanticAfterAwake.observedConversationHeadSha256,
            )
            assertEquals(
                acceptedSemanticBeforeAwake.scoreHeadSha256,
                acceptedSemanticAfterAwake.scoreHeadSha256,
            )
            assertEquals(
                acceptedSemanticBeforeAwake.semanticAuthorityHeadSha256,
                acceptedSemanticAfterAwake.semanticAuthorityHeadSha256,
            )
            assertEquals(
                acceptedSemanticBeforeAwake.statements,
                acceptedSemanticAfterAwake.statements,
            )

            val memoryAfterAwake =
                VexLifeCurrentMemoryReader.readCurrent(
                    home,
                )
            assertFalse(
                memoryAfterAwake.included,
            )
            assertEquals(
                "HELD",
                memoryAfterAwake.projectionState,
            )
            assertEquals(
                "HELD",
                memoryAfterAwake.projectionCurrentness,
            )
            assertEquals(
                listOf(
                    "DAILY_MEMORY_SOURCE_FRONTIER_STALE",
                ),
                memoryAfterAwake.reasons,
            )
            assertTrue(
                memoryAfterAwake.pages.isEmpty(),
            )

            val wake =
                DirectCompanionTurn.performWithHooks(
                    setup = prepared.setup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey = "send.dream-revisit.ds1.wake.001",
                            content = "What is current about the cedar key?",
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport = fixtureTransport(prepared.providerBodies),
                            now = { Instant.parse("2026-12-01T07:22:00Z") },
                        ),
                )
            assertEquals(
                "TURN_COMPLETED",
                wake.state,
            )
            assertFalse(
                wake.promptContextReceipt.memoryIncluded,
            )
            assertContains(
                prepared.providerBodies.last(),
                releaseSource.content,
            )
            assertFalse(
                prepared.providerBodies.last().contains(
                    seed.summary,
                ),
            )
            assertFalse(
                prepared.providerBodies.last().contains(
                    "CONTRADICT",
                ),
            )
            assertFalse(
                prepared.providerBodies.last().contains(
                    "RELEASE",
                ),
            )
            assertFalse(
                wake.promptContextReceipt.trainingSelectionPerformed,
            )
            val acceptedSemanticAfterWake =
                VexLifeCurrentMemoryReader.readCurrentAcceptedSemanticSnapshot(
                    home,
                )
            assertEquals(
                acceptedSemanticAfterAwake.scoreHeadSha256,
                acceptedSemanticAfterWake.scoreHeadSha256,
            )
            assertEquals(
                acceptedSemanticAfterAwake.semanticAuthorityHeadSha256,
                acceptedSemanticAfterWake.semanticAuthorityHeadSha256,
            )
            assertEquals(
                acceptedSemanticAfterAwake.statements,
                acceptedSemanticAfterWake.statements,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun provisionalSeedSurvivesLongMemoryConversationAndReopenPressure() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-dream-revisit-lh1-",
            ).toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        try {
            val prepared =
                prepare(
                    home,
                )
            val result =
                recoveryResult(
                    prepared = prepared,
                    seedProposal =
                        recoverySeedProposal(
                            prepared,
                        ),
                    formedAt = "2026-12-01T07:23:00Z",
                )
            val materialized =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            val seedHash =
                assertNotNull(
                    materialized.dreamSeedSha256,
                )
            val seed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = seedHash,
                    ),
                )
            val seedPath =
                addressedSeedPath(
                    home = home,
                    seed = seed,
                    seedHash = seedHash,
                )
            val resultPath =
                addressedResultPath(
                    home = home,
                    result = result,
                    resultHash = materialized.dreamRevisitResultSha256,
                )
            val seedBytesBefore =
                Files.readAllBytes(
                    seedPath,
                )
            val resultBytesBefore =
                Files.readAllBytes(
                    resultPath,
                )
            val conversationBefore =
                DirectConversationStore(
                    home,
                ).current()
            val originalEventRef =
                assertNotNull(
                    conversationBefore.canonicalEvents
                        .firstOrNull {
                            it.eventRef in
                                seed.sourceRefs &&
                                it.content.contains(
                                    "Correction: the cedar key",
                                )
                        }
                        ?.eventRef,
                )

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
                        performPressureTurn(
                            prepared = prepared,
                            ordinal = ordinal,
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
                advanceDailyCycle(
                    home = home,
                    prepared = prepared,
                    cycle = cycle + 1,
                )
            }

            val lastReceipt =
                assertNotNull(
                    lastPressureTurn,
                ).promptContextReceipt
            assertFalse(
                originalEventRef in
                    lastReceipt.selectedConversationEventRefs,
            )
            assertFalse(
                originalEventRef in
                    lastReceipt.sourceReturnSourceEventRefs,
            )

            val reopenedSeed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = seedHash,
                    ),
                )
            val reopenedResult =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = materialized.dreamRevisitResultSha256,
                    ),
                )
            assertEquals(
                seed,
                reopenedSeed,
            )
            assertEquals(
                result,
                reopenedResult,
            )
            assertTrue(
                seedBytesBefore.contentEquals(
                    Files.readAllBytes(
                        seedPath,
                    ),
                ),
            )
            assertTrue(
                resultBytesBefore.contentEquals(
                    Files.readAllBytes(
                        resultPath,
                    ),
                ),
            )
            assertEquals(
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
                reopenedSeed.standing,
            )

            val originalRevisit =
                revisitConversationSource(
                    home = home,
                    eventRef = originalEventRef,
                    terms =
                        listOf(
                            "cedar",
                            "key",
                            "oak",
                            "drawer",
                        ),
                    now = Instant.parse("2026-12-09T12:00:00Z"),
                )
            assertTrue(
                originalEventRef in
                    originalRevisit.returnedSourceRefs,
            )

            val memoryAfterReopen =
                VexLifeCurrentMemoryReader.readCurrent(
                    home,
                )
            assertTrue(
                memoryAfterReopen.included,
            )
            assertFalse(
                prepared.providerBodies.any {
                    it.contains(
                        reopenedSeed.summary,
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
                    prepared =
                        prepared.copy(
                            setup = reopenedSetup,
                        ),
                    idempotencyKey = "send.dream-revisit.lh1.awake.001",
                    content =
                        "Much later awake reality: the cedar key is now in the green travel case.",
                    at = Instant.parse("2026-12-10T09:00:00Z"),
                )
            val filesBeforeBinding =
                files(
                    home,
                )
            val awakeRevisit =
                revisitConversationSource(
                    home = home,
                    eventRef = awake.eventRef,
                    terms =
                        listOf(
                            "cedar",
                            "key",
                            "green",
                            "travel",
                            "case",
                        ),
                    now = Instant.parse("2026-12-10T09:00:30Z"),
                )
            val binding =
                longHorizonBinding(
                    seedSha256 = seedHash,
                    seed = reopenedSeed,
                    source = awake,
                    revisit = awakeRevisit,
                )
            assertEquals(
                seedHash,
                binding.seedSha256,
            )
            assertEquals(
                reopenedSeed.sourceRefs,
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
                listOf(
                    "DAILY_MEMORY_SOURCE_FRONTIER_STALE",
                ),
                heldMemory.reasons,
            )

            val wake =
                DirectCompanionTurn.performWithHooks(
                    setup = reopenedSetup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey = "send.dream-revisit.lh1.wake.001",
                            content = "What is current about the cedar key?",
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport = fixtureTransport(prepared.providerBodies),
                            now = { Instant.parse("2026-12-10T09:01:00Z") },
                        ),
                )
            assertEquals(
                "TURN_COMPLETED",
                wake.state,
            )
            assertFalse(
                wake.promptContextReceipt.memoryIncluded,
            )
            assertContains(
                prepared.providerBodies.last(),
                awake.content,
            )
            assertFalse(
                prepared.providerBodies.last().contains(
                    reopenedSeed.summary,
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
                        seedPath,
                    ),
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun noDurableOutputSurvivesLostReturnAndExactReplayWithoutSeed() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-dream-revisit-no-output-recovery-",
            ).toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        try {
            val prepared =
                prepare(
                    home,
                )
            val memoryFingerprintBefore =
                prepared.memory.semanticFingerprint
            val frontierBefore =
                prepared.frontier
            val filesBefore =
                files(
                    home,
                )
            val result =
                recoveryResult(
                    prepared = prepared,
                    seedProposal = null,
                    formedAt = "2026-12-01T07:17:00Z",
                )

            val first =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            assertNull(
                first.dreamSeedSha256,
            )
            val filesAfterFirst =
                files(
                    home,
                )
            val firstDelta =
                filesAfterFirst -
                    filesBefore
            assertEquals(
                1,
                firstDelta.size,
            )
            assertTrue(
                firstDelta
                    .single()
                    .contains(
                        "/results/",
                    ),
            )
            assertFalse(
                filesAfterFirst.any {
                    it.contains(
                        "/seeds/",
                    )
                },
            )

            val resultHash =
                first.dreamRevisitResultSha256
            val observedAfterLostReturn =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = resultHash,
                    ),
                )
            assertEquals(
                result,
                observedAfterLostReturn,
            )

            val replay =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            assertEquals(
                resultHash,
                replay.dreamRevisitResultSha256,
            )
            assertNull(
                replay.dreamSeedSha256,
            )
            assertEquals(
                filesAfterFirst,
                files(
                    home,
                ),
            )
            assertEquals(
                result,
                VexLifeDreamRevisitMaterializer.readResult(
                    productHome = home,
                    companionLineageRef = result.companionLineageRef,
                    threadRef = result.threadRef,
                    expectedSha256 = resultHash,
                ),
            )
            assertEquals(
                memoryFingerprintBefore,
                VexLifeCurrentMemoryReader
                    .readCurrent(
                        home,
                    )
                    .semanticFingerprint,
            )
            assertEquals(
                frontierBefore,
                VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                    home,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun exactPreexistingResultRecoversSeedWithoutRewritingResultOrOwnerTruth() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-dream-revisit-seed-recovery-",
            ).toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        try {
            val prepared =
                prepare(
                    home,
                )
            val memoryFingerprintBefore =
                prepared.memory.semanticFingerprint
            val frontierBefore =
                prepared.frontier
            val result =
                recoveryResult(
                    prepared = prepared,
                    seedProposal =
                        recoverySeedProposal(
                            prepared,
                        ),
                    formedAt = "2026-12-01T07:18:00Z",
                )
            val canonicalResult =
                VexContractJson.canonicalEncode(
                    result,
                )
            val resultHash =
                sha256(
                    canonicalResult,
                )
            val resultPath =
                addressedResultPath(
                    home = home,
                    result = result,
                    resultHash = resultHash,
                )
            Files.createDirectories(
                resultPath.parent,
            )
            Files.writeString(
                resultPath,
                canonicalResult +
                    "\n",
                StandardCharsets.UTF_8,
            )
            val resultBytesBefore =
                Files.readAllBytes(
                    resultPath,
                )
            val filesBeforeRecovery =
                files(
                    home,
                )

            val recovered =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            assertEquals(
                resultHash,
                recovered.dreamRevisitResultSha256,
            )
            val seedHash =
                assertNotNull(
                    recovered.dreamSeedSha256,
                )
            assertTrue(
                resultBytesBefore.contentEquals(
                    Files.readAllBytes(
                        resultPath,
                    ),
                ),
            )

            val recoveryDelta =
                files(
                    home,
                ) -
                    filesBeforeRecovery
            assertEquals(
                1,
                recoveryDelta.size,
            )
            assertTrue(
                recoveryDelta
                    .single()
                    .contains(
                        "/seeds/",
                    ),
            )

            val observedSeed =
                assertNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        expectedSha256 = seedHash,
                    ),
                )
            assertEquals(
                resultHash,
                observedSeed.sourceDreamRevisitResultSha256,
            )
            assertEquals(
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
                observedSeed.standing,
            )
            assertFalse(
                observedSeed.semanticAcceptanceGranted,
            )
            assertFalse(
                observedSeed.memoryWriteAuthorityGranted,
            )
            assertFalse(
                observedSeed.lessonAuthorityGranted,
            )
            assertFalse(
                observedSeed.rhythmAuthorityGranted,
            )

            val filesAfterRecovery =
                files(
                    home,
                )
            val replay =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result,
                )
            assertEquals(
                recovered,
                replay,
            )
            assertEquals(
                filesAfterRecovery,
                files(
                    home,
                ),
            )
            assertTrue(
                resultBytesBefore.contentEquals(
                    Files.readAllBytes(
                        resultPath,
                    ),
                ),
            )
            assertEquals(
                memoryFingerprintBefore,
                VexLifeCurrentMemoryReader
                    .readCurrent(
                        home,
                    )
                    .semanticFingerprint,
            )
            assertEquals(
                frontierBefore,
                VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                    home,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun performPressureTurn(
        prepared: Prepared,
        ordinal: Int,
        at: Instant,
    ): DirectCompanionTurn.Result {
        val result =
            DirectCompanionTurn.performWithHooks(
                setup = prepared.setup,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = "send.dream-revisit.lh1.pressure.$ordinal",
                        content =
                            "Unrelated continuity pressure note $ordinal: " +
                                buildString {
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
                                    var index =
                                        ordinal *
                                            17
                                    while (
                                        length <
                                            12_000
                                    ) {
                                        append(
                                            words[
                                                index %
                                                    words.size
                                            ],
                                        )
                                        append(
                                            ' ',
                                        )
                                        index +=
                                            5
                                    }
                                },
                    ),
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport = fixtureTransport(prepared.providerBodies),
                        now = { at },
                    ),
            )
        assertEquals(
            "TURN_COMPLETED",
            result.state,
        )
        return result
    }

    private fun advanceDailyCycle(
        home: Path,
        prepared: Prepared,
        cycle: Int,
    ) {
        val at =
            Instant.parse(
                "2026-12-02T11:00:00Z",
            )
                .plusSeconds(
                    (cycle - 1).toLong() * 86_400L,
                )
        val turn =
            DirectCompanionTurn.performWithHooks(
                setup = prepared.setup,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = "send.dream-revisit.lh1.keep.$cycle",
                        content = "Please keep continuity checkpoint $cycle for later.",
                    ),
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport = fixtureTransport(prepared.providerBodies),
                        now = { at },
                    ),
            )
        assertEquals(
            "TURN_COMPLETED",
            turn.state,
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
        val summary =
            "Continuity checkpoint $cycle was explicitly kept " +
                "after unrelated conversation pressure."
        val semantic =
            VexLifeSemanticAcceptanceWriter.keep(
                productHome = home,
                invocation =
                    VexLifeSemanticAcceptanceWriter.KeepInvocation(
                        instanceRef =
                            "instance.vexlife-prod.dream-revisit.lh1.semantic.$cycle",
                        proposal =
                            VexLifeSemanticAcceptanceWriter.Proposal(
                                semanticSubjectRef =
                                    "subject.dream-revisit.lh1.checkpoint.$cycle",
                                proposedSummary = summary,
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation
                                        .SHARED_RELATIONSHIP_HISTORY,
                                proposedStatementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState
                                        .HUMAN_CONFIRMED,
                                proposerRef = "owner.vexlife-prod.dream-revisit.lh1",
                                proposerClass =
                                    VexLifeSemanticAcceptanceWriter.ProposerClass.LINEAGE,
                                sourceEventHashes =
                                    events.map {
                                        it.eventHash
                                    },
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
                                humanSubjectRef = events.first().speakerRef,
                                decisionRef = "decision.memory.keep.dream-revisit.lh1.$cycle",
                                decisionSha256 =
                                    sha256(
                                        "dream-revisit-lh1-keep-$cycle",
                                    ),
                                decidedAt = at.plusSeconds(1),
                            ),
                        expectedSemanticAuthorityHeadSha256 =
                            semanticBefore.semanticAuthorityHeadSha256,
                        formedAt = at.plusSeconds(2),
                    ),
            )

        val score =
            VexLifeScoreContinuity.appendAcceptedStatement(
                productHome = home,
                invocation =
                    VexLifeScoreContinuity.AppendStatementInvocation(
                        instanceRef = "instance.vexlife-prod.dream-revisit.lh1.score.$cycle",
                        statementRef = "statement.dream-revisit.lh1.$cycle",
                        semanticAcceptanceRef = semantic.acceptanceRef,
                        semanticAcceptanceSha256 = semantic.acceptanceSha256,
                        expectedScoreHeadSha256 = semanticBefore.scoreHeadSha256,
                        formedAt = at.plusSeconds(3),
                    ),
            )
        assertEquals(
            "COMMITTED",
            score.state,
        )

        val frontier =
            VexLifeCurrentMemoryReader.readDreamSourceFrontier(
                home,
            )
        val priorDaily =
            assertNotNull(
                frontier.priorDaily,
            )
        val daily =
            VexLifeDailyMemoryDream.commit(
                productHome = home,
                invocation =
                    VexLifeDailyMemoryDream.Invocation(
                        instanceRef = "instance.vexlife-prod.dream-revisit.lh1.g03.$cycle",
                        restInvocationAuthorityRef =
                            "authority.manual.dream-revisit.lh1.$cycle",
                        dayRef = "day.dream-revisit.lh1.$cycle",
                        dayIndex = cycle.toLong(),
                        calendarDateRef =
                            "2026-12-" +
                                "%02d".format(
                                    cycle +
                                        1,
                                ),
                        timeZoneRef = "America/Los_Angeles",
                        observedAt = at.plusSeconds(4),
                        expectedConversationHeadSha256 =
                            frontier.conversationHeadSha256,
                        expectedScoreHeadSha256 =
                            frontier.scoreHeadSha256,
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
        assertTrue(
            VexLifeCurrentMemoryReader.readCurrent(
                home,
            ).included,
        )
    }

    private fun revisitConversationSource(
        home: Path,
        eventRef: String,
        terms: List<String>,
        now: Instant,
    ): VexLifeContextRevisit.Result {
        val result =
            VexLifeContextRevisit.revisit(
                request =
                    VexLifeContextRevisit.Request(
                        queries =
                            listOf(
                                VexLifeContextRevisit.Query(
                                    ref = "dream-lh1-exact-source",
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
                        scopes =
                            setOf(
                                VexLifeContextRevisit.Scope.CONVERSATION,
                            ),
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
                        memory = null,
                        memoryGap = "Memory not requested for LH1 exact source descent",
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

    private fun performAwakeSource(
        home: Path,
        prepared: Prepared,
        idempotencyKey: String,
        content: String,
        at: Instant,
    ): AwakeSource {
        val turn =
            DirectCompanionTurn.performWithHooks(
                setup = prepared.setup,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = idempotencyKey,
                        content = content,
                    ),
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport = fixtureTransport(prepared.providerBodies),
                        now = { at },
                    ),
            )
        assertEquals(
            "TURN_COMPLETED",
            turn.state,
        )
        val events =
            DirectConversationStore(home)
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
            turnRef = turn.turnRef,
            eventRef = request.eventRef,
            eventHash = request.eventHash,
            content = request.content,
        )
    }

    private fun revisitAwakeSource(
        home: Path,
        source: AwakeSource,
        terms: List<String>,
        now: Instant,
    ): VexLifeContextRevisit.Result {
        val request =
            VexLifeContextRevisit.Request(
                queries =
                    listOf(
                        VexLifeContextRevisit.Query(
                            ref = "awake-reality",
                            terms = terms,
                            seedRefs =
                                listOf(
                                    source.eventRef,
                                ),
                            speaker = VexLifeContextRevisit.Speaker.HUMAN,
                            window = null,
                            corrections = true,
                            from = null,
                        ),
                    ),
                scopes =
                    setOf(
                        VexLifeContextRevisit.Scope.CONVERSATION,
                    ),
                order = VexLifeContextRevisit.Order.CURRENT_FIRST,
                maxTurns = 4,
                maxTokens = 4_000,
            )
        val result =
            VexLifeContextRevisit.revisit(
                request = request,
                sources =
                    VexLifeContextRevisit.Sources(
                        conversation = DirectConversationStore(home).current(),
                        conversationGap = null,
                        memory = null,
                        memoryGap = "Memory not requested for DS1 awake-source descent",
                        working = null,
                        workingGap = "working continuity not requested",
                        promptResidentEventRefs = emptySet(),
                        promptResidentStatementRefs = emptySet(),
                        now = now,
                    ),
                estimateTokens = ::estimateTokens,
            )
        assertTrue(
            source.eventRef in
                result.returnedSourceRefs,
        )
        return result
    }

    private fun candidateRecognition(
        seedSha256: String,
        seed: VexLifeDreamRevisitContract.DreamSeed,
        source: AwakeSource,
        revisit: VexLifeContextRevisit.Result,
        disposition: RecognitionDisposition,
    ): CandidateRecognition {
        require(
            seed.standing ==
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
        ) {
            "DS1 candidate recognition requires one exact provisional Dream Seed"
        }
        require(
            source.eventRef in
                revisit.returnedSourceRefs,
        ) {
            "DS1 awake source must be returned by exact bounded ContextRevisit"
        }
        require(
            source.eventRef !in
                seed.sourceRefs,
        ) {
            "DS1 awake source must remain independently owned from the Dream Seed source"
        }
        return CandidateRecognition(
            seedSha256 = seedSha256,
            seedSourceRefs = seed.sourceRefs,
            awakeEventRef = source.eventRef,
            awakeEventHash = source.eventHash,
            disposition = disposition,
        )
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

    private fun recoverySeedProposal(
        prepared: Prepared,
    ): VexLifeDreamRevisitContract.SeedProposal =
        VexLifeDreamRevisitContract.SeedProposal(
            sourceRefs =
                prepared.revisit.returnedSourceRefs
                    .distinct()
                    .sorted(),
            summary =
                "The cedar-key correction may remain worth recognizing after recovery.",
            recognitionAnchors =
                listOf(
                    "cedar key",
                    "recovery",
                ),
            openQuestions =
                listOf(
                    "Would later independent reality make this recovered recognition clearer?",
                ),
            selfAttributedVantage =
                prepared.salience.selfAttributedVantage,
        )

    private fun recoveryResult(
        prepared: Prepared,
        seedProposal: VexLifeDreamRevisitContract.SeedProposal?,
        formedAt: String,
    ): VexLifeDreamRevisitContract.DreamRevisitResult =
        VexLifeDreamRevisitContract.DreamRevisitResult(
            homeRef = prepared.frontier.homeRef,
            deviceRef = prepared.frontier.deviceRef,
            companionLineageRef = prepared.frontier.companionLineageRef,
            threadRef = prepared.frontier.threadRef,
            sourceDailyDreamHeadSha256 =
                prepared.dream.dailyDreamHeadSha256,
            sourceDailyStratumSha256 =
                prepared.dream.dailyStratumSha256,
            sourceConversationHeadSha256 =
                prepared.dream.sourceConversationHeadSha256,
            sourceScoreHeadSha256 =
                prepared.dream.sourceScoreHeadSha256,
            sourceSemanticAuthorityHeadSha256 =
                prepared.dream.sourceSemanticAuthorityHeadSha256,
            sourceRefs =
                prepared.revisit.returnedSourceRefs
                    .distinct()
                    .sorted(),
            returnedObservation =
                "ContextRevisit returned exact cedar-key source while recovery preserved " +
                    "the distinction between source and unfinished recognition.",
            disposition =
                if (
                    seedProposal ==
                        null
                ) {
                    VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT
                } else {
                    VexLifeDreamRevisitContract.ResultDisposition.DREAM_SEED_PROPOSED
                },
            seedProposal =
                seedProposal,
            formedAt =
                formedAt,
        )

    private fun addressedResultPath(
        home: Path,
        result: VexLifeDreamRevisitContract.DreamRevisitResult,
        resultHash: String,
    ): Path =
        home
            .resolve(
                "dream-revisit",
            )
            .resolve(
                result.companionLineageRef,
            )
            .resolve(
                result.threadRef,
            )
            .resolve(
                "results",
            )
            .resolve(
                "$resultHash.json",
            )

    private fun addressedSeedPath(
        home: Path,
        seed: VexLifeDreamRevisitContract.DreamSeed,
        seedHash: String,
    ): Path =
        home
            .resolve(
                "dream-revisit",
            )
            .resolve(
                seed.companionLineageRef,
            )
            .resolve(
                seed.threadRef,
            )
            .resolve(
                "seeds",
            )
            .resolve(
                "$seedHash.json",
            )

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
