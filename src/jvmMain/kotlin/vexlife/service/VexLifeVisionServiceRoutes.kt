package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.vision.VexLifeVisionFamily

/**
 * Service-local runtime port for the already-earned Vision selected-scope realization.
 *
 * This is not Vision semantic State. [VexLifeVisionFamily] owns human Vision meaning; the concrete
 * runtime owns the independently-observed selected-scope realization. The Product service retains
 * runtime lifetime and closes it with the process.
 */
internal interface VexLifeVisionServiceRuntime :
    AutoCloseable {
    fun project(): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse

    fun engage(
        requestRef: String,
    ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse

    fun stop(
        requestRef: String,
    ): VexLifeProdServiceContract.VisionSelectedScopeRuntimeResponse
}

/**
 * Local HTTP-to-Vision relationship adapter.
 *
 * The adapter owns no Vision semantic truth and no persistent scope state. It admits the stable
 * service contract, asks [VexLifeVisionFamily] which Control is lawful when Family meaning is
 * involved, invokes the existing runtime realization, and re-observes Product truth for projection.
 */
internal class VexLifeVisionServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val runtime: VexLifeVisionServiceRuntime?,
) {
    fun handleVision(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = observeVision(),
        )
    }

    /**
     * Fresh no-effect Vision observation: Product route reachability + the runtime's content-absent
     * selected-scope PROJECT, reconciled by [VexLifeVisionFamily.observe]. A PROJECT that fails or
     * cannot be read becomes a held State, never a guessed one.
     */
    private fun observedVisionState(): VexLifeVisionFamily.State {
        val currentRuntime =
            runtime
        val projected =
            currentRuntime
                ?.let {
                    runCatching {
                        it.project()
                    }
                        .getOrNull()
                }
        return VexLifeVisionFamily.observe(
            routeReachable = currentRuntime != null,
            runtimeReadable = projected?.ok == true,
            scopeState =
                VexLifeVisionFamily.ScopeState.fromWire(
                    projected
                        ?.projectionOrNull
                        ?.state,
                ),
        )
    }

    private fun observeVision(): VexLifeProdServiceContract.VisionProjection {
        val state =
            observedVisionState()
        return VexLifeProdServiceContract.VisionProjection(
            schemaVersion =
                VexLifeProdServiceContract.VisionProjectionSchema,
            state =
                state.stateRef,
            routeReachable =
                runtime != null,
            display =
                VexLifeVisionFamily.displayStateFor(
                    state,
                ),
            effectsPerformed =
                false,
        )
    }

    /**
     * Same activation shape as Product entry: re-observe, let the Family decide whether the Control
     * is lawful now, realize at most one runtime command, observe again.
     */
    fun handleVisionControl(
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
            httpBoundary.decodeRequest<VexLifeProdServiceContract.VisionControlRequest>(
                exchange,
            )
        val control =
            requireNotNull(
                VexLifeVisionFamily.controlForRef(
                    request.controlRef,
                ),
            )
        val currentRuntime =
            runtime
        val act =
            VexLifeVisionFamily.resolve(
                currentState =
                    observedVisionState(),
                control =
                    control,
            )

        fun result(
            outcome: String,
            errorCode: String? = null,
        ) =
            VexLifeProdServiceContract.VisionControlResult(
                schemaVersion =
                    VexLifeProdServiceContract.VisionControlResultSchema,
                requestRef =
                    request.requestRef,
                controlRef =
                    control.controlRef,
                outcome =
                    outcome,
                runtimeErrorCodeOrNull =
                    errorCode,
                vision =
                    observeVision(),
            )

        if (
            act ==
                null ||
            currentRuntime ==
                null
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 409,
                value =
                    result(
                        VexLifeProdServiceContract.VisionControlNotLawfulNow,
                    ),
            )
            return
        }

        val response =
            when (
                act.effect
            ) {
                VexLifeVisionFamily.Effect.EngageScope ->
                    currentRuntime.engage(
                        request.requestRef,
                    )

                VexLifeVisionFamily.Effect.StopScope ->
                    currentRuntime.stop(
                        request.requestRef,
                    )

                null ->
                    null
            }
        check(
            response ==
                null ||
                response.commandRef ==
                request.requestRef,
        ) {
            "Vision runtime result does not match the exact Product request"
        }

        if (
            response !=
                null &&
            !response.ok
        ) {
            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    result(
                        VexLifeProdServiceContract.VisionControlRuntimeRefused,
                        requireNotNull(
                            response.errorCodeOrNull,
                        ),
                    ),
            )
            return
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                result(
                    VexLifeProdServiceContract.VisionControlRealized,
                ),
        )
    }

    fun handleVisionScope(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )

        val currentRuntime =
            runtime

        if (
            currentRuntime ==
                null
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "VISION_HELD",
                message = "VexLife Vision persistent selected-scope route is not reachable",
            )
            return
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                currentRuntime.project(),
        )
    }

    fun handleVisionScopeEngage(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )

        val currentRuntime =
            runtime

        if (
            currentRuntime ==
                null
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "VISION_HELD",
                message = "VexLife Vision persistent selected-scope route is not reachable",
            )
            return
        }

        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.VisionScopeCommandRequest>(
                exchange,
            )
        val result =
            currentRuntime.engage(
                request.requestRef,
            )

        check(
            result.commandRef ==
                request.requestRef &&
                result.commandType ==
                "ENGAGE",
        ) {
            "Vision ENGAGE result does not match the exact Product request"
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = result,
        )
    }

    fun handleVisionScopeStop(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )

        val currentRuntime =
            runtime

        if (
            currentRuntime ==
                null
        ) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "VISION_HELD",
                message = "VexLife Vision persistent selected-scope route is not reachable",
            )
            return
        }

        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.VisionScopeCommandRequest>(
                exchange,
            )
        val result =
            currentRuntime.stop(
                request.requestRef,
            )

        check(
            result.commandRef ==
                request.requestRef &&
                result.commandType ==
                "STOP",
        ) {
            "Vision STOP result does not match the exact Product request"
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = result,
        )
    }

    fun handleVisionLookNow(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )

        httpBoundary.decodeRequest<VexLifeProdServiceContract.VisionLookNowRequest>(
            exchange,
        )

        httpBoundary.respondError(
            exchange = exchange,
            status = 409,
            code = "VISION_LOOK_NOT_YET_ADMITTED_FROM_PERSISTENT_SCOPE",
            message = "VexLife Vision LOOK remains held until the persistent-scope LOOK executor is accepted",
        )
    }
}

// [VXG RealForever]
