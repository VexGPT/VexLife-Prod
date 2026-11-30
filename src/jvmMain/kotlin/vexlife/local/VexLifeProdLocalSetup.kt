package vexlife.local

import java.net.InetAddress
import java.nio.file.Path
import java.time.OffsetDateTime
import java.util.concurrent.atomic.AtomicBoolean
import vexlife.logging.VexLogger
import vexlife.conversation.DirectConversationStore
import vexlife.continuity.VexLifeBgeM3ArtifactMaterialization
import vexlife.continuity.VexLifeBgeM3MacPythonEnvironment
import vexlife.home.VexLifeProdHome
import vexlife.home.VexLifeProdHomeFiles
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticModelOfferings
import vexlife.model.heretic.HereticProductIdentity
import vexlife.model.heretic.HereticRuntimeAvailability
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.model.heretic.runtime.FileHereticModelConfigurationStore
import vexlife.model.heretic.runtime.FileHereticRuntimeConfigurationStore
import vexlife.model.heretic.runtime.FileHereticRuntimeReceiptStore
import vexlife.model.heretic.runtime.HereticArtifactDelivery
import vexlife.model.heretic.runtime.HereticArtifactMaterialization
import vexlife.model.heretic.runtime.HereticMacHostProfile
import vexlife.model.heretic.runtime.HereticPersistentRuntime
import vexlife.model.heretic.runtime.HereticPythonEnvironment
import vexlife.model.heretic.runtime.MacHereticRuntimePlatform
import vexlife.model.heretic.runtime.StableVexLifeHereticRuntimeCompatibility
import vexlife.model.heretic.runtime.VexLifeVisualPythonEnvironment
import vexlife.platform.python.ManagedPython

/**
 * Application-level composition for VexLife-Prod runtime machinery beneath the canonical VexLife
 * Home/identity.
 *
 * This owner contributes sequencing only. Explicit first setup may form the canonical VexLife Home,
 * device and Companion lineage; it never mints a parallel Product identity. Every artifact fact,
 * environment rule, process/lifetime effect and runtime-binding transition remains owned by the
 * component that answers that question.
 */
object VexLifeProdLocalSetup {
    const val RuntimeAuthorityRef = "authority.vexlife-prod.local-setup.heretic-runtime.001"

    data class Result(
        val state: String,
        val productHome: String,
        val homeDisposition: String,
        val modelSelectionDisposition: String,
        val managedPythonDisposition: String,
        val artifactDisposition: String,
        val environmentDisposition: String,
        val runtimeDisposition: String,
        val modelBindingDisposition: String,
        val modelConfigurationState: HereticModelConfiguration.State,
        val qualifiedRuntimeEvidence: HereticModelConfiguration.QualifiedRuntimeEvidence,
        val endpoint: String,
        val requestModel: String,
        val promptCacheEntryLimit: Int? = null,
        val visualEnvironmentDisposition: String = "NOT_REQUESTED",
        val semanticArtifactDisposition: String = "NOT_REQUESTED",
        val semanticEnvironmentDisposition: String = "NOT_REQUESTED",
    )

    /**
     * Construction/lifetime capability for long-lived product consumers.
     *
     * The public result remains the setup projection. This Session retains only the capability to
     * ask the rightful Heretic runtime owner for fresh currentness before later effects.
     */
    internal class Session
    internal constructor(
        val result: Result,
        private val currentRuntimeEvidence:
            () -> HereticModelConfiguration.QualifiedRuntimeEvidence,
        private val generationReadiness:
            (() -> HereticPersistentRuntime.GenerationReadiness)? =
            null,
        private val recoverRuntimeEvidence:
            (() -> HereticModelConfiguration.QualifiedRuntimeEvidence)? =
            null,
        private val releaseRuntime: () -> Unit,
    ) :
        VexLifeProdRuntimeSession {
        override val foundation =
            VexLifeProdRuntimeSession.Foundation(
                state = result.state,
                productHome = result.productHome,
                qualifiedRuntimeEvidence = result.qualifiedRuntimeEvidence,
                promptCacheEntryLimit = result.promptCacheEntryLimit,
            )

        private val closed =
            AtomicBoolean(
                false,
            )
        /**
         * New-turn runtime admission.
         *
         * Exact process/substrate currentness and generation readiness are separate truths. A lost
         * exact process may recover once. An exact mlx-lm Unavailable result may also recover once
         * at this safe boundary. Unknown readiness preserves the live exact-owned process and holds.
         */
        override fun currentQualifiedRuntimeEvidence(
            onRecovery: (() -> Unit)?,
        ): HereticModelConfiguration.QualifiedRuntimeEvidence {
            val current =
                try {
                    currentRuntimeEvidence()
                } catch (original: RuntimeException) {
                    VexLogger.record(
                        VexLogger.Fact.RuntimeCurrentnessLost,
                        detail = original.javaClass.simpleName + ": " + (original.message ?: ""),
                    )
                    return recoverOnce(
                        original = original,
                        onRecovery = onRecovery,
                    )
                }

            return when (
                generationReadiness?.invoke()
                    ?: HereticPersistentRuntime.GenerationReadiness.Available
            ) {
                HereticPersistentRuntime.GenerationReadiness.Available ->
                    current

                HereticPersistentRuntime.GenerationReadiness.Unavailable -> {
                    VexLogger.record(
                        VexLogger.Fact.RuntimeGenerationUnavailable,
                        mapOf("runtimeReceiptRef" to current.runtimeReceiptRef),
                    )
                    recoverOnce(
                        original =
                            IllegalStateException(
                                "qualified Heretic runtime generation engine is explicitly unavailable",
                            ),
                        onRecovery = onRecovery,
                    )
                }

                HereticPersistentRuntime.GenerationReadiness.Unknown -> {
                    VexLogger.record(
                        VexLogger.Fact.RuntimeGenerationUnknown,
                        mapOf("runtimeReceiptRef" to current.runtimeReceiptRef),
                    )
                    error(
                        "qualified Heretic runtime generation readiness is unknown; preserving exact-owned runtime",
                    )
                }
            }
        }

        private fun recoverOnce(
            original: RuntimeException,
            onRecovery: (() -> Unit)?,
        ): HereticModelConfiguration.QualifiedRuntimeEvidence {
            val recover =
                recoverRuntimeEvidence
                    ?: throw original
            VexLogger.record(VexLogger.Fact.RuntimeRecoveryRequested)
            onRecovery?.invoke()
            return try {
                recover().also {
                    VexLogger.record(
                        VexLogger.Fact.RuntimeRecoveryCompleted,
                        mapOf("runtimeReceiptRef" to it.runtimeReceiptRef),
                    )
                }
            } catch (error: Throwable) {
                VexLogger.record(
                    VexLogger.Fact.RuntimeRecoveryFailed,
                    detail = error.javaClass.simpleName + ": " + (error.message ?: ""),
                )
                throw error
            }
        }

        /**
         * Read-only currentness observation for an already-started human turn.
         *
         * This intentionally has no recovery path. A later provider stage may prove that the same
         * runtime receipt/process is still current, but it may not replace the runtime underneath
         * a turn that already began.
         */
        override fun observeCurrentQualifiedRuntimeEvidence(): HereticModelConfiguration.QualifiedRuntimeEvidence =
            currentRuntimeEvidence()

        /**
         * Release the exact runtime represented by this Session.
         *
         * The captured release capability comes from the rightful runtime owner: Product-owned
         * Heretic runtime custody or the exact predecessor-compatibility owner. A successful close
         * is idempotent; a failed release remains retryable because the Session must not claim
         * terminal cleanup before the owner verifies the runtime is no longer live.
         */
        override fun releaseSustainedRuntime() {
            close()
        }

        override fun close() {
            if (
                closed.get()
            ) {
                return
            }

            synchronized(
                closed,
            ) {
                if (
                    closed.get()
                ) {
                    return
                }
                releaseRuntime()
                closed.set(
                    true,
                )
            }
        }
    }

    private data class RuntimeAvailabilityResolution(
        val availability: HereticRuntimeAvailability.State.Qualified,
        val disposition: String,
        val productOwnedReceipt: HereticPersistentRuntime.Receipt? = null,
    )

    private data class Established(
        val result: Result,
        val currentRuntimeEvidence: () -> HereticModelConfiguration.QualifiedRuntimeEvidence,
        val generationReadiness: () -> HereticPersistentRuntime.GenerationReadiness,
        val recoverRuntimeEvidence: (() -> HereticModelConfiguration.QualifiedRuntimeEvidence)?,
        val releaseRuntime: () -> Unit,
    )

    internal data class Hooks(
        val progress: VexLifeProdSetupProgress = VexLifeProdSetupProgress.Silent,
        val observeHost: () -> HereticMacHostProfile.Result = {
            HereticMacHostProfile.observeCurrent()
        },
        val deviceName: () -> String = {
            currentDeviceName()
        },
        val now: () -> String = {
            OffsetDateTime.now().toString()
        },
        val observeConversationWriter:
            (productHome: Path) -> DirectConversationStore.ThreadWriterCurrentness =
            { productHome ->
                DirectConversationStore(productHome).threadWriterCurrentness()
            },
        val recoverConversationWriter:
            (productHome: Path, instanceRef: String, leaseSha256: String) -> Boolean =
            { productHome, instanceRef, leaseSha256 ->
                DirectConversationStore(productHome)
                    .recoverAbandonedWriterLease(
                        expectedAbandonedInstanceRef = instanceRef,
                        expectedLeaseSha256 = leaseSha256,
                    )
            },
        val ensureManagedPython:
            (productHome: Path, allowAcquisition: Boolean) -> ManagedPython.Result =
            { productHome, allowAcquisition ->
                ManagedPython.ensure(
                    productHome = productHome,
                    pythonVersion = HereticProductIdentity.PythonVersion,
                    allowAcquisition = allowAcquisition,
                )
            },
        val materializeArtifacts:
            (
                productHome: Path,
                allowAcquisition: Boolean,
                model: HereticModelCatalog.Entry,
            ) -> HereticArtifactMaterialization.Result =
            { productHome, allowAcquisition, model ->
                HereticArtifactMaterialization.materializeCurrent(
                    productHome = productHome,
                    allowAcquisition = allowAcquisition,
                    acquirer =
                        artifactAcquirerReporting(productHome = productHome, progress = progress, model = model),
                    model = model,
                )
            },
        val ensureHereticEnvironment:
            (
                managedPython: ManagedPython.Result,
                productHome: Path,
                allowCreation: Boolean,
            ) -> HereticPythonEnvironment.Result =
            { managedPython, productHome, allowCreation ->
                HereticPythonEnvironment.ensure(
                    managedPython = managedPython,
                    productHome = productHome,
                    allowCreation = allowCreation,
                )
            },
        /**
         * Optional visual prerequisite is acquired only inside explicit setup acquisition.
         *
         * Model switching remains reuse/start only. Ordinary Send never calls this owner.
         */
        val ensureVisualEnvironment:
            (
                managedPython: ManagedPython.Result,
                productHome: Path,
            ) -> VexLifeVisualPythonEnvironment.Result? =
            { managedPython, productHome ->
                VexLifeVisualPythonEnvironment.ensure(
                    managedPython = managedPython,
                    productHome = productHome,
                    allowCreation = true,
                )
            },
        /**
         * Long-horizon semantic retrieval prerequisites are setup effects, never ordinary Send
         * effects. Missing BGE bytes/environment may be formed only while setup already holds
         * acquisition authority.
         */
        val ensureSemanticArtifacts:
            (
                productHome: Path,
                allowAcquisition: Boolean,
            ) -> VexLifeBgeM3ArtifactMaterialization.Result =
            { productHome, allowAcquisition ->
                VexLifeBgeM3ArtifactMaterialization.ensure(
                    productHome = productHome,
                    allowAcquisition = allowAcquisition,
                )
            },
        val ensureSemanticEnvironment:
            (
                managedPython: ManagedPython.Result,
                productHome: Path,
                allowCreation: Boolean,
            ) -> VexLifeBgeM3MacPythonEnvironment.Result? =
            { managedPython, productHome, allowCreation ->
                VexLifeBgeM3MacPythonEnvironment.ensure(
                    managedPython = managedPython,
                    productHome = productHome,
                    allowCreation = allowCreation,
                )
            },
        val observeStableRuntime:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
            ) -> StableVexLifeHereticRuntimeCompatibility.Observation? =
            { productHome, binding ->
                StableVexLifeHereticRuntimeCompatibility.observe(
                    productHome = productHome,
                    binding = binding,
                    platform = MacHereticRuntimePlatform(productHome = productHome),
                )
            },
        val retireStableRuntime:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
                observation: StableVexLifeHereticRuntimeCompatibility.Observation,
            ) -> StableVexLifeHereticRuntimeCompatibility.Retirement =
            { productHome, binding, observation ->
                StableVexLifeHereticRuntimeCompatibility.retirePriorExact(
                    productHome = productHome,
                    binding = binding,
                    expected = observation,
                    platform = MacHereticRuntimePlatform(productHome = productHome),
                )
            },
        val captureStableRuntimeRelease:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
            ) -> (() -> Unit)? =
            { productHome, binding ->
                val platform =
                    MacHereticRuntimePlatform(
                        productHome = productHome,
                    )
                StableVexLifeHereticRuntimeCompatibility.capturedRelease(
                    productHome = productHome,
                    binding = binding,
                    platform = platform,
                )
            },
        val observeCurrentProductRuntime:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
                store: HereticPersistentRuntime.ReceiptStore,
            ) -> HereticModelConfiguration.QualifiedRuntimeEvidence =
            { productHome, binding, store ->
                HereticPersistentRuntime.observeCurrentQualified(
                    binding = binding,
                    store = store,
                    platform = MacHereticRuntimePlatform(productHome = productHome),
                )
            },
        val observeGenerationReadiness:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
            ) -> HereticPersistentRuntime.GenerationReadiness =
            { productHome, binding ->
                MacHereticRuntimePlatform(productHome = productHome)
                    .generationReadiness(
                        binding,
                    )
            },
        val startRuntime:
            (
                productHome: Path,
                binding: HereticPersistentRuntime.Binding,
                store: HereticPersistentRuntime.ReceiptStore,
            ) -> HereticPersistentRuntime.StartResult =
            { productHome, binding, store ->
                HereticPersistentRuntime.startOrReuse(
                    binding = binding,
                    store = store,
                    platform = MacHereticRuntimePlatform(productHome = productHome),
                )
            },
    )

    /**
     * Explicit first-setup identity effect.
     *
     * This may form only the canonical VexLife Home/device/Companion identity after host
     * eligibility. It performs no model/runtime acquisition and does not install/start Product.
     */
    fun formFreshHome(): VexLifeProdHomeFiles.Result =
        formFreshHome(VexLifeProdHomeFiles.defaultMacRoot(Path.of(System.getProperty("user.home"))))

    fun formFreshHome(productHome: Path): VexLifeProdHomeFiles.Result {
        require(productHome.isAbsolute) {
            "selected Vex Home path must be absolute"
        }
        val selectedHome = productHome.normalize()
        return VexLifeProdLocalSetupLease.acquire(selectedHome).use {
            formFreshHomeAt(productHome = selectedHome, hooks = Hooks())
        }
    }

    internal fun formFreshHomeAt(productHome: Path, hooks: Hooks): VexLifeProdHomeFiles.Result {
        val host = hooks.observeHost()

        require(host.state == HereticMacHostProfile.State.Eligible && !host.effectsPerformed) {
            "current Mac does not satisfy the certified VexLife-Prod host profile for fresh Home formation: " +
                (host.reason ?: "UNKNOWN")
        }

        when (val location = VexLifeProdHomeFiles.observeLocation(productHome)) {
            is VexLifeProdHomeFiles.Location.Existing -> return location.home

            is VexLifeProdHomeFiles.Location.Held ->
                throw IllegalArgumentException(
                    "selected Vex Home is preserved and cannot be formed: " +
                        location.disposition.wireValue +
                        " — " +
                        location.detail
                )

            is VexLifeProdHomeFiles.Location.Formable -> Unit
        }

        val plan =
            VexLifeProdHome.plan(
                personRef = VexLifeProdHome.DefaultPersonRef,
                familyRef = VexLifeProdHome.DefaultFamilyRef,
                deviceName = hooks.deviceName(),
                platform = host.observation.platform,
                architecture = host.observation.architecture,
                ids = VexLifeProdHomeFiles.newInstallationIds(),
                createdAt = hooks.now(),
            )

        return VexLifeProdHomeFiles.bootstrap(productHome = productHome, plan = plan)
    }

    /**
     * Ordinary product route. The selected Vex Home coordinate is carried explicitly through the
     * Product relationship; [allowAcquisition] authorizes only missing model/runtime prerequisites.
     */
    fun establish(allowAcquisition: Boolean): Result = establishSession(allowAcquisition).result

    internal fun establishSession(allowAcquisition: Boolean): Session =
        establishSession(
            productHome =
                VexLifeProdHomeFiles.defaultMacRoot(Path.of(System.getProperty("user.home"))),
            allowAcquisition = allowAcquisition,
        )

    /**
     * [allowAcquisition] authorizes downloading/creating missing model and runtime prerequisites.
     * [allowRuntimeStart] authorizes starting the exact product-owned local runtime from
     * prerequisites that are already present. Acquisition implies start; start never implies
     * acquisition. The long-lived service process keeps both false (reuse-only).
     */
    internal fun establishSession(
        productHome: Path,
        allowAcquisition: Boolean,
        allowRuntimeStart: Boolean = allowAcquisition,
        progress: VexLifeProdSetupProgress = VexLifeProdSetupProgress.Silent,
    ): Session {
        require(productHome.isAbsolute) {
            "selected Vex Home path must be absolute"
        }
        require(!allowAcquisition || allowRuntimeStart) {
            "acquisition authority without runtime-start authority is not one lawful setup relationship"
        }
        val selectedHome = productHome.normalize()
        return VexLifeProdLocalSetupLease.acquire(selectedHome).use {
            formSession(
                establishDetailedAt(
                    productHome = selectedHome,
                    allowAcquisition = allowAcquisition,
                    allowRuntimeStart = allowRuntimeStart,
                    hooks = Hooks(progress = progress),
                )
            )
        }
    }

    internal fun establishSerializedAt(
        productHome: Path,
        allowAcquisition: Boolean,
        hooks: Hooks,
    ): Result =
        VexLifeProdLocalSetupLease.acquire(productHome).use {
            establishDetailedAt(
                    productHome = productHome,
                    allowAcquisition = allowAcquisition,
                    allowRuntimeStart = allowAcquisition,
                    hooks = hooks,
                )
                .result
        }

    internal fun establishAt(
        productHome: Path,
        allowAcquisition: Boolean,
        hooks: Hooks,
        allowRuntimeStart: Boolean = allowAcquisition,
    ): Result =
        establishDetailedAt(
                productHome = productHome,
                allowAcquisition = allowAcquisition,
                allowRuntimeStart = allowRuntimeStart,
                hooks = hooks,
            )
            .result

    private fun establishDetailedAt(
        productHome: Path,
        allowAcquisition: Boolean,
        allowRuntimeStart: Boolean,
        hooks: Hooks,
    ): Established {
        require(!allowAcquisition || allowRuntimeStart) {
            "acquisition authority without runtime-start authority is not one lawful setup relationship"
        }
        hooks.progress.phase(VexLifeProdSetupProgress.Phase.CheckingHome)
        val host = hooks.observeHost()

        require(host.state == HereticMacHostProfile.State.Eligible && !host.effectsPerformed) {
            "current Mac does not satisfy the certified VexLife-Prod Heretic host profile: " +
                (host.reason ?: "UNKNOWN")
        }

        val home =
            requireNotNull(VexLifeProdHomeFiles.observeExisting(productHome)) {
                "selected canonical Vex Home is absent at $productHome; Product setup requires the separate Home-formation effect first"
            }

        val canonicalHome = Path.of(home.productHome)

        convergeConversationWriter(productHome = canonicalHome, hooks = hooks)

        val modelConfiguration = FileHereticModelConfigurationStore(canonicalHome)

        // A persisted selection is preference/history, not a requirement that an obsolete model
        // must still exist. Converge it onto one model this Product can serve now before any
        // materialization/runtime requirement is formed.
        val selected =
            modelConfiguration.ensureSupportedSelection(
                manifest = home.manifest,
                totalMemoryBytes = host.observation.totalMemoryBytes,
            )
        // The Home's own choice decides which current offering is materialized and run. A Home
        // import remains a first-class choice across Product restarts; a Home that never chose
        // receives the Product's explicit first-run default.
        val model =
            HereticModelOfferings.requireEntry(
                canonicalHome,
                selected.value.modelRef,
            )

        hooks.progress.phase(VexLifeProdSetupProgress.Phase.PreparingPython)
        val managedPython = hooks.ensureManagedPython(Path.of(home.productHome), allowAcquisition)

        hooks.progress.phase(VexLifeProdSetupProgress.Phase.CheckingModelFiles)
        val materialized = hooks.materializeArtifacts(Path.of(home.productHome), allowAcquisition, model)

        hooks.progress.phase(VexLifeProdSetupProgress.Phase.PreparingModelRuntime)
        val environment =
            hooks.ensureHereticEnvironment(
                managedPython,
                Path.of(home.productHome),
                allowAcquisition,
            )

        val visualEnvironmentDisposition =
            if (
                allowAcquisition
            ) {
                try {
                    hooks.ensureVisualEnvironment(
                        managedPython,
                        Path.of(
                            home.productHome,
                        ),
                    )
                        ?.state
                        ?: "HELD_NOT_AVAILABLE"
                } catch (
                    error: Throwable,
                ) {
                    VexLogger.record(
                        VexLogger.Fact.VisualRuntimePreparationHeld,
                        refs =
                            mapOf(
                                "visualState" to
                                    "HELD_PREPARATION_FAILED",
                            ),
                        detail =
                            error.javaClass.simpleName +
                                ": " +
                                (
                                    error.message
                                        ?: ""
                                ),
                    )
                    "HELD_PREPARATION_FAILED"
                }
            } else {
                "NOT_REQUESTED"
            }

        var semanticArtifactDisposition =
            "NOT_REQUESTED"
        var semanticEnvironmentDisposition =
            "NOT_REQUESTED"

        if (
            allowAcquisition
        ) {
            try {
                val semanticArtifacts =
                    hooks.ensureSemanticArtifacts(
                        Path.of(
                            home.productHome,
                        ),
                        true,
                    )
                semanticArtifactDisposition =
                    semanticArtifacts.observation.state.name

                semanticEnvironmentDisposition =
                    hooks.ensureSemanticEnvironment(
                        managedPython,
                        Path.of(
                            home.productHome,
                        ),
                        true,
                    )
                        ?.state
                        ?: "HELD_NOT_AVAILABLE"
            } catch (
                _: Throwable,
            ) {
                if (
                    semanticArtifactDisposition ==
                    "NOT_REQUESTED"
                ) {
                    semanticArtifactDisposition =
                        "HELD_PREPARATION_FAILED"
                }
                semanticEnvironmentDisposition =
                    "HELD_PREPARATION_FAILED"
            }
        }

        val realization =
            requireNotNull(
                HereticRuntimeRealization.resolve(
                    model = model,
                    target = HereticRuntimeRealization.MacArm64,
                ),
            ) {
                "selected Home offering has no exact Mac runtime realization"
            }
        val runtimeConfigurationStore =
            FileHereticRuntimeConfigurationStore(
                canonicalHome,
            )
        val runtimeConfiguration =
            if (
                selected.state ==
                    FileHereticModelConfigurationStore.TransitionState.SelectedPending &&
                model ==
                    HereticModelCatalog.FirstRunDefault
            ) {
                // New Home only: freeze today's lived 4B recommendation as one explicit Home value
                // before runtime start. Existing Homes/settings never subscribe to future changes.
                runtimeConfigurationStore.initializeRecommendedIfAbsent(
                    model = model,
                    realization = realization,
                )
            } else {
                runtimeConfigurationStore.requireEffective(
                    model = model,
                    realization = realization,
                )
            }
        val binding =
            HereticPersistentRuntime.bind(
                authorityRef = RuntimeAuthorityRef,
                materialization = materialized,
                environment = environment,
                promptCacheEntryLimit = runtimeConfiguration.promptCacheEntries,
                model = model,
            )

        val observedStableRuntime =
            hooks.observeStableRuntime(
                canonicalHome,
                binding,
            )
        var migratedStablePredecessor = false
        val borrowedStableRuntime =
            if (
                observedStableRuntime !=
                    null &&
                observedStableRuntime.launchContract !=
                    HereticPersistentRuntime.ServerLaunchContract.CURRENT &&
                allowRuntimeStart
            ) {
                hooks.progress.phase(VexLifeProdSetupProgress.Phase.StartingLocalModel)
                val retirement =
                    hooks.retireStableRuntime(
                        canonicalHome,
                        binding,
                        observedStableRuntime,
                    )
                require(
                    retirement.exactOwnershipVerified &&
                        retirement.verifiedNotLive &&
                        retirement.receiptDeleted,
                ) {
                    "stable VexLife Heretic predecessor was not exactly retired before Product runtime start"
                }
                migratedStablePredecessor = true
                null
            } else {
                observedStableRuntime
            }

        val availabilityAct =
            requireNotNull(
                HereticRuntimeAvailability.resolve(
                    currentState =
                        borrowedStableRuntime?.let { stable ->
                            HereticRuntimeAvailability.State.StableBorrowable(
                                evidence = stable.evidence,
                                runtimeReceiptPath = stable.receiptRelativePath,
                            )
                        } ?: HereticRuntimeAvailability.State.StablePredecessorUnavailable,
                    control =
                        HereticRuntimeAvailability.Control.EnsureAvailable(
                            // Runtime availability's AcquisitionAllowed mode authorizes the
                            // product-owned runtime owner to start/reuse the exact runtime from
                            // the already-ensured environment above. No download happens at this
                            // step, so it follows runtime-start authority, not download authority.
                            productOwnedMode =
                                if (allowRuntimeStart) {
                                    HereticRuntimeAvailability.ProductOwnedMode.AcquisitionAllowed
                                } else {
                                    HereticRuntimeAvailability.ProductOwnedMode.ObservationOnly
                                }
                        ),
                )
            ) {
                "Heretic runtime availability did not resolve one lawful relationship"
            }

        val runtimeResolution =
            when (val admitted = availabilityAct.admittedState) {
                is HereticRuntimeAvailability.State.Qualified -> {
                    require(
                        availabilityAct.effect == null &&
                            admitted.source ==
                                HereticRuntimeAvailability.Source.BorrowedStableVexLife
                    ) {
                        "borrowed stable Heretic runtime availability must not request a product-owned effect"
                    }

                    RuntimeAvailabilityResolution(
                        availability = admitted,
                        disposition = "BORROWED_STABLE_VEXLIFE_QUALIFIED_RUNTIME",
                    )
                }

                null -> {
                    val productRuntimeStore =
                        FileHereticRuntimeReceiptStore(
                            canonicalHome,
                        )

                    when (availabilityAct.effect) {
                        HereticRuntimeAvailability.Effect.EnsureProductOwnedRuntime -> {
                            hooks.progress.phase(VexLifeProdSetupProgress.Phase.StartingLocalModel)
                            val runtime =
                                hooks.startRuntime(
                                    canonicalHome,
                                    binding,
                                    productRuntimeStore,
                                )
                            RuntimeAvailabilityResolution(
                                availability =
                                    HereticRuntimeAvailability.interpretProductOwnedQualified(
                                        HereticPersistentRuntime.configurationEvidence(
                                            binding = binding,
                                            receipt = runtime.receipt,
                                        ),
                                    ),
                                disposition =
                                    if (
                                        migratedStablePredecessor
                                    ) {
                                        "MIGRATED_STABLE_PRIOR_LAUNCH_CONTRACT_TO_" +
                                            runtime.disposition
                                    } else {
                                        runtime.disposition
                                    },
                                productOwnedReceipt = runtime.receipt,
                            )
                        }

                        HereticRuntimeAvailability.Effect.ObserveCurrentProductOwnedRuntime -> {
                            val evidence =
                                hooks.observeCurrentProductRuntime(
                                    canonicalHome,
                                    binding,
                                    productRuntimeStore,
                                )
                            RuntimeAvailabilityResolution(
                                availability =
                                    HereticRuntimeAvailability.interpretProductOwnedQualified(
                                        evidence,
                                    ),
                                disposition =
                                    "REOBSERVED_CURRENT_PRODUCT_QUALIFIED_RUNTIME",
                                productOwnedReceipt =
                                    requireNotNull(
                                        productRuntimeStore.read(),
                                    ) {
                                        "current Product-owned Heretic runtime lost its exact receipt during session formation"
                                    },
                            )
                        }

                        null ->
                            error(
                                "unresolved Heretic runtime availability lacks one product-owned effect",
                            )
                    }
                }

                else ->
                    error("Heretic runtime availability admitted a non-qualified terminal state")
            }

        val availability = runtimeResolution.availability
        val runtimeDisposition = runtimeResolution.disposition
        val qualifiedRuntimeEvidence = availability.evidence
        val runtimeReceiptPath = availability.runtimeReceiptPath

        val currentRuntimeEvidence: () -> HereticModelConfiguration.QualifiedRuntimeEvidence =
            when (availability.source) {
                HereticRuntimeAvailability.Source.BorrowedStableVexLife -> {
                    {
                        requireNotNull(hooks.observeStableRuntime(canonicalHome, binding)) {
                                "borrowed stable VexLife Heretic runtime is no longer current"
                            }
                            .evidence
                    }
                }

                HereticRuntimeAvailability.Source.VexLifeProdOwned -> {
                    {
                        hooks.observeCurrentProductRuntime(
                            canonicalHome,
                            binding,
                            FileHereticRuntimeReceiptStore(canonicalHome),
                        )
                    }
                }
            }

        val generationReadiness: () -> HereticPersistentRuntime.GenerationReadiness =
            {
                hooks.observeGenerationReadiness(
                    canonicalHome,
                    binding,
                )
            }

        val recoverRuntimeEvidence: (() -> HereticModelConfiguration.QualifiedRuntimeEvidence)? =
            when (availability.source) {
                HereticRuntimeAvailability.Source.VexLifeProdOwned -> {
                    {
                        val recovered =
                            hooks.startRuntime(
                                canonicalHome,
                                binding,
                                FileHereticRuntimeReceiptStore(canonicalHome),
                            )
                        HereticPersistentRuntime.configurationEvidence(
                            binding = binding,
                            receipt = recovered.receipt,
                        )
                    }
                }

                HereticRuntimeAvailability.Source.BorrowedStableVexLife -> null
            }

        val releaseRuntime =
            when (availability.source) {
                HereticRuntimeAvailability.Source.VexLifeProdOwned ->
                    capturedProductRuntimeRelease(
                        productHome = canonicalHome,
                        binding = binding,
                        receipt =
                            requireNotNull(
                                runtimeResolution.productOwnedReceipt,
                            ) {
                                "qualified Product-owned Heretic runtime lacks exact release custody"
                            },
                    )

                HereticRuntimeAvailability.Source.BorrowedStableVexLife ->
                    requireNotNull(
                        hooks.captureStableRuntimeRelease(
                            canonicalHome,
                            binding,
                        ),
                    ) {
                        "borrowed stable VexLife Heretic runtime lost exact release custody during Session formation"
                    }
            }

        val bound =
            modelConfiguration.bindQualified(
                manifest = home.manifest,
                qualifiedRuntime = qualifiedRuntimeEvidence,
                runtimeReceiptPath = runtimeReceiptPath,
            )

        return Established(
            result =
                Result(
                    state = "LOCAL_HERETIC_FOUNDATION_READY",
                    productHome = home.productHome,
                    homeDisposition = home.state,
                    modelSelectionDisposition = selected.state.wire,
                    managedPythonDisposition = managedPython.state,
                    artifactDisposition = materialized.state,
                    environmentDisposition = environment.state,
                    runtimeDisposition = runtimeDisposition,
                    modelBindingDisposition = bound.state.wire,
                    modelConfigurationState = bound.value.state,
                    qualifiedRuntimeEvidence = qualifiedRuntimeEvidence,
                    endpoint = qualifiedRuntimeEvidence.endpoint,
                    requestModel = qualifiedRuntimeEvidence.requestModel,
                    promptCacheEntryLimit = runtimeConfiguration.promptCacheEntries,
                    visualEnvironmentDisposition =
                        visualEnvironmentDisposition,
                    semanticArtifactDisposition =
                        semanticArtifactDisposition,
                    semanticEnvironmentDisposition =
                        semanticEnvironmentDisposition,
                ),
            currentRuntimeEvidence = currentRuntimeEvidence,
            generationReadiness = generationReadiness,
            recoverRuntimeEvidence = recoverRuntimeEvidence,
            releaseRuntime = releaseRuntime,
        )
    }

    private class CapturedRuntimeReceiptStore(
        receipt: HereticPersistentRuntime.Receipt,
    ) : HereticPersistentRuntime.ReceiptStore {
        private var current: HereticPersistentRuntime.Receipt? =
            receipt

        override fun read(): HereticPersistentRuntime.Receipt? =
            current

        override fun write(
            receipt: HereticPersistentRuntime.Receipt,
        ) {
            current =
                receipt
        }

        override fun delete() {
            current =
                null
        }
    }

    private fun capturedProductRuntimeRelease(
        productHome: Path,
        binding: HereticPersistentRuntime.Binding,
        receipt: HereticPersistentRuntime.Receipt,
    ): () -> Unit {
        // Construct the concrete host adapter while the admitted Home still exists. Retirement
        // later uses its captured exact process/substrate evidence and does not rediscover ownership.
        val platform =
            MacHereticRuntimePlatform(
                productHome = productHome,
            )
        val store =
            CapturedRuntimeReceiptStore(
                receipt,
            )

        return {
            val stopped =
                HereticPersistentRuntime.stop(
                    binding = binding,
                    store = store,
                    platform = platform,
                )
            require(
                stopped.verifiedNotLive,
            ) {
                "Product-owned Heretic runtime release was not verified"
            }
        }
    }

    private fun convergeConversationWriter(productHome: Path, hooks: Hooks) {
        val before = hooks.observeConversationWriter(productHome)

        if (before.state == "IDLE") {
            require(
                !before.recoveryRequired &&
                    before.ownerState == null &&
                    before.instanceRef == null &&
                    before.leaseSha256 == null
            ) {
                "idle VexLife Conversation writer currentness is internally inconsistent"
            }
            return
        }

        if (
            before.state == "RECOVERY_REQUIRED" &&
                before.ownerState == "ABSENT" &&
                before.recoveryRequired
        ) {
            val instanceRef =
                requireNotNull(before.instanceRef) {
                    "abandoned VexLife Conversation writer lacks exact instance identity"
                }
            val leaseSha256 =
                requireNotNull(before.leaseSha256) {
                    "abandoned VexLife Conversation writer lacks exact lease identity"
                }

            require(hooks.recoverConversationWriter(productHome, instanceRef, leaseSha256)) {
                "abandoned VexLife Conversation writer recovery did not perform the exact effect"
            }

            val after = hooks.observeConversationWriter(productHome)
            require(
                after.state == "IDLE" &&
                    !after.recoveryRequired &&
                    after.ownerState == null &&
                    after.instanceRef == null &&
                    after.leaseSha256 == null
            ) {
                "abandoned VexLife Conversation writer recovery did not converge to IDLE"
            }
            return
        }

        error(
            "Open Vex thread writer is not safely startable: " +
                before.state +
                "/" +
                (before.ownerState ?: "NONE")
        )
    }

    private fun formSession(established: Established): Session {
        return Session(
            result = established.result,
            currentRuntimeEvidence = established.currentRuntimeEvidence,
            generationReadiness = established.generationReadiness,
            recoverRuntimeEvidence = established.recoverRuntimeEvidence,
            releaseRuntime = established.releaseRuntime,
        )
    }

    /**
     * Binds the existing per-member delivery progress callback to one whole-model byte projection.
     * Members already complete by size at the start are counted once; a resumed member reports its
     * cumulative bytes including the resumed prefix. Projection only — the materialization owner
     * still verifies every member before anything is admitted.
     */
    private fun artifactAcquirerReporting(
        productHome: Path,
        progress: VexLifeProdSetupProgress,
        model: HereticModelCatalog.Entry,
    ): HereticArtifactDelivery.Acquirer {
        if (progress === VexLifeProdSetupProgress.Silent) {
            return HereticArtifactDelivery.Acquirer(
                model = model,
            )
        }
        val presentAtStart = runCatching {
            HereticArtifactMaterialization.observePresence(productHome, model)
        }
            .getOrNull()
        val totalBytes =
            presentAtStart?.totalBytes ?: HereticArtifactMaterialization.plan(model).totalBytes
        val baseBytes = presentAtStart?.presentBySizeBytes ?: 0L
        val inFlight = mutableMapOf<String, Long>()
        return HereticArtifactDelivery.Acquirer(
            model = model,
            onProgress = { member, delivered ->
                inFlight[member.artifactRef] = delivered.bytes
                progress.artifactBytes(
                    completedBytes = baseBytes + inFlight.values.sum(),
                    totalBytes = totalBytes,
                )
            }
        )
    }

    private fun currentDeviceName(): String {
        val computerName =
            try {
                val process = ProcessBuilder("/usr/sbin/scutil", "--get", "ComputerName").start()
                val value = process.inputStream.bufferedReader().readText().trim()
                process.errorStream.bufferedReader().readText()

                value.takeIf {
                    process.waitFor() == 0 && it.isNotBlank()
                }
            } catch (_: Exception) {
                null
            }

        return computerName
            ?: InetAddress.getLocalHost().hostName.takeIf(String::isNotBlank)
            ?: "VexLife-Prod Mac"
    }
}

// [VXG RealForever]
