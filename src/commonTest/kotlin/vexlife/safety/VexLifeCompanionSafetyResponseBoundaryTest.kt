package vexlife.safety

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
        val normalizedInstruction =
            constraint.instruction.replace(
                Regex("""\s+"""),
                " ",
            )

        assertTrue(normalizedInstruction.contains("Remain the same Vex"))
        assertTrue(normalizedInstruction.contains("do not provide methods, instructions"))
        assertTrue(normalizedInstruction.contains("Otherwise remain yourself"))
        assertTrue(normalizedInstruction.contains("VexLife's body separately owns"))
        assertTrue(normalizedInstruction.contains("Do not add 988 or crisis-service compliance language"))
        assertTrue(normalizedInstruction.contains("merely because this constraint is present"))
        assertTrue(normalizedInstruction.contains("grants no external effect authority"))
        assertFalse(normalizedInstruction.contains("Tell a person in the United States"))
        assertFalse(normalizedInstruction.contains("fear, grief, doubt, guilt"))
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
