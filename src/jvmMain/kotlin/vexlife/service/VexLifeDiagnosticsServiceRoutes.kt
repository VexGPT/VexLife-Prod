package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.diagnostics.VexLifeDiagnostics
import vexlife.logging.VexLogger

/**
 * Local HTTP adapter for VexLife's bounded debug-history relationship.
 *
 * VexLifeDiagnosticsFamily owns lawful debug-history controls; VexLifeDiagnostics owns debug
 * material, enhanced-capture realization, export formation and its observer lifetime. This adapter
 * owns only HTTP admission/projection plus the already-bounded Browser/Presentation chronology
 * ingress. Conversation, Memory, runtime and setup facts cannot be authored through that ingress.
 */
internal class VexLifeDiagnosticsServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val diagnostics: VexLifeDiagnostics,
) {
    @Serializable
    private data class DiagnosticsControlRequest(
        val controlRef: String,
    )

    @Serializable
    private data class PresentationFact(
        val fact: String,
        val refs: Map<String, String> = emptyMap(),
    )

    fun handleDiagnostics(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = diagnostics.projection(),
        )
    }

    fun handleDiagnosticsControl(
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
            httpBoundary.decodeRequest<DiagnosticsControlRequest>(
                exchange,
            )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = diagnostics.control(request.controlRef),
        )
    }

    fun handleDiagnosticsExport(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        val bytes =
            diagnostics.export()
        val stamp =
            Instant
                .now()
                .toString()
                .replace(":", "")
                .substringBefore('.')
        exchange.responseHeaders.set(
            "content-type",
            "application/zip",
        )
        exchange.responseHeaders.set(
            "content-disposition",
            "attachment; filename=\"vexlife-debug-$stamp.zip\"",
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

    /**
     * Facts the web presentation itself observed. Only Browser and Presentation facts are admitted;
     * the presentation cannot report Conversation, runtime or setup facts it does not own.
     */
    fun handlePresentationFact(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "POST",
        )
        httpBoundary.requireJson(
            exchange,
        )
        val reported =
            httpBoundary.decodeRequest<PresentationFact>(
                exchange,
            )
        val fact =
            VexLogger.Fact.fromWire(
                reported.fact,
            )
        if (
            fact == null ||
                fact.owner !in
                setOf(
                    VexLogger.Owner.Browser,
                    VexLogger.Owner.Presentation,
                ) ||
                reported.refs.size > 12
        ) {
            httpBoundary.respondError(
                exchange,
                422,
                "FACT_NOT_ADMITTED",
                "the presentation may report only Browser or Presentation facts",
            )
            return
        }
        VexLogger.record(
            fact,
            reported.refs +
                ("reportedBy" to "web-presentation"),
        )
        exchange.sendResponseHeaders(
            204,
            -1,
        )
    }
}

// [VXG RealForever]
