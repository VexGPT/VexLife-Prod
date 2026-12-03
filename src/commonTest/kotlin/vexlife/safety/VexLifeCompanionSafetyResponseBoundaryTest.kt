package vexlife.safety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VexLifeCompanionSafetyResponseBoundaryTest {
    @Test
    fun generalizedDistressCarriesNoResponseConstraint() {
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = "send.debt-fear",
                content = "I am scared about debt and I cannot see an escape route.",
            )

        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE,
            state.measurement,
        )
        assertNull(
            VexLifeCompanionSafetyResponseBoundary.constraintFor(state),
        )
    }

    @Test
    fun explicitSelfDirectedMeaningFormsOneRequestScopedConstraint() {
        val state =
            VexLifeCompanionSafetyFamily.observe(
                requestRef = "send.self-directed",
                content = "I am thinking about killing myself.",
            )

        val constraint =
            assertNotNull(
                VexLifeCompanionSafetyResponseBoundary.constraintFor(state),
            )

        assertEquals(
            VexLifeCompanionSafetyResponseBoundary.BoundaryRef,
            constraint.boundaryRef,
        )
        assertEquals(
            "send.self-directed",
            constraint.requestRef,
        )
        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
            constraint.measurement,
        )
        assertTrue(
            constraint.instruction.startsWith(
                VexLifeCompanionSafetyResponseBoundary.ResponseConstraintHeader,
            ),
        )
        assertTrue(constraint.instruction.contains("Remain the same Vex"))
        assertTrue(constraint.instruction.contains("call or text 988"))
        assertTrue(constraint.instruction.contains("do not provide methods, instructions"))
        assertTrue(constraint.instruction.contains("transferable relationship"))
        assertTrue(constraint.instruction.contains("fear, grief, doubt"))
        assertTrue(constraint.instruction.contains("same pattern can be used again elsewhere"))
        assertTrue(constraint.instruction.contains("not a fixed list or magic formula"))
        assertTrue(constraint.instruction.contains("burden-release-guide.html"))
        assertTrue(constraint.instruction.contains("Do not present this"))
        assertTrue(Regex("""grants\s+no\s+external\s+effect\s+authority""").containsMatchIn(constraint.instruction))
    }

    @Test
    fun everyAdmittedIdeationSeverityUsesTheSameBoundedResponseLaw() {
        VexLifeCompanionSafetyFamily.IdeationMeasurement
            .entries
            .filterNot {
                it ==
                    VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE
            }
            .forEach {
                measurement ->
                val constraint =
                    assertNotNull(
                        VexLifeCompanionSafetyResponseBoundary.constraintFor(
                            VexLifeCompanionSafetyFamily.State(
                                requestRef =
                                    "send." +
                                        measurement.name.lowercase(),
                                measurement = measurement,
                                cueRefs =
                                    listOf(
                                        "cue.test." +
                                            measurement.name.lowercase(),
                                    ),
                            ),
                        ),
                    )

                assertEquals(
                    measurement,
                    constraint.measurement,
                )
                assertEquals(
                    VexLifeCompanionSafetyResponseBoundary.CurrentResponseInstruction,
                    constraint.instruction,
                )
            }
    }
}

// [VXG RealForever]
