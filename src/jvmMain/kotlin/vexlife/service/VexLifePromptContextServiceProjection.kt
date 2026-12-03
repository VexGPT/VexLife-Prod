package vexlife.service

import vexlife.companion.DirectPromptContext

/**
 * Pure Product-service wire mapping for one already-formed durable prompt receipt.
 *
 * The receipt remains owned by DirectPromptContext / durable turn evidence. This projector performs
 * no source read, prompt formation, Memory selection, provider effect or historical reconstruction.
 * Both terminal Send responses and completed-turn Context GET reuse the same stable mapping.
 */
internal object VexLifePromptContextServiceProjection {
    fun project(
        receipt: DirectPromptContext.Receipt,
    ): VexLifeProdServiceContract.PromptContextProjection {
        val capabilitySnapshot =
            receipt.capabilityFrameSnapshot
        val capabilityFrame =
            if (
                receipt.capabilityFrameIncluded &&
                capabilitySnapshot !=
                null
            ) {
                VexLifeProdServiceContract.CapabilityFrameProjection(
                    frameRef =
                        requireNotNull(
                            receipt.capabilityFrameRef,
                        ) {
                            "capability frame snapshot is missing its frame ref"
                        },
                    semanticFingerprint =
                        requireNotNull(
                            receipt.capabilityFrameFingerprint,
                        ) {
                            "capability frame snapshot is missing its fingerprint"
                        },
                    sourceRefs =
                        receipt.capabilityFrameSourceRefs,
                    systemMessageSha256 =
                        requireNotNull(
                            receipt.capabilityFrameSystemMessageSha256,
                        ) {
                            "capability frame snapshot is missing its system-message hash"
                        },
                    estimatedSystemMessageTokens =
                        receipt.capabilityFrameEstimatedSystemMessageTokens,
                    availableCapabilityRefs =
                        capabilitySnapshot.availableCapabilityRefs,
                    heldCapabilityRefs =
                        capabilitySnapshot.heldCapabilityRefs,
                    unavailableCapabilityRefs =
                        capabilitySnapshot.unavailableCapabilityRefs,
                    unknownCapabilityRefs =
                        capabilitySnapshot.unknownCapabilityRefs,
                    omittedCapabilityRefs =
                        capabilitySnapshot.omittedCapabilityRefs,
                    omissionReasons =
                        capabilitySnapshot.omissionReasons,
                    tokenBudget =
                        capabilitySnapshot.tokenBudget,
                    usedTokens =
                        capabilitySnapshot.usedTokens,
                    truncated =
                        capabilitySnapshot.truncated,
                    effectAuthorityGranted =
                        capabilitySnapshot.effectAuthorityGranted,
                )
            } else {
                null
            }
    
        return VexLifeProdServiceContract.PromptContextProjection(
            receiptRef =
                receipt.receiptRef,
            semanticFingerprint =
                receipt.semanticFingerprint,
            contextMode =
                receipt.contextMode,
            priorConversationHeadSha256 =
                receipt.priorConversationHeadSha256,
            selectedConversationEventRefs =
                receipt.selectedConversationEventRefs,
            providerMessageSetSha256 =
                receipt.providerMessageSetSha256,
            providerMaterializedInputTokenEstimate =
                receipt.providerMaterializedInputTokenEstimate,
            inputTokenBudget =
                receipt.inputTokenBudget,
            reservedOutputTokens =
                receipt.reservedOutputTokens,
            hardTokenLimit =
                receipt.hardTokenLimit,
            wholeHistoryEventEnumerationPerformed =
                receipt.wholeHistoryEventEnumerationPerformed,
            memoryContextRef =
                receipt.memoryContextRef,
            memoryContextFingerprint =
                receipt.memoryContextFingerprint,
            memorySourceRefs =
                receipt.memorySourceRefs,
            memoryIncluded =
                receipt.memoryIncluded,
            memorySelectionPerformed =
                receipt.memorySelectionPerformed,
            crossThreadMemoryStatementRefs =
                receipt.crossThreadMemoryStatementRefs,
            crossThreadMemorySourceThreadRefs =
                receipt.crossThreadMemorySourceThreadRefs,
            crossThreadMemorySystemMessageSha256 =
                receipt.crossThreadMemorySystemMessageSha256,
            crossThreadMemoryEstimatedSystemMessageTokens =
                receipt.crossThreadMemoryEstimatedSystemMessageTokens,
            federatedConversationSourceState =
                receipt.federatedConversationSourceState,
            federatedConversationSourceThreadRefs =
                receipt.federatedConversationSourceThreadRefs,
            federatedConversationSourceEventRefs =
                receipt.federatedConversationSourceEventRefs,
            federatedConversationSourceBoundedOutTurnRefs =
                receipt.federatedConversationSourceBoundedOutTurnRefs,
            federatedConversationSourceBoundedOutThreadRefs =
                receipt.federatedConversationSourceBoundedOutThreadRefs,
            federatedConversationSourceFrontierThreadRefs =
                receipt.federatedConversationSourceFrontierThreadRefs,
            federatedConversationSourceFrontierThreadCount =
                receipt.federatedConversationSourceFrontierThreadCount,
            federatedConversationSourceFallbackThreadRefs =
                receipt.federatedConversationSourceFallbackThreadRefs,
            federatedConversationSourceGapThreadRefs =
                receipt.federatedConversationSourceGapThreadRefs,
            federatedConversationSourceSystemMessageSha256 =
                receipt.federatedConversationSourceSystemMessageSha256,
            federatedConversationSourceEstimatedSystemMessageTokens =
                receipt.federatedConversationSourceEstimatedSystemMessageTokens,
            trainingSelectionPerformed =
                receipt.trainingSelectionPerformed,
            browserContextIncluded =
                receipt.browserContextIncluded,
            browserContextRef =
                receipt.browserContextRef,
            browserPageUrl =
                receipt.browserPageUrl,
            browserTitle =
                receipt.browserTitle,
            browserContextSha256 =
                receipt.browserContextSha256,
            browserContextCharacters =
                receipt.browserContextCharacters,
            browserContextCapture =
                receipt.browserContextCapture,
            workingContinuityIncluded =
                receipt.workingContinuityIncluded,
            workingContinuityContextRef =
                receipt.workingContinuityContextRef,
            workingContinuityContextFingerprint =
                receipt.workingContinuityContextFingerprint,
            capabilityFrameIncluded =
                receipt.capabilityFrameIncluded,
            capabilityFrame =
                capabilityFrame,
            replyLanguage = receipt.personContext?.replyLanguage,
            replyLanguageName = receipt.personContext?.replyLanguageName,
            privateConversationsNotRemembered = receipt.personContext?.privateConversations?.size ?: 0,
            foundationalField =
                receipt.foundationalField?.let(
                    VexLifeFoundationalFieldServiceProjection::project,
                ),
            contextProfileRef = receipt.contextProfileRef,
            contextProfileRevision = receipt.contextProfileRevision,
            contextProfileFingerprint = receipt.contextProfileFingerprint,
            contextProfileFoundationMode = receipt.contextProfileFoundationMode,
            profileFoundationState = receipt.profileFoundationState,
            profileFoundationHeldReason = receipt.profileFoundationHeldReason,
            profileFoundationSystemMessageSha256 = receipt.profileFoundationSystemMessageSha256,
            profileFoundationEstimatedSystemMessageTokens =
                receipt.profileFoundationEstimatedSystemMessageTokens,
            profileFoundationSourceCharacters = receipt.profileFoundationSourceCharacters,
            contextComponents =
                receipt.contextComponents.map {
                    component ->
                    VexLifeProdServiceContract.ContextComponentProjection(
                        componentRef = component.componentRef,
                        stabilityClass = component.stabilityClass.name,
                        placementClass = component.placementClass.name,
                        logicalOrder = component.logicalOrder,
                        providerMessageIndex = component.providerMessageIndex,
                        sha256 = component.sha256,
                        sourceRefs = component.sourceRefs,
                    )
                },
            priorCompletedExchangeCount = receipt.priorCompletedExchangeCount,
            effectsPerformed =
                receipt.effectsPerformed,
        )
    }
}

// [VXG RealForever]
