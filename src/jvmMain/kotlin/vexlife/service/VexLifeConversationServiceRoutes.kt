package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutionException
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import vexlife.conversation.VexLifeConversationExecutionGate
import vexlife.conversation.VexLifeConversationHistoricalReachFamily
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationRetirementExecution
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationTitleFamily

/**
 * Conversation-specific HTTP-to-relationship adapter.
 *
 * This class owns no Conversation semantic truth. It translates the stable local service contract
 * into Controls/realizations already owned by Navigation, Title, Retirement and Historical Reach,
 * then projects the re-observed Product truth back through the same service contract.
 */
internal class VexLifeConversationServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val host: VexLifeConversationServiceHost,
    private val executionGate: VexLifeConversationExecutionGate,
    private val afterNavigationRealized: () -> Unit,
) {
    companion object {
        private const val RetirementAwaitSeconds =
            120L
    }

    fun handleConversationEvents(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        exchange.responseHeaders.set(
            "content-type",
            "text/event-stream; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.responseHeaders.set(
            "x-accel-buffering",
            "no",
        )
        exchange.sendResponseHeaders(
            200,
            0,
        )

        try {
            runBlocking {
                host.conversationChanges.collect {
                    change ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            change,
                        )
                    exchange.responseBody.write(
                        (
                            "data: " +
                                payload +
                                "\n\n"
                        )
                            .toByteArray(
                                StandardCharsets.UTF_8,
                            ),
                    )
                    exchange.responseBody.flush()
                }
            }
        } catch (
            interrupted: InterruptedException,
        ) {
            Thread.currentThread().interrupt()
        } catch (
            _: Throwable,
        ) {
            // A disconnected browser ends only this presentation subscription. Canonical
            // Conversation truth remains durable and the next subscriber receives current meaning.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    fun handleNavigationEvents(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        exchange.responseHeaders.set(
            "content-type",
            "text/event-stream; charset=utf-8",
        )
        exchange.responseHeaders.set(
            "cache-control",
            "no-store",
        )
        exchange.responseHeaders.set(
            "x-accel-buffering",
            "no",
        )
        exchange.sendResponseHeaders(
            200,
            0,
        )

        try {
            runBlocking {
                host.navigationProjections.collect {
                    projection ->
                    val payload =
                        httpBoundary.jsonCodec.encodeToString(
                            projection,
                        )
                    exchange.responseBody.write(
                        (
                            "data: " +
                                payload +
                                "\n\n"
                        )
                            .toByteArray(
                                StandardCharsets.UTF_8,
                            ),
                    )
                    exchange.responseBody.flush()
                }
            }
        } catch (
            interrupted: InterruptedException,
        ) {
            Thread.currentThread().interrupt()
        } catch (
            _: Throwable,
        ) {
            // A disconnected browser ends only this presentation subscription. Navigation truth
            // stays with its existing owners and replay sends current projection on reconnect.
        } finally {
            runCatching {
                exchange.responseBody.close()
            }
        }
    }

    fun handleNavigation(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "GET")
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = host.navigationProjection(),
        )
    }

    fun handleNavigationControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.ConversationNavigationControlRequest>(
                exchange,
            )
        val executionLease =
            executionGate.tryAcquire(
                kind = VexLifeConversationExecutionGate.Kind.NAVIGATION,
                executionRef = request.requestRef ?: request.threadRef ?: request.controlRef,
            )
                ?: run {
                    httpBoundary.respondError(
                        exchange = exchange,
                        status = 409,
                        code = "CONVERSATION_NAVIGATION_NOT_LAWFUL_NOW",
                        message = "Another Conversation effect is active; retry this exact navigation control.",
                    )
                    return
                }

        try {
            val control =
                when (request.controlRef) {
                    VexLifeConversationNavigationFamily.ControlSelect ->
                        VexLifeConversationNavigationFamily.Select(
                            VexLifeConversationNavigationFamily.Address(
                                threadRef = requireNotNull(request.threadRef),
                                channelRef = requireNotNull(request.channelRef),
                            ),
                        )

                    VexLifeConversationNavigationFamily.ControlStartNewFresh ->
                        VexLifeConversationNavigationFamily.StartNewFresh(
                            VexLifeConversationNavigationFamily.StartRequestRef(
                                requireNotNull(request.requestRef),
                            ),
                        )

                    else ->
                        error("unsupported Conversation navigation Control")
                }
            val result =
                host.realizeNavigation(control)

            afterNavigationRealized()

            httpBoundary.respondJson(
                exchange = exchange,
                status = 200,
                value =
                    VexLifeProdServiceContract.ConversationNavigationControlResult(
                        schemaVersion =
                            VexLifeProdServiceContract.ConversationNavigationControlResultSchema,
                        controlRef = request.controlRef,
                        sourceMutationPerformed = result.sourceMutationPerformed,
                        selectionMutationPerformed = result.selectionMutationPerformed,
                        navigation = host.navigationProjection(),
                    ),
            )
        } finally {
            executionLease.close()
        }
    }

    fun handleTitleControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.ConversationTitleControlRequest>(
                exchange,
            )
        val address =
            VexLifeConversationTitleFamily.Address(
                threadRef = request.threadRef,
                channelRef = request.channelRef,
            )
        val before =
            host.titleStore.read(address)
        val control =
            when (request.controlRef) {
                VexLifeConversationTitleFamily.ControlRename ->
                    VexLifeConversationTitleFamily.Rename(
                        address = address,
                        title =
                            VexLifeConversationTitleFamily.Title(
                                requireNotNull(request.title),
                            ),
                    )

                VexLifeConversationTitleFamily.ControlClear ->
                    VexLifeConversationTitleFamily.Clear(address)

                else ->
                    error("unsupported Conversation title Control")
            }
        val after =
            host.titleStore.realize(control)
        val titleMutationPerformed =
            before.titleOrNull !=
                after.titleOrNull
        if (
            titleMutationPerformed
        ) {
            host.publishNavigationProjection()
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ConversationTitleControlResult(
                    schemaVersion =
                        VexLifeProdServiceContract.ConversationTitleControlResultSchema,
                    controlRef = request.controlRef,
                    threadRef = request.threadRef,
                    title = after.titleOrNull,
                    titleMutationPerformed = titleMutationPerformed,
                    navigation = host.navigationProjection(),
                ),
        )
    }

    fun handleRetirementControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.ConversationRetirementControlRequest>(
                exchange,
            )
        val frontier =
            host.retirementFrontier(request.threadRef)

        if (frontier == null) {
            val source =
                host.address(request.threadRef)
            if (source == null) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 404,
                    code = "CONVERSATION_RETIREMENT_TARGET_NOT_FOUND",
                    message = "The requested Conversation is not present in the current Home.",
                )
                return
            }
            if (source.channelRef != request.channelRef) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_RETIREMENT_ADDRESS_MISMATCH",
                    message = "The requested Conversation channel differs from current source truth.",
                )
                return
            }

            val selected =
                host.observeNavigation().address
            if (
                selected.threadRef == request.threadRef &&
                selected.channelRef == request.channelRef
            ) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "SELECTED_CONVERSATION_REQUIRES_REPLACEMENT",
                    message = "Select or create a replacement Conversation before deleting the current Conversation.",
                )
                return
            }
        } else {
            if (frontier.channelRef != request.channelRef) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_RETIREMENT_ADDRESS_MISMATCH",
                    message = "The retirement frontier belongs to another Conversation channel.",
                )
                return
            }
            if (frontier.retirementRef != request.retirementRef) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "DIFFERENT_CONVERSATION_RETIREMENT_ALREADY_CURRENT",
                    message = "This Conversation already has a different retirement operation.",
                )
                return
            }
        }

        val admission =
            host.retirementExecution.submitNonSelected(
                address =
                    VexLifeConversationRetirementFamily.Address(
                        threadRef = request.threadRef,
                        channelRef = request.channelRef,
                    ),
                instanceRef =
                    "instance.vexlife-prod.conversation-retirement." +
                        ProcessHandle.current().pid(),
                retirementRef = request.retirementRef,
            )
        val accepted =
            admission as?
                VexLifeConversationRetirementExecution.Admission.Accepted
        if (accepted == null) {
            httpBoundary.respondError(
                exchange = exchange,
                status = 409,
                code = "CONVERSATION_RETIREMENT_NOT_LAWFUL_NOW",
                message = "Another Conversation effect is active; retry this exact retirement operation.",
            )
            return
        }

        val result =
            try {
                accepted.handle.await(
                    RetirementAwaitSeconds,
                    TimeUnit.SECONDS,
                )
            } catch (_: TimeoutException) {
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 202,
                    value =
                        VexLifeProdServiceContract.ConversationRetirementControlResult(
                            schemaVersion =
                                VexLifeProdServiceContract.ConversationRetirementControlResultSchema,
                            controlRef = request.controlRef,
                            retirementRef = request.retirementRef,
                            state =
                                VexLifeProdServiceContract.ConversationRetirementStateInProgress,
                            navigation = host.navigationProjection(),
                        ),
                )
                return
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            } catch (failure: ExecutionException) {
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 500,
                    code = "CONVERSATION_RETIREMENT_EXECUTION_FAILED",
                    message =
                        "Conversation retirement execution failed outside its recovery-safe result boundary (" +
                            (failure.cause?.javaClass?.simpleName ?: "UNKNOWN") +
                            ").",
                )
                return
            }

        when (result.state) {
            VexLifeConversationRetirementExecution.State.COMPLETED ->
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value =
                        retirementResult(
                            request = request,
                            result = result,
                        ),
                )

            VexLifeConversationRetirementExecution.State.HELD ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code =
                        if (
                            "SELECTED_CONVERSATION_REQUIRES_REPLACEMENT" in
                            result.heldReasons
                        ) {
                            "SELECTED_CONVERSATION_REQUIRES_REPLACEMENT"
                        } else {
                            "CONVERSATION_RETIREMENT_HELD"
                        },
                    message =
                        "Conversation retirement is held (" +
                            result.heldReasons.joinToString(",") +
                            ").",
                )

            VexLifeConversationRetirementExecution.State.CANCELLED ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 409,
                    code = "CONVERSATION_RETIREMENT_CANCELLED",
                    message = "Conversation retirement stopped at a recovery-safe boundary; retry the exact retirement operation to continue.",
                )

            VexLifeConversationRetirementExecution.State.FAILED ->
                httpBoundary.respondError(
                    exchange = exchange,
                    status = 500,
                    code = "CONVERSATION_RETIREMENT_FAILED",
                    message =
                        "Conversation retirement failed without a terminal completion result (" +
                            (result.failureClassOrNull ?: "UNKNOWN") +
                            ").",
                )
        }
    }

    fun handleHistoricalReachControl(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(exchange, "POST")
        httpBoundary.requireJson(exchange)
        val request =
            httpBoundary.decodeRequest<VexLifeProdServiceContract.ConversationHistoricalReachControlRequest>(
                exchange,
            )
        val threadRef =
            VexLifeConversationHistoricalReachFamily.ThreadRef(
                request.threadRef,
            )
        val control =
            when (request.controlRef) {
                VexLifeConversationHistoricalReachFamily.ControlAllow ->
                    VexLifeConversationHistoricalReachFamily.Allow(threadRef)

                VexLifeConversationHistoricalReachFamily.ControlExclude ->
                    VexLifeConversationHistoricalReachFamily.Exclude(threadRef)

                else ->
                    error("unsupported historical Conversation reach Control")
            }
        val before =
            host.historicalReachStore.read(
                request.threadRef,
            )
        val reading =
            host.historicalReachStore.realize(control)
        if (
            before.allowed !=
                reading.allowed
        ) {
            host.publishNavigationProjection()
        }

        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value =
                VexLifeProdServiceContract.ConversationHistoricalReachControlResult(
                    schemaVersion =
                        VexLifeProdServiceContract.ConversationHistoricalReachControlResultSchema,
                    controlRef = request.controlRef,
                    threadRef = reading.threadRef,
                    allowed = reading.allowed,
                    navigation = host.navigationProjection(),
                ),
        )
    }

    private fun retirementResult(
        request: VexLifeProdServiceContract.ConversationRetirementControlRequest,
        result: VexLifeConversationRetirementExecution.Result,
    ): VexLifeProdServiceContract.ConversationRetirementControlResult {
        val workload =
            requireNotNull(result.workloadOrNull) {
                "completed Conversation retirement lost its workload observation"
            }
        return VexLifeProdServiceContract.ConversationRetirementControlResult(
            schemaVersion =
                VexLifeProdServiceContract.ConversationRetirementControlResultSchema,
            controlRef = request.controlRef,
            retirementRef = request.retirementRef,
            state =
                VexLifeProdServiceContract.ConversationRetirementStateCompleted,
            completedPhase = result.completedPhase.name,
            resumedFromFrontier = result.resumedFromFrontier,
            workload =
                VexLifeProdServiceContract.ConversationRetirementWorkloadProjection(
                    addressDirectoryCount = workload.addressDirectoryCount,
                    targetTurnCount = workload.targetTurnCount,
                    targetRequestResourceCount = workload.targetRequestResourceCount,
                ),
            timing =
                VexLifeProdServiceContract.ConversationRetirementTimingProjection(
                    planningNanos = result.timing.planningNanos,
                    frontierNanos = result.timing.frontierNanos,
                    relationshipQuarantineNanos = result.timing.relationshipQuarantineNanos,
                    artifactCustodyNanos = result.timing.artifactCustodyNanos,
                    totalNanos = result.timing.totalNanos,
                ),
            effectsPerformedNow = result.effectsPerformedNow,
            navigation = host.navigationProjection(),
        )
    }
}

// [VXG RealForever]
