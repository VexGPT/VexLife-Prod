package vexlife.release

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import vexlife.release.VexLifeInstalledReleaseIdentity.Distribution
import vexlife.release.VexLifeReleaseIdentity.SemanticVersion
import vexlife.release.VexLifeReleaseIdentity.SourceSha

/**
 * Read-only observation of the canonical installed Mac application, not of a mounted DMG. A
 * same-source Preview -> Stable replacement need not restart the service: re-observe the bundle on
 * projection. This does not own App installation, launchd lifetime, or Home.
 */
internal object VexLifeMacInstalledRelease {
    private val canonicalBundle = Path.of("/Applications/VexLife.app")
    private val Version = Regex("([0-9]+)\\.([0-9]+)\\.([0-9]+)")
    private const val MaxPlistBytes = 256 * 1024L

    fun observe(servingSource: String): Distribution {
        if (!System.getProperty("os.name").startsWith("Mac")) return Distribution.LegacySourceOnly
        // The documented ordinary Mac route installs in /Applications. A legacy/bootstrap service
        // without that bundle retains the old unique-source resolution, not a guessed channel.
        if (Files.notExists(canonicalBundle, LinkOption.NOFOLLOW_LINKS)) {
            return Distribution.LegacySourceOnly
        }
        return runCatching {
                val plist = canonicalBundle.resolve("Contents/Info.plist")
                require(!Files.isSymbolicLink(canonicalBundle))
                require(Files.isRegularFile(plist, LinkOption.NOFOLLOW_LINKS))
                require(Files.size(plist) in 1..MaxPlistBytes)
                val process =
                    ProcessBuilder(
                            "/usr/bin/plutil",
                            "-convert",
                            "json",
                            "-o",
                            "-",
                            plist.toString(),
                        )
                        .redirectErrorStream(true)
                        .start()
                try {
                    // Read in a background task so an OS/provider hold cannot block Product
                    // indefinitely.
                    val read =
                        java.util.concurrent.CompletableFuture.supplyAsync {
                            process.inputStream.use { it.readNBytes(MaxPlistBytes.toInt() + 1) }
                        }
                    val bytes = read.get(2, TimeUnit.SECONDS)
                    require(
                        bytes.size <= MaxPlistBytes &&
                            process.waitFor(1, TimeUnit.SECONDS) &&
                            process.exitValue() == 0
                    )
                    project(
                        Json.parseToJsonElement(bytes.decodeToString()) as JsonObject,
                        SourceSha(servingSource),
                    )
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
            .getOrDefault(Distribution.Held)
    }

    internal fun project(plist: JsonObject, servingSource: SourceSha): Distribution {
        fun field(key: String) = (plist[key] as? JsonPrimitive)?.contentOrNull
        if (
            field("CFBundleIdentifier") != "com.vexlife.prod" ||
                field("VexLifeProdExpectedSourceSha") != servingSource.value
        )
            return Distribution.Held
        val channel = field("VexLifeProdDistributionChannel")
        val distribution = field("VexLifeProdDistributionIdentity")
        if (
            !plist.containsKey("VexLifeProdDistributionChannel") &&
                !plist.containsKey("VexLifeProdDistributionIdentity")
        )
            return Distribution.LegacySourceOnly
        return when (channel) {
            "preview" ->
                if (
                    distribution == "preview:${servingSource.value}" &&
                        field("CFBundleShortVersionString") == "0.0.0"
                ) {
                    Distribution.Published(VexLifeReleaseIdentity.Value.Preview(servingSource))
                } else Distribution.Held
            "stable" -> {
                val versionText = field("CFBundleShortVersionString") ?: return Distribution.Held
                val parts =
                    Version.matchEntire(versionText)?.groupValues?.drop(1)?.map {
                        it.toIntOrNull() ?: return Distribution.Held
                    } ?: return Distribution.Held
                val version = SemanticVersion(parts[0], parts[1], parts[2])
                if (
                    versionText != version.toString() ||
                        versionText == "0.0.0" ||
                        distribution != "stable:$versionText@${servingSource.value}"
                )
                    return Distribution.Held
                Distribution.Published(VexLifeReleaseIdentity.Value.Stable(version, servingSource))
            }
            // Candidates and malformed/mismatched coordinates must not masquerade as published.
            else -> Distribution.Held
        }
    }
}

// [VXG RealForever]
