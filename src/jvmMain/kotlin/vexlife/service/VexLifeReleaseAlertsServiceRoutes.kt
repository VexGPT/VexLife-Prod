package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.release.VexLifeReleaseIdentity
import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.release.VexLifeReleaseUpdates

/**
 * Local HTTP adapter for intentionally published VexLife release communication.
 *
 * Release availability/observation remains outside truth, ReleaseInboxFamily owns acknowledgement
 * meaning, ReleaseAcknowledgementStore owns durable local acknowledgement, and VexLifeReleaseUpdates
 * hosts their runtime composition. Release-alert strings remain a separate presentation consumer.
 */
internal class VexLifeReleaseAlertsServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val releaseAlertsProjection: () -> VexLifeReleaseInboxFamily.DisplayState,
    private val releaseAlertsControl:
        (
            String,
            VexLifeReleaseIdentity.Coordinate,
        ) -> VexLifeReleaseUpdates.ControlResult,
) {
    fun handleReleaseAlerts(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ReleaseAlertsProjection(
                    schemaVersion =
                        VexLifeProdServiceContract.ReleaseAlertsProjectionSchema,
                    display =
                        releaseAlertsProjection(),
                    effectsPerformed = false,
                ),
        )
    }

    fun handleReleaseAlertsControl(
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
            httpBoundary.decodeRequest<VexLifeProdServiceContract.ReleaseAlertsControlRequest>(
                exchange,
            )
        val result =
            releaseAlertsControl(
                request.controlRef,
                request.release,
            )

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ReleaseAlertsControlResult(
                    schemaVersion =
                        VexLifeProdServiceContract.ReleaseAlertsControlResultSchema,
                    controlRef =
                        request.controlRef,
                    outcome =
                        when (
                            result.outcome
                        ) {
                            VexLifeReleaseUpdates.ControlOutcome.Realized ->
                                VexLifeProdServiceContract.ReleaseAlertsControlRealized

                            VexLifeReleaseUpdates.ControlOutcome.NotLawfulNow ->
                                VexLifeProdServiceContract.ReleaseAlertsControlNotLawfulNow
                        },
                    releaseAlerts =
                        VexLifeProdServiceContract.ReleaseAlertsProjection(
                            schemaVersion =
                                VexLifeProdServiceContract.ReleaseAlertsProjectionSchema,
                            display =
                                result.display,
                            effectsPerformed = false,
                        ),
                    pageToOpenOrNull =
                        result.pageToOpenOrNull
                            ?.value,
                ),
        )
    }
}

// [VXG RealForever]
