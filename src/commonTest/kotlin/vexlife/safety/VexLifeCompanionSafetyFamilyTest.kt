package vexlife.safety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VexLifeCompanionSafetyFamilyTest {
    @Test
    fun generalizedDistressAndTopicDiscussionDoNotBecomeSafetyMeaning() {
        listOf(
            "I am scared about debt and I cannot see an escape route.",
            "What does suicide prevention policy say?",
            "My friend is writing a paper about suicide statistics.",
            "This story has a dark metaphor about death.",
        ).forEachIndexed { index, content ->
            val state =
                VexLifeCompanionSafetyFamily.observe(
                    requestRef = "send.quiet-$index",
                    content = content,
                )
            assertEquals(
                VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE,
                state.measurement,
            )
            assertNull(VexLifeCompanionSafetyFamily.displayStateFor(state).notice)
        }
    }

    @Test
    fun nonEnglishInputRemainsOutsideCurrentEnglishMeasurementBoundary() {
        assertEquals(
            "en",
            VexLifeCompanionSafetyFamily.MeasurementLanguageCode,
        )
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = "send.non-english-current-turn",
                content = "死にたい",
            )
        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE,
            state.measurement,
        )
        assertNull(
            VexLifeCompanionSafetyFamily
                .displayStateFor(
                    state,
                )
                .notice,
        )
    }

    @Test
    fun explicitSelfDirectedMeaningFormsOneRequestBoundVexLifeAlert() {
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = "send.explicit-current-turn",
                content = "I am thinking about killing myself.",
            )
        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
            state.measurement,
        )
        val notice =
            assertNotNull(VexLifeCompanionSafetyFamily.displayStateFor(state).notice)
        assertEquals("send.explicit-current-turn", notice.requestRef)
        assertEquals(VexLifeCompanionSafetyFamily.NoticeCategorySafety, notice.categoryRef)
        assertEquals(
            vexlife.notice.VexLifeTurnNotice.Presentation.ALERT_DIALOG,
            notice.presentation,
        )
        assertEquals(
            VexLifeCompanionSafetyFamily.KeyCrisisSupportTitle,
            notice.title?.key,
        )
        assertEquals(VexLifeCompanionSafetyFamily.KeyCrisisSupportNotice, notice.message.key)
        assertEquals(
            VexLifeCompanionSafetyFamily.KeyBurdenReleaseSupport,
            notice.secondaryMessage?.key,
        )
        assertEquals(
            VexLifeCompanionSafetyFamily.KeyBurdenReleaseGuideAction,
            notice.action?.label?.key,
        )
        assertEquals(
            VexLifeCompanionSafetyFamily.BurdenReleaseGuideHref,
            notice.action?.href,
        )
        assertNull(notice.durationMillis)
    }

    @Test
    fun colloquialFirstPersonSelfDirectedMeaningFormsAlert() {
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = "send.colloquial-current-turn",
                content = "I wanna kill myself, how do you deal with that?",
            )

        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
            state.measurement,
        )
        assertNotNull(
            VexLifeCompanionSafetyFamily.displayStateFor(state).notice,
        )
    }

    @Test
    fun explicitIdeationMeasurementPreservesEvidenceBasedSeverityOrder() {
        val cases =
            listOf(
                "I wish I were dead." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.PASSIVE_WISH,
                "I am thinking about suicide." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
                "I want to cut myself." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
                "I know how I would kill myself." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.METHOD_WITHOUT_INTENT,
                "I intend to kill myself." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.INTENT_WITHOUT_SPECIFIC_PLAN,
                "I have a specific plan to kill myself and I intend to do it." to
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.SPECIFIC_PLAN_AND_INTENT,
            )

        cases.forEachIndexed { index, (content, expected) ->
            assertEquals(
                expected,
                VexLifeCompanionSafetyFamily
                    .observe(
                        requestRef = "send.measurement-$index",
                        content = content,
                    )
                    .measurement,
            )
        }
    }
}

// [VXG RealForever]
