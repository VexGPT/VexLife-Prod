package vexlife.dream

import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import vexlife.contract.VexContractJson
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath

/**
 * DS0 filesystem realization for one immutable Dream revisit result and one optional Dream Seed.
 *
 * This owner writes only below its own `dream-revisit/` habitat. It does not read or mutate Memory,
 * Score, semantic authority, Lesson, Rhythm, model, or training state.
 */
object VexLifeDreamRevisitMaterializer {
    data class Materialization(
        val dreamRevisitResultSha256: String,
        val dreamSeedSha256: String?,
    )

    fun commit(
        productHome: Path,
        value: VexLifeDreamRevisitContract.DreamRevisitResult,
    ): Materialization {
        val result =
            VexLifeDreamRevisitContract.validateResult(value)
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "Dream revisit Vex Home",
            )
        val root =
            root(
                home = home,
                companionLineageRef = result.companionLineageRef,
                threadRef = result.threadRef,
            )

        val resultText = VexContractJson.canonicalEncode(result)
        val resultSha256 = sha256(resultText)
        writeAddressed(
            home = home,
            path = root.resolve("results/$resultSha256.json"),
            canonicalText = resultText,
        )

        val seedSha256 =
            result.seedProposal?.let { proposal ->
                val seed =
                    VexLifeDreamRevisitContract.DreamSeed(
                        homeRef = result.homeRef,
                        deviceRef = result.deviceRef,
                        companionLineageRef = result.companionLineageRef,
                        threadRef = result.threadRef,
                        sourceDreamRevisitResultSha256 = resultSha256,
                        sourceRefs = proposal.sourceRefs,
                        summary = proposal.summary,
                        recognitionAnchors = proposal.recognitionAnchors,
                        openQuestions = proposal.openQuestions,
                        selfAttributedVantage = proposal.selfAttributedVantage,
                        formedAt = result.formedAt,
                    )
                VexLifeDreamRevisitContract.validateSeedAgainstResult(
                    seed = seed,
                    result = result,
                    resultSha256 = resultSha256,
                )
                val seedText = VexContractJson.canonicalEncode(seed)
                val seedHash = sha256(seedText)
                writeAddressed(
                    home = home,
                    path = root.resolve("seeds/$seedHash.json"),
                    canonicalText = seedText,
                )
                seedHash
            }

        return Materialization(
            dreamRevisitResultSha256 = resultSha256,
            dreamSeedSha256 = seedSha256,
        )
    }

    fun readResult(
        productHome: Path,
        companionLineageRef: String,
        threadRef: String,
        expectedSha256: String,
    ): VexLifeDreamRevisitContract.DreamRevisitResult? {
        requireSha256(expectedSha256, "Dream revisit result SHA-256")
        val home = VexOwnedPath.requireRoot(productHome, "Dream revisit Vex Home")
        val value =
            VexDurableContractFile.read<VexLifeDreamRevisitContract.DreamRevisitResult>(
                ownedRoot = home,
                path =
                    root(home, companionLineageRef, threadRef)
                        .resolve("results/$expectedSha256.json"),
            )
                ?: return null
        VexLifeDreamRevisitContract.validateResult(value)
        require(sha256(VexContractJson.canonicalEncode(value)) == expectedSha256) {
            "Dream revisit result content does not match its addressed SHA-256"
        }
        return value
    }

    fun readSeed(
        productHome: Path,
        companionLineageRef: String,
        threadRef: String,
        expectedSha256: String,
    ): VexLifeDreamRevisitContract.DreamSeed? {
        requireSha256(expectedSha256, "Dream Seed SHA-256")
        val home = VexOwnedPath.requireRoot(productHome, "Dream revisit Vex Home")
        val value =
            VexDurableContractFile.read<VexLifeDreamRevisitContract.DreamSeed>(
                ownedRoot = home,
                path =
                    root(home, companionLineageRef, threadRef)
                        .resolve("seeds/$expectedSha256.json"),
            )
                ?: return null
        VexLifeDreamRevisitContract.validateSeed(value)
        require(sha256(VexContractJson.canonicalEncode(value)) == expectedSha256) {
            "Dream Seed content does not match its addressed SHA-256"
        }
        val result =
            requireNotNull(
                readResult(
                    productHome = home,
                    companionLineageRef = value.companionLineageRef,
                    threadRef = value.threadRef,
                    expectedSha256 = value.sourceDreamRevisitResultSha256,
                ),
            ) {
                "Dream Seed source Dream revisit result is missing"
            }
        VexLifeDreamRevisitContract.validateSeedAgainstResult(
            seed = value,
            result = result,
            resultSha256 = value.sourceDreamRevisitResultSha256,
        )
        return value
    }

    private fun writeAddressed(
        home: Path,
        path: Path,
        canonicalText: String,
    ) {
        VexOwnedPath.ensureParent(home, path)
        val exactText = canonicalText + "\n"
        try {
            Files.writeString(
                path,
                exactText,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
            )
            VexDurableContractFile.secureFile(path)
        } catch (_: FileAlreadyExistsException) {
            val existing =
                requireNotNull(
                    VexDurableContractFile.readText(
                        ownedRoot = home,
                        path = path,
                    ),
                ) {
                    "addressed Dream revisit materialization disappeared during exact retry"
                }
            require(existing == exactText) {
                "addressed Dream revisit materialization differs from exact retry"
            }
        }
    }

    private fun root(
        home: Path,
        companionLineageRef: String,
        threadRef: String,
    ): Path {
        requirePathRef(companionLineageRef, "companionLineageRef")
        requirePathRef(threadRef, "threadRef")
        return VexOwnedPath.resolveInside(
            home,
            "dream-revisit/$companionLineageRef/$threadRef",
        )
    }

    private fun requirePathRef(value: String, label: String) {
        require(
            value.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*")),
        ) {
            "$label must be one portable non-traversing ref"
        }
    }

    private fun requireSha256(value: String, label: String) {
        require(value.matches(Regex("[0-9a-f]{64}"))) {
            "$label must be one lowercase SHA-256"
        }
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

// [VXG RealForever]
