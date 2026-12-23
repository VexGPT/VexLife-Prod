package vexlife.release

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VexLifeGitHubReleaseProviderTest {
    private fun release(
        tag: String,
        prerelease: Boolean,
        sourceSha: String,
        publishedAt: String,
        htmlUrl: String =
            "https://github.com/VexGPT/VexLife-Prod/releases/tag/$tag",
        assetName: String =
            "VexLife-macOS-AppleSilicon.dmg",
    ): String =
        """
        {
          "tag_name": "$tag",
          "draft": false,
          "prerelease": $prerelease,
          "published_at": "$publishedAt",
          "html_url": "$htmlUrl",
          "body": "VexLife release\n\nsource-sha: $sourceSha\n",
          "assets": [
            {"name": "$assetName"}
          ]
        }
        """
            .trimIndent()

    @Test
    fun previewAndStableWireBecomeTypedPublishedReleaseTruth() {
        val previewSha =
            "a".repeat(
                40,
            )
        val stableSha =
            "b".repeat(
                40,
            )
        val provider =
            VexLifeGitHubReleaseProvider(
                VexLifeGitHubReleaseProvider.Transport {
                    VexLifeGitHubReleaseProvider.Response(
                        status = 200,
                        body =
                            """
                            [
                              ${release("private-service-image-$previewSha", true, previewSha, "2026-11-17T08:00:00Z")},
                              ${release("v0.5.0", false, stableSha, "2026-11-18T08:00:00Z")}
                            ]
                            """
                                .trimIndent(),
                    )
                },
            )

        val current =
            assertIs<VexLifePublishedReleaseObservation.State.Current>(
                provider.observe(
                    previous =
                        VexLifePublishedReleaseObservation.State.Unobserved,
                    observedAtEpochMillis = 300,
                ),
            )

        assertEquals(
            2,
            current.snapshot.releases.size,
        )
        assertIs<VexLifeReleaseIdentity.Value.Stable>(
            current.snapshot.releases[
                0
            ].identity,
        )
        assertIs<VexLifeReleaseIdentity.Value.Preview>(
            current.snapshot.releases[
                1
            ].identity,
        )
    }

    @Test
    fun actualPublishedStableReleasesAreBothRecognized() {
        val body = checkNotNull(javaClass.getResource("/release/published-stable-1.0.2-1.0.3.json"))
            .readText()
        val snapshot = VexLifeGitHubReleaseProvider().snapshot(body, 300)
        assertEquals(listOf("1.0.3", "1.0.2"), snapshot.releases.map {
            VexLifeReleaseIdentity.identifier(it.identity)
        })
        assertEquals(
            "https://vexgpt.github.io/VexLife-Prod/?release=v1.0.3#download",
            snapshot.releases.first().page.value,
        )
    }

    @Test
    fun versionedPreviewMatchesExactTagAndWrongCoordinatesAreNotAdmitted() {
        val sha = "a".repeat(40)
        val body = """
            [
              ${release("private-service-image-$sha", true, sha, "2026-11-17T08:00:00Z", assetName = "VexLife-Preview-aaaaaaa-macOS-AppleSilicon.dmg")},
              ${release("v1.2.3", false, sha, "2026-11-18T08:00:00Z", assetName = "VexLife-1.2.4-macOS-AppleSilicon.dmg")},
              ${release("v1.2.4", false, sha, "2026-11-18T08:00:00Z", assetName = "VexLife-Candidate-aaaaaaa-macOS-AppleSilicon.dmg")},
              ${release("v1.2.5", false, sha, "2026-11-18T08:00:00Z", assetName = "VexLife-1.2.5-macOS-Intel.dmg")}
            ]
        """.trimIndent()
        val published = VexLifeGitHubReleaseProvider().snapshot(body, 300).releases.single()
        assertIs<VexLifeReleaseIdentity.Value.Preview>(published.identity)
        assertEquals("https://vexgpt.github.io/VexLife-Prod/?release=private-service-image-$sha#download", published.page.value)
    }

    @Test
    fun recognizedReleaseCannotNavigateToAnotherTag() {
        val sha = "a".repeat(40)
        val body = "[" + release("v1.2.3", false, sha, "2026-11-18T08:00:00Z",
            htmlUrl = "https://github.com/VexGPT/VexLife-Prod/releases/tag/v9.9.9",
            assetName = "VexLife-1.2.3-macOS-AppleSilicon.dmg") + "]"
        val provider = VexLifeGitHubReleaseProvider { VexLifeGitHubReleaseProvider.Response(200, body) }
        assertIs<VexLifePublishedReleaseObservation.State.Unavailable>(
            provider.observe(VexLifePublishedReleaseObservation.State.Unobserved, 300)
        )
    }

    @Test
    fun currentProducerContractAndObserverAgreeWithoutSharingImplementationConstants() {
        val contract = kotlinx.serialization.json.Json.parseToJsonElement(
            java.nio.file.Files.readString(java.nio.file.Path.of("packaging/macos-app/release-contract.json"))
        ) as kotlinx.serialization.json.JsonObject
        fun pattern(key: String) = (contract.getValue(key) as kotlinx.serialization.json.JsonPrimitive).content
        val sha = "a".repeat(40)
        val stable = pattern("stableDiskImageNamePattern").replace("{version}", "2.10.11")
        val preview = pattern("previewDiskImageNamePattern").replace("{sourceShort}", sha.take(7))
        val body = """
            [
              ${release("v2.10.11", false, sha, "2026-11-18T08:00:00Z", assetName = stable)},
              ${release("private-service-image-$sha", true, sha, "2026-11-17T08:00:00Z", assetName = preview)}
            ]
        """.trimIndent()
        val snapshot = VexLifeGitHubReleaseProvider().snapshot(body, 300)
        assertEquals(2, snapshot.releases.size)
        assertEquals(setOf("2.10.11", "aaaaaaa"), snapshot.releases.map {
            VexLifeReleaseIdentity.identifier(it.identity)
        }.toSet())
    }

    @Test
    fun pageBoundaryDoesNotDiscardOlderInstalledStable() {
        val oldWire = checkNotNull(javaClass.getResource("/release/published-stable-1.0.2-1.0.3.json")).readText()
        val unrelated = (1..100).joinToString(",", "[", "]") { """{"tag_name":"other-$it","draft":false}""" }
        val requests = mutableListOf<Int>()
        val complete = VexLifeGitHubReleaseProvider.collectPages { page ->
            requests.add(page)
            VexLifeGitHubReleaseProvider.Response(200, if (page == 1) unrelated else oldWire)
        }
        assertEquals(listOf(1, 2), requests)
        assertEquals(2, VexLifeGitHubReleaseProvider().snapshot(complete.body, 300).releases.size)
        val failed = VexLifeGitHubReleaseProvider.collectPages { page ->
            if (page == 1) VexLifeGitHubReleaseProvider.Response(200, unrelated)
            else VexLifeGitHubReleaseProvider.Response(503, "")
        }
        assertEquals(503, failed.status)
    }

    @Test
    fun unrelatedOrNonMacReleaseDoesNotBecomeMacUpdateTruth() {
        val source =
            "a".repeat(
                40,
            )
        val body =
            """
            [
              ${release("other-tag", false, source, "2026-11-17T08:00:00Z")},
              ${release("v0.5.0", false, source, "2026-11-17T09:00:00Z", assetName = "VexLife-Windows-x64.zip")}
            ]
            """
                .trimIndent()

        val snapshot =
            VexLifeGitHubReleaseProvider(
                VexLifeGitHubReleaseProvider.Transport {
                    VexLifeGitHubReleaseProvider.Response(
                        200,
                        body,
                    )
                },
            )
                .snapshot(
                    body = body,
                    observedAtEpochMillis = 300,
                )

        assertEquals(
            emptyList(),
            snapshot.releases,
        )
    }

    @Test
    fun contradictoryPreviewSourceFailsClosedAsUnavailable() {
        val tagSource =
            "a".repeat(
                40,
            )
        val bodySource =
            "b".repeat(
                40,
            )
        val provider =
            VexLifeGitHubReleaseProvider(
                VexLifeGitHubReleaseProvider.Transport {
                    VexLifeGitHubReleaseProvider.Response(
                        status = 200,
                        body =
                            """
                            [
                              ${release("private-service-image-$tagSource", true, bodySource, "2026-11-17T08:00:00Z")}
                            ]
                            """
                                .trimIndent(),
                    )
                },
            )

        assertIs<VexLifePublishedReleaseObservation.State.Unavailable>(
            provider.observe(
                previous =
                    VexLifePublishedReleaseObservation.State.Unobserved,
                observedAtEpochMillis = 300,
            ),
        )
    }

    @Test
    fun transportFailureRetainsPriorSuccessfulSnapshot() {
        val source =
            "a".repeat(
                40,
            )
        val prior =
            VexLifePublishedReleaseObservation.Snapshot(
                releases =
                    listOf(
                        VexLifeReleaseIdentity.Published(
                            identity =
                                VexLifeReleaseIdentity.Value.Preview(
                                    VexLifeReleaseIdentity.SourceSha(
                                        source,
                                    ),
                                ),
                            publishedAtEpochMillis = 100,
                            page =
                                VexLifeReleaseIdentity.HttpsPage(
                                    "https://github.com/VexGPT/VexLife-Prod/releases/tag/private-service-image-$source",
                                ),
                        ),
                    ),
                observedAtEpochMillis = 200,
            )
        val provider =
            VexLifeGitHubReleaseProvider(
                VexLifeGitHubReleaseProvider.Transport {
                    error(
                        "offline",
                    )
                },
            )

        val unavailable =
            assertIs<VexLifePublishedReleaseObservation.State.Unavailable>(
                provider.observe(
                    previous =
                        VexLifePublishedReleaseObservation.State.Current(
                            prior,
                        ),
                    observedAtEpochMillis = 300,
                ),
            )

        assertTrue(
            unavailable.priorSnapshot ===
                prior,
        )
    }
}

// [VXG RealForever]
