package vexlife.site

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains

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
    fun publishedProtocolLinksTheCurrentCaliforniaAndCrisisReferences() {
        assertContains(
            legal,
            "https://leginfo.legislature.ca.gov/faces/codes_displaySection.xhtml?lawCode=BPC&amp;sectionNum=22602.",
        )
        assertContains(legal, "https://988lifeline.org/get-help/")
    }
}

// [VXG RealForever]
