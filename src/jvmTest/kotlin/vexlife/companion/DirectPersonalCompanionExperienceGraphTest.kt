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
}

// [VXG RealForever]
