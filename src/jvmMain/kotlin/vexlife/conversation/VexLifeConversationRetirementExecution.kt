package vexlife.conversation

import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import vexlife.attachment.VexLifeAttachmentDraftRuntime

/**
 * Worker-lifetime realization for one non-selected whole-Conversation retirement.
 *
 * Semantic meaning remains with [VexLifeConversationRetirementFamily]. Durable restart/retry truth
 * remains with [VexLifeConversationRetirementFrontier] and the quarantine receipts. This class owns
 * only ephemeral execution admission, cooperative cancellation between recovery-safe phases and
 * phase/workload observation.
 */
internal class VexLifeConversationRetirementExecution(
    private val productHome: Path,
    private val attachmentDraft: VexLifeAttachmentDraftRuntime,
    private val executionGate: VexLifeConversationExecutionGate,
    private val now: () -> Instant = Instant::now,
    private val monotonicNanos: () -> Long = System::nanoTime,
    private val onCompleted: () -> Unit = {},
) {
    enum class State {
        COMPLETED,
        HELD,
        CANCELLED,
        FAILED,
    }

    enum class CompletedPhase {
        NONE,
        PLAN_OBSERVED,
        FRONTIER_PUBLISHED,
        RELATIONSHIP_QUARANTINED,
        ARTIFACT_CUSTODY_QUARANTINED,
    }

    data class Workload(
        val addressDirectoryCount: Int,
        val targetTurnCount: Int,
        val targetRequestResourceCount: Int,
    )

    data class Timing(
        val planningNanos: Long,
        val frontierNanos: Long,
        val relationshipQuarantineNanos: Long,
        val artifactCustodyNanos: Long,
        val totalNanos: Long,
    )

    data class Result(
        val state: State,
        val completedPhase: CompletedPhase,
        val resumedFromFrontier: Boolean,
        val markerOrNull: VexLifeConversationRetirementFrontier.Marker?,
        val relationshipStateOrNull: String?,
        val artifactStateOrNull: String?,
        val heldReasons: List<String>,
        val failureClassOrNull: String?,
        val failureMessageOrNull: String?,
        val workloadOrNull: Workload?,
        val timing: Timing,
        val effectsPerformedNow: Boolean,
    )

    sealed interface Admission {
        data class Accepted(
            val handle: Handle,
        ) : Admission

        data class Held(
            val activeOrNull: VexLifeConversationExecutionGate.Active?,
            val reason: String,
        ) : Admission
    }

    class Handle internal constructor(
        val retirementRef: String,
        private val cancellationRequested: AtomicBoolean,
        private val completion: CompletableFuture<Result>,
    ) {
        fun requestCancel(): Boolean {
            if (
                completion.isDone
            ) {
                return false
            }
            return cancellationRequested.compareAndSet(
                false,
                true,
            )
        }

        fun await(
            timeout: Long,
            unit: TimeUnit,
        ): Result =
            completion.get(
                timeout,
                unit,
            )

        fun completed(): Boolean =
            completion.isDone
    }

    fun submitNonSelected(
        address: VexLifeConversationRetirementFamily.Address,
        instanceRef: String,
        retirementRef: String,
    ): Admission {
        require(
            instanceRef.isNotBlank() &&
                retirementRef.isNotBlank(),
        ) {
            "Conversation retirement execution requires exact instance/retirement refs"
        }
        val lease =
            executionGate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.RETIREMENT,
                executionRef = retirementRef,
            )
                ?: return Admission.Held(
                    activeOrNull =
                        executionGate.observe(),
                    reason =
                        "CONVERSATION_EXECUTION_BUSY",
                )
        val cancellationRequested =
            AtomicBoolean(
                false,
            )

        val completion =
            CompletableFuture<Result>()
        val worker =
            Thread(
                {
                    runCatching {
                        lease.use {
                            execute(
                                address = address,
                                instanceRef = instanceRef,
                                retirementRef = retirementRef,
                                cancellationRequested = cancellationRequested,
                            )
                        }
                    }
                        .onSuccess {
                            result ->
                            if (
                                result.state ==
                                    State.COMPLETED
                            ) {
                                runCatching {
                                    onCompleted()
                                }
                            }
                            completion.complete(
                                result,
                            )
                        }
                        .onFailure {
                            failure ->
                            completion.completeExceptionally(
                                failure,
                            )
                        }
                },
                "vexlife-conversation-retirement-" +
                    retirementRef.takeLast(
                        32,
                    ),
            )
                .apply {
                    isDaemon =
                        false
                }

        return try {
            worker.start()
            Admission.Accepted(
                Handle(
                    retirementRef = retirementRef,
                    cancellationRequested = cancellationRequested,
                    completion = completion,
                ),
            )
        } catch (
            _: RuntimeException,
        ) {
            lease.close()
            Admission.Held(
                activeOrNull = null,
                reason =
                    "RETIREMENT_WORKER_NOT_STARTED",
            )
        }
    }

    private fun execute(
        address: VexLifeConversationRetirementFamily.Address,
        instanceRef: String,
        retirementRef: String,
        cancellationRequested: AtomicBoolean,
    ): Result {
        val started =
            monotonicNanos()
        var planningNanos =
            0L
        var frontierNanos =
            0L
        var relationshipNanos =
            0L
        var artifactNanos =
            0L
        var marker: VexLifeConversationRetirementFrontier.Marker? =
            null
        var workload: Workload? =
            null
        var resumed =
            false
        var completedPhase =
            CompletedPhase.NONE
        var relationshipState: String? =
            null
        var artifactState: String? =
            null
        var effectsPerformedNow =
            false

        fun cancelled(): Boolean =
            cancellationRequested.get()

        fun timing(): Timing =
            Timing(
                planningNanos = planningNanos,
                frontierNanos = frontierNanos,
                relationshipQuarantineNanos = relationshipNanos,
                artifactCustodyNanos = artifactNanos,
                totalNanos =
                    monotonicNanos() -
                        started,
            )

        fun result(
            state: State,
            heldReasons: List<String> = emptyList(),
            failure: Throwable? = null,
        ): Result =
            Result(
                state = state,
                completedPhase = completedPhase,
                resumedFromFrontier = resumed,
                markerOrNull = marker,
                relationshipStateOrNull = relationshipState,
                artifactStateOrNull = artifactState,
                heldReasons =
                    heldReasons
                        .distinct()
                        .sorted(),
                failureClassOrNull =
                    failure
                        ?.javaClass
                        ?.name,
                failureMessageOrNull =
                    failure
                        ?.message,
                workloadOrNull = workload,
                timing = timing(),
                effectsPerformedNow = effectsPerformedNow,
            )

        try {
            if (
                cancelled()
            ) {
                return result(
                    State.CANCELLED,
                )
            }

            val existing =
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = productHome,
                    threadRef = address.threadRef,
                )
            val plan =
                if (
                    existing ==
                    null
                ) {
                    val phaseStarted =
                        monotonicNanos()
                    val formed =
                        VexLifeConversationRetirementPlan.form(
                            productHome = productHome,
                            address = address,
                        )
                    planningNanos =
                        monotonicNanos() -
                            phaseStarted
                    completedPhase =
                        CompletedPhase.PLAN_OBSERVED
                    formed
                } else {
                    if (
                        existing.retirementRef !=
                            retirementRef ||
                        existing.threadRef !=
                            address.threadRef ||
                        existing.channelRef !=
                            address.channelRef
                    ) {
                        marker =
                            existing
                        return result(
                            state = State.HELD,
                            heldReasons =
                                listOf(
                                    "DIFFERENT_RETIREMENT_FRONTIER_ALREADY_CURRENT",
                                ),
                        )
                    }
                    marker =
                        existing
                    resumed =
                        true
                    val receipt =
                        requireNotNull(
                            VexLifeConversationRetirementFrontier.readPlanReceipt(
                                productHome = productHome,
                                marker = existing,
                            ),
                        ) {
                            "current Conversation retirement frontier lost its prepared Plan receipt"
                        }
                    completedPhase =
                        CompletedPhase.FRONTIER_PUBLISHED
                    receipt.plan
                }

            workload =
                Workload(
                    addressDirectoryCount =
                        plan.addressDirectoryCount,
                    targetTurnCount =
                        plan.turnRefs.size,
                    targetRequestResourceCount =
                        plan.requestResources.size,
                )

            if (
                !resumed &&
                plan.scope.selected
            ) {
                return result(
                    state = State.HELD,
                    heldReasons =
                        listOf(
                            "SELECTED_CONVERSATION_REQUIRES_REPLACEMENT",
                        ),
                )
            }
            if (
                !resumed &&
                (
                    plan.writerCustody.state !=
                        "IDLE" ||
                        plan.writerCustody.recoveryRequired
                    )
            ) {
                return result(
                    state = State.HELD,
                    heldReasons =
                        listOf(
                            "CONVERSATION_WRITER_NOT_IDLE",
                        ),
                )
            }

            if (
                cancelled()
            ) {
                return result(
                    State.CANCELLED,
                )
            }

            if (
                marker ==
                null
            ) {
                val act =
                    requireNotNull(
                        VexLifeConversationRetirementFamily.resolve(
                            currentState =
                                VexLifeConversationRetirementFamily.Observed(
                                    address,
                                ),
                            control =
                                VexLifeConversationRetirementFamily.Delete(
                                    address,
                                ),
                        ),
                    ) {
                        "observed Conversation retirement did not admit its exact Delete Control"
                    }
                val effect =
                    requireNotNull(
                        act.effect as?
                            VexLifeConversationRetirementFamily.Effect.Retire,
                    ) {
                        "Conversation retirement Delete did not form one Retire Effect"
                    }
                val phaseStarted =
                    monotonicNanos()
                val begun =
                    VexLifeConversationRetirementOwner.beginNonSelected(
                        productHome = productHome,
                        plan = plan,
                        effect = effect,
                        runtimeTurnState =
                            VexLifeConversationTurnFamily.Ready,
                        instanceRef = instanceRef,
                        retirementRef = retirementRef,
                        retiredAt = now(),
                    )
                frontierNanos =
                    monotonicNanos() -
                        phaseStarted
                marker =
                    begun.marker
                effectsPerformedNow =
                    effectsPerformedNow ||
                        begun.effectPerformedNow
                completedPhase =
                    CompletedPhase.FRONTIER_PUBLISHED
            }

            if (
                cancelled()
            ) {
                return result(
                    State.CANCELLED,
                )
            }

            val currentMarker =
                requireNotNull(
                    marker,
                )
            val relationshipStarted =
                monotonicNanos()
            val relationship =
                VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                    productHome = productHome,
                    marker = currentMarker,
                )
            relationshipNanos =
                monotonicNanos() -
                    relationshipStarted
            relationshipState =
                relationship.state
            effectsPerformedNow =
                effectsPerformedNow ||
                    relationship.effectPerformedNow
            if (
                relationship.heldReasons.isNotEmpty()
            ) {
                return result(
                    state = State.HELD,
                    heldReasons =
                        relationship.heldReasons,
                )
            }
            completedPhase =
                CompletedPhase.RELATIONSHIP_QUARANTINED

            if (
                !relationship.artifactCustodyPending
            ) {
                return result(
                    State.COMPLETED,
                )
            }

            if (
                cancelled()
            ) {
                return result(
                    State.CANCELLED,
                )
            }

            if (
                relationship.artifactCustodyPending
            ) {
                val artifactStarted =
                    monotonicNanos()
                val artifact =
                    VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                        productHome = productHome,
                        marker = currentMarker,
                        attachmentDraft = attachmentDraft,
                    )
                artifactNanos =
                    monotonicNanos() -
                        artifactStarted
                artifactState =
                    artifact.state
                effectsPerformedNow =
                    effectsPerformedNow ||
                        artifact.effectPerformedNow
                if (
                    artifact.heldReasons.isNotEmpty()
                ) {
                    return result(
                        state = State.HELD,
                        heldReasons =
                            artifact.heldReasons,
                    )
                }
                completedPhase =
                    CompletedPhase.ARTIFACT_CUSTODY_QUARANTINED
            }

            return result(
                State.COMPLETED,
            )
        } catch (
            failure: Throwable,
        ) {
            return result(
                state = State.FAILED,
                failure = failure,
            )
        }
    }
}

// [VXG RealForever]
