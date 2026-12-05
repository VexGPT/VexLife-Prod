package vexlife.site

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

/** Release-surface invariants for preview comparison and branded Mac disk images. */
class VexLifePreviewUpdateTest {
    private val root: Path = Path.of("").toAbsolutePath()
    private val siteScript = Files.readString(root.resolve("site/assets/site.js"))
    private val sitePage = Files.readString(root.resolve("site/index.html"))
    private val macDownloadRoute =
        Files.readString(root.resolve("site/data/mac-download-route.json"))
    private val releaseContract =
        Files.readString(root.resolve("packaging/macos-app/release-contract.json"))
    private val buildSource = Files.readString(root.resolve("build.gradle.kts"))
    private val appIconArtwork =
        Files.readString(root.resolve("packaging/macos-app/vextreme-app-icon.svg"))
    private val releaseScript =
        Files.readString(root.resolve("tools/release/publish-mac-release.sh"))
    private val pagesPublishScript =
        Files.readString(root.resolve("tools/site/publish-gh-pages.sh"))

    @Test
    fun publicDownloadOffersOnlyNewestStableOrNewestPreviewFallback() {
        assertContains(
            siteScript,
            "var choices = stable.length ? stable.slice(0, 1) : mains.slice(0, 1);",
        )
        assertContains(
            siteScript,
            ".sort(function (a, b) { return versionKey(b.tag) - versionKey(a.tag); })\n      .slice(0, 1)",
        )
        assertFalse(siteScript.contains("mains.slice(0, 2)"))
    }

    @Test
    fun macReleaseContractBindsTheBrandedMountedVolumeIcon() {
        assertContains(releaseContract, "\"diskImageVolumeIconName\": \".VolumeIcon.icns\"")
        assertContains(releaseContract, "\"applicationIconName\": \"applet.icns\"")
    }

    @Test
    fun appleScriptAssetCatalogCannotOverrideTheSourceOwnedAppletIcon() {
        assertContains(buildSource, "resources.resolve(\n                \"Assets.car\",")
        assertContains(buildSource, "\"CFBundleIconName\"")
        assertContains(buildSource, "\"CFBundleIconFile\"")
        assertContains(buildSource, "\"applet\"")
    }

    @Test
    fun unsignedFirstLaunchOffersTheSupportedPrivacySecurityRoute() {
        assertContains(
            macDownloadRoute,
            "x-apple.systempreferences:com.apple.settings.PrivacySecurity.extension",
        )
        assertContains(
            macDownloadRoute,
            "Apple menu → System Settings → Privacy & Security",
        )
        assertContains(sitePage, "https://support.apple.com/102445")
        assertFalse(buildSource.contains("Open Privacy & Security.webloc"))
    }

    @Test
    fun sealedDiskImageStripsMountTimeBookkeeping() {
        assertContains(buildSource, "\".fseventsd\"")
        assertContains(buildSource, "\"no_log\"")
        assertContains(buildSource, "\".Spotlight-V100\"")
        assertContains(buildSource, "\".Trashes\"")
        val suppression = buildSource.indexOf("val fseventsNoLog =")
        val finalCleanup = buildSource.indexOf("Final cleanup is deliberately adjacent to detach")
        val detach = buildSource.indexOf("\"detach\",", finalCleanup)
        kotlin.test.assertTrue(
            suppression >= 0 &&
                finalCleanup > suppression &&
                detach > finalCleanup,
            "FSEvents suppression must remain active through writable-volume changes and cleanup must stay immediately before detach",
        )
    }

    @Test
    fun appIconUsesAFullCanvasCompositionInsteadOfThumbnailingTheRawMark() {
        assertContains(appIconArtwork, "width=\"1024\" height=\"1024\"")
        assertContains(appIconArtwork, "translate(62 62) scale(7.5)")
        assertContains(buildSource, "macApplicationIconArtworkSource")
        assertContains(buildSource, "packaging/macos-app/vextreme-app-icon.svg")
    }

    @Test
    fun releasePublicationRefreshesThePublicDownloadCatalogAfterTheReleaseExists() {
        val releaseCreate = releaseScript.indexOf("gh release create")
        val pagesPublish = releaseScript.indexOf("tools/site/publish-gh-pages.sh")
        assertContains(releaseScript, "VEXLIFE_REPOSITORY=\"\$REPOSITORY\"")
        assertContains(releaseScript, "tools/site/publish-gh-pages.sh")
        kotlin.test.assertTrue(releaseCreate >= 0 && pagesPublish > releaseCreate)
    }

    @Test
    fun hostedPagesPublicationConfiguresGitAuthenticationBeforeTheSeparatePushCheckout() {
        val setupGit = pagesPublishScript.indexOf("gh auth setup-git")
        val clone = pagesPublishScript.indexOf("git clone --quiet --no-checkout")
        kotlin.test.assertTrue(setupGit >= 0 && clone > setupGit)
    }

    @Test
    fun publicFooterUsesTheMaintainerContactVictorActuallyControls() {
        assertContains(sitePage, "VexLife · built and maintained by Victor Gong")
        assertContains(sitePage, "mailto:vgong24@gmail.com")
        assertContains(sitePage, "https://github.com/VexGPT/VexLife-Prod")
        assertContains(sitePage, "https://vgong24.github.io/Vextreme/pages/vex-support.html")
        assertContains(sitePage, "https://www.instagram.com/victoweng/")
        assertFalse(sitePage.contains("victor.gong@vextreme24.com"))
    }
}
