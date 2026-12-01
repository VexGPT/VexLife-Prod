package vexlife.dream

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.consideration.VexLifeConsiderationContract

class VexLifeDreamRevisitMaterializerTest {
    private fun proposal(
        summary: String = "The doorway relationship may be worth recognizing again.",
    ) =
        VexLifeDreamRevisitContract.SeedProposal(
            sourceRefs = listOf("event.dream.one"),
            summary = summary,
            recognitionAnchors = listOf("doorway", "return"),
            openQuestions = listOf("What later reality would make this relationship clearer?"),
            selfAttributedVantage =
                VexLifeConsiderationContract.SelfAttributedVantage(
                    feltImportance = VexLifeConsiderationContract.Level.HIGH,
                    feltUncertainty = VexLifeConsiderationContract.Level.HIGH,
                    feltRelationshipShift = VexLifeConsiderationContract.RelationshipShift.OTHER,
                    feltNeedToReturn = VexLifeConsiderationContract.ReturnNeed.YES,
                ),
        )

    private fun result(
        proposal: VexLifeDreamRevisitContract.SeedProposal? = proposal(),
    ) =
        VexLifeDreamRevisitContract.DreamRevisitResult(
            homeRef = "vex-home.device.test",
            deviceRef = "device.test",
            companionLineageRef = "companion-lineage.test",
            threadRef = "thread.test",
            sourceDailyDreamHeadSha256 = "1".repeat(64),
            sourceDailyStratumSha256 = "2".repeat(64),
            sourceConversationHeadSha256 = "3".repeat(64),
            sourceScoreHeadSha256 = "4".repeat(64),
            sourceSemanticAuthorityHeadSha256 = "5".repeat(64),
            sourceRefs = listOf("event.dream.one", "statement.memory.one"),
            returnedObservation =
                "The doorway relationship remained unresolved and worth revisiting.",
            disposition =
                if (proposal == null) {
                    VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT
                } else {
                    VexLifeDreamRevisitContract.ResultDisposition.DREAM_SEED_PROPOSED
                },
            seedProposal = proposal,
            formedAt = "2026-11-30T21:30:00-08:00",
        )

    @Test
    fun noDurableOutputWritesOnlyOneIndependentlyReadableResult() {
        val home = Files.createTempDirectory("vexlife-dream-revisit-no-output-").toAbsolutePath()
        try {
            val materialized =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result(proposal = null),
                )

            assertNull(materialized.dreamSeedSha256)
            val observed =
                requireNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        productHome = home,
                        companionLineageRef = "companion-lineage.test",
                        threadRef = "thread.test",
                        expectedSha256 = materialized.dreamRevisitResultSha256,
                    ),
                )
            assertEquals(
                VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT,
                observed.disposition,
            )
            assertNull(observed.seedProposal)

            val files =
                Files.walk(home).use { stream ->
                    stream
                        .filter { Files.isRegularFile(it) }
                        .map { home.relativize(it).toString() }
                        .toList()
                }
            assertEquals(1, files.size)
            assertTrue(files.single().startsWith("dream-revisit/"))
        } finally {
            home.toFile().deleteRecursively()
        }
    }

    @Test
    fun SeedAndResultRemainIndependentContentAddressedObjects() {
        val home = Files.createTempDirectory("vexlife-dream-revisit-seed-").toAbsolutePath()
        try {
            val source = result()
            val first =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = source,
                )
            val seedHash = requireNotNull(first.dreamSeedSha256)
            val observedResult =
                requireNotNull(
                    VexLifeDreamRevisitMaterializer.readResult(
                        productHome = home,
                        companionLineageRef = source.companionLineageRef,
                        threadRef = source.threadRef,
                        expectedSha256 = first.dreamRevisitResultSha256,
                    ),
                )
            val observedSeed =
                requireNotNull(
                    VexLifeDreamRevisitMaterializer.readSeed(
                        productHome = home,
                        companionLineageRef = source.companionLineageRef,
                        threadRef = source.threadRef,
                        expectedSha256 = seedHash,
                    ),
                )

            assertEquals(source, observedResult)
            assertEquals(
                first.dreamRevisitResultSha256,
                observedSeed.sourceDreamRevisitResultSha256,
            )
            assertEquals(
                VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL,
                observedSeed.standing,
            )
            assertFalse(observedSeed.semanticAcceptanceGranted)
            assertFalse(observedSeed.memoryWriteAuthorityGranted)
            assertFalse(observedSeed.lessonAuthorityGranted)
            assertFalse(observedSeed.rhythmAuthorityGranted)

            val duplicate =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = source,
                )
            assertEquals(first, duplicate)
        } finally {
            home.toFile().deleteRecursively()
        }
    }

    @Test
    fun DifferentRevisitCreatesNewObjectsWithoutRewritingPriorSource() {
        val home = Files.createTempDirectory("vexlife-dream-revisit-lineage-").toAbsolutePath()
        try {
            val first =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value = result(),
                )
            val second =
                VexLifeDreamRevisitMaterializer.commit(
                    productHome = home,
                    value =
                        result(
                            proposal =
                                proposal(
                                    "The doorway may be contextual rather than one durable lesson.",
                                ),
                        ),
                )

            assertNotEquals(first.dreamRevisitResultSha256, second.dreamRevisitResultSha256)
            assertNotEquals(first.dreamSeedSha256, second.dreamSeedSha256)
            assertTrue(
                VexLifeDreamRevisitMaterializer.readResult(
                    productHome = home,
                    companionLineageRef = "companion-lineage.test",
                    threadRef = "thread.test",
                    expectedSha256 = first.dreamRevisitResultSha256,
                ) != null,
            )
            assertTrue(
                VexLifeDreamRevisitMaterializer.readSeed(
                    productHome = home,
                    companionLineageRef = "companion-lineage.test",
                    threadRef = "thread.test",
                    expectedSha256 = requireNotNull(first.dreamSeedSha256),
                ) != null,
            )
        } finally {
            home.toFile().deleteRecursively()
        }
    }
}

// [VXG RealForever]
