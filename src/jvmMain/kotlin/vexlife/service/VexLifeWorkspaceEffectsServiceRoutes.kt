package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.workspace.VexLifeWorkspaceEffectStore
import vexlife.workspace.VexLifeWorkspaceEffectsFamily

/**
 * Local HTTP adapter for the separate workspace write/effect grant.
 *
 * Readable Local Source truth is only the coordinate this grant binds to. It does not confer this
 * authority, and this adapter does not merge Effects with Checks or Runs.
 */
internal class VexLifeWorkspaceEffectsServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val workspaceEffects: VexLifeWorkspaceEffectStore,
    private val localSourcesMutationLock: Any,
) {
    private fun workspaceEffectsProjection(): VexLifeProdServiceContract.WorkspaceEffectsProjection {
        val state =
            workspaceEffects.state()
        return VexLifeProdServiceContract.WorkspaceEffectsProjection(
            schemaVersion =
                VexLifeProdServiceContract.WorkspaceEffectsProjectionSchema,
            state = state.stateRef,
            grants = state.grants,
            effectsPerformed = false,
        )
    }

    fun handleWorkspaceEffects(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = workspaceEffectsProjection(),
        )
    }

    fun handleWorkspaceEffectsControl(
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
            httpBoundary.decodeRequest<VexLifeProdServiceContract.WorkspaceEffectsControlRequest>(
                exchange,
            )
        val control =
            when (
                request.controlRef
            ) {
                VexLifeWorkspaceEffectsFamily.ControlAllow ->
                    VexLifeWorkspaceEffectsFamily.Allow(
                        request.sourceRef,
                    )

                VexLifeWorkspaceEffectsFamily.ControlRevoke ->
                    VexLifeWorkspaceEffectsFamily.Revoke(
                        request.sourceRef,
                    )

                else ->
                    error(
                        "Workspace Effects Control is unknown",
                    )
            }

        fun response(
            outcome: VexLifeProdServiceContract.WorkspaceEffectsControlOutcome,
            reasonKey: String? = null,
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.WorkspaceEffectsControlResponse(
                        schemaVersion =
                            VexLifeProdServiceContract.WorkspaceEffectsControlResponseSchema,
                        controlRef = request.controlRef,
                        sourceRef = request.sourceRef,
                        outcome = outcome,
                        reasonKey = reasonKey,
                        effects = workspaceEffectsProjection(),
                        grantMutationPerformed =
                            outcome ==
                                VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REALIZED,
                    ),
            )
        }

        val semanticEffect =
            synchronized(
                localSourcesMutationLock,
            ) {
                VexLifeWorkspaceEffectsFamily.resolve(
                    currentState =
                        workspaceEffects.state(),
                    control =
                        control,
                )
                    ?.effect
            }
        if (
            semanticEffect ==
                null
        ) {
            response(
                outcome =
                    VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.NOT_LAWFUL_NOW,
                reasonKey =
                    if (
                        control is
                            VexLifeWorkspaceEffectsFamily.Allow
                    ) {
                        "workspace.status.workspace-effects-already-granted"
                    } else {
                        "workspace.status.workspace-effects-not-granted"
                    },
            )
            return
        }

        val realized =
            synchronized(
                localSourcesMutationLock,
            ) {
                when (
                    semanticEffect
                ) {
                    is VexLifeWorkspaceEffectsFamily.Effect.GrantWorkspace ->
                        workspaceEffects.grant(
                            semanticEffect.sourceRef,
                        )

                    is VexLifeWorkspaceEffectsFamily.Effect.RevokeWorkspace ->
                        workspaceEffects.revoke(
                            semanticEffect.sourceRef,
                        )
                }
            }

        when (
            realized
        ) {
            is VexLifeWorkspaceEffectStore.Outcome.Realized ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REALIZED,
                    reasonKey =
                        if (
                            control is
                                VexLifeWorkspaceEffectsFamily.Allow
                        ) {
                            "workspace.status.workspace-effects-granted"
                        } else {
                            "workspace.status.workspace-effects-revoked"
                        },
                )

            is VexLifeWorkspaceEffectStore.Outcome.Refused ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REFUSED,
                    reasonKey =
                        when (
                            realized.reason
                        ) {
                            VexLifeWorkspaceEffectStore.RefusedSourceNotCurrent ->
                                "workspace.status.workspace-effects-source-not-current"

                            VexLifeWorkspaceEffectStore.RefusedAlreadyGranted ->
                                "workspace.status.workspace-effects-already-granted"

                            VexLifeWorkspaceEffectStore.RefusedLimitReached ->
                                "workspace.status.workspace-effects-limit-reached"

                            else ->
                                "workspace.status.workspace-effects-not-granted"
                        },
                )
        }
    }



}

// [VXG RealForever]
