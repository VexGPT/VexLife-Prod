package vexlife.packaging

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains

/** Release proof derives and publishes notices from the exact candidate rather than a manual list. */
class VexLifeThirdPartyNoticesReleaseTest {
    private val root: Path = Path.of("").toAbsolutePath()
    private val generator = Files.readString(root.resolve("tools/legal/generate-third-party-notices.sh"))
    private val proof = Files.readString(root.resolve("tools/release/prove-mac-candidate.sh"))
    private val publication = Files.readString(root.resolve("tools/release/publish-mac-release.sh"))

    @Test
    fun generatorReadsTheActualPackagedLicenseSurfaces() {
        assertContains(generator, "runtime/release")
        assertContains(generator, "runtime/legal")
        assertContains(generator, "ASSEMBLY_EXCEPTION")
        assertContains(generator, "ADDITIONAL_LICENSE_INFO")
        assertContains(generator, "-iname 'LICENSE*'")
        assertContains(generator, "-type f -name '*.jar'")
        assertContains(generator, "META-INF/")
        assertContains(generator, "unzip -p")
        assertContains(generator, "product-source-sha:")
        assertContains(generator, "VexLife-Prod source license (MIT)")
    }

    @Test
    fun candidateProofFormsOneSourceBoundNoticesArtifact() {
        assertContains(proof, "THIRD-PARTY-NOTICES.txt")
        assertContains(proof, "tools/legal/generate-third-party-notices.sh")
        assertContains(proof, "VEXLIFE_THIRD_PARTY_NOTICES")
    }

    @Test
    fun previewAndStablePublicationCarryTheGeneratedNotices() {
        assertContains(publication, "THIRD-PARTY-NOTICES.txt")
        assertContains(publication, "gh release upload")
        assertContains(publication, "gh release create")
        assertContains(publication, "--clobber")
        assertContains(
            publication,
            "Third-party license and runtime notices are published as THIRD-PARTY-NOTICES.txt beside this release.",
        )
    }
}

// [VXG RealForever]
