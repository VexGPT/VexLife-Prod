package vexlife.release

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import vexlife.release.VexLifeInstalledReleaseIdentity.Distribution
import vexlife.release.VexLifeReleaseIdentity.SourceSha
import vexlife.release.VexLifeReleaseIdentity.Value

/**
 * Actual publication wire -> observer -> installed identity -> Family -> View/Dismiss -> restart.
 */
class VexLifeReleaseExperienceTest {
    private val oldSource = "5528be01d29f90f0a538898c447f8fd544fce222"
    private val newSource = "f2c4017a2d5d066af87bd1575c3b76002daff9f5"
    private val body =
        checkNotNull(javaClass.getResource("/release/published-stable-1.0.2-1.0.3.json")).readText()
    private val provider = VexLifeGitHubReleaseProvider {
        VexLifeGitHubReleaseProvider.Response(200, body)
    }

    @Test
    fun recordedPublicationReachesUnreadAndExactViewAndResolvesAfterReplacement() {
        val home = Files.createTempDirectory("vexlife-release-experience-").toAbsolutePath()
        try {
            val sentinel = home.resolve("existing-conversation")
            Files.writeString(sentinel, "preserved")
            fun updates(source: String) =
                VexLifeReleaseUpdates(
                    sourceSha = source,
                    productHome = home,
                    observer = VexLifeReleaseUpdates.Observer(provider::observe),
                )
            val service = updates(oldSource)
            val alert = service.projection()
            assertEquals(1, alert.unreadCount)
            assertEquals("1.0.3", alert.items.single().releaseIdentifier)
            val view =
                service.control(VexLifeReleaseInboxFamily.ControlView, alert.items.single().release)
            assertEquals(VexLifeReleaseUpdates.ControlOutcome.Realized, view.outcome)
            assertEquals(
                "https://vexgpt.github.io/VexLife-Prod/?release=v1.0.3#download",
                view.pageToOpenOrNull?.value,
            )
            assertEquals(0, updates(oldSource).projection().unreadCount)
            assertEquals(1, updates(oldSource).projection().items.size)
            val current = updates(newSource).projection()
            assertEquals(0, current.unreadCount)
            assertEquals(emptyList(), current.items)
            assertEquals(VexLifeReleaseInboxFamily.KeyEmpty, current.empty.key)
            assertEquals("preserved", Files.readString(sentinel))
        } finally {
            home.toFile().deleteRecursively()
        }
    }

    @Test
    fun explicitInstalledDistributionDistinguishesSameCommitPreviewAndStable() {
        val source = SourceSha(oldSource)
        val stable = Value.Stable(VexLifeReleaseIdentity.SemanticVersion(1, 0, 2), source)
        val preview = Value.Preview(source)
        val snapshot = provider.snapshot(body, 300)
        val both =
            snapshot.copy(
                releases =
                    snapshot.releases +
                        VexLifeReleaseIdentity.Published(
                            preview,
                            250,
                            VexLifeReleaseIdentity.HttpsPage("https://example.com"),
                        )
            )
        assertIs<VexLifeInstalledReleaseIdentity.State.Unknown>(
            VexLifeInstalledReleaseIdentity.resolve(source, both)
        )
        for (identity in listOf(stable, preview)) {
            assertEquals(
                VexLifeInstalledReleaseIdentity.State.Identified(identity),
                VexLifeInstalledReleaseIdentity.resolve(
                    source,
                    both,
                    Distribution.Published(identity),
                ),
            )
        }
        assertIs<VexLifeInstalledReleaseIdentity.State.Unknown>(
            VexLifeInstalledReleaseIdentity.resolve(source, both, Distribution.Held)
        )
        assertIs<VexLifeInstalledReleaseIdentity.State.Unknown>(
            VexLifeInstalledReleaseIdentity.resolve(
                source,
                both,
                Distribution.Published(
                    Value.Stable(VexLifeReleaseIdentity.SemanticVersion(9, 0, 0), source)
                ),
            )
        )
    }

    @Test
    fun installedPlistProjectionIsSourceBoundAndCandidateCannotBecomePublished() {
        val source = SourceSha(oldSource)
        fun plist(
            channel: String,
            version: String,
            identity: String,
            sha: String = oldSource,
        ): JsonObject =
            Json.parseToJsonElement(
                """
                {"CFBundleIdentifier":"com.vexlife.prod",
                 "VexLifeProdExpectedSourceSha":"$sha",
                 "VexLifeProdDistributionChannel":"$channel",
                 "VexLifeProdDistributionIdentity":"$identity",
                 "CFBundleShortVersionString":"$version"}
            """
                    .trimIndent()
            ) as JsonObject
        assertEquals(
            Distribution.Published(Value.Preview(source)),
            VexLifeMacInstalledRelease.project(
                plist("preview", "0.0.0", "preview:$oldSource"),
                source,
            ),
        )
        assertEquals(
            Distribution.Published(
                Value.Stable(VexLifeReleaseIdentity.SemanticVersion(1, 0, 2), source)
            ),
            VexLifeMacInstalledRelease.project(
                plist("stable", "1.0.2", "stable:1.0.2@$oldSource"),
                source,
            ),
        )
        assertEquals(
            Distribution.Held,
            VexLifeMacInstalledRelease.project(
                plist("candidate", "0.0.0", "candidate:$oldSource"),
                source,
            ),
        )
        assertEquals(
            Distribution.Held,
            VexLifeMacInstalledRelease.project(
                plist("stable", "1.0.2", "stable:1.0.2@$oldSource", newSource),
                source,
            ),
        )
        assertEquals(
            Distribution.Held,
            VexLifeMacInstalledRelease.project(
                plist("stable", "1.0.3", "stable:1.0.2@$oldSource"),
                source,
            ),
        )
    }
}

// [VXG RealForever]
