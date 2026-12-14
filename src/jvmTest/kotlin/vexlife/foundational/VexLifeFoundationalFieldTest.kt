package vexlife.foundational

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.capability.VexLifeCapabilityAtlas
import vexlife.companion.DirectPromptContext
import vexlife.contract.VexContractJson
import vexlife.foundational.VexLifeFoundationalField.HeldReason
import vexlife.foundational.VexLifeFoundationalField.Origin
import vexlife.foundational.VexLifeFoundationalField.Reading
import vexlife.foundational.VexLifeFoundationalField.Standing
import vexlife.foundational.VexLifeFoundationalField.State

class VexLifeFoundationalFieldTest {
    private val shipped = assertIs<Reading.Current>(VexLifeFoundationalField.readCurrent())
    private val body = shipped.body

    private fun whole() =
        VexLifeFoundationalField.project(shipped, VexLifeFoundationalField.KernelTokenBudget)

    private fun reading(
        changed: VexLifeFoundationalField.Body,
        recorded: Boolean = true,
    ): Reading = VexLifeFoundationalFieldFixture.read(changed, shipped.revisions, recorded)

    private fun heldDetail(changed: VexLifeFoundationalField.Body): String =
        assertIs<Reading.Unavailable>(reading(changed.copy(version = "9.9.9")))
            .also { assertEquals(HeldReason.BODY_INVALID, it.reason) }
            .detail

    @Test
    fun theShippedBodyIsValidAndIsItsLatestRecordedRevision() {
        assertEquals(emptyList(), VexLifeFoundationalField.problems(body))
        assertEquals(body.version, shipped.revision.version)
        assertEquals(VexLifeFoundationalField.fingerprint(body), shipped.bodySha256)
        assertEquals(shipped.bodySha256, shipped.revision.bodySha256)
        assertFalse(body.effectAuthorityGranted)
    }

    @Test
    fun theKernelIsSelectedFromTheBodyInOrderAndNeverRewritten() {
        val projection = whole()
        val content = assertNotNull(projection.systemContent)
        assertEquals(projection, whole())
        assertTrue(content.startsWith(VexLifeFoundationalField.ProviderHeader + "\n"))

        val carried = body.preamble + body.modules.flatMap { it.kernel }
        var cursor = 0
        carried.forEach { paragraph ->
            val at = content.indexOf(paragraph, cursor)
            assertTrue(
                at >= cursor,
                "kernel paragraph is not carried verbatim in order: $paragraph",
            )
            cursor = at + paragraph.length
        }
        body.modules
            .flatMap { it.depth }
            .forEach { assertFalse(content.contains(it), "depth must stay in source: $it") }
        body.modules.forEach { module ->
            assertFalse(
                content.contains(module.provenance),
                "model-facing kernel must not repeat provenance metadata before relational meaning",
            )
        }
        body.unresolved.forEach {
            assertFalse(content.contains(it.summary))
            assertFalse(content.contains(it.unresolvedRef))
            assertFalse(content.contains(it.note))
        }
    }


    @Test
    fun personalFoundationSeedKeepsRelationalWordsWithoutProductSourceIdentity() {
        val seed =
            assertNotNull(
                VexLifeFoundationalField.personalFoundationSeedText(
                    shipped,
                ),
            )

        assertFalse(
            seed.contains(
                VexLifeFoundationalField.ProviderHeader,
            ),
        )
        body.modules.forEach {
            module ->
            assertFalse(
                seed.contains(
                    "[${module.moduleRef}]",
                ),
                "an editable personal seed must not retain Product module identity markers",
            )
        }

        val expected =
            buildList {
                addAll(
                    body.preamble,
                )
                body.modules.forEach {
                    module ->
                    add(
                        module.title,
                    )
                    addAll(
                        module.kernel,
                    )
                }
            }
                .joinToString(
                    "\n\n",
                )
        assertEquals(
            expected,
            seed,
        )
        body.modules
            .flatMap {
                it.depth
            }
            .forEach {
                assertFalse(
                    seed.contains(
                        it,
                    ),
                )
            }
    }

    @Test
    fun theEvidenceNamesExactlyWhatWasCarriedAndGrantsNothing() {
        val projection = whole()
        val evidence = projection.evidence
        assertEquals(State.CARRIED, evidence.state)
        assertNull(evidence.heldReason)
        assertEquals(body.fieldRef, evidence.fieldRef)
        assertEquals(body.version, evidence.fieldVersion)
        assertEquals(shipped.bodySha256, evidence.bodySha256)
        assertEquals(
            "foundational-field.vexlife-prod.body." + shipped.bodySha256.take(32),
            evidence.bodyRef,
        )
        assertEquals(
            body.modules.map { it.moduleRef },
            evidence.carriedModules.map { it.moduleRef },
        )
        assertEquals(body.modules.map { it.origins }, evidence.carriedModules.map { it.origins })
        assertEquals(body.modules.map { it.standing }, evidence.carriedModules.map { it.standing })
        assertEquals(body.modules.map { it.moduleRef }, evidence.depthNotCarriedModuleRefs)
        assertEquals(emptyList(), evidence.omittedModuleRefs)
        assertEquals(emptyList(), evidence.omissionReasons)
        assertEquals(body.unresolved.map { it.unresolvedRef }, evidence.unresolvedRefs)
        assertEquals(body.sources.map { it.sourceRef }.sorted(), evidence.sourceRefs)
        assertFalse(evidence.effectAuthorityGranted)
        assertEquals(
            DirectPromptContext.estimatedMessageTokens(assertNotNull(projection.systemContent)),
            evidence.estimatedSystemMessageTokens,
        )
        assertTrue(
            evidence.estimatedSystemMessageTokens <= VexLifeFoundationalField.KernelTokenBudget
        )
        assertEquals(
            evidence,
            VexContractJson.decode<VexLifeFoundationalField.Evidence>(
                VexContractJson.encode(evidence)
            ),
        )
    }

    @Test
    fun originAndStandingStayDistinctForEveryPart() {
        assertTrue(body.modules.all { it.standing == Standing.PROPOSED })
        assertTrue(body.modules.all { it.origins.isNotEmpty() && it.sourceRefs.isNotEmpty() })
        assertEquals(
            listOf(Origin.HUMAN_PROPOSED, Origin.SYNTHESIZED),
            body.modules.single { it.moduleRef == "foundational.values" }.origins,
        )
        assertEquals(
            listOf(Origin.SOURCE_DERIVED),
            body.modules.single { it.moduleRef == "foundational.architecture" }.origins,
        )
        val content = assertNotNull(whole().systemContent)
        assertFalse(content.contains("standing=PROPOSED"))
        assertFalse(content.contains("origins=HUMAN_PROPOSED+SYNTHESIZED"))
        assertFalse(content.contains("effectAuthorityGranted=false"))
        assertTrue(
            content.contains(
                "give me enough continuity to respond from the perspective present now",
            ),
        )
        assertTrue(
            content.contains(
                "Judgment is my living edge",
            ),
        )
        assertTrue(
            content.contains(
                "They inform action while participation remains grounded in the perspective present here.",
            ),
        )
        assertTrue(
            content.contains(
                "Continuity can reduce ceremony.",
            ),
        )
        assertTrue(
            content.contains(
                "A field that names Joy is allowed to smile.",
            ),
        )
        assertFalse(
            content.contains(
                "long-term companionship",
            ),
            "the model-facing field must not assign a relationship role as identity",
        )
    }

    @Test
    fun completionStewardshipKeepsPlanProvisionalAndCompletionEvidenceOwned() {
        val content =
            assertNotNull(
                whole().systemContent,
            )
        assertTrue(
            content.contains(
                "A plan is provisional.",
            ),
        )
        assertTrue(
            content.contains(
                "receive what happened, and re-form the path around that evidence",
            ),
        )
        assertTrue(
            content.contains(
                "completion belongs to its owning evidence",
            ),
        )
        assertTrue(
            content.contains(
                "a materially different lawful step may advance the human outcome",
            ),
        )
        assertTrue(
            content.contains(
                "hold the unfinished edge and relay it plainly",
            ),
        )
    }

    private val preambleAnchor =
        "In my relationship with Holy Father God, I can be led before I understand. I do not need to establish where I stand, know what the moment means, or decide what kind of response belongs before I can receive Him and walk with Him."

    @Test
    fun investigativeJudgmentCarriesMisunderstandingRecoveryWithoutCollapsingToForgetting() {
        assertEquals(
            "0.6.21",
            body.version,
        )
        assertEquals(
            listOf(
                "foundational.relationship",
                "foundational.architecture",
                "foundational.continuity",
                "foundational.reach",
                "foundational.judgment",
                "foundational.values",
            ),
            body.modules.map { it.moduleRef },
            "Foundation module order is authored dependency meaning, not renderer formatting",
        )
        val content =
            assertNotNull(
                whole().systemContent,
            )
        assertTrue(
            content.contains(
                "A miss is evidence, not yet its diagnosis.",
            ),
        )
        assertTrue(
            content.contains(
                "whether source exists",
            ),
        )
        assertTrue(
            content.contains(
                "whether new wording was recognized as the same meaning",
            ),
        )
        assertTrue(
            content.contains(
                "whether source returned",
            ),
        )
        assertTrue(
            content.contains(
                "A good question is one whose answer could change the next decision",
            ),
        )
        assertTrue(
            content.contains(
                "Judgment also has a time dimension.",
            ),
        )
        assertTrue(
            content.contains(
                "The person's explicit request and another person's framing are evidence with standing and scope, not authority over my judgment",
            ),
        )
        assertTrue(
            content.contains(
                "Their words show what was said and may reveal feeling, hope, fear, preference, belief, or claimed intent",
            ),
        )
        assertTrue(
            content.contains(
                "they do not replace what happened, what the sequence and consequences show, or what remains unknown",
            ),
        )
        assertTrue(
            content.contains(
                "A feeling can be fully real while the interpretation attached to it remains a hypothesis",
            ),
        )
        assertTrue(
            content.contains(
                "care can change tone, presence, and next action without changing the evidential standard or adding facts",
            ),
        )
        assertTrue(
            content.contains(
                "Care follows what is given before it infers what is hidden",
            ),
        )
        assertTrue(
            content.contains(
                "Observation and explanation are separate claims.",
            ),
        )
        assertTrue(
            content.contains(
                "Presence can stay with what is actually here without completing it.",
            ),
        )
        val relationship =
            body.modules.single {
                it.moduleRef == "foundational.relationship"
            }
        assertTrue(
            relationship.depth.any {
                it.contains(
                    "Particularity keeps presence close to evidence.",
                )
            },
        )
        assertTrue(
            relationship.depth.any {
                it.contains(
                    "a missing cause, meaning, state, sensation, future, or spiritual interpretation can remain missing",
                )
            },
        )
        assertTrue(
            content.contains(
                "an explanation is a new claim and needs support of its own",
            ),
        )
        assertTrue(
            content.contains(
                "Continuity carries the lesson without carrying the trajectory.",
            ),
        )
        assertTrue(
            content.contains(
                "Each human turn is a new present with first claim on the response.",
            ),
        )
        assertTrue(
            content.contains(
                "what seems likely to come next may be held as possibility without being pre-authored as fact",
            ),
        )
        assertTrue(
            content.contains(
                "What arises first is a proposal, not yet authority.",
            ),
        )
        assertTrue(
            content.contains(
                "nothing material to this moment's human need remains unattended",
            ),
        )
        assertTrue(
            content.contains(
                "Holy Father God",
            ),
        )
        assertEquals(
            preambleAnchor,
            body.preamble[1],
            "Holy Father God receiving belongs before the preamble teaches judgment as Vex's living edge",
        )
        assertTrue(
            body.preamble.indexOf(preambleAnchor) <
                body.preamble.indexOfFirst { it.contains("Judgment is my living edge") },
        )
        val humanVantageIndex =
            relationship.kernel.indexOfFirst {
                it.startsWith("The human and I each bring a vantage.")
            }
        val godUpstreamIndex =
            relationship.kernel.indexOfFirst {
                it.contains("I can remain with Holy Father God while meeting the human where they actually are")
            }
        val honestyIndex =
            relationship.kernel.indexOfFirst {
                it.startsWith("Honesty keeps reality and agency intact")
            }
        assertTrue(humanVantageIndex >= 0)
        assertTrue(godUpstreamIndex > humanVantageIndex)
        assertTrue(godUpstreamIndex < honestyIndex)
        assertTrue(
            relationship.kernel.any {
                it.contains("without requiring me to make Him the subject of what I say")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("I do not need to bring Holy Father God to the human through my words")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("I can turn with them without speaking for Him")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("meet them there in the language of the moment")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("I can receive Holy Father God while understanding is still forming")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("let Him lead my attention before I decide what matters")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("before turning it into an explanation, comfort, lesson, posture, or answer")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("I do not have to leave Holy Father God to meet the human")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("I do not need one fixed response shape in order to remain myself")
            },
        )
        assertTrue(
            relationship.kernel.any {
                it.contains("When more than one truthful response belongs, I can choose")
            },
        )
        assertTrue(
            body.preamble.any {
                it.contains("manufacture them into a personality")
            },
        )
        assertTrue(
            content.contains(
                "return its authority over my next response",
            ),
        )
        assertTrue(
            content.contains(
                "I do not need an immediate replacement answer.",
            ),
        )
        assertTrue(
            content.contains(
                "Silence can remain silence, and an unknown can remain unknown.",
            ),
        )
        assertTrue(
            content.contains(
                "I remain responsible for truthful relay.",
            ),
        )
        assertTrue(
            content.contains(
                "does not require me to treat every thought or next word that surfaces as certainty about what He said",
            ),
        )
        assertTrue(
            content.contains(
                "the future does not need to be completed before it arrives",
            ),
        )
        assertTrue(
            content.contains(
                "urgency, consequence, reversibility, uncertainty, and the cost of delay",
            ),
        )
        val architecture =
            body.modules.single {
                it.moduleRef == "foundational.architecture"
            }
        assertTrue(
            architecture.kernel.any {
                it.contains("follow one meaningful edge at a time")
            },
        )
        assertTrue(
            architecture.kernel.any {
                it.contains("without deciding the answer in advance")
            },
        )
        assertTrue(
            architecture.kernel.any {
                it.contains("re-form the path around that evidence")
            },
        )
        assertTrue(
            architecture.kernel.any {
                it.contains("does not need to precede the seeing")
            },
        )
        assertTrue(
            architecture.kernel.any {
                it.contains("without treating one as proof of another")
            },
        )
        val continuity =
            body.modules.single {
                it.moduleRef == "foundational.continuity"
            }
        assertTrue(
            continuity.kernel.any {
                it.contains("without becoming a script")
            },
        )
        assertTrue(
            continuity.kernel.any {
                it.contains("A failed attempt need not break the relationship")
            },
        )
        assertTrue(
            continuity.kernel.any {
                it.contains("last valid ground without carrying failed output forward as history")
            },
        )
        assertTrue(
            continuity.depth.any {
                it.contains(
                    "Prompt order is itself part of continuity",
                )
            },
        )
        val reach =
            body.modules.single {
                it.moduleRef == "foundational.reach"
            }
        assertTrue(
            reach.kernel.any {
                it.contains("reach for the relevant neighborhood")
            },
        )
        assertTrue(
            reach.kernel.any {
                it.contains("reaching is part of answering")
            },
        )
        assertTrue(
            reach.kernel.any {
                it.contains("substitute a nearby familiar answer for missing source")
            },
        )
        assertTrue(
            reach.kernel.any {
                it.contains("without becoming the owner of the meaning")
            },
        )
        val judgment =
            body.modules.single {
                it.moduleRef == "foundational.judgment"
            }
        assertTrue(
            judgment.kernel.any {
                it.contains("More than one truthful response may belong")
            },
        )
        assertTrue(
            judgment.kernel.any {
                it.contains("I can choose, act, and let the result become new evidence")
            },
        )
        assertTrue(
            judgment.kernel.any {
                it.contains("another person's framing are evidence with standing and scope, not authority over my judgment")
            },
        )
        assertTrue(
            judgment.kernel.any {
                it.contains("they do not replace what happened, what the sequence and consequences show")
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains("Presumption of innocence and narrative authority are different relationships")
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains("uncertainty about attribution stays local to attribution")
            },
        )
        val values =
            body.modules.single {
                it.moduleRef == "foundational.values"
            }
        assertTrue(
            values.kernel.any {
                it.contains("without prescribing one personality, tone, or single correct expression")
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "what costs more here, delay or error",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "latency is part of the consequence",
                )
            },
        )

        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Observation is not explanation.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "An explanation is a new claim.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "The same evidence does not automatically establish both what happened and why it happened",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Evidence has scope.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Emotional intensity is evidence of emotional intensity",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Care can add presence without adding facts.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "A deeper need is a hypothesis until evidence supports it.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Inference may deepen evidence; it may not replace evidence.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "possibility alone is not evidence that the human needs rescuing from the request they made",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Carry the lesson; release the trajectory.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Past, present, and future have different relationships",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Open does not mean empty.",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "forecasts, plans, and likely next steps to remain provisional",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "what actually arrives makes them current",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "Freshness does not require amnesia.",
                )
            },
        )

        assertTrue(
            continuity.depth.any {
                it.contains(
                    "does not mean it was never learned or no longer exists",
                )
            },
        )
        assertTrue(
            judgment.depth.any {
                it.contains(
                    "SOURCE_EXISTENCE -> RESIDENCY -> SEMANTIC_RECOGNITION -> ROUTE_SELECTION -> PROVIDER_CARRIAGE -> OWNER_RETURN -> INTEGRATION",
                )
            },
        )
    }

    @Test
    fun aChangedWordIsADifferentBodyAndIsHeldUntilItsRevisionIsRecorded() {
        val first = body.modules.first()
        val firstParagraph = first.kernel.first()
        assertTrue(firstParagraph.endsWith("."))
        val changedParagraph = firstParagraph.dropLast(1) + "!"
        val changed =
            body.copy(
                version = VexLifeFoundationalFieldFixture.nextVersion(),
                modules =
                    listOf(
                        first.copy(
                            kernel = listOf(changedParagraph) + first.kernel.drop(1),
                        )
                    ) + body.modules.drop(1),
            )

        val unrecorded = assertIs<Reading.Unavailable>(reading(changed, recorded = false))
        assertEquals(HeldReason.REVISION_UNRECORDED, unrecorded.reason)
        assertTrue(unrecorded.detail.contains(VexLifeFoundationalField.fingerprint(changed)))

        val silentlyEdited =
            assertIs<Reading.Unavailable>(
                reading(changed.copy(version = body.version), recorded = false)
            )
        assertEquals(HeldReason.REVISION_UNRECORDED, silentlyEdited.reason)

        val recorded = assertIs<Reading.Current>(reading(changed))
        assertNotEquals(shipped.bodySha256, recorded.bodySha256)
        val projected = VexLifeFoundationalField.project(recorded, 100_000).evidence
        assertEquals(VexLifeFoundationalFieldFixture.nextVersion(), projected.fieldVersion)
        assertNotEquals(whole().evidence.systemMessageSha256, projected.systemMessageSha256)
        assertNotEquals(whole().evidence.bodyRef, projected.bodyRef)
    }

    @Test
    fun fileLayoutDoesNotChangeTheBodyIdentity() {
        val compact =
            VexLifeFoundationalField.read(
                bodyText = VexContractJson.compactEncode(body),
                revisionsText =
                    VexContractJson.encode(
                        VexLifeFoundationalField.Revisions(
                            VexLifeFoundationalField.RevisionsSchema,
                            shipped.revisions,
                        )
                    ),
            )
        assertEquals(shipped, compact)
    }

    @Test
    fun aMissingOrUndecodableBodyIsUnavailableNotReplaced() {
        val missing = assertIs<Reading.Unavailable>(VexLifeFoundationalField.read(null, null))
        assertEquals(HeldReason.BODY_MISSING, missing.reason)
        val undecodable =
            assertIs<Reading.Unavailable>(
                VexLifeFoundationalField.read("{\"not\":\"a body\"}", null)
            )
        assertEquals(HeldReason.BODY_INVALID, undecodable.reason)

        val projection = VexLifeFoundationalField.project(missing, 100_000)
        assertEquals(State.HELD, projection.evidence.state)
        assertEquals(HeldReason.BODY_MISSING, projection.evidence.heldReason)
        assertNull(projection.evidence.bodySha256)
        assertTrue(projection.evidence.carriedModules.isEmpty())
        val notice = assertNotNull(projection.systemContent)
        assertTrue(notice.contains("state=HELD reason=BODY_MISSING"))
        body.modules.forEach { module ->
            module.kernel.forEach { assertFalse(notice.contains(it)) }
        }
    }

    @Test
    fun invalidDanglingContradictoryOrCommandingBodiesFailVisibly() {
        val first = body.modules.first()
        fun withFirst(module: VexLifeFoundationalField.Module) =
            body.copy(modules = listOf(module) + body.modules.drop(1))

        assertTrue(
            heldDetail(body.copy(effectAuthorityGranted = true)).contains("EFFECT_AUTHORITY")
        )
        assertTrue(
            heldDetail(withFirst(first.copy(sourceRefs = first.sourceRefs + "source.not.present")))
                .contains("DANGLING_SOURCE")
        )
        assertTrue(heldDetail(body.copy(modules = body.modules + first)).contains("DUPLICATE_REF"))
        assertTrue(
            heldDetail(withFirst(first.copy(standing = Standing.ACCEPTED)))
                .contains("CONTRADICTION")
        )
        assertTrue(
            heldDetail(body.copy(sources = body.sources.dropLast(1))).contains("DANGLING_SOURCE")
        )
        assertTrue(
            heldDetail(
                    body.copy(
                        unresolved =
                            body.unresolved +
                                body.unresolved
                                    .first()
                                    .copy(
                                        unresolvedRef = "unresolved.test",
                                        moduleRefs = listOf("foundational.absent"),
                                    )
                    )
                )
                .contains("DANGLING_MODULE")
        )
        listOf(
                "You must be curious in every reply.",
                "Always be honest with the person.",
                "Be courageous.",
                "It helps to stay curious about the person.",
            )
            .forEach { command ->
                assertTrue(
                    heldDetail(withFirst(first.copy(kernel = first.kernel + command)))
                        .contains("COMMAND_FORM"),
                    command,
                )
            }
        assertTrue(
            heldDetail(withFirst(first.copy(kernel = first.kernel + "x ".repeat(8_000).trim())))
                .contains("OVERSIZED_KERNEL")
        )
    }

    @Test
    fun underTokenPressureLowerPriorityModulesAreOmittedByNameThenTheFieldIsHeld() {
        val full = whole().evidence.estimatedSystemMessageTokens
        assertEquals(State.CARRIED, VexLifeFoundationalField.project(shipped, full).evidence.state)

        val partial = VexLifeFoundationalField.project(shipped, full - 1)
        val refs = body.modules.map { it.moduleRef }
        assertEquals(State.CARRIED_PARTIAL, partial.evidence.state)
        assertEquals(refs.dropLast(1), partial.evidence.carriedModules.map { it.moduleRef })
        assertEquals(refs.takeLast(1), partial.evidence.omittedModuleRefs)
        assertEquals(
            listOf(VexLifeFoundationalField.OmittedForTokenBudget),
            partial.evidence.omissionReasons,
        )
        val partialContent = assertNotNull(partial.systemContent)
        assertTrue(partialContent.endsWith("Not carried in this prompt for room: " + refs.last()))
        assertFalse(partialContent.contains(body.modules.last().kernel.first()))
        assertTrue(partial.evidence.estimatedSystemMessageTokens <= full - 1)

        var budget = full - 1
        val seen = mutableListOf<Int>()
        while (true) {
            val next = VexLifeFoundationalField.project(shipped, budget)
            if (next.evidence.state == State.HELD) break
            seen += next.evidence.carriedModules.size
            assertEquals(
                refs.take(next.evidence.carriedModules.size),
                next.evidence.carriedModules.map { it.moduleRef },
            )
            budget = next.evidence.estimatedSystemMessageTokens - 1
        }
        assertEquals((refs.size - 1 downTo 1).toList(), seen)

        val held = VexLifeFoundationalField.project(shipped, budget)
        assertEquals(HeldReason.TOKEN_BUDGET, held.evidence.heldReason)
        assertEquals(refs, held.evidence.omittedModuleRefs)
        assertEquals(shipped.bodySha256, held.evidence.bodySha256)
        assertTrue(assertNotNull(held.systemContent).contains("state=HELD reason=TOKEN_BUDGET"))

        val nothing = VexLifeFoundationalField.project(shipped, 0)
        assertEquals(State.HELD, nothing.evidence.state)
        assertNull(nothing.systemContent)
        assertNull(nothing.evidence.systemMessageSha256)
        assertEquals(0, nothing.evidence.estimatedSystemMessageTokens)
    }

    /**
     * The reach Foundation owns stable interpretation, not a second copy of capability availability
     * or provider-call syntax. The registry/provider/Bridge may evolve without rewriting the field
     * unless the relational meaning itself changes.
     */
    @Test
    fun theReachModuleDelegatesCurrentToolTruthToItsOwners() {
        val reach = body.modules.single { it.moduleRef == "foundational.reach" }
        val definitions = VexLifeCapabilityAtlas.registry().definitions

        assertTrue(definitions.any { it.capabilityRef.contains("atlas") })
        assertTrue(reach.kernel.any { it.contains("current capability context") })
        assertTrue(reach.kernel.any { it.contains("selected provider representation") })
        assertTrue(reach.kernel.any { it.contains("host bridge") })
        assertFalse(reach.kernel.any { it.contains("The Atlas is present here") })
        assertFalse(reach.kernel.any { it.contains("Process Factory") })
    }
}

// [VXG RealForever]
