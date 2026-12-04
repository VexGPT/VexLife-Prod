package vexlife.harness

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationAttemptIndex
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.local.VexLifeProdLocalSetup
import vexlife.memory.VexLifeMemoryContextFixture
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeState
import vexlife.service.VexLifeProdLocalService
import vexlife.service.VexLifeProdServiceContract

/**
 * L6 host-pressure adapter for one very deep canonical Conversation.
 *
 * Test scope is deliberate: this adapter never ships in Product and owns no Conversation, Memory,
 * navigation, prompt or presentation meaning. It forms a scratch canonical Home, drives the real
 * Product loopback service with deterministic streaming, then lets a real Chromium engine exercise
 * the generated VexWeb surface. The Product sources under pressure remain the ordinary owners.
 */
object ConversationLongThreadPressure {
    const val ResultSchema = "vexlife.conversation-long-thread-pressure-result/v1"
    const val BrowserSchema = "vexlife.conversation-long-thread-pressure-browser/v1"
    private const val ThreadA = DirectConversationIdentity.ThreadRef
    private const val ThreadB = "thread.vexlife.l6.browser.b"
    private const val TurnsA = 2048
    private const val TurnsB = 128

    data class Config(
        val resultRoot: Path,
        val browserProbe: Path,
        val chrome: Path,
        val node: Path,
        val sourceSha: String,
        val sourceTree: String,
        val sourceClean: Boolean,
    )

    fun run(config: Config): Int {
        require(config.sourceSha.matches(Regex("[0-9a-f]{40}"))) {
            "--source-sha must be one exact Git commit"
        }
        require(config.sourceTree.matches(Regex("[0-9a-f]{40}"))) {
            "--source-tree must be one exact Git tree"
        }
        require(config.sourceClean) { "L6 pressure requires one clean exact source checkout" }
        require(Files.isRegularFile(config.browserProbe)) { "L6 browser probe is missing" }
        require(Files.isExecutable(config.chrome)) { "qualified Chrome executable is missing" }
        require(Files.isExecutable(config.node)) { "qualified Node executable is missing" }
        Files.createDirectories(config.resultRoot)

        val parent =
            Files.createTempDirectory(config.resultRoot.parent, "vexlife-long-thread-pressure-")
                .toAbsolutePath()
        val home = parent.resolve("VexLife-Prod")

        var stage = "HOME_FORM"
        var failure: Throwable? = null
        var seedAMillis = -1L
        var seedBMillis = -1L
        var firstStartupMillis = -1L
        var restartStartupMillis = -1L
        var homeBytes = -1L
        var homeFiles = -1L

        try {
            progress("HOME_FORM_START")
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "long-thread-pressure",
                lineageSuffix = "long-thread-pressure",
            )
            progress("HOME_FORM_DONE")

            stage = "SEED_A"
            progress("SEED_A_START", "turns=$TurnsA")
            seedAMillis =
                elapsedMillis {
                    seedConversation(
                        productHome = home,
                        threadRef = ThreadA,
                        label = "A",
                        turns = TurnsA,
                        start = Instant.parse("2026-10-01T00:00:00Z"),
                    )
                }
            progress("SEED_A_DONE", "millis=$seedAMillis")

            stage = "SEED_B"
            progress("SEED_B_START", "turns=$TurnsB")
            seedBMillis =
                elapsedMillis {
                    seedConversation(
                        productHome = home,
                        threadRef = ThreadB,
                        label = "B",
                        turns = TurnsB,
                        start = Instant.parse("2026-10-20T00:00:00Z"),
                    )
                }
            progress("SEED_B_DONE", "millis=$seedBMillis")

            val footprint =
                Files.walk(home).use { stream ->
                    val files = stream.filter { Files.isRegularFile(it) }.toList()
                    files.size.toLong() to files.sumOf { Files.size(it) }
                }
            homeFiles = footprint.first
            homeBytes = footprint.second

            stage = "FULL_SERVICE"
            val fullStart = System.nanoTime()
            progress("SERVICE_FULL_START")
            startService(
                    home = home,
                    attemptIndex = DirectConversationAttemptIndex(threadRef = ThreadA),
                    clock = AtomicLong(0),
                    sourceSha = config.sourceSha,
                )
                .use { service ->
                    firstStartupMillis = nanosToMillis(System.nanoTime() - fullStart)
                    progress("SERVICE_FULL_READY", "millis=$firstStartupMillis")
                    stage = "BROWSER_FULL"
                    runBrowserProbe(
                        config = config,
                        origin = service.origin,
                        result = config.resultRoot.resolve("browser-full.json"),
                        profileRoot = parent.resolve("chrome-profile-full"),
                        mode = "full",
                    )
                }

            stage = "RESTART_SERVICE"
            val restartStart = System.nanoTime()
            progress("SERVICE_RESTART_START")
            startService(
                    home = home,
                    attemptIndex = DirectConversationAttemptIndex(threadRef = ThreadA),
                    clock = AtomicLong(10_000),
                    sourceSha = config.sourceSha,
                )
                .use { service ->
                    restartStartupMillis = nanosToMillis(System.nanoTime() - restartStart)
                    progress("SERVICE_RESTART_READY", "millis=$restartStartupMillis")
                    stage = "BROWSER_RESTART"
                    runBrowserProbe(
                        config = config,
                        origin = service.origin,
                        result = config.resultRoot.resolve("browser-restart.json"),
                        profileRoot = parent.resolve("chrome-profile-restart"),
                        mode = "restart",
                    )
                }
            stage = "COMPLETE"
        } catch (error: Throwable) {
            failure = error
            System.err.println(
                "L6_FAILURE stage=$stage type=${error.javaClass.simpleName} " +
                    "message=${error.message}",
            )
        } finally {
            val deleted = parent.toFile().deleteRecursively() && !Files.exists(parent)
            writeResult(
                config = config,
                stage = stage,
                failure = failure,
                seedAMillis = seedAMillis,
                seedBMillis = seedBMillis,
                firstStartupMillis = firstStartupMillis,
                restartStartupMillis = restartStartupMillis,
                homeFiles = homeFiles,
                homeBytes = homeBytes,
                scratchDeleted = deleted,
            )
        }

        return if (failure == null) 0 else 2
    }

    private fun seedConversation(
        productHome: Path,
        threadRef: String,
        label: String,
        turns: Int,
        start: Instant,
    ) {
        val refLabel = label.lowercase()
        require(refLabel.matches(Regex("[a-z0-9](?:[a-z0-9._-]{0,126}[a-z0-9])?"))) {
            "pressure canonical ref label must remain one lowercase portable ref fragment"
        }
        val index = DirectConversationAttemptIndex(threadRef = threadRef)
        val store =
            DirectConversationStore(
                productHome = productHome,
                attemptIndex = index,
                threadRef = threadRef,
            )
        index.rebuild(store.current())
        store.withWriterLease(instanceRef = "instance.vexlife-prod.long-thread.seed.$refLabel") {
            materializeAddress(start)
            repeat(turns) { zeroIndex ->
                val number = zeroIndex + 1
                if (number == 1 || number % 256 == 0 || number == turns) {
                    progress("SEED_${label}_TURN", "completed=$number total=$turns")
                }
                val formed = start.plusSeconds(number.toLong() * 4)
                val suffix = number.toString().padStart(6, '0')
                val request =
                    beginRequest(
                        turnRef = "turn.vexlife.long-thread.$refLabel.$suffix",
                        requestMessageRef = "message.vexlife.long-thread.$refLabel.human.$suffix",
                        content =
                            "L6-$label human turn $suffix :: " +
                                "history-$label-$suffix ".repeat(16),
                        formedAt = formed,
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.vexlife.long-thread.$refLabel.vex.$suffix",
                        content =
                            "L6-$label vex turn $suffix :: " +
                                "response-$label-$suffix ".repeat(16),
                        model = "default_model",
                        endpointOrigin = "http://127.0.0.1:11435",
                        runtimeObservationRef =
                            "observation.vexlife.long-thread.$refLabel.$suffix",
                        invocationEvidenceRef =
                            "invocation.vexlife.long-thread.$refLabel.$suffix",
                        formedAt = formed.plusSeconds(1),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = request,
                        response = response,
                        formedAt = formed.plusSeconds(2),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = context.sha256,
                    formedAt = formed.plusSeconds(3),
                )
            }
        }

        val snapshot = store.current()
        check(snapshot.events.size == turns * 2) { "seeded event count mismatch for $label" }
        check(snapshot.events.last().sequence == (turns * 2 - 1).toLong()) {
            "seeded last sequence mismatch for $label"
        }
    }

    private fun startService(
        home: Path,
        attemptIndex: DirectConversationAttemptIndex,
        clock: AtomicLong,
        sourceSha: String,
    ): VexLifeProdLocalService =
        VexLifeProdLocalService.startForTest(
            sourceSha = sourceSha,
            setup = setup(home),
            turnExecutor =
                VexLifeProdLocalService.TurnExecutor { setup, intent ->
                    val recovered =
                        DirectCompanionTurn.performWithHooks(
                            setup = setup,
                            intent = intent,
                            hooks =
                                DirectCompanionTurn.Hooks(
                                    transport =
                                        DirectCompanionConnection.Transport {
                                            error(
                                                "long-thread exact reconciliation must recover durable completed truth without another provider call",
                                            )
                                        },
                                    now = {
                                        Instant.parse("2026-11-30T20:00:00Z")
                                            .plusMillis(clock.incrementAndGet())
                                    },
                                ),
                        )
                    check(recovered.recoveredCompletedTurn) {
                        "long-thread non-streaming path is reserved for exact completed-Send reconciliation"
                    }
                    check(
                        !recovered.modelCallPerformed &&
                            !recovered.actualHttpCallPerformedNow,
                    ) {
                        "long-thread exact reconciliation performed another model/provider effect"
                    }
                    recovered
                },
            streamingTurnExecutor = streamingExecutor(clock),
            currentStateObserver = { currentState(home) },
            memoryReader = { VexLifeMemoryContextFixture.current() },
            conversationAttemptIndex = attemptIndex,
        )

    private fun streamingExecutor(
        clock: AtomicLong,
    ): VexLifeProdLocalService.StreamingTurnExecutor =
        VexLifeProdLocalService.StreamingTurnExecutor { setup, intent, observer, cancellation ->
            val second = intent.content.contains("second send", ignoreCase = true)
            val transport =
                object : DirectCompanionConnection.StreamingTransport {
                    override fun post(
                        call: DirectCompanionConnection.HttpCall,
                    ): DirectCompanionConnection.HttpResult =
                        error("long-thread pressure must use provider streaming")

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        val reasoningChunks =
                            if (second) {
                                listOf("Second pass reasoning remains live.")
                            } else {
                                (1..24).map { index ->
                                    "L6 reasoning chunk ${index.toString().padStart(2, '0')} " +
                                        "keeps the live thought mounted. "
                                }
                            }
                        val contentChunks =
                            if (second) {
                                listOf(
                                    "L6 second answer confirms continued Send after Jump Latest.",
                                )
                            } else {
                                listOf(
                                    "L6 final answer begins while the person is reading older " +
                                        "history. ",
                                    "The completed response must not pull that person back to " +
                                        "the tail.",
                                )
                            }

                        reasoningChunks.forEach { chunk ->
                            cancellation.checkpoint()
                            val encoded = JsonPrimitive(chunk).toString()
                            onLine(
                                "data: {\"model\":\"default_model\",\"choices\":[{" +
                                    "\"delta\":{\"role\":\"assistant\"," +
                                    "\"reasoning\":$encoded}}]}",
                            )
                            onLine("")
                            Thread.sleep(if (second) 40 else 75)
                        }

                        contentChunks.forEachIndexed { index, chunk ->
                            cancellation.checkpoint()
                            val encoded = JsonPrimitive(chunk).toString()
                            val finish =
                                if (index == contentChunks.lastIndex) {
                                    "\"finish_reason\":\"stop\","
                                } else {
                                    ""
                                }
                            onLine(
                                "data: {\"model\":\"default_model\",\"choices\":[{" +
                                    "$finish\"delta\":{\"role\":\"assistant\"," +
                                    "\"content\":$encoded}}]}",
                            )
                            onLine("")
                            Thread.sleep(if (second) 40 else 125)
                        }
                        onLine("data: [DONE]")
                        return DirectCompanionConnection.StreamingHttpResult(
                            status = 200,
                            responseBodySha256 = if (second) "b".repeat(64) else "a".repeat(64),
                        )
                    }
                }

            DirectCompanionTurn.performWithHooks(
                setup = setup,
                intent = intent,
                hooks =
                    DirectCompanionTurn.Hooks(
                        transport = transport,
                        progressObserver = observer,
                        cancellation = cancellation,
                        now = {
                            Instant.parse("2026-11-30T20:00:00Z")
                                .plusMillis(clock.incrementAndGet())
                        },
                    ),
            )
        }

    private fun setup(root: Path): VexLifeProdLocalSetup.Result {
        val runtime =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.long-thread-pressure",
                runtimeState = HereticRuntimeState.Qualified,
                modelRef = HereticProductIdentity.ModelRef,
                modelProfileRef = HereticProductIdentity.ModelProfileRef,
                artifactRef = HereticProductIdentity.ArtifactSetRef,
                artifactContentSetSha256 = HereticProductIdentity.ArtifactContentSetSha256,
                runtimeAdapterRef = HereticProductIdentity.RuntimeAdapterRef,
                runtimeClass = HereticProductIdentity.RuntimeClass,
                endpoint = HereticProductIdentity.Endpoint,
                requestModel = HereticProductIdentity.RequestModel,
                qualification = HereticRuntimeQualification.qualified(),
            )

        return VexLifeProdLocalSetup.Result(
            state = "LOCAL_HERETIC_FOUNDATION_READY",
            productHome = root.toString(),
            homeDisposition = "LONG_THREAD_PRESSURE_CURRENT",
            modelSelectionDisposition = "LONG_THREAD_PRESSURE_BOUND",
            managedPythonDisposition = "LONG_THREAD_PRESSURE_REUSED",
            artifactDisposition = "LONG_THREAD_PRESSURE_REUSED",
            environmentDisposition = "LONG_THREAD_PRESSURE_REUSED",
            runtimeDisposition = "LONG_THREAD_PRESSURE_REUSED",
            modelBindingDisposition = "LONG_THREAD_PRESSURE_BOUND",
            modelConfigurationState = HereticModelConfiguration.State.BoundProductModel,
            qualifiedRuntimeEvidence = runtime,
            endpoint = runtime.endpoint,
            requestModel = runtime.requestModel,
        )
    }

    private fun currentState(root: Path): VexLifeProdServiceContract.CurrentStateProjection =
        VexLifeProdServiceContract.CurrentStateProjection(
            schemaVersion = VexLifeProdServiceContract.CurrentStateProjectionSchema,
            observedAt = "2026-11-30T20:00:00Z",
            homePath = root.toString(),
            homeDisposition = "LONG_THREAD_PRESSURE_CURRENT",
            homeRef = "vex-home.device.vexlife.long-thread-pressure",
            deviceRef = "device.vexlife.long-thread-pressure",
            companionLineageRef = "companion-lineage.vexlife.long-thread-pressure",
            platform = "darwin",
            architecture = "arm64",
            chipModel = "Apple M4 Pro",
            hostEligibilityState = "ELIGIBLE",
            hostEligibilityReason = null,
            totalMemoryBytes = 36L * 1024L * 1024L * 1024L,
            modelMinimumMemoryBytes = 12L * 1024L * 1024L * 1024L,
            freeStorageBytes = 100L * 1024L * 1024L * 1024L,
            modelSelectionState = "BOUND_HERETIC_PRODUCT_MODEL",
            activeModelRef = HereticProductIdentity.ModelRef,
            activeModelProfileRef = HereticProductIdentity.ModelProfileRef,
            runtimeState = "BOUND_PRODUCT_MODEL",
            runtimeCurrentness = "CONFIGURATION_ONLY_NOT_REOBSERVED",
            runtimeReceiptPath = HereticProductIdentity.StableRuntimeReceiptRelativePath,
            modelArtifactState = "COMPLETE_BY_SIZE_NOT_HASHED",
            modelArtifactTotalBytes = 15_153_242_506L,
            modelArtifactPresentBySizeBytes = 15_153_242_506L,
            modelArtifactMissingBytes = 0,
            modelArtifactInvalidSizeBytes = 0,
            effectsPerformed = false,
        )

    private fun runBrowserProbe(
        config: Config,
        origin: String,
        result: Path,
        profileRoot: Path,
        mode: String,
    ) {
        Files.deleteIfExists(result)
        val log = result.resolveSibling(result.fileName.toString().removeSuffix(".json") + ".log")
        progress("BROWSER_${mode.uppercase()}_START")
        val process =
            ProcessBuilder(
                    config.node.toString(),
                    config.browserProbe.toString(),
                    "--origin",
                    origin,
                    "--chrome",
                    config.chrome.toString(),
                    "--result",
                    result.toString(),
                    "--profile-root",
                    profileRoot.toString(),
                    "--thread-a",
                    ThreadA,
                    "--thread-b",
                    ThreadB,
                    "--expected-a-turns",
                    TurnsA.toString(),
                    "--expected-b-turns",
                    TurnsB.toString(),
                    "--mode",
                    mode,
                )
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start()
        val startedAt = System.nanoTime()
        val timeoutMinutes = 8L
        while (!process.waitFor(15, TimeUnit.SECONDS)) {
            val elapsedSeconds =
                TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt)
            progress("BROWSER_${mode.uppercase()}_RUNNING", "elapsedSeconds=$elapsedSeconds")
            if (elapsedSeconds >= TimeUnit.MINUTES.toSeconds(timeoutMinutes)) {
                process.destroy()
                if (!process.waitFor(5, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    process.waitFor(5, TimeUnit.SECONDS)
                }
                error("BROWSER_PROBE_TIMEOUT mode=$mode timeoutMinutes=$timeoutMinutes")
            }
        }
        val output =
            if (Files.exists(log)) Files.readString(log, StandardCharsets.UTF_8) else ""
        check(process.exitValue() == 0) {
            "browser probe failed ($mode):\n${output.takeLast(12_000)}"
        }
        check(Files.isRegularFile(result)) { "browser probe formed no result ($mode)" }
        val parsed = Json.parseToJsonElement(Files.readString(result)).jsonObject
        check(parsed["schemaVersion"]?.toString()?.trim('"') == BrowserSchema) {
            "browser probe result schema mismatch ($mode)"
        }
        check(parsed["disposition"]?.toString()?.trim('"') == "PASS") {
            "browser probe did not pass ($mode): ${Files.readString(result).take(4000)}"
        }
        progress("BROWSER_${mode.uppercase()}_DONE")
    }

    private fun writeResult(
        config: Config,
        stage: String,
        failure: Throwable?,
        seedAMillis: Long,
        seedBMillis: Long,
        firstStartupMillis: Long,
        restartStartupMillis: Long,
        homeFiles: Long,
        homeBytes: Long,
        scratchDeleted: Boolean,
    ) {
        val browserFull = readJsonOrNull(config.resultRoot.resolve("browser-full.json"))
        val browserRestart = readJsonOrNull(config.resultRoot.resolve("browser-restart.json"))
        val value =
            buildJsonObject {
                put("schemaVersion", ResultSchema)
                put("disposition", if (failure == null) "PASS" else "FAIL")
                put("stage", stage)
                put(
                    "source",
                    buildJsonObject {
                        put("repositoryRef", "VexGPT/VexLife-Prod")
                        put("head", config.sourceSha)
                        put("tree", config.sourceTree)
                        put("clean", config.sourceClean)
                    },
                )
                put(
                    "pressure",
                    buildJsonObject {
                        put("turnsA", TurnsA)
                        put("turnsB", TurnsB)
                        put("sourceWindowCompletedTurns", 32)
                        put("ordinaryMountedMessages", 128)
                        put("mountedShiftMessages", 64)
                    },
                )
                put(
                    "service",
                    buildJsonObject {
                        put("seedAMillis", seedAMillis)
                        put("seedBMillis", seedBMillis)
                        put("firstStartupMillis", firstStartupMillis)
                        put("restartStartupMillis", restartStartupMillis)
                        put("seededHomeFileCount", homeFiles)
                        put("seededHomeBytes", homeBytes)
                    },
                )
                put("browserFull", browserFull ?: JsonNull)
                put("browserRestart", browserRestart ?: JsonNull)
                put(
                    "scratch",
                    buildJsonObject {
                        put("syntheticOnly", true)
                        put("personHomeTouched", false)
                        put("deletedAfterRun", scratchDeleted)
                    },
                )
                if (failure != null) {
                    put(
                        "failure",
                        buildJsonObject {
                            put("type", failure.javaClass.name)
                            put("message", failure.message ?: "")
                        },
                    )
                }
            }
        val bytes = value.toString() + "\n"
        Files.writeString(config.resultRoot.resolve("result.json"), bytes, StandardCharsets.UTF_8)
        println("VEXLIFE_LONG_THREAD_PRESSURE_RESULT\t${value}")
    }

    private fun readJsonOrNull(path: Path): JsonObject? =
        if (Files.isRegularFile(path)) {
            Json.parseToJsonElement(Files.readString(path, StandardCharsets.UTF_8)).jsonObject
        } else {
            null
        }

    private fun progress(stage: String, detail: String = "") {
        val suffix = if (detail.isBlank()) "" else " $detail"
        println("L6_PROGRESS stage=$stage$suffix")
    }

    private fun elapsedMillis(block: () -> Unit): Long {
        val start = System.nanoTime()
        block()
        return nanosToMillis(System.nanoTime() - start)
    }

    private fun nanosToMillis(nanos: Long): Long = nanos / 1_000_000L

    fun parse(args: Array<String>): Config {
        val map = mutableMapOf<String, String>()
        var index = 0
        while (index < args.size) {
            val key = args[index]
            require(key.startsWith("--")) { "arguments are --key value: $key" }
            val value = args.getOrNull(index + 1)?.takeUnless { it.startsWith("--") }
            map[key.removePrefix("--")] = value ?: "true"
            index += if (value == null) 1 else 2
        }
        fun need(key: String) = requireNotNull(map[key]) { "--$key is required" }
        return Config(
            resultRoot = Path.of(need("result-root")).toAbsolutePath().normalize(),
            browserProbe = Path.of(need("browser-probe")).toAbsolutePath().normalize(),
            chrome = Path.of(need("chrome")).toAbsolutePath().normalize(),
            node = Path.of(need("node")).toAbsolutePath().normalize(),
            sourceSha = need("source-sha"),
            sourceTree = need("source-tree"),
            sourceClean = need("source-clean").toBooleanStrict(),
        )
    }
}

fun main(args: Array<String>) {
    kotlin.system.exitProcess(
        ConversationLongThreadPressure.run(
            ConversationLongThreadPressure.parse(args),
        ),
    )
}

// [VXG RealForever]