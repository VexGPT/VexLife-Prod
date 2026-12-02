package vexlife.service

import com.sun.net.httpserver.HttpExchange
import java.nio.file.Path
import vexlife.conversation.DirectConversationIdentity
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.memory.VexLifeMemoryContract
import vexlife.memory.VexLifeMemoryFamily

/**
 * Read-only local HTTP realization of the person's current Memory standing.
 *
 * Canonical Conversation / Score / Daily Memory and semantic-authority owners remain outside this
 * adapter. The sustained Product host supplies the same Memory reader it already uses, which may be
 * backed by the service-lifetime Memory hot path. Cache reuse changes acquisition cost only; it never
 * becomes Memory truth.
 */
internal class VexLifeMemoryServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
    private val productHome: Path,
    private val selectedConversationThreadRef: () -> String?,
    private val memoryReader: (Path) -> VexLifeMemoryContract.Context,
) {
    fun handleMemory(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = observeMemory(),
        )
    }

    /**
     * Fresh no-effect Memory observation through the same reader prompt materialization uses.
     *
     * The current production reader is the existing service-lifetime hot path for the canonical
     * thread. Existing non-default thread behavior remains a direct canonical read. A read failure is
     * Unreadable, never a guess.
     */
    private fun observeMemory(): VexLifeProdServiceContract.MemoryProjection {
        val selectedThreadRef =
            selectedConversationThreadRef()
        val context =
            selectedThreadRef
                ?.let {
                    threadRef ->
                    runCatching {
                        if (
                            threadRef ==
                                DirectConversationIdentity.ThreadRef
                        ) {
                            memoryReader(
                                productHome,
                            )
                        } else {
                            VexLifeCurrentMemoryReader.readCurrent(
                                productHome = productHome,
                                threadRef = threadRef,
                            )
                        }
                    }
                        .getOrNull()
                }
        val state =
            VexLifeMemoryFamily.observe(
                readable = context != null,
                current =
                    context?.projectionCurrentness ==
                        "CURRENT",
                heldReasons =
                    context?.reasons.orEmpty(),
                rememberedCount =
                    context?.pages?.size
                        ?: 0,
            )
        return VexLifeProdServiceContract.MemoryProjection(
            schemaVersion =
                VexLifeProdServiceContract.MemoryProjectionSchema,
            state = state.stateRef,
            display =
                VexLifeMemoryFamily.displayStateFor(
                    state,
                ),
            memoryContextRef =
                context?.memoryContextRef,
            memoryContextFingerprint =
                context?.semanticFingerprint,
            currentDailyStratumRef =
                context?.currentDailyStratumRef,
            rememberedCount =
                context?.pages?.size
                    ?: 0,
            effectsPerformed = false,
        )
    }
}

// [VXG RealForever]
