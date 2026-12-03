package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.workspace.VexLifeWorkspaceCheckStore
import vexlife.workspace.VexLifeWorkspaceChecksFamily

/**
 * Local HTTP adapter for the separate bounded workspace-check grant.
 *
 * A current readable source is a prerequisite, not check authority. Checks remain distinct from
 * workspace effects and project runs.
 */
internal class VexLifeWorkspaceChecksServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val workspaceChecks: VexLifeWorkspaceCheckStore,
    private val localSourcesMutationLock: Any,
) {
    private fun workspaceChecksProjection(): VexLifeProdServiceContract.WorkspaceChecksProjection {
        val state =
            workspaceChecks.state()
        return VexLifeProdServiceContract.WorkspaceChecksProjection(
            schemaVersion =
                VexLifeProdServiceContract.WorkspaceChecksProjectionSchema,
            state = state.stateRef,
            grants = state.grants,
            effectsPerformed = false,
        )
    }

    fun handleWorkspaceChecks(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = workspaceChecksProjection(),
        )
    }

    fun handleWorkspaceChecksControl(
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
            httpBoundary.decodeRequest<VexLifeProdServiceContract.WorkspaceChecksControlRequest>(
                exchange,
            )
        val control =
            when (request.controlRef) {
                VexLifeWorkspaceChecksFamily.ControlAllow ->
                    VexLifeWorkspaceChecksFamily.Allow(
                        request.sourceRef,
                    )
                VexLifeWorkspaceChecksFamily.ControlRevoke ->
                    VexLifeWorkspaceChecksFamily.Revoke(
                        request.sourceRef,
                    )
                else ->
                    error(
                        "Workspace Checks Control is unknown",
                    )
            }

        fun response(
            outcome: VexLifeProdServiceContract.WorkspaceChecksControlOutcome,
            reasonKey: String? = null,
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.WorkspaceChecksControlResponse(
                        schemaVersion =
                            VexLifeProdServiceContract.WorkspaceChecksControlResponseSchema,
                        controlRef = request.controlRef,
                        sourceRef = request.sourceRef,
                        outcome = outcome,
                        reasonKey = reasonKey,
                        checks = workspaceChecksProjection(),
                        grantMutationPerformed =
                            outcome ==
                                VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REALIZED,
                    ),
            )
        }

        val semanticEffect =
            synchronized(
                localSourcesMutationLock,
            ) {
                VexLifeWorkspaceChecksFamily.resolve(
                    currentState =
                        workspaceChecks.state(),
                    control =
                        control,
                )
                    ?.effect
            }
        if (semanticEffect == null) {
            response(
                outcome =
                    VexLifeProdServiceContract.WorkspaceChecksControlOutcome.NOT_LAWFUL_NOW,
                reasonKey =
                    if (control is VexLifeWorkspaceChecksFamily.Allow) {
                        "workspace.status.workspace-checks-already-granted"
                    } else {
                        "workspace.status.workspace-checks-not-granted"
                    },
            )
            return
        }

        val realized =
            synchronized(
                localSourcesMutationLock,
            ) {
                when (semanticEffect) {
                    is VexLifeWorkspaceChecksFamily.Effect.GrantChecks ->
                        workspaceChecks.grant(
                            semanticEffect.sourceRef,
                        )
                    is VexLifeWorkspaceChecksFamily.Effect.RevokeChecks ->
                        workspaceChecks.revoke(
                            semanticEffect.sourceRef,
                        )
                }
            }

        when (realized) {
            is VexLifeWorkspaceCheckStore.Outcome.Realized ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REALIZED,
                    reasonKey =
                        if (control is VexLifeWorkspaceChecksFamily.Allow) {
                            "workspace.status.workspace-checks-granted"
                        } else {
                            "workspace.status.workspace-checks-revoked"
                        },
                )

            is VexLifeWorkspaceCheckStore.Outcome.Refused ->
                response(
                    outcome =
                        VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REFUSED,
                    reasonKey =
                        when (realized.reason) {
                            VexLifeWorkspaceCheckStore.RefusedSourceNotCurrent ->
                                "workspace.status.workspace-checks-source-not-current"
                            VexLifeWorkspaceCheckStore.RefusedAlreadyGranted ->
                                "workspace.status.workspace-checks-already-granted"
                            VexLifeWorkspaceCheckStore.RefusedLimitReached ->
                                "workspace.status.workspace-checks-limit-reached"
                            else ->
                                "workspace.status.workspace-checks-not-granted"
                        },
                )
        }
    }


}

// [VXG RealForever]
