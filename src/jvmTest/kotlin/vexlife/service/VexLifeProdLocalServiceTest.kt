package vexlife.service

import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.browser.VexLifeProdBrowserContract
import vexlife.companion.DirectCompanionCancellation
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.companion.DirectTurnContextStore
import vexlife.companion.VexLifePromptPreparation
import vexlife.contract.VexContractJson
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationContract
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationNavigationOwner
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationTitleFamily
import vexlife.conversation.VexLifeConversationRetirementFrontier
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.local.VexLifeProdLocalSetup
import vexlife.local.VexLifeProdRuntimeSession
import vexlife.localasr.VexLifeLocalAsrComposerOutput
import vexlife.localasr.VexLifeLocalAsrModelsFamily
import vexlife.localasr.VexLifeLocalAsrSelection
import vexlife.localasr.VexLifeLocalAsrSelectionStore
import vexlife.localasr.VexLifeLocalAsrSpokenLanguage
import vexlife.continuity.VexLifePrivateModeFamily
import vexlife.memory.VexLifeDailyMemoryDream
import vexlife.foundational.VexLifeFoundationalField
import vexlife.foundational.VexLifeFoundationalFieldFixture
import vexlife.memory.VexLifeMemoryContextFixture
import vexlife.memory.VexLifeMemoryFamily
import vexlife.memory.VexLifeMemoryContract
import vexlife.partner.VexLifePartnerAccountScope
import vexlife.partner.VexLifePartnerConnectionProjection
import vexlife.partner.VexLifePartnerConnectionSettings
import vexlife.partner.VexLifePartnerConnectionSettingsStore
import vexlife.partner.VexLifePartnerCredentialCustody
import vexlife.partner.VexLifePartnerHostEffect
import vexlife.partner.VexLifePartnerModelProfileCatalog
import vexlife.partner.VexLifePartnerSupportQualification
import vexlife.person.VexLifePersonSettings
import vexlife.release.VexLifeReleaseIdentity
import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.release.VexLifeReleaseUpdates
import vexlife.model.VexLifeInferenceCurrentState
import vexlife.model.VexLifeModelSourceProjection
import vexlife.model.heretic.HereticCompanionRepresentation
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeState

class VexLifeProdLocalServiceTest {
    private val json =
        Json {
            encodeDefaults = true
            explicitNulls = true
            ignoreUnknownKeys = false
            isLenient = false
        }

    private val client =
        HttpClient.newHttpClient()

    private class MutablePartnerHost :
        VexLifePartnerCredentialCustody.ProtectedHostStore {
        private val present =
            mutableSetOf<VexLifePartnerCredentialCustody.Coordinate>()

        override fun store(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
            secret: CharArray,
        ) {
            present +=
                coordinate
        }

        override fun contains(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
        ): Boolean =
            coordinate in
                present

        override fun delete(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
        ): Boolean {
            present -=
                coordinate
            return true
        }
    }

    private class ReadOnlyPartnerHost(
        private val present:
            Set<VexLifePartnerCredentialCustody.Coordinate> =
            emptySet(),
    ) : VexLifePartnerCredentialCustody.ProtectedHostStore {
        var containsCalls =
            0
            private set

        var storeCalls =
            0
            private set

        var deleteCalls =
            0
            private set

        override fun store(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
            secret: CharArray,
        ) {
            storeCalls +=
                1
            error(
                "read-only Models source projection must not store Partner credentials",
            )
        }

        override fun contains(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
        ): Boolean {
            containsCalls +=
                1
            return coordinate in
                present
        }

        override fun delete(
            coordinate: VexLifePartnerCredentialCustody.Coordinate,
        ): Boolean {
            deleteCalls +=
                1
            error(
                "read-only Models source projection must not delete Partner credentials",
            )
        }
    }

    private fun bootstrapHome(
        root: Path,
    ) {
        CanonicalVexLifeHomeFixture.form(
            home = root,
            deviceSuffix = "test-service",
            lineageSuffix = "test-service",
        )
    }

    private fun setup(
        root: Path,
    ): VexLifeProdLocalSetup.Result {
        val runtime =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.service-test",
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
            homeDisposition = "TEST_CURRENT",
            modelSelectionDisposition = "TEST_BOUND",
            managedPythonDisposition = "TEST_REUSED",
            artifactDisposition = "TEST_REUSED",
            environmentDisposition = "TEST_REUSED",
            runtimeDisposition = "TEST_REUSED",
            modelBindingDisposition = "TEST_BOUND",
            modelConfigurationState = HereticModelConfiguration.State.BoundProductModel,
            qualifiedRuntimeEvidence = runtime,
            endpoint = runtime.endpoint,
            requestModel = runtime.requestModel,
        )
    }

    private fun currentState(
        root: Path,
    ): VexLifeProdServiceContract.CurrentStateProjection =
        VexLifeProdServiceContract.CurrentStateProjection(
            schemaVersion = VexLifeProdServiceContract.CurrentStateProjectionSchema,
            observedAt = "2026-11-12T18:00:00Z",
            homePath = root.toString(),
            homeDisposition = "TEST_CURRENT",
            homeRef = "vex-home.device.vexlife.test-service",
            deviceRef = "device.vexlife.test-service",
            companionLineageRef = "companion-lineage.vexlife.test-service",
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

    private fun get(
        origin: String,
        path: String,
    ): HttpResponse<String> =
        client.send(
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            path,
                    ),
                )
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )

    private fun getWithHeaders(
        origin: String,
        path: String,
        headers: Map<String, String>,
    ): HttpResponse<String> {
        val builder =
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            path,
                    ),
                )
                .GET()
        headers.forEach {
            name,
            value,
            ->
            builder.header(
                name,
                value,
            )
        }
        return client.send(
            builder.build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )
    }

    private fun postJson(
        origin: String,
        path: String,
        body: String,
    ): HttpResponse<String> =
        client.send(
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            path,
                    ),
                )
                .header(
                    "content-type",
                    "application/json",
                )
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        body,
                        StandardCharsets.UTF_8,
                    ),
                )
                .build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )

    private fun postPartnerConnectionControl(
        origin: String,
        control: VexLifeProdServiceContract.PartnerConnectionControl,
        providerRef: String? = null,
        workspaceId: String? = null,
        body: ByteArray = byteArrayOf(),
        contentType: String? = null,
    ): HttpResponse<String> {
        val builder =
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            VexLifeProdServiceContract.PartnerConnectionsControlPath,
                    ),
                )
                .header(
                    VexLifeProdServiceContract.PartnerConnectionControlHeader,
                    control.wire,
                )
        providerRef
            ?.let {
                builder.header(
                    VexLifeProdServiceContract.PartnerConnectionProviderRefHeader,
                    it,
                )
            }
        workspaceId
            ?.let {
                builder.header(
                    VexLifeProdServiceContract.PartnerConnectionWorkspaceIdHeader,
                    it,
                )
            }
        contentType
            ?.let {
                builder.header(
                    "content-type",
                    it,
                )
            }

        return client.send(
            builder
                .POST(
                    HttpRequest.BodyPublishers.ofByteArray(
                        body,
                    ),
                )
                .build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )
    }

    private fun postWav(
        origin: String,
        path: String,
        body: ByteArray,
        language: String = "en",
    ): HttpResponse<String> =
        client.send(
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            path,
                    ),
                )
                .header(
                    "content-type",
                    "audio/wav",
                )
                .header(
                    "x-vexlife-language",
                    language,
                )
                .POST(
                    HttpRequest.BodyPublishers.ofByteArray(
                        body,
                    ),
                )
                .build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )

    private fun statusLineWithHost(
        port: Int,
        host: String,
        path: String,
    ): String =
        Socket().use {
            socket ->
            socket.connect(
                InetSocketAddress(
                    "127.0.0.1",
                    port,
                ),
            )
            val request =
                "GET $path HTTP/1.1\r\n" +
                    "Host: $host\r\n" +
                    "Connection: close\r\n" +
                    "\r\n"
            socket.getOutputStream()
                .write(
                    request.toByteArray(
                        StandardCharsets.US_ASCII,
                    ),
                )
            socket.getOutputStream()
                .flush()

            requireNotNull(
                socket.getInputStream()
                    .bufferedReader(
                        StandardCharsets.UTF_8,
                    )
                    .readLine(),
            )
        }

    private fun postEventStream(
        origin: String,
        path: String,
        body: String,
    ): HttpResponse<String> =
        client.send(
            HttpRequest
                .newBuilder(
                    URI(
                        origin +
                            path,
                    ),
                )
                .header(
                    "accept",
                    "text/event-stream",
                )
                .header(
                    "content-type",
                    "application/json",
                )
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        body,
                        StandardCharsets.UTF_8,
                    ),
                )
                .build(),
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8,
            ),
        )

    @Test
    fun serviceCloseCarriesRuntimeSessionCloseThroughStartAt() {
        val parent =
            Files.createTempDirectory("vexlife-prod-service-runtime-session-close-")
                .toAbsolutePath()
        val root = parent.resolve("VexLife-Prod")
        var runtimeCloseCount = 0

        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor { _, _ ->
                            error("runtime close plumbing test must not run a turn")
                        },
                    runtimeSessionClose = {
                        runtimeCloseCount += 1
                    },
                )
                .use { }

            assertEquals(1, runtimeCloseCount)
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun serviceCloseCarriesContinuitySemanticRuntimeCloseThroughStartAt() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-continuity-semantic-close-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var semanticCloseCount =
            0

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "semantic close plumbing test must not run a turn",
                            )
                        },
                    continuitySemanticRuntimeClose = {
                        semanticCloseCount +=
                            1
                    },
                )
                .use { }

            assertEquals(
                1,
                semanticCloseCount,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun serviceCloseRelinquishesRuntimeReleaseOnlyWhenRestartHandoffIsAccepted() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-runtime-relinquish-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var runtimeCloseCount =
            0
        var semanticCloseCount =
            0
        var relinquishCount =
            0

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor { _, _ ->
                            error(
                                "runtime relinquish plumbing test must not run a turn",
                            )
                        },
                    runtimeSessionClose = {
                        runtimeCloseCount +=
                            1
                    },
                    continuitySemanticRuntimeClose = {
                        semanticCloseCount +=
                            1
                    },
                    runtimeSessionRelinquishForRestart = {
                        relinquishCount +=
                            1
                        true
                    },
                )
                .use { }

            assertEquals(
                1,
                relinquishCount,
            )
            assertEquals(
                0,
                runtimeCloseCount,
                "accepted restart handoff transfers only runtime-release duty away from the old service",
            )
            assertEquals(
                1,
                semanticCloseCount,
                "supporting semantic runtime remains owned by the old service and is never transferred by Heretic restart handoff",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun nonStreamingSendSharesOneExecutionLeaseAndRejectsOverlap() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-send-execution-gate-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val entered =
            CountDownLatch(
                1,
            )
        val release =
            CountDownLatch(
                1,
            )
        var turnCalls =
            0
        var service: VexLifeProdLocalService? =
            null
        var firstThread: Thread? =
            null

        try {
            bootstrapHome(
                root,
            )
            service =
                VexLifeProdLocalService.startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            turnCalls +=
                                1
                            entered.countDown()
                            check(
                                release.await(
                                    10,
                                    TimeUnit.SECONDS,
                                ),
                            )
                            error(
                                "execution-gate test intentionally ends the first Send",
                            )
                        },
                )
            val current =
                requireNotNull(
                    service,
                )
            firstThread =
                Thread(
                    {
                        runCatching {
                            postJson(
                                origin = current.origin,
                                path =
                                    VexLifeProdServiceContract.ConversationSendPath,
                                body =
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey =
                                                "send.vexlife-prod.execution-gate.first",
                                            content =
                                                "Hold the first Send.",
                                        ),
                                    ),
                            )
                        }
                    },
                    "vexlife-prod-send-execution-gate-first",
                )
                    .also(
                        Thread::start,
                    )
            assertTrue(
                entered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
                "first Send never acquired execution custody",
            )

            val second =
                postJson(
                    origin = current.origin,
                    path =
                        VexLifeProdServiceContract.ConversationSendPath,
                    body =
                        json.encodeToString(
                            VexLifeProdServiceContract.SendRequest(
                                idempotencyKey =
                                    "send.vexlife-prod.execution-gate.second",
                                content =
                                    "This Send must not overlap.",
                            ),
                        ),
                )
            assertEquals(
                409,
                second.statusCode(),
            )
            assertTrue(
                second.body()
                    .contains(
                        "CONVERSATION_SEND_NOT_LAWFUL_NOW",
                    ),
            )
            assertEquals(
                1,
                turnCalls,
            )
        } finally {
            release.countDown()
            firstThread
                ?.join(
                    10_000L,
                )
            runCatching {
                service
                    ?.close()
            }
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun serviceCloseNeverRelinquishesRuntimeWhileANonStreamingSendOwnsExecution() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-runtime-relinquish-bulk-send-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val entered =
            CountDownLatch(
                1,
            )
        val release =
            CountDownLatch(
                1,
            )
        var runtimeCloseCount =
            0
        var relinquishCount =
            0
        var service: VexLifeProdLocalService? =
            null
        var requestThread: Thread? =
            null
        var closed =
            false

        try {
            bootstrapHome(
                root,
            )
            service =
                VexLifeProdLocalService.startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            entered.countDown()
                            release.await(
                                10,
                                TimeUnit.SECONDS,
                            )
                            error(
                                "bulk-send close test intentionally ends without a completed turn",
                            )
                        },
                    runtimeSessionClose = {
                        runtimeCloseCount +=
                            1
                    },
                    runtimeSessionRelinquishForRestart = {
                        relinquishCount +=
                            1
                        true
                    },
                )
            val current =
                requireNotNull(
                    service,
                )
            requestThread =
                Thread(
                    {
                        runCatching {
                            postJson(
                                origin = current.origin,
                                path =
                                    VexLifeProdServiceContract.ConversationSendPath,
                                body =
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey =
                                                "send.vexlife-prod.runtime-handoff.bulk.001",
                                            content =
                                                "Keep this bulk Send active while service close is tested.",
                                        ),
                                    ),
                            )
                        }
                    },
                    "runtime-handoff-bulk-send-test",
                )
                    .also(
                        Thread::start,
                    )

            assertTrue(
                entered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
                "bulk human turn never reached the turn executor",
            )

            current.close()
            closed =
                true

            assertEquals(
                0,
                relinquishCount,
                "restart handoff must not be consulted while any Conversation execution lease is active",
            )
            assertEquals(
                1,
                runtimeCloseCount,
                "active bulk Send keeps ordinary runtime release fail-closed",
            )
        } finally {
            release.countDown()
            requestThread
                ?.join(
                    5_000L,
                )
            if (
                !closed
            ) {
                runCatching {
                    service
                        ?.close()
                }
            }
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun serviceCloseNeverRelinquishesRuntimeWhileAHumanTurnIsActive() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-runtime-relinquish-active-turn-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val entered =
            CountDownLatch(
                1,
            )
        val release =
            CountDownLatch(
                1,
            )
        var runtimeCloseCount =
            0
        var relinquishCount =
            0
        var service: VexLifeProdLocalService? =
            null
        var requestThread: Thread? =
            null

        try {
            bootstrapHome(
                root,
            )
            service =
                VexLifeProdLocalService.startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor { _, _ ->
                            error(
                                "active-turn runtime handoff test uses only the streaming executor",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            _,
                            _,
                            _,
                            _,
                            ->
                            entered.countDown()
                            check(
                                release.await(
                                    5,
                                    TimeUnit.SECONDS,
                                ),
                            ) {
                                "active-turn runtime handoff test was not released"
                            }
                            error(
                                "active-turn runtime handoff test intentionally ends after close",
                            )
                        },
                    runtimeSessionClose = {
                        runtimeCloseCount +=
                            1
                    },
                    runtimeSessionRelinquishForRestart = {
                        relinquishCount +=
                            1
                        true
                    },
                )
            val current =
                requireNotNull(
                    service,
                )
            requestThread =
                Thread(
                    {
                        runCatching {
                            postEventStream(
                                current.origin,
                                VexLifeProdServiceContract.ConversationSendPath,
                                json.encodeToString(
                                    VexLifeProdServiceContract.SendRequest(
                                        idempotencyKey =
                                            "send.vexlife-prod.runtime-handoff.active-turn.001",
                                        content =
                                            "Keep this turn active while service close is tested.",
                                    ),
                                ),
                            )
                        }
                    },
                    "runtime-handoff-active-turn-test",
                )
                    .also(
                        Thread::start,
                    )

            assertTrue(
                entered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
                "human turn never reached the streaming executor",
            )

            current.close()

            assertEquals(
                0,
                relinquishCount,
                "restart handoff must not be consulted while one human turn is active",
            )
            assertEquals(
                1,
                runtimeCloseCount,
                "active turn keeps ordinary runtime release fail-closed",
            )
        } finally {
            release.countDown()
            requestThread
                ?.join(
                    5_000L,
                )
            runCatching {
                service
                    ?.close()
            }
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun loopbackBoundaryRejectsAlternateHostAndCrossOriginBrowserEffects() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-browser-boundary-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val setup =
                setup(
                    root,
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(
                        40,
                    ),
                    setup = setup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "cross-origin boundary test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    val alternateHost =
                        statusLineWithHost(
                            port = service.port,
                            host = "attacker.example:" + service.port,
                            path = VexLifeProdServiceContract.SourceCurrentnessPath,
                        )
                    assertTrue(
                        alternateHost.startsWith(
                            "HTTP/1.1 421",
                        ),
                    )

                    val crossOrigin =
                        client.send(
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            VexLifeProdServiceContract.ConversationSendPath,
                                    ),
                                )
                                .header(
                                    "content-type",
                                    "application/json",
                                )
                                .header(
                                    "Origin",
                                    "https://example.com",
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "cross-site",
                                )
                                .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                        "{}",
                                        StandardCharsets.UTF_8,
                                    ),
                                )
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    assertEquals(
                        403,
                        crossOrigin.statusCode(),
                    )
                    assertTrue(
                        crossOrigin.body()
                            .contains(
                                "CROSS_ORIGIN_EFFECT_NOT_ADMITTED",
                            ),
                    )

                    val crossSiteWithoutOrigin =
                        client.send(
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            VexLifeProdServiceContract.ConversationSendPath,
                                    ),
                                )
                                .header(
                                    "content-type",
                                    "application/json",
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "cross-site",
                                )
                                .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                        "{}",
                                        StandardCharsets.UTF_8,
                                    ),
                                )
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    assertEquals(
                        403,
                        crossSiteWithoutOrigin.statusCode(),
                    )

                    val staleSameOrigin =
                        client.send(
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            VexLifeProdServiceContract.ConversationSendPath,
                                    ),
                                )
                                .header(
                                    "content-type",
                                    "application/json",
                                )
                                .header(
                                    "Origin",
                                    service.origin,
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "same-origin",
                                )
                                .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                        "{}",
                                        StandardCharsets.UTF_8,
                                    ),
                                )
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    assertEquals(
                        409,
                        staleSameOrigin.statusCode(),
                    )
                    assertTrue(
                        staleSameOrigin.body()
                            .contains(
                                VexLifeProdServiceContract.StalePresentationCode,
                            ),
                    )
                    assertTrue(
                        staleSameOrigin.body()
                            .contains(
                                "older VexLife presentation",
                            ),
                    )
                    assertTrue(
                        staleSameOrigin.body()
                            .contains(
                                "running VexLife service is aaaaaaaa",
                            ),
                    )
                    assertTrue(
                        staleSameOrigin.body()
                            .contains(
                                "Reload this VexLife page to continue",
                            ),
                    )

                    val mismatchedSameOrigin =
                        client.send(
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            VexLifeProdServiceContract.ConversationSendPath,
                                    ),
                                )
                                .header(
                                    "content-type",
                                    "application/json",
                                )
                                .header(
                                    "Origin",
                                    service.origin,
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "same-origin",
                                )
                                .header(
                                    VexLifeProdServiceContract.PresentationSourceHeader,
                                    "b".repeat(40),
                                )
                                .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                        "{}",
                                        StandardCharsets.UTF_8,
                                    ),
                                )
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    assertEquals(
                        409,
                        mismatchedSameOrigin.statusCode(),
                    )
                    assertTrue(
                        mismatchedSameOrigin.body()
                            .contains(
                                "generated by VexLife bbbbbbbb",
                            ),
                    )
                    assertTrue(
                        mismatchedSameOrigin.body()
                            .contains(
                                "running service is aaaaaaaa",
                            ),
                    )
                    assertTrue(
                        mismatchedSameOrigin.body()
                            .contains(
                                "different VexLife builds",
                            ),
                    )

                    val currentSameOrigin =
                        client.send(
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            VexLifeProdServiceContract.ConversationSendPath,
                                    ),
                                )
                                .header(
                                    "content-type",
                                    "application/json",
                                )
                                .header(
                                    "Origin",
                                    service.origin,
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "same-origin",
                                )
                                .header(
                                    VexLifeProdServiceContract.PresentationSourceHeader,
                                    "a".repeat(40),
                                )
                                .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                        "{}",
                                        StandardCharsets.UTF_8,
                                    ),
                                )
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    assertEquals(
                        400,
                        currentSameOrigin.statusCode(),
                    )
                    assertTrue(
                        currentSameOrigin.body()
                            .contains(
                                "REQUEST_JSON_INVALID",
                            ),
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun browserProductReadsAreSourceBoundWhilePresentationAndLocalClientsRemainReadable() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-browser-read-currentness-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "browser read-currentness test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    fun browserGet(
                        path: String,
                        presentationSource: String? = null,
                    ): HttpResponse<String> {
                        val request =
                            HttpRequest
                                .newBuilder(
                                    URI(
                                        service.origin +
                                            path,
                                    ),
                                )
                                .header(
                                    "Origin",
                                    service.origin,
                                )
                                .header(
                                    "Sec-Fetch-Site",
                                    "same-origin",
                                )
                        if (
                            presentationSource !=
                            null
                        ) {
                            request.header(
                                VexLifeProdServiceContract.PresentationSourceHeader,
                                presentationSource,
                            )
                        }
                        return client.send(
                            request
                                .GET()
                                .build(),
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )
                    }

                    assertEquals(
                        200,
                        browserGet(
                            VexLifeProdServiceContract.PresentationIndexPath,
                        ).statusCode(),
                        "presentation assets must remain loadable before the replacement page knows its source",
                    )
                    assertEquals(
                        200,
                        get(
                            service.origin,
                            VexLifeProdServiceContract.SettingsPath,
                        ).statusCode(),
                        "non-browser local clients retain their separate read admission",
                    )

                    val missingSource =
                        browserGet(
                            VexLifeProdServiceContract.SettingsPath,
                        )
                    assertEquals(
                        409,
                        missingSource.statusCode(),
                    )
                    assertTrue(
                        missingSource.body()
                            .contains(
                                VexLifeProdServiceContract.StalePresentationCode,
                            ),
                    )

                    val mismatchedSource =
                        browserGet(
                            VexLifeProdServiceContract.SettingsPath,
                            "b".repeat(
                                40,
                            ),
                        )
                    assertEquals(
                        409,
                        mismatchedSource.statusCode(),
                    )
                    assertTrue(
                        mismatchedSource.body()
                            .contains(
                                "different VexLife builds",
                            ),
                    )

                    val currentSource =
                        browserGet(
                            VexLifeProdServiceContract.SettingsPath,
                            "a".repeat(
                                40,
                            ),
                        )
                    assertEquals(
                        200,
                        currentSource.statusCode(),
                    )
                }
        } finally {
            parent.toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun sourceCurrentnessAndEmptyConversationAreReadOnlyProjections() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-empty-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val setup =
                setup(
                    root,
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(
                        40,
                    ),
                    setup = setup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "turn must not run during read-only projection",
                            )
                        },
                    currentStateObserver = {
                        currentState(
                            root,
                        )
                    },
                )
                .use {
                    service ->
                    val currentness =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.SourceCurrentnessPath,
                        )
                    assertEquals(
                        200,
                        currentness.statusCode(),
                    )
                    val source =
                        json.decodeFromString<VexLifeProdServiceContract.SourceCurrentness>(
                            currentness.body(),
                        )
                    assertEquals(
                        "a".repeat(
                            40,
                        ),
                        source.sourceSha,
                    )
                    assertEquals(
                        "SOURCE_BOUND_LISTENING",
                        source.serviceState,
                    )
                    assertTrue(
                        source.processPid > 0,
                    )
                    assertEquals(
                        ProcessHandle.current().pid(),
                        source.processPid,
                    )
                    assertEquals(
                        service.frameOrigin,
                        source.frameHostOrigin,
                    )
                    assertEquals(
                        "NOT_REOBSERVED_BY_SERVICE",
                        source.runtimeCurrentness,
                    )
                    assertEquals(
                        setup.qualifiedRuntimeEvidence.runtimeReceiptRef,
                        source.startupQualifiedRuntimeReceiptRef,
                    )
                    assertNull(
                        source.currentConversationHeadSha256,
                    )
                    assertFalse(
                        source.effectsPerformed,
                    )

                    val currentStateResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.CurrentStatePath,
                        )
                    assertEquals(
                        200,
                        currentStateResponse.statusCode(),
                    )
                    val currentState =
                        json.decodeFromString<VexLifeProdServiceContract.CurrentStateProjection>(
                            currentStateResponse.body(),
                        )
                    assertEquals(
                        root.toString(),
                        currentState.homePath,
                    )
                    assertEquals(
                        HereticProductIdentity.ModelRef,
                        currentState.activeModelRef,
                    )
                    assertEquals(
                        "COMPLETE_BY_SIZE_NOT_HASHED",
                        currentState.modelArtifactState,
                    )
                    assertEquals(
                        15_153_242_506L,
                        currentState.modelArtifactTotalBytes,
                    )
                    assertEquals(
                        currentState.modelArtifactTotalBytes,
                        currentState.modelArtifactPresentBySizeBytes,
                    )
                    assertEquals(
                        "CONFIGURATION_ONLY_NOT_REOBSERVED",
                        currentState.runtimeCurrentness,
                    )
                    assertFalse(
                        currentState.effectsPerformed,
                    )

                    val presentation =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.PresentationIndexPath,
                        )
                    assertEquals(
                        200,
                        presentation.statusCode(),
                    )
                    assertTrue(
                        presentation.body()
                            .contains(
                                "data-vex-screen=\"screen.vexlife-workspace\"",
                            ),
                    )
                    val runtimeJavascript =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.PresentationJavascriptPath,
                        )
                    assertEquals(
                        200,
                        runtimeJavascript.statusCode(),
                    )
                    assertTrue(
                        runtimeJavascript.body()
                            .contains(
                                VexLifeProdServiceContract.ConversationSendPath,
                            ),
                    )
                    assertTrue(
                        runtimeJavascript.body()
                            .contains(
                                VexLifeProdServiceContract.ContextPath,
                            ),
                    )
                    assertTrue(
                        runtimeJavascript.body()
                            .contains(
                                "workspace.heading.companion-conversation",
                            ),
                    )
                    assertTrue(
                        runtimeJavascript.body()
                            .contains(
                                "workspace.button.context-share",
                            ),
                    )
                    assertTrue(
                        presentation.body()
                            .contains(
                                "workspace.status.private-kept",
                            ),
                    )
                    assertTrue(
                        runtimeJavascript.body()
                            .contains(
                                VexLifeProdBrowserContract.InitialPageUrl,
                            ),
                    )

                    val conversation =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationPath,
                        )
                    assertEquals(
                        200,
                        conversation.statusCode(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationProjection>(
                            conversation.body(),
                        )
                    assertTrue(
                        projection.messages.isEmpty(),
                    )
                    assertNull(
                        projection.currentConversationHeadSha256,
                    )
                    assertEquals(
                        0,
                        projection.abandonedAttemptCount,
                    )
                    assertFalse(
                        projection.effectsPerformed,
                    )

                    val contextResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ContextPath,
                        )
                    assertEquals(
                        200,
                        contextResponse.statusCode(),
                    )
                    val contextProjection =
                        json.decodeFromString<VexLifeProdServiceContract.ContextProjection>(
                            contextResponse.body(),
                        )
                    assertNull(
                        contextProjection.currentConversationHeadSha256,
                    )
                    assertNull(
                        contextProjection.turnRef,
                    )
                    assertNull(
                        contextProjection.contextPath,
                    )
                    assertNull(
                        contextProjection.promptContext,
                    )
                    assertFalse(
                        contextProjection.effectsPerformed,
                    )
                }

            assertFalse(
                Files.exists(
                    root.resolve(
                        "conversations",
                    ),
                ),
                "read-only service projections must not create Conversation storage",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun boundedConversationWindowRouteUsesExactHeaderBoundary() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-conversation-window-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            DirectConversationStore(
                root,
            )
                .withWriterLease {
                    for (
                        ordinal in
                        1..3
                    ) {
                        val base =
                            Instant.parse(
                                "2026-12-01T02:30:00Z",
                            )
                                .plusSeconds(
                                    ordinal.toLong() *
                                        4,
                                )
                        val request =
                            beginRequest(
                                turnRef =
                                    "turn.service-conversation-window." +
                                        ordinal,
                                requestMessageRef =
                                    "message.service-conversation-window.human." +
                                        ordinal,
                                content =
                                    "Human " +
                                        ordinal,
                                formedAt =
                                    base,
                            )
                        val response =
                            appendResponse(
                                request = request,
                                responseMessageRef =
                                    "message.service-conversation-window.vex." +
                                        ordinal,
                                content =
                                    "Vex " +
                                        ordinal,
                                model = "default_model",
                                endpointOrigin = "http://127.0.0.1:8765",
                                runtimeObservationRef =
                                    "observation.vexlife-prod.model-runtime.service-conversation-window." +
                                        ordinal,
                                invocationEvidenceRef =
                                    "evidence.vexlife-prod.model-runtime-invocation.service-conversation-window." +
                                        ordinal,
                                formedAt =
                                    base.plusSeconds(
                                        1,
                                    ),
                            )
                        val context =
                            CanonicalLivedContextFixture.write(
                                productHome = root,
                                request = request,
                                response = response,
                                formedAt =
                                    base.plusSeconds(
                                        2,
                                    ),
                            )
                        commitCompletedTurn(
                            request = request,
                            response = response,
                            contextSha256 =
                                context.sha256,
                            formedAt =
                                base.plusSeconds(
                                    3,
                                ),
                        )
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "f".repeat(40),
                    setup = setup(root),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "Conversation window read must not run a model turn",
                            )
                        },
                    currentStateObserver = {
                        currentState(
                            root,
                        )
                    },
                )
                .use {
                    service ->
                    val missingLimit =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationWindowPath,
                        )
                    assertEquals(
                        400,
                        missingLimit.statusCode(),
                    )

                    val newestResponse =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationWindowPath,
                            headers =
                                mapOf(
                                    VexLifeProdServiceContract.ConversationWindowTurnLimitHeader to
                                        "2",
                                ),
                        )
                    assertEquals(
                        200,
                        newestResponse.statusCode(),
                        newestResponse.body(),
                    )
                    val newest =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationWindowProjection>(
                            newestResponse.body(),
                        )
                    assertEquals(
                        listOf(
                            "Human 2",
                            "Vex 2",
                            "Human 3",
                            "Vex 3",
                        ),
                        newest.messages.map {
                            it.content
                        },
                    )
                    assertTrue(
                        newest.hasOlder,
                    )
                    assertEquals(
                        4,
                        newest.exactEventFileReadCount,
                    )
                    assertEquals(
                        2,
                        newest.exactHeadFileReadCount,
                    )
                    assertEquals(
                        2,
                        newest.exactContextFileReadCount,
                    )
                    assertFalse(
                        newest.wholeHistoryEventEnumerationPerformed,
                    )
                    val before =
                        assertNotNull(
                            newest.oldestReturned,
                        )

                    val partialBoundary =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationWindowPath,
                            headers =
                                mapOf(
                                    VexLifeProdServiceContract.ConversationWindowTurnLimitHeader to
                                        "2",
                                    VexLifeProdServiceContract.ConversationWindowBeforeTurnRefHeader to
                                        before.turnRef,
                                ),
                        )
                    assertEquals(
                        400,
                        partialBoundary.statusCode(),
                    )

                    val olderResponse =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationWindowPath,
                            headers =
                                mapOf(
                                    VexLifeProdServiceContract.ConversationWindowTurnLimitHeader to
                                        "2",
                                    VexLifeProdServiceContract.ConversationWindowBeforeHeadSha256Header to
                                        before.conversationHeadSha256,
                                    VexLifeProdServiceContract.ConversationWindowBeforeTurnRefHeader to
                                        before.turnRef,
                                    VexLifeProdServiceContract.ConversationWindowBeforeResponseSequenceHeader to
                                        before.responseSequence.toString(),
                                ),
                        )
                    assertEquals(
                        200,
                        olderResponse.statusCode(),
                        olderResponse.body(),
                    )
                    val older =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationWindowProjection>(
                            olderResponse.body(),
                        )
                    assertEquals(
                        listOf(
                            "Human 1",
                            "Vex 1",
                        ),
                        older.messages.map {
                            it.content
                        },
                    )
                    assertFalse(
                        older.hasOlder,
                    )
                    assertEquals(
                        newest.currentConversationHeadSha256,
                        older.currentConversationHeadSha256,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun historicalConversationResourceRoutesUseTheExactProjectedRequestIdentity() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-historical-resource-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val artifacts =
                VexLifeLocalArtifactStore(
                    root,
                )
            val original =
                artifacts.storeOriginal(
                    "historical resource body"
                        .toByteArray(
                            StandardCharsets.UTF_8,
                        ),
                )
            val projection =
                artifacts.storeTextProjection(
                    artifactRef = original.artifactRef,
                    converterRef = "converter.vexlife-prod.service-test.text.v1",
                    text = "historical resource body",
                )

            lateinit var request: DirectConversationStore.Event
            DirectConversationStore(
                root,
            )
                .withWriterLease {
                    request =
                        beginRequest(
                            turnRef = "turn.service-historical-resource.001",
                            requestMessageRef = "message.service-historical-resource.human.001",
                            content = "Please keep this file tied to this message.",
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T13:10:00Z",
                                ),
                        )
                    artifacts.bindRequest(
                        request = request,
                        attachments =
                            listOf(
                                VexLifeLocalArtifact.RequestAttachment(
                                    artifactRef = original.artifactRef,
                                    projectionRef = projection.projectionRef,
                                    displayName = "history.txt",
                                ),
                            ),
                    )
                    val response =
                        appendResponse(
                            request = request,
                            responseMessageRef =
                                "message.service-historical-resource.vex.001",
                            content = "Received.",
                            model = "default_model",
                            endpointOrigin = "http://127.0.0.1:8765",
                            runtimeObservationRef =
                                "observation.vexlife-prod.model-runtime.service-historical-resource.001",
                            invocationEvidenceRef =
                                "evidence.vexlife-prod.model-runtime-invocation.service-historical-resource.001",
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T13:10:01Z",
                                ),
                        )
                    val context =
                        CanonicalLivedContextFixture.write(
                            productHome = root,
                            request = request,
                            response = response,
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T13:10:02Z",
                                ),
                        )
                    commitCompletedTurn(
                        request = request,
                        response = response,
                        contextSha256 = context.sha256,
                        formedAt =
                            Instant.parse(
                                "2026-11-21T13:10:03Z",
                            ),
                    )
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "b".repeat(
                        40,
                    ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "historical resource review must not run a model turn",
                            )
                        },
                    currentStateObserver = {
                        currentState(
                            root,
                        )
                    },
                )
                .use {
                    service ->
                    val conversation =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationPath,
                        )
                    assertEquals(
                        200,
                        conversation.statusCode(),
                    )
                    val conversationProjection =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationProjection>(
                            conversation.body(),
                        )
                    val human =
                        conversationProjection.messages.single {
                            it.role ==
                                "human"
                        }
                    assertEquals(
                        "Please keep this file tied to this message.",
                        human.content,
                    )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationResourceHistoryState.AVAILABLE,
                        human.resourceHistoryState,
                    )
                    val resource =
                        human.resources.single()
                    assertEquals(
                        "history.txt",
                        resource.displayName,
                    )

                    val headers =
                        mapOf(
                            VexLifeProdServiceContract.ConversationResourceEventRefHeader to
                                human.eventRef,
                            VexLifeProdServiceContract.ConversationResourceEventHashHeader to
                                human.eventSha256,
                            VexLifeProdServiceContract.ConversationResourceSequenceHeader to
                                human.sequence.toString(),
                            VexLifeProdServiceContract.ConversationResourceRefHeader to
                                resource.resourceRef,
                        )

                    val metadataResponse =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationResourceMetadataPath,
                            headers = headers,
                        )
                    assertEquals(
                        200,
                        metadataResponse.statusCode(),
                    )
                    val metadata =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationResourceMetadata>(
                            metadataResponse.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationResourceRepresentation.PARSED_TEXT,
                        metadata.representation,
                    )
                    assertEquals(
                        true,
                        metadata.contentAvailable,
                    )
                    assertEquals(
                        resource.resourceRef,
                        metadata.resourceRef,
                    )

                    val contentResponse =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationResourceContentPath,
                            headers = headers,
                        )
                    assertEquals(
                        200,
                        contentResponse.statusCode(),
                    )
                    assertEquals(
                        "text/plain; charset=utf-8",
                        contentResponse.headers()
                            .firstValue(
                                "content-type",
                            )
                            .orElse(
                                null,
                            ),
                    )
                    assertEquals(
                        "historical resource body",
                        contentResponse.body(),
                    )
                    assertEquals(
                        "nosniff",
                        contentResponse.headers()
                            .firstValue(
                                "x-content-type-options",
                            )
                            .orElse(
                                null,
                            ),
                    )

                    val wrongResourceHeaders =
                        headers +
                            (
                                VexLifeProdServiceContract.ConversationResourceRefHeader to
                                    VexLifeLocalArtifact.requestResourceRef(
                                        requestEventHash = human.eventSha256,
                                        ordinal = 2,
                                    )
                            )
                    val missing =
                        getWithHeaders(
                            origin = service.origin,
                            path = VexLifeProdServiceContract.ConversationResourceMetadataPath,
                            headers = wrongResourceHeaders,
                        )
                    assertEquals(
                        404,
                        missing.statusCode(),
                    )
                }

            // Readiness/currentness must not depend on historical resource projection. Corrupt the
            // immutable sidecar after the valid review proof, then start a fresh service over the
            // same canonical Home. The service must still become source-current and expose the
            // canonical Conversation with resource history marked UNAVAILABLE.
            Files.writeString(
                root.resolve(
                    VexLifeLocalArtifact.requestBindingRelativePath(
                        request.eventHash,
                    ),
                ),
                "{\"schemaVersion\":\"corrupt\"}\n",
                StandardCharsets.UTF_8,
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "c".repeat(
                        40,
                    ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "resource-history readiness proof must not run a model turn",
                            )
                        },
                    currentStateObserver = {
                        currentState(
                            root,
                        )
                    },
                )
                .use {
                    service ->
                    val currentness =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.SourceCurrentnessPath,
                        )
                    assertEquals(
                        200,
                        currentness.statusCode(),
                    )
                    val source =
                        json.decodeFromString<VexLifeProdServiceContract.SourceCurrentness>(
                            currentness.body(),
                        )
                    assertEquals(
                        "c".repeat(
                            40,
                        ),
                        source.sourceSha,
                    )
                    assertNotNull(
                        source.currentConversationHeadSha256,
                    )

                    val conversation =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationPath,
                        )
                    assertEquals(
                        200,
                        conversation.statusCode(),
                    )
                    val projected =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationProjection>(
                            conversation.body(),
                        )
                    val human =
                        projected.messages.single {
                            it.role ==
                                "human"
                        }
                    assertEquals(
                        "Please keep this file tied to this message.",
                        human.content,
                    )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationResourceHistoryState.UNAVAILABLE,
                        human.resourceHistoryState,
                    )
                    assertTrue(
                        human.resources.isEmpty(),
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun screenAndReplyLanguagesAreTwoChoicesThatNeverMoveEachOther() {
        val root = Files.createTempDirectory("vexlife-prod-service-languages-").toAbsolutePath().resolve("VexLife-Prod")
        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                )
                .use { service ->
                    fun settings() =
                        json.decodeFromString<VexLifeProdServiceContract.SettingsProjection>(get(service.origin, VexLifeProdServiceContract.SettingsPath).body())
                    fun stringsLanguage() =
                        Regex(""""language"\s*:\s*"([^"]+)"""").find(get(service.origin, VexLifeProdServiceContract.WorkspaceStringsPath).body())!!.groupValues[1]
                    fun post(body: String) = postJson(service.origin, VexLifeProdServiceContract.SettingsPath, body).statusCode()

                    assertEquals(null, settings().screenLanguage)
                    assertEquals("en", settings().screenLanguageShown)
                    assertEquals(11, settings().screenLanguages.size)
                    assertTrue(settings().screenLanguages.any { it.code == "zh-Hant" && it.name == "繁體中文" })

                    // Until a screen language is chosen, screens follow the reply language.
                    assertEquals(200, post("""{"replyLanguage":"zh-Hant"}"""))
                    assertEquals("zh-Hant", settings().screenLanguageShown)
                    assertEquals("zh-Hant", stringsLanguage())

                    // Choosing screens leaves replies alone, and choosing replies leaves screens alone.
                    assertEquals(200, post("""{"screenLanguage":"fr"}"""))
                    assertEquals("zh-Hant", settings().replyLanguage)
                    assertEquals("fr", settings().screenLanguageShown)
                    assertEquals("fr", stringsLanguage())
                    assertEquals(200, post("""{"replyLanguage":"ja"}"""))
                    assertEquals("fr", settings().screenLanguage)
                    assertEquals("fr", stringsLanguage())

                    // Following again hands the screens back to the reply language.
                    assertEquals(200, post("""{"screenLanguage":"${VexLifePersonSettings.FollowReplyLanguage}"}"""))
                    assertEquals(null, settings().screenLanguage)
                    assertEquals("ja", stringsLanguage())

                    // One choice per update; screen choices are complete screen languages only.
                    assertEquals(400, post("""{"replyLanguage":"en","screenLanguage":"en"}"""))
                    assertEquals(400, post("""{}"""))
                    assertEquals(400, post("""{"screenLanguage":"zh-Hans"}"""))
                    assertEquals(400, post("""{"screenLanguage":"xx"}"""))
                    assertEquals("ja", settings().replyLanguage)
                    assertEquals(null, settings().screenLanguage)
                }
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun replyLanguageChangeRepublishesLocalAsrProjectionToExistingSubscriber() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-service-local-asr-reply-language-events-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "no turn",
                            )
                        },
                )
                .use {
                    service ->
                    Socket().use {
                        socket ->
                        socket.connect(
                            InetSocketAddress(
                                "127.0.0.1",
                                service.port,
                            ),
                        )
                        socket.soTimeout =
                            5_000
                        val request =
                            "GET " +
                                VexLifeProdServiceContract.LocalAsrEventsPath +
                                " HTTP/1.1\r\n" +
                                "Host: 127.0.0.1:" +
                                service.port +
                                "\r\n" +
                                "Accept: text/event-stream\r\n" +
                                "Connection: close\r\n" +
                                "\r\n"
                        socket.getOutputStream()
                            .write(
                                request.toByteArray(
                                    StandardCharsets.US_ASCII,
                                ),
                            )
                        socket.getOutputStream()
                            .flush()
                        val reader =
                            socket.getInputStream()
                                .bufferedReader(
                                    StandardCharsets.UTF_8,
                                )
                        while (
                            true
                        ) {
                            val line =
                                requireNotNull(
                                    reader.readLine(),
                                ) {
                                    "Local ASR event stream closed before headers completed"
                                }
                            if (
                                line.isEmpty()
                            ) {
                                break
                            }
                        }

                        fun nextProjection():
                            VexLifeProdServiceContract.LocalAsrProjection {
                            while (
                                true
                            ) {
                                val line =
                                    requireNotNull(
                                        reader.readLine(),
                                    ) {
                                        "Local ASR event stream closed before the next projection"
                                    }
                                if (
                                    line.startsWith(
                                        "data: ",
                                    )
                                ) {
                                    return json.decodeFromString(
                                        line.removePrefix(
                                            "data: ",
                                        ),
                                    )
                                }
                            }
                        }

                        val initial =
                            nextProjection()
                        assertEquals(
                            "en",
                            initial.resolvedSpokenLanguageCode,
                        )

                        assertEquals(
                            200,
                            postJson(
                                service.origin,
                                VexLifeProdServiceContract.SettingsPath,
                                """{"replyLanguage":"ja"}""",
                            ).statusCode(),
                        )

                        val updated =
                            nextProjection()
                        assertEquals(
                            "ja",
                            updated.resolvedSpokenLanguageCode,
                        )
                    }
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun replyLanguageIsAHomeSettingWithOnlySupportedLanguages() {
        val root = Files.createTempDirectory("vexlife-prod-service-settings-").toAbsolutePath().resolve("VexLife-Prod")
        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                )
                .use { service ->
                    fun settings() =
                        json.decodeFromString<VexLifeProdServiceContract.SettingsProjection>(get(service.origin, VexLifeProdServiceContract.SettingsPath).body())
                    assertEquals("en", settings().replyLanguage)
                    assertEquals(11, settings().languages.size)
                    assertTrue(settings().languages.any { it.code == "zh-Hans" && it.name == "简体中文" })
                    assertTrue(settings().languages.any { it.code == "zh-Hant" && it.name == "繁體中文" })
                    assertEquals(200, postJson(service.origin, VexLifeProdServiceContract.SettingsPath, """{"replyLanguage":"zh-Hans"}""").statusCode())
                    assertEquals("zh-Hans", settings().replyLanguage)
                    assertEquals(200, postJson(service.origin, VexLifeProdServiceContract.SettingsPath, """{"replyLanguage":"zh-Hant"}""").statusCode())
                    assertEquals("zh-Hant", settings().replyLanguage)
                    assertEquals(400, postJson(service.origin, VexLifeProdServiceContract.SettingsPath, """{"replyLanguage":"xx"}""").statusCode())
                    assertEquals("zh-Hant", settings().replyLanguage)
                }
            assertTrue(Files.exists(root.resolve("runtime/vexlife-prod/settings/person.json")))
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun releaseAlertsProjectionCanBeSimulatedWithoutRealPublishedReleaseTraffic() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-service-release-alerts-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        val stable =
            VexLifeReleaseIdentity.Value.Stable(
                version =
                    VexLifeReleaseIdentity.SemanticVersion(
                        major = 0,
                        minor = 5,
                        patch = 0,
                    ),
                sourceSha =
                    VexLifeReleaseIdentity.SourceSha(
                        "b".repeat(
                            40,
                        ),
                    ),
            )
        val display =
            VexLifeReleaseInboxFamily.displayStateFor(
                VexLifeReleaseInboxFamily.observe(
                    notices =
                        listOf(
                            VexLifeReleaseInboxFamily.Notice(
                                VexLifeReleaseIdentity.Published(
                                    identity = stable,
                                    publishedAtEpochMillis = 200,
                                    page =
                                        VexLifeReleaseIdentity.HttpsPage(
                                            "https://github.com/VexGPT/VexLife-Prod/releases/tag/v0.5.0",
                                        ),
                                ),
                            ),
                        ),
                    acknowledgements = emptyList(),
                ),
            )

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error("release-alert projection must not run a Companion turn")
                        },
                    releaseAlertsProjection = {
                        display
                    },
                    releaseAlertsControl =
                        {
                            controlRef,
                            release,
                            ->
                            assertEquals(
                                VexLifeReleaseInboxFamily.ControlView,
                                controlRef,
                            )
                            assertEquals(
                                VexLifeReleaseIdentity.coordinate(
                                    stable,
                                ),
                                release,
                            )
                            VexLifeReleaseUpdates.ControlResult(
                                outcome =
                                    VexLifeReleaseUpdates.ControlOutcome.Realized,
                                display = display,
                                pageToOpenOrNull =
                                    VexLifeReleaseIdentity.HttpsPage(
                                        "https://github.com/VexGPT/VexLife-Prod/releases/tag/v0.5.0",
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val response =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ReleaseAlertsPath,
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                        response.body(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.ReleaseAlertsProjection>(
                            response.body(),
                        )
                    assertEquals(
                        1,
                        projection.display.unreadCount,
                    )
                    assertEquals(
                        "0.5.0",
                        projection.display.items.single().releaseIdentifier,
                    )
                    assertFalse(
                        projection.effectsPerformed,
                    )

                    val strings =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ReleaseAlertsStringsPath,
                        )
                    assertEquals(
                        200,
                        strings.statusCode(),
                        strings.body(),
                    )
                    assertTrue(
                        strings.body()
                            .contains(
                                VexLifeReleaseInboxFamily.KeyHeading,
                            ),
                    )

                    val controlResponse =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ReleaseAlertsControlPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.ReleaseAlertsControlRequest(
                                    controlRef =
                                        VexLifeReleaseInboxFamily.ControlView,
                                    release =
                                        VexLifeReleaseIdentity.coordinate(
                                            stable,
                                        ),
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        controlResponse.statusCode(),
                        controlResponse.body(),
                    )
                    val controlResult =
                        json.decodeFromString<VexLifeProdServiceContract.ReleaseAlertsControlResult>(
                            controlResponse.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ReleaseAlertsControlRealized,
                        controlResult.outcome,
                    )
                    assertEquals(
                        "https://github.com/VexGPT/VexLife-Prod/releases/tag/v0.5.0",
                        controlResult.pageToOpenOrNull,
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun recordedReleaseArrivalRealWorkspaceBrowserWitness() {
        org.junit.Assume.assumeTrue(System.getenv("VEXLIFE_RELEASE_UI_WITNESS") == "1")
        val parent = Files.createTempDirectory("vexlife-release-ui-witness-").toAbsolutePath()
        val root = parent.resolve("VexLife-Prod")
        val marker = parent.resolve("new-release")
        val resultRoot = Path.of("build/release-update-witness/workspace").toAbsolutePath()
        Files.createDirectories(resultRoot)
        val source = checkNotNull(System.getenv("VEXLIFE_TEST_PRODUCT_SOURCE"))
        val oldSource = "5528be01d29f90f0a538898c447f8fd544fce222"
        val newSource = "f2c4017a2d5d066af87bd1575c3b76002daff9f5"
        val wire = checkNotNull(javaClass.getResource("/release/published-stable-1.0.2-1.0.3.json")).readText()
        val records = Json.parseToJsonElement(wire) as kotlinx.serialization.json.JsonArray
        val oldOnly = kotlinx.serialization.json.JsonArray(records.filter {
            (it as kotlinx.serialization.json.JsonObject)["tag_name"].toString() == "\"v1.0.2\""
        }).toString()
        val provider = vexlife.release.VexLifeGitHubReleaseProvider {
            vexlife.release.VexLifeGitHubReleaseProvider.Response(200, if (Files.exists(marker)) wire else oldOnly)
        }
        fun updates(installedSource: String, patch: Int) = VexLifeReleaseUpdates(
            sourceSha = installedSource,
            productHome = root,
            observer = VexLifeReleaseUpdates.Observer(provider::observe),
            installedDistribution = {
                vexlife.release.VexLifeInstalledReleaseIdentity.Distribution.Published(
                    VexLifeReleaseIdentity.Value.Stable(
                        VexLifeReleaseIdentity.SemanticVersion(1, 0, patch),
                        VexLifeReleaseIdentity.SourceSha(installedSource),
                    )
                )
            },
            nowEpochMillis = {
                100L + if (Files.exists(marker))
                    vexlife.release.VexLifePublishedReleaseRefreshPolicy.FreshnessWindowMillis
                else 0L
            },
        )
        fun walk(phase: String, updates: VexLifeReleaseUpdates) {
            VexLifeProdLocalService.startForTest(
                sourceSha = source,
                setup = setup(root),
                currentStateObserver = { currentState(root) },
                turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ ->
                    error("A release observation must never run a Companion turn")
                },
                releaseAlertsProjection = { updates.projection() },
                releaseAlertsControl = updates::control,
            ).use { service ->
                val phaseRoot = resultRoot.resolve(phase)
                Files.createDirectories(phaseRoot)
                val log = phaseRoot.resolve("walk.log")
                val process = ProcessBuilder(
                    "node", "tools/journey-walker/walks/release-alert-fixture.mjs",
                    service.origin, source, phase, marker.toString(), phaseRoot.toString(),
                ).redirectErrorStream(true).redirectOutput(log.toFile()).start()
                try {
                    assertTrue(process.waitFor(120, TimeUnit.SECONDS), "Browser witness timed out: " + phase)
                    assertEquals(0, process.exitValue(), Files.readString(log))
                } finally {
                    if (process.isAlive) process.destroyForcibly()
                }
            }
        }
        try {
            bootstrapHome(root)
            val store = DirectConversationStore(root)
            store.withWriterLease {
                val time = Instant.parse("2026-12-01T02:30:00Z")
                val request = beginRequest(
                    turnRef = "turn.release-ui-witness",
                    requestMessageRef = "message.release-ui-witness.human",
                    content = "An existing Conversation must survive a release alert.",
                    formedAt = time,
                )
                val response = appendResponse(
                    request = request,
                    responseMessageRef = "message.release-ui-witness.vex",
                    content = "Preserved.",
                    model = "default_model",
                    endpointOrigin = "http://127.0.0.1:8765",
                    runtimeObservationRef = "observation.vexlife-prod.model-runtime.release-ui-witness",
                    invocationEvidenceRef = "evidence.vexlife-prod.model-runtime-invocation.release-ui-witness",
                    formedAt = time.plusSeconds(1),
                )
                val context = CanonicalLivedContextFixture.write(root, request, response, time.plusSeconds(2))
                commitCompletedTurn(request, response, context.sha256, time.plusSeconds(3))
            }
            val head = checkNotNull(store.currentHeadCoordinate())
            walk("arrival", updates(oldSource, 2))
            assertEquals(head, store.currentHeadCoordinate())
            walk("viewed", updates(oldSource, 2))
            assertEquals(head, store.currentHeadCoordinate())
            walk("current", updates(newSource, 3))
            assertEquals(head, store.currentHeadCoordinate())
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun localAsrSelectionProjectsStorageLawfulnessWithoutPretendingAbsentModelsAreUsable() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-service-local-asr-storage-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "local ASR Settings test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    fun projection() =
                        json.decodeFromString<VexLifeProdServiceContract.LocalAsrProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.LocalAsrPath,
                            ).body(),
                        )

                    val initial =
                        projection()
                    assertEquals(
                        VexLifeLocalAsrSelection.WhisperBaseEnglishModelRef,
                        initial.selectedModelRef,
                    )
                    assertEquals(
                        VexLifeLocalAsrSpokenLanguage.FollowReplyLanguage,
                        initial.spokenLanguageMode,
                    )
                    assertEquals(
                        "en",
                        initial.resolvedSpokenLanguageCode,
                    )
                    assertEquals(
                        12,
                        initial.spokenLanguageChoices.size,
                    )
                    assertEquals(
                        VexLifeLocalAsrComposerOutput.AsSpoken,
                        initial.composerOutputMode,
                    )
                    assertEquals(
                        2,
                        initial.composerOutputChoices.size,
                    )
                    assertFalse(
                        initial.composerOutputChoices
                            .single {
                                it.mode ==
                                    VexLifeLocalAsrComposerOutput.TranslateToEnglish
                            }
                            .supportedBySelectedModel,
                    )
                    assertEquals(
                        2,
                        initial.options.size,
                    )

                    val english =
                        requireNotNull(
                            initial.options.firstOrNull {
                                it.modelRef ==
                                    VexLifeLocalAsrSelection.WhisperBaseEnglishModelRef
                            },
                        )
                    val multilingual =
                        requireNotNull(
                            initial.options.firstOrNull {
                                it.modelRef ==
                                    VexLifeLocalAsrSelection.WhisperBaseMultilingualModelRef
                            },
                        )

                    assertTrue(
                        english.selected,
                    )
                    assertFalse(
                        multilingual.selected,
                    )
                    assertEquals(
                        "ABSENT",
                        english.artifactState,
                    )
                    assertEquals(
                        "ABSENT",
                        multilingual.artifactState,
                    )
                    assertTrue(
                        english.controls.any {
                            it.controlRef ==
                                "DOWNLOAD_SPEECH_MODEL"
                        },
                    )
                    assertTrue(
                        multilingual.controls.any {
                            it.controlRef ==
                                "DOWNLOAD_SPEECH_MODEL"
                        },
                    )
                    assertFalse(
                        multilingual.controls.any {
                            it.controlRef ==
                                "USE_SPEECH_MODEL"
                        },
                    )

                    val selectAbsentMultilingual =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrPath,
                            """{"providerRef":"provider.local-asr.whispercpp","modelRef":"model.local-asr.whisper.base"}""",
                        )
                    assertEquals(
                        400,
                        selectAbsentMultilingual.statusCode(),
                    )
                    assertEquals(
                        VexLifeLocalAsrSelection.WhisperBaseEnglishModelRef,
                        projection().selectedModelRef,
                    )

                    val invalid =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrPath,
                            """{"providerRef":"provider.local-asr.fake","modelRef":"model.local-asr.fake"}""",
                        )
                    assertEquals(
                        400,
                        invalid.statusCode(),
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun spokenLanguageCanStayChineseWhileVexReplyLanguageStaysEnglish() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-service-local-asr-language-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        try {
            bootstrapHome(
                root,
            )
            VexLifeLocalAsrSelectionStore(
                root,
            )
                .write(
                    VexLifeLocalAsrSelection.Value(
                        schemaVersion =
                            VexLifeLocalAsrSelection.Schema,
                        providerRef =
                            VexLifeLocalAsrSelection.WhisperCppProviderRef,
                        modelRef =
                            VexLifeLocalAsrSelection.WhisperBaseMultilingualModelRef,
                    ),
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "b".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "local ASR language test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    fun projection() =
                        json.decodeFromString<VexLifeProdServiceContract.LocalAsrProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.LocalAsrPath,
                            ).body(),
                        )
                    fun settings() =
                        json.decodeFromString<VexLifeProdServiceContract.SettingsProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.SettingsPath,
                            ).body(),
                        )

                    assertEquals(
                        "en",
                        settings().replyLanguage,
                    )
                    assertEquals(
                        VexLifeLocalAsrSelection.WhisperBaseMultilingualModelRef,
                        projection().selectedModelRef,
                    )
                    assertTrue(
                        projection().composerOutputChoices
                            .single {
                                it.mode ==
                                    VexLifeLocalAsrComposerOutput.TranslateToEnglish
                            }
                            .supportedBySelectedModel,
                    )

                    val translatedOutput =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrComposerOutputPath,
                            """{"mode":"TRANSLATE_TO_ENGLISH"}""",
                        )
                    assertEquals(
                        200,
                        translatedOutput.statusCode(),
                        translatedOutput.body(),
                    )
                    assertEquals(
                        VexLifeLocalAsrComposerOutput.TranslateToEnglish,
                        projection().composerOutputMode,
                    )
                    assertFalse(
                        projection().options
                            .single {
                                it.modelRef ==
                                    VexLifeLocalAsrSelection.WhisperBaseEnglishModelRef
                            }
                            .controls
                            .any {
                                it.controlRef ==
                                    VexLifeLocalAsrModelsFamily.ControlUse
                            },
                        "English-only Base must not project Use while Whisper translation is active",
                    )

                    val fixedChinese =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrSpokenLanguagePath,
                            """{"mode":"FIXED","languageCode":"zh"}""",
                        )
                    assertEquals(
                        200,
                        fixedChinese.statusCode(),
                        fixedChinese.body(),
                    )
                    assertEquals(
                        "en",
                        settings().replyLanguage,
                    )
                    assertEquals(
                        VexLifeLocalAsrSpokenLanguage.Fixed,
                        projection().spokenLanguageMode,
                    )
                    assertEquals(
                        "zh",
                        projection().resolvedSpokenLanguageCode,
                    )

                    val staleEnglishHeader =
                        postWav(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrTranscribePath,
                            ByteArray(
                                44,
                            ),
                            language =
                                "en",
                        )
                    assertEquals(
                        400,
                        staleEnglishHeader.statusCode(),
                    )

                    val chineseAcceptedUntilProviderCurrentness =
                        postWav(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrTranscribePath,
                            ByteArray(
                                44,
                            ),
                            language =
                                "zh",
                        )
                    assertEquals(
                        409,
                        chineseAcceptedUntilProviderCurrentness.statusCode(),
                    )
                    assertTrue(
                        chineseAcceptedUntilProviderCurrentness.body()
                            .contains(
                                "LOCAL_ASR_NOT_CURRENT",
                            ),
                    )

                    val autoDetect =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrSpokenLanguagePath,
                            """{"mode":"AUTO_DETECT","languageCode":null}""",
                        )
                    assertEquals(
                        200,
                        autoDetect.statusCode(),
                        autoDetect.body(),
                    )
                    assertEquals(
                        "auto",
                        projection().resolvedSpokenLanguageCode,
                    )
                }

            assertTrue(
                Files.exists(
                    root.resolve(
                        "runtime/vexlife-prod/settings/local-asr.json",
                    ),
                ),
            )
            assertTrue(
                Files.exists(
                    root.resolve(
                        "runtime/vexlife-prod/settings/local-asr-spoken-language.json",
                    ),
                ),
            )
            assertTrue(
                Files.exists(
                    root.resolve(
                        "runtime/vexlife-prod/settings/local-asr-composer-output.json",
                    ),
                ),
            )
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun diagnosticsStringsAndPresentationFactsAreServedWithinTheirOwnership() {
        val root = Files.createTempDirectory("vexlife-prod-service-diagnostics-").toAbsolutePath().resolve("VexLife-Prod")
        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                )
                .use { service ->
                    val diagnostics = get(service.origin, VexLifeProdServiceContract.DiagnosticsPath)
                    assertEquals(200, diagnostics.statusCode(), diagnostics.body())
                    assertTrue(diagnostics.body().contains("\"state\":\"RECORDING\""))

                    val strings = get(service.origin, VexLifeProdServiceContract.WorkspaceStringsPath)
                    assertEquals(200, strings.statusCode(), strings.body())
                    assertTrue(strings.body().contains("workspace.heading.diagnostics"))

                    assertEquals(
                        204,
                        postJson(service.origin, VexLifeProdServiceContract.ChronologyPath, """{"fact":"BROWSER_PAGE_UNLOCATED","refs":{"previousHost":"vgong24.github.io"}}""").statusCode(),
                    )
                    // The presentation cannot report a fact it does not own.
                    assertEquals(
                        422,
                        postJson(service.origin, VexLifeProdServiceContract.ChronologyPath, """{"fact":"TURN_COMPLETED"}""").statusCode(),
                    )
                    val export = get(service.origin, VexLifeProdServiceContract.DiagnosticsExportPath)
                    assertEquals(200, export.statusCode())
                }
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun privateModeKeepsNothingButTheIntervalAndTheAgreedNote() {
        val root = Files.createTempDirectory("vexlife-prod-service-private-").toAbsolutePath().resolve("VexLife-Prod")
        val calls = mutableListOf<List<vexlife.companion.CompanionProviderMessage>>()
        val privateReasoning = "I **noticed** this only inside the private conversation."
        val completion =
            vexlife.continuity.VexLifePrivateConversation.Completion { messages ->
                calls += messages
                if (messages.first().content.startsWith("VEXLIFE_PRIVATE_NOTE/v1")) {
                    "Victor is nervous about Friday." to null
                } else {
                    "I hear you." to privateReasoning
                }
            }
        val secret = "something only for this private conversation"

        fun private(origin: String) =
            json.decodeFromString<VexLifeProdServiceContract.PrivateProjection>(get(origin, VexLifeProdServiceContract.PrivatePath).body())

        fun control(origin: String, ref: String) =
            postJson(
                origin,
                VexLifeProdServiceContract.PrivateControlPath,
                json.encodeToString(VexLifeProdServiceContract.PrivateControlRequest(ref, "request.vexlife-prod.private.${ref.lowercase()}")),
            )

        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("a private message must never become a canonical turn") },
                    memoryReader = { VexLifeMemoryContextFixture.current() },
                    privateCompletion = completion,
                )
                .use { service ->
                    assertEquals(VexLifePrivateModeFamily.StateKept, private(service.origin).state)
                    assertEquals(409, postJson(service.origin, VexLifeProdServiceContract.PrivateSendPath, json.encodeToString(VexLifeProdServiceContract.PrivateSendRequest("hi"))).statusCode())

                    assertEquals(200, control(service.origin, VexLifePrivateModeFamily.ControlBegin).statusCode())
                    assertEquals(409, control(service.origin, VexLifePrivateModeFamily.ControlBegin).statusCode(), "already private")

                    val canonical =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            json.encodeToString(VexLifeProdServiceContract.SendRequest(idempotencyKey = "send.private-guard", content = secret)),
                        )
                    assertEquals(409, canonical.statusCode(), "canonical Send is refused while private")

                    val afterSend =
                        json.decodeFromString<VexLifeProdServiceContract.PrivateProjection>(
                            postJson(service.origin, VexLifeProdServiceContract.PrivateSendPath, json.encodeToString(VexLifeProdServiceContract.PrivateSendRequest(secret))).body(),
                        )
                    assertEquals(listOf(secret), afterSend.exchanges.map { it.human })
                    assertEquals("I hear you.", afterSend.exchanges.single().vex)
                    assertEquals(privateReasoning, afterSend.exchanges.single().sealedHumanReasoning)
                    val system = calls.last().first().content
                    assertTrue(system.startsWith("VEXLIFE_PRIVATE_CONVERSATION/v1"))
                    assertTrue("VEXLIFE_CURRENT_MEMORY_CONTEXT/v1" in system, "Vex still knows what it knew")
                    assertTrue(
                        assertNotNull(VexLifeFoundationalFieldFixture.wholeKernel.systemContent) in system,
                        "a private conversation stands on the same foundational field",
                    )

                    val proposed =
                        json.decodeFromString<VexLifeProdServiceContract.PrivateProjection>(
                            postJson(service.origin, VexLifeProdServiceContract.PrivateNoteProposePath, "{}").body(),
                        )
                    assertEquals("Victor is nervous about Friday.", proposed.proposedNoteOrNull)
                    assertEquals(
                        400,
                        postJson(service.origin, VexLifeProdServiceContract.PrivateNoteKeepPath, json.encodeToString(VexLifeProdServiceContract.PrivateNoteKeepRequest("different words"))).statusCode(),
                        "only the exact proposed words can be kept",
                    )
                    postJson(service.origin, VexLifeProdServiceContract.PrivateNoteKeepPath, json.encodeToString(VexLifeProdServiceContract.PrivateNoteKeepRequest("Victor is nervous about Friday.")))

                    val ended = json.decodeFromString<VexLifeProdServiceContract.PrivateControlResult>(control(service.origin, VexLifePrivateModeFamily.ControlEnd).body())
                    assertEquals(VexLifePrivateModeFamily.StateKept, ended.private.state)
                    assertTrue(ended.private.exchanges.isEmpty())
                    val interval = ended.private.intervals.single()
                    assertEquals(1, interval.exchangeCount)
                    assertEquals(listOf("Victor is nervous about Friday."), interval.keptNotes)
                }

            val written = Files.walk(root).use { paths -> paths.filter { Files.isRegularFile(it) }.toList() }
            assertTrue(written.none { secret in Files.readString(it, Charsets.ISO_8859_1) }, "the private transcript is never written")
            assertTrue(
                written.none { privateReasoning in Files.readString(it, Charsets.ISO_8859_1) },
                "private sealed reasoning is never written",
            )
            assertTrue(written.any { it.toString().contains("private-intervals") })
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun foundationalFieldRouteShowsExactlyWhatVexIsGivenAndTheDepthBehindIt() {
        val parent = Files.createTempDirectory("vexlife-prod-service-foundational-").toAbsolutePath()
        val root = parent.resolve("VexLife-Prod")
        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "f".repeat(40),
                    setup = setup(root),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor { _, _ ->
                            error("reading the foundational field must not start a turn")
                        },
                )
                .use { service ->
                    val response = get(service.origin, VexLifeProdServiceContract.FoundationalFieldPath)
                    assertEquals(200, response.statusCode())
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.FoundationalFieldCurrentProjection>(
                            response.body(),
                        )
                    val shipped = VexLifeFoundationalFieldFixture.shipped
                    val whole = VexLifeFoundationalFieldFixture.wholeKernel

                    assertEquals(VexLifeProdServiceContract.FoundationalFieldSchema, projection.schemaVersion)
                    assertEquals(whole.systemContent, projection.kernelText)
                    assertEquals(
                        VexLifeFoundationalField.personalFoundationSeedText(
                            shipped,
                        ),
                        projection.personalFoundationSeedText,
                    )
                    assertFalse(
                        assertNotNull(
                            projection.personalFoundationSeedText,
                        ).contains(
                            VexLifeFoundationalField.ProviderHeader,
                        ),
                        "the editable personal seed must not copy the Product provider/source envelope",
                    )
                    assertEquals("CARRIED", projection.foundationalField.state)
                    assertEquals(shipped.body.version, projection.foundationalField.fieldVersion)
                    assertEquals(shipped.bodySha256, projection.foundationalField.bodySha256)
                    assertEquals(whole.evidence.systemMessageSha256, projection.foundationalField.systemMessageSha256)
                    assertNull(projection.unavailableDetail)
                    assertFalse(projection.foundationalField.effectAuthorityGranted)
                    assertFalse(projection.effectsPerformed)

                    // Every part is readable by ref with the depth no prompt carries.
                    assertEquals(shipped.body.modules.map { it.moduleRef }, projection.parts.map { it.moduleRef })
                    assertEquals(shipped.body.modules.map { it.kernel }, projection.parts.map { it.kernel })
                    assertEquals(shipped.body.modules.map { it.depth }, projection.parts.map { it.depth })
                    assertTrue(projection.parts.all { it.depth.isNotEmpty() && it.provenance.isNotBlank() })
                    assertEquals(
                        shipped.body.modules.map { it.standing.name },
                        projection.parts.map { it.standing },
                    )
                    assertEquals(shipped.body.sources.map { it.sourceRef }, projection.sources.map { it.sourceRef })
                    assertEquals(
                        shipped.body.unresolved.map { it.unresolvedRef },
                        projection.unresolved.map { it.unresolvedRef },
                    )
                    assertEquals(shipped.revisions.map { it.bodySha256 }, projection.revisions.map { it.bodySha256 })
                    assertEquals(shipped.bodySha256, projection.revisions.last().bodySha256)

                    assertEquals(
                        400,
                        postJson(service.origin, VexLifeProdServiceContract.FoundationalFieldPath, "{}").statusCode(),
                        "the field is read here, never written",
                    )
                    // No turn happened, so no completed turn claims to have received it.
                    val context =
                        json.decodeFromString<VexLifeProdServiceContract.ContextProjection>(
                            get(service.origin, VexLifeProdServiceContract.ContextPath).body(),
                        )
                    assertNull(context.promptContext)
                }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun memoryRouteTellsThePersonWhatVexIsActuallyGiven() {
        val root = Files.createTempDirectory("vexlife-prod-service-memory-").toAbsolutePath().resolve("VexLife-Prod")

        fun memory(reader: ((java.nio.file.Path) -> VexLifeMemoryContract.Context)?) =
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                    memoryReader = reader,
                )
                .use { service ->
                    val response = get(service.origin, VexLifeProdServiceContract.MemoryPath)
                    assertEquals(200, response.statusCode())
                    json.decodeFromString<VexLifeProdServiceContract.MemoryProjection>(response.body())
                }

        try {
            bootstrapHome(root)

            val fresh = memory(null)
            assertEquals(VexLifeMemoryFamily.StateNotFormed, fresh.state, "a fresh Home has no Daily Memory")
            assertFalse(fresh.effectsPerformed)

            val current = memory { VexLifeMemoryContextFixture.current() }
            assertEquals(VexLifeMemoryFamily.StateCurrent, current.state)
            assertEquals(
                "workspace.description.memory-current-one",
                current.display.detail.key,
            )

            val unreadable = memory { error("corrupt Score") }
            assertEquals(VexLifeMemoryFamily.StateUnreadable, unreadable.state)
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun visionRouteIsHeldWithoutOneVerifiedRuntime() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-vision-held-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "turn must not run during Vision projection",
                            )
                        },
                )
                .use {
                    service ->
                    val vision =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.VisionPath,
                        )
                    assertEquals(
                        200,
                        vision.statusCode(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.VisionProjection>(
                            vision.body(),
                        )
                    assertEquals(
                        "HELD",
                        projection.state,
                    )
                    assertFalse(
                        projection.routeReachable,
                    )
                    assertFalse(
                        projection.effectsPerformed,
                    )

                    val lookNow =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.VisionLookNowPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.VisionLookNowRequest(
                                    requestRef =
                                        "request.vexlife-prod.vision.held.001",
                                ),
                            ),
                        )
                    assertEquals(
                        409,
                        lookNow.statusCode(),
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun visionControlResolvesThroughTheFamilyAgainstFreshObservation() {
        val root = Files.createTempDirectory("vexlife-prod-service-vision-control-").toAbsolutePath().resolve("VexLife-Prod")
        var scopeState: String? = null
        var refuseEngage = false
        val commands = mutableListOf<String>()

        fun projection(state: String) =
            VexLifeProdServiceContract.VisionSelectedScopeProjection(
                schemaVersion = VexLifeProdServiceContract.VisionSelectedScopeProjectionSchema,
                scopeSessionRef = "session.macos-screen-selected-scope.product-service.control.001",
                state = state,
                selectedScopePresent = state == "ENGAGED",
                scopeIndicatorRequired = state == "ENGAGED",
                lookingIndicatorRequired = false,
                lookRequestRefOrNull = null,
                safetyAuthorizationRefOrNull = null,
                safetyBindingRefOrNull = null,
                safetyReceiptFingerprintOrNull = null,
                safetyObservedAtOrNull = null,
                holdReasonOrNull = null,
                endReasonOrNull = if (state == "ENDED") "EXPLICIT_STOP" else null,
                sensorActive = false,
                screenCaptureActive = false,
                screenCaptureAuthorized = false,
                captureExecutionAuthorized = false,
                requestReplayProtectionEstablished = false,
                captureExecutionRequiresSingleUseEffectReservation = true,
                activeObservation = false,
                rawBytesIncluded = false,
                rawRetentionAllowed = false,
                continuousCaptureAllowed = false,
                backgroundCaptureAllowed = false,
                visualModelInputAuthorized = false,
                memoryAccepted = false,
                trainingEligible = false,
                publicationEligible = false,
            )

        fun response(commandRef: String, commandType: String, error: String? = null) =
            VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse(
                schemaVersion = VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponseSchema,
                commandRef = commandRef,
                commandType = commandType,
                ok = error == null,
                projectionOrNull = if (error == null) scopeState?.let(::projection) else null,
                shutdownRequested = false,
                errorCodeOrNull = error,
            )

        val runtime =
            object : VexLifeVisionServiceRuntime {
                override fun project() = response("command.vexlife-prod.vision.project", "PROJECT")

                override fun engage(requestRef: String): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse {
                    commands += "ENGAGE"
                    if (refuseEngage) return response(requestRef, "ENGAGE", "USER_CANCELLED")
                    scopeState = "ENGAGED"
                    return response(requestRef, "ENGAGE")
                }

                override fun stop(requestRef: String): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse {
                    commands += "STOP"
                    scopeState = "ENDED"
                    return response(requestRef, "STOP")
                }

                override fun close() = Unit
            }

        fun control(service: VexLifeProdLocalService, controlRef: String, n: Int) =
            postJson(
                service.origin,
                VexLifeProdServiceContract.VisionControlPath,
                json.encodeToString(
                    VexLifeProdServiceContract.VisionControlRequest(
                        controlRef = controlRef,
                        requestRef = "request.vexlife-prod.vision.control.00$n",
                    ),
                ),
            )

        try {
            bootstrapHome(root)
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                    visionRuntime = runtime,
                )
                .use { service ->
                    val ready = json.decodeFromString<VexLifeProdServiceContract.VisionProjection>(get(service.origin, VexLifeProdServiceContract.VisionPath).body())
                    assertEquals("READY", ready.state)
                    assertEquals("ENGAGE", ready.display.primaryControlRef)

                    val engaged = control(service, "ENGAGE", 1)
                    assertEquals(200, engaged.statusCode())
                    val engagedResult = json.decodeFromString<VexLifeProdServiceContract.VisionControlResult>(engaged.body())
                    assertEquals(VexLifeProdServiceContract.VisionControlRealized, engagedResult.outcome)
                    assertEquals("ENGAGED", engagedResult.vision.state, "result carries the re-observed State")
                    assertEquals("STOP", engagedResult.vision.display.primaryControlRef)

                    val stale = control(service, "ENGAGE", 2)
                    assertEquals(409, stale.statusCode())
                    assertEquals(
                        VexLifeProdServiceContract.VisionControlNotLawfulNow,
                        json.decodeFromString<VexLifeProdServiceContract.VisionControlResult>(stale.body()).outcome,
                    )
                    assertEquals(listOf("ENGAGE"), commands, "an unlawful Control must not reach the runtime")

                    assertEquals(200, control(service, "STOP", 3).statusCode())
                    refuseEngage = true
                    val refused = json.decodeFromString<VexLifeProdServiceContract.VisionControlResult>(control(service, "ENGAGE", 4).body())
                    assertEquals(VexLifeProdServiceContract.VisionControlRuntimeRefused, refused.outcome)
                    assertEquals("USER_CANCELLED", refused.runtimeErrorCodeOrNull)
                    assertEquals("READY", refused.vision.state)
                    assertEquals(listOf("ENGAGE", "STOP", "ENGAGE"), commands)
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "a".repeat(40),
                    setup = setup(root),
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("no turn") },
                    visionRuntime = null,
                )
                .use { service ->
                    val held = json.decodeFromString<VexLifeProdServiceContract.VisionProjection>(get(service.origin, VexLifeProdServiceContract.VisionPath).body())
                    assertEquals("HELD", held.state)
                    assertFalse(held.routeReachable)
                    assertNull(held.display.primaryControlRef)
                    assertEquals(409, control(service, "ENGAGE", 5).statusCode())
                }
        } finally {
            root.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun visionRouteOwnsPersistentScopeCommandsAndHoldsLookNow() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-vision-persistent-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val engageRef =
            "request.vexlife-prod.vision.engage.001"
        val stopRef =
            "request.vexlife-prod.vision.stop.001"
        var projectCount =
            0
        var engageCount =
            0
        var stopCount =
            0
        var closeCount =
            0
        var currentProjection: VexLifeProdServiceContract.VisionSelectedScopeProjection? =
            null

        fun selectedScope(
            state: String,
        ): VexLifeProdServiceContract.VisionSelectedScopeProjection =
            VexLifeProdServiceContract.VisionSelectedScopeProjection(
                schemaVersion =
                    VexLifeProdServiceContract.VisionSelectedScopeProjectionSchema,
                scopeSessionRef =
                    "session.macos-screen-selected-scope.product-service.test.001",
                state = state,
                selectedScopePresent =
                    state ==
                        "ENGAGED",
                scopeIndicatorRequired =
                    state ==
                        "ENGAGED",
                lookingIndicatorRequired =
                    false,
                lookRequestRefOrNull = null,
                safetyAuthorizationRefOrNull = null,
                safetyBindingRefOrNull = null,
                safetyReceiptFingerprintOrNull = null,
                safetyObservedAtOrNull = null,
                holdReasonOrNull = null,
                endReasonOrNull =
                    if (
                        state ==
                            "ENDED"
                    ) {
                        "EXPLICIT_STOP"
                    } else {
                        null
                    },
                sensorActive = false,
                screenCaptureActive = false,
                screenCaptureAuthorized = false,
                captureExecutionAuthorized = false,
                requestReplayProtectionEstablished = false,
                captureExecutionRequiresSingleUseEffectReservation = true,
                activeObservation = false,
                rawBytesIncluded = false,
                rawRetentionAllowed = false,
                continuousCaptureAllowed = false,
                backgroundCaptureAllowed = false,
                visualModelInputAuthorized = false,
                memoryAccepted = false,
                trainingEligible = false,
                publicationEligible = false,
            )

        fun response(
            commandRef: String,
            commandType: String,
        ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse =
            VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse(
                schemaVersion =
                    VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponseSchema,
                commandRef = commandRef,
                commandType = commandType,
                ok = true,
                projectionOrNull = currentProjection,
                shutdownRequested = false,
                errorCodeOrNull = null,
            )

        val visionRuntime =
            object :
                VexLifeVisionServiceRuntime {
                override fun project(): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse {
                    projectCount +=
                        1
                    return response(
                        commandRef =
                            "command.vexlife-prod.vision.project." +
                                projectCount,
                        commandType = "PROJECT",
                    )
                }

                override fun engage(
                    requestRef: String,
                ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse {
                    engageCount +=
                        1
                    currentProjection =
                        selectedScope(
                            "ENGAGED",
                        )
                    return response(
                        commandRef = requestRef,
                        commandType = "ENGAGE",
                    )
                }

                override fun stop(
                    requestRef: String,
                ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse {
                    stopCount +=
                        1
                    currentProjection =
                        selectedScope(
                            "ENDED",
                        )
                    return response(
                        commandRef = requestRef,
                        commandType = "STOP",
                    )
                }

                override fun close() {
                    closeCount +=
                        1
                }
            }

        try {
            bootstrapHome(
                root,
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "turn must not run during Vision request",
                            )
                        },
                    visionRuntime = visionRuntime,
                )
                .use {
                    service ->
                    val vision =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.VisionPath,
                        )
                    assertEquals(
                        200,
                        vision.statusCode(),
                    )
                    val reachability =
                        json.decodeFromString<VexLifeProdServiceContract.VisionProjection>(
                            vision.body(),
                        )
                    assertEquals(
                        "READY",
                        reachability.state,
                    )
                    assertTrue(
                        reachability.routeReachable,
                    )

                    val before =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.VisionScopePath,
                        )
                    assertEquals(
                        200,
                        before.statusCode(),
                    )
                    val beforeProjection =
                        json.decodeFromString<VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse>(
                            before.body(),
                        )
                    assertEquals(
                        "PROJECT",
                        beforeProjection.commandType,
                    )
                    assertNull(
                        beforeProjection.projectionOrNull,
                    )

                    val engaged =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.VisionScopeEngagePath,
                            json.encodeToString(
                                VexLifeProdServiceContract.VisionScopeCommandRequest(
                                    requestRef = engageRef,
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        engaged.statusCode(),
                    )
                    val engagedResult =
                        json.decodeFromString<VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse>(
                            engaged.body(),
                        )
                    assertEquals(
                        "ENGAGED",
                        engagedResult.projectionOrNull
                            ?.state,
                    )
                    assertTrue(
                        requireNotNull(
                            engagedResult.projectionOrNull,
                        )
                            .scopeIndicatorRequired,
                    )
                    assertFalse(
                        requireNotNull(
                            engagedResult.projectionOrNull,
                        )
                            .screenCaptureActive,
                    )

                    val projected =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.VisionScopePath,
                        )
                    val projectedResult =
                        json.decodeFromString<VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse>(
                            projected.body(),
                        )
                    assertEquals(
                        "ENGAGED",
                        projectedResult.projectionOrNull
                            ?.state,
                    )

                    val lookNow =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.VisionLookNowPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.VisionLookNowRequest(
                                    requestRef =
                                        "request.vexlife-prod.vision.look.held.001",
                                ),
                            ),
                        )
                    assertEquals(
                        409,
                        lookNow.statusCode(),
                    )
                    val heldLook =
                        json.decodeFromString<VexLifeProdServiceContract.ErrorResponse>(
                            lookNow.body(),
                        )
                    assertEquals(
                        "VISION_LOOK_NOT_YET_ADMITTED_FROM_PERSISTENT_SCOPE",
                        heldLook.code,
                    )

                    val stopped =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.VisionScopeStopPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.VisionScopeCommandRequest(
                                    requestRef = stopRef,
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        stopped.statusCode(),
                    )
                    val stoppedResult =
                        json.decodeFromString<VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse>(
                            stopped.body(),
                        )
                    assertEquals(
                        "ENDED",
                        stoppedResult.projectionOrNull
                            ?.state,
                    )

                    // GET /api/v1/vision observes the selected scope through PROJECT (Family
                    // reconciliation), plus the two explicit GET /scope reads.
                    assertEquals(
                        3,
                        projectCount,
                    )
                    assertEquals(
                        1,
                        engageCount,
                    )
                    assertEquals(
                        1,
                        stopCount,
                    )
                }

            assertEquals(
                1,
                closeCount,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun memoryDreamRouteProjectsCurrentnessAndPerformsOneExplicitManualRun() {
        val parent = Files.createTempDirectory("vexlife-prod-service-dream-").toAbsolutePath()
        val root = parent.resolve("VexLife-Prod")
        var runCount = 0
        var currentHead: String? = null
        var currentStratum: String? = null
        var sourceConversationHead = "a".repeat(64)
        var scoreHead = "b".repeat(64)
        var scoreSourceConversationHead = sourceConversationHead

        fun projection(): VexLifeProdServiceContract.MemoryDreamProjection =
            VexLifeProdServiceContract.MemoryDreamProjection(
                schemaVersion = VexLifeProdServiceContract.MemoryDreamProjectionSchema,
                state =
                    if (scoreSourceConversationHead == sourceConversationHead) {
                        "SOURCE_FRONTIER_READY"
                    } else {
                        "SCORE_NOT_CAUGHT_UP"
                    },
                sourceConversationHeadSha256 = sourceConversationHead,
                sourceScoreHeadSha256 = scoreHead,
                scoreSourceConversationHeadSha256 = scoreSourceConversationHead,
                sourceSemanticAuthorityHeadSha256 = "c".repeat(64),
                currentDailyDreamHeadSha256 = currentHead,
                currentDailyStratumSha256 = currentStratum,
                currentDayRef = if (currentHead == null) null else "day.g03.000",
                currentDayIndex = if (currentHead == null) null else 0L,
                nextDayIndex = if (currentHead == null) 0L else 1L,
                activeStatementCount = 2,
                heldStatementCount = 1,
                openLoopCount = 1,
                effectsPerformed = false,
            )

        try {
            bootstrapHome(root)
            val dreamExecutor =
                object : VexLifeMemoryDreamServiceExecution {
                    override fun observe(): VexLifeProdServiceContract.MemoryDreamProjection =
                        projection()

                    override fun perform(
                        request: VexLifeProdServiceContract.MemoryDreamRunRequest,
                    ): VexLifeDailyMemoryDream.Result {
                        runCount += 1
                        assertEquals("authority.manual.g03.lived", request.restInvocationAuthorityRef)
                        assertEquals("a".repeat(64), request.expectedConversationHeadSha256)
                        assertEquals("b".repeat(64), request.expectedScoreHeadSha256)
                        assertNull(request.expectedDailyDreamHeadSha256)
                        currentHead = "d".repeat(64)
                        currentStratum = "e".repeat(64)
                        return VexLifeDailyMemoryDream.Result(
                            state = if (runCount == 1) "COMMITTED" else "IDEMPOTENT_REPLAY",
                            priorDailyDreamHeadSha256 = if (runCount == 1) null else requireNotNull(currentHead),
                            dailyDreamHeadSha256 = requireNotNull(currentHead),
                            dailyStratumSha256 = requireNotNull(currentStratum),
                            sourceConversationHeadSha256 = "a".repeat(64),
                            sourceScoreHeadSha256 = "b".repeat(64),
                            sourceSemanticAuthorityHeadSha256 = "c".repeat(64),
                            activeStatementRefs = listOf("statement.one", "statement.two"),
                            heldStatementRefs = listOf("statement.held"),
                            openLoopRefs = listOf("loop.one"),
                        )
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "f".repeat(40),
                    setup = setup(root),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor { _, _ ->
                            error("memory Dream route must not run a Companion turn")
                        },
                    dreamExecutor = dreamExecutor,
                )
                .use { service ->
                    val beforeResponse = get(service.origin, VexLifeProdServiceContract.MemoryDreamPath)
                    assertEquals(200, beforeResponse.statusCode())
                    val before =
                        json.decodeFromString<VexLifeProdServiceContract.MemoryDreamProjection>(
                            beforeResponse.body(),
                        )
                    assertNull(before.currentDailyDreamHeadSha256)
                    assertEquals(0L, before.nextDayIndex)
                    assertFalse(before.effectsPerformed)

                    val request =
                        VexLifeProdServiceContract.MemoryDreamRunRequest(
                            restInvocationAuthorityRef = "authority.manual.g03.lived",
                            dayRef = "day.g03.000",
                            dayIndex = 0,
                            calendarDateRef = "2026-11-10",
                            timeZoneRef = "America/Los_Angeles",
                            observedAt = "2026-11-10T08:00:00Z",
                            expectedConversationHeadSha256 = "a".repeat(64),
                            expectedScoreHeadSha256 = "b".repeat(64),
                            expectedDailyDreamHeadSha256 = null,
                        )
                    val runResponse =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.MemoryDreamPath,
                            json.encodeToString(request),
                        )
                    assertEquals(200, runResponse.statusCode())
                    val result =
                        json.decodeFromString<VexLifeProdServiceContract.MemoryDreamRunResponse>(
                            runResponse.body(),
                        )
                    assertEquals("COMMITTED", result.state)
                    assertEquals(1, runCount)
                    assertNull(result.before.currentDailyDreamHeadSha256)
                    assertEquals("d".repeat(64), result.after.currentDailyDreamHeadSha256)
                    assertEquals("e".repeat(64), result.after.currentDailyStratumSha256)
                    assertTrue(result.memoryFrontierMutationPerformed)
                    assertTrue(result.systemMemoryConsolidationPerformedNow)
                    assertFalse(result.modelCallPerformed)
                    assertFalse(result.rhythmLearned)
                    assertFalse(result.trainingRan)
                    assertFalse(result.modelWeightsChanged)
                    assertTrue(result.effectsPerformed)

                    sourceConversationHead = "1".repeat(64)
                    scoreHead = "2".repeat(64)
                    scoreSourceConversationHead = sourceConversationHead
                    val replayResponse =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.MemoryDreamPath,
                            json.encodeToString(request),
                        )
                    assertEquals(200, replayResponse.statusCode())
                    val replay =
                        json.decodeFromString<VexLifeProdServiceContract.MemoryDreamRunResponse>(
                            replayResponse.body(),
                        )
                    assertEquals("IDEMPOTENT_REPLAY", replay.state)
                    assertEquals(2, runCount)
                    assertEquals("1".repeat(64), replay.before.sourceConversationHeadSha256)
                    assertEquals("d".repeat(64), replay.after.currentDailyDreamHeadSha256)
                    assertFalse(replay.memoryFrontierMutationPerformed)
                    assertFalse(replay.systemMemoryConsolidationPerformedNow)
                    assertFalse(replay.effectsPerformed)
                }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }
    @Test
    fun historicalCanonicalHeadProjectsWithoutInventingProdPromptEvidence() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-historical-context-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val store =
                DirectConversationStore(
                    root,
                )
            var expectedHeadSha256 =
                ""
            var expectedContextPath =
                ""

            store.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.historical-context",
                        requestMessageRef =
                            "message.self-development.human.historical-context",
                        content =
                            "Historical request",
                        formedAt =
                            Instant.parse(
                                "2026-11-06T23:30:00Z",
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.historical-context",
                        content =
                            "Historical response",
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.model-runtime.historical-context",
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.model-runtime-invocation.historical-context",
                        formedAt =
                            Instant.parse(
                                "2026-11-06T23:30:01Z",
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome =
                            root,
                        request =
                            request,
                        response =
                            response,
                        formedAt =
                            Instant.parse(
                                "2026-11-06T23:30:02Z",
                            ),
                    )
                val head =
                    commitCompletedTurn(
                        request =
                            request,
                        response =
                            response,
                        contextSha256 =
                            context.sha256,
                        formedAt =
                            Instant.parse(
                                "2026-11-06T23:30:03Z",
                            ),
                    )
                expectedHeadSha256 =
                    head.conversationHeadSha256
                expectedContextPath =
                    head.contextPath
            }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "d".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "historical Context GET must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    val response =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ContextPath,
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.ContextProjection>(
                            response.body(),
                        )
                    assertEquals(
                        expectedHeadSha256,
                        projection.currentConversationHeadSha256,
                    )
                    assertEquals(
                        "turn.self-development.historical-context",
                        projection.turnRef,
                    )
                    assertEquals(
                        expectedContextPath,
                        projection.contextPath,
                    )
                    assertNull(
                        projection.promptContext,
                    )
                    assertFalse(
                        projection.effectsPerformed,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun newerDurablePromptReceiptHoldsOnlyContextProjection() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-newer-context-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val turnRef =
            "turn.self-development.newer-context"
        val evidenceRef =
            "evidence.vexlife-prod.turn-runtime." +
                "e".repeat(
                    32,
                )

        try {
            bootstrapHome(
                root,
            )
            val store =
                DirectConversationStore(
                    root,
                )
            var expectedHeadSha256 =
                ""
            var expectedContextPath =
                ""

            store.withWriterLease {
                val request =
                    beginRequest(
                        turnRef =
                            turnRef,
                        requestMessageRef =
                            "message.self-development.human.newer-context",
                        content =
                            "Newer Context request",
                        formedAt =
                            Instant.parse(
                                "2026-11-18T12:00:00Z",
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.newer-context",
                        content =
                            "Newer Context response",
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.model-runtime.newer-context",
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.model-runtime-invocation.newer-context",
                        formedAt =
                            Instant.parse(
                                "2026-11-18T12:00:01Z",
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome =
                            root,
                        request =
                            request,
                        response =
                            response,
                        formedAt =
                            Instant.parse(
                                "2026-11-18T12:00:02Z",
                            ),
                    )
                val contextPath =
                    root.resolve(
                        context.relativePath,
                    )
                val historical =
                    json.decodeFromString<VexLifeConversationContract.Context>(
                        Files.readString(
                            contextPath,
                        ),
                    )
                val contextCore =
                    VexLifeConversationContract.ContextCore(
                        schemaVersion =
                            historical.schemaVersion,
                        homeRef =
                            historical.homeRef,
                        deviceRef =
                            historical.deviceRef,
                        companionLineageRef =
                            historical.companionLineageRef,
                        instanceRef =
                            historical.instanceRef,
                        threadRef =
                            historical.threadRef,
                        turnRef =
                            historical.turnRef,
                        contextSourceRefs =
                            listOf(
                                evidenceRef,
                                request.eventRef,
                                response.eventRef,
                            ),
                        requestEventHash =
                            historical.requestEventHash,
                        responseEventHash =
                            historical.responseEventHash,
                        promptContextMaterializationReceipt =
                            historical.promptContextMaterializationReceipt,
                        privacyClass =
                            historical.privacyClass,
                        formedAt =
                            historical.formedAt,
                    )
                        .let(
                            VexLifeConversationContract::validateContextCore,
                        )
                val contextSha256 =
                    sha256(
                        VexContractJson.canonicalEncode(
                            contextCore,
                        ),
                    )
                val rebound =
                    VexLifeConversationContract.Context(
                        schemaVersion =
                            contextCore.schemaVersion,
                        homeRef =
                            contextCore.homeRef,
                        deviceRef =
                            contextCore.deviceRef,
                        companionLineageRef =
                            contextCore.companionLineageRef,
                        instanceRef =
                            contextCore.instanceRef,
                        threadRef =
                            contextCore.threadRef,
                        turnRef =
                            contextCore.turnRef,
                        contextSourceRefs =
                            contextCore.contextSourceRefs,
                        requestEventHash =
                            contextCore.requestEventHash,
                        responseEventHash =
                            contextCore.responseEventHash,
                        promptContextMaterializationReceipt =
                            contextCore.promptContextMaterializationReceipt,
                        privacyClass =
                            contextCore.privacyClass,
                        formedAt =
                            contextCore.formedAt,
                        serializedContextSha256 =
                            contextSha256,
                    )
                        .let(
                            VexLifeConversationContract::validateContext,
                        )
                Files.writeString(
                    contextPath,
                    VexContractJson.encode(
                        rebound,
                    ),
                )

                val head =
                    commitCompletedTurn(
                        request =
                            request,
                        response =
                            response,
                        contextSha256 =
                            contextSha256,
                        formedAt =
                            Instant.parse(
                                "2026-11-18T12:00:03Z",
                            ),
                    )
                expectedHeadSha256 =
                    head.conversationHeadSha256
                expectedContextPath =
                    head.contextPath
            }

            val evidenceDirectory =
                root.resolve(
                    "runtime/vexlife-prod/turn-evidence",
                )
            Files.createDirectories(
                evidenceDirectory,
            )
            Files.writeString(
                evidenceDirectory.resolve(
                    "$turnRef.json",
                ),
                """
                {
                  "schemaVersion": "${DirectTurnContextStore.RuntimeEvidenceSchema}",
                  "truthClass": "PRODUCT_RUNTIME_TURN_EVIDENCE",
                  "turnRef": "$turnRef",
                  "evidenceRef": "$evidenceRef",
                  "promptContext": {
                    "schemaVersion": "vexlife-prod.direct-prompt-materialization-receipt/v12",
                    "contextProfileRef": "profile.vexlife.context.product-default"
                  }
                }
                """.trimIndent(),
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "d".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "held Context GET must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    val contextResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ContextPath,
                        )
                    assertEquals(
                        200,
                        contextResponse.statusCode(),
                        contextResponse.body(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.ContextProjection>(
                            contextResponse.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ContextStateHeldUnsupportedDurablePromptReceipt,
                        projection.state,
                    )
                    assertEquals(
                        expectedHeadSha256,
                        projection.currentConversationHeadSha256,
                    )
                    assertEquals(
                        turnRef,
                        projection.turnRef,
                    )
                    assertEquals(
                        expectedContextPath,
                        projection.contextPath,
                    )
                    assertNull(
                        projection.promptContext,
                    )
                    assertEquals(
                        VexLifeProdServiceContract.ContextHeldReasonPromptReceiptSchemaUnsupported,
                        projection.heldReason,
                    )
                    assertEquals(
                        "vexlife-prod.direct-prompt-materialization-receipt/v12",
                        projection.durablePromptReceiptSchema,
                    )
                    assertFalse(
                        contextResponse.body()
                            .contains(
                                "REQUEST_JSON_INVALID",
                            ),
                    )

                    val conversationResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationPath,
                        )
                    assertEquals(
                        200,
                        conversationResponse.statusCode(),
                        conversationResponse.body(),
                    )
                    val conversation =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationProjection>(
                            conversationResponse.body(),
                        )
                    assertEquals(
                        expectedHeadSha256,
                        conversation.currentConversationHeadSha256,
                    )
                    assertEquals(
                        2,
                        conversation.messages.size,
                    )

                    val modelsResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ModelsPath,
                        )
                    assertEquals(
                        200,
                        modelsResponse.statusCode(),
                        modelsResponse.body(),
                    )
                    val models =
                        json.decodeFromString<vexlife.model.VexLifeModels.Projection>(
                            modelsResponse.body(),
                        )
                    assertTrue(
                        models.models.isNotEmpty(),
                    )

                    val diagnosticsResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.DiagnosticsPath,
                        )
                    assertEquals(
                        200,
                        diagnosticsResponse.statusCode(),
                        diagnosticsResponse.body(),
                    )
                    val diagnostics =
                        json.decodeFromString<vexlife.diagnostics.VexLifeDiagnostics.Projection>(
                            diagnosticsResponse.body(),
                        )
                    assertEquals(
                        "RECORDING",
                        diagnostics.state,
                    )
                    assertTrue(
                        diagnostics.display.controls.isNotEmpty(),
                    )

                    val localAsrResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.LocalAsrPath,
                        )
                    assertEquals(
                        200,
                        localAsrResponse.statusCode(),
                        localAsrResponse.body(),
                    )
                    val localAsr =
                        json.decodeFromString<VexLifeProdServiceContract.LocalAsrProjection>(
                            localAsrResponse.body(),
                        )
                    assertTrue(
                        localAsr.options.isNotEmpty(),
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun sendDelegatesToCanonicalTurnAndDuplicateAttemptDoesNotCallProviderTwice() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-send-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val setup =
                setup(
                    root,
                )
            val transport =
                DirectCompanionConnection.Transport {
                    providerCalls +=
                        1
                    DirectCompanionConnection.HttpResult(
                        status = 200,
                        body =
                            """
                            {
                              "model": "default_model",
                              "choices": [
                                {
                                  "finish_reason": "stop",
                                  "message": {
                                    "role": "assistant",
                                    "content": "Hello from Vex.",
                                    "reasoning": "ephemeral service reasoning"
                                  }
                                }
                              ]
                            }
                            """.trimIndent(),
                    )
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "b".repeat(
                        40,
                    ),
                    setup = setup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            currentSetup,
                            intent,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = currentSetup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        now = {
                                            Instant.parse(
                                                "2026-11-05T12:31:00Z",
                                            )
                                        },
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val request =
                        VexLifeProdServiceContract.SendRequest(
                            idempotencyKey = "send.vexlife.browser.service.001",
                            content = "Hello Vex",
                            browserContext =
                                VexLifeProdServiceContract.BrowserContextInput(
                                    pageUrl = VexLifeProdBrowserContract.InitialPageUrl,
                                    title = "Vextreme Terrain",
                                    text = "Current direct-contact terrain context",
                                    capture = VexLifeProdBrowserContract.CaptureRendered,
                                ),
                        )
                    val body =
                        json.encodeToString(
                            request,
                        )

                    val first =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            body,
                        )
                    assertEquals(
                        200,
                        first.statusCode(),
                    )
                    val firstResult =
                        json.decodeFromString<VexLifeProdServiceContract.SendResponse>(
                            first.body(),
                        )
                    assertEquals(
                        "TURN_COMPLETED",
                        firstResult.state,
                    )
                    assertEquals(
                        "Hello from Vex.",
                        firstResult.content,
                    )
                    assertFalse(
                        firstResult.recoveredCompletedTurn,
                    )
                    assertTrue(
                        firstResult.actualHttpCallPerformedNow,
                    )
                    assertEquals(
                        "PRESENT_EPHEMERAL",
                        firstResult.humanReasoning.state,
                    )
                    assertEquals(
                        "ephemeral service reasoning",
                        firstResult.humanReasoning.text,
                    )
                    assertFalse(
                        firstResult.humanReasoning.persisted,
                    )
                    assertEquals(
                        "ephemeral service reasoning".length,
                        firstResult.humanReasoning.characterCount,
                    )
                    assertTrue(
                        firstResult.promptContext.browserContextIncluded,
                    )
                    assertEquals(
                        VexLifeProdBrowserContract.InitialPageUrl,
                        firstResult.promptContext.browserPageUrl,
                    )
                    assertEquals(
                        VexLifeProdBrowserContract.CaptureRendered,
                        firstResult.promptContext.browserContextCapture,
                    )
                    assertEquals(
                        "Current direct-contact terrain context".length,
                        firstResult.promptContext.browserContextCharacters,
                    )
                    assertTrue(
                        firstResult.promptContext.browserContextRef
                            ?.startsWith(
                                "browser-context.vexlife-prod.",
                            ) ==
                            true,
                    )
                    assertTrue(
                        firstResult.promptContext.capabilityFrameIncluded,
                    )
                    val firstCapabilityFrame =
                        assertNotNull(
                            firstResult.promptContext.capabilityFrame,
                        )
                    assertTrue(
                        firstCapabilityFrame.availableCapabilityRefs.contains(
                            "capability.vexlife.companion.local-inference",
                        ),
                    )
                    assertTrue(
                        firstCapabilityFrame.availableCapabilityRefs.contains(
                            "capability.vexlife.context.browser-current",
                        ),
                    )
                    assertTrue(
                        firstCapabilityFrame.heldCapabilityRefs.contains(
                            "capability.vexlife.context.working-continuity",
                        ),
                    )
                    assertFalse(
                        firstCapabilityFrame.effectAuthorityGranted,
                    )
                    val firstField = assertNotNull(firstResult.promptContext.foundationalField)
                    assertEquals("CARRIED", firstField.state)
                    assertEquals(
                        VexLifeFoundationalFieldFixture.shipped.bodySha256,
                        firstField.bodySha256,
                    )
                    assertEquals(
                        VexLifeFoundationalFieldFixture.shipped.body.modules.map { it.moduleRef },
                        firstField.carriedModules.map { it.moduleRef },
                    )
                    assertTrue(firstField.omittedModuleRefs.isEmpty())
                    assertFalse(firstField.effectAuthorityGranted)
                    assertEquals(
                        1,
                        providerCalls,
                    )

                    val projectionResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ConversationPath,
                        )
                    val projection =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationProjection>(
                            projectionResponse.body(),
                        )
                    assertEquals(
                        listOf(
                            "human",
                            "vex",
                        ),
                        projection.messages.map {
                            it.role
                        },
                    )
                    assertEquals(
                        listOf(
                            "Hello Vex",
                            "Hello from Vex.",
                        ),
                        projection.messages.map {
                            it.content
                        },
                    )
                    assertEquals(
                        firstResult.currentConversationHeadSha256,
                        projection.currentConversationHeadSha256,
                    )
                    assertFalse(
                        projectionResponse.body()
                            .contains(
                                "ephemeral service reasoning",
                            ),
                        "canonical Conversation projection must not expose raw reasoning",
                    )

                    val contextResponse =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ContextPath,
                        )
                    assertEquals(
                        200,
                        contextResponse.statusCode(),
                    )
                    val currentContext =
                        json.decodeFromString<VexLifeProdServiceContract.ContextProjection>(
                            contextResponse.body(),
                        )
                    assertEquals(
                        firstResult.currentConversationHeadSha256,
                        currentContext.currentConversationHeadSha256,
                    )
                    assertEquals(
                        firstResult.turnRef,
                        currentContext.turnRef,
                    )
                    assertEquals(
                        firstResult.contextPath,
                        currentContext.contextPath,
                    )
                    val currentPrompt =
                        assertNotNull(
                            currentContext.promptContext,
                        )
                    assertEquals(
                        firstResult.promptContext.receiptRef,
                        currentPrompt.receiptRef,
                    )
                    assertEquals(
                        firstResult.promptContext.capabilityFrame,
                        currentPrompt.capabilityFrame,
                    )
                    // The read side reports the completed turn's durable field evidence.
                    assertEquals(firstField, currentPrompt.foundationalField)
                    assertFalse(
                        currentContext.effectsPerformed,
                    )

                    val duplicate =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            body,
                        )
                    assertEquals(
                        200,
                        duplicate.statusCode(),
                    )
                    val duplicateResult =
                        json.decodeFromString<VexLifeProdServiceContract.SendResponse>(
                            duplicate.body(),
                        )
                    assertTrue(
                        duplicateResult.recoveredCompletedTurn,
                    )
                    assertFalse(
                        duplicateResult.actualHttpCallPerformedNow,
                    )
                    assertEquals(
                        "UNAVAILABLE_AFTER_IDEMPOTENT_RECOVERY",
                        duplicateResult.humanReasoning.state,
                    )
                    assertNull(
                        duplicateResult.humanReasoning.text,
                    )
                    assertFalse(
                        duplicateResult.humanReasoning.persisted,
                    )
                    assertEquals(
                        firstResult.humanReasoning.contentSha256,
                        duplicateResult.humanReasoning.contentSha256,
                    )
                    assertEquals(
                        firstResult.humanReasoning.characterCount,
                        duplicateResult.humanReasoning.characterCount,
                    )
                    assertEquals(
                        firstResult.currentConversationHeadSha256,
                        duplicateResult.currentConversationHeadSha256,
                    )
                    assertEquals(firstField, duplicateResult.promptContext.foundationalField)
                    assertEquals(
                        1,
                        providerCalls,
                    )

                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun unknownSendFieldsFailBeforeTurnEffect() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-strict-json-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var turns =
            0

        try {
            bootstrapHome(
                root,
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "c".repeat(
                        40,
                    ),
                    setup = setup(
                        root,
                    ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            turns +=
                                1
                            error(
                                "turn must not run for invalid wire input",
                            )
                        },
                )
                .use {
                    service ->
                    val response =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            """
                            {
                              "idempotencyKey": "send.vexlife.browser.service.bad",
                              "content": "Hello",
                              "endpoint": "http://example.com"
                            }
                            """.trimIndent(),
                        )

                    assertEquals(
                        400,
                        response.statusCode(),
                    )
                    assertEquals(
                        0,
                        turns,
                    )
                    val error =
                        json.decodeFromString<VexLifeProdServiceContract.ErrorResponse>(
                            response.body(),
                        )
                    assertEquals(
                        "REQUEST_JSON_INVALID",
                        error.code,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun duplicateWithoutReasoningRemainsAbsentInsteadOfClaimingLostRawValue() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-no-reasoning-duplicate-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val setup =
                setup(
                    root,
                )
            val transport =
                DirectCompanionConnection.Transport {
                    providerCalls +=
                        1
                    DirectCompanionConnection.HttpResult(
                        status = 200,
                        body =
                            """
                            {
                              "model": "default_model",
                              "choices": [
                                {
                                  "message": {
                                    "role": "assistant",
                                    "content": "No reasoning field here."
                                  }
                                }
                              ]
                            }
                            """.trimIndent(),
                    )
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "e".repeat(
                        40,
                    ),
                    setup = setup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            currentSetup,
                            intent,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = currentSetup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val request =
                        VexLifeProdServiceContract.SendRequest(
                            idempotencyKey =
                                "send.vexlife.browser.service.no-reasoning",
                            content =
                                "Answer without reasoning",
                        )
                    val body =
                        json.encodeToString(
                            request,
                        )

                    val first =
                        json.decodeFromString<VexLifeProdServiceContract.SendResponse>(
                            postJson(
                                service.origin,
                                VexLifeProdServiceContract.ConversationSendPath,
                                body,
                            )
                                .body(),
                        )
                    assertEquals(
                        "ABSENT",
                        first.humanReasoning.state,
                    )
                    assertNull(
                        first.humanReasoning.text,
                    )
                    assertNull(
                        first.humanReasoning.contentSha256,
                    )
                    assertEquals(
                        0,
                        first.humanReasoning.characterCount,
                    )

                    val duplicate =
                        json.decodeFromString<VexLifeProdServiceContract.SendResponse>(
                            postJson(
                                service.origin,
                                VexLifeProdServiceContract.ConversationSendPath,
                                body,
                            )
                                .body(),
                        )
                    assertTrue(
                        duplicate.recoveredCompletedTurn,
                    )
                    assertEquals(
                        "ABSENT",
                        duplicate.humanReasoning.state,
                    )
                    assertNull(
                        duplicate.humanReasoning.text,
                    )
                    assertNull(
                        duplicate.humanReasoning.contentSha256,
                    )
                    assertEquals(
                        0,
                        duplicate.humanReasoning.characterCount,
                    )
                    assertEquals(
                        1,
                        providerCalls,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }


    private fun readCrlfLine(
        input: java.io.InputStream,
    ): String {
        val bytes =
            ByteArrayOutputStream()
        while (
            true
        ) {
            val value =
                input.read()
            require(
                value >=
                    0,
            ) {
                "unexpected EOF while reading HTTP line"
            }
            if (
                value ==
                    '\r'.code
            ) {
                require(
                    input.read() ==
                        '\n'.code,
                ) {
                    "HTTP line must end with CRLF"
                }
                return bytes.toString(
                    StandardCharsets.UTF_8,
                )
            }
            bytes.write(
                value,
            )
        }
    }

    @Test
    fun conversationTurnEventsUseRealSseFrameDelimiters() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-turn-events-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "7".repeat(
                            40,
                        ),
                    setup =
                        currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "turn-events framing test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    val origin =
                        URI(
                            service.origin,
                        )
                    Socket().use {
                        socket ->
                        socket.soTimeout =
                            2_000
                        socket.connect(
                            InetSocketAddress(
                                "127.0.0.1",
                                origin.port,
                            ),
                        )
                        val request =
                            "GET " +
                                VexLifeProdServiceContract.ConversationTurnEventsPath +
                                " HTTP/1.1\r\n" +
                                "Host: 127.0.0.1:" +
                                origin.port +
                                "\r\n" +
                                "Accept: text/event-stream\r\n" +
                                "Connection: close\r\n" +
                                "\r\n"
                        socket.getOutputStream()
                            .write(
                                request.toByteArray(
                                    StandardCharsets.US_ASCII,
                                ),
                            )
                        socket.getOutputStream()
                            .flush()

                        val input =
                            socket.getInputStream()
                        val status =
                            readCrlfLine(
                                input,
                            )
                        assertTrue(
                            status.contains(
                                " 200 ",
                            ),
                        )

                        var header =
                            readCrlfLine(
                                input,
                            )
                        while (
                            header.isNotEmpty()
                        ) {
                            header =
                                readCrlfLine(
                                    input,
                                )
                        }

                        val chunkSizeLine =
                            readCrlfLine(
                                input,
                            )
                        val chunkSize =
                            chunkSizeLine
                                .substringBefore(
                                    ';',
                                )
                                .trim()
                                .toInt(
                                    16,
                                )
                        assertTrue(
                            chunkSize >
                                0,
                        )
                        val payloadBytes =
                            input.readNBytes(
                                chunkSize,
                            )
                        assertEquals(
                            chunkSize,
                            payloadBytes.size,
                        )
                        assertEquals(
                            "",
                            readCrlfLine(
                                input,
                            ),
                            "HTTP chunk must close with CRLF",
                        )

                        val frame =
                            String(
                                payloadBytes,
                                StandardCharsets.UTF_8,
                            )
                        assertTrue(
                            frame.startsWith(
                                "data: ",
                            ),
                        )
                        assertTrue(
                            frame.endsWith(
                                "\n\n",
                            ),
                            "turn-state SSE must end with a real blank-line event delimiter",
                        )
                        assertFalse(
                            frame.endsWith(
                                "\\n\\n",
                            ),
                            "turn-state SSE must not serialize literal backslash-n text",
                        )

                        val projection =
                            json.decodeFromString<
                                VexLifeProdServiceContract.ConversationTurnProjection
                            >(
                                frame
                                    .removePrefix(
                                        "data: ",
                                    )
                                    .trimEnd(
                                        '\n',
                                    ),
                            )
                        assertEquals(
                            VexLifeConversationTurnFamily.StateReady,
                            projection.state,
                        )
                        assertEquals(
                            VexLifeConversationTurnFamily.ControlSend,
                            projection.display.primaryControlRef,
                        )
                    }
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun streamingSendProjectsLivePhasesReasoningAndAnswerBeforeCompletedEvent() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-stream-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )
            val transport =
                object :
                    DirectCompanionConnection.StreamingTransport {
                    override fun post(
                        call: DirectCompanionConnection.HttpCall,
                    ): DirectCompanionConnection.HttpResult =
                        error(
                            "stream test must use the provider stream",
                        )

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        providerCalls +=
                            1
                        onLine(
                            """data: {"model":"default_model","choices":[{"delta":{"role":"assistant","reasoning":"Compare "}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            """data: {"model":"default_model","choices":[{"delta":{"role":"assistant","reasoning":"carefully."}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            """data: {"model":"default_model","choices":[{"delta":{"role":"assistant","content":"Choose "}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            """data: {"model":"default_model","choices":[{"finish_reason":"stop","delta":{"role":"assistant","content":"A."}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            "data: [DONE]",
                        )
                        return DirectCompanionConnection.StreamingHttpResult(
                            status = 200,
                            responseBodySha256 = "f".repeat(
                                64,
                            ),
                        )
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "f".repeat(
                        40,
                    ),
                    setup = currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "event-stream request must not use bulk turn executor",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            setup,
                            intent,
                            observer,
                            cancellation,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = setup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                        now = {
                                            Instant.parse(
                                                "2026-11-10T04:45:00Z",
                                            )
                                        },
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val body =
                        json.encodeToString(
                            VexLifeProdServiceContract.SendRequest(
                                idempotencyKey = "send.vexlife.browser.streaming.001",
                                content = "Compare A and B",
                            ),
                        )
                    val response =
                        postEventStream(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            body,
                        )

                    assertEquals(
                        200,
                        response.statusCode(),
                    )
                    assertTrue(
                        response.headers()
                            .firstValue(
                                "content-type",
                            )
                            .orElse(
                                "",
                            )
                            .startsWith(
                                "text/event-stream",
                            ),
                    )
                    val stream =
                        response.body()
                    val checking =
                        stream.indexOf(
                            "\"phase\":\"CheckingRuntime\"",
                        )
                    val generating =
                        stream.indexOf(
                            "\"phase\":\"Generating\"",
                        )
                    val reasoning =
                        stream.indexOf(
                            "\"type\":\"REASONING_DELTA\"",
                        )
                    val content =
                        stream.indexOf(
                            "\"type\":\"CONTENT_DELTA\"",
                        )
                    val completed =
                        stream.indexOf(
                            "\"type\":\"COMPLETED\"",
                        )

                    assertTrue(
                        checking >=
                            0,
                    )
                    assertTrue(
                        generating >
                            checking,
                    )
                    assertTrue(
                        reasoning >
                            generating,
                    )
                    assertTrue(
                        content >
                            reasoning,
                    )
                    assertTrue(
                        completed >
                            content,
                    )
                    assertTrue(
                        stream.contains(
                            "data: [DONE]",
                        ),
                    )
                    assertEquals(
                        1,
                        providerCalls,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun personCanCancelOneActiveStreamingSendWithoutStoppingTheService() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-cancel-",
            ).toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val providerEntered =
            CountDownLatch(
                1,
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )
            val transport =
                object :
                    DirectCompanionConnection.StreamingTransport {
                    override fun post(
                        call: DirectCompanionConnection.HttpCall,
                    ): DirectCompanionConnection.HttpResult =
                        error(
                            "cancel test must use provider streaming",
                        )

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        providerCalls +=
                            1
                        providerEntered.countDown()
                        while (
                            true
                        ) {
                            call.cancellation?.checkpoint()
                            try {
                                Thread.sleep(
                                    25,
                                )
                            } catch (
                                _: InterruptedException,
                            ) {
                                Thread.currentThread().interrupt()
                                call.cancellation?.checkpoint()
                                error(
                                    "provider wait interrupted without cancellation",
                                )
                            }
                        }
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "f".repeat(
                            40,
                        ),
                    setup = currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "event-stream cancel test must not use bulk executor",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            setup,
                            intent,
                            observer,
                            cancellation,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = setup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                        now = {
                                            Instant.parse(
                                                "2026-11-17T08:00:00Z",
                                            )
                                        },
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val idempotencyKey =
                        "send.vexlife.browser.cancel.001"
                    val ready =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateReady,
                        ready.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlSend,
                        ready.display.primaryControlRef,
                    )

                    val sendRequest =
                        HttpRequest
                            .newBuilder(
                                URI(
                                    service.origin +
                                        VexLifeProdServiceContract.ConversationSendPath,
                                ),
                            )
                            .header(
                                "accept",
                                "text/event-stream",
                            )
                            .header(
                                "content-type",
                                "application/json",
                            )
                            .POST(
                                HttpRequest.BodyPublishers.ofString(
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey = idempotencyKey,
                                            content = "Keep working until I ask you to stop.",
                                        ),
                                    ),
                                    StandardCharsets.UTF_8,
                                ),
                            )
                            .build()
                    val send =
                        client.sendAsync(
                            sendRequest,
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )

                    assertTrue(
                        providerEntered.await(
                            5,
                            TimeUnit.SECONDS,
                        ),
                        "provider stage never became active",
                    )

                    val active =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateActive,
                        active.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlStop,
                        active.display.primaryControlRef,
                    )
                    assertEquals(
                        idempotencyKey,
                        active.display.targetAttemptRef,
                    )

                    val cancel =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationCancelPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.ConversationCancelRequest(
                                    attemptRef = idempotencyKey,
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        cancel.statusCode(),
                    )
                    val cancelResult =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationCancelResponse>(
                            cancel.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationControlOutcome.REALIZED,
                        cancelResult.outcome,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlStop,
                        cancelResult.controlRef,
                    )
                    assertEquals(
                        idempotencyKey,
                        cancelResult.attemptRef,
                    )
                    assertTrue(
                        cancelResult.turn.state in
                            setOf(
                                VexLifeConversationTurnFamily.StateCancelling,
                                VexLifeConversationTurnFamily.StateReady,
                            ),
                        "fresh post-cancel observation is either still Cancelling or already Ready",
                    )
                    if (
                        cancelResult.turn.state ==
                            VexLifeConversationTurnFamily.StateCancelling
                    ) {
                        assertTrue(
                            cancelResult.turn.display.cancelling,
                        )
                    }
                    assertTrue(
                        cancelResult.effectsPerformed,
                    )

                    val stream =
                        send.get(
                            5,
                            TimeUnit.SECONDS,
                        )
                    assertEquals(
                        200,
                        stream.statusCode(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "\"type\":\"FAILED\"",
                            ),
                        stream.body(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                DirectCompanionTurn.FailureCancelledByPerson,
                            ),
                        stream.body(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "data: [DONE]",
                            ),
                        "cancelled stream must still deliver its terminal presentation boundary",
                    )
                    assertEquals(
                        1,
                        providerCalls,
                    )

                    val readyAgain =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateReady,
                        readyAgain.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlSend,
                        readyAgain.display.primaryControlRef,
                    )

                    val after =
                        DirectConversationStore(
                            root,
                        ).current()
                    assertEquals(
                        1,
                        after.events.size,
                        "accepted human request remains durable after cancellation",
                    )
                    assertEquals(
                        1,
                        after.abandonedAttempts.size,
                    )
                    assertEquals(
                        "Keep working until I ask you to stop.",
                        after.abandonedAttempts
                            .single()
                            .requestEvent
                            .content,
                    )
                    assertNull(
                        after.abandonedAttempts
                            .single()
                            .responseEventOrNull,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }


    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_ARRIVES_AFTER_COMPLETION,
    )
    @Test
    fun lateStopAfterCompletedStreamingSendIsRefusedWithoutAnotherTurnEffect() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-late-stop-",
            ).toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )
            val transport =
                object :
                    DirectCompanionConnection.StreamingTransport {
                    override fun post(
                        call: DirectCompanionConnection.HttpCall,
                    ): DirectCompanionConnection.HttpResult =
                        error(
                            "late-Stop route must use provider streaming",
                        )

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        providerCalls +=
                            1
                        onLine(
                            """data: {"model":"default_model","choices":[{"delta":{"role":"assistant","reasoning":"Finish "}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            """data: {"model":"default_model","choices":[{"finish_reason":"stop","delta":{"role":"assistant","content":"Completed response."}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            "data: [DONE]",
                        )
                        return DirectCompanionConnection.StreamingHttpResult(
                            status = 200,
                            responseBodySha256 = "e".repeat(
                                64,
                            ),
                        )
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "e".repeat(
                        40,
                    ),
                    setup = currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "late-Stop event-stream route must not use bulk executor",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            setup,
                            intent,
                            observer,
                            cancellation,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = setup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                        now = {
                                            Instant.parse(
                                                "2026-12-03T21:30:00Z",
                                            )
                                        },
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val idempotencyKey =
                        "send.vexlife.browser.late-stop.001"
                    val body =
                        json.encodeToString(
                            VexLifeProdServiceContract.SendRequest(
                                idempotencyKey = idempotencyKey,
                                content = "Complete before I press the stale Stop.",
                            ),
                        )

                    val stream =
                        postEventStream(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            body,
                        )
                    assertEquals(
                        200,
                        stream.statusCode(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "\"type\":\"COMPLETED\"",
                            ),
                        stream.body(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "data: [DONE]",
                            ),
                    )

                    val ready =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateReady,
                        ready.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlSend,
                        ready.display.primaryControlRef,
                    )

                    val cancel =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationCancelPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.ConversationCancelRequest(
                                    attemptRef = idempotencyKey,
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        cancel.statusCode(),
                    )
                    val cancelResult =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationCancelResponse>(
                            cancel.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationControlOutcome.NOT_LAWFUL_NOW,
                        cancelResult.outcome,
                    )
                    assertFalse(
                        cancelResult.effectsPerformed,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateReady,
                        cancelResult.turn.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlSend,
                        cancelResult.turn.display.primaryControlRef,
                    )
                    assertEquals(
                        1,
                        providerCalls,
                    )

                    val after =
                        DirectConversationStore(
                            root,
                        ).current()
                    assertEquals(
                        listOf(
                            VexLifeConversationContract.RequestKind,
                            VexLifeConversationContract.ResponseKind,
                        ),
                        after.events.map {
                            it.eventKind
                        },
                    )
                    assertEquals(
                        "Completed response.",
                        after.events.last().content,
                    )
                    assertTrue(
                        after.abandonedAttempts.isEmpty(),
                        "late Stop must not convert an already-completed turn into an abandoned attempt",
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED,
        DirectPersonalCompanionExperienceEdge.COMPLETION_WINS_AFTER_STOP,
    )
    @Test
    fun completionWinsWhenStopArrivesAfterCanonicalCommitBeforeServiceRetires() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-completion-wins-after-stop-",
            ).toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val canonicalCommitted =
            CountDownLatch(
                1,
            )
        val releaseCompletedTurn =
            CountDownLatch(
                1,
            )
        var providerCalls =
            0

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )
            val transport =
                object :
                    DirectCompanionConnection.StreamingTransport {
                    override fun post(
                        call: DirectCompanionConnection.HttpCall,
                    ): DirectCompanionConnection.HttpResult =
                        error(
                            "completion-wins route must use provider streaming",
                        )

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        providerCalls +=
                            1
                        onLine(
                            """data: {"model":"default_model","choices":[{"delta":{"role":"assistant","reasoning":"Already "}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            """data: {"model":"default_model","choices":[{"finish_reason":"stop","delta":{"role":"assistant","content":"Completion won."}}]}""",
                        )
                        onLine(
                            "",
                        )
                        onLine(
                            "data: [DONE]",
                        )
                        return DirectCompanionConnection.StreamingHttpResult(
                            status = 200,
                            responseBodySha256 = "d".repeat(
                                64,
                            ),
                        )
                    }
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "d".repeat(
                        40,
                    ),
                    setup = currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "completion-wins event-stream route must not use bulk executor",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            setup,
                            intent,
                            observer,
                            cancellation,
                            ->
                            DirectCompanionTurn.performWithHooks(
                                setup = setup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                        now = {
                                            Instant.parse(
                                                "2026-12-03T21:35:00Z",
                                            )
                                        },
                                        commitWorkingContinuity = {
                                            _,
                                            _,
                                            _,
                                            _,
                                            ->
                                            canonicalCommitted.countDown()
                                            try {
                                                releaseCompletedTurn.await(
                                                    5,
                                                    TimeUnit.SECONDS,
                                                )
                                            } catch (
                                                _: InterruptedException,
                                            ) {
                                                Thread.currentThread()
                                                    .interrupt()
                                            }
                                        },
                                    ),
                            )
                        },
                )
                .use {
                    service ->
                    val idempotencyKey =
                        "send.vexlife.browser.completion-wins-stop.001"
                    val request =
                        HttpRequest
                            .newBuilder(
                                URI(
                                    service.origin +
                                        VexLifeProdServiceContract.ConversationSendPath,
                                ),
                            )
                            .header(
                                "accept",
                                "text/event-stream",
                            )
                            .header(
                                "content-type",
                                "application/json",
                            )
                            .POST(
                                HttpRequest.BodyPublishers.ofString(
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey = idempotencyKey,
                                            content = "Let completion race my Stop.",
                                        ),
                                    ),
                                    StandardCharsets.UTF_8,
                                ),
                            )
                            .build()
                    val send =
                        client.sendAsync(
                            request,
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )

                    assertTrue(
                        canonicalCommitted.await(
                            5,
                            TimeUnit.SECONDS,
                        ),
                        "canonical Conversation completion was not reached before the Stop race",
                    )

                    val canonicalBeforeStop =
                        DirectConversationStore(
                            root,
                        ).current()
                    assertEquals(
                        listOf(
                            VexLifeConversationContract.RequestKind,
                            VexLifeConversationContract.ResponseKind,
                        ),
                        canonicalBeforeStop.events.map {
                            it.eventKind
                        },
                        "the completed response must already be canonical before the Stop arrives",
                    )
                    assertEquals(
                        "Completion won.",
                        canonicalBeforeStop.events.last().content,
                    )

                    val activeBeforeStop =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateActive,
                        activeBeforeStop.state,
                        "service execution custody remains active until the completed Result returns",
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlStop,
                        activeBeforeStop.display.primaryControlRef,
                    )

                    val cancel =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationCancelPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.ConversationCancelRequest(
                                    attemptRef = idempotencyKey,
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        cancel.statusCode(),
                    )
                    val cancelResult =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationCancelResponse>(
                            cancel.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationControlOutcome.REALIZED,
                        cancelResult.outcome,
                        "the Stop is accepted because service custody has not retired yet",
                    )
                    assertTrue(
                        cancelResult.effectsPerformed,
                    )

                    releaseCompletedTurn.countDown()

                    val stream =
                        send.get(
                            5,
                            TimeUnit.SECONDS,
                        )
                    assertEquals(
                        200,
                        stream.statusCode(),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "\"type\":\"COMPLETED\"",
                            ),
                        stream.body(),
                    )
                    assertFalse(
                        stream.body()
                            .contains(
                                "\"type\":\"FAILED\"",
                            ),
                        stream.body(),
                    )
                    assertFalse(
                        stream.body()
                            .contains(
                                DirectCompanionTurn.FailureCancelledByPerson,
                            ),
                    )
                    assertTrue(
                        stream.body()
                            .contains(
                                "data: [DONE]",
                            ),
                    )
                    assertEquals(
                        1,
                        providerCalls,
                    )

                    val ready =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeConversationTurnFamily.StateReady,
                        ready.state,
                    )
                    assertEquals(
                        VexLifeConversationTurnFamily.ControlSend,
                        ready.display.primaryControlRef,
                    )

                    val canonicalAfter =
                        DirectConversationStore(
                            root,
                        ).current()
                    assertEquals(
                        canonicalBeforeStop.head,
                        canonicalAfter.head,
                        "late accepted Stop must not replace or roll back the already-committed completed head",
                    )
                    assertTrue(
                        canonicalAfter.abandonedAttempts.isEmpty(),
                        "completion-wins must not manufacture a cancelled/abandoned attempt",
                    )
                }
        } finally {
            releaseCompletedTurn.countDown()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun streamingSendShowsEachReachAndTheCompletedResponseNamesIt() {
        val parent = Files.createTempDirectory("vexlife-prod-service-reach-").toAbsolutePath()
        val root = parent.resolve("VexLife-Prod")
        var providerCalls = 0
        try {
            bootstrapHome(root)
            val currentSetup = setup(root)
            val control =
                vexlife.capability.VexLifeCapabilityRequest.RequestHeader + "\n" +
                    """{"capability":"home","action":"read","arguments":{"path":"config/home.json"}}"""
            val transport =
                object : DirectCompanionConnection.StreamingTransport {
                    override fun post(call: DirectCompanionConnection.HttpCall): DirectCompanionConnection.HttpResult =
                        error("stream test must use the provider stream")

                    override fun postStreaming(
                        call: DirectCompanionConnection.HttpCall,
                        onLine: (String) -> Unit,
                    ): DirectCompanionConnection.StreamingHttpResult {
                        providerCalls += 1
                        val content = if (providerCalls == 1) control else "Your Home config names its Home ref."
                        val delta = kotlinx.serialization.json.JsonPrimitive(content).toString()
                        onLine("""data: {"model":"default_model","choices":[{"finish_reason":"stop","delta":{"role":"assistant","content":$delta}}]}""")
                        onLine("")
                        onLine("data: [DONE]")
                        return DirectCompanionConnection.StreamingHttpResult(status = 200, responseBodySha256 = "e".repeat(64))
                    }
                }
            VexLifeProdLocalService
                .startForTest(
                    sourceSha = "f".repeat(40),
                    setup = currentSetup,
                    turnExecutor = VexLifeProdLocalService.TurnExecutor { _, _ -> error("stream only") },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor { setup, intent, observer, cancellation ->
                            DirectCompanionTurn.performWithHooks(
                                setup = setup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        transport = transport,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                    ),
                            )
                        },
                )
                .use { service ->
                    val stream =
                        postEventStream(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.SendRequest(idempotencyKey = "send.vexlife.browser.reach.001", content = "What is in my Home config?"),
                            ),
                        )
                            .body()
                    val reaching = stream.indexOf(""""type":"REACH","phase":null,"delta":null""")
                    val requested = stream.indexOf(""""reach":{"handle":"home","action":"read","target":"home:config/home.json","state":null}""")
                    val returned = stream.indexOf(""""reach":{"handle":"home","action":"read","target":"home:config/home.json","state":"RETURNED"}""")
                    val completed = stream.indexOf(""""type":"COMPLETED"""")
                    assertTrue(reaching >= 0 && requested > 0 && returned > requested && completed > returned, stream.take(2000))
                    assertTrue(stream.contains(""""capabilityUses":[{"handle":"home","action":"read","target":"home:config/home.json","state":"RETURNED"}]"""))
                    assertFalse(stream.contains("VEXLIFE_CAPABILITY_REQUEST/v1\\n"), "the control never streams as answer content")
                    assertEquals(2, providerCalls)
                }
        } finally {
            parent.toFile().deleteRecursively()
        }
    }
    @Test
    fun promptPreparationUsesQualifiedReachForHeld4BProfile() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-qualified-reach-preparation-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val prepared =
            CountDownLatch(
                1,
            )
        var preparedSystemContent: String? =
            null
        val qwen4b =
            HereticModelCatalog.Models.Qwen4B
        val baseSetup =
            setup(
                root,
            )
        val runtime =
            baseSetup.qualifiedRuntimeEvidence.copy(
                modelRef =
                    qwen4b.modelRef,
                modelProfileRef =
                    qwen4b.identity.modelProfileRef,
                artifactRef =
                    qwen4b.identity.artifactSetRef,
                artifactContentSetSha256 =
                    qwen4b.identity.artifactContentSetSha256,
                qualification =
                    HereticRuntimeQualification.qualified(
                        vexReachQualified =
                            true,
                    ),
            )
        val currentSetup =
            baseSetup.copy(
                qualifiedRuntimeEvidence =
                    runtime,
                endpoint =
                    runtime.endpoint,
                requestModel =
                    runtime.requestModel,
            )
        val preparation =
            VexLifePromptPreparation(
                providerPrefill =
                    VexLifePromptPreparation.ProviderPrefill {
                        qualifiedRuntime,
                        systemContent,
                        _,
                        ->
                        preparedSystemContent =
                            systemContent
                        prepared.countDown()
                        DirectCompanionConnection.SystemPrefixPrefillResult.Performed(
                            runtimeReceiptRef =
                                qualifiedRuntime.runtimeReceiptRef,
                            modelRef =
                                qualifiedRuntime.modelRef,
                            systemMessageSha256 =
                                sha256(
                                    systemContent,
                                ),
                            requestBodySha256 =
                                "8".repeat(
                                    64,
                                ),
                            promptTokens =
                                null,
                            cachedPromptTokens =
                                null,
                            completionTokens =
                                null,
                            totalMillis =
                                1L,
                        )
                    },
            )

        try {
            bootstrapHome(
                root,
            )
            assertEquals(
                HereticCompanionRepresentation.ReachRepresentationStanding.HELD_PROVIDER_BRIDGE,
                qwen4b.companionProfile.reachRepresentationStanding,
                "the regression requires a model whose static profile is held until exact runtime qualification",
            )
            assertTrue(
                HereticCompanionRepresentation.vexReachActive(
                    profile =
                        qwen4b.companionProfile,
                    qualification =
                        runtime.qualification,
                ),
                "the exact qualified 4B runtime must promote Vex Reach for this regression",
            )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "8".repeat(
                            40,
                        ),
                    setup =
                        currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "qualified-Reach preparation regression does not execute a human turn",
                            )
                        },
                    promptPreparation =
                        preparation,
                )
                .use {
                    assertTrue(
                        prepared.await(
                            5,
                            TimeUnit.SECONDS,
                        ),
                        "Prompt Preparation did not form the exact qualified 4B provider prefix",
                    )
                    val systemContent =
                        requireNotNull(
                            preparedSystemContent,
                        )
                    assertTrue(
                        systemContent.contains(
                            "VEXLIFE_CAPABILITY_REQUEST/v1",
                        ),
                        "Prompt Preparation must advertise Vex Reach when the exact 4B runtime qualification activates it",
                    )
                    assertFalse(
                        systemContent.contains(
                            "No outside-source capability reach is admitted in this turn.",
                        ),
                        "Prompt Preparation must not retain the static held Reach instruction after exact runtime qualification",
                    )
                }
        } finally {
            preparation.close()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun laterPreparationGenerationNeverRearmsFirstLocalStartPresentation() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-preparation-presentation-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val entered =
            CountDownLatch(
                1,
            )
        val release =
            CountDownLatch(
                1,
            )
        val setup =
            setup(
                root,
            )
        val preparation =
            VexLifePromptPreparation(
                providerPrefill =
                    VexLifePromptPreparation.ProviderPrefill {
                        runtime,
                        systemContent,
                        _,
                        ->
                        DirectCompanionConnection.SystemPrefixPrefillResult.Performed(
                            runtimeReceiptRef = runtime.runtimeReceiptRef,
                            modelRef = runtime.modelRef,
                            systemMessageSha256 =
                                sha256(
                                    systemContent,
                                ),
                            requestBodySha256 =
                                "d".repeat(
                                    64,
                                ),
                            promptTokens = null,
                            cachedPromptTokens = null,
                            completionTokens = null,
                            totalMillis = 1L,
                        )
                    },
            )

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "d".repeat(
                            40,
                        ),
                    setup = setup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "preparation presentation regression uses only streaming Send",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            _,
                            _,
                            _,
                            _,
                            ->
                            entered.countDown()
                            check(
                                release.await(
                                    5,
                                    TimeUnit.SECONDS,
                                ),
                            ) {
                                "first local Send was not released"
                            }
                            error(
                                "first local Send intentionally terminates after presentation proof",
                            )
                        },
                    promptPreparation =
                        preparation,
                )
                .use {
                    service ->
                    fun turn() =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )

                    assertTrue(
                        turn().initialPromptPreparationPendingForNextTurn,
                        "the one first local-start presentation is initially available",
                    )

                    val sendRequest =
                        HttpRequest
                            .newBuilder(
                                URI(
                                    service.origin +
                                        VexLifeProdServiceContract.ConversationSendPath,
                                ),
                            )
                            .header(
                                "accept",
                                "text/event-stream",
                            )
                            .header(
                                "content-type",
                                "application/json",
                            )
                            .POST(
                                HttpRequest.BodyPublishers.ofString(
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey =
                                                "send.preparation-presentation.first.001",
                                            content =
                                                "Begin the first local turn.",
                                        ),
                                    ),
                                    StandardCharsets.UTF_8,
                                ),
                            )
                            .build()
                    val send =
                        client.sendAsync(
                            sendRequest,
                            HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8,
                            ),
                        )

                    assertTrue(
                        entered.await(
                            5,
                            TimeUnit.SECONDS,
                        ),
                        "the first local Send never became active",
                    )
                    val active =
                        turn()
                    assertTrue(
                        active.initialPromptPreparationForActiveTurn,
                        "the active first local Send keeps the first-start explanation visible",
                    )

                    release.countDown()
                    send.get(
                        5,
                        TimeUnit.SECONDS,
                    )

                    preparation.invalidateAndAwait(
                        "TEST_SUCCESSOR_SESSION",
                    )
                    preparation.startCurrent(
                        setup.qualifiedRuntimeEvidence,
                    )
                    assertTrue(
                        preparation.nextTurnPreparationPending(),
                        "the same preparation owner must re-arm for a later exact Session generation",
                    )

                    val rearmed =
                        turn()
                    assertFalse(
                        rearmed.initialPromptPreparationPendingForNextTurn,
                        "a later preparation generation must never masquerade as first local startup",
                    )
                    assertFalse(
                        rearmed.initialPromptPreparationForActiveTurn,
                    )
                }
        } finally {
            release.countDown()
            preparation.close()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun productObservationCarriageMultiplexesOwnersWithoutBlockingOrdinaryRequests() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-observation-carriage-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "b".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    currentStateObserver = {
                        currentState(
                            root,
                        )
                    },
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "observation carriage test must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    Socket().use {
                        socket ->
                        socket.soTimeout =
                            5_000
                        socket.connect(
                            InetSocketAddress(
                                "127.0.0.1",
                                service.port,
                            ),
                        )
                        val request =
                            "GET " +
                                VexLifeProdServiceContract.ProductObservationEventsPath +
                                " HTTP/1.1\r\n" +
                                "Host: 127.0.0.1:" +
                                service.port +
                                "\r\n" +
                                "Accept: text/event-stream\r\n" +
                                "Connection: close\r\n" +
                                "\r\n"
                        socket.getOutputStream()
                            .write(
                                request.toByteArray(
                                    StandardCharsets.US_ASCII,
                                ),
                            )
                        socket.getOutputStream()
                            .flush()

                        val input =
                            socket.getInputStream()
                        assertTrue(
                            readCrlfLine(
                                input,
                            )
                                .contains(
                                    " 200 ",
                                ),
                        )
                        var header =
                            readCrlfLine(
                                input,
                            )
                        while (
                            header.isNotEmpty()
                        ) {
                            header =
                                readCrlfLine(
                                    input,
                                )
                        }

                        val expected =
                            setOf(
                                VexLifeProdServiceContract.ConversationTurnEventsPath,
                                VexLifeProdServiceContract.ConversationEventsPath,
                                VexLifeProdServiceContract.ConversationNavigationEventsPath,
                                VexLifeProdServiceContract.AttachmentDraftEventsPath,
                                VexLifeProdServiceContract.PrivateEventsPath,
                                VexLifeProdServiceContract.ModelsEventsPath,
                            )
                        val observed =
                            mutableSetOf<String>()

                        while (
                            observed.size <
                                expected.size
                        ) {
                            val chunkSize =
                                readCrlfLine(
                                    input,
                                )
                                    .substringBefore(
                                        ';',
                                    )
                                    .trim()
                                    .toInt(
                                        16,
                                    )
                            assertTrue(
                                chunkSize >
                                    0,
                            )
                            val payloadBytes =
                                input.readNBytes(
                                    chunkSize,
                                )
                            assertEquals(
                                chunkSize,
                                payloadBytes.size,
                            )
                            assertEquals(
                                "",
                                readCrlfLine(
                                    input,
                                ),
                            )
                            val frame =
                                String(
                                    payloadBytes,
                                    StandardCharsets.UTF_8,
                                )
                            val eventPath =
                                frame
                                    .lineSequence()
                                    .firstOrNull {
                                        it.startsWith(
                                            "event: ",
                                        )
                                    }
                                    ?.removePrefix(
                                        "event: ",
                                    )
                            if (
                                eventPath !=
                                    null
                            ) {
                                assertTrue(
                                    frame.contains(
                                        "\ndata: {",
                                    ),
                                )
                                observed +=
                                    eventPath
                            }
                        }

                        assertEquals(
                            expected,
                            observed,
                        )
                        assertEquals(
                            200,
                            get(
                                service.origin,
                                VexLifeProdServiceContract.CurrentStatePath,
                            )
                                .statusCode(),
                            "one long-lived observation carriage must leave ordinary Product requests available",
                        )
                    }
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }


    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    StandardCharsets.UTF_8,
                ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }

    @Test
    fun modelsSourcesStaysLocalOnlyWhenNoPartnerHostRealizationExists() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-model-sources-local-only-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        bootstrapHome(
            root,
        )

        try {
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "e".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "read-only Models source projection must not run a turn",
                            )
                        },
                )
                .use {
                    service ->
                    val response =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ModelsSourcesPath,
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                        response.body(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeInferenceCurrentState.Projection>(
                            response.body(),
                        )

                    assertEquals(
                        listOf(
                            VexLifeModelSourceProjection.SourceKind.LOCAL,
                        ),
                        projection.models.availableSources,
                    )
                    assertTrue(
                        projection.models.rows.isNotEmpty(),
                    )
                    assertTrue(
                        projection.models.rows.all {
                            it.sourceKind ==
                                VexLifeModelSourceProjection.SourceKind.LOCAL
                        },
                    )
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.LOCAL,
                        projection.inference.serving?.sourceKind,
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun modelsSourcesJoinsConfiguredPartnerCurrentnessWithoutCredentialMutationOrProviderEffect() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-model-sources-partner-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        bootstrapHome(
            root,
        )
        val profile =
            VexLifePartnerModelProfileCatalog.OpenAiGpt62Sol
        val credential =
            VexLifePartnerCredentialCustody.Coordinate(
                providerRef = profile.providerRef,
                credentialRef =
                    "credential.vexlife.partner.models-sources-test",
            )
        VexLifePartnerConnectionSettingsStore(
            root,
        )
            .write(
                VexLifePartnerConnectionSettings.form(
                    entries =
                        listOf(
                            VexLifePartnerConnectionSettings.Entry(
                                providerRef = profile.providerRef,
                                credentialRef = credential.credentialRef,
                                accountScope =
                                    VexLifePartnerAccountScope.Selection(
                                        providerRef = profile.providerRef,
                                    ),
                            ),
                        ),
                ),
            )
        val host =
            ReadOnlyPartnerHost(
                present =
                    setOf(
                        credential,
                    ),
            )
        var providerCalls =
            0
        val partnerInference =
            VexLifeProdPartnerInference(
                productHome = root,
                host = host,
                executor =
                    VexLifePartnerHostEffect.Executor {
                        providerCalls +=
                            1
                        error(
                            "read-only Models source projection must not execute a Partner provider request",
                        )
                    },
            )

        try {
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "f".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "read-only Models source projection must not run a turn",
                            )
                        },
                    partnerInference =
                        partnerInference,
                )
                .use {
                    service ->
                    val response =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.ModelsSourcesPath,
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                        response.body(),
                    )
                    val projection =
                        json.decodeFromString<VexLifeInferenceCurrentState.Projection>(
                            response.body(),
                        )

                    assertEquals(
                        listOf(
                            VexLifeModelSourceProjection.SourceKind.LOCAL,
                            VexLifeModelSourceProjection.SourceKind.PARTNER,
                        ),
                        projection.models.availableSources,
                    )
                    val openAi =
                        projection.models.rows.single {
                            it.handle ==
                                profile.profileRef
                        }
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.PARTNER,
                        openAi.sourceKind,
                    )
                    assertEquals(
                        VexLifePartnerConnectionProjection.Standing.CHECKING,
                        openAi.partnerConnectionStanding,
                    )
                    assertEquals(
                        VexLifePartnerSupportQualification.Standing.CONTRACT_PROVEN_LIVE_UNQUALIFIED,
                        openAi.partnerSupportStanding,
                    )
                    assertTrue(
                        openAi.liveValidationDisclosureRequired,
                    )
                    assertFalse(
                        openAi.targeted,
                    )
                    assertFalse(
                        openAi.serving,
                    )
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.LOCAL,
                        projection.inference.serving?.sourceKind,
                    )
                    assertEquals(
                        1,
                        host.containsCalls,
                    )
                    assertEquals(
                        0,
                        host.storeCalls,
                    )
                    assertEquals(
                        0,
                        host.deleteCalls,
                    )
                    assertEquals(
                        0,
                        providerCalls,
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun partnerConnectionControlIsHeldBeforeSecretReadWhileLiveTestingIsUnfunded() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-partner-connection-funding-held-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        bootstrapHome(
            root,
        )
        val profile =
            VexLifePartnerModelProfileCatalog.OpenAiGpt62Sol
        val host =
            ReadOnlyPartnerHost()
        val composition =
            VexLifeProdPartnerInference(
                productHome = root,
                host = host,
                executor =
                    VexLifePartnerHostEffect.Executor {
                        error(
                            "funding-held Partner connection must not execute a provider request",
                        )
                    },
            )

        try {
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "6".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "funding-held Partner connection must not run a Companion turn",
                            )
                        },
                    partnerInference =
                        composition,
                )
                .use {
                    service ->
                    val availability =
                        get(
                            service.origin,
                            VexLifeProdServiceContract.PartnerConnectionsPath,
                        )
                    assertEquals(
                        200,
                        availability.statusCode(),
                        availability.body(),
                    )
                    val projected =
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionAvailabilityProjection>(
                            availability.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.PartnerConnectionAvailabilityHeldFunding,
                        projected.state,
                    )
                    assertFalse(
                        projected.connectEnabled,
                    )
                    assertFalse(
                        projected.liveProviderTestingFunded,
                    )

                    val held =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Connect,
                            providerRef = profile.providerRef,
                            body =
                                "this-secret-must-not-reach-custody"
                                    .toByteArray(
                                        StandardCharsets.UTF_8,
                                    ),
                            contentType = "application/octet-stream",
                        )
                    assertEquals(
                        409,
                        held.statusCode(),
                        held.body(),
                    )
                    assertTrue(
                        held.body()
                            .contains(
                                "PARTNER_CONNECTION_LIVE_TESTING_HELD",
                            ),
                    )
                    assertEquals(
                        0,
                        host.storeCalls,
                    )
                    assertEquals(
                        0,
                        host.deleteCalls,
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun partnerConnectionControlUsesProtectedHostWithoutProjectingCredentialSecret() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-partner-connection-control-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        bootstrapHome(
            root,
        )
        val host =
            MutablePartnerHost()
        val composition =
            VexLifeProdPartnerInference(
                productHome = root,
                host = host,
                executor = null,
            )
        val provider =
            VexLifePartnerModelProfileCatalog.OpenAiGpt62Sol.providerRef
        val firstSecret =
            "not-a-real-provider-secret-first"
                .toByteArray(
                    StandardCharsets.UTF_8,
                )
        val replacementSecret =
            "not-a-real-provider-secret-replacement"
                .toByteArray(
                    StandardCharsets.UTF_8,
                )

        try {
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "7".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "Partner connection configuration must not run a Companion turn",
                            )
                        },
                    partnerInference =
                        composition,
                    partnerConnectionLiveEffectsEnabled = true,
                )
                .use {
                    service ->
                    val wrongContentType =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Connect,
                            providerRef = provider,
                            body = firstSecret,
                            contentType = "application/json",
                        )
                    assertEquals(
                        400,
                        wrongContentType.statusCode(),
                        wrongContentType.body(),
                    )

                    val connect =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Connect,
                            providerRef = provider,
                            body = firstSecret,
                            contentType = "application/octet-stream",
                        )
                    assertEquals(
                        200,
                        connect.statusCode(),
                        connect.body(),
                    )
                    assertFalse(
                        connect.body()
                            .contains(
                                firstSecret.toString(
                                    StandardCharsets.UTF_8,
                                ),
                            ),
                    )
                    val connected =
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionControlResponse>(
                            connect.body(),
                        )
                    assertEquals(
                        "CONNECTED",
                        connected.results
                            .single()
                            .state,
                    )
                    val firstCredentialRef =
                        requireNotNull(
                            connected.results
                                .single()
                                .credentialRef,
                        )
                    assertTrue(
                        host.contains(
                            VexLifePartnerCredentialCustody.Coordinate(
                                providerRef = provider,
                                credentialRef = firstCredentialRef,
                            ),
                        ),
                    )

                    val replace =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Replace,
                            providerRef = provider,
                            body = replacementSecret,
                            contentType = "application/octet-stream",
                        )
                    assertEquals(
                        200,
                        replace.statusCode(),
                        replace.body(),
                    )
                    assertFalse(
                        replace.body()
                            .contains(
                                replacementSecret.toString(
                                    StandardCharsets.UTF_8,
                                ),
                            ),
                    )
                    val replaced =
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionControlResponse>(
                            replace.body(),
                        )
                    assertEquals(
                        "REPLACED",
                        replaced.results
                            .single()
                            .state,
                    )
                    val nextCredentialRef =
                        requireNotNull(
                            replaced.results
                                .single()
                                .credentialRef,
                        )
                    assertTrue(
                        nextCredentialRef !=
                            firstCredentialRef,
                    )
                    assertFalse(
                        host.contains(
                            VexLifePartnerCredentialCustody.Coordinate(
                                providerRef = provider,
                                credentialRef = firstCredentialRef,
                            ),
                        ),
                    )
                    assertTrue(
                        host.contains(
                            VexLifePartnerCredentialCustody.Coordinate(
                                providerRef = provider,
                                credentialRef = nextCredentialRef,
                            ),
                        ),
                    )

                    val remove =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Remove,
                            providerRef = provider,
                        )
                    assertEquals(
                        200,
                        remove.statusCode(),
                        remove.body(),
                    )
                    val removed =
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionControlResponse>(
                            remove.body(),
                        )
                    assertEquals(
                        "REMOVED",
                        removed.results
                            .single()
                            .state,
                    )
                    assertFalse(
                        host.contains(
                            VexLifePartnerCredentialCustody.Coordinate(
                                providerRef = provider,
                                credentialRef = nextCredentialRef,
                            ),
                        ),
                    )

                    val anthropicProvider =
                        VexLifePartnerModelProfileCatalog.AnthropicClaudeSonnet55.providerRef
                    val anthropicSecret =
                        "not-a-real-anthropic-secret"
                            .toByteArray(
                                StandardCharsets.UTF_8,
                            )
                    val anthropicConnect =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Connect,
                            providerRef = anthropicProvider,
                            workspaceId = "wrkspc_test_scope_001",
                            body = anthropicSecret,
                            contentType = "application/octet-stream",
                        )
                    assertEquals(
                        200,
                        anthropicConnect.statusCode(),
                        anthropicConnect.body(),
                    )
                    val scopeUpdate =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.UpdateScope,
                            providerRef = anthropicProvider,
                            workspaceId = "wrkspc_test_scope_002",
                        )
                    assertEquals(
                        200,
                        scopeUpdate.statusCode(),
                        scopeUpdate.body(),
                    )
                    assertEquals(
                        "SCOPE_UPDATED",
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionControlResponse>(
                            scopeUpdate.body(),
                        )
                            .results
                            .single()
                            .state,
                    )
                    assertEquals(
                        "wrkspc_test_scope_002",
                        VexLifePartnerConnectionSettings.entryFor(
                            VexLifePartnerConnectionSettingsStore(
                                root,
                            )
                                .read(),
                            anthropicProvider,
                        )
                            ?.accountScope
                            ?.workspaceId,
                    )
                    assertEquals(
                        200,
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Remove,
                            providerRef = anthropicProvider,
                        )
                            .statusCode(),
                    )

                    val recovered =
                        postPartnerConnectionControl(
                            origin = service.origin,
                            control =
                                VexLifeProdServiceContract.PartnerConnectionControl.Recover,
                        )
                    assertEquals(
                        200,
                        recovered.statusCode(),
                        recovered.body(),
                    )
                    val recovery =
                        json.decodeFromString<VexLifeProdServiceContract.PartnerConnectionControlResponse>(
                            recovered.body(),
                        )
                    assertTrue(
                        recovery.results.isEmpty(),
                    )
                    assertFalse(
                        recovery.effectsPerformed,
                    )
                }
        } finally {
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun sourceAwarePartnerUseMakesOrdinaryAndStreamingSendHonorPartnerServing() {
        val root =
            Files.createTempDirectory(
                "vexlife-prod-partner-use-send-",
            )
                .toAbsolutePath()
                .resolve(
                    "VexLife-Prod",
                )
        bootstrapHome(
            root,
        )
        val currentSetup =
            setup(
                root,
            )
        val preparation =
            VexLifePromptPreparation(
                providerPrefill =
                    VexLifePromptPreparation.ProviderPrefill {
                        runtime,
                        systemContent,
                        _,
                        ->
                        DirectCompanionConnection.SystemPrefixPrefillResult.Performed(
                            runtimeReceiptRef = runtime.runtimeReceiptRef,
                            modelRef = runtime.modelRef,
                            systemMessageSha256 =
                                sha256(
                                    systemContent,
                                ),
                            requestBodySha256 =
                                "7".repeat(
                                    64,
                                ),
                            promptTokens = null,
                            cachedPromptTokens = null,
                            completionTokens = null,
                            totalMillis = 1L,
                        )
                    },
            )
        val profile =
            VexLifePartnerModelProfileCatalog.OpenAiGpt62Sol
        val credential =
            VexLifePartnerCredentialCustody.Coordinate(
                providerRef = profile.providerRef,
                credentialRef =
                    "credential.vexlife.partner.use-send-test",
            )
        VexLifePartnerConnectionSettingsStore(
            root,
        )
            .write(
                VexLifePartnerConnectionSettings.form(
                    entries =
                        listOf(
                            VexLifePartnerConnectionSettings.Entry(
                                providerRef = profile.providerRef,
                                credentialRef = credential.credentialRef,
                                accountScope =
                                    VexLifePartnerAccountScope.Selection(
                                        providerRef = profile.providerRef,
                                    ),
                            ),
                        ),
                ),
            )
        val host =
            ReadOnlyPartnerHost(
                present =
                    setOf(
                        credential,
                    ),
            )
        var providerCalls =
            0
        val providerResponse =
            """
            event: response.output_text.delta
            data: {"type":"response.output_text.delta","delta":"Partner OK"}

            event: response.completed
            data: {"type":"response.completed","response":{"id":"resp_partner_use_send","status":"completed"}}

            """.trimIndent()
        val providerExecutor =
            VexLifePartnerHostEffect.Executor {
                plan ->
                providerCalls +=
                    1
                VexLifePartnerHostEffect.Result.Http(
                    status = 200,
                    body = providerResponse,
                    providerRequestId =
                        "request.partner-use-send." +
                            providerCalls,
                    receipt =
                        VexLifePartnerHostEffect.receiptForHttp(
                            plan = plan,
                            status = 200,
                            body = providerResponse,
                        ),
                )
            }
        val partnerInference =
            VexLifeProdPartnerInference(
                productHome = root,
                host = host,
                executor = providerExecutor,
            )
        var localTurns =
            0
        var partnerTurns =
            0
        var streamingPartnerTurns =
            0

        try {
            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "9".repeat(
                            40,
                        ),
                    setup =
                        currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            localTurns +=
                                1
                            error(
                                "Partner serving must not execute the Local turn path",
                            )
                        },
                    streamingTurnExecutor =
                        VexLifeProdLocalService.StreamingTurnExecutor {
                            _,
                            _,
                            _,
                            _,
                            ->
                            localTurns +=
                                1
                            error(
                                "Partner serving must not execute the Local streaming turn path",
                            )
                        },
                    partnerTurnExecutor =
                        VexLifeProdLocalService.PartnerTurnExecutor {
                            currentSetup,
                            intent,
                            partner,
                            ->
                            partnerTurns +=
                                1
                            DirectCompanionTurn.performWithHooks(
                                setup = currentSetup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        partnerTextTurn = partner,
                                    ),
                            )
                        },
                    streamingPartnerTurnExecutor =
                        VexLifeProdLocalService.StreamingPartnerTurnExecutor {
                            currentSetup,
                            intent,
                            partner,
                            observer,
                            cancellation,
                            ->
                            streamingPartnerTurns +=
                                1
                            DirectCompanionTurn.performWithHooks(
                                setup = currentSetup,
                                intent = intent,
                                hooks =
                                    DirectCompanionTurn.Hooks(
                                        partnerTextTurn = partner,
                                        progressObserver = observer,
                                        cancellation = cancellation,
                                    ),
                            )
                        },
                    servingPromptCacheEntryLimit = {
                        2
                    },
                    promptPreparation =
                        preparation,
                    modelSwitchRealization =
                        vexlife.model.VexLifeModels.ModelSwitchRealization {
                            _,
                            observe,
                            ->
                            observe(
                                vexlife.model.VexLifeModels.SwitchPhase.PreparingTarget,
                            )
                            preparation.startCurrent(
                                currentSetup.qualifiedRuntimeEvidence,
                            )
                        },
                    partnerInference =
                        partnerInference,
                    partnerSwitchRealization =
                        vexlife.model.VexLifeModels.PartnerSwitchRealization {
                            target,
                            observe,
                            ->
                            observe(
                                vexlife.model.VexLifeModels.SwitchPhase.PreparingTarget,
                            )
                            preparation.invalidateAndAwait(
                                "MODEL_SWITCH",
                            )
                            partnerInference.qualify(
                                target,
                            )
                        },
                )
                .use {
                    service ->
                    val select =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ModelsSourcesControlPath,
                            """{"controlRef":"${vexlife.model.VexLifeModelsFamily.ControlSelect}","handle":"${profile.profileRef}"}""",
                        )
                    assertEquals(
                        200,
                        select.statusCode(),
                        select.body(),
                    )
                    val selected =
                        json.decodeFromString<VexLifeInferenceCurrentState.Projection>(
                            select.body(),
                        )
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.PARTNER,
                        selected.inference.targeted?.sourceKind,
                    )
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.LOCAL,
                        selected.inference.serving?.sourceKind,
                    )

                    val mismatchedUse =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ModelsSourcesControlPath,
                            """{"controlRef":"${vexlife.model.VexLifeModelsFamily.ControlUse}","handle":"${VexLifePartnerModelProfileCatalog.KimiK3.profileRef}"}""",
                        )
                    assertEquals(
                        400,
                        mismatchedUse.statusCode(),
                        mismatchedUse.body(),
                    )
                    assertTrue(
                        mismatchedUse.body()
                            .contains(
                                "exact staged inference target",
                            ),
                    )
                    assertEquals(
                        0,
                        providerCalls,
                        "Use for another Partner row must not activate the staged target",
                    )

                    val use =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ModelsSourcesControlPath,
                            """{"controlRef":"${vexlife.model.VexLifeModelsFamily.ControlUse}","handle":"${profile.profileRef}"}""",
                        )
                    assertEquals(
                        200,
                        use.statusCode(),
                        use.body(),
                    )

                    var serving:
                        VexLifeInferenceCurrentState.Projection? =
                        null
                    for (
                        attempt in
                        0 until
                            100
                    ) {
                        val current =
                            json.decodeFromString<VexLifeInferenceCurrentState.Projection>(
                                get(
                                    service.origin,
                                    VexLifeProdServiceContract.ModelsSourcesPath,
                                )
                                    .body(),
                            )
                        val local =
                            json.decodeFromString<vexlife.model.VexLifeModels.Projection>(
                                get(
                                    service.origin,
                                    VexLifeProdServiceContract.ModelsPath,
                                )
                                    .body(),
                            )
                        if (
                            current.inference.serving?.sourceKind ==
                                VexLifeModelSourceProjection.SourceKind.PARTNER &&
                            local.switching ==
                                null
                        ) {
                            serving =
                                current
                            break
                        }
                        Thread.sleep(
                            10,
                        )
                    }
                    assertEquals(
                        VexLifeModelSourceProjection.SourceKind.PARTNER,
                        serving
                            ?.inference
                            ?.serving
                            ?.sourceKind,
                    )
                    assertEquals(
                        1,
                        providerCalls,
                        "Partner Use performs exactly one live qualification before serving promotion",
                    )

                    val partnerTurnProjection =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.FollowUpReadinessUnavailable,
                        partnerTurnProjection.followUpReadiness?.state,
                        "Partner serving must not project Local mlx-lm follow-up readiness",
                    )
                    assertFalse(
                        partnerTurnProjection.initialPromptPreparationPendingForNextTurn,
                        "invalidated Local preparation must not present while Partner serves",
                    )

                    val ordinary =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.SendRequest(
                                    idempotencyKey =
                                        "send.partner-use-service.ordinary.001",
                                    content =
                                        "Reply through the serving Partner model.",
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        ordinary.statusCode(),
                        ordinary.body(),
                    )
                    assertTrue(
                        ordinary.body()
                            .contains(
                                "Partner OK",
                            ),
                    )

                    val streaming =
                        postEventStream(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.SendRequest(
                                    idempotencyKey =
                                        "send.partner-use-service.streaming.001",
                                    content =
                                        "Reply again through the serving Partner model.",
                                ),
                            ),
                        )
                    assertEquals(
                        200,
                        streaming.statusCode(),
                        streaming.body(),
                    )
                    assertTrue(
                        streaming.body()
                            .contains(
                                "Partner OK",
                            ),
                    )

                    VexLifePartnerConnectionSettingsStore(
                        root,
                    )
                        .write(
                            VexLifePartnerConnectionSettings.form(
                                entries =
                                    listOf(
                                        VexLifePartnerConnectionSettings.Entry(
                                            providerRef = profile.providerRef,
                                            credentialRef =
                                                "credential.vexlife.partner.use-send-rotated",
                                            accountScope =
                                                VexLifePartnerAccountScope.Selection(
                                                    providerRef = profile.providerRef,
                                                ),
                                        ),
                                    ),
                            ),
                        )
                    val staleSend =
                        postJson(
                            service.origin,
                            VexLifeProdServiceContract.ConversationSendPath,
                            json.encodeToString(
                                VexLifeProdServiceContract.SendRequest(
                                    idempotencyKey =
                                        "send.partner-use-service.stale-currentness.001",
                                    content =
                                        "Do not silently fall back after credential rotation.",
                                ),
                            ),
                        )
                    assertEquals(
                        409,
                        staleSend.statusCode(),
                        staleSend.body(),
                    )
                    assertTrue(
                        staleSend.body()
                            .contains(
                                "PARTNER_SERVING_NOT_CURRENT",
                            ),
                    )

                    preparation.startCurrent(
                        currentSetup.qualifiedRuntimeEvidence,
                    )
                    val firstLocalTurn =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            ).body(),
                        )
                    assertTrue(
                        firstLocalTurn.initialPromptPreparationPendingForNextTurn,
                        "Partner turns must not consume the first canonical Local Send presentation",
                    )
                    assertEquals(
                        0,
                        localTurns,
                    )
                    assertEquals(
                        1,
                        partnerTurns,
                    )
                    assertEquals(
                        1,
                        streamingPartnerTurns,
                    )
                    assertEquals(
                        3,
                        providerCalls,
                        "one qualification + two canonical Partner turns",
                    )
                }
        } finally {
            preparation.close()
            root.parent
                .toFile()
                .deleteRecursively()
        }
    }
    @Test
    fun conversationNavigationReturnsAuthoritativeSelectionWhenPromptPreparationRefreshFails() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-navigation-preparation-best-effort-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val failRuntimeObservation =
            AtomicBoolean(
                false,
            )

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )
            val selectedBefore =
                VexLifeConversationNavigationOwner.observe(
                    root,
                )
                    .address
            val preparation =
                VexLifePromptPreparation(
                    providerPrefill =
                        VexLifePromptPreparation.ProviderPrefill {
                            _,
                            _,
                            _,
                            ->
                            DirectCompanionConnection.SystemPrefixPrefillResult.Held(
                                "TEST_PREPARATION_HELD",
                            )
                        },
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "navigation preparation best-effort test must not run a model turn",
                            )
                        },
                    currentQualifiedRuntimeEvidence = {
                        check(
                            !failRuntimeObservation.get()
                        ) {
                            "synthetic prompt preparation runtime currentness failure"
                        }
                        currentSetup.qualifiedRuntimeEvidence
                    },
                    promptPreparation =
                        preparation,
                )
                .use {
                    service ->
                    failRuntimeObservation.set(
                        true,
                    )

                    val navigation =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationNavigationControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationNavigationControlRequest(
                                        controlRef =
                                            VexLifeConversationNavigationFamily.ControlStartNewFresh,
                                        requestRef =
                                            "request.navigation-preparation-best-effort.001",
                                    ),
                                ),
                        )
                    assertEquals(
                        200,
                        navigation.statusCode(),
                        navigation.body(),
                    )
                    val result =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationNavigationControlResult>(
                            navigation.body(),
                        )
                    assertTrue(
                        result.selectionMutationPerformed,
                    )
                    assertTrue(
                        result.sourceMutationPerformed,
                    )
                    val selectedAfter =
                        VexLifeConversationNavigationOwner.observe(
                            root,
                        )
                            .address
                    assertTrue(
                        selectedAfter !=
                            selectedBefore,
                    )
                    assertEquals(
                        selectedAfter.threadRef,
                        result.navigation.selectedThreadRef,
                    )
                    assertEquals(
                        selectedAfter.channelRef,
                        result.navigation.selectedChannelRef,
                    )
                    assertEquals(
                        2,
                        DirectConversationAddressDirectory
                            .list(
                                root,
                            )
                            .size,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun conversationNavigationProjectsExactSelectedThreadPreparationAsPreparing() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-navigation-preparation-projection-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val firstPreparation =
            AtomicBoolean(
                true,
            )
        val replacementStarted =
            CountDownLatch(
                1,
            )
        val releaseReplacement =
            CountDownLatch(
                1,
            )
        val preparation =
            VexLifePromptPreparation(
                providerPrefill =
                    VexLifePromptPreparation.ProviderPrefill {
                        _,
                        _,
                        cancellation,
                        ->
                        if (
                            firstPreparation.compareAndSet(
                                true,
                                false,
                            )
                        ) {
                            DirectCompanionConnection.SystemPrefixPrefillResult.Held(
                                "TEST_INITIAL_PREPARATION_HELD",
                            )
                        } else {
                            replacementStarted.countDown()
                            while (
                                !releaseReplacement.await(
                                    10,
                                    TimeUnit.MILLISECONDS,
                                )
                            ) {
                                cancellation.checkpoint()
                            }
                            DirectCompanionConnection.SystemPrefixPrefillResult.Held(
                                "TEST_REPLACEMENT_PREPARATION_HELD",
                            )
                        }
                    },
            )

        try {
            bootstrapHome(
                root,
            )
            val currentSetup =
                setup(
                    root,
                )

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        currentSetup,
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "navigation preparation projection test must not run a model turn",
                            )
                        },
                    servingPromptCacheEntryLimit = {
                        2
                    },
                    promptPreparation =
                        preparation,
                )
                .use {
                    service ->
                    val initialDeadline =
                        System.nanoTime() +
                            TimeUnit.SECONDS.toNanos(
                                5,
                            )
                    while (
                        preparation.state() !is
                            VexLifePromptPreparation.State.Held &&
                        System.nanoTime() <
                        initialDeadline
                    ) {
                        Thread.yield()
                    }
                    assertTrue(
                        preparation.state() is
                            VexLifePromptPreparation.State.Held,
                    )

                    val navigation =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationNavigationControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationNavigationControlRequest(
                                        controlRef =
                                            VexLifeConversationNavigationFamily.ControlStartNewFresh,
                                        requestRef =
                                            "request.navigation-preparation-projection.001",
                                    ),
                                ),
                        )
                    assertEquals(
                        200,
                        navigation.statusCode(),
                        navigation.body(),
                    )
                    assertTrue(
                        replacementStarted.await(
                            5,
                            TimeUnit.SECONDS,
                        ),
                        "selected-thread preparation must re-arm after Conversation navigation",
                    )
                    assertTrue(
                        preparation.state() is
                            VexLifePromptPreparation.State.Preparing,
                    )

                    val turn =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTurnProjection>(
                            get(
                                service.origin,
                                VexLifeProdServiceContract.ConversationTurnPath,
                            )
                                .body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.FollowUpReadinessPreparing,
                        turn.followUpReadiness
                            ?.state,
                        "existing Follow-up Readiness must project exact selected-thread PREPARING truth",
                    )
                }
        } finally {
            releaseReplacement.countDown()
            preparation.close()
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun conversationNavigationCannotRaceOneActiveSendIntoAnotherConversationCoordinate() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-navigation-execution-gate-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val entered =
            CountDownLatch(
                1,
            )
        val release =
            CountDownLatch(
                1,
            )
        var service: VexLifeProdLocalService? =
            null
        var sendThread: Thread? =
            null

        try {
            bootstrapHome(
                root,
            )
            val selectedBefore =
                VexLifeConversationNavigationOwner.observe(
                    root,
                )
                    .address

            service =
                VexLifeProdLocalService.startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            entered.countDown()
                            check(
                                release.await(
                                    10,
                                    TimeUnit.SECONDS,
                                ),
                            ) {
                                "navigation execution-gate test was not released"
                            }
                            error(
                                "navigation execution-gate test intentionally ends the active Send",
                            )
                        },
                )
            val current =
                requireNotNull(
                    service,
                )
            sendThread =
                Thread(
                    {
                        runCatching {
                            postJson(
                                origin = current.origin,
                                path =
                                    VexLifeProdServiceContract.ConversationSendPath,
                                body =
                                    json.encodeToString(
                                        VexLifeProdServiceContract.SendRequest(
                                            idempotencyKey =
                                                "send.vexlife-prod.navigation-gate.001",
                                            content =
                                                "Hold this Send while navigation is attempted.",
                                        ),
                                    ),
                            )
                        }
                    },
                    "vexlife-prod-navigation-gate-send",
                )
                    .also(
                        Thread::start,
                    )

            assertTrue(
                entered.await(
                    5,
                    TimeUnit.SECONDS,
                ),
                "active Send never acquired Conversation execution custody",
            )

            val navigation =
                postJson(
                    origin = current.origin,
                    path =
                        VexLifeProdServiceContract.ConversationNavigationControlPath,
                    body =
                        json.encodeToString(
                            VexLifeProdServiceContract.ConversationNavigationControlRequest(
                                controlRef =
                                    VexLifeConversationNavigationFamily.ControlStartNewFresh,
                                requestRef =
                                    "request.navigation-gate.start-new.001",
                            ),
                        ),
                )
            assertEquals(
                409,
                navigation.statusCode(),
                navigation.body(),
            )
            assertTrue(
                navigation.body()
                    .contains(
                        "CONVERSATION_NAVIGATION_NOT_LAWFUL_NOW",
                    ),
            )
            assertEquals(
                selectedBefore,
                VexLifeConversationNavigationOwner.observe(
                    root,
                )
                    .address,
                "blocked navigation must not mutate selected Conversation",
            )
            assertEquals(
                1,
                DirectConversationAddressDirectory
                    .list(
                        root,
                    )
                    .size,
                "blocked Start New must not materialize another Conversation",
            )
        } finally {
            release.countDown()
            sendThread
                ?.join(
                    10_000L,
                )
            runCatching {
                service
                    ?.close()
            }
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun conversationTitleServicePersistsHumanTitleAndReturnsAuthoritativeNavigation() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-conversation-title-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        try {
            bootstrapHome(
                root,
            )
            val address =
                (
                    VexLifeConversationNavigationOwner.realize(
                        productHome = root,
                        control =
                            VexLifeConversationNavigationFamily.StartNewFresh(
                                VexLifeConversationNavigationFamily.StartRequestRef(
                                    "request.title-service.001",
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-11-30T20:10:00Z",
                            ),
                    )
                        .currentState as
                        VexLifeConversationNavigationFamily.Current
                    )
                    .address
            var modelTurns = 0

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            modelTurns += 1
                            error(
                                "Conversation title service test must not run a model turn",
                            )
                        },
                )
                .use {
                    service ->
                    val renamed =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationTitleControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationTitleControlRequest(
                                        controlRef =
                                            VexLifeConversationTitleFamily.ControlRename,
                                        threadRef =
                                            address.threadRef,
                                        channelRef =
                                            address.channelRef,
                                        title =
                                            "Weekend planning",
                                    ),
                                ),
                        )
                    assertEquals(
                        200,
                        renamed.statusCode(),
                        renamed.body(),
                    )
                    val renamedResult =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTitleControlResult>(
                            renamed.body(),
                        )
                    assertEquals(
                        "Weekend planning",
                        renamedResult.title,
                    )
                    assertTrue(
                        renamedResult.titleMutationPerformed,
                    )
                    assertEquals(
                        "Weekend planning",
                        renamedResult.navigation.conversations
                            .single {
                                it.threadRef ==
                                    address.threadRef
                            }
                            .title,
                    )

                    val cleared =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationTitleControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationTitleControlRequest(
                                        controlRef =
                                            VexLifeConversationTitleFamily.ControlClear,
                                        threadRef =
                                            address.threadRef,
                                        channelRef =
                                            address.channelRef,
                                    ),
                                ),
                        )
                    assertEquals(
                        200,
                        cleared.statusCode(),
                        cleared.body(),
                    )
                    val clearedResult =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationTitleControlResult>(
                            cleared.body(),
                        )
                    assertNull(
                        clearedResult.title,
                    )
                    assertNull(
                        clearedResult.navigation.conversations
                            .single {
                                it.threadRef ==
                                    address.threadRef
                            }
                            .title,
                    )
                    assertEquals(
                        0,
                        modelTurns,
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun retiredLegacyConversationDoesNotBlockServiceRestart() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-retired-legacy-restart-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )
        val legacy =
            vexlife.conversation.VexLifeConversationSelection.LegacyDirect

        try {
            bootstrapHome(
                root,
            )
            val survivor =
                (
                    VexLifeConversationNavigationOwner.realize(
                        productHome = root,
                        control =
                            VexLifeConversationNavigationFamily.StartNewFresh(
                                VexLifeConversationNavigationFamily.StartRequestRef(
                                    "request.retired-legacy-restart.survivor.001",
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-12-03T19:00:00Z",
                            ),
                    )
                        .currentState as
                        VexLifeConversationNavigationFamily.Current
                    )
                    .address

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "retired legacy restart test must not run a model turn",
                            )
                        },
                )
                .use {
                    service ->
                    val response =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationRetirementControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationRetirementControlRequest(
                                        controlRef =
                                            VexLifeConversationRetirementFamily.ControlDelete,
                                        threadRef =
                                            legacy.threadRef,
                                        channelRef =
                                            legacy.channelRef,
                                        retirementRef =
                                            "retirement.service.legacy-restart.001",
                                    ),
                                ),
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                        response.body(),
                    )
                    assertNotNull(
                        VexLifeConversationRetirementFrontier.readCurrent(
                            productHome = root,
                            threadRef = legacy.threadRef,
                        ),
                    )
                }

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "b".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "retired legacy restart test must not run a model turn",
                            )
                        },
                )
                .use {
                    service ->
                    assertTrue(
                        service.origin.isNotBlank(),
                    )
                    val navigation =
                        VexLifeConversationNavigationOwner.observe(
                            root,
                        ) as
                            VexLifeConversationNavigationFamily.Current
                    assertEquals(
                        survivor.threadRef,
                        navigation.address.threadRef,
                    )
                    assertEquals(
                        survivor.channelRef,
                        navigation.address.channelRef,
                    )
                    assertNotNull(
                        VexLifeConversationRetirementFrontier.readCurrent(
                            productHome = root,
                            threadRef = legacy.threadRef,
                        ),
                        "service restart must not resurrect or remove the retired legacy Conversation",
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun nonSelectedConversationRetirementServiceConvergesAndProjectsWorkloadTiming() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-service-conversation-retirement-",
            )
                .toAbsolutePath()
        val root =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            bootstrapHome(
                root,
            )
            val target =
                (
                    VexLifeConversationNavigationOwner.realize(
                        productHome = root,
                        control =
                            VexLifeConversationNavigationFamily.StartNewFresh(
                                VexLifeConversationNavigationFamily.StartRequestRef(
                                    "request.retirement-service.target.001",
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-11-30T10:00:00Z",
                            ),
                    )
                        .currentState as
                        VexLifeConversationNavigationFamily.Current
                    )
                    .address
            val survivor =
                (
                    VexLifeConversationNavigationOwner.realize(
                        productHome = root,
                        control =
                            VexLifeConversationNavigationFamily.StartNewFresh(
                                VexLifeConversationNavigationFamily.StartRequestRef(
                                    "request.retirement-service.survivor.001",
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-11-30T10:00:01Z",
                            ),
                    )
                        .currentState as
                        VexLifeConversationNavigationFamily.Current
                    )
                    .address

            VexLifeProdLocalService
                .startForTest(
                    sourceSha =
                        "a".repeat(
                            40,
                        ),
                    setup =
                        setup(
                            root,
                        ),
                    turnExecutor =
                        VexLifeProdLocalService.TurnExecutor {
                            _,
                            _,
                            ->
                            error(
                                "Conversation retirement service test must not run a model turn",
                            )
                        },
                )
                .use {
                    service ->
                    val request =
                        VexLifeProdServiceContract.ConversationRetirementControlRequest(
                            controlRef =
                                VexLifeConversationRetirementFamily.ControlDelete,
                            threadRef =
                                target.threadRef,
                            channelRef =
                                target.channelRef,
                            retirementRef =
                                "retirement.service.target.001",
                        )
                    val response =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationRetirementControlPath,
                            body =
                                json.encodeToString(
                                    request,
                                ),
                        )
                    assertEquals(
                        200,
                        response.statusCode(),
                        response.body(),
                    )
                    val completed =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationRetirementControlResult>(
                            response.body(),
                        )
                    assertEquals(
                        VexLifeProdServiceContract.ConversationRetirementStateCompleted,
                        completed.state,
                    )
                    assertEquals(
                        "RELATIONSHIP_QUARANTINED",
                        completed.completedPhase,
                    )
                    assertEquals(
                        3,
                        completed.workload
                            ?.addressDirectoryCount,
                        "legacy direct identity + retirement target + selected survivor",
                    )
                    assertEquals(
                        0,
                        completed.workload
                            ?.targetTurnCount,
                    )
                    assertEquals(
                        0,
                        completed.workload
                            ?.targetRequestResourceCount,
                    )
                    assertTrue(
                        requireNotNull(
                            completed.timing,
                        )
                            .totalNanos >=
                            0,
                    )
                    assertTrue(
                        completed.effectsPerformedNow ==
                            true,
                    )
                    assertTrue(
                        completed.navigation.conversations.none {
                            it.threadRef ==
                                target.threadRef
                        },
                    )
                    assertEquals(
                        survivor.threadRef,
                        completed.navigation.selectedThreadRef,
                    )

                    val retry =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationRetirementControlPath,
                            body =
                                json.encodeToString(
                                    request,
                                ),
                        )
                    assertEquals(
                        200,
                        retry.statusCode(),
                        retry.body(),
                    )
                    val retried =
                        json.decodeFromString<VexLifeProdServiceContract.ConversationRetirementControlResult>(
                            retry.body(),
                        )
                    assertTrue(
                        retried.resumedFromFrontier ==
                            true,
                    )
                    assertTrue(
                        retried.effectsPerformedNow ==
                            false,
                    )

                    val selectedDelete =
                        postJson(
                            origin = service.origin,
                            path =
                                VexLifeProdServiceContract.ConversationRetirementControlPath,
                            body =
                                json.encodeToString(
                                    VexLifeProdServiceContract.ConversationRetirementControlRequest(
                                        controlRef =
                                            VexLifeConversationRetirementFamily.ControlDelete,
                                        threadRef =
                                            survivor.threadRef,
                                        channelRef =
                                            survivor.channelRef,
                                        retirementRef =
                                            "retirement.service.selected.001",
                                    ),
                                ),
                        )
                    assertEquals(
                        409,
                        selectedDelete.statusCode(),
                        selectedDelete.body(),
                    )
                    assertTrue(
                        selectedDelete.body()
                            .contains(
                                "SELECTED_CONVERSATION_REQUIRES_REPLACEMENT",
                            ),
                    )
                    assertNull(
                        VexLifeConversationRetirementFrontier.readCurrent(
                            productHome = root,
                            threadRef = survivor.threadRef,
                        ),
                    )
                }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

}

// [VXG RealForever]
