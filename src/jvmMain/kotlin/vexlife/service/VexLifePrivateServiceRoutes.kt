package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectPromptContext
import vexlife.continuity.VexLifePrivateConversation
import vexlife.continuity.VexLifePrivateModeFamily
import vexlife.foundational.VexLifeFoundationalField
import vexlife.memory.VexLifeMemoryContract
import vexlife.person.VexLifePersonSettings

/**
 * Local HTTP adapter for the existing Private-mode relationship.
 *
 * The semantic owner remains [VexLifePrivateModeFamily]. The one in-memory transcript and ended
 * interval realization remain [VexLifePrivateConversation]. This adapter only admits the stable
 * service contract, composes the already-owned Memory/Foundational/language/runtime facts needed for
 * one private provider call, and freshly projects the same service-local truth.
 *
 * Permanent:
 *
 * PRIVATE TRANSCRIPT != CANONICAL CONVERSATION
 * PRIVATE INTERVAL != PRIVATE TRANSCRIPT
 * AGREED NOTE != FULL PRIVATE MEMORY
 */
internal class VexLifePrivateServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val privateConversation: VexLifePrivateConversation,
    private val modelSwitchInProgress: () -> Boolean,
    private val modelSwitchHeld: () -> Boolean,
    private val productHome: Path,
    private val memoryReader: (Path) -> VexLifeMemoryContract.Context,
    private val replyLanguage: () -> String,
    private val completion: VexLifePrivateConversation.Completion,
) {
    private fun observePrivate(
        observation: VexLifePrivateConversation.Observation =
            privateConversation.observations.value,
    ): VexLifeProdServiceContract.PrivateProjection {
        val state = observation.state
        val snapshot = observation.snapshot
        return VexLifeProdServiceContract.PrivateProjection(
            schemaVersion = VexLifeProdServiceContract.PrivateProjectionSchema,
            state = state.stateRef,
            display = VexLifePrivateModeFamily.displayStateFor(state),
            startedAtOrNull = snapshot?.startedAt?.toString(),
            exchanges =
                snapshot?.exchanges.orEmpty().map {
                    VexLifeProdServiceContract.PrivateExchange(
                        human = it.human,
                        vex = it.vex,
                        sealedHumanReasoning = it.sealedHumanReasoning,
                        at = it.at.toString(),
                    )
                },
            keptNotes = snapshot?.keptNotes.orEmpty(),
            proposedNoteOrNull = snapshot?.proposedNote,
            intervals =
                privateConversation.intervals().takeLast(PrivateIntervalProjectionLimit).map {
                    VexLifeProdServiceContract.PrivateInterval(it.intervalRef, it.startedAt, it.endedAt, it.exchangeCount, it.keptNotes)
                },
            effectsPerformed = false,
        )
    }

    fun handlePrivateEvents(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "GET")
        exchange.responseHeaders.set("content-type", "text/event-stream; charset=utf-8")
        exchange.responseHeaders.set("cache-control", "no-store")
        exchange.responseHeaders.set("x-accel-buffering", "no")
        exchange.sendResponseHeaders(200, 0)

        try {
            runBlocking {
                privateConversation.observations.collect {
                    observation ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            observePrivate(
                                observation,
                            ),
                        )
                    exchange.responseBody.write(
                        ("data: " + payload + "\n\n")
                            .toByteArray(StandardCharsets.UTF_8),
                    )
                    exchange.responseBody.flush()
                }
            }
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Throwable) {
            // A browser disconnect ends only this presentation subscription. Private meaning and
            // transcript custody remain with their existing owners.
        } finally {
            runCatching { exchange.responseBody.close() }
        }
    }

    fun handlePrivate(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "GET")
        httpBoundary.respondJson(exchange = exchange, status = 200, value = observePrivate())
    }

    fun handlePrivateControl(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request = httpBoundary.decodeRequest<VexLifeProdServiceContract.PrivateControlRequest>(exchange)
        val control = requireNotNull(VexLifePrivateModeFamily.controlForRef(request.controlRef))
        val act = VexLifePrivateModeFamily.resolve(privateConversation.state(), control)
        val outcome =
            when (act?.effect) {
                VexLifePrivateModeFamily.Effect.BeginPrivate -> {
                    privateConversation.begin()
                    VexLifeProdServiceContract.PrivateRealized
                }
                VexLifePrivateModeFamily.Effect.EndPrivate -> {
                    privateConversation.end()
                    VexLifeProdServiceContract.PrivateRealized
                }
                null -> VexLifeProdServiceContract.PrivateNotLawfulNow
            }
        httpBoundary.respondJson(
            exchange = exchange,
            status = if (outcome == VexLifeProdServiceContract.PrivateRealized) 200 else 409,
            value =
                VexLifeProdServiceContract.PrivateControlResult(
                    schemaVersion = VexLifeProdServiceContract.PrivateControlResultSchema,
                    requestRef = request.requestRef,
                    controlRef = request.controlRef,
                    outcome = outcome,
                    private = observePrivate(),
                ),
        )
    }

    /** Runs one private effect; a state conflict or an unreachable Vex is reported, never a 500. */
    private fun privateEffect(exchange: HttpExchange, effect: () -> Unit) {
        try {
            effect()
        } catch (_: DirectCompanionConnection.ConnectionException) {
            httpBoundary.respondError(exchange, 503, "VEX_UNAVAILABLE", "Vex couldn't reply just now. Nothing was kept.")
            return
        } catch (conflict: IllegalStateException) {
            httpBoundary.respondError(exchange, 409, "PRIVATE_NOT_NOW", conflict.message ?: "That isn't possible in Private mode right now.")
            return
        }
        httpBoundary.respondJson(exchange = exchange, status = 200, value = observePrivate())
    }

    private fun requirePrivateOpen(exchange: HttpExchange): Boolean {
        if (privateConversation.state() is VexLifePrivateModeFamily.Private) return true
        httpBoundary.respondError(exchange, 409, "PRIVATE_MODE_NOT_OPEN", "Private mode is not on.")
        return false
    }

    fun handlePrivateSend(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        if (
            modelSwitchInProgress() ||
                modelSwitchHeld()
        ) {
            httpBoundary.respondError(
                exchange,
                409,
                "MODEL_SWITCH_NOT_CURRENT",
                "Vex's local model is changing or held; this Private message was not sent.",
            )
            return
        }
        httpBoundary.requireJson(exchange)
        val request = httpBoundary.decodeRequest<VexLifeProdServiceContract.PrivateSendRequest>(exchange)
        if (!requirePrivateOpen(exchange)) return
        val memory = runCatching { memoryReader(productHome) }.getOrNull()
        val memoryMessage = memory?.let { runCatching { DirectPromptContext.memorySystemMessage(it) }.getOrNull() }
        val language = runCatching { replyLanguage() }.getOrDefault(VexLifePersonSettings.DefaultLanguage)
        val languageNote = "Reply in " + VexLifePersonSettings.replyLanguageName(language) + " ($language) unless the person clearly wants another language."
        // A private conversation is not kept, but Vex is still standing on the same ground in it.
        val foundationalMessage =
            VexLifeFoundationalField.project(
                    VexLifeFoundationalField.readCurrent(),
                    VexLifeFoundationalField.KernelTokenBudget,
                )
                .systemContent
        privateEffect(exchange) {
            privateConversation.send(
                request.content,
                listOfNotNull(foundationalMessage, languageNote, memoryMessage).joinToString("\n\n"),
                completion,
            )
        }
    }

    fun handlePrivateNotePropose(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        if (!requirePrivateOpen(exchange)) return
        privateEffect(exchange) { privateConversation.proposeNote(completion) }
    }

    fun handlePrivateNoteKeep(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request = httpBoundary.decodeRequest<VexLifeProdServiceContract.PrivateNoteKeepRequest>(exchange)
        if (!requirePrivateOpen(exchange)) return
        privateEffect(exchange) { privateConversation.keepNote(request.text) }
    }

    fun handlePrivateNoteDecline(exchange: HttpExchange) {
        httpBoundary.requireMethod(exchange, "POST")
        if (!requirePrivateOpen(exchange)) return
        privateEffect(exchange) { privateConversation.declineNote() }
    }



    companion object {
        private const val PrivateIntervalProjectionLimit = 50
    }
}

// [VXG RealForever]
