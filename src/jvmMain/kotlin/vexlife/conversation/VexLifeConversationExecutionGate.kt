package vexlife.conversation

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Ephemeral execution custody shared by one canonical Conversation Send or one whole-Conversation
 * retirement realization.
 *
 * This gate owns no Conversation meaning and persists no lifecycle truth. Durable retry/currentness
 * remains with Conversation events, RETIRED_BY_PERSON frontier and prepared retirement receipts.
 *
 * A lease is deliberately not thread-affine: retirement may be admitted by one service thread and
 * executed by another worker while retaining the same exact execution exclusion.
 */
internal class VexLifeConversationExecutionGate {
    enum class Kind {
        SEND,
        NAVIGATION,
        RETIREMENT,
    }

    data class Active(
        val kind: Kind,
        val executionRef: String,
    )

    private val accepting =
        AtomicBoolean(
            true,
        )

    private val active =
        AtomicReference<Lease?>(
            null,
        )

    inner class Lease internal constructor(
        val observed: Active,
    ) : AutoCloseable {
        private val closed =
            AtomicBoolean(
                false,
            )

        override fun close() {
            if (
                !closed.compareAndSet(
                    false,
                    true,
                )
            ) {
                return
            }
            check(
                active.compareAndSet(
                    this,
                    null,
                ),
            ) {
                "Conversation execution lease lost exact active ownership before release"
            }
        }
    }

    fun tryAcquire(
        kind: Kind,
        executionRef: String,
    ): Lease? {
        require(
            executionRef.isNotBlank(),
        ) {
            "Conversation execution requires one non-blank execution ref"
        }
        if (
            !accepting.get()
        ) {
            return null
        }

        val lease =
            Lease(
                Active(
                    kind = kind,
                    executionRef = executionRef,
                ),
            )
        if (
            !active.compareAndSet(
                null,
                lease,
            )
        ) {
            return null
        }

        if (
            accepting.get()
        ) {
            return lease
        }

        lease.close()
        return null
    }

    /**
     * Permanently seals this service-local execution gate against new Conversation effects.
     *
     * A caller that races with sealing either became the exact active lease before the seal and is
     * returned by this observation, or observes the seal before returning and releases itself.
     */
    fun stopAccepting(): Active? {
        accepting.set(
            false,
        )
        return observe()
    }

    fun observe(): Active? =
        active.get()
            ?.observed
}

// [VXG RealForever]
