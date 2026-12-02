package vexlife.service

import com.sun.net.httpserver.HttpExchange
import vexlife.foundational.VexLifeFoundationalField

/**
 * Read-only HTTP projection of the current Foundational Field.
 *
 * VexLifeFoundationalField remains the sole owner of reading, validation, projection and evidence.
 * This adapter only exposes that current observation through the stable Product service contract.
 * It grants no effect authority and does not become prompt, Context Profile or turn truth.
 */
internal class VexLifeFoundationalFieldServiceRoutes(
    private val httpBoundary: VexLifeProdHttpBoundary,
) {
    fun handleFoundationalField(
        exchange: HttpExchange,
    ) {
        httpBoundary.requireMethod(
            exchange,
            "GET",
        )
        httpBoundary.respondJson(
            exchange = exchange,
            status = 200,
            value = observeFoundationalField(),
        )
    }

    /**
     * Reads through the owner exactly as a turn does, projecting the whole Foundational Field budget.
     * Completed-turn supply remains on that turn's receipt and is never reconstructed from here.
     */
    private fun observeFoundationalField():
        VexLifeProdServiceContract.FoundationalFieldCurrentProjection {
        val reading =
            VexLifeFoundationalField.readCurrent()
        val projection =
            VexLifeFoundationalField.project(
                reading,
                VexLifeFoundationalField.KernelTokenBudget,
            )
        val current =
            reading as? VexLifeFoundationalField.Reading.Current

        return VexLifeProdServiceContract.FoundationalFieldCurrentProjection(
            schemaVersion =
                VexLifeProdServiceContract.FoundationalFieldSchema,
            foundationalField =
                foundationalFieldProjection(
                    projection.evidence,
                ),
            kernelText =
                projection.systemContent,
            unavailableDetail =
                (
                    reading as?
                        VexLifeFoundationalField.Reading.Unavailable
                )
                    ?.detail,
            purpose =
                current?.body?.purpose,
            parts =
                current
                    ?.body
                    ?.modules
                    .orEmpty()
                    .map {
                        VexLifeProdServiceContract.FoundationalFieldPartProjection(
                            moduleRef = it.moduleRef,
                            title = it.title,
                            question = it.question,
                            origins =
                                it.origins.map {
                                    origin ->
                                    origin.name
                                },
                            standing = it.standing.name,
                            provenance = it.provenance,
                            sourceRefs = it.sourceRefs,
                            kernel = it.kernel,
                            depth = it.depth,
                        )
                    },
            sources =
                current
                    ?.body
                    ?.sources
                    .orEmpty()
                    .map {
                        VexLifeProdServiceContract.FoundationalFieldSourceProjection(
                            sourceRef = it.sourceRef,
                            repository = it.repository,
                            commit = it.commit,
                            path = it.path,
                            blob = it.blob,
                            coverage = it.coverage,
                        )
                    },
            unresolved =
                current
                    ?.body
                    ?.unresolved
                    .orEmpty()
                    .map {
                        VexLifeProdServiceContract.FoundationalFieldUnresolvedProjection(
                            unresolvedRef = it.unresolvedRef,
                            moduleRefs = it.moduleRefs,
                            summary = it.summary,
                            note = it.note,
                        )
                    },
            revisions =
                current
                    ?.revisions
                    .orEmpty()
                    .map {
                        VexLifeProdServiceContract.FoundationalFieldRevisionProjection(
                            version = it.version,
                            bodySha256 = it.bodySha256,
                            recordedOn = it.recordedOn,
                            recordedBy = it.recordedBy,
                            summary = it.summary,
                            why = it.why,
                        )
                    },
            effectsPerformed = false,
        )
    }

    private fun foundationalFieldProjection(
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
