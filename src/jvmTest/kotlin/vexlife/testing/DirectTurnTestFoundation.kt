package vexlife.testing

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
import vexlife.conversation.DirectConversationAttemptIndex
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.home.VexLifeProdHomeFiles
import vexlife.local.VexLifeProdRuntimeSession
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.model.heretic.HereticRuntimeState

/**
 * Reusable mechanics for deterministic Direct Companion integration tests.
 *
 * START HERE
 *   A new test should first decide whether it actually needs a whole DirectCompanionTurn. Family,
 *   Plan, Process, Owner/Store and runtime-specific claims should stay at their cheaper rightful
 *   proof surface. Read `docs/foundation/TEST-PROOF-FOUNDATION.md` before extending this file.
 *
 * WHY THIS EXISTS
 *   Multiple Companion tests independently rebuilt the same scratch Home, serving-runtime evidence,
 *   provider-stage transport, turn identity and cleanup mechanics before their real scenario became
 *   visible. This file centralizes only those repeated mechanics.
 *
 * DOES NOT OWN
 *   human/scenario meaning, capability law, Conversation/Memory semantics, model admission,
 *   platform support, Journey topology, browser proof or lived acceptance.
 *
 * DESIGN RULE
 *   Keep ordinary Kotlin control flow in the caller. Do not grow this into a fluent scenario DSL or
 *   a `VexLifeTestWorld` that knows Product semantics.
 */

/** Deterministic fake identities only where the identity itself is not the proof subject. */
internal object TestRefs {
    fun send(
        scenario: String,
        ordinal: Int,
    ): String =
        "send.vexlife-prod.test." +
            slug(scenario) +
            "." +
            ordinal.toString().padStart(3, '0')

    fun runtimeReceipt(
        scenario: String,
    ): String =
        "receipt.vexlife-prod.test-runtime." +
            slug(scenario) +
            "." +
            sha256(scenario).take(12)

    fun sha256(
        seed: String,
    ): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(seed.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") {
                "%02x".format(it.toInt() and 0xff)
            }

    private fun slug(
        value: String,
    ): String =
        value
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifEmpty { "scenario" }
}

/**
 * Forms synthetic serving evidence from one exact Product runtime realization for an upper-layer
 * deterministic test.
 *
 * This does NOT approve/certify a model or decide which models may be tested. The current production
 * prerequisite type is named `QualifiedRuntimeEvidence`; here the caller is intentionally assuming
 * that lower prerequisite so it can exercise the owner above it.
 *
 * Do not use this when runtime health, currentness, qualification, model exposure or realization
 * matching is the test subject. Test that runtime/platform owner directly.
 */
internal object TestRuntimeEvidence {
    fun syntheticServing(
        realization: HereticRuntimeRealization.Value,
        scenario: String,
    ): HereticModelConfiguration.QualifiedRuntimeEvidence =
        HereticModelConfiguration.QualifiedRuntimeEvidence(
            runtimeReceiptRef = TestRefs.runtimeReceipt(scenario),
            runtimeState = HereticRuntimeState.Qualified,
            modelRef = realization.modelRef,
            realizationRef = realization.realizationRef,
            modelProfileRef = realization.modelProfileRef,
            artifactRef = realization.artifact.artifactRef,
            artifactContentSetSha256 = realization.artifact.contentSetSha256,
            runtimeAdapterRef = realization.runtime.runtimeAdapterRef,
            runtimeClass = realization.runtime.runtimeClass,
            endpoint = realization.runtime.endpoint,
            requestModel = realization.runtime.requestModel,
            qualification = HereticRuntimeQualification.qualified(),
            contextWindowTokens = realization.runtime.livedLaunchProfile?.contextTokens,
        )
}

/**
 * Deterministic provider-stage transport for tests that care about the real DirectCompanionTurn
 * request/result loop but do not need a live model process.
 *
 * The test supplies each stage as ordinary Kotlin and can inspect the exact outgoing call before
 * returning the next provider response. This helper owns only stage counting and valid assistant
 * response JSON formation. It does not decide which capability the model should request.
 *
 * Do not use this for provider-wire codec or model-quality tests where real transport/model behavior
 * is the proof subject.
 */
internal class ScriptedCompanionTransport(
    private val stages:
        List<(DirectCompanionConnection.HttpCall) -> DirectCompanionConnection.HttpResult>,
) : DirectCompanionConnection.Transport {
    private var index = 0

    val calls: Int
        get() = index

    override fun post(
        call: DirectCompanionConnection.HttpCall,
    ): DirectCompanionConnection.HttpResult {
        check(index < stages.size) {
            "unexpected provider stage ${index + 1}; scripted stages=${stages.size}"
        }
        val stage = stages[index]
        index += 1
        return stage(call)
    }

    fun requireFullyConsumed() {
        check(index == stages.size) {
            "provider script was not fully consumed: used=$index expected=${stages.size}"
        }
    }

    companion object {
        fun assistantText(
            content: String,
        ): DirectCompanionConnection.HttpResult =
            DirectCompanionConnection.HttpResult(
                status = 200,
                body =
                    """{"model":"default_model","choices":[{"message":{"role":"assistant","content":""" +
                        Json.encodeToString(
                            JsonPrimitive.serializer(),
                            JsonPrimitive(content),
                        ) +
                        """}}]}""",
            )
    }
}

/**
 * One canonical Home + one portable ready DirectCompanionTurn foundation for deterministic tests.
 *
 * OWNS
 *   - a ready [VexLifeProdRuntimeSession.Foundation] for the supplied Product realization;
 *   - one volatile [DirectConversationAttemptIndex] for sequential sends;
 *   - cleanup only when this fixture formed the scratch Home.
 *
 * DOES NOT OWN
 *   runtime qualification/currentness proof, capability grants/effects, scenario expectations,
 *   Conversation/Memory meaning, provider response meaning or platform support.
 *
 * PLATFORM
 *   [macCanonical] is deliberately named Mac because [CanonicalVexLifeHomeFixture] currently forms a
 *   darwin/arm64 installation. Windows tests must form a truthful Windows Home through Product-owned
 *   Home formation and then enter through [existingHome]. A Windows runtime beside a Mac-shaped Home
 *   is not Windows parity.
 */
internal class DirectTurnTestFixture private constructor(
    val home: Path,
    val foundation: VexLifeProdRuntimeSession.Foundation,
    val attemptIndex: DirectConversationAttemptIndex,
    private val ownedRoot: Path?,
) : AutoCloseable {
    companion object {
        fun macCanonical(
            scenario: String,
            realization: HereticRuntimeRealization.Value,
        ): DirectTurnTestFixture {
            require(realization.target == HereticRuntimeRealization.MacArm64) {
                "macCanonical requires one Mac ARM64 Product realization"
            }
            val parent =
                Files.createTempDirectory(
                    "vexlife-direct-turn-${scenarioSlug(scenario)}-",
                )
                    .toAbsolutePath()
            val home = parent.resolve(".vexlife")
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "test-${TestRefs.sha256("$scenario-device").take(32)}",
                lineageSuffix = "test-${TestRefs.sha256("$scenario-lineage").take(32)}",
            )
            return existingHome(
                scenario = scenario,
                home = home,
                realization = realization,
                ownedRoot = parent,
            )
        }

        /**
         * Platform-neutral entry after the caller has already formed a truthful canonical Home.
         * This method observes that Home; it does not create or reinterpret its platform identity.
         */
        fun existingHome(
            scenario: String,
            home: Path,
            realization: HereticRuntimeRealization.Value,
        ): DirectTurnTestFixture =
            existingHome(
                scenario = scenario,
                home = home,
                realization = realization,
                ownedRoot = null,
            )

        private fun existingHome(
            scenario: String,
            home: Path,
            realization: HereticRuntimeRealization.Value,
            ownedRoot: Path?,
        ): DirectTurnTestFixture {
            val canonicalHome = home.toAbsolutePath().normalize()
            requireNotNull(VexLifeProdHomeFiles.observeExisting(canonicalHome)) {
                "DirectTurn test fixture requires one existing canonical VexLife Home"
            }
            val runtimeEvidence =
                TestRuntimeEvidence.syntheticServing(
                    realization = realization,
                    scenario = scenario,
                )
            return DirectTurnTestFixture(
                home = canonicalHome,
                foundation =
                    VexLifeProdRuntimeSession.Foundation(
                        state = VexLifeProdRuntimeSession.ReadyState,
                        productHome = canonicalHome.toString(),
                        qualifiedRuntimeEvidence = runtimeEvidence,
                    ),
                attemptIndex = DirectConversationAttemptIndex(),
                ownedRoot = ownedRoot,
            )
        }

        private fun scenarioSlug(value: String): String =
            value
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(32)
                .ifEmpty { "scenario" }
    }

    /**
     * Baseline hooks for this exact fixture. Scenario-specific grants/owner bindings stay visible
     * through ordinary Kotlin `copy(...)`; this fixture never silently enables a capability.
     */
    fun hooks(
        transport: DirectCompanionConnection.Transport,
    ): DirectCompanionTurn.Hooks =
        DirectCompanionTurn.Hooks(
            transport = transport,
            currentRuntimeEvidence = { foundation.qualifiedRuntimeEvidence },
            reobserveSameRuntimeEvidence = {
                expected ->
                check(
                    expected.runtimeReceiptRef == foundation.qualifiedRuntimeEvidence.runtimeReceiptRef,
                ) {
                    "deterministic DirectTurn fixture was asked to reobserve another runtime"
                }
                foundation.qualifiedRuntimeEvidence
            },
            conversationAttemptIndex = attemptIndex,
        )

    override fun close() {
        ownedRoot?.toFile()?.deleteRecursively()
    }
}

/**
 * Small sequential-turn wrapper over an already-formed [DirectTurnTestFixture] + explicit Hooks.
 *
 * Owns only ordinal/idempotency/TurnRecord mechanics. Scenario control flow, expectations,
 * capabilities, service restarts, workspace meaning, Safety meaning and Journey semantics remain in
 * the caller. Use ordinary Kotlin loops/branches around [send].
 */
internal class ConversationTestHost(
    private val scenario: String,
    private val fixture: DirectTurnTestFixture,
    private val hooks: DirectCompanionTurn.Hooks,
) {
    data class TurnRecord(
        val phase: String,
        val ordinal: Int,
        val human: String,
        val result: DirectCompanionTurn.Result,
    )

    private var ordinal = 0

    val turns: MutableList<TurnRecord> = mutableListOf()

    fun send(
        phase: String,
        human: String,
    ): DirectCompanionTurn.Result {
        ordinal += 1
        val result =
            DirectCompanionTurn.performWithHooks(
                setup = fixture.foundation,
                intent =
                    DirectCompanionTurn.Intent(
                        idempotencyKey = TestRefs.send(scenario, ordinal),
                        content = human,
                    ),
                hooks = hooks,
            )
        turns +=
            TurnRecord(
                phase = phase,
                ordinal = ordinal,
                human = human,
                result = result,
            )
        return result
    }
}

// [VXG RealForever]
