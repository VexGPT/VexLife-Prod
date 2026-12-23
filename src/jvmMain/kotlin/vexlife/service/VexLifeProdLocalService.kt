package vexlife.service

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import vexlife.text.VexLifeText
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.artifact.VexLifeLocalArtifactReader
import vexlife.attachment.VexLifeAttachmentDraftFamily
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.diagnostics.VexLifeDiagnostics
import vexlife.browser.VexLifeProdBrowserContract
import vexlife.browser.VexLifeProdFrameHost
import vexlife.companion.DirectCompanionCancellation
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.companion.DirectPromptContext
import vexlife.companion.DirectTurnContextStore
import vexlife.companion.VexLifePromptPreparation
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationAttemptIndex
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationContract
import vexlife.conversation.VexLifeConversationExecutionGate
import vexlife.conversation.VexLifeConversationHistoricalReachFamily
import vexlife.conversation.VexLifeConversationHistoricalReachStore
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationNavigationOwner
import vexlife.conversation.VexLifeConversationRetirementExecution
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationTitleFamily
import vexlife.conversation.VexLifeConversationTitleStore
import vexlife.conversation.VexLifeConversationRetirementFrontier
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.foundational.VexLifeFoundationalField
import vexlife.local.VexLifeProdLocalSetup
import vexlife.local.VexLifeProdMacRuntimeHandoff
import vexlife.local.VexLifeProdRuntimeSession
import vexlife.local.VexLifeProdRuntimeSessionFactory
import vexlife.local.VexLifeProdSetupProgress
import vexlife.labs.VexLabsNativeTest
import vexlife.model.VexLifeInferenceCurrentState
import vexlife.model.VexLifeInferenceSelection
import vexlife.model.VexLifeModelSourceProjection
import vexlife.model.VexLifeModels
import vexlife.model.VexLifeModelsFamily
import vexlife.model.VexLifePartnerModelsCurrentState
import vexlife.model.VexLifeVisualInputQualification
import vexlife.model.heretic.HereticCompanionRepresentation
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticModelOfferings
import vexlife.model.heretic.runtime.VexLifeVisualInterpreter
import vexlife.model.heretic.runtime.VexLifeVisualPythonEnvironment
import vexlife.memory.VexLifeConversationMemoryProviderSelection
import vexlife.memory.VexLifeCurrentMemoryHotPath
import vexlife.memory.VexLifeCurrentMemoryProviderSelection
import vexlife.partner.VexLifePartnerConnectionConfiguration
import vexlife.partner.VexLifePartnerMacHostRealization
import vexlife.partner.VexLifePartnerNativeHostClient
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.continuity.VexLifeContinuitySourceLocator
import vexlife.continuity.VexLifeContinuitySemanticServiceSession
import vexlife.continuity.VexLifeFederatedContinuitySourceLocator
import vexlife.continuity.VexLifePrivateConversation
import vexlife.continuity.VexLifePrivateModeFamily
import vexlife.continuity.VexLifeWorkingContinuityOwner
import vexlife.context.VexLifeContextProfile
import vexlife.context.VexLifeContextProfileStore
import vexlife.person.VexLifePersonSettings
import vexlife.person.VexLifePersonSettingsStore
import vexlife.memory.VexLifeMemoryContract
import vexlife.release.VexLifeReleaseIdentity
import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.release.VexLifeReleaseUpdates
import vexlife.release.VexLifeMacInstalledRelease
import vexlife.sources.VexLifeLocalFolderPicker
import vexlife.sources.VexLifeLocalSourceStore
import vexlife.workspace.VexLifeWorkspaceEffectStore
import vexlife.workspace.VexLifeWorkspaceCheckStore
import vexlife.workspace.VexLifeWorkspaceRunStore
import vexlife.capability.VexLifeWorkspaceTextCheck
import vexlife.capability.VexLifeWorkspaceJavaTest
import vexlife.capability.VexLifeCapabilityBridge
import vexlife.model.heretic.HereticRuntimeState
import vexlife.vision.VexLifeProdVisionRuntime
import vexlife.vision.VexLifeVisionFamily
import vexlife.web.VexLifeWebP1RuntimeArtifacts
import vexlife.web.VexWebArtifacts

/**
 * Sustained JVM host for the local VexLife Product realization.
 *
 * Browser/presentation code consumes [VexLifeProdServiceContract]. This service keeps concrete
 * loopback delivery, frame hosting, turn delegation, diagnostics and the live model-switch
 * realization available after the initiating browser caller disappears. Those relationships keep
 * their own truth owners: this service does not own Home, Conversation, Memory, prompt selection,
 * Heretic runtime lifecycle/currentness, source update policy, process lifetime, or presentation
 * semantics.
 */
class VexLifeProdLocalService private constructor(
    val sourceSha: String,
    private val startupSetup: VexLifeProdRuntimeSession.Foundation,
    private val server: HttpServer,
    private val frameHost: VexLifeProdFrameHost,
    private val presentation: VexWebArtifacts.Bundle,
    private val executor: ExecutorService,
    private val turnExecutor: TurnExecutor,
    private val streamingTurnExecutor: StreamingTurnExecutor?,
    private val partnerTurnExecutor: PartnerTurnExecutor?,
    private val streamingPartnerTurnExecutor: StreamingPartnerTurnExecutor?,
    dreamExecutor: VexLifeMemoryDreamServiceExecution?,
    private val visionRuntime: VexLifeVisionServiceRuntime?,
    private val currentStateObserver: (() -> VexLifeProdServiceContract.CurrentStateProjection)?,
    private val memoryReader: (Path) -> VexLifeMemoryContract.Context,
    private val memoryProviderSelectionAtCap:
        (Int) -> VexLifeCurrentMemoryProviderSelection.Selection,
    private val currentQualifiedRuntimeEvidence: () -> HereticModelConfiguration.QualifiedRuntimeEvidence,
    private val currentQualifiedVisualInputEvidence:
        () -> VexLifeVisualInputQualification.QualifiedRuntimeEvidence?,
    private val servingModelRef: () -> String?,
    private val servingRuntimeReceiptRef: () -> String,
    private val servingPromptCacheEntryLimit: () -> Int?,
    private val modelSwitchRealization: VexLifeModels.ModelSwitchRealization?,
    private val partnerSwitchRealization: VexLifeModels.PartnerSwitchRealization?,
    private val partnerInference: VexLifeProdPartnerInference?,
    private val partnerConnectionLiveEffectsEnabled: Boolean,
    private val conversationAttemptIndex: DirectConversationAttemptIndex?,
    private val conversationAttemptIndexForThread:
        ((String) -> DirectConversationAttemptIndex)?,
    private val localFolderPicker: VexLifeLocalFolderPicker,
    private val runtimeSessionClose: (() -> Unit)? = null,
    private val continuitySemanticRuntimeClose: (() -> Unit)? = null,
    private val runtimeSessionRelinquishForRestart: (() -> Boolean)? = null,
    private val promptPreparation: VexLifePromptPreparation? = null,
    private val releaseAlertsProjection: () -> VexLifeReleaseInboxFamily.DisplayState,
    private val releaseAlertsControl:
        (
            String,
            VexLifeReleaseIdentity.Coordinate,
        ) -> VexLifeReleaseUpdates.ControlResult,
    privateCompletionOverride: VexLifePrivateConversation.Completion? = null,
) : AutoCloseable {
    private val privateConversation = VexLifePrivateConversation(Path.of(startupSetup.productHome))

    private val httpBoundary =
        VexLifeProdHttpBoundary(
            sourceSha = sourceSha,
            port = server.address.port,
            sourceShaPattern = SourceShaPattern,
        )
    private val partnerConnectionServiceRoutes =
        VexLifePartnerConnectionServiceRoutes(
            httpBoundary = httpBoundary,
            liveEffectsEnabled = partnerConnectionLiveEffectsEnabled,
            composition = partnerInference,
        )

    private val visionServiceRoutes =
        VexLifeVisionServiceRoutes(
            httpBoundary = httpBoundary,
            runtime = visionRuntime,
        )
    private val personSettings = VexLifePersonSettingsStore(Path.of(startupSetup.productHome))


    private val languageServiceRoutes =
        VexLifeLanguageServiceRoutes(
            httpBoundary = httpBoundary,
            personSettings = personSettings,
        )
    private val stringsServiceRoutes =
        VexLifeStringsServiceRoutes(
            httpBoundary = httpBoundary,
            personSettings = personSettings,
        )
    private val releaseAlertsServiceRoutes =
        VexLifeReleaseAlertsServiceRoutes(
            httpBoundary = httpBoundary,
            releaseAlertsProjection = releaseAlertsProjection,
            releaseAlertsControl = releaseAlertsControl,
        )
    private val companionSafetyServiceRoutes =
        VexLifeCompanionSafetyServiceRoutes(
            httpBoundary = httpBoundary,
        )
    private val contextProfiles = VexLifeContextProfileStore(Path.of(startupSetup.productHome))


    private val contextProfileServiceRoutes =
        VexLifeContextProfileServiceRoutes(
            httpBoundary = httpBoundary,
            contextProfiles = contextProfiles,
            productFoundationIdentity = ::productFoundationIdentity,
        )
    private val foundationalFieldServiceRoutes =
        VexLifeFoundationalFieldServiceRoutes(
            httpBoundary = httpBoundary,
        )
    private val memoryServiceRoutes =
        VexLifeMemoryServiceRoutes(
            httpBoundary = httpBoundary,
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            selectedConversationThreadRef = {
                selectedConversationAddressOrNull()
                    ?.threadRef
            },
            memoryReader = memoryReader,
        )
    private val memoryDreamServiceRoutes =
        VexLifeMemoryDreamServiceRoutes(
            httpBoundary = httpBoundary,
            execution = dreamExecutor,
        )
    private val localAsrServiceHost =
        VexLifeLocalAsrServiceHost(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            replyLanguage = {
                personSettings.read()
                    .replyLanguage
            },
        )

    private val localAsrServiceRoutes =
        VexLifeLocalAsrServiceRoutes(
            httpBoundary = httpBoundary,
            host = localAsrServiceHost,
            sourceSha = sourceSha,
            replyLanguage = {
                personSettings.read()
                    .replyLanguage
            },
        )

    private val vexLabs =
        VexLabsNativeTest(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            currentRuntimeEvidence =
                currentQualifiedRuntimeEvidence,
            activeContextProfile = {
                contextProfiles.readActive(
                    productFoundationIdentity(),
                )
            },
            personContext =
                ::personContext,
            currentProductConversationAddress =
                ::selectedConversationAddressOrNull,
            currentProductConversationHead = {
                selectedConversationAddressOrNull()
                    ?.let {
                        address ->
                        DirectConversationStore(
                            productHome =
                                Path.of(
                                    startupSetup.productHome,
                                ),
                            threadRef =
                                address.threadRef,
                            channelRef =
                                address.channelRef,
                        )
                            .currentHeadCoordinate()
                            ?.conversationHeadSha256
                    }
            },
        )

    private val conversationExecutionGate =
        VexLifeConversationExecutionGate()

    private val localArtifactStore =
        VexLifeLocalArtifactStore(
            Path.of(
                startupSetup.productHome,
            ),
        )

    private val attachmentDraft =
        VexLifeAttachmentDraftRuntime()

    private val localSources =
        VexLifeLocalSourceStore(
            Path.of(
                startupSetup.productHome,
            ),
        )

    private val workspaceEffects =
        VexLifeWorkspaceEffectStore(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            localSources =
                localSources,
        )

    private val workspaceChecks =
        VexLifeWorkspaceCheckStore(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            localSources =
                localSources,
        )

    private val workspaceRuns =
        VexLifeWorkspaceRunStore(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            localSources =
                localSources,
        )

    private val localSourcesMutationLock =
        Any()


    private val localSourcesServiceRoutes =
        VexLifeLocalSourcesServiceRoutes(
            httpBoundary = httpBoundary,
            localSources = localSources,
            localFolderPicker = localFolderPicker,
            localSourcesMutationLock = localSourcesMutationLock,
        )

    private val workspaceEffectsServiceRoutes =
        VexLifeWorkspaceEffectsServiceRoutes(
            httpBoundary = httpBoundary,
            workspaceEffects = workspaceEffects,
            localSourcesMutationLock = localSourcesMutationLock,
        )

    private val workspaceChecksServiceRoutes =
        VexLifeWorkspaceChecksServiceRoutes(
            httpBoundary = httpBoundary,
            workspaceChecks = workspaceChecks,
            localSourcesMutationLock = localSourcesMutationLock,
        )

    private val workspaceRunsServiceRoutes =
        VexLifeWorkspaceRunsServiceRoutes(
            httpBoundary = httpBoundary,
            workspaceRuns = workspaceRuns,
            localSourcesMutationLock = localSourcesMutationLock,
        )

    private val diagnostics =
        VexLifeDiagnostics(home = Path.of(startupSetup.productHome), sourceSha = sourceSha).also {
            it.startObserving()
        }
    private val diagnosticsServiceRoutes =
        VexLifeDiagnosticsServiceRoutes(
            httpBoundary = httpBoundary,
            diagnostics = diagnostics,
        )

    /** Settings → Models projects the current serving Session; runtime effects stay outside it. */
    private val models =
        VexLifeModels(
            productHome = Path.of(startupSetup.productHome),
            servingModelRef = servingModelRef,
            currentQualifiedRuntimeEvidence = currentQualifiedRuntimeEvidence,
            currentQualifiedVisualInputEvidence = currentQualifiedVisualInputEvidence,
            totalMemoryBytes = {
                currentTotalMemoryBytes()
            },
            runtimeRealizations =
                vexlife.model.heretic.HereticRuntimeRealization.Resolver(
                    vexlife.model.heretic.HereticRuntimeRealization.TargetSource(
                        vexlife.platform.VexLifeJvmPlatformTarget::requireCurrent,
                    ),
                ),
            modelSwitchRealization = modelSwitchRealization,
            partnerSwitchRealization = partnerSwitchRealization,
            onChanged = ::publishModelsProjection,
        )

    private val mutableModelsProjection =
        MutableStateFlow(
            models.projection(),
        )

    private fun publishModelsProjection() {
        mutableModelsProjection.value =
            models.projection()
    }

    private val inferenceControlLock =
        Any()

    private val conversationServiceHost =
        VexLifeConversationServiceHost(
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            attachmentDraft = attachmentDraft,
            executionGate = conversationExecutionGate,
            promptPreparation = promptPreparation,
            followUpReadiness = ::followUpReadinessProjection,
        )

    private val conversationServiceRoutes =
        VexLifeConversationServiceRoutes(
            httpBoundary = httpBoundary,
            host = conversationServiceHost,
            executionGate = conversationExecutionGate,
            afterNavigationRealized = {
                runCatching {
                    promptPreparation
                        ?.refreshCurrent(
                            runtime =
                                currentQualifiedRuntimeEvidence(),
                            reasonRef =
                                "CONVERSATION_NAVIGATION",
                        )
                }
            },
        )
    private val conversationReadServiceRoutes =
        VexLifeConversationReadServiceRoutes(
            httpBoundary = httpBoundary,
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            selectedAddress =
                conversationServiceHost::selectedAddressOrNull,
            navigationProjection =
                conversationServiceHost::navigationProjection,
        )

    private val conversationTurnResponseProjection =
        VexLifeConversationTurnResponseProjection(
            promptContextProjection =
                VexLifePromptContextServiceProjection::project,
        )

    private val conversationTurnServiceRoutes =
        VexLifeConversationTurnServiceRoutes(
            httpBoundary = httpBoundary,
            productHome =
                Path.of(
                    startupSetup.productHome,
                ),
            startupSetup = startupSetup,
            executor = executor,
            turnExecutor = turnExecutor,
            streamingTurnExecutor = streamingTurnExecutor,
            partnerTurnExecutor = partnerTurnExecutor,
            streamingPartnerTurnExecutor = streamingPartnerTurnExecutor,
            models = models,
            partnerInference = partnerInference,
            currentQualifiedRuntimeEvidence = currentQualifiedRuntimeEvidence,
            privateConversation = privateConversation,
            conversationExecutionGate = conversationExecutionGate,
            conversationServiceHost = conversationServiceHost,
            attachmentDraft = attachmentDraft,
            localArtifactStore = localArtifactStore,
            currentVisualInputEvidenceOrNull =
                ::currentVisualInputEvidenceOrNull,
            conversationAttemptIndex = conversationAttemptIndex,
            conversationAttemptIndexForThread =
                conversationAttemptIndexForThread,
            contextProfiles = contextProfiles,
            productFoundationIdentity = ::productFoundationIdentity,
            personContext = ::personContext,
            conversationTurnResponseProjection =
                conversationTurnResponseProjection,
        )


    /**
     * One browser-carriage stream for independently-owned reactive Product projections.
     *
     * This is transport multiplexing only: each producer remains its existing owner StateFlow,
     * each data payload is the exact existing typed projection JSON, and the SSE event name is that
     * owner's existing individual event path. No cross-owner ordering, revision, history, or
     * replacement truth store is formed.
     */
    private data class ProductObservationFrame(
        val sourcePath: String,
        val payload: String,
    )

    private fun handleProductObservationEvents(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        exchange.responseHeaders.set(
            "content-type",
            "text/event-stream; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.responseHeaders.set(
            "x-accel-buffering",
            "no",
        )
        exchange.sendResponseHeaders(
            200,
            0,
        )

        try {
            runBlocking {
                channelFlow {
                    launch {
                        conversationServiceHost.turnHost.observations.collect { observation ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.ConversationTurnEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(
                                        conversationServiceHost.turnHost.projection(observation),
                                    ),
                                ),
                            )
                        }
                    }
                    launch {
                        conversationServiceHost.conversationChanges.collect { projection ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.ConversationEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(projection),
                                ),
                            )
                        }
                    }
                    launch {
                        conversationServiceHost.navigationProjections.collect { projection ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.ConversationNavigationEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(projection),
                                ),
                            )
                        }
                    }
                    launch {
                        attachmentDraft.states.collect { state ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.AttachmentDraftEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(
                                        attachmentDraftServiceRoutes.projection(state),
                                    ),
                                ),
                            )
                        }
                    }
                    launch {
                        privateConversation.observations.collect { observation ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.PrivateEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(
                                        privateServiceRoutes.projection(observation),
                                    ),
                                ),
                            )
                        }
                    }
                    launch {
                        mutableModelsProjection.collect { projection ->
                            send(
                                ProductObservationFrame(
                                    VexLifeProdServiceContract.ModelsEventsPath,
                                    httpBoundary.jsonCodec.encodeToString(projection),
                                ),
                            )
                        }
                    }
                }
                    .collect { frame ->
                        exchange.responseBody.write(
                            (
                                "event: " +
                                    frame.sourcePath +
                                    "\n" +
                                    "data: " +
                                    frame.payload +
                                    "\n\n"
                            ).toByteArray(StandardCharsets.UTF_8),
                        )
                        exchange.responseBody.flush()
                    }
            }
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Throwable) {
            // Disconnect ends only carriage. Existing owners retain current State.
        } finally {
            runCatching { exchange.responseBody.close() }
        }
    }

    private fun handleModelsEvents(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        exchange.responseHeaders.set(
            "content-type",
            "text/event-stream; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.responseHeaders.set(
            "x-accel-buffering",
            "no",
        )
        exchange.sendResponseHeaders(
            200,
            0,
        )

        try {
            runBlocking {
                mutableModelsProjection.collect {
                    projection ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            projection,
                        )
                    exchange.responseBody.write(
                        (
                            "data: " +
                                payload +
                                "\n\n"
                        )
                            .toByteArray(
                                StandardCharsets.UTF_8,
                            ),
                    )
                    exchange.responseBody.flush()
                }
            }
        } catch (
            interrupted: InterruptedException,
        ) {
            Thread.currentThread().interrupt()
        } catch (
            _: Throwable,
        ) {
            // A disconnected browser ends only this presentation subscription. Models truth remains
            // with its existing owner and the next subscriber receives the current projection.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    private fun sourceAwareModelsProjection(): VexLifeInferenceCurrentState.Projection {
        val composition =
            partnerInference

        while (
            true
        ) {
            val stagedBefore =
                models.stagedInferenceTarget()
            val partnerServingBefore =
                models.partnerServing()
            val local =
                models.projection()
            val stagedAfter =
                models.stagedInferenceTarget()
            val partnerServingAfter =
                models.partnerServing()

            if (
                stagedBefore !=
                    stagedAfter ||
                partnerServingBefore !=
                    partnerServingAfter
            ) {
                continue
            }

            return if (
                composition !=
                null
            ) {
                composition.observe(
                    local = local,
                    stagedTarget = stagedAfter,
                    partnerServing = partnerServingAfter,
                    localRuntimeEvidence =
                        runCatching {
                            currentQualifiedRuntimeEvidence()
                        }
                            .getOrNull(),
                )
                    .current
            } else {
                VexLifeInferenceCurrentState.project(
                    productHome =
                        Path.of(
                            startupSetup.productHome,
                        ),
                    local = local,
                    partner =
                        VexLifePartnerModelsCurrentState.Projection(
                            configuredProviders = emptyList(),
                            connectionByProfileRef = emptyMap(),
                            offerings = emptyList(),
                        ),
                    stagedTargetOrNull =
                        stagedAfter
                            ?.takeIf {
                                it.sourceKind ==
                                    VexLifeModelSourceProjection.SourceKind.LOCAL
                            },
                )
            }
        }
    }


    private fun sourceAwareModelControl(
        controlRef: String,
        handle: String,
    ): VexLifeInferenceCurrentState.Projection =
        synchronized(
            inferenceControlLock,
        ) {
            val current =
                sourceAwareModelsProjection()
            val target =
                VexLifeInferenceSelection.requireTarget(
                    models = current.models,
                    handle = handle,
                )

            when (
                controlRef
            ) {
                VexLifeModelsFamily.ControlSelect -> {
                    when (
                        target.sourceKind
                    ) {
                        VexLifeModelSourceProjection.SourceKind.LOCAL ->
                            models.control(
                                controlRef = controlRef,
                                handle = handle,
                            )

                        VexLifeModelSourceProjection.SourceKind.PARTNER -> {
                            require(
                                !current.models.rows
                                    .single {
                                        it.handle ==
                                            handle
                                    }
                                    .targeted,
                            ) {
                                "Partner Select requires a row that is not already targeted"
                            }
                            require(
                                !models.switchInProgress(),
                            ) {
                                "Partner Select is unavailable while a model switch is active"
                            }
                            models.stageInferenceTarget(
                                models = current.models,
                                handle = handle,
                            )
                        }
                    }
                }

                VexLifeModelsFamily.ControlUse -> {
                    val staged =
                        requireNotNull(
                            models.stagedInferenceTarget(),
                        ) {
                            "source-aware Use requires one staged inference target"
                        }
                    require(
                        staged ==
                            target,
                    ) {
                        "source-aware Use handle does not match the exact staged inference target"
                    }

                    when (
                        target.sourceKind
                    ) {
                        VexLifeModelSourceProjection.SourceKind.LOCAL ->
                            models.control(
                                controlRef = controlRef,
                                handle = handle,
                            )

                        VexLifeModelSourceProjection.SourceKind.PARTNER ->
                            models.useStagedPartnerInference(
                                models = current.models,
                                controlRef = controlRef,
                            )
                    }
                }

                else ->
                    throw IllegalArgumentException(
                        "source-aware Models control admits only Select or Use",
                    )
            }

            sourceAwareModelsProjection()
        }

    private val privateCompletion =
        privateCompletionOverride
            ?: VexLifePrivateConversation.Completion { messages ->
                DirectCompanionConnection
                    .invoke(
                        runtime = startupSetup.qualifiedRuntimeEvidence,
                        messages = messages,
                    )
                    .let { it.content to it.sealedHumanReasoning }
            }


    private val privateServiceRoutes =
        VexLifePrivateServiceRoutes(
            httpBoundary = httpBoundary,
            privateConversation = privateConversation,
            modelSwitchInProgress = models::switchInProgress,
            modelSwitchHeld = models::switchHeld,
            productHome = Path.of(startupSetup.productHome),
            memoryReader = memoryReader,
            replyLanguage = {
                personSettings.read().replyLanguage
            },
            completion = privateCompletion,
        )

    companion object {
        /**
         * Release gate for paid external-provider qualification.
         *
         * The Product/UI/service relationship is wired while this is false, but no credential body
         * is read and no protected-host/provider effect is admitted from the human connection route.
         * Reopening this gate requires an intentional source change after live-provider testing is
         * funded and ready to resume.
         */
        private const val PartnerConnectionLiveEffectsEnabledForThisRelease =
            false

        private val SourceShaPattern =
            Regex(
                "[0-9a-f]{40,64}",
            )

        private const val PrivateGapRecentDays = 14L

        private val ProductMemoryReader: (Path) -> VexLifeMemoryContract.Context = {
            VexLifeCurrentMemoryReader.readCurrent(it)
        }

        private fun currentTarget(): vexlife.platform.VexLifePlatformRealization.Target =
            vexlife.platform.VexLifeJvmPlatformTarget.requireCurrent()

        private fun currentTotalMemoryBytes(): Long? =
            when (
                currentTarget()
            ) {
                vexlife.model.heretic.HereticRuntimeRealization.MacArm64 ->
                    runCatching {
                            vexlife.model.heretic.runtime.HereticMacHostProfile
                                .observeCurrent()
                                .observation
                                .totalMemoryBytes
                        }
                        .getOrNull()

                vexlife.model.heretic.HereticRuntimeRealization.WindowsX64 ->
                    vexlife.platform.windows.VexLifeProdWindowsCurrentState.totalMemoryBytes()

                else ->
                    null
            }

        private fun observeCurrentState(
            productHome: Path,
        ): VexLifeProdServiceContract.CurrentStateProjection =
            when (
                currentTarget()
            ) {
                vexlife.model.heretic.HereticRuntimeRealization.MacArm64 ->
                    VexLifeProdCurrentState.observeCurrentMac(
                        productHome,
                    )

                vexlife.model.heretic.HereticRuntimeRealization.WindowsX64 ->
                    vexlife.platform.windows.VexLifeProdWindowsCurrentState.observe(
                        productHome,
                    )

                else ->
                    error(
                        "VexLife-Prod service has no current-state projector for target " +
                            vexlife.model.heretic.HereticRuntimeRealization.targetRef(
                                currentTarget(),
                            ),
                    )
            }

        private fun selectedConversationThreadRef(
            productHome: Path,
        ): String =
            when (
                val state =
                    VexLifeConversationNavigationOwner.observe(
                        productHome,
                    )
            ) {
                is VexLifeConversationNavigationFamily.Current ->
                    state.address.threadRef

                is VexLifeConversationNavigationFamily.Held ->
                    throw IllegalStateException(
                        "selected Conversation is held: " +
                            state.reason,
                    )
            }

        /**
         * Ordinary product entry consumes the already-qualified Session at the fixed source-owned
         * loopback coordinate. Each new Send re-observes runtime currentness through the Session;
         * the service does not become a runtime or Conversation owner.
         */
        internal fun start(
            sourceSha: String,
            session: VexLifeProdRuntimeSession,
            visionRuntimeExecutablePathOrNull: String?,
            partnerHostExecutablePathOrNull: String? = null,
        ): VexLifeProdLocalService {
            val visionRuntime =
                visionRuntimeExecutablePathOrNull
                    ?.let {
                        executablePath ->
                        val runtime =
                            VexLifeProdVisionRuntime.open(
                                Path.of(
                                    executablePath,
                                ),
                            )
                        object :
                            VexLifeVisionServiceRuntime {
                            override fun project(): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse =
                                runtime.project()

                            override fun engage(
                                requestRef: String,
                            ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse =
                                runtime.engage(
                                    requestRef,
                                )

                            override fun stop(
                                requestRef: String,
                            ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse =
                                runtime.stop(
                                    requestRef,
                                )

                            override fun close() {
                                runtime.close()
                            }
                        }
                    }

            val sessionRef =
                AtomicReference(
                    session,
                )
            val sessionFence =
                ReentrantReadWriteLock(
                    true,
                )

            val promptPreparation =
                VexLifePromptPreparation()
            val continuitySemanticSession =
                VexLifeContinuitySemanticServiceSession.establish(
                    Path.of(
                        session.foundation.productHome,
                    ),
                )
            val serviceProductHome =
                Path.of(
                    session.foundation.productHome,
                )
            val historicalReachStore =
                VexLifeConversationHistoricalReachStore(
                    serviceProductHome,
                )
            val historicalReachAdmission =
                VexLifeFederatedContinuitySourceLocator.ThreadAdmission {
                    address ->
                    historicalReachStore
                        .read(
                            address.threadRef,
                        )
                        .allowed
                }
            val continuitySourceLocatorBackend =
                continuitySemanticSession.backend
            val conversationAttemptIndex =
                DirectConversationAttemptIndex()
            val conversationAttemptIndexes =
                ConcurrentHashMap<String, DirectConversationAttemptIndex>()
                    .also {
                        it[
                            DirectConversationIdentity.ThreadRef
                        ] =
                            conversationAttemptIndex
                    }
            val currentMemoryHotPath =
                VexLifeCurrentMemoryHotPath(
                    serviceProductHome,
                )
            val memoryDreamExecution =
                VexLifeMemoryDreamProductExecution(
                    productHome = serviceProductHome,
                    selectedConversationThreadRef = {
                        selectedConversationThreadRef(
                            serviceProductHome,
                        )
                    },
                )
            val memoryHotPaths =
                ConcurrentHashMap<String, VexLifeCurrentMemoryHotPath>()
                    .also {
                        it[
                            DirectConversationIdentity.ThreadRef
                        ] =
                            currentMemoryHotPath
                    }

            fun attemptIndexFor(
                threadRef: String,
            ): DirectConversationAttemptIndex =
                conversationAttemptIndexes.computeIfAbsent(
                    threadRef,
                ) {
                    DirectConversationAttemptIndex(
                        threadRef = threadRef,
                    )
                }

            fun memoryHotPathFor(
                threadRef: String,
            ): VexLifeCurrentMemoryHotPath =
                memoryHotPaths.computeIfAbsent(
                    threadRef,
                ) {
                    VexLifeCurrentMemoryHotPath(
                        productHome = serviceProductHome,
                        threadRef = threadRef,
                    )
                }

            fun locatorBackendFor(
                threadRef: String,
            ): VexLifeContinuitySourceLocator.Backend =
                continuitySemanticSession.backendForThread(
                    threadRef,
                )

            val federatedContinuitySourceBackendProvider =
                VexLifeFederatedContinuitySourceLocator.BackendProvider {
                    address ->
                    locatorBackendFor(
                        address.threadRef,
                    )
                }

            fun <T> withCurrentSession(
                block: (VexLifeProdRuntimeSession) -> T,
            ): T {
                val read =
                    sessionFence.readLock()
                read.lock()
                return try {
                    block(
                        sessionRef.get(),
                    )
                } finally {
                    read.unlock()
                }
            }

            fun visualInterpreterFor(
                current: VexLifeProdRuntimeSession,
            ): DirectCompanionTurn.VisualInterpreter =
                VexLifeVisualInterpreter(
                    productHome =
                        Path.of(
                            current.foundation.productHome,
                        ),
                    currentVisualRuntime = {
                        requireNotNull(
                            VexLifeVisualPythonEnvironment.observeQualifiedCurrent(
                                productHome =
                                    Path.of(
                                        current.foundation.productHome,
                                    ),
                                currentTextRuntime =
                                    current.observeCurrentQualifiedRuntimeEvidence(),
                            ),
                        ) {
                            "static-image interpretation lost its exact qualified visual runtime"
                        }
                    },
                )

            val partnerInference =
                partnerHostExecutablePathOrNull
                    ?.let {
                        helperPath ->
                        require(
                            vexlife.platform.VexLifeJvmPlatformTarget.requireCurrent() ==
                                vexlife.model.heretic.HereticRuntimeRealization.MacArm64,
                        ) {
                            "current Product source admits a packaged Partner helper only on macOS"
                        }
                        val plan =
                            VexLifePartnerMacHostRealization.plan(
                                helperPath,
                            )
                        val client =
                            VexLifePartnerNativeHostClient(
                                VexLifePartnerMacHostRealization.processHost(
                                    plan,
                                ),
                            )
                        VexLifeProdPartnerInference(
                            productHome =
                                Path.of(
                                    session.foundation.productHome,
                                ),
                            host = client,
                            executor = client,
                        )
                    }

            val modelSwitchRealization =
                VexLifeModels.ModelSwitchRealization {
                    realization,
                    observe,
                    ->
                    require(
                        realization.target ==
                            vexlife.platform.VexLifeJvmPlatformTarget.requireCurrent(),
                    ) {
                        "model switch realization target does not match the current JVM host"
                    }
                    observe(
                        VexLifeModels.SwitchPhase.WaitingForCurrentTurn,
                    )
                    val restorePreparationOnFailure =
                        promptPreparation.nextTurnPreparationPending()
                    promptPreparation.invalidateAndAwait(
                        "MODEL_SWITCH",
                    )
                    val write =
                        sessionFence.writeLock()
                    write.lock()
                    try {
                        observe(
                            VexLifeModels.SwitchPhase.PreparingTarget,
                        )
                        val current =
                            sessionRef.get()
                        try {
                            val next =
                                VexLifeProdRuntimeSessionFactory.establishExact(
                                    productHome =
                                        Path.of(
                                            current.foundation.productHome,
                                        ),
                                    realization = realization,
                                    allowAcquisition = false,
                                    allowRuntimeStart = true,
                                    progress =
                                        object :
                                            VexLifeProdSetupProgress {
                                            override fun phase(
                                                phase: VexLifeProdSetupProgress.Phase,
                                            ) {
                                                if (
                                                    phase ==
                                                        VexLifeProdSetupProgress.Phase.StartingLocalModel
                                                ) {
                                                    observe(
                                                        VexLifeModels.SwitchPhase.SwitchingRuntime,
                                                    )
                                                }
                                            }

                                            override fun artifactBytes(
                                                completedBytes: Long,
                                                totalBytes: Long,
                                            ) = Unit
                                        },
                                )
                            require(
                                next.foundation.qualifiedRuntimeEvidence.realizationRef ==
                                    realization.realizationRef,
                            ) {
                                "model switch qualified a runtime other than the selected realization"
                            }
                            sessionRef.set(
                                next,
                            )
                            promptPreparation.startCurrent(
                                next.foundation.qualifiedRuntimeEvidence,
                            )
                        } catch (
                            error: Throwable,
                        ) {
                            if (
                                restorePreparationOnFailure
                            ) {
                                promptPreparation.startCurrent(
                                    current.foundation.qualifiedRuntimeEvidence,
                                )
                            }
                            throw error
                        }
                    } finally {
                        write.unlock()
                    }
                }

            val partnerSwitchRealization =
                partnerInference
                    ?.let {
                        composition ->
                        VexLifeModels.PartnerSwitchRealization {
                            target,
                            observe,
                            ->
                            observe(
                                VexLifeModels.SwitchPhase.WaitingForCurrentTurn,
                            )
                            val restorePreparationOnFailure =
                                promptPreparation.nextTurnPreparationPending()
                            promptPreparation.invalidateAndAwait(
                                "MODEL_SWITCH",
                            )
                            val write =
                                sessionFence.writeLock()
                            write.lock()
                            try {
                                observe(
                                    VexLifeModels.SwitchPhase.PreparingTarget,
                                )
                                val current =
                                    sessionRef.get()
                                try {
                                    val outcome =
                                        composition.qualify(
                                            target,
                                        )
                                    if (
                                        restorePreparationOnFailure &&
                                            outcome is
                                            vexlife.partner.VexLifePartnerLiveQualification.Outcome.Held
                                    ) {
                                        promptPreparation.startCurrent(
                                            current.foundation.qualifiedRuntimeEvidence,
                                        )
                                    }
                                    outcome
                                } catch (
                                    error: Throwable,
                                ) {
                                    if (
                                        restorePreparationOnFailure
                                    ) {
                                        promptPreparation.startCurrent(
                                            current.foundation.qualifiedRuntimeEvidence,
                                        )
                                    }
                                    throw error
                                }
                            } finally {
                                write.unlock()
                            }
                        }
                    }

            val workspaceCheckRuntimeSource =
                VexLifeWorkspaceTextCheck.PrivateServiceImageRuntimeSource(
                    imageRoot =
                        Path.of(
                            "",
                        )
                            .toAbsolutePath()
                            .normalize(),
                    expectedSourceSha =
                        sourceSha,
                )
            val workspaceJavaTestRuntimeSource =
                VexLifeWorkspaceJavaTest.PrivateServiceImageRuntimeSource(
                    imageRoot =
                        Path.of(
                            "",
                        )
                            .toAbsolutePath()
                            .normalize(),
                    expectedSourceSha =
                        sourceSha,
                )
            val workspaceCapabilityOwners =
                VexLifeCapabilityBridge.OwnerBindings(
                    checkWorkspace = {
                        productHome,
                        operationRef,
                        sourceRef,
                        request,
                        ->
                        VexLifeWorkspaceTextCheck(
                            productHome = productHome,
                            runtimeSource = workspaceCheckRuntimeSource,
                        )
                            .check(
                                operationRef = operationRef,
                                sourceRef = sourceRef,
                                request = request,
                            )
                    },
                    testWorkspace = {
                        productHome,
                        operationRef,
                        sourceRef,
                        request,
                        ->
                        VexLifeWorkspaceJavaTest(
                            productHome = productHome,
                            runtimeSource = workspaceJavaTestRuntimeSource,
                        )
                            .test(
                                operationRef = operationRef,
                                sourceRef = sourceRef,
                                request = request,
                            )
                    },
                )

            fun turnAddress(
                intent: DirectCompanionTurn.Intent,
            ): VexLifeConversationSelection.Address =
                intent.conversationAddress
                    ?: VexLifeConversationSelection.LegacyDirect

            return startAt(
                sourceSha = sourceSha,
                startupSetup = session.foundation,
                conversationAttemptIndex =
                    conversationAttemptIndex,
                address =
                    InetSocketAddress(
                        VexLifeProdServiceContract.Host,
                        VexLifeProdServiceContract.Port,
                    ),
                frameAddress =
                    InetSocketAddress(
                        VexLifeProdServiceContract.Host,
                        VexLifeProdBrowserContract.FrameHostPort,
                    ),
                turnExecutor =
                    TurnExecutor {
                        _,
                        intent,
                        ->
                        withCurrentSession {
                            current ->
                            val address =
                                turnAddress(
                                    intent,
                                )
                            DirectCompanionTurn.perform(
                                session = current,
                                intent = intent,
                                visualInterpreter =
                                    visualInterpreterFor(
                                        current,
                                    ),
                                promptPreparation =
                                    promptPreparation,
                                workspaceCheckRuntimeSource =
                                    workspaceCheckRuntimeSource,
                                workspaceJavaTestRuntimeSource =
                                    workspaceJavaTestRuntimeSource,
                                capabilityOwners =
                                    workspaceCapabilityOwners,
                                continuitySourceLocatorBackend =
                                    locatorBackendFor(
                                        address.threadRef,
                                    ),
                                federatedContinuitySourceBackendProvider =
                                    federatedContinuitySourceBackendProvider,
                                federatedContinuitySourceThreadAdmission =
                                    historicalReachAdmission,
                                conversationAttemptIndex =
                                    attemptIndexFor(
                                        address.threadRef,
                                    ),
                                memoryHotPath =
                                    memoryHotPathFor(
                                        address.threadRef,
                                    ),
                            )
                        }
                    },
                streamingTurnExecutor =
                    StreamingTurnExecutor {
                        _,
                        intent,
                        observer,
                        cancellation,
                        ->
                        withCurrentSession {
                            current ->
                            val address =
                                turnAddress(
                                    intent,
                                )
                            DirectCompanionTurn.perform(
                                session = current,
                                intent = intent,
                                progressObserver = observer,
                                cancellation = cancellation,
                                visualInterpreter =
                                    visualInterpreterFor(
                                        current,
                                    ),
                                promptPreparation =
                                    promptPreparation,
                                workspaceCheckRuntimeSource =
                                    workspaceCheckRuntimeSource,
                                workspaceJavaTestRuntimeSource =
                                    workspaceJavaTestRuntimeSource,
                                capabilityOwners =
                                    workspaceCapabilityOwners,
                                continuitySourceLocatorBackend =
                                    locatorBackendFor(
                                        address.threadRef,
                                    ),
                                federatedContinuitySourceBackendProvider =
                                    federatedContinuitySourceBackendProvider,
                                federatedContinuitySourceThreadAdmission =
                                    historicalReachAdmission,
                                conversationAttemptIndex =
                                    attemptIndexFor(
                                        address.threadRef,
                                    ),
                                memoryHotPath =
                                    memoryHotPathFor(
                                        address.threadRef,
                                    ),
                            )
                        }
                    },
                partnerTurnExecutor =
                    PartnerTurnExecutor {
                        _,
                        intent,
                        partnerTextTurn,
                        ->
                        withCurrentSession {
                            current ->
                            val address =
                                turnAddress(
                                    intent,
                                )
                            DirectCompanionTurn.perform(
                                session = current,
                                intent = intent,
                                partnerTextTurn = partnerTextTurn,
                                promptPreparation =
                                    promptPreparation,
                                continuitySourceLocatorBackend =
                                    locatorBackendFor(
                                        address.threadRef,
                                    ),
                                federatedContinuitySourceBackendProvider =
                                    federatedContinuitySourceBackendProvider,
                                federatedContinuitySourceThreadAdmission =
                                    historicalReachAdmission,
                                conversationAttemptIndex =
                                    attemptIndexFor(
                                        address.threadRef,
                                    ),
                                memoryHotPath =
                                    memoryHotPathFor(
                                        address.threadRef,
                                    ),
                            )
                        }
                    },
                streamingPartnerTurnExecutor =
                    StreamingPartnerTurnExecutor {
                        _,
                        intent,
                        partnerTextTurn,
                        observer,
                        cancellation,
                        ->
                        withCurrentSession {
                            current ->
                            val address =
                                turnAddress(
                                    intent,
                                )
                            DirectCompanionTurn.perform(
                                session = current,
                                intent = intent,
                                progressObserver = observer,
                                cancellation = cancellation,
                                partnerTextTurn = partnerTextTurn,
                                promptPreparation =
                                    promptPreparation,
                                continuitySourceLocatorBackend =
                                    locatorBackendFor(
                                        address.threadRef,
                                    ),
                                federatedContinuitySourceBackendProvider =
                                    federatedContinuitySourceBackendProvider,
                                federatedContinuitySourceThreadAdmission =
                                    historicalReachAdmission,
                                conversationAttemptIndex =
                                    attemptIndexFor(
                                        address.threadRef,
                                    ),
                                memoryHotPath =
                                    memoryHotPathFor(
                                        address.threadRef,
                                    ),
                            )
                        }
                    },
                dreamExecutor = memoryDreamExecution,
                memoryReader = {
                    currentMemoryHotPath.readContext()
                },
                memoryProviderSelectionAtCap = {
                    memoryTokenCap ->
                    currentMemoryHotPath.readSelection(
                        memoryTokenCap,
                    )
                },
                currentStateObserver = {
                    observeCurrentState(
                        Path.of(
                            sessionRef
                                .get()
                                .foundation
                                .productHome,
                        ),
                    )
                },
                visionRuntime = visionRuntime,
                servingModelRef = {
                    sessionRef
                        .get()
                        .foundation
                        .qualifiedRuntimeEvidence
                        .modelRef
                },
                currentQualifiedRuntimeEvidence = {
                    withCurrentSession {
                        current ->
                        current.currentQualifiedRuntimeEvidence()
                    }
                },
                currentQualifiedVisualInputEvidence = {
                    withCurrentSession {
                        current ->
                        VexLifeVisualPythonEnvironment.qualifyCurrent(
                            productHome =
                                Path.of(
                                    current.foundation.productHome,
                                ),
                            currentTextRuntime =
                                current.observeCurrentQualifiedRuntimeEvidence(),
                        )
                    }
                },
                servingRuntimeReceiptRef = {
                    sessionRef
                        .get()
                        .foundation
                        .qualifiedRuntimeEvidence
                        .runtimeReceiptRef
                },
                servingPromptCacheEntryLimit = {
                    sessionRef
                        .get()
                        .foundation
                        .promptCacheEntryLimit
                },
                modelSwitchRealization = modelSwitchRealization,
                partnerSwitchRealization = partnerSwitchRealization,
                partnerInference = partnerInference,
                partnerConnectionLiveEffectsEnabled =
                    PartnerConnectionLiveEffectsEnabledForThisRelease,
                promptPreparation = promptPreparation,
                runtimeSessionClose = {
                    sessionRef
                        .get()
                        .close()
                },
                continuitySemanticRuntimeClose =
                    continuitySemanticSession::close,
                runtimeSessionRelinquishForRestart = {
                    if (
                        vexlife.platform.VexLifeJvmPlatformTarget.requireCurrent() ==
                            vexlife.model.heretic.HereticRuntimeRealization.MacArm64
                    ) {
                        VexLifeProdMacRuntimeHandoff.consumeForServiceClose(
                            productHome =
                                Path.of(
                                    sessionRef
                                        .get()
                                        .foundation
                                        .productHome,
                                ),
                            serviceSourceSha =
                                sourceSha,
                        )
                    } else {
                        false
                    }
                },
                privateCompletion =
                    VexLifePrivateConversation.Completion {
                        messages ->
                        withCurrentSession {
                            current ->
                            DirectCompanionConnection
                                .invoke(
                                    runtime =
                                        current.currentQualifiedRuntimeEvidence(),
                                    messages = messages,
                                )
                                .let {
                                    it.content to it.sealedHumanReasoning
                                }
                        }
                    },
            )
        }

        internal fun startForTest(
            sourceSha: String,
            setup: VexLifeProdLocalSetup.Result,
            turnExecutor: TurnExecutor,
            streamingTurnExecutor: StreamingTurnExecutor? =
                null,
            partnerTurnExecutor: PartnerTurnExecutor? =
                null,
            streamingPartnerTurnExecutor: StreamingPartnerTurnExecutor? =
                null,
            dreamExecutor: VexLifeMemoryDreamServiceExecution? =
                null,
            visionRuntime: VexLifeVisionServiceRuntime? =
                null,
            currentStateObserver: (() -> VexLifeProdServiceContract.CurrentStateProjection)? =
                null,
            memoryReader: ((Path) -> VexLifeMemoryContract.Context)? = null,
            privateCompletion: VexLifePrivateConversation.Completion? = null,
            servingModelRef: (() -> String?)? = null,
            currentQualifiedRuntimeEvidence: (() -> HereticModelConfiguration.QualifiedRuntimeEvidence)? = null,
            currentQualifiedVisualInputEvidence:
                (() -> VexLifeVisualInputQualification.QualifiedRuntimeEvidence?)? =
                null,
            servingRuntimeReceiptRef: (() -> String)? = null,
            servingPromptCacheEntryLimit: (() -> Int?)? = null,
            modelSwitchRealization: VexLifeModels.ModelSwitchRealization? = null,
            partnerSwitchRealization: VexLifeModels.PartnerSwitchRealization? = null,
            partnerInference: VexLifeProdPartnerInference? = null,
            partnerConnectionLiveEffectsEnabled: Boolean = false,
            conversationAttemptIndex: DirectConversationAttemptIndex? = null,
            promptPreparation: VexLifePromptPreparation? = null,
            localFolderPicker: VexLifeLocalFolderPicker =
                VexLifeLocalFolderPicker.SystemDesktop,
            runtimeSessionClose: (() -> Unit)? = null,
            continuitySemanticRuntimeClose: (() -> Unit)? = null,
            runtimeSessionRelinquishForRestart: (() -> Boolean)? = null,
            releaseAlertsProjection: (() -> VexLifeReleaseInboxFamily.DisplayState)? = null,
            releaseAlertsControl:
                ((
                    String,
                    VexLifeReleaseIdentity.Coordinate,
                ) -> VexLifeReleaseUpdates.ControlResult)? =
                null,
        ): VexLifeProdLocalService =
            startAt(
                sourceSha = sourceSha,
                startupSetup =
                    VexLifeProdRuntimeSession.Foundation(
                        state = setup.state,
                        productHome = setup.productHome,
                        qualifiedRuntimeEvidence = setup.qualifiedRuntimeEvidence,
                        promptCacheEntryLimit = setup.promptCacheEntryLimit,
                    ),
                address =
                    InetSocketAddress(
                        VexLifeProdServiceContract.Host,
                        0,
                    ),
                frameAddress =
                    InetSocketAddress(
                        VexLifeProdServiceContract.Host,
                        0,
                    ),
                turnExecutor = turnExecutor,
                streamingTurnExecutor = streamingTurnExecutor,
                partnerTurnExecutor = partnerTurnExecutor,
                streamingPartnerTurnExecutor = streamingPartnerTurnExecutor,
                dreamExecutor = dreamExecutor,
                visionRuntime = visionRuntime,
                currentStateObserver = currentStateObserver,
                memoryReader = memoryReader ?: ProductMemoryReader,
                privateCompletion = privateCompletion,
                servingModelRef =
                    servingModelRef
                        ?: {
                            setup.qualifiedRuntimeEvidence.modelRef
                        },
                currentQualifiedRuntimeEvidence =
                    currentQualifiedRuntimeEvidence
                        ?: {
                            setup.qualifiedRuntimeEvidence
                        },
                currentQualifiedVisualInputEvidence =
                    currentQualifiedVisualInputEvidence
                        ?: {
                            null
                        },
                servingRuntimeReceiptRef =
                    servingRuntimeReceiptRef
                        ?: {
                            setup.qualifiedRuntimeEvidence.runtimeReceiptRef
                        },
                servingPromptCacheEntryLimit =
                    servingPromptCacheEntryLimit
                        ?: {
                            setup.promptCacheEntryLimit
                        },
                modelSwitchRealization = modelSwitchRealization,
                partnerSwitchRealization = partnerSwitchRealization,
                partnerInference = partnerInference,
                partnerConnectionLiveEffectsEnabled =
                    partnerConnectionLiveEffectsEnabled,
                conversationAttemptIndex =
                    conversationAttemptIndex,
                promptPreparation = promptPreparation,
                localFolderPicker = localFolderPicker,
                runtimeSessionClose = runtimeSessionClose,
                continuitySemanticRuntimeClose =
                    continuitySemanticRuntimeClose,
                runtimeSessionRelinquishForRestart =
                    runtimeSessionRelinquishForRestart,
                releaseAlertsProjection = releaseAlertsProjection,
                releaseAlertsControl = releaseAlertsControl,
            )

        private fun startAt(
            sourceSha: String,
            startupSetup: VexLifeProdRuntimeSession.Foundation,
            conversationAttemptIndex: DirectConversationAttemptIndex? = null,
            conversationAttemptIndexForThread:
                ((String) -> DirectConversationAttemptIndex)? =
                null,
            address: InetSocketAddress,
            frameAddress: InetSocketAddress,
            turnExecutor: TurnExecutor,
            streamingTurnExecutor: StreamingTurnExecutor?,
            partnerTurnExecutor: PartnerTurnExecutor? = null,
            streamingPartnerTurnExecutor: StreamingPartnerTurnExecutor? = null,
            dreamExecutor: VexLifeMemoryDreamServiceExecution?,
            visionRuntime: VexLifeVisionServiceRuntime?,
            currentStateObserver: (() -> VexLifeProdServiceContract.CurrentStateProjection)?,
            memoryReader: (Path) -> VexLifeMemoryContract.Context = ProductMemoryReader,
            memoryProviderSelectionAtCap:
                ((Int) -> VexLifeCurrentMemoryProviderSelection.Selection)? =
                null,
            privateCompletion: VexLifePrivateConversation.Completion? = null,
            servingModelRef: () -> String? = {
                startupSetup.qualifiedRuntimeEvidence.modelRef
            },
            currentQualifiedRuntimeEvidence: () -> HereticModelConfiguration.QualifiedRuntimeEvidence = {
                startupSetup.qualifiedRuntimeEvidence
            },
            currentQualifiedVisualInputEvidence:
                () -> VexLifeVisualInputQualification.QualifiedRuntimeEvidence? = {
                    null
                },
            servingRuntimeReceiptRef: () -> String = {
                startupSetup.qualifiedRuntimeEvidence.runtimeReceiptRef
            },
            servingPromptCacheEntryLimit: () -> Int? = {
                startupSetup.promptCacheEntryLimit
            },
            modelSwitchRealization: VexLifeModels.ModelSwitchRealization? = null,
            partnerSwitchRealization: VexLifeModels.PartnerSwitchRealization? = null,
            partnerInference: VexLifeProdPartnerInference? = null,
            partnerConnectionLiveEffectsEnabled: Boolean =
                PartnerConnectionLiveEffectsEnabledForThisRelease,
            promptPreparation: VexLifePromptPreparation? = null,
            localFolderPicker: VexLifeLocalFolderPicker =
                VexLifeLocalFolderPicker.SystemDesktop,
            runtimeSessionClose: (() -> Unit)? = null,
            continuitySemanticRuntimeClose: (() -> Unit)? = null,
            runtimeSessionRelinquishForRestart: (() -> Boolean)? = null,
            releaseAlertsProjection: (() -> VexLifeReleaseInboxFamily.DisplayState)? = null,
            releaseAlertsControl:
                ((
                    String,
                    VexLifeReleaseIdentity.Coordinate,
                ) -> VexLifeReleaseUpdates.ControlResult)? =
                null,
        ): VexLifeProdLocalService {
            require(
                SourceShaPattern.matches(
                    sourceSha,
                ),
            ) {
                "VexLife service sourceSha must be one lowercase Git identity"
            }
            require(
                startupSetup.state ==
                    "LOCAL_HERETIC_FOUNDATION_READY" &&
                    startupSetup.qualifiedRuntimeEvidence.runtimeState ==
                    HereticRuntimeState.Qualified,
            ) {
                "VexLife service requires one qualified local runtime foundation"
            }

            val productHome =
                Path.of(
                    startupSetup.productHome,
                )
            require(
                productHome.isAbsolute,
            ) {
                "VexLife service requires one absolute canonical Home"
            }

            // The historical construction snapshot seeds only the legacy direct thread's volatile
            // attempt index. Conversation retirement is authoritative lifecycle truth: once that
            // legacy thread is RETIRED_BY_PERSON it must not be reopened merely because the Product
            // service is starting. Modern Conversation selection/navigation owns which active thread
            // the Product serves; a retired historical thread is therefore not a global boot
            // prerequisite.
            val legacyConversationRetired =
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = productHome,
                    threadRef = DirectConversationIdentity.ThreadRef,
                ) !=
                    null
            if (
                legacyConversationRetired
            ) {
                conversationAttemptIndex
                    ?.invalidate()
            } else {
                val constructionStore =
                    conversationAttemptIndex
                        ?.let {
                            index ->
                            DirectConversationStore(
                                productHome = productHome,
                                attemptIndex = index,
                            )
                        }
                        ?: DirectConversationStore(
                            productHome,
                        )
                val constructionSnapshot =
                    constructionStore.current()
                conversationAttemptIndex
                    ?.let {
                        index ->
                        runCatching {
                            index.rebuild(
                                constructionSnapshot,
                            )
                        }
                            .onFailure {
                                index.invalidate()
                            }
                    }
            }

            val releaseUpdates =
                VexLifeReleaseUpdates(
                    sourceSha = sourceSha,
                    productHome = productHome,
                    installedDistribution = { VexLifeMacInstalledRelease.observe(sourceSha) },
                )
            val realizedMemoryProviderSelectionAtCap =
                memoryProviderSelectionAtCap
                    ?: {
                        memoryTokenCap ->
                        VexLifeCurrentMemoryProviderSelection.read(
                            productHome =
                                productHome,
                            memoryTokenCap =
                                memoryTokenCap,
                        )
                    }
            val realizedReleaseAlertsProjection =
                releaseAlertsProjection
                    ?: {
                        releaseUpdates.projection()
                    }
            val realizedReleaseAlertsControl =
                releaseAlertsControl
                    ?: {
                        controlRef,
                        release,
                        ->
                        releaseUpdates.control(
                            controlRef = controlRef,
                            release = release,
                        )
                    }

            val presentation =
                VexLifeWebP1RuntimeArtifacts.generate(
                    presentationSourceSha = sourceSha,
                )
            val executor =
                Executors.newCachedThreadPool()
            var frameHost: VexLifeProdFrameHost? =
                null
            var server: HttpServer? =
                null

            try {
                frameHost =
                    VexLifeProdFrameHost.startAt(
                        frameAddress,
                    )
                server =
                    HttpServer.create(
                        address,
                        0,
                    )
                val service =
                    VexLifeProdLocalService(
                        sourceSha = sourceSha,
                        startupSetup = startupSetup,
                        server = server,
                        frameHost = frameHost,
                        presentation = presentation,
                        executor = executor,
                        turnExecutor = turnExecutor,
                        streamingTurnExecutor = streamingTurnExecutor,
                        partnerTurnExecutor = partnerTurnExecutor,
                        streamingPartnerTurnExecutor = streamingPartnerTurnExecutor,
                        dreamExecutor = dreamExecutor,
                        visionRuntime = visionRuntime,
                        currentStateObserver = currentStateObserver,
                        memoryReader = memoryReader,
                        memoryProviderSelectionAtCap =
                            realizedMemoryProviderSelectionAtCap,
                        currentQualifiedRuntimeEvidence = currentQualifiedRuntimeEvidence,
                        currentQualifiedVisualInputEvidence =
                            currentQualifiedVisualInputEvidence,
                        servingModelRef = servingModelRef,
                        servingRuntimeReceiptRef = servingRuntimeReceiptRef,
                        servingPromptCacheEntryLimit = servingPromptCacheEntryLimit,
                        modelSwitchRealization = modelSwitchRealization,
                        partnerSwitchRealization = partnerSwitchRealization,
                        partnerInference = partnerInference,
                        partnerConnectionLiveEffectsEnabled =
                            partnerConnectionLiveEffectsEnabled,
                        conversationAttemptIndex =
                            conversationAttemptIndex,
                        conversationAttemptIndexForThread =
                            conversationAttemptIndexForThread,
                        promptPreparation = promptPreparation,
                        localFolderPicker = localFolderPicker,
                        runtimeSessionClose = runtimeSessionClose,
                        continuitySemanticRuntimeClose =
                            continuitySemanticRuntimeClose,
                        runtimeSessionRelinquishForRestart =
                            runtimeSessionRelinquishForRestart,
                        releaseAlertsProjection = realizedReleaseAlertsProjection,
                        releaseAlertsControl = realizedReleaseAlertsControl,
                        privateCompletionOverride = privateCompletion,
                    )

                promptPreparation
                    ?.attach(
                        executor = executor,
                        prefixProvider =
                            VexLifePromptPreparation.PrefixProvider {
                                runtime ->
                                service.currentPromptPreparationPrefix(
                                    runtime,
                                )
                            },
                    )

                server.executor =
                    executor
                server.createContext(
                    "/",
                ) {
                    exchange ->
                    service.handle(
                        exchange,
                    )
                }
                server.start()
                service.startPromptPreparation()

                return service
            } catch (
                error: Throwable,
            ) {
                server
                    ?.stop(
                        0,
                    )
                frameHost
                    ?.close()
                runCatching {
                    visionRuntime
                        ?.close()
                }
                runCatching {
                    continuitySemanticRuntimeClose
                        ?.invoke()
                }
                executor.shutdownNow()
                throw error
            }
        }
    }

    internal fun interface TurnExecutor {
        fun perform(
            setup: VexLifeProdRuntimeSession.Foundation,
            intent: DirectCompanionTurn.Intent,
        ): DirectCompanionTurn.Result
    }

    internal fun interface StreamingTurnExecutor {
        fun perform(
            setup: VexLifeProdRuntimeSession.Foundation,
            intent: DirectCompanionTurn.Intent,
            progressObserver: DirectCompanionTurn.ProgressObserver,
            cancellation: DirectCompanionCancellation,
        ): DirectCompanionTurn.Result
    }

    internal fun interface PartnerTurnExecutor {
        fun perform(
            setup: VexLifeProdRuntimeSession.Foundation,
            intent: DirectCompanionTurn.Intent,
            partnerTextTurn: DirectCompanionTurn.PartnerTextTurn,
        ): DirectCompanionTurn.Result
    }

    internal fun interface StreamingPartnerTurnExecutor {
        fun perform(
            setup: VexLifeProdRuntimeSession.Foundation,
            intent: DirectCompanionTurn.Intent,
            partnerTextTurn: DirectCompanionTurn.PartnerTextTurn,
            progressObserver: DirectCompanionTurn.ProgressObserver,
            cancellation: DirectCompanionCancellation,
        ): DirectCompanionTurn.Result
    }

    val origin: String
        get() =
            "http://" +
                VexLifeProdServiceContract.Host +
                ":" +
                server.address.port

    val port: Int
        get() =
            server.address.port

    val frameOrigin: String
        get() =
            frameHost.origin

    override fun close() {
        val activeConversationExecutionAtClose =
            conversationExecutionGate.stopAccepting()

        runCatching { promptPreparation?.close() }
        runCatching { vexLabs.close() }
        runCatching { diagnostics.close() }
        runCatching { models.close() }
        runCatching { localAsrServiceHost.closeModels() }
        runCatching { localAsrServiceHost.closeRuntime() }
        var visionCloseFailure: Throwable? =
            null
        var semanticRuntimeCloseFailure: Throwable? =
            null

        try {
            visionRuntime
                ?.close()
        } catch (
            error: Throwable,
        ) {
            visionCloseFailure =
                error
        }

        try {
            continuitySemanticRuntimeClose
                ?.invoke()
        } catch (
            error: Throwable,
        ) {
            semanticRuntimeCloseFailure =
                error
        }

        server.stop(
            0,
        )
        frameHost.close()
        val activeConversationExecutionBlocksRuntimeRelinquish =
            activeConversationExecutionAtClose !=
                null
        executor.shutdownNow()
        val runtimeReleaseRelinquished =
            !activeConversationExecutionBlocksRuntimeRelinquish &&
                runCatching {
                    runtimeSessionRelinquishForRestart
                        ?.invoke() ==
                        true
                }
                    .getOrDefault(
                        false,
                    )
        var runtimeCloseFailure: Throwable? =
            null
        if (
            !runtimeReleaseRelinquished
        ) {
            try {
                runtimeSessionClose
                    ?.invoke()
            } catch (
                error: Throwable,
            ) {
                runtimeCloseFailure =
                    error
            }
        }

        if (
            runtimeCloseFailure !=
                null
        ) {
            throw IllegalStateException(
                "VexLife-Prod runtime Session did not close with the service",
                runtimeCloseFailure,
            )
        }

        if (
            semanticRuntimeCloseFailure !=
            null
        ) {
            throw IllegalStateException(
                "VexLife-Prod Continuity semantic runtime did not close with the service",
                semanticRuntimeCloseFailure,
            )
        }

        if (
            visionCloseFailure !=
            null
        ) {
            throw IllegalStateException(
                "VexLife-Prod Vision runtime did not close with the service",
                visionCloseFailure,
            )
        }
    }

    private fun handle(
        exchange: HttpExchange,
    ) {
        try {
            if (
                !httpBoundary.requestHostAdmitted(
                    exchange,
                )
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 421,
                    code = "HOST_NOT_ADMITTED",
                    message = "VexLife local service accepts only its exact loopback Host",
                )
                return
            }

            if (
                !httpBoundary.browserEffectRequestAdmitted(
                    exchange,
                )
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 403,
                    code = "CROSS_ORIGIN_EFFECT_NOT_ADMITTED",
                    message = "cross-origin browser requests may not invoke VexLife local effects",
                )
                return
            }

            val stalePresentationDetail =
                httpBoundary.browserPresentationCurrentnessFailure(
                    exchange,
                )
            if (
                stalePresentationDetail !=
                null
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = VexLifeProdServiceContract.StalePresentationCode,
                    message = stalePresentationDetail,
                )
                return
            }

            if (
                exchange.requestURI.rawQuery !=
                null
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 400,
                    code = "QUERY_NOT_ADMITTED",
                    message = "VexLife local service routes do not accept query parameters",
                )
                return
            }

            when (
                exchange.requestURI.path
            ) {
                VexLifeProdServiceContract.PresentationIndexPath ->
                    handlePresentation(
                        exchange = exchange,
                        artifactPath = "index.html",
                        contentType = "text/html; charset=utf-8",
                    )

                VexLifeProdServiceContract.PresentationCssPath ->
                    handlePresentation(
                        exchange = exchange,
                        artifactPath = "vexweb.css",
                        contentType = "text/css; charset=utf-8",
                    )

                VexLifeProdServiceContract.PresentationJavascriptPath ->
                    handlePresentation(
                        exchange = exchange,
                        artifactPath = "vexweb.js",
                        contentType = "text/javascript; charset=utf-8",
                    )

                VexLifeProdServiceContract.PresentationManifestPath ->
                    handlePresentation(
                        exchange = exchange,
                        artifactPath = "vexweb-manifest.json",
                        contentType = "application/json; charset=utf-8",
                    )

                VexLifeProdServiceContract.SourceCurrentnessPath ->
                    handleSourceCurrentness(
                        exchange,
                    )

                VexLifeProdServiceContract.CurrentStatePath ->
                    handleCurrentState(
                        exchange,
                    )

                VexLifeProdServiceContract.ProductObservationEventsPath ->
                    handleProductObservationEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationTurnPath ->
                    conversationTurnServiceRoutes.handleConversationTurn(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationTurnEventsPath ->
                    conversationTurnServiceRoutes.handleConversationTurnEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationPath ->
                    conversationReadServiceRoutes.handleConversation(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationEventsPath ->
                    conversationServiceRoutes.handleConversationEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationWindowPath ->
                    conversationReadServiceRoutes.handleConversationWindow(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationNavigationPath ->
                    conversationServiceRoutes.handleNavigation(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationNavigationEventsPath ->
                    conversationServiceRoutes.handleNavigationEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationNavigationControlPath ->
                    conversationServiceRoutes.handleNavigationControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationTitleControlPath ->
                    conversationServiceRoutes.handleTitleControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationRetirementControlPath ->
                    conversationServiceRoutes.handleRetirementControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationHistoricalReachControlPath ->
                    conversationServiceRoutes.handleHistoricalReachControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationResourceMetadataPath ->
                    conversationReadServiceRoutes.handleResourceMetadata(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationResourceContentPath ->
                    conversationReadServiceRoutes.handleResourceContent(
                        exchange,
                    )

                VexLifeProdServiceContract.ContextPath ->
                    conversationReadServiceRoutes.handleContext(
                        exchange,
                    )

                VexLifeProdServiceContract.ContextProfilesPath ->
                    contextProfileServiceRoutes.handleContextProfiles(
                        exchange,
                    )

                VexLifeProdServiceContract.ContextProfilesControlPath ->
                    contextProfileServiceRoutes.handleContextProfileControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ContextProfileHomeRevealPath ->
                    contextProfileServiceRoutes.handleContextProfileHomeReveal(
                        exchange,
                    )

                VexLifeProdServiceContract.ContextProfileExportPath ->
                    contextProfileServiceRoutes.handleContextProfileExport(
                        exchange,
                    )

                VexLifeProdServiceContract.VexLabsPath -> {
                    httpBoundary.requireMethod(
                        exchange,
                        "GET",
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            vexLabs.projection(),
                    )
                }

                VexLifeProdServiceContract.VexLabsControlPath -> {
                    httpBoundary.requireMethod(
                        exchange,
                        "POST",
                    )
                    httpBoundary.requireJson(
                        exchange,
                    )
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            vexLabs.control(
                                httpBoundary.decodeRequest(
                                    exchange,
                                ),
                            ),
                    )
                }

                VexLifeProdServiceContract.VexLabsSendPath -> {
                    httpBoundary.requireMethod(
                        exchange,
                        "POST",
                    )
                    httpBoundary.requireJson(
                        exchange,
                    )
                    try {
                        httpBoundary.respondJson(
                            exchange = exchange,
                            status = 200,
                            value =
                                vexLabs.send(
                                    httpBoundary.decodeRequest(
                                        exchange,
                                    ),
                                ),
                        )
                    } catch (
                        unavailable: DirectCompanionConnection.ConnectionException,
                    ) {
                        httpBoundary.respondError(
                            exchange,
                            503,
                            "VEX_LABS_MODEL_UNAVAILABLE",
                            "The Lab could not reach the current native Vex runtime. Your real Conversation and Memory were not changed.",
                        )
                    }
                }

                VexLifeProdServiceContract.MemoryPath ->
                    memoryServiceRoutes.handleMemory(
                        exchange,
                    )

                VexLifeProdServiceContract.ReleaseAlertsPath ->
                    releaseAlertsServiceRoutes.handleReleaseAlerts(
                        exchange,
                    )

                VexLifeProdServiceContract.ReleaseAlertsControlPath ->
                    releaseAlertsServiceRoutes.handleReleaseAlertsControl(
                        exchange,
                    )

                VexLifeProdServiceContract.CompanionSafetyNoticePath ->
                    companionSafetyServiceRoutes.handleObserve(
                        exchange,
                    )

                VexLifeProdServiceContract.FoundationalFieldPath ->
                    foundationalFieldServiceRoutes.handleFoundationalField(
                        exchange,
                    )

                VexLifeProdServiceContract.SettingsPath -> {
                    languageServiceRoutes.handleSettings(exchange)
                    if (
                        exchange.requestMethod ==
                            "POST"
                    ) {
                        // Local ASR projects reply-language meaning owned by Person Settings.
                        // Republish that dependent projection after the admitted Settings mutation;
                        // StateFlow equality suppresses screen-only changes that do not alter it.
                        localAsrServiceHost.publishProjection()
                    }
                }

                VexLifeProdServiceContract.LocalAsrPath ->
                    localAsrServiceRoutes.handleLocalAsr(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrEventsPath ->
                    localAsrServiceRoutes.handleLocalAsrEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrSpokenLanguagePath ->
                    localAsrServiceRoutes.handleSpokenLanguage(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrComposerOutputPath ->
                    localAsrServiceRoutes.handleComposerOutput(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrModelControlPath ->
                    localAsrServiceRoutes.handleModelControl(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrPreparePath ->
                    localAsrServiceRoutes.handlePrepare(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalAsrTranscribePath ->
                    localAsrServiceRoutes.handleTranscribe(
                        exchange,
                    )

                VexLifeProdServiceContract.DiagnosticsPath ->
                    diagnosticsServiceRoutes.handleDiagnostics(
                        exchange,
                    )

                VexLifeProdServiceContract.DiagnosticsControlPath ->
                    diagnosticsServiceRoutes.handleDiagnosticsControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ModelsEventsPath ->
                    handleModelsEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.ModelsPath -> {
                    httpBoundary.requireMethod(exchange, "GET")
                    httpBoundary.respondJson(exchange = exchange, status = 200, value = models.projection())
                }

                VexLifeProdServiceContract.ModelsSourcesPath -> {
                    httpBoundary.requireMethod(exchange, "GET")
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            sourceAwareModelsProjection(),
                    )
                }

                VexLifeProdServiceContract.ModelsSourcesControlPath -> {
                    httpBoundary.requireMethod(exchange, "POST")
                    httpBoundary.requireJson(exchange)
                    val request = httpBoundary.decodeRequest<ModelControlRequest>(exchange)
                    require(
                        request.promptCacheEntries ==
                            null,
                    ) {
                        "source-aware Models control does not own Local runtime configuration"
                    }
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            sourceAwareModelControl(
                                controlRef = request.controlRef,
                                handle = request.handle,
                            ),
                    )
                }

                VexLifeProdServiceContract.PartnerConnectionsPath ->
                    partnerConnectionServiceRoutes.handleAvailability(
                        exchange,
                    )

                VexLifeProdServiceContract.PartnerConnectionsControlPath ->
                    partnerConnectionServiceRoutes.handleControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ModelsControlPath -> {
                    httpBoundary.requireMethod(exchange, "POST")
                    httpBoundary.requireJson(exchange)
                    val request = httpBoundary.decodeRequest<ModelControlRequest>(exchange)
                    httpBoundary.respondJson(
                        exchange = exchange,
                        status = 200,
                        value =
                            models.control(
                                controlRef = request.controlRef,
                                handle = request.handle,
                                promptCacheEntries = request.promptCacheEntries,
                            ),
                    )
                }

                VexLifeProdServiceContract.ModelsImportCheckPath -> {
                    httpBoundary.requireMethod(exchange, "POST")
                    httpBoundary.requireJson(exchange)
                    val request = httpBoundary.decodeRequest<ModelImportCheckRequest>(exchange)
                    httpBoundary.respondJson(exchange = exchange, status = 200, value = models.checkImport(request.sourceUrl))
                }

                VexLifeProdServiceContract.ModelsImportAddPath -> {
                    httpBoundary.requireMethod(exchange, "POST")
                    httpBoundary.requireJson(exchange)
                    val request = httpBoundary.decodeRequest<ModelImportAddRequest>(exchange)
                    httpBoundary.respondJson(exchange = exchange, status = 200, value = models.addCheckedImport(request.importRef))
                }

                VexLifeProdServiceContract.DiagnosticsExportPath ->
                    diagnosticsServiceRoutes.handleDiagnosticsExport(
                        exchange,
                    )

                VexLifeProdServiceContract.ChronologyPath ->
                    diagnosticsServiceRoutes.handlePresentationFact(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceStringsPath ->
                    stringsServiceRoutes.handleWorkspaceStrings(
                        exchange,
                    )

                VexLifeProdServiceContract.ReleaseAlertsStringsPath ->
                    stringsServiceRoutes.handleReleaseAlertsStrings(
                        exchange,
                    )

                VexLifeProdServiceContract.PrivatePath -> privateServiceRoutes.handlePrivate(exchange)

                VexLifeProdServiceContract.PrivateEventsPath ->
                    privateServiceRoutes.handlePrivateEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.PrivateControlPath -> privateServiceRoutes.handlePrivateControl(exchange)

                VexLifeProdServiceContract.PrivateSendPath -> privateServiceRoutes.handlePrivateSend(exchange)

                VexLifeProdServiceContract.PrivateNoteProposePath -> privateServiceRoutes.handlePrivateNotePropose(exchange)

                VexLifeProdServiceContract.PrivateNoteKeepPath -> privateServiceRoutes.handlePrivateNoteKeep(exchange)

                VexLifeProdServiceContract.PrivateNoteDeclinePath -> privateServiceRoutes.handlePrivateNoteDecline(exchange)

                VexLifeProdServiceContract.MemoryDreamPath ->
                    memoryDreamServiceRoutes.handleMemoryDream(
                        exchange,
                    )

                VexLifeProdServiceContract.VisionPath ->
                    visionServiceRoutes.handleVision(
                        exchange,
                    )

                VexLifeProdServiceContract.VisionScopePath ->
                    visionServiceRoutes.handleVisionScope(
                        exchange,
                    )

                VexLifeProdServiceContract.VisionControlPath -> visionServiceRoutes.handleVisionControl(exchange)

                VexLifeProdServiceContract.VisionScopeEngagePath ->
                    visionServiceRoutes.handleVisionScopeEngage(
                        exchange,
                    )

                VexLifeProdServiceContract.VisionScopeStopPath ->
                    visionServiceRoutes.handleVisionScopeStop(
                        exchange,
                    )

                VexLifeProdServiceContract.VisionLookNowPath ->
                    visionServiceRoutes.handleVisionLookNow(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationCancelPath ->
                    conversationTurnServiceRoutes.handleConversationCancel(
                        exchange,
                    )

                VexLifeProdServiceContract.AttachmentDraftPath ->
                    attachmentDraftServiceRoutes.handleAttachmentDraft(
                        exchange,
                    )

                VexLifeProdServiceContract.AttachmentDraftEventsPath ->
                    attachmentDraftServiceRoutes.handleAttachmentDraftEvents(
                        exchange,
                    )

                VexLifeProdServiceContract.AttachmentStagePath ->
                    attachmentDraftServiceRoutes.handleAttachmentStage(
                        exchange,
                    )

                VexLifeProdServiceContract.AttachmentControlPath ->
                    attachmentDraftServiceRoutes.handleAttachmentControl(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalSourcesPath ->
                    localSourcesServiceRoutes.handleLocalSources(
                        exchange,
                    )

                VexLifeProdServiceContract.LocalSourcesControlPath ->
                    localSourcesServiceRoutes.handleLocalSourcesControl(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceEffectsPath ->
                    workspaceEffectsServiceRoutes.handleWorkspaceEffects(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceEffectsControlPath ->
                    workspaceEffectsServiceRoutes.handleWorkspaceEffectsControl(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceChecksPath ->
                    workspaceChecksServiceRoutes.handleWorkspaceChecks(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceChecksControlPath ->
                    workspaceChecksServiceRoutes.handleWorkspaceChecksControl(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceRunsPath ->
                    workspaceRunsServiceRoutes.handleWorkspaceRuns(
                        exchange,
                    )

                VexLifeProdServiceContract.WorkspaceRunsControlPath ->
                    workspaceRunsServiceRoutes.handleWorkspaceRunsControl(
                        exchange,
                    )

                VexLifeProdServiceContract.ConversationSendPath ->
                    conversationTurnServiceRoutes.handleSend(
                        exchange,
                    )

                else ->
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 404,
                        code = "ROUTE_NOT_FOUND",
                        message = "VexLife local service route not found",
                    )
            }
        } catch (
            error: DirectCompanionTurn.TurnException,
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 409,
                value =
                    VexLifeProdServiceContract.ErrorResponse(
                        schemaVersion = VexLifeProdServiceContract.ErrorSchema,
                        code = error.failureCode,
                        message = "direct Companion turn failed",
                        retrySameSendAttemptAllowed = error.retrySameSendAttemptAllowed,
                        exactNextSafeRoute = error.exactNextSafeRoute,
                    ),
            )
        } catch (
            error: VexLifeProdHttpBoundary.RequestJsonInvalid,
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 400,
                code = "REQUEST_JSON_INVALID",
                message = "request JSON does not match the current service contract",
            )
        } catch (
            error: SerializationException,
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 500,
                code = "PRODUCT_CONTRACT_SERIALIZATION_FAILED",
                message = "VexLife could not read or project one Product contract",
            )
        } catch (
            error: IllegalArgumentException,
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 400,
                code = "REQUEST_NOT_ADMITTED",
                message = error.message
                    ?: "request is not admitted",
            )
        } catch (
            _: Throwable,
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 500,
                code = "SERVICE_FAILURE",
                message = "VexLife local service failed without a completed product result",
            )
        } finally {
            exchange.close()
        }
    }

    private fun handleSourceCurrentness(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )

        // Service readiness/currentness must depend only on canonical Conversation ownership,
        // never on optional historical resource projection. A malformed or unavailable resource
        // sidecar is presentation history truth and must not keep a healthy source-bound service
        // from becoming current.
        val currentConversationHeadSha256 =
            selectedConversationAddressOrNull()
                ?.let {
                    address ->
                    DirectConversationStore(
                        productHome =
                            Path.of(
                                startupSetup.productHome,
                            ),
                        threadRef =
                            address.threadRef,
                        channelRef =
                            address.channelRef,
                    )
                        .currentHeadCoordinate()
                        ?.conversationHeadSha256
                }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.SourceCurrentness(
                    schemaVersion = VexLifeProdServiceContract.SourceCurrentnessSchema,
                    serviceRef = VexLifeProdServiceContract.ServiceRef,
                    productRef = VexLifeProdServiceContract.ProductRef,
                    serviceState = "SOURCE_BOUND_LISTENING",
                    sourceSha = sourceSha,
                    processPid = ProcessHandle.current().pid(),
                    frameHostOrigin = frameOrigin,
                    runtimeCurrentness = "NOT_REOBSERVED_BY_SERVICE",
                    // Wire name retained for v3 compatibility; after an in-process model switch
                    // this is the runtime receipt bound to the service's current Session.
                    startupQualifiedRuntimeReceiptRef =
                        servingRuntimeReceiptRef(),
                    currentConversationHeadSha256 =
                        currentConversationHeadSha256,
                    effectsPerformed = false,
                ),
        )
    }

    private fun handleCurrentState(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                requireNotNull(
                    currentStateObserver,
                ) {
                    "current-state observer is not configured"
                }
                    .invoke(),
        )
    }

    private fun handlePresentation(
        exchange: HttpExchange,
        artifactPath: String,
        contentType: String,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )

        val bytes =
            presentation
                .content(
                    artifactPath,
                )
                .toByteArray(
                    StandardCharsets.UTF_8,
                )

        exchange.responseHeaders.set(
            "content-type",
            contentType,
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.sendResponseHeaders(
            200,
            bytes.size
                .toLong(),
        )
        exchange.responseBody.write(
            bytes,
        )
    }

    private fun conversationTurnState():
        VexLifeConversationTurnFamily.State =
        conversationServiceHost.turnHost.state()

    private fun followUpReadinessProjection(
        active: Boolean,
    ): VexLifeProdServiceContract.FollowUpReadinessProjection {
        if (
            models.partnerServing() !=
            null
        ) {
            return VexLifeProdServiceContract.FollowUpReadinessProjection(
                state =
                    VexLifeProdServiceContract.FollowUpReadinessUnavailable,
                lastCompletedProviderMeasurement =
                    null,
            )
        }

        val productHome =
            Path.of(
                startupSetup.productHome,
            )
        val promptCacheEntryLimit =
            servingPromptCacheEntryLimit()
        val currentRuntimeReceiptRef =
            servingRuntimeReceiptRef()
        val selectedAddress =
            selectedConversationAddressOrNull()
                ?: return VexLifeProdServiceContract.FollowUpReadinessProjection(
                    state =
                        VexLifeProdServiceContract.FollowUpReadinessUnavailable,
                    lastCompletedProviderMeasurement =
                        null,
                )
        val latestCompletedResponse =
            DirectConversationStore(
                productHome = productHome,
                threadRef = selectedAddress.threadRef,
                channelRef = selectedAddress.channelRef,
            )
                .latestCompletedTurn()
                ?.responseEvent
        val lastCompletedEvidence =
            latestCompletedResponse
                ?.turnRef
                ?.let {
                    turnRef ->
                    DirectTurnContextStore(
                        productHome = productHome,
                        threadRef = selectedAddress.threadRef,
                    )
                        .read(
                            turnRef,
                        )
                }
                ?.takeIf {
                    it.runtimeObservation.runtimeReceiptRef ==
                        currentRuntimeReceiptRef
                }
        val measurement =
            lastCompletedEvidence
                ?.providerMeasurement
                ?.let {
                    observed ->
                    VexLifeProdServiceContract.ProviderMeasurementProjection(
                        stop = observed.stop,
                        finishReason = observed.finishReason,
                        promptTokens = observed.promptTokens,
                        cachedPromptTokens = observed.cachedPromptTokens,
                        prefillTokens = observed.prefillTokens,
                        completionTokens = observed.completionTokens,
                        firstTokenMillis = observed.firstTokenMillis,
                        firstAnswerMillis = observed.firstAnswerMillis,
                        totalMillis = observed.totalMillis,
                    )
                }
        val successorResetPending =
            latestCompletedResponse
                ?.let {
                    response ->
                    VexLifeWorkingContinuityOwner(
                        productHome,
                    )
                        .readCurrent(
                            lineageRef = response.companionLineageRef,
                            threadRef = response.threadRef,
                        )
                        ?.commitReceipt
                        ?.successorContextRequired
                } ==
            true
        val exactPreparationPending =
            promptPreparation
                ?.let {
                    preparation ->
                    runCatching {
                        preparation.exactCurrentPreparationPending(
                            currentQualifiedRuntimeEvidence(),
                        )
                    }
                        .getOrDefault(
                            false,
                        )
                } ==
                true
        val state =
            when {
                promptCacheEntryLimit == null ->
                    VexLifeProdServiceContract.FollowUpReadinessUnavailable

                promptCacheEntryLimit < 2 ->
                    VexLifeProdServiceContract.FollowUpReadinessLowerMemory

                active ||
                    exactPreparationPending ->
                    VexLifeProdServiceContract.FollowUpReadinessPreparing

                successorResetPending ->
                    VexLifeProdServiceContract.FollowUpReadinessSuccessorReset

                measurement != null ->
                    VexLifeProdServiceContract.FollowUpReadinessFasterEnabled

                else ->
                    VexLifeProdServiceContract.FollowUpReadinessNotYetPrepared
            }
        return VexLifeProdServiceContract.FollowUpReadinessProjection(
            state = state,
            lastCompletedProviderMeasurement = measurement,
        )
    }

    private fun selectedConversationAddressOrNull():
        VexLifeConversationSelection.Address? =
        conversationServiceHost.selectedAddressOrNull()

    private fun productFoundationIdentity(): VexLifeContextProfile.ProductFoundationIdentity {
        val reading =
            VexLifeFoundationalField.readCurrent()
        val current =
            reading as? VexLifeFoundationalField.Reading.Current
        return VexLifeContextProfile.ProductFoundationIdentity(
            version = current?.body?.version,
            bodySha256 = current?.bodySha256,
        )
    }

    /**
     * Re-form the exact current stable provider prefix for one qualified local runtime Session.
     *
     * The prefix is always read from current Foundation / Context Profile / Memory / representation
     * owners. Prompt preparation may cache those exact bytes, but it never becomes their authority.
     */
    private fun currentPromptPreparationPrefix(
        runtime: HereticModelConfiguration.QualifiedRuntimeEvidence,
    ): DirectPromptContext.ProviderPreparationPrefix {
        val productHome =
            Path.of(
                startupSetup.productHome,
            )
        val entry =
            HereticModelOfferings.requireEntry(
                productHome,
                runtime.modelRef,
            )
        val companionProfile =
            entry.companionProfile
        val capabilityRequestsAdmitted =
            HereticCompanionRepresentation.vexReachActive(
                profile =
                    companionProfile,
                qualification =
                    runtime.qualification,
            )
        val providerNativeTools =
            HereticCompanionRepresentation.providerNativeToolsActive(
                profile =
                    companionProfile,
                qualification =
                    runtime.qualification,
            )
        val selectedAddress =
            selectedConversationAddressOrNull()
        return DirectPromptContext.projectProviderPreparationPrefix(
            foundationalField =
                VexLifeFoundationalField.readCurrent(),
            contextProfile =
                contextProfiles.readActive(
                    productFoundationIdentity(),
                ),
            conversationMemoryProviderSelection =
                selectedAddress
                    ?.let {
                        address ->
                        VexLifeConversationMemoryProviderSelection.read(
                            productHome = productHome,
                            receivingThreadRef = address.threadRef,
                            memoryTokenCap =
                                VexLifeMemoryContract.MaximumMemoryTokens,
                        )
                    },
            capabilityRequestsAdmitted =
                capabilityRequestsAdmitted,
            providerNativeTools =
                providerNativeTools,
        )
    }

    /** Best-effort preparation never controls Product availability. */
    private fun startPromptPreparation() {
        promptPreparation
            ?.startCurrent(
                currentQualifiedRuntimeEvidence(),
            )
    }

    @kotlinx.serialization.Serializable
    private data class ModelControlRequest(
        val controlRef: String,
        val handle: String,
        val promptCacheEntries: Int? = null,
    )

    @kotlinx.serialization.Serializable
    private data class ModelImportCheckRequest(val sourceUrl: String)

    @kotlinx.serialization.Serializable
    private data class ModelImportAddRequest(val importRef: String)

    /**
     * What every ordinary prompt tells Vex about the person: the reply language from their Home
     * settings, and the recent private conversations Vex does not remember.
     */
    private fun personContext(): DirectPromptContext.PersonContext {
        val language =
            VexLifePersonSettings.canonicalReplyLanguage(
                runCatching {
                    personSettings.read().replyLanguage
                }
                    .getOrDefault(
                        VexLifePersonSettings.DefaultLanguage,
                    ),
            )
        val recentCutoff = java.time.Instant.now().minus(java.time.Duration.ofDays(PrivateGapRecentDays))
        val gaps =
            runCatching { privateConversation.intervals() }
                .getOrDefault(emptyList())
                .filter { java.time.Instant.parse(it.endedAt).isAfter(recentCutoff) }
                .takeLast(DirectPromptContext.MaximumPrivateGaps)
                .map { DirectPromptContext.PrivateGap(it.startedAt, it.endedAt, it.exchangeCount, it.keptNotes) }
        return DirectPromptContext.PersonContext(
            replyLanguage = language,
            replyLanguageName = VexLifePersonSettings.replyLanguageName(language),
            privateConversations = gaps,
        )
    }

    private fun attachmentDraftMutableNow(): Boolean =
        conversationTurnState() ==
            VexLifeConversationTurnFamily.Ready &&
            !attachmentDraft.sendLeased() &&
            privateConversation.state() !is
                VexLifePrivateModeFamily.Private


    private val attachmentDraftServiceRoutes =
        VexLifeAttachmentDraftServiceRoutes(
            httpBoundary = httpBoundary,
            attachmentDraft = attachmentDraft,
            localArtifactStore = localArtifactStore,
            draftMutableNow = ::attachmentDraftMutableNow,
            currentVisualInputEvidence = ::currentVisualInputEvidenceOrNull,
        )

    private fun currentVisualInputEvidenceOrNull(): VexLifeVisualInputQualification.QualifiedRuntimeEvidence? =
        runCatching {
            currentQualifiedVisualInputEvidence()
                ?.let(
                    VexLifeVisualInputQualification::validate,
                )
        }
            .getOrNull()


}

// [VXG RealForever]
