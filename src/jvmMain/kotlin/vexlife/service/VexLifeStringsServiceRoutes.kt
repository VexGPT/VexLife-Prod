package vexlife.service

import com.sun.net.httpserver.HttpExchange
import kotlinx.serialization.Serializable
import vexlife.person.VexLifePersonSettings
import vexlife.person.VexLifePersonSettingsStore
import vexlife.text.VexLifeStrings

/**
 * Local HTTP projection adapter for VexLife's shipped string catalog.
 *
 * VexLifeLanguageFamily owns how the person's reply/screen language choices move.
 * VexLifePersonSettingsStore owns the durable Home value. VexLifeStrings owns the shipped catalog,
 * completeness and selected-language rule. This adapter only projects two fixed Product scopes.
 */
internal class VexLifeStringsServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val personSettings: VexLifePersonSettingsStore,
) {
    @Serializable
    private data class StringsProjection(
        val schemaVersion: String,
        val scope: String,
        val language: String,
        val strings: Map<String, String>,
    )

    fun handleWorkspaceStrings(
        exchange: HttpExchange,
    ) {
        handleStrings(
            exchange = exchange,
            scope = WorkspaceScope,
        )
    }

    fun handleReleaseAlertsStrings(
        exchange: HttpExchange,
    ) {
        handleStrings(
            exchange = exchange,
            scope = ReleaseAlertsScope,
        )
    }

    /**
     * The keyed words of one fixed scope in the person's current screen language when complete,
     * otherwise English. This projects existing catalog truth; it does not choose or save language.
     */
    private fun handleStrings(
        exchange: HttpExchange,
        scope: String,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        require(
            scope in VexLifeStrings.Scopes,
        ) {
            "unknown string scope"
        }
        val requested =
            VexLifePersonSettings.screenLanguageFor(
                runCatching {
                    personSettings.read()
                }.getOrDefault(
                    VexLifePersonSettings.Default,
                ),
            )
        val language =
            VexLifeStrings.selectLanguage(
                scope,
                requested,
            )
        val catalog =
            VexLifeStrings.catalog
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                StringsProjection(
                    schemaVersion = StringsSchema,
                    scope = scope,
                    language = language,
                    strings =
                        catalog.keys
                            .filter {
                                it.startsWith("$scope.")
                            }
                            .sorted()
                            .associateWith {
                                catalog.text(
                                    it,
                                    language,
                                )
                            },
                ),
        )
    }

    companion object {
        private const val StringsSchema =
            "vexlife-prod.strings/v1"

        private const val WorkspaceScope =
            "workspace"

        private const val ReleaseAlertsScope =
            "release-alerts"
    }
}

// [VXG RealForever]
