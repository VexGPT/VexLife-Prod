package vexlife.site

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VexLifeMacFirstDownloadTest {
    private val root: Path = Path.of("").toAbsolutePath()
    private val page = Files.readString(root.resolve("site/index.html"))
    private val script = Files.readString(root.resolve("site/assets/site.js"))
    private val css = Files.readString(root.resolve("site/assets/site.css"))
    private val route = Files.readString(root.resolve("site/data/mac-download-route.json"))
    private val walkthrough = Files.readString(root.resolve("site/data/walkthrough.json"))

    @Test
    fun productIdentityIsNotMacIdentity() {
        assertContains(page, "A companion that lives with you")
        assertContains(page, "VexLife runs Vex locally with a model you choose.")
        assertContains(page, "Download for Mac")
        assertContains(page, "Mac</span><span>Available now")
        assertContains(page, "Windows</span><span>In progress")
        assertContains(page, "Mobile connectivity</span><span>In progress")
        assertFalse(page.contains("A companion that lives on your Mac"))
        assertFalse(page.contains("VexLife runs Vex on your Mac"))
    }

    @Test
    fun macPrimaryActionsKeepOpeningHelpBesideDownload() {
        val download = page.indexOf("id=\"mac-download\"")
        val howToOpen = page.indexOf("id=\"mac-open-guide\"")
        val facts = page.indexOf("id=\"mac-facts\"")
        val releaseNotes = page.indexOf("id=\"mac-notes\"")

        assertTrue(download >= 0)
        assertTrue(howToOpen > download)
        assertTrue(facts > howToOpen)
        assertTrue(releaseNotes > facts)
        assertContains(page, ">How to open</a>")
        assertContains(script, "next.hidden = true")
        assertContains(css, ".mac-card-footer")
        assertContains(css, ".mac-release-notes")
    }

    @Test
    fun macRouteKeepsSevenVisualStepsAndDefersScreenshots() {
        val stepIds =
            listOf(
                "\"download\"",
                "\"applications\"",
                "\"open\"",
                "\"done\"",
                "\"privacy-security\"",
                "\"open-anyway\"",
                "\"confirm-open\"",
            )
        stepIds.forEach { assertContains(route, it) }
        assertEquals(7, Regex("\\\"image\\\"\\s*:\\s*null").findAll(route).count())
        assertContains(route, "Open Privacy & Security")
        assertContains(route, "Open Anyway")
        assertContains(route, "Confirm Open")
    }

    @Test
    fun enlargedGalleryIsKeyboardAndDialogBased() {
        assertContains(page, "<dialog class=\"guide-dialog\"")
        assertContains(script, "showModal")
        assertContains(script, "ArrowLeft")
        assertContains(script, "ArrowRight")
        assertContains(script, "Select to enlarge")
        assertContains(css, ".guide-dialog::backdrop")
        assertContains(css, "cursor: zoom-in")
    }

    @Test
    fun trustExplanationComesAfterTheRoute() {
        val guide = page.indexOf("id=\"mac-guide-steps\"")
        val explanation = page.indexOf("Why did macOS ask this?")
        val setup = page.indexOf("Continue to the VexLife Setup guide")
        assertTrue(guide >= 0)
        assertTrue(explanation > guide)
        assertTrue(setup > explanation)
        assertContains(page, "not signed with an Apple Developer ID or notarized by Apple yet")
        assertContains(page, "VexLife does not bypass that security decision.")
    }

    @Test
    fun reusableSetupLanguageDoesNotDefineVexLifeAsMacOnly() {
        assertContains(walkthrough, "system language")
        assertContains(walkthrough, "fits this machine")
        assertContains(walkthrough, "Vex answers locally")
    }

    @Test
    fun releaseAssetSizeUsesHumanUnits() {
        assertContains(script, "humanFileSize")
        assertContains(script, "' GB'")
        assertContains(script, "' MB'")
        assertContains(script, "fact('Size', humanFileSize(mac.size))")
    }
}
