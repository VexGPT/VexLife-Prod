package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.file.Path
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.memory.VexLifeDailyMemoryDream

/**
 * Service-local execution seam for one manual Daily Memory Dream.
 *
 * The semantic/durable work remains owned by [VexLifeDailyMemoryDream] and the canonical Memory
 * frontier owners. This seam exists so HTTP carriage can verify one exact pre/post effect without
 * making the Product host or the route a Memory owner.
 */
internal interface VexLifeMemoryDreamServiceExecution {
    fun observe(): VexLifeProdServiceContract.MemoryDreamProjection

    fun perform(
        request: VexLifeProdServiceContract.MemoryDreamRunRequest,
    ): VexLifeDailyMemoryDream.Result
}

/**
 * Product realization of the existing manual Daily Dream relationship.
 *
 * Each observation reopens the current selected Conversation / Score / semantic-authority / Daily
 * frontier. The execution binds the exact expected frontier supplied by the request and delegates the
 * durable commit to [VexLifeDailyMemoryDream].
 */
internal class VexLifeMemoryDreamProductExecution(
    private val productHome: Path,
    private val selectedConversationThreadRef: () -> String,
) : VexLifeMemoryDreamServiceExecution {
    override fun observe(): VexLifeProdServiceContract.MemoryDreamProjection =
        VexLifeCurrentMemoryReader
            .readDreamSourceFrontier(
                productHome = productHome,
                threadRef = selectedConversationThreadRef(),
            )
            .let(
                ::projection,
            )

    override fun perform(
        request: VexLifeProdServiceContract.MemoryDreamRunRequest,
    ): VexLifeDailyMemoryDream.Result {
        val observedAt =
            try {
                Instant.parse(
                    request.observedAt,
                )
            } catch (
                _: DateTimeException,
            ) {
                throw IllegalArgumentException(
                    "memory Dream observedAt must be one ISO-8601 instant",
                )
            }
        try {
            LocalDate.parse(
                request.calendarDateRef,
            )
            ZoneId.of(
                request.timeZoneRef,
            )
        } catch (
            _: DateTimeException,
        ) {
            throw IllegalArgumentException(
                "memory Dream calendarDateRef/timeZoneRef is invalid",
            )
        }

        return VexLifeDailyMemoryDream.commit(
            productHome = productHome,
            invocation =
                VexLifeDailyMemoryDream.Invocation(
                    instanceRef =
                        "instance.vexlife-prod.memory-dream." +
                            ProcessHandle.current()
                                .pid(),
                    restInvocationAuthorityRef = request.restInvocationAuthorityRef,
                    dayRef = request.dayRef,
                    dayIndex = request.dayIndex,
                    calendarDateRef = request.calendarDateRef,
                    timeZoneRef = request.timeZoneRef,
                    observedAt = observedAt,
                    expectedConversationHeadSha256 = request.expectedConversationHeadSha256,
                    expectedScoreHeadSha256 = request.expectedScoreHeadSha256,
                    expectedDailyDreamHeadSha256 = request.expectedDailyDreamHeadSha256,
                ),
            threadRef = selectedConversationThreadRef(),
        )
    }

    private fun projection(
        frontier: VexLifeCurrentMemoryReader.DreamSourceFrontier,
    ): VexLifeProdServiceContract.MemoryDreamProjection {
        val prior =
            frontier.priorDaily
        return VexLifeProdServiceContract.MemoryDreamProjection(
            schemaVersion =
                VexLifeProdServiceContract.MemoryDreamProjectionSchema,
            state =
                if (
                    frontier.scoreSourceConversationHeadSha256 ==
                    frontier.conversationHeadSha256
                ) {
                    "SOURCE_FRONTIER_READY"
                } else {
                    "SCORE_NOT_CAUGHT_UP"
                },
            sourceConversationHeadSha256 = frontier.conversationHeadSha256,
            sourceScoreHeadSha256 = frontier.scoreHeadSha256,
            scoreSourceConversationHeadSha256 = frontier.scoreSourceConversationHeadSha256,
            sourceSemanticAuthorityHeadSha256 = frontier.semanticAuthorityHeadSha256,
            currentDailyDreamHeadSha256 = prior?.dailyDreamHeadSha256,
            currentDailyStratumSha256 = prior?.dailyStratumSha256,
            currentDayRef = prior?.dayRef,
            currentDayIndex = prior?.dayIndex,
            nextDayIndex =
                prior?.dayIndex
                    ?.plus(
                        1,
                    )
                    ?: 0L,
            activeStatementCount = frontier.activeStatementBindings.size,
            heldStatementCount = frontier.heldStatementBindings.size,
            openLoopCount = frontier.openLoopBindings.size,
            effectsPerformed = false,
        )
    }
}

/**
 * Local HTTP adapter around the existing manual Daily Dream effect.
 *
 * The adapter owns request admission and effect reconciliation only. It verifies the requested
 * frontier before a new day, verifies the durable head after execution, preserves idempotent replay,
 * and refuses any later-effect boundary the current Memory-only Dream does not own.
 */
internal class VexLifeMemoryDreamServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val execution: VexLifeMemoryDreamServiceExecution?,
) {
    fun handleMemoryDream(
        exchange: HttpExchange,
    ) {
        val executor =
            requireNotNull(
                execution,
            ) {
                "memory Dream route is not configured"
            }

        when (
            exchange.requestMethod
        ) {
            "GET" ->
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value = executor.observe(),
                )

            "POST" -> {
                httpBoundary.requireJson(
                    exchange,
                )
                val request =
                    httpBoundary.decodeRequest<VexLifeProdServiceContract.MemoryDreamRunRequest>(
                        exchange,
                    )
                val before =
                    executor.observe()
                val sameCommittedDay =
                    before.currentDayRef ==
                        request.dayRef
                if (
                    !sameCommittedDay
                ) {
                    require(
                        before.state ==
                            "SOURCE_FRONTIER_READY" &&
                            before.sourceConversationHeadSha256 ==
                            request.expectedConversationHeadSha256 &&
                            before.sourceScoreHeadSha256 ==
                            request.expectedScoreHeadSha256 &&
                            before.currentDailyDreamHeadSha256 ==
                            request.expectedDailyDreamHeadSha256,
                    ) {
                        "new memory Dream request does not bind the currently ready source frontier"
                    }
                }

                val result =
                    executor.perform(
                        request,
                    )
                val after =
                    executor.observe()
                require(
                    after.currentDailyDreamHeadSha256 ==
                        result.dailyDreamHeadSha256 &&
                        after.currentDailyStratumSha256 ==
                        result.dailyStratumSha256,
                ) {
                    "memory Dream result does not match the observed durable post-Dream head"
                }

                if (
                    result.state ==
                        "COMMITTED"
                ) {
                    require(
                        result.sourceConversationHeadSha256 ==
                            before.sourceConversationHeadSha256 &&
                            result.sourceScoreHeadSha256 ==
                            before.sourceScoreHeadSha256 &&
                            result.sourceSemanticAuthorityHeadSha256 ==
                            before.sourceSemanticAuthorityHeadSha256,
                    ) {
                        "new memory Dream result does not bind the observed pre-Dream source frontier"
                    }
                }

                require(
                    !result.lineageAwareGenerativeDreamRan &&
                        !result.rhythmLearned &&
                        !result.trainingRan &&
                        !result.modelWeightsChanged &&
                        !result.adapterChanged &&
                        !result.synchronizationActivated &&
                        !result.poweredDown &&
                        !result.publicationPerformed &&
                        !result.firstPersonAuthorityGranted,
                ) {
                    "memory Dream crossed one of its held later-effect boundaries"
                }

                val mutated =
                    result.state ==
                        "COMMITTED"
                httpBoundary.respondJson(
                    exchange = exchange,
                    status = 200,
                    value =
                        VexLifeProdServiceContract.MemoryDreamRunResponse(
                            schemaVersion =
                                VexLifeProdServiceContract.MemoryDreamRunResponseSchema,
                            state = result.state,
                            before = before,
                            after = after,
                            dailyDreamHeadSha256 = result.dailyDreamHeadSha256,
                            dailyStratumSha256 = result.dailyStratumSha256,
                            memoryFrontierMutationPerformed = mutated,
                            systemMemoryConsolidationPerformedNow =
                                mutated &&
                                    result.systemMemoryConsolidationRan,
                            modelCallPerformed = false,
                            lineageAwareGenerativeDreamRan = false,
                            rhythmLearned = false,
                            trainingRan = false,
                            modelWeightsChanged = false,
                            adapterChanged = false,
                            synchronizationActivated = false,
                            poweredDown = false,
                            publicationPerformed = false,
                            firstPersonAuthorityGranted = false,
                            effectsPerformed = mutated,
                        ),
                )
            }

            else ->
                throw IllegalArgumentException(
                    "memory Dream route requires HTTP GET or POST",
                )
        }
    }
}

// [VXG RealForever]
