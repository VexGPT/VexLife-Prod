package vexlife.web

import kotlin.test.Test
import kotlin.test.assertContains

/** Current public-trust runtime behavior must remain a bounded presentation relationship. */
class VexLifePublicTrustRuntimeTest {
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
}

// [VXG RealForever]
