package vexlife.testing

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import vexlife.companion.DirectCompanionConnection
import vexlife.companion.DirectCompanionTurn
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
    ): String =
        "send.vexlife-prod.test." +
            slug(scenario) +
            "." +
            sha256("send:$scenario").take(12)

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
 *   - cleanup only when this fixture formed the scratch Home.
 *
 * DOES NOT OWN
 *   runtime qualification/currentness proof, capability grants/effects, scenario expectations,
 *   Conversation/Memory meaning, provider response meaning or platform support.
 *
 * PLATFORM
 *   A001 is explicitly Mac because both earned consumers are Mac-only and
 *   [CanonicalVexLifeHomeFixture] currently forms a darwin/arm64 installation. Add a target-generic
 *   entry only when a real non-Mac consumer earns it.
 */
internal class DirectTurnTestFixture private constructor(
    private val scenario: String,
    private val foundation: VexLifeProdRuntimeSession.Foundation,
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
            val canonicalHome = home.toAbsolutePath().normalize()
            requireNotNull(VexLifeProdHomeFiles.observeExisting(canonicalHome)) {
                "DirectTurn test fixture requires one existing canonical VexLife Home"
            }
            val runtimeEvidence =
                syntheticServing(
                    realization = realization,
                    scenario = scenario,
                )

            return DirectTurnTestFixture(
                scenario = scenario,
                foundation =
                    VexLifeProdRuntimeSession.Foundation(
                        state = VexLifeProdRuntimeSession.ReadyState,
                        productHome = canonicalHome.toString(),
                        qualifiedRuntimeEvidence = runtimeEvidence,
                    ),
                ownedRoot = parent,
            )
        }

        /**
         * Assume this exact Product realization is serving so the upper-layer DirectTurn claim can
         * be tested. This is not model certification/admission and stays private to this fixture.
         */
        private fun syntheticServing(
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
        )

    /** Perform one deterministic human turn. Scenario meaning remains in the caller. */
    fun performTurn(
        human: String,
        hooks: DirectCompanionTurn.Hooks,
    ): DirectCompanionTurn.Result =
        DirectCompanionTurn.performWithHooks(
            setup = foundation,
            intent =
                DirectCompanionTurn.Intent(
                    idempotencyKey = TestRefs.send(scenario),
                    content = human,
                ),
            hooks = hooks,
        )

    override fun close() {
        ownedRoot?.toFile()?.deleteRecursively()
    }
}

// [VXG RealForever]
