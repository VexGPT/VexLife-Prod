package vexlife.companion

/**
 * Stable experience coordinates for the canonical Direct Personal Companion feature.
 *
 * These are not runtime states. They let the whole human/Vex experience remain graph-addressable
 * while execution, Conversation, Memory, provider and presentation keep their rightful owners.
 */
enum class DirectPersonalCompanionExperienceNode(
    val ref: String,
    val settled: Boolean,
    val graphLabel: String,
    val human: String,
    val vex: String,
) {
    WORKSPACE_OPENED("workspace-opened", false, "Open Vex", "the person has opened Vex and the current Conversation is being restored", "Vex is re-observing the selected Conversation and its current context"),
    CONVERSATION_READY("conversation-ready", true, "Conversation ready", "the selected Conversation is visible and ready for a new message", "the next Send will use this Conversation's current head, bounded history, thread-scoped context and current request"),
    CONVERSATION_READY_WITH_STOPPED_ATTEMPT("conversation-ready-with-stopped-attempt", true, "Conversation ready · stopped attempt", "the selected Conversation is ready for a new message and still shows its own session-only stopped attempt", "the canonical base remains the last valid completed head; stopped-attempt evidence is available only for lawful recovery"),
    ARCHIVES_VIEWING("archives-viewing", false, "Archives", "the person is viewing preserved Conversation terrain in Archives", "no Conversation source is changed merely by viewing Archives"),
    CONVERSATION_SWITCHING("conversation-switching", false, "Switching Conversation", "the person chose a different existing Conversation and Vex is loading it", "the destination thread/channel is being re-observed before it becomes current"),
    FRESH_CONVERSATION_STARTING("fresh-conversation-starting", false, "Starting fresh Conversation", "the person asked to start a fresh Conversation and Vex is forming its empty address", "existing Conversations remain unchanged while a new empty Conversation is selected"),
    TURN_ACTIVE("turn-active", false, "Vex working · Stop", "Vex is working on the person's exact Send and Stop is available", "the selected Conversation's request is durable and the model is working from that Conversation's current context"),
    TURN_CANCELLING("turn-cancelling", false, "Stopping", "the person asked Vex to stop the exact active turn", "cancellation is requested for that attempt; no second turn is created"),
    TURN_PRESENTATION_DRAINING("turn-presentation-draining", false, "Finishing response", "Vex has finished the canonical turn and the visible reply is still finishing", "execution is terminal and durable truth is current while queued presentation is still converging"),
    TURN_RECONCILING("turn-reconciling", false, "Reconciling turn", "Vex has terminal truth for the turn but the browser presentation needs exact reconciliation", "the same Send identity is being recovered without another model turn"),
    CONVERSATION_RETIRING("conversation-retiring", false, "Retiring Conversation", "the person asked to retire a Conversation", "retirement is acting on that exact Conversation while unrelated Conversations remain intact"),
}

/** Stable cause/effect edges inside [DirectPersonalCompanionExperienceGraph]. */
enum class DirectPersonalCompanionExperienceEdge(
    val ref: String,
) {
    OPEN_RESTORES_SELECTED_CONVERSATION("open-restores-selected-conversation"),
    READY_OPEN_ARCHIVES("ready-open-archives"),
    STOPPED_OPEN_ARCHIVES("stopped-open-archives"),
    ARCHIVES_RETURN_READY("archives-return-ready"),
    ARCHIVES_RETURN_STOPPED("archives-return-stopped"),
    ARCHIVES_SELECT_CONVERSATION("archives-select-conversation"),
    READY_SELECT_CONVERSATION("ready-select-conversation"),
    STOPPED_SELECT_CONVERSATION("stopped-select-conversation"),
    READY_START_FRESH_CONVERSATION("ready-start-fresh-conversation"),
    STOPPED_START_FRESH_CONVERSATION("stopped-start-fresh-conversation"),
    SWITCH_LOADS_READY_CONVERSATION("switch-loads-ready-conversation"),
    SWITCH_LOADS_STOPPED_CONVERSATION("switch-loads-stopped-conversation"),
    FRESH_CONVERSATION_READY("fresh-conversation-ready"),
    READY_SEND_NEW_MESSAGE("ready-send-new-message"),
    STOPPED_SEND_NEW_MESSAGE("stopped-send-new-message"),
    ACTIVE_STOP_REQUESTED("active-stop-requested"),
    ACTIVE_COMPLETES("active-completes"),
    ACTIVE_STOP_ARRIVES_AFTER_COMPLETION("active-stop-arrives-after-completion"),
    CANCELLATION_WINS("cancellation-wins"),
    COMPLETION_WINS_AFTER_STOP("completion-wins-after-stop"),
    DRAINING_SETTLES("draining-settles"),
    DRAINING_STALLS("draining-stalls"),
    RECONCILE_EXACT_TURN("reconcile-exact-turn"),
    READY_RETIRE_CONVERSATION("ready-retire-conversation"),
    STOPPED_RETIRE_CONVERSATION("stopped-retire-conversation"),
    ARCHIVES_RETIRE_CONVERSATION("archives-retire-conversation"),
    RETIREMENT_CONVERGES("retirement-converges"),
}

/**
 * One compiler-visible feature tissue for the canonical Conversation experience.
 *
 * The graph owns expected traversal topology only. It is not a live state holder and does not
 * replace any Family, Store, service, provider, Memory, continuity or presentation owner.
 *
 * Human-readable criteria and route sentences are generated from these same edges, so a future
 * worker never has to reinterpret a second prose requirements list.
 */
object DirectPersonalCompanionExperienceGraph {
    data class Edge(
        val id: DirectPersonalCompanionExperienceEdge,
        val from: DirectPersonalCompanionExperienceNode,
        val graphLabel: String,
        val trigger: String,
        val to: DirectPersonalCompanionExperienceNode,
        val expectation: String,
    )

    data class Route(
        val start: DirectPersonalCompanionExperienceNode,
        val edges: List<Edge>,
    ) {
        init {
            require(edges.isNotEmpty()) {
                "Companion experience route must contain at least one edge"
            }
            require(edges.first().from == start) {
                "Companion experience route does not start at its declared node"
            }
            edges.zipWithNext().forEach {
                (before, after) ->
                require(before.to == after.from) {
                    "Companion experience route is not contiguous"
                }
            }
            require(edges.last().to.settled) {
                "Companion experience route must settle at a human decision point"
            }
        }

        val end: DirectPersonalCompanionExperienceNode
            get() = edges.last().to
    }

    val edges: List<Edge> =
        listOf(
        edge(
            id = DirectPersonalCompanionExperienceEdge.OPEN_RESTORES_SELECTED_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.WORKSPACE_OPENED,
            graphLabel = "restore current",
            trigger = "Vex finishes restoring the current selected Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the same selected Conversation becomes the visible/current place to continue",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.READY_OPEN_ARCHIVES,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            graphLabel = "open Archives",
            trigger = "the person opens Archives",
            to = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            expectation = "Vex shows preserved Conversation terrain without changing the selected Conversation",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.STOPPED_OPEN_ARCHIVES,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            graphLabel = "open Archives",
            trigger = "the person opens Archives",
            to = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            expectation = "Vex shows preserved Conversation terrain without changing the selected Conversation or promoting the stopped card into canonical history",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_READY,
            from = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            graphLabel = "return",
            trigger = "the person leaves Archives without selecting a Conversation that has session-only stopped presentation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the current selected Conversation returns unchanged",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_STOPPED,
            from = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            graphLabel = "return to stopped Conversation",
            trigger = "the person returns to a Conversation that still has its own session-only stopped presentation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            expectation = "that stopped presentation reappears only with that Conversation",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ARCHIVES_SELECT_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            graphLabel = "select Conversation",
            trigger = "the person selects another Conversation in Archives",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_SWITCHING,
            expectation = "that exact Conversation becomes the destination; no history is moved between Conversations",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            graphLabel = "select Conversation",
            trigger = "the person selects another Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_SWITCHING,
            expectation = "that exact Conversation becomes the destination; no history is moved between Conversations",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            graphLabel = "select Conversation",
            trigger = "the person selects another Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_SWITCHING,
            expectation = "the stopped presentation stays scoped to the Conversation it belongs to while the destination is loaded",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.READY_START_FRESH_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            graphLabel = "start fresh",
            trigger = "the person starts a fresh Conversation",
            to = DirectPersonalCompanionExperienceNode.FRESH_CONVERSATION_STARTING,
            expectation = "Vex forms a new empty Conversation while preserving all existing Conversations",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.STOPPED_START_FRESH_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            graphLabel = "start fresh",
            trigger = "the person starts a fresh Conversation",
            to = DirectPersonalCompanionExperienceNode.FRESH_CONVERSATION_STARTING,
            expectation = "Vex forms a new empty Conversation while the prior Conversation keeps its own canonical and session presentation state",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_SWITCHING,
            graphLabel = "destination current",
            trigger = "the destination Conversation has no session-only stopped presentation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "its history, context, Memory and continuation become the basis for the next Send",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_SWITCHING,
            graphLabel = "destination current with stopped attempt",
            trigger = "the destination Conversation has its own session-only stopped presentation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            expectation = "its canonical history becomes current and only its own stopped presentation is restored",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.FRESH_CONVERSATION_READY,
            from = DirectPersonalCompanionExperienceNode.FRESH_CONVERSATION_STARTING,
            graphLabel = "fresh address current",
            trigger = "the fresh Conversation address is current",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the person sees an empty Conversation ready for its first Send",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            graphLabel = "Send",
            trigger = "the person sends a new message",
            to = DirectPersonalCompanionExperienceNode.TURN_ACTIVE,
            expectation = "Vex binds a new Send identity to this Conversation, makes the request durable, preserves the person's current reading position, forms current context for this thread and begins model work; Stop replaces Send",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.STOPPED_SEND_NEW_MESSAGE,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            graphLabel = "Send new message",
            trigger = "the person sends a new message after a stopped attempt",
            to = DirectPersonalCompanionExperienceNode.TURN_ACTIVE,
            expectation = "Vex creates a new Send identity from the last valid completed head plus rightful recovery context; the stopped attempt is not silently retried; Stop replaces Send",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED,
            from = DirectPersonalCompanionExperienceNode.TURN_ACTIVE,
            graphLabel = "Stop",
            trigger = "the person presses Stop while the exact attempt is still active",
            to = DirectPersonalCompanionExperienceNode.TURN_CANCELLING,
            expectation = "only that attempt is asked to cancel and no new turn is created",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
            from = DirectPersonalCompanionExperienceNode.TURN_ACTIVE,
            graphLabel = "complete",
            trigger = "Vex completes before Stop",
            to = DirectPersonalCompanionExperienceNode.TURN_PRESENTATION_DRAINING,
            expectation = "the response and turn context become canonical, execution ends, and the visible reply is allowed to finish without exposing a second Send",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_ARRIVES_AFTER_COMPLETION,
            from = DirectPersonalCompanionExperienceNode.TURN_ACTIVE,
            graphLabel = "late Stop",
            trigger = "the person presses a stale Stop after the owner has already completed the turn",
            to = DirectPersonalCompanionExperienceNode.TURN_PRESENTATION_DRAINING,
            expectation = "nothing else is cancelled; the UI converges to the already-completed response",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS,
            from = DirectPersonalCompanionExperienceNode.TURN_CANCELLING,
            graphLabel = "cancel wins",
            trigger = "cancellation reaches the active turn before completion",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            expectation = "no successful response head is invented; the prior valid head remains canonical and this Conversation may show its own stopped presentation",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.COMPLETION_WINS_AFTER_STOP,
            from = DirectPersonalCompanionExperienceNode.TURN_CANCELLING,
            graphLabel = "completion wins",
            trigger = "the turn becomes complete before cancellation takes effect",
            to = DirectPersonalCompanionExperienceNode.TURN_PRESENTATION_DRAINING,
            expectation = "the completed response wins; cancellation does not overwrite it and presentation finishes that completed turn",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
            from = DirectPersonalCompanionExperienceNode.TURN_PRESENTATION_DRAINING,
            graphLabel = "reply settles",
            trigger = "the terminal presentation finishes normally",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the canonical response owns the tail, pending browser custody retires, and Send becomes available for one new message",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.DRAINING_STALLS,
            from = DirectPersonalCompanionExperienceNode.TURN_PRESENTATION_DRAINING,
            graphLabel = "presentation stalls",
            trigger = "the canonical turn owner reports terminal readiness for this exact Send identity but the browser does not receive that Send's exact terminal result",
            to = DirectPersonalCompanionExperienceNode.TURN_RECONCILING,
            expectation = "Vex enters explicit reconciliation without erasing reasoning already seen and without starting another turn",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN,
            from = DirectPersonalCompanionExperienceNode.TURN_RECONCILING,
            graphLabel = "reconcile exact turn",
            trigger = "the exact terminal Send is reconciled from canonical truth",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the same turn settles once, pending browser custody retires, and Send becomes available",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.READY_RETIRE_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            graphLabel = "retire Conversation",
            trigger = "the person retires the current Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_RETIRING,
            expectation = "only that Conversation enters retirement; unrelated Conversations, Home, Memory and runtime remain independent",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.STOPPED_RETIRE_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
            graphLabel = "retire Conversation",
            trigger = "the person retires the current Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_RETIRING,
            expectation = "only that Conversation enters retirement; its session-only stopped presentation does not become durable history",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.ARCHIVES_RETIRE_CONVERSATION,
            from = DirectPersonalCompanionExperienceNode.ARCHIVES_VIEWING,
            graphLabel = "retire from Archives",
            trigger = "the person retires a Conversation from Archives",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_RETIRING,
            expectation = "retirement applies to that exact Conversation rather than to the archive or other Conversations",
        ),
        edge(
            id = DirectPersonalCompanionExperienceEdge.RETIREMENT_CONVERGES,
            from = DirectPersonalCompanionExperienceNode.CONVERSATION_RETIRING,
            graphLabel = "retirement converges",
            trigger = "retirement completes and the Product selects a surviving or fresh Conversation",
            to = DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            expectation = "the retired Conversation no longer appears as current/selectable and the resulting selected Conversation becomes ready",
        ),
        )

    val entryNodes: List<DirectPersonalCompanionExperienceNode> =
        listOf(
            DirectPersonalCompanionExperienceNode.WORKSPACE_OPENED,
            DirectPersonalCompanionExperienceNode.CONVERSATION_READY,
            DirectPersonalCompanionExperienceNode.CONVERSATION_READY_WITH_STOPPED_ATTEMPT,
        )

    init {
        require(
            edges.map {
                it.id.ref
            }.distinct().size == edges.size,
        ) {
            "Companion experience edge refs must be unique"
        }
        require(
            edges.map {
                it.id
            }.toSet() == DirectPersonalCompanionExperienceEdge.entries.toSet(),
        ) {
            "Every Companion experience edge identity must occur exactly once in the graph"
        }
        DirectPersonalCompanionExperienceNode.entries.forEach {
            node ->
            require(
                node.settled || outgoing(node).isNotEmpty(),
            ) {
                "Unsettled Companion experience node has no lawful continuation: " + node.ref
            }
        }
        entryNodes.forEach {
            routeSegmentsFrom(it)
        }
    }

    fun outgoing(
        node: DirectPersonalCompanionExperienceNode,
    ): List<Edge> =
        edges.filter {
            it.from == node
        }

    fun routeSegmentsFrom(
        start: DirectPersonalCompanionExperienceNode,
    ): List<Route> {
        val routes =
            mutableListOf<Route>()

        fun walk(
            node: DirectPersonalCompanionExperienceNode,
            path: List<Edge>,
            visitedUnsettled: Set<DirectPersonalCompanionExperienceNode>,
        ) {
            outgoing(node).forEach {
                edge ->
                val nextPath =
                    path + edge
                if (
                    edge.to.settled &&
                    nextPath.isNotEmpty()
                ) {
                    routes +=
                        Route(
                            start = start,
                            edges = nextPath,
                        )
                } else {
                    require(
                        edge.to !in visitedUnsettled,
                    ) {
                        "Companion experience graph contains an unsettled cycle at " + edge.to.ref
                    }
                    walk(
                        node = edge.to,
                        path = nextPath,
                        visitedUnsettled =
                            visitedUnsettled +
                                edge.to,
                    )
                }
            }
        }

        walk(
            node = start,
            path = emptyList(),
            visitedUnsettled =
                setOf(
                    start,
                ),
        )

        return routes
    }

    fun renderFoundationProjection(): String =
        buildString {
            appendLine("```mermaid")
            appendLine("flowchart TD")
            DirectPersonalCompanionExperienceNode.entries.forEach {
                node ->
                appendLine(
                    "  " +
                        node.name +
                        "[\"" +
                        node.graphLabel +
                        "\"]",
                )
            }
            edges.forEach {
                edge ->
                appendLine(
                    "  " +
                        edge.from.name +
                        " -->|\"" +
                        edge.graphLabel +
                        " · " +
                        edge.id.ref +
                        "\"| " +
                        edge.to.name,
                )
            }
            appendLine("```")
            appendLine()
            appendLine("### Generated edge criteria")
            appendLine()
            edges.forEach {
                edge ->
                appendLine(
                    "- `" +
                        edge.id.ref +
                        "`: When " +
                        edge.from.human +
                        ", if " +
                        edge.trigger +
                        ", " +
                        edge.expectation +
                        ". The experience becomes " +
                        edge.to.human +
                        ".",
                )
            }
            appendLine()
            appendLine("### Generated route sentences")
            appendLine()
            entryNodes.forEach {
                entry ->
                appendLine(
                    "From **" +
                        entry.graphLabel +
                        "**:",
                )
                routeSegmentsFrom(
                    entry,
                ).forEach {
                    route ->
                    val clauses =
                        route.edges.mapIndexed {
                            index,
                            edge,
                            ->
                            (
                                if (
                                    index ==
                                    0
                                ) {
                                    "when "
                                } else {
                                    "then when "
                                }
                            ) +
                                edge.trigger +
                                ", " +
                                edge.expectation
                        }
                    appendLine(
                        "- " +
                            clauses.joinToString(
                                "; ",
                            ) +
                            ". The route settles at " +
                            route.end.human +
                            ".",
                    )
                }
                appendLine()
            }
        }
            .trimEnd()

    private fun edge(
        id: DirectPersonalCompanionExperienceEdge,
        from: DirectPersonalCompanionExperienceNode,
        graphLabel: String,
        trigger: String,
        to: DirectPersonalCompanionExperienceNode,
        expectation: String,
    ): Edge =
        Edge(
            id = id,
            from = from,
            graphLabel = graphLabel,
            trigger = trigger,
            to = to,
            expectation = expectation,
        )

    const val SourcePath =
        "docs/foundation/DIRECT-PERSONAL-COMPANION.md"
}

/**
 * Source-only link from implementation/tests to one or more edges in the canonical experience graph.
 *
 * A reference means only "this source participates in this edge." It does not create behavior
 * authority and does not claim complete proof.
 */
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
)
@Retention(
    AnnotationRetention.SOURCE,
)
annotation class DirectPersonalCompanionExperienceRef(
    vararg val value: DirectPersonalCompanionExperienceEdge,
)

// [VXG RealForever]
