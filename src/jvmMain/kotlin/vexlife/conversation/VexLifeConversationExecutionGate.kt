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
        RETIREMENT,
    }

    data class Active(
        val kind: Kind,
        val executionRef: String,
    )

    private data class Token(
        val active: Active,
    )

    private val active =
        AtomicReference<Token?>(
            null,
        )

    inner class Lease internal constructor(
        private val token: Token,
    ) : AutoCloseable {
        private val closed =
            AtomicBoolean(
                false,
            )

        val observed: Active
            get() =
                token.active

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
                    token,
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
        val token =
            Token(
                Active(
                    kind = kind,
                    executionRef = executionRef,
                ),
            )
        return if (
            active.compareAndSet(
                null,
                token,
            )
        ) {
            Lease(
                token,
            )
        } else {
            null
        }
    }

    fun observe(): Active? =
        active.get()
            ?.active
}

// [VXG RealForever]
