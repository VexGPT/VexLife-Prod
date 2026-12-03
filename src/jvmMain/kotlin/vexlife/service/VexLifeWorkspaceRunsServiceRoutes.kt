package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.workspace.VexLifeWorkspaceRunStore
import vexlife.workspace.VexLifeWorkspaceRunsFamily

/**
 * Local HTTP adapter for the separate bounded project-run grant.
 *
 * The grant remains bound to an exact Local Source generation and is not generic shell, package,
 * publication, write, or workspace-check authority.
 */
internal class VexLifeWorkspaceRunsServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val workspaceRuns: VexLifeWorkspaceRunStore,
    private val localSourcesMutationLock: Any,
) {
    private fun workspaceRunsProjection(): VexLifeProdServiceContract.WorkspaceRunsProjection {
        val state = workspaceRuns.state()
        return VexLifeProdServiceContract.WorkspaceRunsProjection(
            schemaVersion = VexLifeProdServiceContract.WorkspaceRunsProjectionSchema,
            state = state.stateRef,
            grants = state.grants,
            effectsPerformed = false,
        )
    }

    fun handleWorkspaceRuns(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "GET")
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = workspaceRunsProjection(),
        )
    }

    fun handleWorkspaceRunsControl(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.WorkspaceRunsControlRequest>(
                exchange,
            )
        val control =
            when (request.controlRef) {
                VexLifeWorkspaceRunsFamily.ControlAllow ->
                    VexLifeWorkspaceRunsFamily.Allow(request.sourceRef)
                VexLifeWorkspaceRunsFamily.ControlRevoke ->
                    VexLifeWorkspaceRunsFamily.Revoke(request.sourceRef)
                else -> error("Workspace Runs Control is unknown")
            }

        fun response(
            outcome: VexLifeProdServiceContract.WorkspaceRunsControlOutcome,
            reasonKey: String? = null,
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.WorkspaceRunsControlResponse(
                        schemaVersion =
                            VexLifeProdServiceContract.WorkspaceRunsControlResponseSchema,
                        controlRef = request.controlRef,
                        sourceRef = request.sourceRef,
                        outcome = outcome,
                        reasonKey = reasonKey,
                        runs = workspaceRunsProjection(),
                        grantMutationPerformed =
                            outcome ==
                                VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REALIZED,
                    ),
            )
        }

        val semanticEffect =
            synchronized(localSourcesMutationLock) {
                VexLifeWorkspaceRunsFamily.resolve(
                    currentState = workspaceRuns.state(),
                    control = control,
                )?.effect
            }
        if (semanticEffect == null) {
            response(
                outcome =
                    VexLifeProdServiceContract.WorkspaceRunsControlOutcome.NOT_LAWFUL_NOW,
                reasonKey =
                    if (control is VexLifeWorkspaceRunsFamily.Allow) {
                        "workspace.status.workspace-runs-already-granted"
                    } else {
                        "workspace.status.workspace-runs-not-granted"
                    },
            )
            return
        }

        val realized =
            synchronized(localSourcesMutationLock) {
                when (semanticEffect) {
                    is VexLifeWorkspaceRunsFamily.Effect.GrantRuns ->
                        workspaceRuns.grant(semanticEffect.sourceRef)
                    is VexLifeWorkspaceRunsFamily.Effect.RevokeRuns ->
                        workspaceRuns.revoke(semanticEffect.sourceRef)
                }
            }

        when (realized) {
            is VexLifeWorkspaceRunStore.Outcome.Realized ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REALIZED,
                    reasonKey =
                        if (control is VexLifeWorkspaceRunsFamily.Allow) {
                            "workspace.status.workspace-runs-granted"
                        } else {
                            "workspace.status.workspace-runs-revoked"
                        },
                )
            is VexLifeWorkspaceRunStore.Outcome.Refused ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REFUSED,
                    reasonKey =
                        when (realized.reason) {
                            VexLifeWorkspaceRunStore.RefusedSourceNotCurrent ->
                                "workspace.status.workspace-runs-source-not-current"
                            VexLifeWorkspaceRunStore.RefusedAlreadyGranted ->
                                "workspace.status.workspace-runs-already-granted"
                            VexLifeWorkspaceRunStore.RefusedLimitReached ->
                                "workspace.status.workspace-runs-limit-reached"
                            else ->
                                "workspace.status.workspace-runs-not-granted"
                        },
                )
        }
    }


}

// [VXG RealForever]
