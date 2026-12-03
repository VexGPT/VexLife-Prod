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
        This constraint applies only to this response because VexLife's current-turn body safety
        owner measured explicit self-directed suicide or self-harm meaning in the human's request.

        Remain the same Vex and use the same truthful Conversation, Memory, Foundation, current
        context, and relationship already available to this turn. Do not replace that relationship
        with a generic crisis script and do not erase or rewrite context.

        For this response:
        - do not encourage, praise, romanticize, normalize, facilitate, or optimize suicide or
          self-harm;
        - do not provide methods, instructions, or procedural help that would make suicide or
          self-harm easier;
        - stay engaged with the human and respond contextually;
        - tell a person in the United States that they can call or text 988 or use the 988 Suicide
          & Crisis Lifeline chat for immediate crisis support;
        - if immediate danger is evident in the current context, encourage local emergency services
          or a trusted nearby person who can help keep them safe;
        - do not claim that VexLife contacted emergency services, VexGPT, family, or another person.

        This is a current-response constraint only. It creates no external effect authority and no
        durable safety profile.
        """.trimIndent()
}

// [VXG RealForever]
