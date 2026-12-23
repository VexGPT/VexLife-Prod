package vexlife.release

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Read-only provider for intentionally published Mac VexLife releases.
 *
 * The fixed request carries no Home, device, person, Conversation, model or analytics identity.
 * GitHub's wire representation is converted into Product-owned release identity here and nowhere
 * else.
 */
class VexLifeGitHubReleaseProvider(
    private val transport: Transport =
        JavaTransport(),
) {
    data class Response(
        val status: Int,
        val body: String,
    )

    fun interface Transport {
        fun get(): Response
    }

    fun observe(
        previous: VexLifePublishedReleaseObservation.State,
        observedAtEpochMillis: Long =
            System.currentTimeMillis(),
    ): VexLifePublishedReleaseObservation.State {
        require(
            observedAtEpochMillis >=
                0,
        ) {
            "published-release observation time must be non-negative"
        }

        val priorSnapshot =
            when (previous) {
                is VexLifePublishedReleaseObservation.State.Current ->
                    previous.snapshot

                is VexLifePublishedReleaseObservation.State.Unavailable ->
                    previous.priorSnapshot

                VexLifePublishedReleaseObservation.State.Unobserved ->
                    null
            }

        return try {
            val response =
                transport.get()
            require(
                response.status ==
                    200,
            ) {
                "GitHub Releases observation returned HTTP ${response.status}"
            }
            require(
                response.body
                    .toByteArray(
                        StandardCharsets.UTF_8,
                    )
                    .size <=
                    MaximumResponseBytes,
            ) {
                "GitHub Releases observation exceeded the bounded response size"
            }

            VexLifePublishedReleaseObservation.State.Current(
                snapshot(
                    body = response.body,
                    observedAtEpochMillis = observedAtEpochMillis,
                ),
            )
        } catch (
            error: Exception,
        ) {
            if (
                error is
                    InterruptedException
            ) {
                Thread
                    .currentThread()
                    .interrupt()
            }
            VexLifePublishedReleaseObservation.State.Unavailable(
                attemptedAtEpochMillis = observedAtEpochMillis,
                priorSnapshot = priorSnapshot,
            )
        }
    }

    internal fun snapshot(
        body: String,
        observedAtEpochMillis: Long,
    ): VexLifePublishedReleaseObservation.Snapshot {
        val root =
            Json
                .parseToJsonElement(
                    body,
                ) as?
                JsonArray
                ?: error(
                    "GitHub Releases response must be one JSON array",
                )

        val releases =
            root
                .mapNotNull(
                    ::publishedReleaseOrNull,
                )
                .sortedByDescending(
                    VexLifeReleaseIdentity.Published::publishedAtEpochMillis,
                )

        return VexLifePublishedReleaseObservation.Snapshot(
            releases = releases,
            observedAtEpochMillis = observedAtEpochMillis,
        )
    }

    private fun publishedReleaseOrNull(
        element: JsonElement,
    ): VexLifeReleaseIdentity.Published? {
        val release =
            element as?
                JsonObject
                ?: error(
                    "GitHub Releases response contains a non-object release",
                )

        if (
            release.requiredBoolean(
                "draft",
            )
        ) {
            return null
        }

        val tag =
            release.requiredString(
                "tag_name",
            )
        val stable =
            StableTag.matchEntire(
                tag,
            )
        val preview =
            PreviewTag.matchEntire(
                tag,
            )
        if (
            stable ==
                null &&
            preview ==
                null
        ) {
            return null
        }

        val prerelease =
            release.requiredBoolean(
                "prerelease",
            )
        if (
            stable !=
                null &&
            prerelease
        ) {
            return null
        }
        require(
            preview ==
                null ||
                prerelease,
        ) {
            "published VexLife Preview tag is not marked prerelease"
        }

        val assets =
            release.requiredArray(
                "assets",
            )
        // The release tag owns identity. A DMG filename is only its platform manifestation.
        // Admit the historical alias or the exact channel-specific distribution, never another
        // version, candidate, architecture, or similarly named executable.
        val versionedAssetName = if (stable != null) {
            "VexLife-${tag.removePrefix("v")}-macOS-AppleSilicon.dmg"
        } else {
            "VexLife-Preview-${preview!!.groupValues[1].take(7)}-macOS-AppleSilicon.dmg"
        }
        val carriesMacApplication = assets.any { asset ->
            (asset as? JsonObject)?.requiredString("name") in
                setOf(MacDiskImageAssetName, versionedAssetName)
        }
        if (
            !carriesMacApplication
        ) {
            return null
        }

        val body =
            release.optionalString(
                "body",
            )
                .orEmpty()
        val sourceMatches =
            SourceShaLine
                .findAll(
                    body,
                )
                .map {
                    it.groupValues[
                        1
                    ]
                }
                .toList()
        require(
            sourceMatches.size ==
                1,
        ) {
            "published VexLife release must carry exactly one source-sha line"
        }
        val sourceSha =
            VexLifeReleaseIdentity.SourceSha(
                sourceMatches.single(),
            )

        val identity =
            when {
                stable !=
                    null ->
                    VexLifeReleaseIdentity.Value.Stable(
                        version =
                            VexLifeReleaseIdentity.SemanticVersion(
                                major =
                                    stable.groupValues[
                                        1
                                    ]
                                        .toInt(),
                                minor =
                                    stable.groupValues[
                                        2
                                    ]
                                        .toInt(),
                                patch =
                                    stable.groupValues[
                                        3
                                    ]
                                        .toInt(),
                            ),
                        sourceSha = sourceSha,
                    )

                preview !=
                    null -> {
                    val tagSource =
                        VexLifeReleaseIdentity.SourceSha(
                            preview.groupValues[
                                1
                            ],
                        )
                    require(
                        tagSource ==
                            sourceSha,
                    ) {
                        "published VexLife Preview tag/source-sha identity mismatch"
                    }
                    VexLifeReleaseIdentity.Value.Preview(
                        sourceSha = sourceSha,
                    )
                }

                else ->
                    error(
                        "recognized VexLife release tag lost its identity",
                    )
            }

        val publishedAt =
            Instant
                .parse(
                    release.requiredString(
                        "published_at",
                    ),
                )
                .toEpochMilli()

        // GitHub owns publication provenance, but the human View action stays on the Vex-owned
        // public download surface so it remains usable inside VexLife's nested Browser.
        validateCanonicalReleasePage(
            release.requiredString(
                "html_url",
            ),
            tag,
        )

        return VexLifeReleaseIdentity.Published(
            identity = identity,
            publishedAtEpochMillis = publishedAt,
            page =
                VexLifeReleaseIdentity.HttpsPage(
                    "https://vexgpt.github.io/VexLife-Prod/?release=$tag#download",
                ),
        )
    }

    private fun validateCanonicalReleasePage(
        value: String,
        tag: String,
    ) {
        val uri =
            URI(
                value,
            )
        require(
            uri.scheme ==
                "https" &&
                uri.host ==
                "github.com" &&
                uri.port ==
                -1 &&
                uri.userInfo ==
                null &&
                uri.query ==
                null &&
                uri.fragment ==
                null &&
                uri.rawPath == ReleasePagePathPrefix + tag,
        ) {
            "published VexLife release page escaped the canonical GitHub repository"
        }

    }

    private fun JsonObject.requiredString(
        name: String,
    ): String =
        (
            this[
                name
            ] as?
                JsonPrimitive
        )
            ?.contentOrNull
            ?.takeIf(
                String::isNotBlank,
            )
            ?: error(
                "GitHub Releases field '$name' is missing or invalid",
            )

    private fun JsonObject.optionalString(
        name: String,
    ): String? =
        (
            this[
                name
            ] as?
                JsonPrimitive
        )
            ?.contentOrNull

    private fun JsonObject.requiredBoolean(
        name: String,
    ): Boolean =
        (
            this[
                name
            ] as?
                JsonPrimitive
        )
            ?.booleanOrNull
            ?: error(
                "GitHub Releases field '$name' is missing or invalid",
            )

    private fun JsonObject.requiredArray(
        name: String,
    ): JsonArray =
        this[
            name
        ] as?
            JsonArray
            ?: error(
                "GitHub Releases field '$name' is missing or invalid",
            )

    private class JavaTransport :
        Transport {
        private val client =
            HttpClient
                .newBuilder()
                .connectTimeout(
                    Duration.ofSeconds(
                        3,
                    ),
                )
                .followRedirects(
                    HttpClient.Redirect.NEVER,
                )
                .build()

        override fun get(): Response = collectPages { page ->
            val request = HttpRequest.newBuilder(
                URI.create("${ReleasesUri}&page=$page")
            )
                .timeout(Duration.ofSeconds(4))
                .header("accept", "application/vnd.github+json")
                .header("user-agent", "VexLife-Prod-release-observer")
                .GET()
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            Response(response.statusCode(), response.body())
        }
    }

    companion object {
        internal val ReleasesUri: URI =
            URI.create(
                "https://api.github.com/repos/VexGPT/VexLife-Prod/releases?per_page=100",
            )

        internal const val MacDiskImageAssetName =
            "VexLife-macOS-AppleSilicon.dmg"

        private const val MaximumPageBytes = 2 * 1024 * 1024
        private const val MaximumResponseBytes = 8 * 1024 * 1024
        private const val PageSize = 100
        private const val MaximumPages = 10

        /** Fixed repository, numeric page coordinates only. Do not follow provider-supplied links.
         * A partial catalog is not current truth; if a bound/fetch fails retain the prior observation.
         */
        internal fun collectPages(fetchPage: (Int) -> Response): Response {
            val releases = mutableListOf<JsonElement>()
            var bytes = 0L
            for (page in 1..MaximumPages) {
                val response = fetchPage(page)
                if (response.status != 200) return response
                val pageBytes = response.body.toByteArray(StandardCharsets.UTF_8).size
                require(pageBytes <= MaximumPageBytes) { "GitHub release page exceeded byte bound" }
                bytes += pageBytes
                require(bytes <= MaximumResponseBytes) { "GitHub release catalog exceeded byte bound" }
                val items = Json.parseToJsonElement(response.body) as? JsonArray
                    ?: error("GitHub release page must be an array")
                require(items.size <= PageSize) { "GitHub release page exceeded count bound" }
                releases.addAll(items)
                if (items.size < PageSize) return Response(200, JsonArray(releases).toString())
            }
            error("GitHub release catalog exceeded page bound")
        }

        private const val ReleasePagePathPrefix =
            "/VexGPT/VexLife-Prod/releases/tag/"

        private val StableTag =
            Regex(
                "^v([0-9]+)\\.([0-9]+)\\.([0-9]+)$",
            )

        private val PreviewTag =
            Regex(
                "^private-service-image-([0-9a-f]{40})$",
            )

        private val SourceShaLine =
            Regex(
                "(?m)^source-sha:\\s*([0-9a-f]{40})\\s*$",
            )
    }
}

// [VXG RealForever]
