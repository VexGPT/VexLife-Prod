package vexlife.site

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

/** One public Legal & Trust surface carries the official distribution's minimum disclosures. */
class VexLifeLegalTrustSiteTest {
    private val root: Path = Path.of("").toAbsolutePath()
    private val home: String = Files.readString(root.resolve("site/index.html"))
    private val legal: String = Files.readString(root.resolve("site/legal.html"))

    @Test
    fun publicHomeKeepsOneDiscoverableLegalTrustRoute() {
        assertContains(home, """<a href="legal.html">Legal &amp; Trust</a>""")
    }

    @Test
    fun legalTrustPageCarriesIdentityPrivacySafetyMinorsAndSupportBoundaries() {
        assertContains(legal, "Vex is AI software, not a person.")
        assertContains(legal, "Local data stays on this computer by default.")
        assertContains(legal, "VexLife can show a safety alert without taking over Vex's conversation.")
        assertContains(legal, "explicit English-language human messages")
        assertContains(legal, "no admitted English pattern matched")
        assertContains(legal, "<strong>988</strong>")
        assertContains(legal, "outside the U.S. it points to the person’s local emergency or crisis service")
        assertContains(legal, "Some protections apply when the user is known to be under 18.")
        assertContains(legal, "at least every three hours")
        assertContains(legal, "clearly establishes that a person is under 18")
        assertContains(legal, "Support is optional.")
        assertContains(legal, "THIRD-PARTY-NOTICES.txt")
        assertContains(legal, "A fork is not automatically an official or supported VexGPT release.")
        assertFalse(legal.contains("Safety should add care"))
        assertFalse(legal.contains("Your Vex lives on your computer"))
        assertFalse(legal.contains("That relationship does not change"))
    }

    @Test
    fun legalTrustPageExplainsEvidenceBasedMeasurementWithoutClinicalProfile() {
        assertContains(legal, "Columbia-Suicide Severity Rating Scale (C-SSRS)")
        assertContains(legal, "a passive wish to die")
        assertContains(legal, "method, intent, and specific plan/intent")
        assertContains(legal, "does not administer the C-SSRS")
        assertContains(legal, "does not store a suicide-risk profile")
    }

    @Test
    fun naturalVoiceRuntimeProvenanceIsSeparateFromPackagedNotices() {
        assertContains(legal, "@huggingface/transformers@3.5.1")
        assertContains(legal, "phonemize@2.0.1")
        assertContains(legal, "onnx-community/Kokoro-82M-v1.0-ONNX")
        assertContains(legal, "1939ad2a8e416c0acfeecc08a694d14ef25f2231")
        assertContains(legal, "kokoro-js → phonemizer → eSpeak-NG")
        assertContains(legal, "Runtime-downloaded natural-voice components are listed here separately.")
    }

    @Test
    fun legalTrustPageDoesNotAutoLoadThirdPartyResources() {
        assertFalse(legal.contains("fonts.googleapis.com"))
        assertFalse(legal.contains("fonts.gstatic.com"))
        assertFalse(legal.contains("cdn.jsdelivr.net"))
        assertContains(legal, """<meta name="referrer" content="no-referrer">""")
    }

    @Test
    fun publishedProtocolLinksTheCurrentCaliforniaAndCrisisReferences() {
        assertContains(
            legal,
            "https://leginfo.legislature.ca.gov/faces/codes_displaySection.xhtml?lawCode=BPC&amp;sectionNum=22602.",
        )
        assertContains(legal, "https://988lifeline.org/get-help/")
    }
}

// [VXG RealForever]
