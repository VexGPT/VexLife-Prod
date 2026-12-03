package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import vexlife.context.VexLifeContextProfile
import vexlife.context.VexLifeContextProfileFamily
import vexlife.context.VexLifeContextProfileStore

/**
 * Local HTTP adapter for the person's Context Profile relationship.
 *
 * The Family owns only which configuration constructs the next Vex turn. The Store owns immutable
 * saved revisions and active selection. Foundation, Conversation, Memory, Working Continuity,
 * browser context, capability reach, model reasoning and prompt assembly remain separate owners.
 */
internal class VexLifeContextProfileServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val contextProfiles: VexLifeContextProfileStore,
    private val productFoundationIdentity:
        () -> VexLifeContextProfile.ProductFoundationIdentity,
) {
    private fun contextProfilesProjection(
        effectsPerformed: Boolean = false,
    ): VexLifeProdServiceContract.ContextProfilesProjection {
        val productFoundation =
            productFoundationIdentity()
        val active =
            contextProfiles.readActive(
                productFoundation,
            )
        val state =
            VexLifeContextProfileFamily.stateFor(
                active,
            )
        return VexLifeProdServiceContract.ContextProfilesProjection(
            schemaVersion =
                VexLifeProdServiceContract.ContextProfilesProjectionSchema,
            active = active,
            saved =
                contextProfiles.listSaved(
                    productFoundation,
                ),
            display =
                VexLifeContextProfileFamily.displayStateFor(
                    state,
                ),
            productFoundation = productFoundation,
            homeRelativePath =
                VexLifeContextProfileStore.RootRelativePath,
            effectsPerformed = effectsPerformed,
        )
    }

    fun handleContextProfiles(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = contextProfilesProjection(),
        )
    }

    fun handleContextProfileControl(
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
            httpBoundary.jsonCodec.decodeFromString<VexLifeProdServiceContract.ContextProfileControlRequest>(
                httpBoundary.requestText(
                    exchange,
                ),
            )
        val productFoundation =
            productFoundationIdentity()
        val before =
            contextProfiles.readActive(
                productFoundation,
            )
        val currentState =
            VexLifeContextProfileFamily.stateFor(
                before,
            )
        val control =
            when (
                request.controlRef
            ) {
                VexLifeContextProfileFamily.ControlUse ->
                    VexLifeContextProfileFamily.Use(
                        profileRef =
                            requireNotNull(
                                request.profileRef,
                            ) {
                                "using a saved Context Profile requires its profile ref"
                            },
                    )

                VexLifeContextProfileFamily.ControlSave ->
                    VexLifeContextProfileFamily.Save(
                        profileRef =
                            request.profileRef
                                ?: before
                                    .takeUnless {
                                        it.productDefault
                                    }
                                    ?.profileRef,
                        definition =
                            requireNotNull(
                                request.definition,
                            ) {
                                "saving a Context Profile requires its definition"
                            },
                    )

                VexLifeContextProfileFamily.ControlSaveAs ->
                    VexLifeContextProfileFamily.SaveAs(
                        definition =
                            requireNotNull(
                                request.definition,
                            ) {
                                "saving a new Context Profile requires its definition"
                            },
                    )

                VexLifeContextProfileFamily.ControlRestoreDefault ->
                    VexLifeContextProfileFamily.RestoreProductDefault

                VexLifeContextProfileFamily.ControlImport ->
                    VexLifeContextProfileFamily.Import(
                        profile =
                            requireNotNull(
                                request.portable,
                            ) {
                                "importing a Context Profile requires its portable configuration"
                            },
                    )


                else ->
                    throw IllegalArgumentException(
                        "unknown Context Profile Control",
                    )
            }
        val act =
            VexLifeContextProfileFamily.resolve(
                currentState = currentState,
                control = control,
            )
        if (
            act ==
                null
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.ContextProfileControlResult(
                        schemaVersion =
                            VexLifeProdServiceContract.ContextProfileControlResultSchema,
                        controlRef = request.controlRef,
                        outcome = "NOT_LAWFUL_NOW",
                        effectPerformed = false,
                        profiles = contextProfilesProjection(),
                    ),
            )
            return
        }

        var effectPerformed =
            false
        var outcome =
            "REALIZED"
        when (
            val effect = act.effect
        ) {
            is VexLifeContextProfileFamily.Effect.SelectSaved -> {
                contextProfiles.selectSaved(
                    profileRef = effect.profileRef,
                    productFoundation = productFoundation,
                )
                effectPerformed =
                    true
            }

            is VexLifeContextProfileFamily.Effect.Persist -> {
                val profileRef =
                    requireNotNull(
                        effect.profileRef,
                    ) {
                        "saving the active Product default requires Save as"
                    }
                contextProfiles.save(
                    profileRef = profileRef,
                    definition = effect.definition,
                    productFoundation = productFoundation,
                )
                effectPerformed =
                    true
            }

            is VexLifeContextProfileFamily.Effect.PersistAsNew -> {
                contextProfiles.save(
                    profileRef = null,
                    definition = effect.definition,
                    productFoundation = productFoundation,
                )
                effectPerformed =
                    true
            }

            VexLifeContextProfileFamily.Effect.SelectProductDefault -> {
                contextProfiles.restoreProductDefault(
                    productFoundation,
                )
                effectPerformed =
                    true
            }

            is VexLifeContextProfileFamily.Effect.ImportAsNew -> {
                contextProfiles.importAsNew(
                    portable = effect.profile,
                    productFoundation = productFoundation,
                )
                effectPerformed =
                    true
            }

            null ->
                Unit
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ContextProfileControlResult(
                    schemaVersion =
                        VexLifeProdServiceContract.ContextProfileControlResultSchema,
                    controlRef = request.controlRef,
                    outcome = outcome,
                    effectPerformed = effectPerformed,
                    profiles =
                        contextProfilesProjection(
                            effectsPerformed = effectPerformed,
                        ),
                ),
        )
    }

    fun handleContextProfileHomeReveal(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        val directory =
            contextProfiles.ensureDirectory()
        val performed =
            runCatching {
                val osName =
                    System.getProperty(
                        "os.name",
                        "",
                    )
                        .lowercase()
                val command =
                    when {
                        osName.contains("mac") ->
                            listOf(
                                "/usr/bin/open",
                                directory.toString(),
                            )

                        osName.contains("win") ->
                            listOf(
                                "explorer.exe",
                                directory.toString(),
                            )

                        osName.contains("linux") ->
                            listOf(
                                "xdg-open",
                                directory.toString(),
                            )

                        else ->
                            error(
                                "this host has no admitted Vex Home file-manager command",
                            )
                    }
                ProcessBuilder(
                    command,
                )
                    .start()
                true
            }
                .getOrElse {
                    false
                }
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ContextProfileHomeRevealResult(
                    schemaVersion =
                        VexLifeProdServiceContract.ContextProfileHomeRevealResultSchema,
                    outcome =
                        if (performed) {
                            "REALIZED"
                        } else {
                            "HELD_HOST_FILE_MANAGER_UNAVAILABLE"
                        },
                    effectPerformed = performed,
                    homeRelativePath =
                        VexLifeContextProfileStore.RootRelativePath,
                ),
        )
    }

    fun handleContextProfileExport(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val active =
            contextProfiles.readActive(
                productFoundationIdentity(),
            )
        val portable =
            contextProfiles.portable(
                active,
            )
        val bytes =
            (
                httpBoundary.jsonCodec.encodeToString(
                    portable,
                ) +
                    "\n"
                )
                .toByteArray(
                    StandardCharsets.UTF_8,
                )
        val filename =
            active.definition.name
                .lowercase()
                .replace(
                    Regex("[^a-z0-9]+"),
                    "-",
                )
                .trim('-')
                .ifBlank {
                    "vex-context"
                } +
                ".vexcontext.json"
        exchange.responseHeaders.set(
            "content-type",
            "application/json; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "content-disposition",
            "attachment; filename=\"$filename\"",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.sendResponseHeaders(
            200,
            bytes.size.toLong(),
        )
        exchange.responseBody.write(
            bytes,
        )
    }


}

// [VXG RealForever]
