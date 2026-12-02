package vexlife.service

import vexlife.foundational.VexLifeFoundationalField

/**
 * Shared Product-service wire projection for Foundational Field evidence.
 *
 * The current Foundation GET and historical completed-turn Context projection both expose the same
 * evidence contract. This projector owns only that wire mapping; it does not read Foundation source,
 * choose prompt content, reconstruct historical supply, or grant effect authority.
 */
internal object VexLifeFoundationalFieldServiceProjection {
    fun project(
        evidence: VexLifeFoundationalField.Evidence,
    ): VexLifeProdServiceContract.FoundationalFieldProjection =
        VexLifeProdServiceContract.FoundationalFieldProjection(
            state = evidence.state.name,
            heldReason = evidence.heldReason?.name,
            fieldRef = evidence.fieldRef,
            fieldVersion = evidence.fieldVersion,
            bodySha256 = evidence.bodySha256,
            systemMessageSha256 = evidence.systemMessageSha256,
            estimatedSystemMessageTokens =
                evidence.estimatedSystemMessageTokens,
            tokenBudget = evidence.tokenBudget,
            carriedModules =
                evidence.carriedModules.map {
                    VexLifeProdServiceContract.FoundationalFieldModuleProjection(
                        moduleRef = it.moduleRef,
                        origins =
                            it.origins.map {
                                origin ->
                                origin.name
                            },
                        standing = it.standing.name,
                        depthInSource = it.depthInSource,
                    )
                },
            omittedModuleRefs = evidence.omittedModuleRefs,
            omissionReasons = evidence.omissionReasons,
            depthNotCarriedModuleRefs =
                evidence.depthNotCarriedModuleRefs,
            sourceRefs = evidence.sourceRefs,
            unresolvedRefs = evidence.unresolvedRefs,
            effectAuthorityGranted =
                evidence.effectAuthorityGranted,
        )
}

// [VXG RealForever]
