package vexlife.service

import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vexlife.localasr.VexLifeLocalAsrComposerOutput
import vexlife.localasr.VexLifeLocalAsrComposerOutputStore
import vexlife.localasr.VexLifeLocalAsrModelsFamily
import vexlife.localasr.VexLifeLocalAsrSpokenLanguage
import vexlife.localasr.VexLifeLocalAsrModels
import vexlife.localasr.VexLifeLocalAsrProvider
import vexlife.localasr.VexLifeLocalAsrRuntime
import vexlife.localasr.VexLifeLocalAsrSelection
import vexlife.localasr.VexLifeLocalAsrSelectionStore
import vexlife.localasr.VexLifeLocalAsrSpokenLanguageStore
import vexlife.person.VexLifePersonSettings

/**
 * Service-lifetime composition for the existing Local ASR relationships.
 *
 * This host owns no speech-recognition semantic State. Selection, spoken-language and Composer-output
 * meaning remain in their existing source/store owners; model artifact law remains in
 * [VexLifeLocalAsrModels]; provider/runtime currentness remains in the existing provider/runtime.
 *
 * The host only keeps those concrete realizations on one Product Home/process lifetime so the
 * transport adapter can reach them without returning Local ASR implementation detail to the
 * top-level Product service.
 */
internal class VexLifeLocalAsrServiceHost(
    private val productHome: Path,
    private val replyLanguage: () -> String,
) {
    val selectionStore =
        VexLifeLocalAsrSelectionStore(
            productHome,
        )

    val spokenLanguageStore =
        VexLifeLocalAsrSpokenLanguageStore(
            productHome,
        )

    val composerOutputStore =
        VexLifeLocalAsrComposerOutputStore(
            productHome,
        )

    val models =
        VexLifeLocalAsrModels(
            productHome = productHome,
            selectionStore = selectionStore,
            onChanged = ::publishProjection,
        )

    private val runtime =
        VexLifeLocalAsrRuntime()

    private val mutableProjection =
        MutableStateFlow(
            projection(),
        )

    val projections:
        StateFlow<VexLifeProdServiceContract.LocalAsrProjection> =
        mutableProjection.asStateFlow()

    fun publishProjection() {
        mutableProjection.value =
            projection()
    }

    private fun projection(): VexLifeProdServiceContract.LocalAsrProjection {
        val selected =
            selectionStore.read()
        val selectedOption =
            VexLifeLocalAsrSelection.option(
                selected,
            )
        val spokenLanguage =
            spokenLanguageStore.read()
        val composerOutput =
            composerOutputStore.read()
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
                models.freeStorageBytes(),
            options =
                VexLifeLocalAsrSelection.Options.map {
                    option ->
                    val modelStatus =
                        models.status(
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
                        provider(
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

    fun provider(
        selection: VexLifeLocalAsrSelection.Value,
    ): VexLifeLocalAsrProvider =
        VexLifeLocalAsrProvider.fromHome(
            productHome = productHome,
            selection = selection,
            runtime = runtime,
        )

    fun closeModels() {
        models.close()
    }

    fun closeRuntime() {
        runtime.close()
    }
}

// [VXG RealForever]
