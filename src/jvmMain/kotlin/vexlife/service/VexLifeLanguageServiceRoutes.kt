package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.person.VexLifeLanguageFamily
import vexlife.person.VexLifePersonSettings
import vexlife.person.VexLifePersonSettingsStore
import vexlife.text.VexLifeStrings

/**
 * Local HTTP adapter for the person's reply-language and screen-language relationship.
 *
 * The Language Family owns how the two choices move. PersonSettingsStore owns their durable Home
 * value. Localization catalog completeness remains catalog truth used only to admit screen-language
 * choices; Local ASR, prompts and string rendering remain consumers of the same settings Store.
 */
internal class VexLifeLanguageServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val personSettings: VexLifePersonSettingsStore,
) {
    /** Observes the person's language choices as VexLifeLanguageFamily State, fresh from the Home. */
    private fun languageState(): VexLifeLanguageFamily.State =
        VexLifeLanguageFamily.stateFor(personSettings.read())

    private fun settingsProjection(): VexLifeProdServiceContract.SettingsProjection {
        val state = languageState()
        val display = VexLifeLanguageFamily.displayStateFor(state)
        return VexLifeProdServiceContract.SettingsProjection(
            schemaVersion = VexLifeProdServiceContract.SettingsSchema,
            replyLanguage = display.replyLanguage,
            languages =
                VexLifePersonSettings.ReplyLanguages.map {
                    VexLifeProdServiceContract.SettingsLanguage(
                        it.first,
                        it.second,
                    )
                },
            screenLanguage = (state as? VexLifeLanguageFamily.ScreenChosen)?.screenLanguage,
            screenLanguageShown = VexLifeStrings.selectLanguage("workspace", display.screenLanguage),
            screenLanguages =
                offeredScreenLanguages().map {
                    VexLifeProdServiceContract.SettingsLanguage(it.first, it.second)
                },
        )
    }

    /** Screen languages every scope is complete in: the only ones the screens may be set to. */
    private fun offeredScreenLanguages(): List<Pair<String, String>> {
        val complete = VexLifeStrings.ScreenLanguageScopes.map { VexLifeStrings.catalog.completeLanguages(it).toSet() }
        return VexLifePersonSettings.ScreenLanguages.filter { language -> complete.all { language.first in it } }
    }


    fun handleSettings(exchange: HttpExchange) {
        when (exchange.requestMethod) {
            "GET" -> httpBoundary.respondJson(exchange = exchange, status = 200, value = settingsProjection())
            "POST" -> {
                httpBoundary.requireJson(exchange)
                val update = httpBoundary.decodeRequest<VexLifeProdServiceContract.SettingsUpdate>(exchange)
                // One update names one choice; VexLifeLanguageFamily decides how it moves, and the
                // other choice is never part of the Control.
                val control =
                    when (val screen = update.screenLanguage) {
                        null -> VexLifeLanguageFamily.ChooseReplyLanguage(requireNotNull(update.replyLanguage))
                        VexLifePersonSettings.FollowReplyLanguage -> VexLifeLanguageFamily.FollowReplyLanguage
                        else -> {
                            require(offeredScreenLanguages().any { it.first == screen }) {
                                "screen language $screen is not complete"
                            }
                            VexLifeLanguageFamily.ChooseScreenLanguage(screen)
                        }
                    }
                val act =
                    requireNotNull(VexLifeLanguageFamily.resolve(languageState(), control)) {
                        "language control is not lawful now"
                    }
                act.admittedState?.let { admitted ->
                    when (act.effect) {
                        VexLifeLanguageFamily.Effect.SaveChoices ->
                            personSettings.write(VexLifeLanguageFamily.valueFor(admitted))
                        null -> Unit
                    }
                }
                httpBoundary.respondJson(exchange = exchange, status = 200, value = settingsProjection())
            }
            else -> httpBoundary.respondError(exchange, 405, "METHOD_NOT_ALLOWED", "settings accepts GET or POST")
        }
    }


}

// [VXG RealForever]
