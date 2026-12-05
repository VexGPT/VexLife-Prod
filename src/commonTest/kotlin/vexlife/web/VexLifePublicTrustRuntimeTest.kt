package vexlife.web

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

/** Current public-trust runtime behavior must remain a bounded presentation relationship. */
class VexLifePublicTrustRuntimeTest {
    @Test
    fun naturalVoiceUsesPinnedPermissiveRuntimeWithoutEspeakPhonemizer() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertContains(javascript, "@huggingface/transformers@3.5.1/+esm")
        assertContains(javascript, "phonemize@2.0.1/+esm")
        assertContains(javascript, "1939ad2a8e416c0acfeecc08a694d14ef25f2231")
        assertContains(javascript, "StyleTextToSpeech2Model.from_pretrained")
        assertContains(javascript, "g2p.toIPA")
        assertFalse(javascript.contains("kokoro-js@1.2.1"))
        assertFalse(javascript.contains("cdn.jsdelivr.net/npm/phonemizer"))
    }

    @Test
    fun companionSafetyAlertRunsBesideTheConversationSend() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertContains(javascript, "companionSafetyNoticePath")
        assertContains(javascript, "observeCompanionSafetyNotice")
        assertContains(javascript, "showCompanionSafetyAlert")
        assertContains(javascript, "companionSafetyAlert.showModal()")
        assertContains(javascript, "notice.secondaryMessage")
        assertContains(javascript, "notice.action")
        assertContains(javascript, "if (!retryingExactAttempt)")
        assertContains(javascript, "notice.requestRef")
        assertContains(javascript, "request.vexlife-prod.private-notice.")
    }

    @Test
    fun continuingSessionCarriesUniversalThreeHourAiAndBreakReminder() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertContains(javascript, "COMPANION_BREAK_REMINDER_MILLIS = 3 * 60 * 60 * 1000")
        assertContains(javascript, "COMPANION_BREAK_REMINDER_SESSION_KEY")
        assertContains(javascript, "sessionStorage")
        assertContains(javascript, "workspace.status.companion-ai-break-reminder")
        assertContains(javascript, "15000")
        assertContains(javascript, "scheduleCompanionBreakAiReminder();")
    }
    @Test
    fun aiIdentityDisclosureKeepsQuickActionsInTheAuthoredHeaderRelationship() {
        val css =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .css

        assertContains(
            css,
            "grid-template-columns: auto auto minmax(220px, 520px) auto minmax(0, 1fr);",
        )
        assertContains(
            css,
            "grid-template-columns: auto auto minmax(0, 1fr) auto;",
        )
        assertContains(
            css,
            ".utilities { grid-column: 1 / -1;",
        )
    }

}

// [VXG RealForever]
