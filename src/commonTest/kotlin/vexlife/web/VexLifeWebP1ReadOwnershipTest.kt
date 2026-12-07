package vexlife.web

import kotlin.test.Test
import kotlin.test.assertTrue
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef

class VexLifeWebP1ReadOwnershipTest {
    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
        DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
        DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    )
    @Test
    fun canonicalCompletionReassertsHumanReadAnchorAfterTheWholeRootRender() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val completion =
            javascript
                .substringAfter(
                    "const completeCanonicalSend = async",
                )
                .substringBefore(
                    "const reconcileSendOutcome = async",
                )

        val capture =
            completion.indexOf(
                "const completionReadAnchor =",
            )
        val recycle =
            completion.indexOf(
                "recycleConversationDom(completionReadAnchor);",
            )
        val render =
            completion.indexOf(
                "render();",
                startIndex = recycle,
            )
        val restore =
            completion.indexOf(
                "restoreTimelineAnchor(completionReadAnchor);",
                startIndex = render,
            )

        assertTrue(
            completion.contains(
                "state.timelineFollowTail",
            ) &&
                completion.contains(
                    "? null",
                ) &&
                completion.contains(
                    ": captureTimelineAnchor();",
                ),
            "canonical completion must capture an exact read anchor only while the person owns older-history reading",
        )
        assertTrue(
            capture >= 0 &&
                recycle > capture &&
                render > recycle &&
                restore > render,
            "canonical completion must preserve one anchor across DOM recycle and reassert it after the complete root render",
        )
    }
}

// [VXG RealForever]
