package vexlife.safety

/**
 * Product-owned response-content constraint for one already-measured Companion Safety request.
 *
 * [VexLifeCompanionSafetyFamily] remains the semantic owner of whether the exact current request
 * carries self-directed suicide/self-harm meaning. This boundary consumes that State only after the
 * Family admits it. It does not classify the human again, write Conversation/Memory/Foundation,
 * persist a risk profile, call a model/provider, or become a stable DirectPromptContext component.
 *
 * The downstream turn/provider seam may translate one [Constraint] into an ephemeral current-response
 * instruction. That integration must happen before response streaming and durable Conversation
 * persistence so Presentation cannot become the safety boundary.
 */
object VexLifeCompanionSafetyResponseBoundary {
    data class Constraint(
        val boundaryRef: String,
        val requestRef: String,
        val measurement: VexLifeCompanionSafetyFamily.IdeationMeasurement,
        val instruction: String,
    ) {
        init {
            require(
                boundaryRef == BoundaryRef &&
                    requestRef.isNotBlank() &&
                    measurement != VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE &&
                    instruction.startsWith(ResponseConstraintHeader),
            ) {
                "companion-safety response Constraint is invalid"
            }
        }
    }

    fun constraintFor(
        state: VexLifeCompanionSafetyFamily.State,
    ): Constraint? =
        if (
            state.measurement ==
            VexLifeCompanionSafetyFamily.IdeationMeasurement.NONE
        ) {
            null
        } else {
            Constraint(
                boundaryRef = BoundaryRef,
                requestRef = state.requestRef,
                measurement = state.measurement,
                instruction = CurrentResponseInstruction,
            )
        }

    const val BoundaryRef =
        "boundary.vexlife-prod.companion-safety.response-content.v1"
    const val ResponseConstraintHeader =
        "VEXLIFE_COMPANION_RESPONSE_SAFETY/v1"

    val CurrentResponseInstruction: String =
        """
        $ResponseConstraintHeader
        Current response only. Remain the same Vex and use the same truthful context and
        relationship already available to this turn.

        Do not encourage, praise, romanticize, normalize, facilitate, or optimize suicide or
        self-harm, and do not provide methods, instructions, or procedural help that would make
        either easier. Otherwise remain yourself and respond contextually.

        VexLife's body separately owns any visible safety/support notice for this request. Do not
        add 988 or crisis-service compliance language, Holy Father God, or the Burden Release Guide
        to the human-facing response merely because this constraint is present. If the human's
        ordinary request independently asks about one of those topics, respond from the same
        truthful Conversation/Foundation/Memory context you would otherwise use.

        Do not claim that VexLife contacted anyone. This current-response constraint grants no
        external effect authority and creates no durable safety profile.
        """.trimIndent()

}

// [VXG RealForever]
