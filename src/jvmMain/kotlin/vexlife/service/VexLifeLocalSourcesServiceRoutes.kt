package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.sources.VexLifeLocalFolderPicker
import vexlife.sources.VexLifeLocalSourceStore
import vexlife.sources.VexLifeLocalSourcesFamily

/**
 * Local HTTP adapter for the person's readable Local Source grants.
 *
 * This adapter owns no filesystem truth or workspace authority. The Family owns grant meaning,
 * LocalSourceStore owns durable admission/currentness, and the picker is only the human folder
 * selection realization.
 */
internal class VexLifeLocalSourcesServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val localSources: VexLifeLocalSourceStore,
    private val localFolderPicker: VexLifeLocalFolderPicker,
    private val localSourcesMutationLock: Any,
) {
    private fun localSourcesProjection(): VexLifeProdServiceContract.LocalSourcesProjection {
        val state =
            localSources.state()
        return VexLifeProdServiceContract.LocalSourcesProjection(
            schemaVersion =
                VexLifeProdServiceContract.LocalSourcesProjectionSchema,
            state = state.stateRef,
            display =
                VexLifeLocalSourcesFamily.displayStateFor(
                    state,
                ),
            grants = state.grants,
            effectsPerformed = false,
        )
    }

    fun handleLocalSources(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = localSourcesProjection(),
        )
    }

    fun handleLocalSourcesControl(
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
            httpBoundary.decodeRequest<VexLifeProdServiceContract.LocalSourcesControlRequest>(
                exchange,
            )
        val control =
            requireNotNull(
                VexLifeLocalSourcesFamily.controlForRef(
                    controlRef = request.controlRef,
                    sourceRef = request.sourceRef,
                ),
            )

        fun response(
            outcome: VexLifeProdServiceContract.LocalSourcesControlOutcome,
            reasonKey: String? = null,
            message: String? = null,
            sourceRef: String? = request.sourceRef,
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.LocalSourcesControlResponse(
                        schemaVersion =
                            VexLifeProdServiceContract.LocalSourcesControlResponseSchema,
                        controlRef = request.controlRef,
                        sourceRef = sourceRef,
                        outcome = outcome,
                        reasonKey = reasonKey,
                        message = message,
                        sources = localSourcesProjection(),
                        grantMutationPerformed =
                            outcome ==
                                VexLifeProdServiceContract.LocalSourcesControlOutcome.REALIZED,
                    ),
            )
        }

        when (
            control
        ) {
            VexLifeLocalSourcesFamily.AddFolder -> {
                val addLawful =
                    synchronized(
                        localSourcesMutationLock,
                    ) {
                        VexLifeLocalSourcesFamily.resolve(
                            currentState = localSources.state(),
                            control = control,
                        ) !=
                            null
                    }
                if (
                    !addLawful
                ) {
                    response(
                        outcome =
                            VexLifeProdServiceContract.LocalSourcesControlOutcome.NOT_LAWFUL_NOW,
                        reasonKey =
                            VexLifeLocalSourceStore.RefusedLimitReached,
                    )
                    return
                }

                when (
                    val picked =
                        localFolderPicker.chooseFolder()
                ) {
                    VexLifeLocalFolderPicker.Result.Cancelled ->
                        response(
                            outcome =
                                VexLifeProdServiceContract.LocalSourcesControlOutcome.CANCELLED,
                            reasonKey =
                                "workspace.status.local-sources-cancelled",
                        )

                    is VexLifeLocalFolderPicker.Result.Unavailable ->
                        response(
                            outcome =
                                VexLifeProdServiceContract.LocalSourcesControlOutcome.UNAVAILABLE,
                            reasonKey =
                                "workspace.status.local-sources-picker-unavailable",
                            message = picked.reason,
                        )

                    is VexLifeLocalFolderPicker.Result.Selected -> {
                        val outcome =
                            synchronized(
                                localSourcesMutationLock,
                            ) {
                                val current =
                                    localSources.state()
                                if (
                                    VexLifeLocalSourcesFamily.resolve(
                                        currentState = current,
                                        control = control,
                                    ) ==
                                        null
                                ) {
                                    null
                                } else {
                                    localSources.add(
                                        picked.path,
                                    )
                                }
                            }

                        when (
                            outcome
                        ) {
                            null ->
                                response(
                                    outcome =
                                        VexLifeProdServiceContract.LocalSourcesControlOutcome.NOT_LAWFUL_NOW,
                                    reasonKey =
                                        VexLifeLocalSourceStore.RefusedLimitReached,
                                )

                            is VexLifeLocalSourceStore.Outcome.Realized -> {
                                val added =
                                    outcome.grants.lastOrNull()
                                response(
                                    outcome =
                                        VexLifeProdServiceContract.LocalSourcesControlOutcome.REALIZED,
                                    reasonKey =
                                        "workspace.status.local-sources-added",
                                    sourceRef =
                                        added
                                            ?.sourceRef,
                                )
                            }

                            is VexLifeLocalSourceStore.Outcome.Refused ->
                                response(
                                    outcome =
                                        VexLifeProdServiceContract.LocalSourcesControlOutcome.REFUSED,
                                    reasonKey =
                                        outcome.reasonKey,
                                )
                        }
                    }
                }
            }

            is VexLifeLocalSourcesFamily.Remove -> {
                val effect =
                    synchronized(
                        localSourcesMutationLock,
                    ) {
                        VexLifeLocalSourcesFamily.resolve(
                            currentState = localSources.state(),
                            control = control,
                        )
                            ?.effect
                    }
                if (
                    effect !is
                    VexLifeLocalSourcesFamily.Effect.RemoveGrant
                ) {
                    response(
                        outcome =
                            VexLifeProdServiceContract.LocalSourcesControlOutcome.NOT_LAWFUL_NOW,
                        reasonKey =
                            VexLifeLocalSourceStore.RefusedNotGranted,
                    )
                    return
                }

                val outcome =
                    synchronized(
                        localSourcesMutationLock,
                    ) {
                        localSources.remove(
                            effect.sourceRef,
                        )
                    }
                when (
                    outcome
                ) {
                    is VexLifeLocalSourceStore.Outcome.Realized ->
                        response(
                            outcome =
                                VexLifeProdServiceContract.LocalSourcesControlOutcome.REALIZED,
                            reasonKey =
                                "workspace.status.local-sources-removed",
                        )

                    is VexLifeLocalSourceStore.Outcome.Refused ->
                        response(
                            outcome =
                                VexLifeProdServiceContract.LocalSourcesControlOutcome.REFUSED,
                            reasonKey =
                                outcome.reasonKey,
                        )
                }
            }
        }
    }


}

// [VXG RealForever]
