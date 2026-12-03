package vexlife.capability

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.contract.VexContractJson

/**
 * Product-owned Capability Atlas + compact self-frame for the current VexLife-Prod direct path.
 *
 * A frame reports current capability truth. It grants no execution authority and owns no effect.
 * Availability is the intersection of registered capability, active role, platform, project grant,
 * permission state and resource state.
 */
object VexLifeCapabilityAtlas {
    const val RegistrySchema =
        "vexlife-prod.capability-registry/v1"

    const val FrameSchema =
        "vexlife-prod.self-capability-frame/v1"

    const val CompanionRoleRef =
        "role.vex.companion"

    const val MacPlatformRef =
        "platform.macos"

    const val PermissionNone =
        "permission.none"

    private val VexFacingRelationshipSegment =
        Regex("[a-z][a-z0-9-]*")

    enum class Stage {
        DISCOVERABLE,
        EXPLAINABLE,
        REQUESTABLE,
        ADMITTED,
        EXECUTABLE,
        COMPLETED,
    }

    enum class FrameState {
        AVAILABLE,
        HELD,
        UNAVAILABLE,
        UNKNOWN,
    }

    enum class PermissionState {
        GRANTED,
        DENIED,
        UNKNOWN,
    }

    enum class ResourceState {
        AVAILABLE,
        UNAVAILABLE,
        UNKNOWN,
    }

    /** Provider-independent schema for one capability argument value. */
    @Serializable
    data class ValueSchema(
        val type: String,
        val properties: Map<String, ValueSchema> = emptyMap(),
        val required: List<String> = emptyList(),
        val items: ValueSchema? = null,
        val enumValues: List<String> = emptyList(),
    ) {
        init {
            require(type in setOf("string", "integer", "number", "boolean", "object", "array")) {
                "capability value schema type is not supported: $type"
            }
            require(
                (type == "array") ==
                    (items != null),
            ) {
                "array capability schema requires items and non-array schema cannot carry items"
            }
            require(
                (type == "object") ||
                    (properties.isEmpty() && required.isEmpty()),
            ) {
                "only object capability schema may carry properties/required fields"
            }
            require(required.distinct().size == required.size && required.all(properties::containsKey)) {
                "capability object schema required fields must be unique declared properties"
            }
            require(enumValues.distinct().size == enumValues.size) {
                "capability schema enum values must be unique"
            }
        }

        val displayType: String
            get() =
                when {
                    type == "array" -> requireNotNull(items).displayType + "[]"
                    else -> type
                }
    }

    /** One argument of a requestable action, as the model writes it in `arguments`. */
    @Serializable
    data class Argument(
        val name: String,
        val schema: ValueSchema,
        val required: Boolean,
        val meaning: String,
    ) {
        /** Human/debug projection; provider adapters consume [schema] directly. */
        val type: String
            get() = schema.displayType
    }

    /**
     * One action Vex may request through the capability request envelope.
     *
     * Vex-facing callable relationship language is intentionally exactly two semantic depths:
     * `<scope>.<relationship>` = [Definition.handle].[action]. The handle and action are therefore
     * each one undotted semantic word/phrase. Runtime, format, owner, version, language, subtype and
     * other specificity belong in arguments, current evidence or returned owner evidence — never
     * in a third Vex-facing relationship segment.
     *
     * The Atlas describes the relationship; the host bridge performs it through the capability's
     * rightful owner. Describing an action is not performing it.
     */
    @Serializable
    data class Action(
        val action: String,
        val purpose: String,
        val arguments: List<Argument>,
        val exampleArguments: String,
        val returns: String,
    )

    /**
     * One Vex-facing semantic relationship.
     *
     * This type owns the repeated `scope.relationship` invariant. Provider wire, owner identity,
     * runtime provenance and arguments remain separate relationships and are not encoded here.
     */
    @Serializable
    data class Relationship(
        val scope: String,
        val name: String,
    ) {
        init {
            require(VexFacingRelationshipSegment.matches(scope)) {
                "relationship scope must be one undotted Vex-facing segment"
            }
            require(VexFacingRelationshipSegment.matches(name)) {
                "relationship name must be one undotted Vex-facing segment"
            }
        }

        val ref: String
            get() = "$scope.$name"
    }

    @Serializable
    data class Definition(
        val capabilityRef: String,
        /**
         * The Vex-facing relationship scope. For callable definitions this is one undotted scope
         * and combines with an action as exactly `scope.relationship`.
         *
         * [capabilityRef] is host-side registry/evidence identity. It is never a second Vex-facing
         * alias for the callable relationship.
         */
        val handle: String,
        val purpose: String,
        val defaultStage: Stage,
        val roleRefs: List<String>,
        val platformRefs: List<String>,
        val permissionRef: String,
        val resourceRef: String,
        val effectClass: String,
        val resourceClass: String,
        val modelParticipationClass: String,
        val sourcePath: String,
        val priority: Int,
        /** Empty for context the prompt already carries; non-empty for request/return reach. */
        val actions: List<Action> = emptyList(),
    ) {
        fun relationship(
            action: Action,
        ): Relationship =
            Relationship(
                scope = handle,
                name = action.action,
            )

        val relationships: List<Relationship>
            get() =
                actions.map(
                    ::relationship,
                )
    }

    @Serializable
    private data class RegistryCore(
        val schemaVersion: String,
        val truthClass: String,
        val definitions: List<Definition>,
        val effectAuthorityGranted: Boolean,
    )

    @Serializable
    data class Registry(
        val schemaVersion: String,
        val truthClass: String,
        val definitions: List<Definition>,
        val effectAuthorityGranted: Boolean,
        val registryRef: String,
        val semanticFingerprint: String,
    )

    @Serializable
    data class PermissionFact(
        val permissionRef: String,
        val state: PermissionState,
        val sourceRefs: List<String>,
    )

    @Serializable
    data class ResourceFact(
        val resourceRef: String,
        val state: ResourceState,
        val sourceRefs: List<String>,
    )

    @Serializable
    data class CurrentContext(
        val homeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val currentRequestEventRef: String,
        val promptReceiptRefOrNull: String? =
            null,
        val memoryContextRefOrNull: String? =
            null,
        val browserContextRefOrNull: String? =
            null,
        val workingContinuityContextRefOrNull: String? =
            null,
        val runtimeObservationRefOrNull: String? =
            null,
    )

    data class FrameInput(
        val activeRoleRef: String,
        val platformRef: String,
        val projectGrantedCapabilityRefs: List<String>,
        val relevantCapabilityRefs: List<String>,
        val permissionFacts: List<PermissionFact>,
        val resourceFacts: List<ResourceFact>,
        val currentContext: CurrentContext,
        val sourceRefs: List<String>,
        val tokenBudget: Int =
            1_600,
        val formedAt: Instant =
            Instant.now(),
    )

    @Serializable
    data class Entry(
        val capabilityRef: String,
        val handle: String,
        val purpose: String,
        val state: FrameState,
        val reasonCodes: List<String>,
        val canonicalStage: Stage,
        val permissionRef: String,
        val permissionState: PermissionState,
        val resourceRef: String,
        val resourceState: ResourceState,
        val effectClass: String,
        val resourceClass: String,
        val modelParticipationClass: String,
        val sourceRefs: List<String>,
        val effectAuthorityGranted: Boolean,
        /** Actions requestable through the envelope; full argument detail comes from `atlas`. */
        val actions: List<String> = emptyList(),
    )

    @Serializable
    data class HeldEntry(
        val capabilityRef: String,
        val reasonCodes: List<String>,
        val permissionRef: String,
        val resourceRef: String,
    )

    @Serializable
    data class Coverage(
        val tokenBudget: Int,
        val usedTokens: Int,
        val omittedCapabilityRefs: List<String>,
        val omissionReasons: List<String>,
        val truncated: Boolean,
    )

    @Serializable
    private data class FrameCore(
        val schemaVersion: String,
        val truthClass: String,
        val registryRef: String,
        val registryFingerprint: String,
        val activeRoleRef: String,
        val platformRef: String,
        val currentContext: CurrentContext,
        val capabilityEntries: List<Entry>,
        val availableCapabilityRefs: List<String>,
        val heldCapabilityEntries: List<HeldEntry>,
        val unavailableCapabilityRefs: List<String>,
        val unknownCapabilityRefs: List<String>,
        val sourceRefs: List<String>,
        val coverage: Coverage,
        val effectAuthorityGranted: Boolean,
        val formedAt: String,
    )

    @Serializable
    data class Frame(
        val schemaVersion: String,
        val truthClass: String,
        val registryRef: String,
        val registryFingerprint: String,
        val activeRoleRef: String,
        val platformRef: String,
        val currentContext: CurrentContext,
        val capabilityEntries: List<Entry>,
        val availableCapabilityRefs: List<String>,
        val heldCapabilityEntries: List<HeldEntry>,
        val unavailableCapabilityRefs: List<String>,
        val unknownCapabilityRefs: List<String>,
        val sourceRefs: List<String>,
        val coverage: Coverage,
        val effectAuthorityGranted: Boolean,
        val formedAt: String,
        val selfCapabilityFrameRef: String,
        val semanticFingerprint: String,
    )

    private val Definitions =
        listOf(
            Definition(
                capabilityRef =
                    "capability.vexlife.context.memory-current",
                handle = "memory.current",
                purpose =
                    "Use the exact current source-attributed Memory context already admitted by VexLifeCurrentMemoryReader without creating semantic acceptance or Memory mutation.",
                defaultStage =
                    Stage.EXECUTABLE,
                roleRefs =
                    listOf(
                        CompanionRoleRef,
                    ),
                platformRefs =
                    listOf(
                        MacPlatformRef,
                    ),
                permissionRef =
                    PermissionNone,
                resourceRef =
                    "resource.vexlife-prod.memory.current-context",
                effectClass =
                    "READ_ONLY_CONTEXT",
                resourceClass =
                    "MEMORY_CONTEXT",
                modelParticipationClass =
                    "SYSTEM_CONTEXT",
                sourcePath =
                    "src/jvmMain/kotlin/vexlife/memory/VexLifeCurrentMemoryReader.kt",
                priority =
                    10,
            ),
            Definition(
                capabilityRef =
                    "capability.vexlife.context.working-continuity",
                handle = "working-continuity",
                purpose =
                    "Use exact owner-current reference-only working coordinates carried across context rollover without treating them as semantic Memory or replayed Conversation text.",
                defaultStage =
                    Stage.EXECUTABLE,
                roleRefs =
                    listOf(
                        CompanionRoleRef,
                    ),
                platformRefs =
                    listOf(
                        MacPlatformRef,
                    ),
                permissionRef =
                    PermissionNone,
                resourceRef =
                    "resource.vexlife-prod.working-continuity.current-successor",
                effectClass =
                    "READ_ONLY_CONTEXT",
                resourceClass =
                    "WORKING_CONTINUITY_CONTEXT",
                modelParticipationClass =
                    "WORKING_CONTINUITY_CONTEXT",
                sourcePath =
                    "src/jvmMain/kotlin/vexlife/companion/DirectWorkingContinuity.kt",
                priority =
                    20,
            ),
            Definition(
                capabilityRef =
                    "capability.vexlife.context.browser-current",
                handle = "browser.current",
                purpose =
                    "Use already-captured current admitted Vex-owned browser page text as untrusted reference material without claiming navigation or general-web authority.",
                defaultStage =
                    Stage.EXECUTABLE,
                roleRefs =
                    listOf(
                        CompanionRoleRef,
                    ),
                platformRefs =
                    listOf(
                        MacPlatformRef,
                    ),
                permissionRef =
                    PermissionNone,
                resourceRef =
                    "resource.vexlife-prod.browser.current-context",
                effectClass =
                    "READ_ONLY_CONTEXT",
                resourceClass =
                    "BROWSER_CONTEXT",
                modelParticipationClass =
                    "HUMAN_SUPPLIED_REFERENCE_CONTEXT",
                sourcePath =
                    "src/commonMain/kotlin/vexlife/browser/VexLifeProdBrowserContract.kt",
                priority =
                    30,
            ),
            Definition(
                capabilityRef =
                    "capability.vexlife.companion.local-inference",
                handle = "local-inference",
                purpose =
                    "Participate in one direct local Companion inference through an already-qualified loopback Heretic runtime while provider invocation remains DirectCompanionConnection-owned.",
                defaultStage =
                    Stage.EXECUTABLE,
                roleRefs =
                    listOf(
                        CompanionRoleRef,
                    ),
                platformRefs =
                    listOf(
                        MacPlatformRef,
                    ),
                permissionRef =
                    PermissionNone,
                resourceRef =
                    "resource.vexlife-prod.heretic.qualified-runtime",
                effectClass =
                    "LOCAL_MODEL_INFERENCE",
                resourceClass =
                    "QUALIFIED_LOCAL_MODEL_RUNTIME",
                modelParticipationClass =
                    "CURRENT_MODEL_RUNTIME",
                sourcePath =
                    "src/jvmMain/kotlin/vexlife/companion/DirectCompanionConnection.kt",
                priority =
                    5,
            ),
        ) +
            VexLifeReachDefinitions.Definitions +
            VexLifeWorkingFocusDefinitions.Definitions +
            VexLifeWorkspaceEffectDefinitions.Definitions +
            VexLifeWorkspaceCheckDefinitions.Definitions +
            VexLifeWorkspaceJavaTestDefinitions.Definitions

    private val ReachableDefinitions =
        Definitions.sortedBy {
            it.capabilityRef
        }

    fun registry(): Registry {
        ReachableDefinitions.forEach(
            ::validateDefinition,
        )
        require(ReachableDefinitions.map { it.handle }.distinct().size == ReachableDefinitions.size) {
            "capability handles must be unique"
        }
        val core =
            RegistryCore(
                schemaVersion =
                    RegistrySchema,
                truthClass =
                    "PRODUCT_OWNED_CAPABILITY_REGISTRY",
                definitions =
                    ReachableDefinitions,
                effectAuthorityGranted =
                    false,
            )
        val fingerprint =
            semanticHash(
                core,
            )
        return Registry(
            schemaVersion =
                core.schemaVersion,
            truthClass =
                core.truthClass,
            definitions =
                core.definitions,
            effectAuthorityGranted =
                core.effectAuthorityGranted,
            registryRef =
                "registry.vexlife-prod.capabilities." +
                    fingerprint.take(
                        32,
                    ),
            semanticFingerprint =
                fingerprint,
        )
    }

    fun describe(
        capabilityRef: String,
    ): Definition {
        requireRef(
            capabilityRef,
            "capabilityRef",
        )
        return requireNotNull(
            ReachableDefinitions.firstOrNull {
                it.capabilityRef ==
                    capabilityRef
            },
        ) {
            "capability is not registered in VexLife-Prod"
        }
    }

    /** Host-side lookup by either registry identity or Vex-facing scope. */
    fun resolve(nameOrRef: String): Definition? =
        ReachableDefinitions.firstOrNull { it.handle == nameOrRef || it.capabilityRef == nameOrRef }

    /** Vex-facing lookup by scope only; internal registry refs are not request aliases. */
    fun resolveHandle(handle: String): Definition? =
        ReachableDefinitions.firstOrNull { it.handle == handle }

    /** Every registered definition, in canonical order. */
    fun definitions(): List<Definition> = ReachableDefinitions

    fun formFrame(
        input: FrameInput,
    ): Frame {
        requireRef(
            input.activeRoleRef,
            "activeRoleRef",
        )
        requireRef(
            input.platformRef,
            "platformRef",
        )
        validateCurrentContext(
            input.currentContext,
        )
        require(
            input.tokenBudget >=
                256,
        ) {
            "self-capability frame tokenBudget must be >= 256"
        }

        val grants =
            canonicalRefs(
                input.projectGrantedCapabilityRefs,
                "projectGrantedCapabilityRefs",
            )
                .toSet()
        val relevant =
            canonicalRefs(
                input.relevantCapabilityRefs,
                "relevantCapabilityRefs",
            )
        require(
            relevant.isNotEmpty(),
        ) {
            "self-capability frame requires at least one relevant registered capability"
        }
        val definitionsByRef =
            ReachableDefinitions.associateBy {
                it.capabilityRef
            }
        relevant.forEach {
            require(
                definitionsByRef.containsKey(
                    it,
                ),
            ) {
                "self-capability frame relevant capability is not registered: $it"
            }
        }

        val permissionFacts =
            canonicalPermissionFacts(
                input.permissionFacts,
            )
        val resourceFacts =
            canonicalResourceFacts(
                input.resourceFacts,
            )
        val baseSourceRefs =
            canonicalRefs(
                input.sourceRefs,
                "sourceRefs",
            )

        val candidates =
            relevant
                .map {
                    definitionsByRef
                        .getValue(
                            it,
                        )
                }
                .sortedWith(
                    compareBy<Definition> {
                        it.priority
                    }
                        .thenBy {
                            it.capabilityRef
                        },
                )
                .map {
                    definition ->
                    formEntry(
                        definition =
                            definition,
                        activeRoleRef =
                            input.activeRoleRef,
                        platformRef =
                            input.platformRef,
                        projectGranted =
                            grants.contains(
                                definition.capabilityRef,
                            ),
                        permissionFact =
                            permissionFacts[
                                definition.permissionRef
                            ],
                        resourceFact =
                            resourceFacts[
                                definition.resourceRef
                            ],
                        baseSourceRefs =
                            baseSourceRefs,
                    )
                }

        val registry =
            registry()
        val formedAt =
            input.formedAt.toString()
        val selected =
            candidates.toMutableList()
        val omitted =
            mutableListOf<String>()

        var frame =
            materializedFrame(
                input =
                    input,
                registry =
                    registry,
                baseSourceRefs =
                    baseSourceRefs,
                selected =
                    selected,
                omittedCapabilityRefs =
                    omitted,
                formedAt =
                    formedAt,
            )

        while (
            frame.coverage.usedTokens >
            input.tokenBudget
        ) {
            val removed =
                selected.removeLastOrNull()
                    ?: throw IllegalArgumentException(
                        "self-capability frame tokenBudget is too small for the final frame metadata/current context and truthful omission accounting",
                    )
            omitted +=
                removed.capabilityRef
            frame =
                materializedFrame(
                    input =
                        input,
                    registry =
                        registry,
                    baseSourceRefs =
                        baseSourceRefs,
                    selected =
                        selected,
                    omittedCapabilityRefs =
                        omitted,
                    formedAt =
                        formedAt,
                )
        }

        return frame
    }

    private fun materializedFrame(
        input: FrameInput,
        registry: Registry,
        baseSourceRefs: List<String>,
        selected: List<Entry>,
        omittedCapabilityRefs: List<String>,
        formedAt: String,
    ): Frame {
        val sortedSelected =
            selected.sortedBy {
                it.capabilityRef
            }
        val omitted =
            omittedCapabilityRefs
                .distinct()
                .sorted()
        val sourceRefs =
            (
                baseSourceRefs +
                    sortedSelected.flatMap {
                        it.sourceRefs
                    } +
                    listOf(
                        registry.registryRef,
                    )
            )
                .distinct()
                .sorted()

        var usedTokens =
            0
        repeat(
            8,
        ) {
            val coverage =
                Coverage(
                    tokenBudget =
                        input.tokenBudget,
                    usedTokens =
                        usedTokens,
                    omittedCapabilityRefs =
                        omitted,
                    omissionReasons =
                        omitted.map {
                            "TOKEN_BUDGET"
                        },
                    truncated =
                        omitted.isNotEmpty(),
                )
            val core =
                FrameCore(
                    schemaVersion =
                        FrameSchema,
                    truthClass =
                        "BOUNDED_SOURCE_BOUND_SELF_CAPABILITY_FRAME",
                    registryRef =
                        registry.registryRef,
                    registryFingerprint =
                        registry.semanticFingerprint,
                    activeRoleRef =
                        input.activeRoleRef,
                    platformRef =
                        input.platformRef,
                    currentContext =
                        input.currentContext,
                    capabilityEntries =
                        sortedSelected,
                    availableCapabilityRefs =
                        refsInState(
                            sortedSelected,
                            FrameState.AVAILABLE,
                        ),
                    heldCapabilityEntries =
                        sortedSelected
                            .filter {
                                it.state ==
                                    FrameState.HELD
                            }
                            .map {
                                HeldEntry(
                                    capabilityRef =
                                        it.capabilityRef,
                                    reasonCodes =
                                        it.reasonCodes,
                                    permissionRef =
                                        it.permissionRef,
                                    resourceRef =
                                        it.resourceRef,
                                )
                            },
                    unavailableCapabilityRefs =
                        refsInState(
                            sortedSelected,
                            FrameState.UNAVAILABLE,
                        ),
                    unknownCapabilityRefs =
                        refsInState(
                            sortedSelected,
                            FrameState.UNKNOWN,
                        ),
                    sourceRefs =
                        sourceRefs,
                    coverage =
                        coverage,
                    effectAuthorityGranted =
                        false,
                    formedAt =
                        formedAt,
                )
            val fingerprint =
                semanticHash(
                    core,
                )
            val frame =
                Frame(
                    schemaVersion =
                        core.schemaVersion,
                    truthClass =
                        core.truthClass,
                    registryRef =
                        core.registryRef,
                    registryFingerprint =
                        core.registryFingerprint,
                    activeRoleRef =
                        core.activeRoleRef,
                    platformRef =
                        core.platformRef,
                    currentContext =
                        core.currentContext,
                    capabilityEntries =
                        core.capabilityEntries,
                    availableCapabilityRefs =
                        core.availableCapabilityRefs,
                    heldCapabilityEntries =
                        core.heldCapabilityEntries,
                    unavailableCapabilityRefs =
                        core.unavailableCapabilityRefs,
                    unknownCapabilityRefs =
                        core.unknownCapabilityRefs,
                    sourceRefs =
                        core.sourceRefs,
                    coverage =
                        core.coverage,
                    effectAuthorityGranted =
                        core.effectAuthorityGranted,
                    formedAt =
                        core.formedAt,
                    selfCapabilityFrameRef =
                        "frame.vexlife-prod.self-capability." +
                            fingerprint.take(
                                32,
                            ),
                    semanticFingerprint =
                        fingerprint,
                )
            val actualTokens =
                estimatedTokens(
                    frame,
                )
            if (
                actualTokens ==
                usedTokens
            ) {
                return frame
            }
            usedTokens =
                actualTokens
        }

        error(
            "self-capability frame token accounting did not converge",
        )
    }

    private fun formEntry(
        definition: Definition,
        activeRoleRef: String,
        platformRef: String,
        projectGranted: Boolean,
        permissionFact: PermissionFact?,
        resourceFact: ResourceFact?,
        baseSourceRefs: List<String>,
    ): Entry {
        val roleAdmitted =
            definition.roleRefs.contains(
                activeRoleRef,
            )
        val platformAdmitted =
            definition.platformRefs.contains(
                platformRef,
            )
        val permissionState =
            if (
                definition.permissionRef ==
                    PermissionNone
            ) {
                PermissionState.GRANTED
            } else {
                permissionFact
                    ?.state
                    ?: PermissionState.UNKNOWN
            }
        val resourceState =
            resourceFact
                ?.state
                ?: ResourceState.UNKNOWN

        val reasons =
            mutableListOf<String>()
        val state =
            when {
                !roleAdmitted -> {
                    reasons +=
                        "ROLE_NOT_ADMITTED"
                    FrameState.UNAVAILABLE
                }

                !platformAdmitted -> {
                    reasons +=
                        "PLATFORM_NOT_ADMITTED"
                    FrameState.UNAVAILABLE
                }

                !projectGranted -> {
                    reasons +=
                        "PROJECT_GRANT_HELD"
                    FrameState.HELD
                }

                permissionState ==
                    PermissionState.DENIED -> {
                    reasons +=
                        "PERMISSION_DENIED"
                    FrameState.HELD
                }

                permissionState ==
                    PermissionState.UNKNOWN -> {
                    reasons +=
                        "PERMISSION_UNKNOWN"
                    FrameState.UNKNOWN
                }

                resourceState ==
                    ResourceState.UNAVAILABLE -> {
                    reasons +=
                        "RESOURCE_UNAVAILABLE"
                    FrameState.HELD
                }

                resourceState ==
                    ResourceState.UNKNOWN -> {
                    reasons +=
                        "RESOURCE_UNKNOWN"
                    FrameState.UNKNOWN
                }

                else -> {
                    reasons +=
                        "CURRENTLY_AVAILABLE"
                    FrameState.AVAILABLE
                }
            }

        val sourceRefs =
            (
                baseSourceRefs +
                    listOf(
                        "source-path:" +
                            definition.sourcePath,
                    ) +
                    permissionFact
                        ?.sourceRefs
                        .orEmpty() +
                    resourceFact
                        ?.sourceRefs
                        .orEmpty()
            )
                .distinct()
                .sorted()

        return Entry(
            capabilityRef =
                definition.capabilityRef,
            handle = definition.handle,
            purpose =
                definition.purpose,
            state =
                state,
            reasonCodes =
                reasons.sorted(),
            canonicalStage =
                definition.defaultStage,
            permissionRef =
                definition.permissionRef,
            permissionState =
                permissionState,
            resourceRef =
                definition.resourceRef,
            resourceState =
                resourceState,
            effectClass =
                definition.effectClass,
            resourceClass =
                definition.resourceClass,
            modelParticipationClass =
                definition.modelParticipationClass,
            sourceRefs =
                sourceRefs,
            effectAuthorityGranted =
                false,
            actions = definition.actions.map { it.action },
        )
    }

    private fun canonicalPermissionFacts(
        values: List<PermissionFact>,
    ): Map<String, PermissionFact> {
        val output =
            linkedMapOf<String, PermissionFact>()
        values.forEach {
            value ->
            requireRef(
                value.permissionRef,
                "permissionFact.permissionRef",
            )
            val canonical =
                value.copy(
                    sourceRefs =
                        canonicalRefs(
                            value.sourceRefs,
                            "permissionFact.sourceRefs",
                        ),
                )
            require(
                output.put(
                    canonical.permissionRef,
                    canonical,
                ) ==
                    null,
            ) {
                "permission facts must be unique by permissionRef"
            }
        }
        return output
    }

    private fun canonicalResourceFacts(
        values: List<ResourceFact>,
    ): Map<String, ResourceFact> {
        val output =
            linkedMapOf<String, ResourceFact>()
        values.forEach {
            value ->
            requireRef(
                value.resourceRef,
                "resourceFact.resourceRef",
            )
            val canonical =
                value.copy(
                    sourceRefs =
                        canonicalRefs(
                            value.sourceRefs,
                            "resourceFact.sourceRefs",
                        ),
                )
            require(
                output.put(
                    canonical.resourceRef,
                    canonical,
                ) ==
                    null,
            ) {
                "resource facts must be unique by resourceRef"
            }
        }
        return output
    }

    private fun refsInState(
        entries: List<Entry>,
        state: FrameState,
    ): List<String> =
        entries
            .filter {
                it.state ==
                    state
            }
            .map {
                it.capabilityRef
            }
            .sorted()

    private fun validateDefinition(
        value: Definition,
    ) {
        requireRef(
            value.capabilityRef,
            "definition.capabilityRef",
        )
        require(
            value.purpose.isNotBlank(),
        ) {
            "definition purpose must be non-empty"
        }
        require(
            value.roleRefs.isNotEmpty() &&
                value.roleRefs ==
                value.roleRefs
                    .distinct()
                    .sorted(),
        ) {
            "definition roleRefs must be canonical"
        }
        require(
            value.platformRefs.isNotEmpty() &&
                value.platformRefs ==
                value.platformRefs
                    .distinct()
                    .sorted(),
        ) {
            "definition platformRefs must be canonical"
        }
        requireRef(
            value.permissionRef,
            "definition.permissionRef",
        )
        requireRef(
            value.resourceRef,
            "definition.resourceRef",
        )
        require(
            value.effectClass.isNotBlank() &&
                value.resourceClass.isNotBlank() &&
                value.modelParticipationClass.isNotBlank() &&
                value.sourcePath.isNotBlank() &&
                value.priority >=
                0,
        ) {
            "definition capability metadata is incomplete"
        }
        require(value.handle.matches(Regex("[a-z][a-z0-9.-]*"))) {
            "definition handle must be one short lowercase name"
        }
        if (value.actions.isNotEmpty()) {
            require(VexFacingRelationshipSegment.matches(value.handle)) {
                "callable Vex-facing relationship scope must be one undotted segment"
            }
        }
        require(value.actions.map { it.action }.distinct().size == value.actions.size) {
            "definition actions must be unique"
        }
        value.actions.forEach { action ->
            require(
                VexFacingRelationshipSegment.matches(action.action) &&
                    action.purpose.isNotBlank() &&
                    action.returns.isNotBlank() &&
                    action.arguments.map { it.name }.distinct().size == action.arguments.size &&
                    action.arguments.all {
                        it.name.matches(Regex("[A-Za-z][A-Za-z0-9_-]*")) &&
                            it.meaning.isNotBlank()
                    },
            ) {
                "definition action ${action.action} is incomplete"
            }
            validateSchema(
                action.arguments.map { it.name to it.schema }.toMap(),
            )
            VexContractJson.Strict.parseToJsonElement(action.exampleArguments)
        }
    }

    private fun validateSchema(
        properties: Map<String, ValueSchema>,
    ) {
        fun visit(schema: ValueSchema) {
            require(
                schema.enumValues.isEmpty() ||
                    schema.type == "string",
            ) {
                "capability schema enum values are currently supported only for strings"
            }
            schema.items?.let(::visit)
            schema.properties.values.forEach(::visit)
        }
        properties.values.forEach(::visit)
    }

    private fun validateCurrentContext(
        value: CurrentContext,
    ) {
        requireRef(
            value.homeRef,
            "currentContext.homeRef",
        )
        requireRef(
            value.companionLineageRef,
            "currentContext.companionLineageRef",
        )
        requireRef(
            value.threadRef,
            "currentContext.threadRef",
        )
        requireRef(
            value.currentRequestEventRef,
            "currentContext.currentRequestEventRef",
        )
        listOf(
            "promptReceiptRefOrNull" to
                value.promptReceiptRefOrNull,
            "memoryContextRefOrNull" to
                value.memoryContextRefOrNull,
            "browserContextRefOrNull" to
                value.browserContextRefOrNull,
            "workingContinuityContextRefOrNull" to
                value.workingContinuityContextRefOrNull,
            "runtimeObservationRefOrNull" to
                value.runtimeObservationRefOrNull,
        )
            .forEach {
                (
                    label,
                    ref,
                ) ->
                ref
                    ?.let {
                        requireRef(
                            it,
                            "currentContext.$label",
                        )
                    }
            }
    }

    private fun canonicalRefs(
        values: List<String>,
        label: String,
    ): List<String> {
        values.forEach {
            requireRef(
                it,
                label,
            )
        }
        return values
            .distinct()
            .sorted()
    }

    private fun requireRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[A-Za-z0-9][A-Za-z0-9._:/-]*",
                ),
            ),
        ) {
            "$label must be one stable ref"
        }
    }

    private inline fun <reified T> estimatedTokens(
        value: T,
    ): Int {
        val bytes =
            VexContractJson
                .canonicalEncode(
                    value,
                )
                .toByteArray(
                    StandardCharsets.UTF_8,
                )
                .size
        return maxOf(
            1,
            (
                bytes +
                    3
            ) /
                4,
        ) +
            4
    }

    private inline fun <reified T> semanticHash(
        value: T,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                VexContractJson
                    .canonicalEncode(
                        value,
                    )
                    .toByteArray(
                        StandardCharsets.UTF_8,
                    ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }
}

// [VXG RealForever]
