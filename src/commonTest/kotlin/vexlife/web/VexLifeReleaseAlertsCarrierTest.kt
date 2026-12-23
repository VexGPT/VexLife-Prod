package vexlife.web

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import vexlife.release.VexLifePublishedReleaseRefreshPolicy
import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.service.VexLifeProdServiceContract

/**
 * Current Product-Spiral manifestation proof.
 *
 * ReleaseInbox remains the semantic owner. The Spiral owns only presentation geometry and the
 * positional attention projection:
 *
 * collapsed Spiral -> unread attention on the Spiral host
 * expanded Spiral  -> unread attention on the authored Alerts child
 */
class VexLifeReleaseAlertsCarrierTest {
    private val bundle =
        VexLifeWebP1RuntimeArtifacts.generate()

    @Test
    fun spiralReusesTheAuthoredReleaseAlertsControlAndPanel() {
        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"${VexLifeWebP1.ReleaseAlerts.identity.ref}\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"release-alerts-source\" class=\"quick-action quick-action-glyph\"",
            ),
            "the authored release-alert control should remain the expanded Spiral child",
        )
        assertFalse(
            bundle.html.contains(
                "id=\"release-alerts-source\" hidden",
            ),
            "Spiral presentation state, not a hard hidden attribute, owns the child's visibility",
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"${VexLifeWebP1.ReleaseAlertsPanel.identity.ref}\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"${VexLifeWebP1.ReleaseAlertsList.identity.ref}\"",
            ),
        )
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ReleaseAlertsPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ReleaseAlertsControlPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ReleaseAlertsStringsPath))
        assertTrue(bundle.javascript.contains(VexLifeReleaseInboxFamily.KeyQuickAction))
        assertTrue(bundle.javascript.contains("byId('release-alerts-source')"))
        assertTrue(bundle.javascript.contains("state.releaseAlerts?.display?.unreadCount"))
        assertTrue(bundle.javascript.contains("unreadReleaseAlerts && !state.quickActionsOpen"))
        assertTrue(bundle.javascript.contains("unreadReleaseAlerts && state.quickActionsOpen"))
        assertTrue(bundle.javascript.contains("trigger.dataset.attention"))
        assertTrue(bundle.javascript.contains("releaseAlertsButton.dataset.attention"))
        assertTrue(bundle.javascript.contains("entry.releaseIdentifier"))
        assertTrue(bundle.javascript.contains("entry.viewControlRef"))
        assertTrue(bundle.javascript.contains("entry.dismissControlRef"))
        assertTrue(bundle.javascript.contains("release: entry.release"))
        assertTrue(bundle.javascript.contains("result.pageToOpenOrNull"))
        assertTrue(bundle.css.contains(".quick-action[data-attention=\"true\"]::after"))
        assertTrue(bundle.css.contains("background: var(--critical-bg)"))
        assertFalse(
            bundle.javascript.contains(
                "const QUICK_ACTIONS = [",
            ),
            "Alerts must not restore the old parallel quick-action registry",
        )
    }

    @Test
    fun releaseObservationDoesNotBlockStartupOrBecomeHighFrequencyPolling() {
        val pollingStart =
            bundle.javascript.indexOf(
                "// Vision still crosses a native/OS boundary",
            )
        assertTrue(
            pollingStart >= 0,
            "the remaining timed observation must stay explicit at the held Vision boundary",
        )
        val polling =
            bundle.javascript
                .substring(
                    pollingStart,
                )
                .substringBefore(
                    "}, 2500);",
                )
        assertTrue(
            polling.contains("loadVision()"),
            "Vision remains the one timed observation while its native/OS push boundary is held",
        )
        assertFalse(
            polling.contains("loadConversation()") ||
                polling.contains("loadConversationNavigation()") ||
                polling.contains("loadReleaseAlerts"),
            "Conversation, Navigation and Release Alerts must not join the held Vision polling loop",
        )

        val startup =
            bundle.javascript
                .substringAfter("void Promise.all([")
                .substringBefore("])")
        assertFalse(
            startup.contains("loadReleaseAlerts"),
            "outside release observation must not hold Product startup rendering",
        )
        assertTrue(
            bundle.javascript.contains("void loadReleaseAlerts().catch(() => {});"),
            "release observation should begin after core presentation arrival",
        )
        assertTrue(
            bundle.javascript.contains("document.addEventListener('visibilitychange'"),
            "foreground return should create a freshness opportunity",
        )
    }

    @Test
    fun visibleReleaseOpportunityUsesOwnerRetryWindowAndNeverPollsConversation() {
        val window = VexLifePublishedReleaseRefreshPolicy.UnavailableRetryWindowMillis
        val intervals = Regex("""setInterval\(\(\) => \{[\s\S]*?\},\s*\d+\);""")
            .findAll(bundle.javascript)
            .map { it.value }
            .filter { it.contains("loadReleaseAlerts()") }
            .toList()
        assertTrue(intervals.size == 1)
        assertTrue(intervals.single().endsWith("}, $window);"))
        assertTrue(intervals.single().contains("if (!document.hidden)"))
        assertFalse(intervals.single().contains("loadConversation"))
        assertFalse(intervals.single().contains("loadVision()"))
    }

    @Test
    fun spiralDoesNotOwnReleaseWordsOrInventEngagementAnimation() {
        assertFalse(
            bundle.javascript.contains("VexLife updates"),
            "release-alert words must come from the Family's keyed DisplayState",
        )
        assertFalse(
            bundle.html.contains("VexLife updates"),
            "release-alert markup must not author Product words",
        )
        assertFalse(
            bundle.css.contains("pulse", ignoreCase = true),
            "release attention is positional, not animated engagement pressure",
        )
    }
}

// [VXG RealForever]
