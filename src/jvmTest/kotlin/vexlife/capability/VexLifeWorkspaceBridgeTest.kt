package vexlife.capability

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import vexlife.logging.VexLogger
import vexlife.sources.VexLifeLocalSourcesFamily
import vexlife.workspace.VexLifeWorkspaceEffectsFamily

class VexLifeWorkspaceBridgeTest {
    private val sourceRef =
        VexLifeLocalSourcesFamily.sourceRefForSha256(
            "a".repeat(
                64,
            ),
        )

    private val grantRef =
        VexLifeWorkspaceEffectsFamily.GrantRefPrefix +
            "b".repeat(
                64,
            )

    private companion object {
        const val PrivateWorkspaceBody =
            "PRIVATE-WORKSPACE-BODY-DO-NOT-RETURN"
    }

    private fun parsed(
        content: String = PrivateWorkspaceBody,
    ): VexLifeCapabilityRequest.Parsed =
        requireNotNull(
            VexLifeCapabilityRequest.parseOrNull(
                """
                VEXLIFE_CAPABILITY_REQUEST/v1
                {"capability":"workspace","action":"write","arguments":{"source":"$sourceRef","path":"hello.txt","content":"$content"}}
                """.trimIndent(),
            ),
        )

    private fun parsedExpression(
        capability: String,
        action: String,
        arguments: String,
    ): VexLifeCapabilityRequest.Parsed =
        requireNotNull(
            VexLifeCapabilityRequest.parseOrNull(
                VexLifeCapabilityRequest.RequestHeader +
                    "\n" +
                    "{\"capability\":\"" +
                    capability +
                    "\",\"action\":\"" +
                    action +
                    "\",\"arguments\":" +
                    arguments +
                    "}",
            ),
        )

    private fun performExpression(
        capability: String,
        action: String,
        arguments: String,
        available: Set<String>,
        onWrite: (
            operationRef: String,
            observedSourceRef: String,
            relativePath: String,
            writtenContent: String,
            expectedPriorSha256: String?,
        ) -> VexLifeWorkspaceWrite.Outcome,
    ): VexLifeCapabilityBridge.Exchange =
        VexLifeCapabilityBridge.perform(
            parsed =
                parsedExpression(
                    capability = capability,
                    action = action,
                    arguments = arguments,
                ),
            admission =
                admission(
                    available,
                ),
            ownerBindings =
                VexLifeCapabilityBridge.OwnerBindings(
                    writeWorkspace = {
                        _,
                        operationRef,
                        observedSourceRef,
                        relativePath,
                        writtenContent,
                        expectedPriorSha256,
                        ->
                        onWrite(
                            operationRef,
                            observedSourceRef,
                            relativePath,
                            writtenContent,
                            expectedPriorSha256,
                        )
                    },
                ),
            estimateTokens = {
                value ->
                maxOf(
                    1,
                    (
                        value.length +
                            3
                    ) /
                        4,
                )
            },
        )

    private fun receipt(
        operationRef: String,
        disposition: String,
    ) =
        VexLifeWorkspaceWrite.Receipt(
            schemaVersion =
                VexLifeWorkspaceWrite.ReceiptSchema,
            receiptRef =
                VexLifeWorkspaceWrite.ReceiptRefPrefix +
                    "c".repeat(
                        64,
                    ),
            intentRef =
                VexLifeWorkspaceWrite.IntentRefPrefix +
                    "d".repeat(
                        64,
                    ),
            operationRef =
                operationRef,
            grantRef =
                grantRef,
            sourceRef =
                sourceRef,
            relativePath =
                "hello.txt",
            priorSha256 =
                null,
            newSha256 =
                "e".repeat(
                    64,
                ),
            bytes =
                6,
            disposition =
                disposition,
            completedAt =
                "2026-11-25T03:20:00Z",
            externalEffectsExecuted =
                true,
            effectAuthorityGranted =
                true,
        )

    private fun admission(
        available: Set<String> =
            setOf(
                VexLifeWorkspaceEffectDefinitions.WriteRef,
            ),
        readSession: VexLifeCapabilityBridge.TurnReadSession =
            VexLifeCapabilityBridge.TurnReadSession(),
    ) =
        VexLifeCapabilityBridge.Admission(
            productHome =
                Files.createTempDirectory(
                    "vexlife-workspace-bridge-",
                ),
            availableCapabilityRefs =
                available,
            requestNumber =
                1,
            tokensAvailable =
                10_000,
            requestEventHash =
                "f".repeat(
                    64,
                ),
            readSession =
                readSession,
        )

    private fun perform(
        outcome: (
            operationRef: String,
        ) -> VexLifeWorkspaceWrite.Outcome,
    ): VexLifeCapabilityBridge.Exchange {
        var observedOperationRef: String? =
            null
        val exchange =
            VexLifeCapabilityBridge.perform(
                parsed =
                    parsed(),
                admission =
                    admission(),
                ownerBindings =
                    VexLifeCapabilityBridge.OwnerBindings(
                        writeWorkspace = {
                            _,
                            operationRef,
                            observedSourceRef,
                            relativePath,
                            writtenContent,
                            expectedPriorSha256,
                            ->
                            assertEquals(
                                sourceRef,
                                observedSourceRef,
                            )
                            assertEquals(
                                "hello.txt",
                                relativePath,
                            )
                            assertEquals(
                                PrivateWorkspaceBody,
                                writtenContent,
                            )
                            assertEquals(
                                null,
                                expectedPriorSha256,
                            )
                            observedOperationRef =
                                operationRef
                            outcome(
                                operationRef,
                            )
                        },
                    ),
                estimateTokens = {
                    value ->
                    maxOf(
                        1,
                        (
                            value.length +
                                3
                        ) /
                            4,
                    )
                },
            )
        assertNotNull(
            observedOperationRef,
        )
        return exchange
    }

    @Test
    fun verifiedFreshWriteReportsEffectNowWithoutReturningPrivateContent() {
        val exchange =
            perform {
                operationRef ->
                VexLifeWorkspaceWrite.Outcome.Completed(
                    receipt =
                        receipt(
                            operationRef,
                            VexLifeWorkspaceWrite.DispositionCreated,
                        ),
                    effectPerformedNow =
                        true,
                    currentEffectAuthority =
                        true,
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.RETURNED,
            exchange.entry.state,
        )
        assertTrue(
            exchange.entry.externalEffectsExecuted,
        )
        assertTrue(
            exchange.entry.effectAuthorityGranted,
        )
        assertFalse(
            exchange.entry.externalEffectMayHaveExecuted,
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                PrivateWorkspaceBody,
            ),
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                VexLifeWorkspaceWrite.DispositionCreated,
            ),
        )

        val trace =
            VexLifeCapabilityBridge.trace(
                listOf(
                    exchange.entry,
                ),
            )
        assertTrue(
            trace.effectAuthorityGranted,
        )
        assertFalse(
            trace.rawResultContentPersisted,
        )
    }

    @Test
    fun recoveredReceiptReportsNoNewEffectAndNoRenewedAuthority() {
        val exchange =
            perform {
                operationRef ->
                VexLifeWorkspaceWrite.Outcome.Completed(
                    receipt =
                        receipt(
                            operationRef,
                            VexLifeWorkspaceWrite.DispositionRecovered,
                        ),
                    effectPerformedNow =
                        false,
                    currentEffectAuthority =
                        false,
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.RETURNED,
            exchange.entry.state,
        )
        assertFalse(
            exchange.entry.externalEffectsExecuted,
        )
        assertFalse(
            exchange.entry.effectAuthorityGranted,
        )
        assertFalse(
            exchange.entry.externalEffectMayHaveExecuted,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "recovered without another write",
            ),
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "\"effectPerformedNow\":\"false\"",
            ),
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "\"currentEffectAuthority\":\"false\"",
            ),
        )

        assertFalse(
            VexLifeCapabilityBridge.trace(
                listOf(
                    exchange.entry,
                ),
            )
                .effectAuthorityGranted,
        )
    }

    @Test
    fun uncertainAttemptStaysUncertainAndRequiresSameIntentRecovery() {
        val exchange =
            perform {
                _ ->
                VexLifeWorkspaceWrite.Outcome.UnknownAfterAttempt(
                    intentRef =
                        VexLifeWorkspaceWrite.IntentRefPrefix +
                            "d".repeat(
                                64,
                            ),
                    reason =
                        "receipt persistence interrupted",
                    observedSha256 =
                        null,
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.FAILED,
            exchange.entry.state,
        )
        assertFalse(
            exchange.entry.externalEffectsExecuted,
        )
        assertFalse(
            exchange.entry.effectAuthorityGranted,
        )
        assertTrue(
            exchange.entry.externalEffectMayHaveExecuted,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "same exact workspace write",
            ),
        )
    }

    @Test
    fun observedVersionIsBoundByTheBodyWithoutAModelShaArgument() {
        val readSession =
            VexLifeCapabilityBridge.TurnReadSession()
        val observedSha =
            "a".repeat(
                64,
            )
        readSession.rememberWorkspaceObservation(
            sourceRef =
                sourceRef,
            relativePath =
                "hello.txt",
            observedSha256 =
                observedSha,
        )

        val exchange =
            VexLifeCapabilityBridge.perform(
                parsed =
                    parsed(
                        "replacement body",
                    ),
                admission =
                    admission(
                        readSession =
                            readSession,
                    ),
                ownerBindings =
                    VexLifeCapabilityBridge.OwnerBindings(
                        writeWorkspace = {
                            _,
                            operationRef,
                            observedSourceRef,
                            relativePath,
                            writtenContent,
                            expectedPriorSha256,
                            ->
                            assertEquals(
                                sourceRef,
                                observedSourceRef,
                            )
                            assertEquals(
                                "hello.txt",
                                relativePath,
                            )
                            assertEquals(
                                "replacement body",
                                writtenContent,
                            )
                            assertEquals(
                                observedSha,
                                expectedPriorSha256,
                                "the body must carry the observed version into the owner without a model checksum argument",
                            )
                            VexLifeWorkspaceWrite.Outcome.Completed(
                                receipt =
                                    receipt(
                                        operationRef,
                                        VexLifeWorkspaceWrite.DispositionReplaced,
                                    )
                                        .copy(
                                            priorSha256 =
                                                observedSha,
                                        ),
                                effectPerformedNow =
                                    true,
                                currentEffectAuthority =
                                    true,
                            )
                        },
                    ),
                estimateTokens = {
                    value ->
                    maxOf(
                        1,
                        (
                            value.length +
                                3
                        ) /
                                4,
                    )
                },
            )

        assertEquals(
            VexLifeCapabilityBridge.ResultState.RETURNED,
            exchange.entry.state,
        )
        assertFalse(
            exchange.assistantMessage.content.contains(
                "expectedSha256",
            ),
        )
    }

    @Test
    fun staleBodyObservationIsDroppedAndRequiresReobservation() {
        val readSession =
            VexLifeCapabilityBridge.TurnReadSession()
        val observedSha =
            "a".repeat(
                64,
            )
        readSession.rememberWorkspaceObservation(
            sourceRef =
                sourceRef,
            relativePath =
                "hello.txt",
            observedSha256 =
                observedSha,
        )

        val exchange =
            VexLifeCapabilityBridge.perform(
                parsed =
                    parsed(
                        "replacement body",
                    ),
                admission =
                    admission(
                        readSession =
                            readSession,
                    ),
                ownerBindings =
                    VexLifeCapabilityBridge.OwnerBindings(
                        writeWorkspace = {
                            _,
                            _,
                            _,
                            _,
                            _,
                            expectedPriorSha256,
                            ->
                            assertEquals(
                                observedSha,
                                expectedPriorSha256,
                            )
                            VexLifeWorkspaceWrite.Outcome.Refused(
                                reason =
                                    VexLifeWorkspaceWrite.RefusedStaleExpectation,
                                observedSha256 =
                                    "b".repeat(
                                        64,
                                    ),
                            )
                        },
                    ),
                estimateTokens = {
                    value ->
                    maxOf(
                        1,
                        (
                            value.length +
                                3
                        ) /
                                4,
                    )
                },
            )

        assertEquals(
            VexLifeCapabilityBridge.ResultState.REFUSED,
            exchange.entry.state,
        )
        assertEquals(
            null,
            readSession.workspaceObservation(
                sourceRef =
                    sourceRef,
                relativePath =
                    "hello.txt",
            ),
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "Re-read that exact path",
            ),
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                "workspace.write.expectedSha256",
            ),
        )
    }

    @Test
    fun rejectedWriteChronologyKeepsTechnicalReasonWithoutPrivateBody() {
        VexLogger.capturing {
            records ->
            val exchange =
                perform {
                    _ ->
                    VexLifeWorkspaceWrite.Outcome.Refused(
                        VexLifeWorkspaceWrite.RefusedParentMissing,
                    )
                }

            assertEquals(
                VexLifeCapabilityBridge.ResultState.REFUSED,
                exchange.entry.state,
            )

            val request =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityRequestObserved.wire
                }
            assertEquals(
                "workspace",
                request.refs["handle"],
            )
            assertEquals(
                "write",
                request.refs["action"],
            )
            assertEquals(
                "content,path,source",
                request.refs["argumentKeys"],
            )
            assertEquals(
                "true",
                request.refs["headerAtCanonicalPrefix"],
            )
            assertEquals(
                64,
                assertNotNull(
                    request.refs["controlSha256"],
                )
                    .length,
            )
            assertEquals(
                null,
                request.detail,
            )

            val result =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityResultReturned.wire
                }
            assertEquals(
                "REFUSED",
                result.refs["state"],
            )
            assertEquals(
                VexLifeWorkspaceWrite.RefusedParentMissing,
                result.detail,
            )
            assertFalse(
                result.detail?.contains(
                    PrivateWorkspaceBody,
                ) ==
                    true,
            )
        }
    }

    @Test
    fun malformedControlChronologyKeepsParserReasonWithoutProviderText() {
        val malformed =
            requireNotNull(
                VexLifeCapabilityRequest.parseOrNull(
                    """
                    VEXLIFE_CAPABILITY_REQUEST/v1
                    {"capability":"workspace","arguments":{}}
                    """.trimIndent(),
                ),
            )
        assertTrue(
            malformed is
                VexLifeCapabilityRequest.Parsed.Malformed,
        )

        VexLogger.capturing {
            records ->
            val exchange =
                VexLifeCapabilityBridge.perform(
                    parsed =
                        malformed,
                    admission =
                        admission(),
                    estimateTokens = {
                        value ->
                        maxOf(
                            1,
                            (
                                value.length +
                                    3
                            ) /
                                4,
                        )
                    },
                )

            assertEquals(
                VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
                exchange.entry.state,
            )

            val request =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityRequestObserved.wire
                }
            assertEquals(
                "unreadable",
                request.refs["handle"],
            )
            assertEquals(
                "unreadable",
                request.refs["action"],
            )
            assertEquals(
                "true",
                request.refs["headerAtCanonicalPrefix"],
            )
            assertTrue(
                assertNotNull(
                    request.detail,
                )
                    .contains(
                        "missing \"action\"",
                    ),
            )
            assertFalse(
                request.detail?.contains(
                    """{"capability":"workspace","arguments":{}}""",
                ) ==
                    true,
            )

            val result =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityResultReturned.wire
                }
            assertEquals(
                "INVALID_REQUEST",
                result.refs["state"],
            )
            assertTrue(
                assertNotNull(
                    result.detail,
                )
                    .contains(
                        "missing \"action\"",
                    ),
            )
        }
    }

    @Test
    fun embeddedWorkspaceWriteExpressionRecoversToCanonicalWrite() {
        VexLogger.capturing {
            records ->
            val exchange =
                performExpression(
                    capability = "workspace-write",
                    action = "create",
                    arguments =
                        """{"source":"$sourceRef","path":"hello.txt","content":"$PrivateWorkspaceBody"}""",
                    available =
                        setOf(
                            VexLifeWorkspaceEffectDefinitions.WriteRef,
                        ),
                ) {
                    operationRef,
                    observedSourceRef,
                    relativePath,
                    writtenContent,
                    expectedPriorSha256,
                    ->
                    assertEquals(
                        sourceRef,
                        observedSourceRef,
                    )
                    assertEquals(
                        "hello.txt",
                        relativePath,
                    )
                    assertEquals(
                        PrivateWorkspaceBody,
                        writtenContent,
                    )
                    assertEquals(
                        null,
                        expectedPriorSha256,
                    )
                    VexLifeWorkspaceWrite.Outcome.Completed(
                        receipt =
                            receipt(
                                operationRef,
                                VexLifeWorkspaceWrite.DispositionCreated,
                            ),
                        effectPerformedNow =
                            true,
                        currentEffectAuthority =
                            true,
                    )
                }

            assertEquals(
                VexLifeCapabilityBridge.ResultState.RETURNED,
                exchange.entry.state,
            )
            assertEquals(
                "workspace",
                exchange.entry.handle,
            )
            assertEquals(
                "write",
                exchange.entry.action,
            )
            assertTrue(
                exchange.assistantMessage.content.contains(
                    """"capability":"workspace"""",
                ),
            )
            assertTrue(
                exchange.assistantMessage.content.contains(
                    """"action":"write"""",
                ),
            )
            assertTrue(
                exchange.resultMessage.content.contains(
                    """"requestResolution":"EMBEDDED_CANONICAL_RELATIONSHIP"""",
                ),
            )
            assertTrue(
                exchange.resultMessage.content.contains(
                    """"canonicalRelationship":"workspace.write"""",
                ),
            )

            val request =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityRequestObserved.wire
                }
            assertEquals(
                "workspace-write",
                request.refs["observedHandle"],
            )
            assertEquals(
                "create",
                request.refs["observedAction"],
            )
            assertEquals(
                "workspace.write",
                request.refs["canonicalRelationship"],
            )
            assertEquals(
                "EMBEDDED_CANONICAL_RELATIONSHIP",
                request.refs["requestResolution"],
            )
        }
    }

    @Test
    fun sameWorkspaceScopeVerbDriftReturnsCandidateWithoutPerformingEffect() {
        var ownerCalled =
            false
        val exchange =
            performExpression(
                capability = "workspace",
                action = "create",
                arguments =
                    """{"source":"$sourceRef","path":"hello.txt","content":"$PrivateWorkspaceBody"}""",
                available =
                    setOf(
                        VexLifeWorkspaceEffectDefinitions.WriteRef,
                    ),
            ) {
                _,
                _,
                _,
                _,
                _,
                ->
                ownerCalled =
                    true
                error(
                    "same-scope verb drift must be corrected before effect execution",
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
            exchange.entry.state,
        )
        assertFalse(
            ownerCalled,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "workspace.write",
            ),
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                """"requestResolution":""",
            ),
        )
    }

    @Test
    fun invalidWorkspaceCheckPathReturnsInvalidRequestBeforeOwnerRuns() {
        var ownerCalled =
            false
        val exchange =
            VexLifeCapabilityBridge.perform(
                parsed =
                    parsedExpression(
                        capability =
                            VexLifeWorkspaceCheckDefinitions.Handle,
                        action =
                            "check",
                        arguments =
                            """{"source":"$sourceRef","path":"./Main.java"}""",
                    ),
                admission =
                    admission(
                        setOf(
                            VexLifeWorkspaceCheckDefinitions.CapabilityRef,
                        ),
                    ),
                ownerBindings =
                    VexLifeCapabilityBridge.OwnerBindings(
                        checkWorkspace = {
                            _,
                            _,
                            _,
                            _,
                            ->
                            ownerCalled =
                                true
                            error(
                                "invalid typed check must not reach owner",
                            )
                        },
                    ),
                estimateTokens = {
                    value ->
                    maxOf(
                        1,
                        (
                            value.length +
                                3
                        ) /
                            4,
                    )
                },
            )

        assertEquals(
            VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
            exchange.entry.state,
        )
        assertFalse(
            ownerCalled,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "outside the admitted typed text-check request",
            ),
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                "OWNER_EXCEPTION",
            ),
        )
    }

    @Test
    fun ownerExceptionChronologyKeepsOnlyTheExceptionClass() {
        val privateOwnerMessage =
            "PRIVATE-OWNER-DETAIL-" +
                PrivateWorkspaceBody

        VexLogger.capturing {
            records ->
            val exchange =
                performExpression(
                    capability = "workspace",
                    action = "write",
                    arguments =
                        """{"source":"$sourceRef","path":"hello.txt","content":"$PrivateWorkspaceBody"}""",
                    available =
                        setOf(
                            VexLifeWorkspaceEffectDefinitions.WriteRef,
                        ),
                ) {
                    _,
                    _,
                    _,
                    _,
                    _,
                    ->
                    throw IllegalStateException(
                        privateOwnerMessage,
                    )
                }

            assertEquals(
                VexLifeCapabilityBridge.ResultState.FAILED,
                exchange.entry.state,
            )
            assertTrue(
                exchange.resultMessage.content.contains(
                    privateOwnerMessage,
                ),
            )

            val result =
                records.single {
                    it.fact ==
                        VexLogger.Fact.CapabilityResultReturned.wire
                }
            assertEquals(
                "OWNER_EXCEPTION:IllegalStateException",
                result.detail,
            )
            assertFalse(
                result.detail?.contains(
                    privateOwnerMessage,
                ) ==
                    true,
            )
        }
    }

    @Test
    fun crossScopeWriteIsNeverRecoveredIntoWorkspaceEffect() {
        var ownerCalled =
            false
        val exchange =
            performExpression(
                capability = "sources",
                action = "write",
                arguments =
                    """{"source":"$sourceRef","path":"hello.txt","content":"$PrivateWorkspaceBody"}""",
                available =
                    setOf(
                        VexLifeReachDefinitions.LocalSourceRef,
                        VexLifeWorkspaceEffectDefinitions.WriteRef,
                    ),
            ) {
                _,
                _,
                _,
                _,
                _,
                ->
                ownerCalled =
                    true
                error(
                    "cross-scope write must not reach the effect owner",
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
            exchange.entry.state,
        )
        assertEquals(
            "sources",
            exchange.entry.handle,
        )
        assertEquals(
            "write",
            exchange.entry.action,
        )
        assertFalse(
            ownerCalled,
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                """"canonicalRelationship":"workspace.write"""",
            ),
        )
    }

    @Test
    fun directoryCreationExpressionStaysRejected() {
        var ownerCalled =
            false
        val exchange =
            performExpression(
                capability = "workspace",
                action = "create-directory",
                arguments =
                    """{"source":"$sourceRef","path":"src"}""",
                available =
                    setOf(
                        VexLifeWorkspaceEffectDefinitions.WriteRef,
                    ),
            ) {
                _,
                _,
                _,
                _,
                _,
                ->
                ownerCalled =
                    true
                error(
                    "directory creation must not become workspace.write",
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
            exchange.entry.state,
        )
        assertFalse(
            ownerCalled,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "workspace has no action \"create-directory\"",
            ),
        )
    }

    @Test
    fun ambiguousWorkspaceListDoesNotChooseAReadOwner() {
        var ownerCalled =
            false
        val exchange =
            performExpression(
                capability = "workspace",
                action = "list",
                arguments = "{}",
                available =
                    setOf(
                        VexLifeReachDefinitions.AtlasRef,
                        VexLifeReachDefinitions.LocalSourceRef,
                        VexLifeWorkspaceEffectDefinitions.WriteRef,
                    ),
            ) {
                _,
                _,
                _,
                _,
                _,
                ->
                ownerCalled =
                    true
                error(
                    "ambiguous list must not reach the workspace effect owner",
                )
            }

        assertEquals(
            VexLifeCapabilityBridge.ResultState.INVALID_REQUEST,
            exchange.entry.state,
        )
        assertFalse(
            ownerCalled,
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "atlas.list",
            ),
        )
        assertTrue(
            exchange.resultMessage.content.contains(
                "sources.list",
            ),
        )
        assertFalse(
            exchange.resultMessage.content.contains(
                """"requestResolution":""",
            ),
        )
    }

    @Test
    fun unavailableFrameRefusesBeforeTheEffectOwnerRuns() {
        var ownerCalled =
            false
        val exchange =
            VexLifeCapabilityBridge.perform(
                parsed =
                    parsed(),
                admission =
                    admission(
                        emptySet(),
                    ),
                ownerBindings =
                    VexLifeCapabilityBridge.OwnerBindings(
                        writeWorkspace = {
                            _,
                            _,
                            _,
                            _,
                            _,
                            _,
                            ->
                            ownerCalled =
                                true
                            error(
                                "owner must not run",
                            )
                        },
                    ),
                estimateTokens = {
                    value ->
                    maxOf(
                        1,
                        (
                            value.length +
                                3
                        ) /
                            4,
                    )
                },
            )

        assertEquals(
            VexLifeCapabilityBridge.ResultState.NOT_AVAILABLE,
            exchange.entry.state,
        )
        assertFalse(
            ownerCalled,
        )
        assertFalse(
            exchange.entry.externalEffectsExecuted,
        )
    }
}

// [VXG RealForever]
