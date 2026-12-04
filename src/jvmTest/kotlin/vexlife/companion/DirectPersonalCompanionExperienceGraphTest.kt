package vexlife.companion

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DirectPersonalCompanionExperienceGraphTest {
    @Test
    fun everyExperienceEdgeIsUniqueConnectedAndRoutesSettle() {
        val graph =
            DirectPersonalCompanionExperienceGraph
        assertEquals(
            DirectPersonalCompanionExperienceEdge.entries.toSet(),
            graph.edges.map {
                it.id
            }.toSet(),
        )
        assertEquals(
            graph.edges.size,
            graph.edges.map {
                it.id.ref
            }.distinct().size,
        )

        graph.entryNodes.forEach {
            entry ->
            val routes =
                graph.routeSegmentsFrom(
                    entry,
                )
            assertTrue(
                routes.isNotEmpty(),
                "experience entry has no complete route: " +
                    entry.ref,
            )
            routes.forEach {
                route ->
                assertTrue(
                    route.end.settled,
                    "experience route did not settle: " +
                        route.edges.joinToString {
                            it.id.ref
                        },
                )
            }
        }
    }

    @Test
    fun foundationProjectionIsGeneratedFromTheSameExperienceGraph() {
        val source =
            Path.of(
                DirectPersonalCompanionExperienceGraph.SourcePath,
            )
        assertTrue(
            Files.isRegularFile(
                source,
            ),
            "canonical Direct Personal Companion foundation is missing",
        )
        val text =
            Files.readString(
                source,
            )
        val begin =
            "<!-- BEGIN GENERATED DIRECT PERSONAL COMPANION EXPERIENCE -->"
        val end =
            "<!-- END GENERATED DIRECT PERSONAL COMPANION EXPERIENCE -->"
        val actual =
            text
                .substringAfter(
                    begin,
                )
                .substringBefore(
                    end,
                )
                .trim()
        assertEquals(
            DirectPersonalCompanionExperienceGraph.renderFoundationProjection(),
            actual,
            "human-readable graph/criteria drifted from the compiler-visible experience graph",
        )
    }
    @Test
    fun browserPressureExperienceReceiptsReferenceCanonicalGraphEdges() {
        val source =
            Path.of(
                "tools/conversation-long-thread-pressure/browser-probe.mjs",
            )
        assertTrue(
            Files.isRegularFile(
                source,
            ),
            "Conversation browser pressure probe is missing",
        )
        val refs =
            Regex(
                """recordExperienceEdge\(\s*['"]([^'"]+)['"]""",
            )
                .findAll(
                    Files.readString(
                        source,
                    ),
                )
                .map {
                    it.groupValues[1]
                }
                .toSet()
        assertTrue(
            refs.isNotEmpty(),
            "browser pressure must publish Experience Graph edge receipts",
        )
        val canonical =
            DirectPersonalCompanionExperienceEdge.entries
                .map {
                    it.ref
                }
                .toSet()
        assertEquals(
            emptySet(),
            refs - canonical,
            "browser pressure references a non-canonical Experience Graph edge",
        )

        val requiredRegressionMembrane =
            setOf(
                DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION.ref,
                DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION.ref,
                DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE.ref,
                DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES.ref,
                DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES.ref,
                DirectPersonalCompanionExperienceEdge.DRAINING_STALLS.ref,
                DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN.ref,
                DirectPersonalCompanionExperienceEdge.READY_OPEN_ARCHIVES.ref,
                DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_READY.ref,
                DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED.ref,
                DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS.ref,
                DirectPersonalCompanionExperienceEdge.STOPPED_OPEN_ARCHIVES.ref,
                DirectPersonalCompanionExperienceEdge.ARCHIVES_SELECT_CONVERSATION.ref,
                DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION.ref,
                DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_STOPPED.ref,
                DirectPersonalCompanionExperienceEdge.STOPPED_SEND_NEW_MESSAGE.ref,
            )
        assertEquals(
            emptySet(),
            requiredRegressionMembrane - refs,
            "browser pressure lost a required Conversation Experience Graph witness",
        )
    }

    @Test
    fun everyExperienceEdgeHasImplementationAndProofParticipation() {
        val implementation =
            participationUnder(
                Path.of("src/commonMain/kotlin"),
                Path.of("src/jvmMain/kotlin"),
            )
        val proof =
            participationUnder(
                Path.of("src/commonTest/kotlin"),
                Path.of("src/jvmTest/kotlin"),
            )

        val missingImplementation =
            DirectPersonalCompanionExperienceEdge.entries.filter {
                implementation.getValue(it).isEmpty()
            }
        val missingProof =
            DirectPersonalCompanionExperienceEdge.entries.filter {
                proof.getValue(it).isEmpty()
            }

        assertTrue(
            missingImplementation.isEmpty(),
            "experience edges without implementation participation: " +
                missingImplementation.joinToString { it.ref },
        )
        assertTrue(
            missingProof.isEmpty(),
            "experience edges without deterministic proof participation: " +
                missingProof.joinToString { it.ref },
        )
    }

    private fun participationUnder(
        vararg roots: Path,
    ): Map<DirectPersonalCompanionExperienceEdge, Set<Path>> {
        val participation =
            DirectPersonalCompanionExperienceEdge.entries.associateWith {
                mutableSetOf<Path>()
            }

        roots.forEach {
            root ->
            if (!Files.isDirectory(root)) return@forEach
            val paths =
                Files.walk(root)
            try {
                paths
                    .filter {
                        path ->
                        Files.isRegularFile(path) &&
                            path.toString().endsWith(".kt") &&
                            path.fileName.toString() !=
                            "DirectPersonalCompanionExperienceGraph.kt"
                    }
                    .forEach {
                        path ->
                        experienceRefBlock
                            .findAll(
                                Files.readString(path),
                            )
                            .forEach {
                                block ->
                                experienceEdgeRef
                                    .findAll(
                                        block.value,
                                    )
                                    .forEach {
                                        match ->
                                        participation
                                            .getValue(
                                                DirectPersonalCompanionExperienceEdge.valueOf(
                                                    match.groupValues[1],
                                                ),
                                            )
                                            .add(path)
                                    }
                            }
                    }
            } finally {
                paths.close()
            }
        }

        return participation.mapValues {
            (_, paths) ->
            paths.toSet()
        }
    }

    private companion object {
        val experienceRefBlock =
            Regex(
                pattern = """@DirectPersonalCompanionExperienceRef\((.*?)\)""",
                option = RegexOption.DOT_MATCHES_ALL,
            )

        val experienceEdgeRef =
            Regex(
                """DirectPersonalCompanionExperienceEdge\.([A-Z0-9_]+)""",
            )
    }

}

// [VXG RealForever]
