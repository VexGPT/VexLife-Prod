package vexlife.capability

import vexlife.continuity.VexLifeWorkingFocus

/**
 * Model-facing proposal relationship for the existing Working Focus owner.
 *
 * The model may shape only bounded work meaning. Lineage, thread, Conversation/source bindings,
 * durable currentness and every Working Focus effect remain host/owner-bound. A returned proposal is
 * not current Working Focus: DirectCompanionTurn may currentize only the last accepted proposal after
 * the human turn's Conversation response/head is durably complete.
 */
object VexLifeWorkingFocusDefinitions {
    const val CapabilityRef =
        "capability.vexlife.working-focus.proposal"

    const val Handle =
        "focus"

    const val ResourceRef =
        "resource.vexlife-prod.working-focus.proposal"

    const val EffectClass =
        "POST_TURN_WORKING_FOCUS_PROPOSAL"

    sealed interface Proposal {
        val proposalRef: String

        data class Hold(
            override val proposalRef: String,
            val objective: String,
            val currentQuestionOrNull: String?,
            val nextProbeOrNull: String?,
            val replaceCurrent: Boolean,
        ) : Proposal {
            init {
                VexLifeWorkingFocusDefinitions.requireCompactText(
                    objective,
                    "objective",
                )
                currentQuestionOrNull?.let {
                    VexLifeWorkingFocusDefinitions.requireCompactText(
                        it,
                        "currentQuestion",
                    )
                }
                nextProbeOrNull?.let {
                    VexLifeWorkingFocusDefinitions.requireCompactText(
                        it,
                        "nextProbe",
                    )
                }
            }
        }

        data class Clear(
            override val proposalRef: String,
        ) : Proposal
    }

    val Definitions =
        listOf(
            VexLifeCapabilityAtlas.Definition(
                capabilityRef =
                    CapabilityRef,
                handle =
                    Handle,
                purpose =
                    "Propose bounded non-semantic Working Focus for later turns, or clear current focus, without changing prompt state inside this human turn.",
                defaultStage =
                    VexLifeCapabilityAtlas.Stage.EXECUTABLE,
                roleRefs =
                    listOf(
                        VexLifeCapabilityAtlas.CompanionRoleRef,
                    ),
                platformRefs =
                    listOf(
                        VexLifeCapabilityAtlas.MacPlatformRef,
                    ),
                permissionRef =
                    VexLifeCapabilityAtlas.PermissionNone,
                resourceRef =
                    ResourceRef,
                effectClass =
                    EffectClass,
                resourceClass =
                    "CURRENT_CONVERSATION_TURN_AND_WORKING_FOCUS_OWNER",
                modelParticipationClass =
                    "REQUEST_RETURN_POST_TURN_PROPOSAL",
                sourcePath =
                    "src/jvmMain/kotlin/vexlife/companion/DirectWorkingFocusProposal.kt",
                priority =
                    45,
                actions =
                    listOf(
                        VexLifeCapabilityAtlas.Action(
                            action =
                                "hold",
                            purpose =
                                "Propose the compact work objective that should survive later turns. The proposal may become current only after this human turn completes; it is not semantic Memory.",
                            arguments =
                                listOf(
                                    VexLifeCapabilityAtlas.Argument(
                                        name =
                                            "objective",
                                        schema =
                                            VexLifeCapabilityAtlas.ValueSchema(
                                                "string",
                                            ),
                                        required =
                                            true,
                                        meaning =
                                            "Compact current work objective grounded in the human task and returned evidence.",
                                    ),
                                    VexLifeCapabilityAtlas.Argument(
                                        name =
                                            "currentQuestion",
                                        schema =
                                            VexLifeCapabilityAtlas.ValueSchema(
                                                "string",
                                            ),
                                        required =
                                            false,
                                        meaning =
                                            "Optional unresolved question that still matters to the current objective.",
                                    ),
                                    VexLifeCapabilityAtlas.Argument(
                                        name =
                                            "nextProbe",
                                        schema =
                                            VexLifeCapabilityAtlas.ValueSchema(
                                                "string",
                                            ),
                                        required =
                                            false,
                                        meaning =
                                            "Optional next concrete probe or action boundary for the current objective.",
                                    ),
                                    VexLifeCapabilityAtlas.Argument(
                                        name =
                                            "replaceCurrent",
                                        schema =
                                            VexLifeCapabilityAtlas.ValueSchema(
                                                "boolean",
                                            ),
                                        required =
                                            false,
                                        meaning =
                                            "True only when the human has moved to different work and the current Working Focus identity should be replaced. False/omitted updates the current ACTIVE focus when one exists.",
                                    ),
                                ),
                            exampleArguments =
                                """{"objective":"<current work objective from the human task>"}""",
                            returns =
                                "Typed proposal receipt only. It performs no Working Focus mutation inside the provider turn; later owner-current Working Focus is the proof of currentization.",
                        ),
                        VexLifeCapabilityAtlas.Action(
                            action =
                                "clear",
                            purpose =
                                "Propose clearing the current ACTIVE Working Focus after this human turn completes because the work is genuinely complete or abandoned.",
                            arguments =
                                emptyList(),
                            exampleArguments =
                                "{}",
                            returns =
                                "Typed clear-proposal receipt only. Current focus is unchanged until post-turn owner currentization succeeds.",
                        ),
                    ),
            ),
        )

    private fun requireCompactText(
        value: String,
        label: String,
    ) {
        require(
            value.isNotBlank() &&
                value.length <=
                VexLifeWorkingFocus.MaximumTextCharacters &&
                value.none {
                    it ==
                        '\u0000'
                },
        ) {
            "$label must be bounded non-empty Working Focus text"
        }
    }
}

// [VXG RealForever]
