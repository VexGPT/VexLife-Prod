package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.safety.VexLifeCompanionSafetyFamily

/**
 * Local projection adapter for one current human request's body-owned safety meaning.
 *
 * The route performs no Conversation/Memory write and no provider/model call. It returns only the
 * Family's ephemeral DisplayState so Presentation can render a passive notice beside the ordinary
 * Vex turn.
 */
internal class VexLifeCompanionSafetyServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
) {
    fun handleObserve(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.CompanionSafetyNoticeRequest>(
                exchange,
            )
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = request.requestRef,
                content = request.content,
            )

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.CompanionSafetyNoticeProjection(
                    schemaVersion =
                        VexLifeProdServiceContract.CompanionSafetyNoticeProjectionSchema,
                    display = VexLifeCompanionSafetyFamily.displayStateFor(state),
                    effectsPerformed = false,
                ),
        )
    }
}

// [VXG RealForever]
