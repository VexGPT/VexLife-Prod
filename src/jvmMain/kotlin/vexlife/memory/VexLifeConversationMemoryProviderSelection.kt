package vexlife.memory

import java.nio.file.Path
import vexlife.conversation.DirectConversationIdentity

/**
 * Memory-owned bounded selection for one receiving direct Conversation.
 *
 * Selection order is intentionally asymmetric:
 *
 * 1. receiving-thread Daily / Living Journal;
 * 2. receiving-thread current accepted semantic continuity;
 * 3. source-attributed accepted continuity from other threads, using only the remaining budget.
 *
 * The third tier remains [VexLifeCrossThreadAcceptedSemanticPromptBlock.StandingAcceptedInSourceThread].
 * It does not become receiving-thread currentness merely because it is selected.
 *
 * This owner performs no prompt placement and no semantic convergence.
 */
internal object VexLifeConversationMemoryProviderSelection {
    data class Selection(
        val receivingThreadRef: String,
        val memoryTokenCap: Int,
        val receivingThreadSelection: VexLifeCurrentMemoryProviderSelection.Selection,
        val crossThreadAcceptedSemanticBlock: VexLifeCrossThreadAcceptedSemanticPromptBlock.Block,
        val remainingCrossThreadTokenCap: Int,
        val estimatedSelectedTokens: Int,
        val effectsPerformed: Boolean = false,
    )

    fun read(
        productHome: Path,
        receivingThreadRef: String =
            DirectConversationIdentity.ThreadRef,
        memoryTokenCap: Int =
            VexLifeMemoryContract.MaximumMemoryTokens,
    ): Selection {
        val receiving =
            VexLifeCurrentMemoryProviderSelection.read(
                productHome = productHome,
                memoryTokenCap = memoryTokenCap,
                threadRef = receivingThreadRef,
            )
        val observation =
            VexLifeCrossThreadAcceptedSemanticObservation.observe(
                productHome,
            )
        return form(
            receivingThreadRef = receivingThreadRef,
            receivingThreadSelection = receiving,
            crossThreadObservation = observation,
            memoryTokenCap = memoryTokenCap,
        )
    }

    internal fun form(
        receivingThreadRef: String,
        receivingThreadSelection: VexLifeCurrentMemoryProviderSelection.Selection,
        crossThreadObservation: VexLifeCrossThreadAcceptedSemanticObservation.Observation,
        memoryTokenCap: Int,
    ): Selection {
        require(
            memoryTokenCap in
                0..VexLifeMemoryContract.MaximumMemoryTokens
        ) {
            "Conversation Memory provider selection token cap is outside the admitted range"
        }
        require(
            receivingThreadSelection.memoryTokenCap ==
                memoryTokenCap &&
                receivingThreadSelection.estimatedSelectedTokens in
                0..memoryTokenCap &&
                !receivingThreadSelection.effectsPerformed
        ) {
            "receiving-thread Memory selection does not bind the admitted Memory token cap"
        }

        val receivingStatementRefs =
            buildSet {
                receivingThreadSelection.dailyContext.pages.forEach {
                    add(
                        it.statementRef,
                    )
                }
                addAll(
                    receivingThreadSelection.currentAcceptedSemanticBlock.statementRefs,
                )
            }
        val remainingCrossThreadTokenCap =
            memoryTokenCap -
                receivingThreadSelection.estimatedSelectedTokens
        val crossThreadBlock =
            VexLifeCrossThreadAcceptedSemanticPromptBlock.form(
                observation = crossThreadObservation,
                receivingThreadRef = receivingThreadRef,
                excludedStatementRefs = receivingStatementRefs,
                memoryTokenCap = remainingCrossThreadTokenCap,
            )

        require(
            receivingStatementRefs.intersect(
                crossThreadBlock.statementRefs.toSet(),
            )
                .isEmpty()
        ) {
            "receiving-thread and cross-thread Memory selections overlap by statement ref"
        }
        require(
            receivingThreadRef !in
                crossThreadBlock.sourceThreadRefs
        ) {
            "cross-thread Memory selection included the receiving thread as source"
        }
        require(
            !crossThreadBlock.effectsPerformed
        ) {
            "cross-thread accepted semantic provider selection performed an effect"
        }

        val estimatedSelectedTokens =
            receivingThreadSelection.estimatedSelectedTokens +
                crossThreadBlock.estimatedContentTokens
        require(
            estimatedSelectedTokens <=
                memoryTokenCap
        ) {
            "Conversation Memory provider components exceed the admitted Memory token cap"
        }

        return Selection(
            receivingThreadRef = receivingThreadRef,
            memoryTokenCap = memoryTokenCap,
            receivingThreadSelection = receivingThreadSelection,
            crossThreadAcceptedSemanticBlock = crossThreadBlock,
            remainingCrossThreadTokenCap = remainingCrossThreadTokenCap,
            estimatedSelectedTokens = estimatedSelectedTokens,
        )
    }
}

// [VXG RealForever]
