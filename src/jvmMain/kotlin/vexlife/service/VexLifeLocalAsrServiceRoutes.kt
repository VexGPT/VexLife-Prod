package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import java.time.Duration
import kotlinx.coroutines.runBlocking
import vexlife.localasr.VexLifeLocalAsrComposerOutput
import vexlife.localasr.VexLifeLocalAsrModelsFamily
import vexlife.localasr.VexLifeLocalAsrSelection
import vexlife.localasr.VexLifeLocalAsrSpokenLanguage
import vexlife.logging.VexLogger
import vexlife.person.VexLifePersonSettings

/**
 * Local HTTP-to-ASR relationship adapter.
 *
 * The adapter owns no microphone, Voice Input, model-selection, spoken-language, Composer-output,
 * provider/runtime or transcript truth. It admits the stable service contract, composes the existing
 * Local ASR owners for one observation/effect, and projects their current truth back to VexWeb.
 */
internal class VexLifeLocalAsrServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val host: VexLifeLocalAsrServiceHost,
    private val sourceSha: String,
    private val replyLanguage: () -> String,
) {
    companion object {
        // ~2.5 minutes of 48 kHz mono 16-bit PCM WAV; raw audio remains request-scoped in memory.
        private const val MaxRequestBytes =
            16 * 1024 * 1024
    }

    private fun projection(): VexLifeProdServiceContract.LocalAsrProjection {
        val selected =
            host.selectionStore.read()
        val selectedOption =
            VexLifeLocalAsrSelection.option(
                selected,
            )
        val spokenLanguage =
            host.spokenLanguageStore.read()
        val composerOutput =
            host.composerOutputStore.read()
        val currentReplyLanguage =
            replyLanguage()
        val resolvedSpokenLanguage =
            VexLifeLocalAsrSpokenLanguage.resolvedLanguageCode(
                value = spokenLanguage,
                replyLanguage = currentReplyLanguage,
            )

        fun supports(
            mode: String,
            languageCode: String?,
        ): Boolean =
            when (mode) {
                VexLifeLocalAsrSpokenLanguage.FollowReplyLanguage ->
                    VexLifePersonSettings.spokenLanguageCodeForReply(
                        currentReplyLanguage,
                    ) in
                        selectedOption.languageCodes

                VexLifeLocalAsrSpokenLanguage.AutoDetect ->
                    selectedOption.languageCodes.size >
                        1

                VexLifeLocalAsrSpokenLanguage.Fixed ->
                    languageCode in
                        selectedOption.languageCodes

                else ->
                    false
            }

        val spokenLanguageChoices =
            buildList {
                add(
                    VexLifeProdServiceContract.LocalAsrSpokenLanguageChoice(
                        mode =
                            VexLifeLocalAsrSpokenLanguage.FollowReplyLanguage,
                        languageCode =
                            null,
                        labelKey =
                            "workspace.label.local-asr-spoken-language-follow",
                        languageLabel =
                            VexLifePersonSettings.replyLanguageName(
                                currentReplyLanguage,
                            ),
                        selected =
                            spokenLanguage.mode ==
                            VexLifeLocalAsrSpokenLanguage.FollowReplyLanguage,
                        supportedBySelectedModel =
                            supports(
                                VexLifeLocalAsrSpokenLanguage.FollowReplyLanguage,
                                null,
                            ),
                    ),
                )
                add(
                    VexLifeProdServiceContract.LocalAsrSpokenLanguageChoice(
                        mode =
                            VexLifeLocalAsrSpokenLanguage.AutoDetect,
                        languageCode =
                            null,
                        labelKey =
                            "workspace.label.local-asr-spoken-language-auto",
                        languageLabel =
                            null,
                        selected =
                            spokenLanguage.mode ==
                            VexLifeLocalAsrSpokenLanguage.AutoDetect,
                        supportedBySelectedModel =
                            supports(
                                VexLifeLocalAsrSpokenLanguage.AutoDetect,
                                null,
                            ),
                    ),
                )
                VexLifePersonSettings.Languages.forEach {
                    language ->
                    add(
                        VexLifeProdServiceContract.LocalAsrSpokenLanguageChoice(
                            mode =
                                VexLifeLocalAsrSpokenLanguage.Fixed,
                            languageCode =
                                language.first,
                            labelKey =
                                null,
                            languageLabel =
                                language.second,
                            selected =
                                spokenLanguage.mode ==
                                    VexLifeLocalAsrSpokenLanguage.Fixed &&
                                    spokenLanguage.languageCode ==
                                    language.first,
                            supportedBySelectedModel =
                                supports(
                                    VexLifeLocalAsrSpokenLanguage.Fixed,
                                    language.first,
                                ),
                        ),
                    )
                }
            }

        return VexLifeProdServiceContract.LocalAsrProjection(
            schemaVersion =
                VexLifeProdServiceContract.LocalAsrProjectionSchema,
            selectedProviderRef = selected.providerRef,
            selectedModelRef = selected.modelRef,
            spokenLanguageMode =
                spokenLanguage.mode,
            spokenLanguageCode =
                spokenLanguage.languageCode,
            resolvedSpokenLanguageCode =
                resolvedSpokenLanguage,
            spokenLanguageChoices =
                spokenLanguageChoices,
            composerOutputMode =
                composerOutput.mode,
            composerOutputChoices =
                VexLifeLocalAsrComposerOutput.Modes.map {
                    mode ->
                    VexLifeProdServiceContract.LocalAsrComposerOutputChoice(
                        mode =
                            mode,
                        labelKey =
                            VexLifeLocalAsrComposerOutput.labelKey(
                                mode,
                            ),
                        selected =
                            composerOutput.mode ==
                                mode,
                        supportedBySelectedModel =
                            VexLifeLocalAsrComposerOutput.supportedBy(
                                modelRef =
                                    selected.modelRef,
                                mode =
                                    mode,
                            ),
                    )
                },
            freeStorageBytes =
                host.models.freeStorageBytes(),
            options =
                VexLifeLocalAsrSelection.Options.map {
                    option ->
                    val modelStatus =
                        host.models.status(
                            option.modelRef,
                        )
                    val optionSelection =
                        VexLifeLocalAsrSelection.Value(
                            schemaVersion =
                                VexLifeLocalAsrSelection.Schema,
                            providerRef =
                                option.providerRef,
                            modelRef =
                                option.modelRef,
                        )
                    val current =
                        host.provider(
                            optionSelection,
                        )
                            .current()
                    VexLifeProdServiceContract.LocalAsrOption(
                        providerRef = option.providerRef,
                        modelRef = option.modelRef,
                        providerLabel = option.providerLabel,
                        modelLabel = option.modelLabel,
                        languageCodes = option.languageCodes,
                        modelBytes = option.modelBytes,
                        standing = option.standing,
                        selected =
                            option.providerRef ==
                                selected.providerRef &&
                                option.modelRef ==
                                selected.modelRef,
                        artifactState =
                            modelStatus.artifactState,
                        presentBytes =
                            modelStatus.presentBytes,
                        downloadedBytes =
                            modelStatus.downloadedBytes,
                        controls =
                            modelStatus.controls
                                .filter {
                                    controlRef ->
                                    controlRef !=
                                        VexLifeLocalAsrModelsFamily.ControlUse ||
                                        VexLifeLocalAsrComposerOutput.supportedBy(
                                            modelRef =
                                                option.modelRef,
                                            mode =
                                                composerOutput.mode,
                                        )
                                }
                                .map {
                                    controlRef ->
                                    VexLifeProdServiceContract.LocalAsrModelControl(
                                        controlRef =
                                            controlRef,
                                        labelKey =
                                            VexLifeLocalAsrModelsFamily.labelKey(
                                                controlRef,
                                            ),
                                    )
                                },
                        currentState =
                            current.state,
                        currentDetailRef =
                            current.detailRef,
                    )
                },
        )
    }

    fun handleLocalAsrEvents(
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
                host.observationRevision.collect {
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            projection(),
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
            // A disconnected browser ends only this presentation subscription. Local ASR truth
            // remains with its existing owners and the next subscriber receives current projection.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    fun handleLocalAsr(
        exchange: HttpExchange,
    ) {
        when (exchange.requestMethod) {
            "GET" ->
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value = projection(),
                )

            "POST" -> {
                httpBoundary.requireJson(
                    exchange,
                )
                val update =
                    httpBoundary.decodeRequest<VexLifeProdServiceContract.LocalAsrSelectionUpdate>(
                        exchange,
                    )
                val value =
                    VexLifeLocalAsrSelection.Value(
                        schemaVersion =
                            VexLifeLocalAsrSelection.Schema,
                        providerRef =
                            update.providerRef,
                        modelRef =
                            update.modelRef,
                    )
                require(
                    VexLifeLocalAsrComposerOutput.supportedBy(
                        modelRef =
                            value.modelRef,
                        mode =
                            host.composerOutputStore.read().mode,
                    ),
                ) {
                    "selected speech model does not support the current Composer output"
                }
                val currentSelection =
                    host.selectionStore.read()
                if (currentSelection != value) {
                    require(
                        value.providerRef ==
                            VexLifeLocalAsrSelection.WhisperCppProviderRef,
                    ) {
                        "local ASR provider is not offered"
                    }
                    host.models.control(
                        controlRef =
                            VexLifeLocalAsrModelsFamily.ControlUse,
                        modelRef =
                            value.modelRef,
                    )
                }
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value = projection(),
                )
            }

            else ->
                httpBoundary.respondError(
                    exchange,
                    405,
                    "METHOD_NOT_ALLOWED",
                    "local ASR accepts GET or POST",
                )
        }
    }

    fun handleModelControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.LocalAsrModelControlRequest>(
                exchange,
            )
        if (
            request.controlRef ==
                VexLifeLocalAsrModelsFamily.ControlUse
        ) {
            require(
                VexLifeLocalAsrComposerOutput.supportedBy(
                    modelRef =
                        request.modelRef,
                    mode =
                        host.composerOutputStore.read().mode,
                ),
            ) {
                "selected speech model does not support the current Composer output"
            }
        }
        host.models.control(
            controlRef =
                request.controlRef,
            modelRef =
                request.modelRef,
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = projection(),
        )
    }

    fun handleSpokenLanguage(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )
        val update =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.LocalAsrSpokenLanguageUpdate>(
                exchange,
            )
        val value =
            VexLifeLocalAsrSpokenLanguage.Value(
                schemaVersion =
                    VexLifeLocalAsrSpokenLanguage.Schema,
                mode =
                    update.mode,
                languageCode =
                    update.languageCode,
            )

        val selectedOption =
            VexLifeLocalAsrSelection.option(
                host.selectionStore.read(),
            )
        val currentReplyLanguage =
            replyLanguage()
        val resolved =
            VexLifeLocalAsrSpokenLanguage.resolvedLanguageCode(
                value = value,
                replyLanguage = currentReplyLanguage,
            )
        require(
            (
                resolved ==
                    "auto" &&
                    selectedOption.languageCodes.size >
                    1
            ) ||
                resolved in
                    selectedOption.languageCodes,
        ) {
            "selected local ASR model does not support the chosen spoken language"
        }

        host.spokenLanguageStore.write(
            value,
        )
        host.publishObservation()
        VexLogger.record(
            VexLogger.Fact.LocalAsrSpokenLanguageSaved,
            refs =
                mapOf(
                    "mode" to value.mode,
                    "languageCode" to (value.languageCode ?: ""),
                ),
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = projection(),
        )
    }

    fun handleComposerOutput(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )
        val update =
            httpBoundary.jsonCodec.decodeFromString<VexLifeProdServiceContract.LocalAsrComposerOutputUpdate>(
                httpBoundary.requestText(
                    exchange,
                ),
            )
        val value =
            VexLifeLocalAsrComposerOutput.Value(
                schemaVersion =
                    VexLifeLocalAsrComposerOutput.Schema,
                mode =
                    update.mode,
            )
        val selected =
            host.selectionStore.read()
        require(
            VexLifeLocalAsrComposerOutput.supportedBy(
                modelRef =
                    selected.modelRef,
                mode =
                    value.mode,
            ),
        ) {
            "selected speech model does not support the chosen Composer output"
        }
        host.composerOutputStore.write(
            value,
        )
        host.publishObservation()
        VexLogger.record(
            VexLogger.Fact.LocalAsrComposerOutputSaved,
            refs =
                mapOf(
                    "mode" to value.mode,
                ),
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = projection(),
        )
    }

    fun handlePrepare(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )

        val selected =
            host.selectionStore.read()
        val option =
            VexLifeLocalAsrSelection.option(
                selected,
            )
        val language =
            VexLifeLocalAsrSpokenLanguage.resolvedLanguageCode(
                value =
                    host.spokenLanguageStore.read(),
                replyLanguage =
                    replyLanguage(),
            )
        require(
            (
                language ==
                    "auto" &&
                    option.languageCodes.size >
                    1
            ) ||
                language in
                    option.languageCodes,
        ) {
            "selected local ASR model does not support the current microphone language"
        }

        val provider =
            host.provider(
                selected,
            )
        val current =
            provider.current()
        if (
            current.providerRef !=
                selected.providerRef ||
            current.modelRef !=
                selected.modelRef ||
            !current.ready
        ) {
            httpBoundary.respondError(
                exchange,
                409,
                "LOCAL_ASR_NOT_CURRENT",
                "the selected local speech recognizer is not current on this VexLife service",
            )
            return
        }

        try {
            provider.prepare()
        } catch (_: Throwable) {
            httpBoundary.respondError(
                exchange,
                503,
                "LOCAL_ASR_PREPARE_FAILED",
                "local speech recognition did not become ready",
            )
            return
        }

        exchange.sendResponseHeaders(
            204,
            -1,
        )
    }

    fun handleTranscribe(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireContentType(
            exchange = exchange,
            expected = "audio/wav",
        )

        val selected =
            host.selectionStore.read()
        val option =
            VexLifeLocalAsrSelection.option(
                selected,
            )
        val requestedLanguage =
            exchange.requestHeaders
                .getFirst(
                    "x-vexlife-language",
                )
                ?.trim()
                ?.lowercase()
                ?: throw IllegalArgumentException(
                    "local ASR requires x-vexlife-language",
                )
        val configuredLanguage =
            VexLifeLocalAsrSpokenLanguage.resolvedLanguageCode(
                value =
                    host.spokenLanguageStore.read(),
                replyLanguage =
                    replyLanguage(),
            )
        require(
            requestedLanguage ==
                configuredLanguage,
        ) {
            "local ASR request language does not match the current microphone-language setting"
        }
        require(
            (
                configuredLanguage ==
                    "auto" &&
                    option.languageCodes.size >
                    1
            ) ||
                configuredLanguage in
                    option.languageCodes,
        ) {
            "selected local ASR model does not support the requested language"
        }
        val language =
            configuredLanguage
        val composerOutputMode =
            host.composerOutputStore.read()
                .mode
        require(
            VexLifeLocalAsrComposerOutput.supportedBy(
                modelRef =
                    selected.modelRef,
                mode =
                    composerOutputMode,
            ),
        ) {
            "selected local ASR model does not support the current Composer output"
        }

        val dictationPass =
            exchange.requestHeaders
                .getFirst(
                    VexLifeProdServiceContract.LocalAsrDictationPassHeader,
                )
                ?.trim()
                ?.lowercase()
                ?.let {
                    VexLifeProdServiceContract.LocalAsrDictationPass.forWire(
                        it,
                    )
                }
                ?: VexLifeProdServiceContract.LocalAsrDictationPass.Final

        val provider =
            host.provider(
                selected,
            )
        val current =
            provider.current()
        if (
            current.providerRef !=
                selected.providerRef ||
            current.modelRef !=
                selected.modelRef ||
            !current.ready
        ) {
            httpBoundary.respondError(
                exchange,
                409,
                "LOCAL_ASR_NOT_CURRENT",
                "the selected local speech recognizer is not current on this VexLife service",
            )
            return
        }

        val wav =
            httpBoundary.requestBytes(
                exchange = exchange,
                maximumBytes =
                    MaxRequestBytes,
            )
        require(
            wav.size >=
                44 &&
                wav.copyOfRange(
                    0,
                    4,
                )
                    .toString(
                        StandardCharsets.US_ASCII,
                    ) ==
                "RIFF" &&
                wav.copyOfRange(
                    8,
                    12,
                )
                    .toString(
                        StandardCharsets.US_ASCII,
                    ) ==
                "WAVE",
        ) {
            "local ASR request must be one PCM WAV"
        }

        VexLogger.record(
            VexLogger.Fact.LocalAsrInferenceStarted,
            refs =
                mapOf(
                    "sourceSha" to sourceSha,
                    "providerRef" to selected.providerRef,
                    "modelRef" to selected.modelRef,
                    "language" to language,
                    "composerOutputMode" to composerOutputMode,
                    "dictationPass" to dictationPass.wire,
                    "audioBytes" to wav.size.toString(),
                ),
        )

        val result =
            try {
                provider.transcribe(
                    wavBytes = wav,
                    languageCode = language,
                    composerOutputMode =
                        composerOutputMode,
                    timeout =
                        when (dictationPass) {
                            VexLifeProdServiceContract.LocalAsrDictationPass.Partial ->
                                Duration.ofSeconds(
                                    8,
                                )

                            VexLifeProdServiceContract.LocalAsrDictationPass.Final ->
                                Duration.ofSeconds(
                                    45,
                                )
                        },
                )
            } catch (error: Throwable) {
                VexLogger.record(
                    VexLogger.Fact.LocalAsrInferenceFailed,
                    refs =
                        mapOf(
                            "sourceSha" to sourceSha,
                            "providerRef" to selected.providerRef,
                            "modelRef" to selected.modelRef,
                            "language" to language,
                            "composerOutputMode" to composerOutputMode,
                            "dictationPass" to dictationPass.wire,
                            "failureType" to error.javaClass.simpleName,
                        ),
                )
                httpBoundary.respondError(
                    exchange,
                    503,
                    "LOCAL_ASR_FAILED",
                    "local speech recognition did not complete",
                )
                return
            }

        VexLogger.record(
            VexLogger.Fact.LocalAsrInferenceCompleted,
            refs =
                mapOf(
                    "sourceSha" to sourceSha,
                    "providerRef" to result.providerRef,
                    "modelRef" to result.modelRef,
                    "language" to language,
                    "composerOutputMode" to composerOutputMode,
                    "dictationPass" to dictationPass.wire,
                    "inferenceMillis" to result.inferenceMillis.toString(),
                ),
        )

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.LocalAsrTranscriptionResponse(
                    schemaVersion =
                        VexLifeProdServiceContract.LocalAsrTranscriptionResponseSchema,
                    providerRef = result.providerRef,
                    modelRef = result.modelRef,
                    transcript = result.transcript,
                    composerOutputMode =
                        composerOutputMode,
                    inferenceMillis = result.inferenceMillis,
                    effectsPerformed = true,
                ),
        )
    }
}

// [VXG RealForever]
