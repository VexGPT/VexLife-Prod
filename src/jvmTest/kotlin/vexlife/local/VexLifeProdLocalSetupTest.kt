package vexlife.local

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import vexlife.contract.VexContractJson
import vexlife.conversation.DirectConversationStore
import vexlife.continuity.VexLifeBgeM3ArtifactMaterialization
import vexlife.continuity.VexLifeBgeM3MacPythonEnvironment
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.home.VexLifeProdHome
import vexlife.home.VexLifeProdHomeFiles
import vexlife.logging.VexLogger
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeEffectBoundary
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.model.heretic.HereticRuntimeState
import vexlife.model.heretic.runtime.FileHereticModelConfigurationStore
import vexlife.model.heretic.runtime.FileHereticRuntimeConfigurationStore
import vexlife.model.heretic.runtime.HereticArtifactMaterialization
import vexlife.model.heretic.runtime.HereticMacHostProfile
import vexlife.model.heretic.runtime.HereticPersistentRuntime
import vexlife.model.heretic.runtime.HereticPythonEnvironment
import vexlife.model.heretic.runtime.StableVexLifeHereticRuntimeCompatibility
import vexlife.platform.macos.MacUserLaunchdProcess
import vexlife.platform.python.ManagedPython

class VexLifeProdLocalSetupTest {
    private fun eligibleHost(): HereticMacHostProfile.Result =
        HereticMacHostProfile.evaluate(
            HereticMacHostProfile.Observation(
                platform = "darwin",
                architecture = "arm64",
                chipModel = "Apple M4 Pro",
                // Plenty of host memory must not silently upgrade the Product's 4B first run.
                totalMemoryBytes = 64L * 1024L * 1024L * 1024L,
            )
        )

    private fun unsupportedHost(): HereticMacHostProfile.Result =
        HereticMacHostProfile.evaluate(
            HereticMacHostProfile.Observation(
                platform = "linux",
                architecture = "x86_64",
                chipModel = null,
                totalMemoryBytes = 4L * 1024L * 1024L * 1024L,
            )
        )

    private fun managedPython(
        home: Path,
        state: String = "INSTALLED_VERIFIED",
    ): ManagedPython.Result =
        ManagedPython.Result(
            state = state,
            pythonVersion = HereticProductIdentity.PythonVersion,
            pythonPath =
                home.resolve("runtime/python/managed/cpython-3.14.7/bin/python3.14").toString(),
            pythonInstallRoot = home.resolve(ManagedPython.PythonInstallRelativePath).toString(),
            uvVersion = ManagedPython.UvVersion,
            uvPath = home.resolve(ManagedPython.UvToolRelativePath).resolve("uv").toString(),
            uvArchiveSha256 = ManagedPython.UvMacArm64ArchiveSha256,
            uvReleaseSourceCommit = ManagedPython.UvReleaseSourceCommit,
            uvAcquisitionPerformed = state == "INSTALLED_VERIFIED",
            pythonInstallationPerformed = state == "INSTALLED_VERIFIED",
            globalBinMutationPerformed = false,
        )

    private fun materialization(
        home: Path,
        model: HereticModelCatalog.Entry = HereticModelCatalog.FirstRunDefault,
        reuse: Boolean = false,
    ): HereticArtifactMaterialization.Result =
        HereticArtifactMaterialization.Result(
            modelPath =
                home.resolve(model.modelRootRelativePath)
                    .resolve(model.providerRevision)
                    .toString(),
            providerRevision = model.providerRevision,
            contentSetSha256 = model.identity.artifactContentSetSha256,
            memberCount = model.members.size,
            totalBytes = model.totalBytes,
            reusedMemberCount =
                if (reuse) {
                    model.members.size
                } else {
                    0
                },
            acquiredMemberCount =
                if (reuse) {
                    0
                } else {
                    model.members.size
                },
            acquisitionPerformed = !reuse,
            artifactMutationPerformed = !reuse,
        )

    private fun environment(
        home: Path,
        state: String = "CREATED_VERIFIED",
    ): HereticPythonEnvironment.Result {
        val root =
            home.resolve("runtime/heretic/" + HereticPythonEnvironment.EnvironmentDirectoryName)

        return HereticPythonEnvironment.Result(
            state = state,
            pythonEnvironmentRoot = root.toString(),
            pythonPath = root.resolve("bin/python").toString(),
            pythonVersion = HereticProductIdentity.PythonVersion,
            mlxLmVersion = HereticProductIdentity.MlxLmVersion,
            pipReportPath = root.resolve(HereticPythonEnvironment.InstallReportFilename).toString(),
            environmentMutationPerformed = state == "CREATED_VERIFIED",
        )
    }

    private fun semanticArtifactMaterialization(
        home: Path,
    ): VexLifeBgeM3ArtifactMaterialization.Result =
        VexLifeBgeM3ArtifactMaterialization.Result(
            observation =
                VexLifeBgeM3ArtifactMaterialization.Observation(
                    artifactRef =
                        VexLifeBgeM3ArtifactMaterialization.ArtifactRef,
                    root =
                        VexLifeBgeM3ArtifactMaterialization
                            .modelRoot(
                                home,
                            )
                            .toString(),
                    state =
                        VexLifeBgeM3ArtifactMaterialization.PresenceState.PRESENT,
                    totalBytes =
                        VexLifeBgeM3ArtifactMaterialization.TotalBytes,
                    verifiedBytes =
                        VexLifeBgeM3ArtifactMaterialization.TotalBytes,
                    members =
                        VexLifeBgeM3ArtifactMaterialization.Members.map {
                            member ->
                            VexLifeBgeM3ArtifactMaterialization.MemberObservation(
                                member =
                                    member,
                                state =
                                    VexLifeBgeM3ArtifactMaterialization.MemberState.VERIFIED,
                                actualBytes =
                                    member.expectedBytes,
                                actualSha256 =
                                    member.expectedSha256,
                            )
                        },
                ),
            acquiredMemberCount =
                0,
            artifactMutationPerformed =
                false,
        )

    private fun semanticEnvironment(
        home: Path,
        state: String = "CREATED_VERIFIED",
    ): VexLifeBgeM3MacPythonEnvironment.Result {
        val root =
            VexLifeBgeM3MacPythonEnvironment.environmentRoot(
                home,
            )
        return VexLifeBgeM3MacPythonEnvironment.Result(
            state =
                state,
            environmentRoot =
                root.toString(),
            pythonPath =
                VexLifeBgeM3MacPythonEnvironment
                    .pythonPath(
                        root,
                    )
                    .toString(),
            requirementsPath =
                root.resolve(
                    VexLifeBgeM3MacPythonEnvironment.RequirementsFilename,
                )
                    .toString(),
            requirementsSha256 =
                VexLifeBgeM3MacPythonEnvironment.RequirementsSha256,
            pipReportPath =
                root.resolve(
                    VexLifeBgeM3MacPythonEnvironment.InstallReportFilename,
                )
                    .toString(),
            pipReportSha256 =
                "c".repeat(
                    64,
                ),
            pythonVersion =
                VexLifeBgeM3MacPythonEnvironment.PythonVersion,
            numpyVersion =
                VexLifeBgeM3MacPythonEnvironment.NumPyVersion,
            onnxRuntimeVersion =
                VexLifeBgeM3MacPythonEnvironment.OnnxRuntimeVersion,
            transformersVersion =
                VexLifeBgeM3MacPythonEnvironment.TransformersVersion,
            huggingFaceHubVersion =
                VexLifeBgeM3MacPythonEnvironment.HuggingFaceHubVersion,
            environmentFingerprintSha256 =
                "d".repeat(
                    64,
                ),
            environmentMutationPerformed =
                state ==
                    "CREATED_VERIFIED",
        )
    }

    private fun qualifiedEvidence(
        model: HereticModelCatalog.Entry,
        receiptRef: String,
    ): HereticModelConfiguration.QualifiedRuntimeEvidence {
        val identity =
            model.identity
        return HereticModelConfiguration.QualifiedRuntimeEvidence(
            runtimeReceiptRef = receiptRef,
            runtimeState = HereticRuntimeState.Qualified,
            modelRef = model.modelRef,
            modelProfileRef = identity.modelProfileRef,
            artifactRef = identity.artifactSetRef,
            artifactContentSetSha256 = identity.artifactContentSetSha256,
            runtimeAdapterRef = identity.runtimeAdapterRef,
            runtimeClass = identity.runtimeClass,
            endpoint = identity.endpoint,
            requestModel = identity.requestModel,
            qualification = HereticRuntimeQualification.qualified(),
        )
    }

    private fun runtimeResult(
        binding: HereticPersistentRuntime.Binding,
    ): HereticPersistentRuntime.StartResult {
        val pid =
            4242L
        val qualification =
            HereticRuntimeQualification.qualified()
        val model =
            binding.model
        val identity =
            model.identity
        val receipt =
            HereticPersistentRuntime.Receipt(
                schemaVersion = HereticPersistentRuntime.ReceiptSchema,
                receiptRef = "receipt.vexlife-prod.heretic-persistent-runtime.test",
                state = HereticRuntimeState.Qualified,
                formedAt = "2026-11-04T18:00:00-08:00",
                authorityRef = binding.authorityRef,
                modelRef = model.modelRef,
                modelProfileRef = identity.modelProfileRef,
                artifactRef = identity.artifactSetRef,
                artifactCustodyEvidenceRef = identity.artifactCustodyEvidenceRef,
                artifactContentSetSha256 = identity.artifactContentSetSha256,
                runtimeAdapterRef = identity.runtimeAdapterRef,
                runtimeClass = identity.runtimeClass,
                transportClass = identity.transportClass,
                hostExecutionProfileRef = identity.hostExecutionProfileRef,
                pythonVersion = identity.pythonVersion,
                mlxLmVersion = identity.mlxLmVersion,
                trainerSourceCommit = identity.trainerSourceCommit,
                modelPath = binding.modelPath,
                pythonPath = binding.pythonPath,
                pythonEnvironmentRoot = binding.pythonEnvironmentRoot,
                endpoint = identity.endpoint,
                requestModel = identity.requestModel,
                implementationIdentity = binding.implementationIdentity,
                runtime =
                    HereticPersistentRuntime.RuntimeProcess(
                        pid = pid,
                        processGroupId = pid,
                        exactOwnedDetachedGroup = true,
                        args = HereticPersistentRuntime.serverArgs(binding),
                        processSubstrate =
                            MacUserLaunchdProcess.Receipt(
                                schemaVersion = MacUserLaunchdProcess.Schema,
                                substrateRef = MacUserLaunchdProcess.SubstrateRef,
                                label = "com.vexlife.prod.heretic.test",
                                domainTarget = "gui/501",
                                plistPath = "/tmp/vexlife-prod-test/heretic.plist",
                                programPath = binding.pythonPath,
                                programArguments = emptyList(),
                                workingDirectory = binding.pythonEnvironmentRoot,
                                stdoutPath = "/tmp/vexlife-prod-test/heretic.out.log",
                                stderrPath = "/tmp/vexlife-prod-test/heretic.err.log",
                                environment = emptyMap(),
                                keepAlive = false,
                                pid = pid,
                            ),
                    ),
                effects = HereticRuntimeEffectBoundary.QualifiedRuntime,
                qualification = qualification,
            )

        return HereticPersistentRuntime.StartResult(
            disposition = "STARTED_NEW_EXACT_MLX_RUNTIME",
            pid = pid,
            endpoint = identity.endpoint,
            requestModel = identity.requestModel,
            receipt = receipt,
            receiptWritePerformed = true,
            qualification = qualification,
        )
    }

    private fun sessionResult(
        evidence: HereticModelConfiguration.QualifiedRuntimeEvidence,
    ): VexLifeProdLocalSetup.Result =
        VexLifeProdLocalSetup.Result(
            state = "LOCAL_HERETIC_FOUNDATION_READY",
            productHome = "/tmp/vexlife-prod-session-test",
            homeDisposition = "EXISTING_CANONICAL_VEXLIFE_HOME_BOUND",
            modelSelectionDisposition = "HERETIC_ALREADY_BOUND",
            managedPythonDisposition = "REUSED_VERIFIED",
            artifactDisposition = "HERETIC_ARTIFACTS_MATERIALIZED_EXACT",
            environmentDisposition = "REUSED_VERIFIED",
            runtimeDisposition = "REUSED_EXACT_OWNED_MLX_RUNTIME",
            modelBindingDisposition = "HERETIC_ALREADY_BOUND",
            modelConfigurationState = HereticModelConfiguration.State.BoundProductModel,
            qualifiedRuntimeEvidence = evidence,
            endpoint = evidence.endpoint,
            requestModel = evidence.requestModel,
        )

    @Test
    fun newTurnExplicitGenerationUnavailableRecoversExactlyOnce() {
        val current =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.current",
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
        val recovered =
            current.copy(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.recovered",
            )
        var recoveryCalls = 0

        val session =
            VexLifeProdLocalSetup.Session(
                result = sessionResult(current),
                currentRuntimeEvidence = { current },
                generationReadiness = {
                    HereticPersistentRuntime.GenerationReadiness.Unavailable
                },
                recoverRuntimeEvidence = {
                    recoveryCalls += 1
                    recovered
                },
                releaseRuntime = {
                    error("currentness-only fixture must not close")
                },
            )

        assertEquals(
            recovered,
            session.currentQualifiedRuntimeEvidence(),
        )
        assertEquals(
            1,
            recoveryCalls,
        )
    }

    @Test
    fun newTurnUnknownGenerationReadinessHoldsWithoutRecovery() {
        val current =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.current",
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
        var recoveryCalls = 0

        val session =
            VexLifeProdLocalSetup.Session(
                result = sessionResult(current),
                currentRuntimeEvidence = { current },
                generationReadiness = {
                    HereticPersistentRuntime.GenerationReadiness.Unknown
                },
                recoverRuntimeEvidence = {
                    recoveryCalls += 1
                    current
                },
                releaseRuntime = {
                    error("currentness-only fixture must not close")
                },
            )

        val error =
            assertFailsWith<IllegalStateException> {
                session.currentQualifiedRuntimeEvidence()
            }

        assertTrue(
            error.message?.contains(
                "generation readiness is unknown",
            ) ==
                true,
        )
        assertEquals(
            0,
            recoveryCalls,
        )
    }

    @Test
    fun sameTurnRuntimeReobservationNeverChecksReadinessOrRecovers() {
        val current =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.same-turn",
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
        var readinessCalls = 0
        var recoveryCalls = 0

        val session =
            VexLifeProdLocalSetup.Session(
                result = sessionResult(current),
                currentRuntimeEvidence = { current },
                generationReadiness = {
                    readinessCalls += 1
                    HereticPersistentRuntime.GenerationReadiness.Unavailable
                },
                recoverRuntimeEvidence = {
                    recoveryCalls += 1
                    current
                },
                releaseRuntime = {
                    error("currentness-only fixture must not close")
                },
            )

        assertEquals(
            current,
            session.observeCurrentQualifiedRuntimeEvidence(),
        )
        assertEquals(
            0,
            readinessCalls,
        )
        assertEquals(
            0,
            recoveryCalls,
        )
    }

    private fun hooks(
        trace: MutableList<String>,
        host: HereticMacHostProfile.Result = eligibleHost(),
        reuse: Boolean = false,
    ): VexLifeProdLocalSetup.Hooks =
        VexLifeProdLocalSetup.Hooks(
            observeHost = {
                trace += "HOST"
                host
            },
            deviceName = {
                trace += "DEVICE"
                "Test Mac"
            },
            now = {
                trace += "NOW"
                "2026-11-04T18:00:00-08:00"
            },
            observeConversationWriter = {
                trace += "WRITER_CURRENTNESS"
                DirectConversationStore.ThreadWriterCurrentness(
                    state = "IDLE",
                    ownerState = null,
                    instanceRef = null,
                    leaseSha256 = null,
                    recoveryRequired = false,
                )
            },
            recoverConversationWriter = { _, _, _ ->
                error("idle test writer must not recover")
            },
            ensureManagedPython = { home, _ ->
                trace += "MANAGED_PYTHON"
                managedPython(
                    home,
                    if (reuse) {
                        "REUSED_VERIFIED"
                    } else {
                        "INSTALLED_VERIFIED"
                    },
                )
            },
            materializeArtifacts = { home, _, model ->
                trace += "ARTIFACTS"
                materialization(
                    home = home,
                    model = model,
                    reuse = reuse,
                )
            },
            ensureHereticEnvironment = { _, home, _ ->
                trace += "HERETIC_ENVIRONMENT"
                environment(
                    home,
                    if (reuse) {
                        "REUSED_VERIFIED"
                    } else {
                        "CREATED_VERIFIED"
                    },
                )
            },
            ensureVisualEnvironment = { _, _ ->
                trace += "VISUAL_ENVIRONMENT"
                null
            },
            ensureSemanticArtifacts = { home, _ ->
                trace +=
                    "SEMANTIC_ARTIFACTS"
                semanticArtifactMaterialization(
                    home,
                )
            },
            ensureSemanticEnvironment = { _, home, _ ->
                trace +=
                    "SEMANTIC_ENVIRONMENT"
                semanticEnvironment(
                    home,
                    if (
                        reuse
                    ) {
                        "REUSED_VERIFIED"
                    } else {
                        "CREATED_VERIFIED"
                    },
                )
            },
            captureStableRuntimeRelease = { _, _ ->
                {
                    trace +=
                        "RELEASE_STABLE_RUNTIME"
                }
            },
            observeCurrentProductRuntime = { _, binding, store ->
                trace += "PRODUCT_RUNTIME_CURRENTNESS"
                val runtime =
                    runtimeResult(
                        binding,
                    )
                store.write(
                    runtime.receipt,
                )
                HereticPersistentRuntime.configurationEvidence(
                    binding = binding,
                    receipt = runtime.receipt,
                )
            },
            startRuntime = { _, binding, store ->
                trace += "RUNTIME"
                runtimeResult(
                    binding,
                )
                    .also {
                        runtime ->
                        store.write(
                            runtime.receipt,
                        )
                    }
            },
        )

    @Test
    fun macRuntimeSessionCloseRetriesFailedReleaseAndBecomesIdempotentAfterVerifiedRelease() {
        val current =
            HereticModelConfiguration.QualifiedRuntimeEvidence(
                runtimeReceiptRef = "receipt.vexlife-prod.heretic.close",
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
        var releaseCalls =
            0
        val session =
            VexLifeProdLocalSetup.Session(
                result = sessionResult(current),
                currentRuntimeEvidence = { current },
                releaseRuntime = {
                    releaseCalls +=
                        1
                    if (
                        releaseCalls ==
                            1
                    ) {
                        error(
                            "transient retirement failure",
                        )
                    }
                },
            )

        assertFailsWith<IllegalStateException> {
            session.close()
        }
        assertEquals(
            1,
            releaseCalls,
        )

        session.close()
        session.close()
        session.releaseSustainedRuntime()

        assertEquals(
            2,
            releaseCalls,
            "successful exact runtime release is terminal and later close aliases are idempotent",
        )
    }


    @Test
    fun setupDefaultsUnsupportedHistoricalSelectionBeforeFormingRuntimeRequirements() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-local-setup-selection-convergence-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val trace =
            mutableListOf<String>()
        try {
            val fixture =
                CanonicalVexLifeHomeFixture.form(
                    home,
                )
            val store =
                FileHereticModelConfigurationStore(
                    home,
                )
            store.selectHeretic(
                fixture.manifest,
            )
            val current =
                assertIs<FileHereticModelConfigurationStore.Snapshot.Heretic>(
                    store.read(
                        fixture.manifest,
                    ),
                )
                    .value
            Files.writeString(
                home.resolve(
                    VexLifeProdHome.ModelConfigurationRelativePath,
                ),
                VexContractJson.encode(
                    current.copy(
                        modelRef = "model.vexlife-prod.experimental.gpt-oss.removed",
                        modelProfileRef =
                            "model-profile.vexlife-prod.experimental.gpt-oss.removed",
                        artifactRef = "artifact.vexlife-prod.experimental.gpt-oss.removed",
                        artifactContentSetSha256 = "b".repeat(64),
                    ),
                ),
            )

            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks = hooks(trace),
                )

            assertEquals(
                "HERETIC_DEFAULTED_UNSUPPORTED_SELECTION_PENDING",
                result.modelSelectionDisposition,
            )
            assertEquals(
                HereticModelCatalog.FirstRunDefault.modelRef,
                result.qualifiedRuntimeEvidence.modelRef,
            )
            assertTrue("ARTIFACTS" in trace)
            assertTrue("RUNTIME" in trace)
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun establishedCanonicalHomeComposesRuntimeWithoutIdentityRewrite() {
        val parent = Files.createTempDirectory("vexlife-prod-local-setup-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            val fixture = CanonicalVexLifeHomeFixture.form(home)
            val homeBefore = Files.readString(home.resolve("config/home.json"))
            val deviceBefore =
                Files.readString(home.resolve("devices/${fixture.installation.deviceRef}.json"))
            val modelBefore = Files.readString(home.resolve("config/model.json"))

            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks = hooks(trace),
                )

            assertEquals("LOCAL_HERETIC_FOUNDATION_READY", result.state)
            assertEquals(
                HereticRuntimeState.Qualified,
                result.qualifiedRuntimeEvidence.runtimeState,
            )
            assertEquals("EXISTING_CANONICAL_VEXLIFE_HOME_BOUND", result.homeDisposition)
            assertEquals("HERETIC_SELECTED_PENDING", result.modelSelectionDisposition)
            assertEquals("HERETIC_BOUND_TO_QUALIFIED_RUNTIME", result.modelBindingDisposition)
            assertEquals(
                HereticModelConfiguration.State.BoundProductModel,
                result.modelConfigurationState,
            )
            assertEquals(
                2,
                result.promptCacheEntryLimit,
            )
            assertEquals(
                2,
                FileHereticRuntimeConfigurationStore(
                    home,
                )
                    .requireEffective(
                        model = HereticModelCatalog.FirstRunDefault,
                        realization =
                            requireNotNull(
                                HereticRuntimeRealization.resolve(
                                    model = HereticModelCatalog.FirstRunDefault,
                                    target = HereticRuntimeRealization.MacArm64,
                                ),
                            ),
                    )
                    .promptCacheEntries,
            )
            assertEquals(HereticProductIdentity.Endpoint, result.endpoint)
            assertEquals(
                "HELD_NOT_AVAILABLE",
                result.visualEnvironmentDisposition,
            )
            assertEquals(
                "PRESENT",
                result.semanticArtifactDisposition,
            )
            assertEquals(
                "CREATED_VERIFIED",
                result.semanticEnvironmentDisposition,
            )
            assertEquals(
                listOf(
                    "HOST",
                    "WRITER_CURRENTNESS",
                    "MANAGED_PYTHON",
                    "ARTIFACTS",
                    "HERETIC_ENVIRONMENT",
                    "VISUAL_ENVIRONMENT",
                    "SEMANTIC_ARTIFACTS",
                    "SEMANTIC_ENVIRONMENT",
                    "RUNTIME",
                ),
                trace,
            )

            val current =
                assertIs<FileHereticModelConfigurationStore.Snapshot.Heretic>(
                    FileHereticModelConfigurationStore(home).read(fixture.manifest)
                )
            assertTrue(HereticModelConfiguration.isBound(current.value))
            assertTrue(
                Files.isRegularFile(home.resolve(VexLifeProdHome.ModelConfigurationRelativePath))
            )
            assertEquals(homeBefore, Files.readString(home.resolve("config/home.json")))
            assertEquals(
                deviceBefore,
                Files.readString(home.resolve("devices/${fixture.installation.deviceRef}.json")),
            )
            assertEquals(modelBefore, Files.readString(home.resolve("config/model.json")))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun abandonedConversationWriterRecoversExactlyBeforeRuntimeEffects() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-writer-recovery-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()
        var observationCount = 0
        val leaseSha256 = "a".repeat(64)
        val instanceRef = "instance.vexlife.writer.abandoned.test"

        try {
            CanonicalVexLifeHomeFixture.form(home)

            val base = hooks(trace)
            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks =
                        base.copy(
                            observeConversationWriter = {
                                trace += "WRITER_CURRENTNESS"
                                observationCount += 1
                                if (observationCount == 1) {
                                    DirectConversationStore.ThreadWriterCurrentness(
                                        state = "RECOVERY_REQUIRED",
                                        ownerState = "ABSENT",
                                        instanceRef = instanceRef,
                                        leaseSha256 = leaseSha256,
                                        recoveryRequired = true,
                                    )
                                } else {
                                    DirectConversationStore.ThreadWriterCurrentness(
                                        state = "IDLE",
                                        ownerState = null,
                                        instanceRef = null,
                                        leaseSha256 = null,
                                        recoveryRequired = false,
                                    )
                                }
                            },
                            recoverConversationWriter = {
                                _,
                                observedInstanceRef,
                                observedLeaseSha256 ->
                                trace += "WRITER_RECOVERY"
                                assertEquals(instanceRef, observedInstanceRef)
                                assertEquals(leaseSha256, observedLeaseSha256)
                                true
                            },
                        ),
                )

            assertEquals("LOCAL_HERETIC_FOUNDATION_READY", result.state)
            assertEquals(
                listOf(
                    "HOST",
                    "WRITER_CURRENTNESS",
                    "WRITER_RECOVERY",
                    "WRITER_CURRENTNESS",
                    "MANAGED_PYTHON",
                    "ARTIFACTS",
                    "HERETIC_ENVIRONMENT",
                    "VISUAL_ENVIRONMENT",
                    "SEMANTIC_ARTIFACTS",
                    "SEMANTIC_ENVIRONMENT",
                    "RUNTIME",
                ),
                trace,
            )
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun semanticPreparationFailureHoldsAccelerationAndStillQualifiesTextRuntime() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-local-setup-semantic-held-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val trace =
            mutableListOf<String>()

        try {
            CanonicalVexLifeHomeFixture.form(
                home,
            )
            val base =
                hooks(
                    trace,
                )
            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome =
                        home,
                    allowAcquisition =
                        true,
                    hooks =
                        base.copy(
                            ensureSemanticArtifacts = {
                                _,
                                _,
                                ->
                                trace +=
                                    "SEMANTIC_ARTIFACTS_FAILED"
                                error(
                                    "simulated semantic artifact preparation failure",
                                )
                            },
                            ensureSemanticEnvironment = {
                                _,
                                _,
                                _,
                                ->
                                error(
                                    "semantic environment must not run after artifact preparation failure",
                                )
                            },
                        ),
                )

            assertEquals(
                "LOCAL_HERETIC_FOUNDATION_READY",
                result.state,
            )
            assertEquals(
                "HELD_PREPARATION_FAILED",
                result.semanticArtifactDisposition,
            )
            assertEquals(
                "HELD_PREPARATION_FAILED",
                result.semanticEnvironmentDisposition,
            )
            assertTrue(
                "SEMANTIC_ARTIFACTS_FAILED" in
                    trace,
            )
            assertTrue(
                "RUNTIME" in
                    trace,
                "semantic acceleration failure must not prevent the selected conversational runtime from qualifying",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun visualPreparationFailureHoldsVisualAndStillQualifiesTextRuntime() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-local-setup-visual-held-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val trace =
            mutableListOf<String>()
        try {
            CanonicalVexLifeHomeFixture.form(
                home,
            )
            val base =
                hooks(
                    trace,
                )

            VexLogger.capturing {
                records ->
                val result =
                    VexLifeProdLocalSetup.establishAt(
                        productHome = home,
                        allowAcquisition = true,
                        hooks =
                            base.copy(
                                ensureVisualEnvironment = {
                                    _,
                                    _,
                                    ->
                                    trace +=
                                        "VISUAL_ENVIRONMENT"
                                    error(
                                        "visual package source unavailable",
                                    )
                                },
                            ),
                    )

                assertEquals(
                    "LOCAL_HERETIC_FOUNDATION_READY",
                    result.state,
                )
                assertEquals(
                    HereticRuntimeState.Qualified,
                    result.qualifiedRuntimeEvidence.runtimeState,
                )
                assertEquals(
                    "HELD_PREPARATION_FAILED",
                    result.visualEnvironmentDisposition,
                )
                assertTrue(
                    "RUNTIME" in
                        trace,
                    "optional visual preparation must not block text runtime qualification",
                )
                val held =
                    records.single {
                        it.fact ==
                            VexLogger.Fact.VisualRuntimePreparationHeld.wire
                    }
                assertEquals(
                    "setup",
                    held.owner,
                )
                assertEquals(
                    "HELD_PREPARATION_FAILED",
                    held.refs[
                        "visualState"
                    ],
                )
                assertTrue(
                    held.detail?.contains(
                        "visual package source unavailable",
                    ) ==
                        true,
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun priorStableLaunchContractMigratesBeforeCurrentProductRuntimeStart() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-local-setup-migrate-stable-runtime-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val trace =
            mutableListOf<String>()

        try {
            val fixture =
                CanonicalVexLifeHomeFixture.form(
                    home,
                )
            FileHereticModelConfigurationStore(
                home,
            )
                .selectModel(
                    fixture.manifest,
                    HereticModelCatalog.Models.Qwen27B,
                )
            val stableEvidence =
                qualifiedEvidence(
                    model = HereticModelCatalog.Models.Qwen27B,
                    receiptRef = "receipt.vexlife.heretic-persistent-runtime.prior.test",
                )
            val base =
                hooks(
                    trace,
                )
            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks =
                        base.copy(
                            observeStableRuntime = { _, _ ->
                                trace += "STABLE_RUNTIME"
                                StableVexLifeHereticRuntimeCompatibility.Observation(
                                    evidence = stableEvidence,
                                    receiptRelativePath =
                                        HereticProductIdentity.StableRuntimeReceiptRelativePath,
                                    pid = 4242L,
                                    launchContract =
                                        HereticPersistentRuntime.ServerLaunchContract
                                            .PRE_PROMPT_CACHE_LIMIT,
                                )
                            },
                            retireStableRuntime = { _, _, observation ->
                                trace += "RETIRE_STABLE_RUNTIME"
                                StableVexLifeHereticRuntimeCompatibility.Retirement(
                                    launchContract = observation.launchContract,
                                    exactOwnershipVerified = true,
                                    verifiedNotLive = true,
                                    receiptDeleted = true,
                                )
                            },
                            startRuntime = { _, binding, _ ->
                                trace += "RUNTIME"
                                runtimeResult(
                                    binding,
                                )
                            },
                        ),
                )

            assertTrue(
                result.runtimeDisposition.startsWith(
                    "MIGRATED_STABLE_PRIOR_LAUNCH_CONTRACT_TO_",
                ),
            )
            assertTrue(
                trace.indexOf(
                    "RETIRE_STABLE_RUNTIME",
                ) <
                    trace.indexOf(
                        "RUNTIME",
                    ),
            )
            assertEquals(
                HereticProductIdentity.ProductRuntimeReceiptRelativePath,
                assertIs<FileHereticModelConfigurationStore.Snapshot.Heretic>(
                        FileHereticModelConfigurationStore(home).read(
                            requireNotNull(
                                VexLifeProdHomeFiles.observeExisting(
                                    home,
                                ),
                            )
                                .manifest,
                        ),
                    )
                    .value
                    .runtimeReceiptPath,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun currentStableVexLifeRuntimeIsBorrowedWithoutProductRuntimeStart() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-borrow-stable-runtime-")
                .toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            val fixture = CanonicalVexLifeHomeFixture.form(home)
            FileHereticModelConfigurationStore(
                home,
            )
                .selectModel(
                    fixture.manifest,
                    HereticModelCatalog.Models.Qwen27B,
                )
            val stableEvidence =
                qualifiedEvidence(
                    model = HereticModelCatalog.Models.Qwen27B,
                    receiptRef = "receipt.vexlife.heretic-persistent-runtime.stable.test",
                )
            val base = hooks(trace)
            val result =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks =
                        base.copy(
                            observeStableRuntime = { _, _ ->
                                trace += "STABLE_RUNTIME"
                                StableVexLifeHereticRuntimeCompatibility.Observation(
                                    evidence = stableEvidence,
                                    receiptRelativePath =
                                        HereticProductIdentity.StableRuntimeReceiptRelativePath,
                                    pid = 4242L,
                                )
                            },
                            startRuntime = { _, _, _ ->
                                error(
                                    "borrowed stable runtime must not start a VexLife-Prod runtime"
                                )
                            },
                        ),
                )

            assertEquals("BORROWED_STABLE_VEXLIFE_QUALIFIED_RUNTIME", result.runtimeDisposition)
            assertEquals(stableEvidence, result.qualifiedRuntimeEvidence)
            assertTrue(
                result.modelBindingDisposition in
                    setOf(
                        "HERETIC_BOUND_TO_QUALIFIED_RUNTIME",
                        "HERETIC_REBOUND_TO_QUALIFIED_RUNTIME",
                    )
            )
            assertEquals(
                HereticProductIdentity.StableRuntimeReceiptRelativePath,
                assertIs<FileHereticModelConfigurationStore.Snapshot.Heretic>(
                        FileHereticModelConfigurationStore(home).read(fixture.manifest)
                    )
                    .value
                    .runtimeReceiptPath,
            )
            assertTrue("STABLE_RUNTIME" in trace)
            assertFalse("RUNTIME" in trace)
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun borrowedStableRuntimeWithoutCapturedReleaseCustodyFailsSessionFormation() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-borrow-stable-release-missing-")
                .toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            val fixture =
                CanonicalVexLifeHomeFixture.form(
                    home,
                )
            FileHereticModelConfigurationStore(
                home,
            )
                .selectModel(
                    fixture.manifest,
                    HereticModelCatalog.Models.Qwen27B,
                )
            val stableEvidence =
                qualifiedEvidence(
                    model = HereticModelCatalog.Models.Qwen27B,
                    receiptRef = "receipt.vexlife.heretic-persistent-runtime.stable.release-missing",
                )
            val base = hooks(trace)

            val error =
                assertFailsWith<IllegalArgumentException> {
                    VexLifeProdLocalSetup.establishAt(
                        productHome = home,
                        allowAcquisition = true,
                        hooks =
                            base.copy(
                                observeStableRuntime = { _, _ ->
                                    trace += "STABLE_RUNTIME"
                                    StableVexLifeHereticRuntimeCompatibility.Observation(
                                        evidence = stableEvidence,
                                        receiptRelativePath =
                                            HereticProductIdentity.StableRuntimeReceiptRelativePath,
                                        pid = 4242L,
                                    )
                                },
                                captureStableRuntimeRelease = { _, _ -> null },
                                startRuntime = { _, _, _ ->
                                    error(
                                        "borrowed stable runtime must not start a VexLife-Prod runtime"
                                    )
                                },
                            ),
                    )
                }

            assertTrue(
                error.message?.contains(
                    "lost exact release custody during Session formation",
                ) == true,
            )
            assertTrue("STABLE_RUNTIME" in trace)
            assertFalse("RUNTIME" in trace)
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun explicitHomeFormationCreatesIdentityWithoutRuntimeEffects() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-home-absent-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            val formed =
                VexLifeProdLocalSetup.formFreshHomeAt(productHome = home, hooks = hooks(trace))

            assertEquals("FRESH_CANONICAL_VEXLIFE_HOME_FORMED", formed.state)
            assertEquals(listOf("HOST", "DEVICE", "NOW"), trace)
            assertTrue(formed.manifest.homeRef.startsWith("vex-home.device.vexlife."))
            assertTrue(formed.installation.deviceRef.startsWith("device.vexlife."))
            assertTrue(
                formed.installation.companionLineageRef.startsWith("companion-lineage.vexlife.")
            )
            assertTrue(
                Files.isRegularFile(
                    home.resolve(VexLifeProdHome.CanonicalModelConfigurationRelativePath)
                )
            )
            assertFalse(Files.exists(home.resolve("models")))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun acquisitionAuthorityCannotMintMissingHome() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-home-absent-no-identity-authority-")
                .toAbsolutePath()
        val home = parent.resolve(".vexlife")

        for (allowAcquisition in listOf(false, true)) {
            val trace = mutableListOf<String>()

            try {
                assertFailsWith<IllegalArgumentException> {
                    VexLifeProdLocalSetup.establishAt(
                        productHome = home,
                        allowAcquisition = allowAcquisition,
                        hooks = hooks(trace),
                    )
                }

                assertEquals(listOf("HOST"), trace)
                assertFalse(Files.exists(home))
            } finally {
                home.toFile().deleteRecursively()
            }
        }

        parent.toFile().deleteRecursively()
    }

    @Test
    fun unsupportedHostStopsBeforeHomeOrRuntimeEffects() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-host-held-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            CanonicalVexLifeHomeFixture.form(home)

            assertFailsWith<IllegalArgumentException> {
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks = hooks(trace = trace, host = unsupportedHost()),
                )
            }

            assertEquals(listOf("HOST"), trace)
            assertFalse(Files.exists(home.resolve(VexLifeProdHome.ModelConfigurationRelativePath)))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun serializedSetupHoldsBeforeAnyDomainEffectWhenAnotherSetupOwnsTheLease() {
        val parent =
            Files.createTempDirectory("vexlife-prod-local-setup-serialized-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val trace = mutableListOf<String>()

        try {
            val fixture = CanonicalVexLifeHomeFixture.form(home)
            val homeBefore = Files.readString(home.resolve("config/home.json"))

            VexLifeProdLocalSetupLease.acquire(home).use {
                assertFailsWith<IllegalArgumentException> {
                    VexLifeProdLocalSetup.establishSerializedAt(
                        productHome = home,
                        allowAcquisition = true,
                        hooks = hooks(trace),
                    )
                }
            }

            assertTrue(trace.isEmpty())
            assertEquals(homeBefore, Files.readString(home.resolve("config/home.json")))
            assertEquals(
                fixture.manifest,
                requireNotNull(VexLifeProdHomeFiles.observeExisting(home)).manifest,
            )
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun rerunPreservesCanonicalIdentityAndReusesProductRuntimeBinding() {
        val parent = Files.createTempDirectory("vexlife-prod-local-setup-rerun-").toAbsolutePath()
        val home = parent.resolve(".vexlife")
        val firstTrace = mutableListOf<String>()

        try {
            val fixture = CanonicalVexLifeHomeFixture.form(home)
            val homeBefore = Files.readString(home.resolve("config/home.json"))
            val modelBefore = Files.readString(home.resolve("config/model.json"))

            val first =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = true,
                    hooks = hooks(firstTrace),
                )

            val secondTrace = mutableListOf<String>()
            val second =
                VexLifeProdLocalSetup.establishAt(
                    productHome = home,
                    allowAcquisition = false,
                    hooks = hooks(trace = secondTrace, reuse = true),
                )

            assertEquals("EXISTING_CANONICAL_VEXLIFE_HOME_BOUND", second.homeDisposition)
            assertEquals("HERETIC_ALREADY_BOUND", second.modelSelectionDisposition)
            assertEquals("HERETIC_ALREADY_BOUND", second.modelBindingDisposition)
            assertEquals("REOBSERVED_CURRENT_PRODUCT_QUALIFIED_RUNTIME", second.runtimeDisposition)
            assertEquals(
                "HELD_NOT_AVAILABLE",
                first.visualEnvironmentDisposition,
            )
            assertEquals(
                "NOT_REQUESTED",
                second.visualEnvironmentDisposition,
            )
            assertEquals(first.productHome, second.productHome)
            assertEquals(2, first.promptCacheEntryLimit)
            assertEquals(2, second.promptCacheEntryLimit)
            assertEquals(homeBefore, Files.readString(home.resolve("config/home.json")))
            assertEquals(modelBefore, Files.readString(home.resolve("config/model.json")))
            assertEquals(
                fixture.manifest,
                requireNotNull(VexLifeProdHomeFiles.observeExisting(home)).manifest,
            )
            assertEquals(
                listOf(
                    "HOST",
                    "WRITER_CURRENTNESS",
                    "MANAGED_PYTHON",
                    "ARTIFACTS",
                    "HERETIC_ENVIRONMENT",
                    "PRODUCT_RUNTIME_CURRENTNESS",
                ),
                secondTrace,
            )
        } finally {
            parent.toFile().deleteRecursively()
        }
    }
}

// [VXG RealForever]
