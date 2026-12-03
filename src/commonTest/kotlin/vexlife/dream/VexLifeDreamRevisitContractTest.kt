package vexlife.dream

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import vexlife.consideration.VexLifeConsiderationContract

class VexLifeDreamRevisitContractTest {
    private fun vantage() =
        VexLifeConsiderationContract.SelfAttributedVantage(
            feltImportance = VexLifeConsiderationContract.Level.HIGH,
            feltUncertainty = VexLifeConsiderationContract.Level.HIGH,
            feltRelationshipShift = VexLifeConsiderationContract.RelationshipShift.OTHER,
            feltNeedToReturn = VexLifeConsiderationContract.ReturnNeed.YES,
        )

    private fun proposal() =
        VexLifeDreamRevisitContract.SeedProposal(
            sourceRefs = listOf("event.dream.one"),
            summary = "A recurring doorway relationship may be worth recognizing again.",
            recognitionAnchors = listOf("doorway", "return"),
            openQuestions = listOf("What later reality would make this relationship clearer?"),
            selfAttributedVantage = vantage(),
        )

    private fun result(
        disposition: VexLifeDreamRevisitContract.ResultDisposition =
            VexLifeDreamRevisitContract.ResultDisposition.DREAM_SEED_PROPOSED,
        seedProposal: VexLifeDreamRevisitContract.SeedProposal? = proposal(),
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
            disposition = disposition,
            seedProposal = seedProposal,
            formedAt = "2026-11-30T21:30:00-08:00",
        )

    @Test
    fun noDurableOutputIsSuccessfulWithoutSeedContent() {
        val value =
            VexLifeDreamRevisitContract.validateResult(
                result(
                    disposition = VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT,
                    seedProposal = null,
                ),
            )

        assertEquals(
            VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT,
            value.disposition,
        )
        assertNull(value.seedProposal)
        assertFalse(value.rawReasoningPersisted)
        assertEquals(VexLifeDreamRevisitContract.Effects(), value.effects)
        assertFalse(value.semanticAcceptanceGranted)
        assertFalse(value.memoryWriteAuthorityGranted)
        assertFalse(value.lessonAuthorityGranted)
        assertFalse(value.rhythmAuthorityGranted)
    }

    @Test
    fun noDurableOutputCannotSmuggleDreamSeedProposal() {
        assertFailsWith<IllegalArgumentException> {
            VexLifeDreamRevisitContract.validateResult(
                result(
                    disposition = VexLifeDreamRevisitContract.ResultDisposition.NO_DURABLE_OUTPUT,
                ),
            )
        }
    }

    @Test
    fun seedProposalMustRemainInsideRevisitedSources() {
        assertFailsWith<IllegalArgumentException> {
            VexLifeDreamRevisitContract.validateResult(
                result(
                    seedProposal = proposal().copy(sourceRefs = listOf("event.not-revisited")),
                ),
            )
        }
    }

    @Test
    fun DreamSeedCannotGrantMemoryLessonOrRhythmAuthority() {
        val seed =
            VexLifeDreamRevisitContract.DreamSeed(
                homeRef = "vex-home.device.test",
                deviceRef = "device.test",
                companionLineageRef = "companion-lineage.test",
                threadRef = "thread.test",
                sourceDreamRevisitResultSha256 = "a".repeat(64),
                sourceRefs = listOf("event.dream.one"),
                summary = proposal().summary,
                recognitionAnchors = proposal().recognitionAnchors,
                openQuestions = proposal().openQuestions,
                selfAttributedVantage = vantage(),
                formedAt = "2026-11-30T21:30:00-08:00",
                semanticAcceptanceGranted = true,
            )

        assertFailsWith<IllegalArgumentException> {
            VexLifeDreamRevisitContract.validateSeed(seed)
        }
    }

    @Test
    fun SeedMustBindExactProposalAndResultIdentity() {
        val source = VexLifeDreamRevisitContract.validateResult(result())
        val resultSha = "b".repeat(64)
        val p = requireNotNull(source.seedProposal)
        val seed =
            VexLifeDreamRevisitContract.DreamSeed(
                homeRef = source.homeRef,
                deviceRef = source.deviceRef,
                companionLineageRef = source.companionLineageRef,
                threadRef = source.threadRef,
                sourceDreamRevisitResultSha256 = resultSha,
                sourceRefs = p.sourceRefs,
                summary = p.summary,
                recognitionAnchors = p.recognitionAnchors,
                openQuestions = p.openQuestions,
                selfAttributedVantage = p.selfAttributedVantage,
                formedAt = source.formedAt,
            )

        val validated =
            VexLifeDreamRevisitContract.validateSeedAgainstResult(
                seed = seed,
                result = source,
                resultSha256 = resultSha,
            )

        assertEquals(resultSha, validated.sourceDreamRevisitResultSha256)
        assertEquals(VexLifeDreamRevisitContract.SeedStanding.PROVISIONAL, validated.standing)
    }
}

// [VXG RealForever]
