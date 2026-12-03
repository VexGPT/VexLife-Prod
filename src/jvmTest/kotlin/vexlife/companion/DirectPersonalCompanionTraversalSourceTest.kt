package vexlife.companion

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DirectPersonalCompanionTraversalSourceTest {
    @Test
    fun typedTraversalRefsResolveToStableCanonicalSourceHeadings() {
        val traversals =
            DirectPersonalCompanionTraversal.entries
        assertEquals(
            (1..13).map {
                index ->
                "CPC-T" +
                    index
                        .toString()
                        .padStart(
                            2,
                            '0',
                        )
            },
            traversals.map {
                it.ref
            },
        )

        val source =
            Path.of(
                DirectPersonalCompanionTraversal.SourcePath,
            )
        assertTrue(
            Files.isRegularFile(
                source,
            ),
            "canonical Direct Personal Companion traversal source is missing",
        )
        val text =
            Files.readString(
                source,
            )

        traversals.forEach {
            traversal ->
            assertEquals(
                DirectPersonalCompanionTraversal.SourcePath +
                    "#" +
                    traversal.ref.lowercase(),
                traversal.sourceRef,
            )
            assertTrue(
                text.contains(
                    "#### " +
                        traversal.ref +
                        "\n",
                ),
                "canonical source is missing stable heading " +
                    traversal.ref,
            )
        }
    }
}

// [VXG RealForever]
