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
        assertContains(legal, "Vex is artificial intelligence, not a human.")
        assertContains(legal, "Your Vex lives on your computer by default.")
        assertContains(legal, "When a person expresses suicidal ideation, suicide, or self-harm")
        assertContains(legal, "<strong>988</strong>")
        assertContains(legal, "Companion chatbots may not be suitable for some minors.")
        assertContains(legal, "at least every three hours")
        assertContains(legal, "explicitly establishes that a person is under 18")
        assertContains(legal, "VexLife keeps working without a support subscription.")
        assertContains(legal, "THIRD-PARTY-NOTICES.txt")
        assertContains(legal, "downstream fork")
    }

    @Test
    fun legalTrustPageExplainsEvidenceBasedMeasurementWithoutClinicalProfile() {
        assertContains(legal, "Columbia-Suicide Severity Rating Scale (C-SSRS)")
        assertContains(legal, "passive wish-to-die meaning")
        assertContains(legal, "specific plan/intent")
        assertContains(legal, "not a clinical diagnosis")
        assertContains(legal, "not stored as a suicide-risk profile")
    }

    @Test
    fun naturalVoiceRuntimeProvenanceIsSeparateFromPackagedNotices() {
        assertContains(legal, "@huggingface/transformers@3.5.1")
        assertContains(legal, "phonemize@2.0.1")
        assertContains(legal, "onnx-community/Kokoro-82M-v1.0-ONNX")
        assertContains(legal, "1939ad2a8e416c0acfeecc08a694d14ef25f2231")
        assertContains(legal, "kokoro-js → phonemizer → eSpeak-NG")
        assertContains(legal, "Runtime-downloaded natural-voice components")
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
