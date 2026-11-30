package vexlife.artifact

import java.nio.charset.StandardCharsets
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.UUID
import vexlife.contract.VexContractJson
import vexlife.contract.VexDurableContractFile
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationContract
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles
import vexlife.model.VexLifeVisualInputQualification
import vexlife.conversation.VexLifeConversationRetirementFrontier
import vexlife.filesystem.VexExclusiveFileLease

/**
 * Product-owned local custody for immutable human-supplied artifacts and their derived projections.
 *
 * Staging raw bytes or a projection creates no model reach. Model-visible attachment meaning begins
 * only when [bindRequest] records exact resources against an already-durable canonical Conversation
 * REQUEST event.
 */
class VexLifeLocalArtifactStore(
    productHome: Path,
) {
    private val home =
        VexOwnedPath.requireRoot(
            productHome,
            "VexLife-Prod Home",
        )

    init {
        requireNotNull(
            VexLifeProdHomeFiles.observeExisting(
                home,
            ),
        ) {
            "local artifact custody requires one canonical VexLife Home"
        }
    }

    internal fun retirementRequestRelationshipLockPath(
        companionLineageRef: String,
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            "runtime/vexlife-prod/request-resource-owner-locks/" +
                sha256(
                    (
                        companionLineageRef +
                            "|" +
                            threadRef
                    )
                        .toByteArray(
                            StandardCharsets.UTF_8,
                        ),
                )
                    .take(
                        32,
                    ) +
                ".lock",
        )

    internal fun retirementArtifactCustodyLockPath(
        artifactRef: String,
    ): Path {
        val artifactSha256 =
            requireNotNull(
                VexLifeLocalArtifact.sha256FromArtifactRef(
                    artifactRef,
                ),
            ) {
                "artifact custody lock requires one canonical artifact ref"
            }
        return VexOwnedPath.resolveInside(
            home,
            "runtime/vexlife-prod/artifact-custody-owner-locks/" +
                artifactSha256 +
                ".lock",
        )
    }

    fun storeOriginal(
        bytes: ByteArray,
    ): VexLifeLocalArtifact.OriginalArtifact {
        require(bytes.isNotEmpty()) {
            "local artifact bytes must not be empty"
        }
        require(
            bytes.size <=
                VexLifeLocalArtifact.MaximumOriginalBytes,
        ) {
            "local artifact bytes exceed the admitted raw-artifact bound"
        }

        val sha256 = sha256(bytes)
        val artifact =
            VexLifeLocalArtifact.OriginalArtifact(
                artifactRef = VexLifeLocalArtifact.refFor(sha256),
                sha256 = sha256,
                byteCount = bytes.size.toLong(),
                custodyRelativePath =
                    VexLifeLocalArtifact.artifactBytesRelativePath(
                        sha256,
                    ),
            )

        return withArtifactCustodyLocks(
            listOf(
                artifact.artifactRef,
            ),
        ) {
            writeImmutableBytes(
                relativePath = artifact.custodyRelativePath,
                bytes = bytes,
            )
            writeImmutableContract(
                relativePath =
                    VexLifeLocalArtifact.artifactMetadataRelativePath(
                        sha256,
                    ),
                value = artifact,
            )
            requireOriginal(
                artifact.artifactRef,
            )
        }
    }

    fun original(
        artifactRef: String,
    ): VexLifeLocalArtifact.OriginalArtifact? {
        val sha256 =
            VexLifeLocalArtifact.sha256FromArtifactRef(
                artifactRef,
            )
                ?: return null
        val path =
            VexOwnedPath.resolveInside(
                home,
                VexLifeLocalArtifact.artifactMetadataRelativePath(
                    sha256,
                ),
            )
        val artifact =
            VexDurableContractFile.read<VexLifeLocalArtifact.OriginalArtifact>(
                ownedRoot = home,
                path = path,
            )
                ?: return null

        require(
            artifact.artifactRef == artifactRef &&
                artifact.sha256 == sha256,
        ) {
            "local artifact metadata identity mismatch"
        }
        requireExactBytes(
            artifact,
        )
        return artifact
    }

    /**
     * Observe the current raw-byte realization for one historical artifact without changing custody.
     *
     * A null result means the immutable artifact metadata contract is absent. When metadata is
     * present, the existing [ExactArtifactFile] owner preserves Missing / InvalidSize / InvalidHash /
     * VerifiedReusable instead of collapsing those observations into one Boolean.
     */
    fun historicalOriginalFileClassification(
        artifactRef: String,
    ): ExactArtifactFile.Classification? {
        val sha256 =
            VexLifeLocalArtifact.sha256FromArtifactRef(
                artifactRef,
            )
                ?: return null
        val metadataPath =
            VexOwnedPath.resolveInside(
                home,
                VexLifeLocalArtifact.artifactMetadataRelativePath(
                    sha256,
                ),
            )
        val artifact =
            VexDurableContractFile.read<VexLifeLocalArtifact.OriginalArtifact>(
                ownedRoot = home,
                path = metadataPath,
            )
                ?: return null

        require(
            artifact.artifactRef == artifactRef &&
                artifact.sha256 == sha256,
        ) {
            "local artifact metadata identity mismatch"
        }

        return ExactArtifactFile.classify(
            path =
                VexOwnedPath.resolveInside(
                    home,
                    artifact.custodyRelativePath,
                ),
            expectedSha256 = artifact.sha256,
            expectedBytes = artifact.byteCount,
        )
    }

    fun rawBytes(
        artifactRef: String,
    ): ByteArray? {
        val artifact =
            original(
                artifactRef,
            )
                ?: return null
        return Files.readAllBytes(
            VexOwnedPath.resolveInside(
                home,
                artifact.custodyRelativePath,
            ),
        )
    }

    fun storeTextProjection(
        artifactRef: String,
        converterRef: String,
        text: String,
    ): VexLifeLocalArtifact.DerivedProjection =
        withArtifactCustodyLocks(
            listOf(
                artifactRef,
            ),
        ) {
        val original =
            requireOriginal(
                artifactRef,
            )
        require(text.isNotEmpty()) {
            "local artifact text projection must not be empty"
        }

        val textBytes =
            text.toByteArray(
                StandardCharsets.UTF_8,
            )
        require(
            textBytes.size <=
                VexLifeLocalArtifact.MaximumProjectionBytes,
        ) {
            "local artifact text projection exceeds the admitted readable bound"
        }
        val projectionSha256 =
            sha256(
                textBytes,
            )
        val identitySha256 =
            sha256(
                (
                    original.artifactRef +
                        "\n" +
                        converterRef +
                        "\n" +
                        projectionSha256
                ).toByteArray(
                    StandardCharsets.UTF_8,
                ),
            )
        val projection =
            VexLifeLocalArtifact.DerivedProjection(
                projectionRef =
                    VexLifeLocalArtifact.ProjectionRefPrefix +
                        identitySha256,
                originalArtifactRef = original.artifactRef,
                converterRef = converterRef,
                projectionSha256 = projectionSha256,
                byteCount = textBytes.size.toLong(),
                lineCount = lineCount(text),
                text = text,
            )

        writeImmutableContract(
            relativePath =
                VexLifeLocalArtifact.projectionRelativePath(
                    artifactSha256 = original.sha256,
                    projectionIdentitySha256 = identitySha256,
                ),
            value = projection,
        )

        requireTextProjection(
            artifactRef = artifactRef,
            projectionRef = projection.projectionRef,
        )
        }

    fun storeStaticImageProjection(
        artifactRef: String,
        adapterRef: String,
        mediaType: String,
        widthPixels: Int,
        heightPixels: Int,
    ): VexLifeLocalArtifact.StaticImageProjection =
        withArtifactCustodyLocks(
            listOf(
                artifactRef,
            ),
        ) {
        val original =
            requireOriginal(
                artifactRef,
            )
        val identitySha256 =
            staticImageProjectionIdentitySha256(
                artifactRef = original.artifactRef,
                adapterRef = adapterRef,
                mediaType = mediaType,
                widthPixels = widthPixels,
                heightPixels = heightPixels,
            )
        val projection =
            VexLifeLocalArtifact.StaticImageProjection(
                projectionRef =
                    VexLifeLocalArtifact.ProjectionRefPrefix +
                        identitySha256,
                originalArtifactRef = original.artifactRef,
                adapterRef = adapterRef,
                mediaType = mediaType,
                widthPixels = widthPixels,
                heightPixels = heightPixels,
            )

        writeImmutableContract(
            relativePath =
                VexLifeLocalArtifact.projectionRelativePath(
                    artifactSha256 = original.sha256,
                    projectionIdentitySha256 = identitySha256,
                ),
            value = projection,
        )

        requireStaticImageProjection(
            artifactRef = artifactRef,
            projectionRef = projection.projectionRef,
        )
        }

    fun projection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.DerivedProjection? =
        requestProjection(
            artifactRef = artifactRef,
            projectionRef = projectionRef,
        ) as? VexLifeLocalArtifact.DerivedProjection

    fun staticImageProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.StaticImageProjection? =
        requestProjection(
            artifactRef = artifactRef,
            projectionRef = projectionRef,
        ) as? VexLifeLocalArtifact.StaticImageProjection

    /**
     * Read one immutable request projection without asserting that its original artifact bytes are
     * still in current exact local custody.
     *
     * This preserves historical presentation metadata after later storage-lifecycle changes. It does
     * not make the projection model-readable: prompt/model/runtime paths continue through the strict
     * [requestProjection] read below.
     */
    fun historicalRequestProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestProjection? {
        val artifactSha256 =
            VexLifeLocalArtifact.sha256FromArtifactRef(
                artifactRef,
            )
                ?: return null
        val identitySha256 =
            VexLifeLocalArtifact.projectionIdentitySha256FromRef(
                projectionRef,
            )
                ?: return null
        val path =
            VexOwnedPath.resolveInside(
                home,
                VexLifeLocalArtifact.projectionRelativePath(
                    artifactSha256 = artifactSha256,
                    projectionIdentitySha256 = identitySha256,
                ),
            )
        val text =
            VexDurableContractFile.readText(
                ownedRoot = home,
                path = path,
            )
                ?: return null
        val projection =
            when (
                VexContractJson.schemaVersion(
                    text,
                )
            ) {
                VexLifeLocalArtifact.ProjectionSchema ->
                    VexContractJson.decode<VexLifeLocalArtifact.DerivedProjection>(
                        text,
                    )

                VexLifeLocalArtifact.StaticImageProjectionSchema ->
                    VexContractJson.decode<VexLifeLocalArtifact.StaticImageProjection>(
                        text,
                    )

                else ->
                    error(
                        "local artifact request projection schema is not admitted",
                    )
            }

        require(
            projection.projectionRef == projectionRef &&
                projection.originalArtifactRef == artifactRef &&
                requestProjectionIdentitySha256(
                    projection,
                ) ==
                identitySha256,
        ) {
            "local artifact request projection identity mismatch"
        }

        when (
            projection
        ) {
            is VexLifeLocalArtifact.DerivedProjection -> {
                val textBytes =
                    projection.text.toByteArray(
                        StandardCharsets.UTF_8,
                    )
                require(
                    sha256(textBytes) == projection.projectionSha256 &&
                        projection.byteCount == textBytes.size.toLong() &&
                        projection.lineCount == lineCount(projection.text),
                ) {
                    "local artifact projection content mismatch"
                }
            }

            is VexLifeLocalArtifact.StaticImageProjection -> Unit
        }

        return projection
    }

    fun requestProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestProjection? {
        val projection =
            historicalRequestProjection(
                artifactRef = artifactRef,
                projectionRef = projectionRef,
            )
                ?: return null
        requireOriginal(
            artifactRef,
        )
        return projection
    }

    fun storeVisualInterpretation(
        request: DirectConversationStore.Event,
        attachment: VexLifeLocalArtifact.RequestAttachment,
        interpreterRef: String,
        evidence: VexLifeVisualInputQualification.QualifiedRuntimeEvidence,
        text: String,
    ): VexLifeLocalArtifact.RequestVisualInterpretation {
        val ownerLock =
            retirementRequestRelationshipLockPath(
                companionLineageRef = request.companionLineageRef,
                threadRef = request.threadRef,
            )
        VexOwnedPath.ensureParent(
            home,
            ownerLock,
        )
        return VexExclusiveFileLease
            .acquire(
                ownerLock,
            )
            .use {
                VexLifeConversationRetirementFrontier.requireNotRetired(
                    productHome = home,
                    threadRef = request.threadRef,
                )

        require(request.eventKind == VexLifeConversationContract.RequestKind) {
            "visual interpretation may bind only to a canonical Conversation REQUEST"
        }
        val currentEvidence = VexLifeVisualInputQualification.validate(evidence)
        val binding =
            requireNotNull(bindingFor(request.eventHash)) {
                "visual interpretation requires one durable request-resource binding"
            }
        require(
            binding.requestEventRef == request.eventRef &&
                binding.requestContentHash == request.contentHash &&
                attachment in binding.attachments
        ) {
            "visual interpretation attachment does not belong to the exact REQUEST"
        }
        requireStaticImageProjection(
            artifactRef = attachment.artifactRef,
            projectionRef = attachment.projectionRef,
        )
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        require(
            bytes.isNotEmpty() &&
                bytes.size <= VexLifeLocalArtifact.MaximumVisualInterpretationBytes
        ) {
            "visual interpretation text is empty or outside the admitted bound"
        }
        val interpretationSha256 = sha256(bytes)
        val identitySha256 =
            visualInterpretationIdentitySha256(
                requestEventHash = request.eventHash,
                artifactRef = attachment.artifactRef,
                projectionRef = attachment.projectionRef,
                interpreterRef = interpreterRef,
                visualRuntimeEvidenceSchemaVersion =
                    currentEvidence.schemaVersion,
                visualEvidenceRef = currentEvidence.evidenceRef,
                visualRealizationRef = currentEvidence.realizationRef,
                visualModelRef = currentEvidence.modelRef,
                visualArtifactRef = currentEvidence.artifactRef,
                visualArtifactContentSetSha256 =
                    currentEvidence.artifactContentSetSha256,
                visualRuntimeFamilyRef =
                    currentEvidence.runtimeFamilyRef,
                visualPythonVersion =
                    currentEvidence.pythonVersion,
                visualMlxVlmVersion =
                    currentEvidence.mlxVlmVersion,
                visualMlxVersion =
                    currentEvidence.mlxVersion,
                visualTransformersVersion =
                    currentEvidence.transformersVersion,
                qualificationSourceRef =
                    currentEvidence.qualificationSourceRef,
                qualificationReturnSha256 =
                    currentEvidence.qualificationReturnSha256,
                environmentFingerprintSha256 =
                    currentEvidence.environmentFingerprintSha256,
                interpretationSha256 = interpretationSha256,
            )
        val interpretation =
            VexLifeLocalArtifact.RequestVisualInterpretation(
                interpretationRef =
                    VexLifeLocalArtifact.VisualInterpretationRefPrefix + identitySha256,
                requestEventRef = request.eventRef,
                requestEventHash = request.eventHash,
                requestContentHash = request.contentHash,
                turnRef = request.turnRef,
                requestMessageRef = request.messageRef,
                artifactRef = attachment.artifactRef,
                projectionRef = attachment.projectionRef,
                interpreterRef = interpreterRef,
                visualRuntimeEvidenceSchemaVersion =
                    currentEvidence.schemaVersion,
                visualEvidenceRef = currentEvidence.evidenceRef,
                visualRealizationRef = currentEvidence.realizationRef,
                visualModelRef = currentEvidence.modelRef,
                visualArtifactRef = currentEvidence.artifactRef,
                visualArtifactContentSetSha256 = currentEvidence.artifactContentSetSha256,
                visualRuntimeFamilyRef =
                    currentEvidence.runtimeFamilyRef,
                visualPythonVersion =
                    currentEvidence.pythonVersion,
                visualMlxVlmVersion =
                    currentEvidence.mlxVlmVersion,
                visualMlxVersion =
                    currentEvidence.mlxVersion,
                visualTransformersVersion =
                    currentEvidence.transformersVersion,
                qualificationSourceRef = currentEvidence.qualificationSourceRef,
                qualificationReturnSha256 =
                    currentEvidence.qualificationReturnSha256,
                environmentFingerprintSha256 = currentEvidence.environmentFingerprintSha256,
                interpretationSha256 = interpretationSha256,
                byteCount = bytes.size.toLong(),
                lineCount = lineCount(text),
                text = text,
            )
        writeImmutableContract(
            relativePath =
                VexLifeLocalArtifact.requestVisualInterpretationRelativePath(
                    requestEventHash = request.eventHash,
                    projectionRef = attachment.projectionRef,
                ),
            value = interpretation,
        )
        return requireNotNull(
            visualInterpretationFor(
                requestEventHash = request.eventHash,
                projectionRef = attachment.projectionRef,
            ),
        ) {
            "request visual interpretation did not re-observe"
        }
            }
    }

    /**
     * Read one immutable historical REQUEST + projection -> visual interpretation relationship
     * without requiring that the original/projection bytes remain in current Product custody.
     *
     * Storage-lifecycle planning uses this weaker observation so request-local derived content does
     * not disappear from retirement accounting merely because shared/raw custody changed later.
     */
    fun historicalVisualInterpretationFor(
        requestEventHash: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestVisualInterpretation? {
        val binding =
            historicalBindingFor(
                requestEventHash,
            )
                ?: return null
        val attachment =
            visualInterpretationAttachment(
                binding = binding,
                projectionRef = projectionRef,
            )
                ?: return null
        return readVisualInterpretation(
            binding = binding,
            attachment = attachment,
            projectionRef = projectionRef,
        )
    }

    fun visualInterpretationFor(
        requestEventHash: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestVisualInterpretation? {
        val binding =
            bindingFor(
                requestEventHash,
            )
                ?: return null
        val attachment =
            visualInterpretationAttachment(
                binding = binding,
                projectionRef = projectionRef,
            )
                ?: return null
        requireStaticImageProjection(
            artifactRef = attachment.artifactRef,
            projectionRef = projectionRef,
        )
        return readVisualInterpretation(
            binding = binding,
            attachment = attachment,
            projectionRef = projectionRef,
        )
    }

    private fun visualInterpretationAttachment(
        binding: VexLifeLocalArtifact.RequestBinding,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestAttachment? {
        val matchingAttachments =
            binding.attachments.filter {
                it.projectionRef ==
                    projectionRef
            }
        if (
            matchingAttachments.isEmpty()
        ) {
            return null
        }
        val attachment =
            matchingAttachments.first()
        require(
            matchingAttachments.all {
                it.artifactRef ==
                    attachment.artifactRef
            },
        ) {
            "duplicate request image projections disagree on exact artifact identity"
        }
        return attachment
    }

    private fun readVisualInterpretation(
        binding: VexLifeLocalArtifact.RequestBinding,
        attachment: VexLifeLocalArtifact.RequestAttachment,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestVisualInterpretation? {
        val interpretation =
            VexDurableContractFile.read<VexLifeLocalArtifact.RequestVisualInterpretation>(
                ownedRoot = home,
                path =
                    VexOwnedPath.resolveInside(
                        home,
                        VexLifeLocalArtifact.requestVisualInterpretationRelativePath(
                            requestEventHash =
                                binding.requestEventHash,
                            projectionRef =
                                projectionRef,
                        ),
                    ),
            ) ?: return null
        val bytes =
            interpretation.text.toByteArray(
                StandardCharsets.UTF_8,
            )
        VexLifeVisualInputQualification.validate(
            VexLifeVisualInputQualification.QualifiedRuntimeEvidence(
                schemaVersion =
                    interpretation.visualRuntimeEvidenceSchemaVersion,
                evidenceRef =
                    interpretation.visualEvidenceRef,
                realizationRef =
                    interpretation.visualRealizationRef,
                modelRef =
                    interpretation.visualModelRef,
                artifactRef =
                    interpretation.visualArtifactRef,
                artifactContentSetSha256 =
                    interpretation.visualArtifactContentSetSha256,
                runtimeFamilyRef =
                    interpretation.visualRuntimeFamilyRef,
                pythonVersion =
                    interpretation.visualPythonVersion,
                mlxVlmVersion =
                    interpretation.visualMlxVlmVersion,
                mlxVersion =
                    interpretation.visualMlxVersion,
                transformersVersion =
                    interpretation.visualTransformersVersion,
                environmentFingerprintSha256 =
                    interpretation.environmentFingerprintSha256,
                qualificationSourceRef =
                    interpretation.qualificationSourceRef,
                qualificationReturnSha256 =
                    interpretation.qualificationReturnSha256,
            ),
        )
        val expectedIdentity =
            visualInterpretationIdentitySha256(
                requestEventHash =
                    interpretation.requestEventHash,
                artifactRef =
                    interpretation.artifactRef,
                projectionRef =
                    interpretation.projectionRef,
                interpreterRef =
                    interpretation.interpreterRef,
                visualRuntimeEvidenceSchemaVersion =
                    interpretation.visualRuntimeEvidenceSchemaVersion,
                visualEvidenceRef =
                    interpretation.visualEvidenceRef,
                visualRealizationRef =
                    interpretation.visualRealizationRef,
                visualModelRef =
                    interpretation.visualModelRef,
                visualArtifactRef =
                    interpretation.visualArtifactRef,
                visualArtifactContentSetSha256 =
                    interpretation.visualArtifactContentSetSha256,
                visualRuntimeFamilyRef =
                    interpretation.visualRuntimeFamilyRef,
                visualPythonVersion =
                    interpretation.visualPythonVersion,
                visualMlxVlmVersion =
                    interpretation.visualMlxVlmVersion,
                visualMlxVersion =
                    interpretation.visualMlxVersion,
                visualTransformersVersion =
                    interpretation.visualTransformersVersion,
                qualificationSourceRef =
                    interpretation.qualificationSourceRef,
                qualificationReturnSha256 =
                    interpretation.qualificationReturnSha256,
                environmentFingerprintSha256 =
                    interpretation.environmentFingerprintSha256,
                interpretationSha256 =
                    interpretation.interpretationSha256,
            )
        require(
            interpretation.requestEventRef ==
                binding.requestEventRef &&
                interpretation.requestEventHash ==
                    binding.requestEventHash &&
                interpretation.requestContentHash ==
                    binding.requestContentHash &&
                interpretation.turnRef ==
                    binding.turnRef &&
                interpretation.requestMessageRef ==
                    binding.requestMessageRef &&
                interpretation.artifactRef ==
                    attachment.artifactRef &&
                interpretation.projectionRef ==
                    attachment.projectionRef &&
                interpretation.interpretationRef ==
                    VexLifeLocalArtifact.VisualInterpretationRefPrefix +
                    expectedIdentity &&
                interpretation.interpretationSha256 ==
                    sha256(
                        bytes,
                    ) &&
                interpretation.byteCount ==
                    bytes.size.toLong() &&
                interpretation.lineCount ==
                    lineCount(
                        interpretation.text,
                    )
        ) {
            "request visual interpretation identity/content mismatch"
        }
        return interpretation
    }

    /**
     * Bind already-staged artifacts to one exact durable human REQUEST.
     *
     * The request content is never rewritten. This sidecar is the only attachment manifest for the
     * request and is immutable once written.
     */
    fun bindRequest(
        request: DirectConversationStore.Event,
        attachments: List<VexLifeLocalArtifact.RequestAttachment>,
    ): VexLifeLocalArtifact.RequestBinding {
        val ownerLock =
            retirementRequestRelationshipLockPath(
                companionLineageRef = request.companionLineageRef,
                threadRef = request.threadRef,
            )
        VexOwnedPath.ensureParent(
            home,
            ownerLock,
        )
        return VexExclusiveFileLease
            .acquire(
                ownerLock,
            )
            .use {
                VexLifeConversationRetirementFrontier.requireNotRetired(
                    productHome = home,
                    threadRef = request.threadRef,
                )

                withArtifactCustodyLocks(
                    attachments.map(
                        VexLifeLocalArtifact.RequestAttachment::artifactRef,
                    ),
                ) {
        require(
            request.eventKind ==
                VexLifeConversationContract.RequestKind,
        ) {
            "local artifacts may bind only to a canonical Conversation REQUEST"
        }
        require(
            attachments.size in
                1..VexLifeLocalArtifact.MaximumPerRequest,
        ) {
            "request artifact count is outside the admitted range"
        }

        attachments.forEach {
            attachment ->
            requireOriginal(
                attachment.artifactRef,
            )
            requireRequestProjection(
                artifactRef = attachment.artifactRef,
                projectionRef = attachment.projectionRef,
            )
        }

        val binding =
            VexLifeLocalArtifact.RequestBinding(
                requestEventRef = request.eventRef,
                requestEventHash = request.eventHash,
                requestContentHash = request.contentHash,
                turnRef = request.turnRef,
                requestMessageRef = request.messageRef,
                attachments = attachments.toList(),
            )

        writeImmutableContract(
            relativePath =
                VexLifeLocalArtifact.requestBindingRelativePath(
                    request.eventHash,
                ),
            value = binding,
        )

        requireNotNull(
            bindingFor(
                request.eventHash,
            ),
        ) {
            "request artifact binding did not re-observe"
        }
                }
            }
    }

    /**
     * Read the immutable historical REQUEST -> resource relationship without asserting that every
     * referenced resource is still in current exact local custody.
     *
     * This is intentionally weaker than [bindingFor]. It exists for historical human projection and
     * storage-lifecycle accounting, where "this resource was sent with this request" must remain
     * distinguishable from "the original/projection bytes are still available now."
     */
    fun historicalBindingFor(
        requestEventHash: String,
    ): VexLifeLocalArtifact.RequestBinding? {
        val path =
            VexOwnedPath.resolveInside(
                home,
                VexLifeLocalArtifact.requestBindingRelativePath(
                    requestEventHash,
                ),
            )
        val binding =
            VexDurableContractFile.read<VexLifeLocalArtifact.RequestBinding>(
                ownedRoot = home,
                path = path,
            )
                ?: return null

        require(
            binding.requestEventHash ==
                requestEventHash,
        ) {
            "request artifact binding identity mismatch"
        }
        return binding
    }

    /**
     * Read one request binding only when every referenced artifact/projection remains in exact
     * Product custody.
     *
     * Prompt/model/runtime paths use this strict read. Historical presentation should use
     * [historicalBindingFor] first and observe resource custody separately.
     */
    fun bindingFor(
        requestEventHash: String,
    ): VexLifeLocalArtifact.RequestBinding? {
        val binding =
            historicalBindingFor(
                requestEventHash,
            )
                ?: return null
        binding.attachments.forEach {
            attachment ->
            requireRequestProjection(
                artifactRef = attachment.artifactRef,
                projectionRef = attachment.projectionRef,
            )
        }
        return binding
    }

    private inline fun <T> withArtifactCustodyLocks(
        artifactRefs: Collection<String>,
        realization: () -> T,
    ): T {
        val locks =
            mutableListOf<VexExclusiveFileLease.Held>()
        try {
            artifactRefs
                .distinct()
                .sorted()
                .forEach {
                    artifactRef ->
                    val lockPath =
                        retirementArtifactCustodyLockPath(
                            artifactRef,
                        )
                    VexOwnedPath.ensureParent(
                        home,
                        lockPath,
                    )
                    locks +=
                        VexExclusiveFileLease.acquire(
                            lockPath,
                        )
                }
            return realization()
        } finally {
            locks
                .asReversed()
                .forEach {
                    it.close()
                }
        }
    }

    private fun requireOriginal(
        artifactRef: String,
    ): VexLifeLocalArtifact.OriginalArtifact =
        requireNotNull(
            original(
                artifactRef,
            ),
        ) {
            "local artifact is not in exact Product custody: " +
                artifactRef
        }

    private fun requireTextProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.DerivedProjection =
        requireNotNull(
            projection(
                artifactRef = artifactRef,
                projectionRef = projectionRef,
            ),
        ) {
            "local artifact text projection is not in exact Product custody: " +
                projectionRef
        }

    private fun requireRequestProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.RequestProjection =
        requireNotNull(
            requestProjection(
                artifactRef = artifactRef,
                projectionRef = projectionRef,
            ),
        ) {
            "local artifact request projection is not in exact Product custody: " +
                projectionRef
        }

    private fun requireStaticImageProjection(
        artifactRef: String,
        projectionRef: String,
    ): VexLifeLocalArtifact.StaticImageProjection =
        requireNotNull(
            staticImageProjection(
                artifactRef = artifactRef,
                projectionRef = projectionRef,
            ),
        ) {
            "local artifact static image projection is not in exact Product custody: " +
                projectionRef
        }

    private fun requireExactBytes(
        artifact: VexLifeLocalArtifact.OriginalArtifact,
    ) {
        val path =
            VexOwnedPath.resolveInside(
                home,
                artifact.custodyRelativePath,
            )
        require(
            ExactArtifactFile.classify(
                path = path,
                expectedSha256 = artifact.sha256,
                expectedBytes = artifact.byteCount,
            ) is ExactArtifactFile.Classification.VerifiedReusable,
        ) {
            "local artifact raw-byte custody is not exact: " +
                artifact.artifactRef
        }
    }

    private inline fun <reified T> writeImmutableContract(
        relativePath: String,
        value: T,
    ) {
        val bytes =
            (
                VexContractJson.encode(
                    value,
                ) +
                    "\n"
            ).toByteArray(
                StandardCharsets.UTF_8,
            )

        writeImmutableBytes(
            relativePath = relativePath,
            bytes = bytes,
        )

        val observed =
            VexDurableContractFile.read<T>(
                ownedRoot = home,
                path =
                    VexOwnedPath.resolveInside(
                        home,
                        relativePath,
                    ),
            )
        require(
            observed ==
                value,
        ) {
            "immutable local artifact contract disagrees with the requested value: " +
                relativePath
        }
    }

    private fun writeImmutableBytes(
        relativePath: String,
        bytes: ByteArray,
    ) {
        require(bytes.isNotEmpty()) {
            "immutable local artifact bytes must not be empty"
        }

        val path =
            VexOwnedPath.resolveInside(
                home,
                relativePath,
            )
        VexOwnedPath.ensureParent(
            home,
            path,
        )

        val expectedSha256 =
            sha256(
                bytes,
            )

        if (
            Files.exists(
                path,
                LinkOption.NOFOLLOW_LINKS,
            )
        ) {
            requireExactFile(
                path = path,
                sha256 = expectedSha256,
                byteCount = bytes.size.toLong(),
            )
            return
        }

        val temporary =
            path.resolveSibling(
                "." +
                    path.fileName +
                    ".partial-" +
                    UUID.randomUUID(),
            )

        try {
            Files.write(
                temporary,
                bytes,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
            )
            VexDurableContractFile.secureFile(
                temporary,
            )
            try {
                Files.move(
                    temporary,
                    path,
                    StandardCopyOption.ATOMIC_MOVE,
                )
            } catch (
                _: FileAlreadyExistsException,
            ) {
                // Another identical content-addressed writer may have won the race.
            } catch (
                _: AtomicMoveNotSupportedException,
            ) {
                error(
                    "atomic local artifact publication is unavailable for " +
                        path,
                )
            }
        } finally {
            Files.deleteIfExists(
                temporary,
            )
        }

        requireExactFile(
            path = path,
            sha256 = expectedSha256,
            byteCount = bytes.size.toLong(),
        )
        VexDurableContractFile.secureFile(
            path,
        )
    }

    private fun requireExactFile(
        path: Path,
        sha256: String,
        byteCount: Long,
    ) {
        require(
            ExactArtifactFile.classify(
                path = path,
                expectedSha256 = sha256,
                expectedBytes = byteCount,
            ) is ExactArtifactFile.Classification.VerifiedReusable,
        ) {
            "immutable local artifact path already contains different bytes: " +
                path
        }
    }

    private fun projectionIdentitySha256(
        projection: VexLifeLocalArtifact.DerivedProjection,
    ): String =
        sha256(
            (
                projection.originalArtifactRef +
                    "\n" +
                    projection.converterRef +
                    "\n" +
                    projection.projectionSha256
            ).toByteArray(
                StandardCharsets.UTF_8,
            ),
        )

    private fun requestProjectionIdentitySha256(
        projection: VexLifeLocalArtifact.RequestProjection,
    ): String =
        when (
            projection
        ) {
            is VexLifeLocalArtifact.DerivedProjection ->
                projectionIdentitySha256(
                    projection,
                )

            is VexLifeLocalArtifact.StaticImageProjection ->
                staticImageProjectionIdentitySha256(
                    artifactRef = projection.originalArtifactRef,
                    adapterRef = projection.adapterRef,
                    mediaType = projection.mediaType,
                    widthPixels = projection.widthPixels,
                    heightPixels = projection.heightPixels,
                )
        }

    private fun visualInterpretationIdentitySha256(
        requestEventHash: String,
        artifactRef: String,
        projectionRef: String,
        interpreterRef: String,
        visualRuntimeEvidenceSchemaVersion: String,
        visualEvidenceRef: String,
        visualRealizationRef: String,
        visualModelRef: String,
        visualArtifactRef: String,
        visualArtifactContentSetSha256: String,
        visualRuntimeFamilyRef: String,
        visualPythonVersion: String,
        visualMlxVlmVersion: String,
        visualMlxVersion: String,
        visualTransformersVersion: String,
        qualificationSourceRef: String,
        qualificationReturnSha256: String,
        environmentFingerprintSha256: String,
        interpretationSha256: String,
    ): String =
        sha256(
            (
                requestEventHash +
                    "\n" +
                    artifactRef +
                    "\n" +
                    projectionRef +
                    "\n" +
                    interpreterRef +
                    "\n" +
                    visualRuntimeEvidenceSchemaVersion +
                    "\n" +
                    visualEvidenceRef +
                    "\n" +
                    visualRealizationRef +
                    "\n" +
                    visualModelRef +
                    "\n" +
                    visualArtifactRef +
                    "\n" +
                    visualArtifactContentSetSha256 +
                    "\n" +
                    visualRuntimeFamilyRef +
                    "\n" +
                    visualPythonVersion +
                    "\n" +
                    visualMlxVlmVersion +
                    "\n" +
                    visualMlxVersion +
                    "\n" +
                    visualTransformersVersion +
                    "\n" +
                    qualificationSourceRef +
                    "\n" +
                    qualificationReturnSha256 +
                    "\n" +
                    environmentFingerprintSha256 +
                    "\n" +
                    interpretationSha256
            ).toByteArray(
                StandardCharsets.UTF_8,
            ),
        )

    private fun staticImageProjectionIdentitySha256(
        artifactRef: String,
        adapterRef: String,
        mediaType: String,
        widthPixels: Int,
        heightPixels: Int,
    ): String =
        sha256(
            (
                artifactRef +
                    "\n" +
                    adapterRef +
                    "\n" +
                    mediaType +
                    "\n" +
                    widthPixels +
                    "x" +
                    heightPixels
            ).toByteArray(
                StandardCharsets.UTF_8,
            ),
        )

    private fun lineCount(
        text: String,
    ): Int =
        text
            .removeSuffix(
                "\n",
            )
            .count {
                it ==
                    '\n'
            } +
            1

    private fun sha256(
        bytes: ByteArray,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                bytes,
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
