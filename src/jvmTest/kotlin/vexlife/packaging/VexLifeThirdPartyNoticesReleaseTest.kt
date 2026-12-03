package vexlife.packaging

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains

/** Release proof must derive and publish notices from the exact candidate rather than a manual list. */
class VexLifeThirdPartyNoticesReleaseTest {
    private val root: Path = Path.of("").toAbsolutePath()
    private val generator = Files.readString(root.resolve("tools/legal/generate-third-party-notices.sh"))
    private val proof = Files.readString(root.resolve("tools/release/prove-mac-candidate.sh"))
    private val publication = Files.readString(root.resolve("tools/release/publish-mac-release.sh"))

    @Test
    fun generatorReadsTheActualPackagedLicenseSurfaces() {
        assertContains(generator, """$IMAGE_ROOT/runtime/release""")
        assertContains(generator, """find "$IMAGE_ROOT" -type f""")
        assertContains(generator, """-iname 'LICENSE*'""")
        assertContains(generator, """find "$IMAGE_ROOT/lib" -maxdepth 1 -type f -name '*.jar'""")
        assertContains(generator, """unzip -p "$jar" "$entry"""")
        assertContains(generator, "product-source-sha:")
        assertContains(generator, "VexLife-Prod source license (MIT)")
    }

    @Test
    fun candidateProofFormsOneSourceBoundNoticesArtifact() {
        assertContains(proof, """THIRD_PARTY_NOTICES="$APP_DIR/THIRD-PARTY-NOTICES.txt"""")
        assertContains(proof, "tools/legal/generate-third-party-notices.sh")
        assertContains(proof, """"$SOURCE_SHA"""")
        assertContains(proof, """VEXLIFE_THIRD_PARTY_NOTICES""")
    }

    @Test
    fun previewAndStablePublicationCarryTheGeneratedNotices() {
        assertContains(publication, """THIRD_PARTY_NOTICES="$APP_DIR/THIRD-PARTY-NOTICES.txt"""")
        assertContains(publication, """gh release upload "$TAG"""")
        assertContains(publication, """"$THIRD_PARTY_NOTICES" --clobber""")
        assertContains(publication, """gh release create "v$VERSION"""")
        assertContains(publication, """"$RECEIPT" "$THIRD_PARTY_NOTICES"""")
        assertContains(
            publication,
            "Third-party license and runtime notices are published as THIRD-PARTY-NOTICES.txt beside this release.",
        )
    }
}

// [VXG RealForever]
