package vexlife.companion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.contract.VexContractJson

class DirectTurnEpilogueTest {
    private fun salience(
        lesson: String? =
            "Keep the person's current correction distinct from the older assumption.",
    ): VexLifeConsiderationContract.Salience =
        VexLifeConsiderationContract.Salience(
            selfAttributedVantage =
                VexLifeConsiderationContract.SelfAttributedVantage(
                    feltImportance =
                        VexLifeConsiderationContract.Level.HIGH,
                    feltUncertainty =
                        VexLifeConsiderationContract.Level.LOW,
                    feltRelationshipShift =
                        VexLifeConsiderationContract.RelationshipShift.CORRECTION,
                    feltNeedToReturn =
                        VexLifeConsiderationContract.ReturnNeed.MAYBE,
                ),
            continuitySignals =
                VexLifeConsiderationContract.ContinuitySignals(
                    olderSharedContextWasNeeded = true,
                    currentExternalTruthWasNeeded = false,
                    humanCorrectionObserved = true,
                    explicitHumanMemoryIntent = false,
                    futureUsefulness =
                        VexLifeConsiderationContract.Level.HIGH,
                    unresolvedOpenLoop = false,
                ),
            memoryCandidate =
                VexLifeConsiderationContract.MemoryCandidate(
                    disposition =
                        VexLifeConsiderationContract.MemoryCandidateDisposition.NONE,
                ),
            responseBoundLesson = lesson,
        )

    @Test
    fun providerPromptCarriesOnlyExactRequestFinalAnswerAndBoundedContract() {
        val messages =
            DirectTurnEpilogue.providerMessages(
                exactHumanRequest =
                    "Please keep the current correction separate from the older assumption.",
                exactFinalAnswer =
                    "The correction is current; the older assumption remains historical context only.",
            )

        assertEquals(
            listOf(
                "system",
                "user",
            ),
            messages.map(
                CompanionProviderMessage::role,
            ),
        )
        assertTrue(
            messages.first()
                .content
                .contains(
                    VexLifeConsiderationContract.SalienceSchema,
                ),
        )
        assertTrue(
            messages.first()
                .content
                .contains(
                    "Do not reveal, quote, summarize, or reconstruct hidden chain-of-thought",
                ),
        )
        assertTrue(
            messages.last()
                .content
                .contains(
                    "Please keep the current correction separate from the older assumption.",
                ),
        )
        assertTrue(
            messages.last()
                .content
                .contains(
                    "The correction is current; the older assumption remains historical context only.",
                ),
        )
        assertFalse(
            messages.last()
                .content
                .contains(
                    "reasoning_content",
                ),
        )
    }

    @Test
    fun strictV2SalienceParsesWithoutGrantingAuthority() {
        val parsed =
            assertNotNull(
                DirectTurnEpilogue.parseSalienceOrNull(
                    VexContractJson.compactEncode(
                        salience(),
                    ),
                ),
            )

        assertEquals(
            "Keep the person's current correction distinct from the older assumption.",
            parsed.responseBoundLesson,
        )
        assertFalse(
            parsed.rawReasoningPersisted,
        )
        assertFalse(
            parsed.factAuthorityGranted,
        )
        assertFalse(
            parsed.semanticAcceptanceGranted,
        )
        assertFalse(
            parsed.memoryWriteAuthorityGranted,
        )
    }

    @Test
    fun malformedFencedLegacyOrAuthorityGrantIsDiscarded() {
        val valid =
            VexContractJson.compactEncode(
                salience(),
            )
        assertNull(
            DirectTurnEpilogue.parseSalienceOrNull(
                "~~~json\n$valid\n~~~"
                    .replace(
                        "~~~",
                        "```",
                    ),
            ),
        )
        assertNull(
            DirectTurnEpilogue.parseSalienceOrNull(
                VexContractJson.compactEncode(
                    salience(
                        lesson = null,
                    )
                        .copy(
                            schemaVersion =
                                VexLifeConsiderationContract.LegacySalienceSchema,
                        ),
                ),
            ),
        )
        assertNull(
            DirectTurnEpilogue.parseSalienceOrNull(
                VexContractJson.compactEncode(
                    salience()
                        .copy(
                            factAuthorityGranted = true,
                        ),
                ),
            ),
        )
    }
}

// [VXG RealForever]
