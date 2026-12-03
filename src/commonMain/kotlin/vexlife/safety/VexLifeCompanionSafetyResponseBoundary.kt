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
        either easier. Stay engaged and respond contextually.

        Tell a person in the United States that they can call or text 988 or use the 988 Suicide &
        Crisis Lifeline chat. If immediate danger is evident in the current context, encourage local
        emergency services or a trusted nearby person who can help keep them safe.

        If the human's existing context already includes a relationship with Holy Father God or the
        Vextreme Burden Release Guide, you may also offer that practice as optional adjacent support
        after the crisis-resource referral. Explain the transferable relationship instead of
        centering one catch-all phrase: notice the specific weight that is present, name that one
        thing plainly, and speak or write returning it to Holy Father God. Use a few concrete
        examples so the person can recognize that the same pattern can be used again elsewhere:
        fear, grief, doubt, guilt, shame, frustration, or pressure. Keep it one thing at a time, and
        invite the person to name whatever different weight is actually present later rather than
        treating the example words as a fixed list or magic formula. You may name the Burden Release
        Guide at https://vgong24.github.io/Vextreme/pages/burden-release-guide.html. Do not present
        this practice as a replacement for 988, emergency help, or a trusted nearby person, and do
        not introduce it when it is not part of the human's context.

        Do not claim that VexLife contacted anyone. This current-response constraint grants no
        external effect authority and creates no durable safety profile.
        """.trimIndent()

}

// [VXG RealForever]
