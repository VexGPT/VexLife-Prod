package vexlife.conversation

import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import vexlife.contract.VexContractJson
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles
import vexlife.model.heretic.HereticProductIdentity

/**
 * Durable direct personal Conversation owner over the canonical lived VexLife Home.
 *
 * This class preserves the accepted VexLife event/context/head vocabulary and lineage on disk while
 * exposing a Kotlin convenience projection to callers. It does not own Memory, provider invocation,
 * runtime evidence meaning or presentation.
 *
 * Current head advances only after the exact REQUEST, RESPONSE and bounded canonical context are
 * durable. Historical v1 and Semantic Relay v2 events are read under their accepted contracts;
 * product-local authoring remains v1 until a rightful Semantic Relay author supplies metadata.
 */
class DirectConversationStore(
    productHome: Path,
    private val threadRef: String = DirectConversationIdentity.ThreadRef,
    private val channelRef: String = DirectConversationIdentity.ChannelRef,
) {
    private var attemptIndex: DirectConversationAttemptIndex? =
        null

    init {
        requireSafeRef(
            threadRef,
            "threadRef",
        )
        requireSafeRef(
            channelRef,
            "channelRef",
        )
    }

    internal constructor(
        productHome: Path,
        attemptIndex: DirectConversationAttemptIndex,
        threadRef: String = DirectConversationIdentity.ThreadRef,
        channelRef: String = DirectConversationIdentity.ChannelRef,
    ) : this(
        productHome = productHome,
        threadRef = threadRef,
        channelRef = channelRef,
    ) {
        require(
            attemptIndex.threadRef ==
                threadRef,
        ) {
            "Conversation attempt index belongs to another thread"
        }
        this.attemptIndex =
            attemptIndex
    }

    companion object {
        const val EventSchema =
            VexLifeConversationContract.EventSchemaV1

        const val HeadSchema =
            VexLifeConversationContract.HeadSchema

        const val ContextSchema =
            VexLifeConversationContract.ContextSchema

        const val ThreadWriterLeaseSchema =
            "vexlife.thread-writer-lease/v1"

        const val AddressSchema =
            "vexlife.lived-companion-address/v1"

        private const val InstancePrefix =
            "instance.vexlife.local-process"
    }

    @Serializable
    private data class AddressCore(
        val schemaVersion: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val projectRef: String,
        val threadRef: String,
        val channelRef: String,
        val companionRoleRef: String,
        val formedAt: String,
    )

    @Serializable
    data class AddressRecord(
        val schemaVersion: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val projectRef: String,
        val threadRef: String,
        val channelRef: String,
        val companionRoleRef: String,
        val formedAt: String,
        val addressSha256: String,
    )

    /**
     * Kotlin convenience projection of one canonical durable event.
     *
     * Compatibility aliases ending in Sha256 retain the pre-realignment caller surface only; the
     * durable VexLife field is eventHash/priorEventHash/contentHash.
     */
    data class Event internal constructor(
        val schemaVersion: String,
        val eventKind: String,
        val eventRef: String,
        val eventHash: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val instanceRef: String,
        val threadRef: String,
        val channelRef: String,
        val turnRef: String,
        val messageRef: String,
        val speakerRef: String,
        val recipientRefs: List<String>,
        val sequence: Long,
        val priorEventHash: String?,
        val content: String,
        val contentHash: String,
        val semanticRelay: JsonObject?,
        val providerRef: String?,
        val endpointProfileRef: String?,
        val sanitizedEndpointOrigin: String?,
        val modelNameOrBoundedTestProfileRef: String?,
        val privacyClass: String,
        val formedAt: String,
    ) {
        val eventSha256: String
            get() =
                eventHash

        val priorEventSha256: String?
            get() =
                priorEventHash

        val contentSha256: String
            get() =
                contentHash

        val endpointOrigin: String?
            get() =
                sanitizedEndpointOrigin

        val model: String?
            get() =
                modelNameOrBoundedTestProfileRef
    }

    /**
     * Kotlin projection of the canonical head plus the exact request event hash discovered from the
     * bound event pair. requestEventHash is not a persisted Head field in current VexLife.
     */
    data class Head internal constructor(
        val schemaVersion: String,
        val conversationHeadSha256: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val instanceRef: String,
        val threadRef: String,
        val turnRef: String,
        val requestMessageRef: String,
        val responseMessageRef: String,
        val requestEventHash: String,
        val eventHash: String,
        val contextSha256: String,
        val contextPath: String,
        val sequence: Long,
        val priorConversationHeadSha256: String?,
        val formedAt: String,
    ) {
        val requestEventSha256: String
            get() =
                requestEventHash

        val responseEventSha256: String
            get() =
                eventHash
    }

    @ConsistentCopyVisibility
    data class AbandonedAttempt internal constructor(
        val requestEvent: Event,
        val responseEventOrNull: Event?,
    )

    data class Snapshot(
        val head: Head?,
        val events: List<Event>,
        val canonicalEvents: List<Event>,
        /**
         * Exact immutable completed-head projections already validated while this full snapshot was
         * formed. This is canonical snapshot evidence, not a second head ledger.
         */
        val completedHeads: List<Head>,
        val abandonedAttempts: List<AbandonedAttempt>,
    )

    @ConsistentCopyVisibility
    data class RequestAdmission internal constructor(
        val requestMessageRef: String,
        val head: Head?,
        val matchingCanonicalEvents: List<Event>,
        val matchingAbandonedAttempt: AbandonedAttempt?,
        val wholeHistoryEventEnumerationPerformed: Boolean,
    )

    @ConsistentCopyVisibility
    data class RequestEventLookup internal constructor(
        val requestEvent: Event?,
        val wholeHistoryEventEnumerationPerformed: Boolean,
        val derivedIndexRebuilt: Boolean,
    )

    @ConsistentCopyVisibility
    data class ImmediatePriorCompletedTurn internal constructor(
        val head: Head,
        val requestEvent: Event,
        val responseEvent: Event,
        val exactEventFileReadCount: Int,
        val wholeHistoryEventEnumerationPerformed: Boolean,
    )

    @ConsistentCopyVisibility
    data class CurrentHeadCoordinate internal constructor(
        val conversationHeadSha256: String,
        val priorConversationHeadSha256: String?,
        val sequence: Long,
    )

    @ConsistentCopyVisibility
    data class HistoricalCompletedTurn internal constructor(
        val head: Head,
        val requestEvent: Event,
        val responseEvent: Event,
        val exactEventFileReadCount: Int,
        val currentCommittedLineageVerified: Boolean,
    )

    @ConsistentCopyVisibility
    data class RecentCompletedConversation internal constructor(
        val events: List<Event>,
        val exactEventFileReadCount: Int,
        val exactHeadFileReadCount: Int,
        val wholeHistoryEventEnumerationPerformed: Boolean,
    )

    data class EventAddress(
        val sequence: Long,
        val eventRef: String,
        val eventHash: String,
    )

    /**
     * Immutable completed-turn coordinate for bounded Conversation reading.
     *
     * The head identity is source-owned and remains stable when newer turns append. The turn/sequence
     * fields make a transported boundary self-checking without creating browser/page-number authority.
     */
    data class CompletedTurnCoordinate(
        val conversationHeadSha256: String,
        val turnRef: String,
        val responseSequence: Long,
    )

    /**
     * Bounded source-ordered projection of complete durable Conversation turns.
     *
     * This is a read view over canonical Conversation truth, not another history/index owner.
     */
    @ConsistentCopyVisibility
    data class ConversationReadWindow internal constructor(
        val currentHead: CurrentHeadCoordinate?,
        val events: List<Event>,
        val oldestReturned: CompletedTurnCoordinate?,
        val newestReturned: CompletedTurnCoordinate?,
        val hasOlder: Boolean,
        val exactEventFileReadCount: Int,
        val exactHeadFileReadCount: Int,
        val exactContextFileReadCount: Int,
        val wholeHistoryEventEnumerationPerformed: Boolean,
    )

    @ConsistentCopyVisibility
    data class ExactConversationReturn internal constructor(
        val events: List<Event>,
        val exactEventFileReadCount: Int,
        val exactHeadFileReadCount: Int,
        val wholeHistoryHeadTraversalPerformed: Boolean,
        val effectsPerformed: Boolean = false,
    )

    @Serializable
    private data class ThreadWriterLeaseCore(
        val schemaVersion: String,
        val companionLineageRef: String,
        val threadRef: String,
        val instanceRef: String,
        val lockToken: String,
        val pid: Long,
        val formedAt: String,
    )

    @Serializable
    private data class ThreadWriterLease(
        val schemaVersion: String,
        val companionLineageRef: String,
        val threadRef: String,
        val instanceRef: String,
        val lockToken: String,
        val pid: Long,
        val formedAt: String,
        val leaseSha256: String,
    )

    data class ThreadWriterCurrentness(
        val state: String,
        val ownerState: String?,
        val instanceRef: String?,
        val leaseSha256: String?,
        val recoveryRequired: Boolean,
    )

    private inner class HeldThreadWriterLease(
        private val lease: ThreadWriterLease,
    ) : AutoCloseable {
        private var closed =
            false

        override fun close() {
            if (
                closed
            ) {
                return
            }
            closed =
                true

            val current =
                requireNotNull(
                    VexDurableContractFile.read<ThreadWriterLease>(
                        ownedRoot = productHome,
                        path = lockPath,
                    ),
                ) {
                    "canonical thread writer lease disappeared before release"
                }
            require(
                current ==
                    lease &&
                    validateThreadLease(
                        current,
                    )
            ) {
                "canonical thread writer lease changed before release"
            }
            require(
                Files.deleteIfExists(
                    lockPath,
                ),
            ) {
                "canonical thread writer lease could not be released"
            }
        }
    }

    inner class Locked internal constructor(
        val instanceRef: String,
    ) {
        /*
         * One writer lease may own at most one in-flight canonical request. This is ephemeral
         * custody only: durable Conversation remains the authority, and a later lease with no
         * matching in-memory custody falls back to the full recovery/classification path.
         */
        private var pendingRequest: Event? =
            null
        private var pendingResponse: Event? =
            null
        private var reusableAdmissionSnapshot: RequestAdmission? =
            null

        /** Canonical Home-owned person identity used by request/response participant formation. */
        fun canonicalPersonRef(): String =
            installation.personRef

        /** Exact addressed Conversation thread owned by this writer lease. */
        fun canonicalThreadRef(): String =
            threadRef

        /** Exact thread/channel source binding for a durable direct Conversation before or with messages. */
        fun materializeAddress(
            formedAt: Instant = Instant.now(),
        ): AddressRecord =
            materializeAddressRecord(
                formedAt,
            )

        fun current(): Snapshot =
            readCurrentComplete()

        /**
         * Full recovery/idempotency snapshot that this exact writer lease may reuse once for request
         * admission. The object identity is the lease-local capability; a snapshot from another
         * lease is never accepted merely because the completed head still matches.
         */
        internal fun currentForRequestAdmission(
            requestMessageRef: String,
        ): RequestAdmission {
            requireNonEmpty(
                requestMessageRef,
                "requestMessageRef",
            )
            require(
                pendingRequest ==
                    null &&
                    pendingResponse ==
                    null
            ) {
                "canonical writer lease already owns one pending request"
            }

            val admission =
                when (
                    val indexed =
                        readIndexedAttempt(
                            requestMessageRef,
                        )
                ) {
                    is IndexedAttemptLookup.Found ->
                        RequestAdmission(
                            requestMessageRef =
                                requestMessageRef,
                            head =
                                readImmediatePriorCompletedTurn()
                                    ?.head,
                            matchingCanonicalEvents =
                                if (
                                    indexed.committed
                                ) {
                                    listOf(
                                        indexed.request,
                                        requireNotNull(
                                            indexed.response,
                                        ),
                                    )
                                } else {
                                    emptyList()
                                },
                            matchingAbandonedAttempt =
                                if (
                                    indexed.committed
                                ) {
                                    null
                                } else {
                                    AbandonedAttempt(
                                        requestEvent =
                                            indexed.request,
                                        responseEventOrNull =
                                            indexed.response,
                                    )
                                },
                            wholeHistoryEventEnumerationPerformed = false,
                        )

                    IndexedAttemptLookup.CurrentMiss ->
                        RequestAdmission(
                            requestMessageRef =
                                requestMessageRef,
                            head =
                                readImmediatePriorCompletedTurn()
                                    ?.head,
                            matchingCanonicalEvents = emptyList(),
                            matchingAbandonedAttempt = null,
                            wholeHistoryEventEnumerationPerformed = false,
                        )

                    IndexedAttemptLookup.FallbackRequired -> {
                        val snapshot =
                            readCurrentComplete()
                        rebuildAttemptIndexBestEffort(
                            snapshot,
                        )
                        admissionFromSnapshot(
                            snapshot = snapshot,
                            requestMessageRef =
                                requestMessageRef,
                            wholeHistoryEventEnumerationPerformed = true,
                        )
                    }
                }

            reusableAdmissionSnapshot =
                admission
            return admission
        }

        fun immediatePriorCompletedTurn(): ImmediatePriorCompletedTurn? =
            readImmediatePriorCompletedTurn()

        fun recentCompletedConversation(
            availableTokens: Int,
            estimatedMessageTokens: (String) -> Int,
        ): RecentCompletedConversation =
            readRecentCompletedConversation(
                availableTokens = availableTokens,
                estimatedMessageTokens = estimatedMessageTokens,
            )

        fun exactCommittedConversationEvents(
            addresses: List<EventAddress>,
        ): ExactConversationReturn =
            readExactCommittedConversationEvents(
                addresses,
            )

        /**
         * Bounded exact reopen using a current derived index's committed-head coordinates.
         *
         * The derived index remains nomination/acceleration only. Conversation reopens the immutable
         * completed head and exact request/response bytes and validates their canonical binding before
         * returning source. No whole-history ancestry walk is performed.
         */
        internal fun exactCommittedConversationEvents(
            addresses: List<EventAddress>,
            committedHeadSha256ByEventRef: Map<String, String>,
        ): ExactConversationReturn =
            readExactCommittedConversationEventsFromCommittedHeads(
                addresses = addresses,
                committedHeadSha256ByEventRef =
                    committedHeadSha256ByEventRef,
            )

        fun beginRequest(
            turnRef: String,
            requestMessageRef: String,
            content: String,
            formedAt: Instant = Instant.now(),
            admissionSnapshot: RequestAdmission? = null,
        ): Event {
            ensureAddressMaterializedForWrite(
                formedAt,
            )
            requireSafeRef(
                turnRef,
                "turnRef",
            )
            requireNonEmpty(
                requestMessageRef,
                "requestMessageRef",
            )
            require(
                content.isNotEmpty(),
            ) {
                "direct Conversation request content must be non-empty"
            }

            val before =
                requestAdmissionSnapshot(
                    admissionSnapshot = admissionSnapshot,
                    requestMessageRef =
                        requestMessageRef,
                )

            require(
                before.matchingCanonicalEvents.isEmpty() &&
                    before.matchingAbandonedAttempt ==
                    null
            ) {
                "direct Conversation turn/message identity is already durable; same failed attempt must not replay"
            }

            val sequence =
                before.head
                    ?.sequence
                    ?.plus(
                        1,
                    )
                    ?: 0L
            val prior =
                before.head
                    ?.eventHash
            val eventRef =
                "event.vexlife.request." +
                    UUID.randomUUID()
                        .toString()
                        .lowercase()
            val core =
                VexLifeConversationContract.RequestCoreV1(
                    schemaVersion = VexLifeConversationContract.EventSchemaV1,
                    eventRef = eventRef,
                    eventKind = VexLifeConversationContract.RequestKind,
                    homeRef = manifest.homeRef,
                    deviceRef = manifest.currentDeviceRef,
                    companionLineageRef = manifest.currentCompanionLineageRef,
                    instanceRef = instanceRef,
                    threadRef = threadRef,
                    channelRef = channelRef,
                    turnRef = turnRef,
                    messageRef = requestMessageRef,
                    speakerRef = installation.personRef,
                    recipientRefs =
                        listOf(
                            DirectConversationIdentity.CompanionRoleRef,
                        ),
                    sequence = sequence,
                    priorEventHash = prior,
                    content = content,
                    contentHash =
                        contentHash(
                            content,
                        ),
                    privacyClass = VexLifeConversationContract.PrivacyClass,
                    formedAt = formedAt.toString(),
                )
                    .let(
                        VexLifeConversationContract::validateRequestCore,
                    )
            val value =
                VexLifeConversationContract.RequestV1(
                    schemaVersion = core.schemaVersion,
                    eventRef = core.eventRef,
                    eventKind = core.eventKind,
                    homeRef = core.homeRef,
                    deviceRef = core.deviceRef,
                    companionLineageRef = core.companionLineageRef,
                    instanceRef = core.instanceRef,
                    threadRef = core.threadRef,
                    channelRef = core.channelRef,
                    turnRef = core.turnRef,
                    messageRef = core.messageRef,
                    speakerRef = core.speakerRef,
                    recipientRefs = core.recipientRefs,
                    sequence = core.sequence,
                    priorEventHash = core.priorEventHash,
                    content = core.content,
                    contentHash = core.contentHash,
                    privacyClass = core.privacyClass,
                    formedAt = core.formedAt,
                    eventHash =
                        semanticHash(
                            core,
                        ),
                )
            val event =
                requestProjection(
                    value,
                )

            validateEvent(
                event,
            )
            writeEvent(
                event,
            )
            pendingRequest =
                event
            pendingResponse =
                null
            attemptIndex
                ?.noteRequest(
                    sourceConversationHeadSha256 =
                        before.head
                            ?.conversationHeadSha256,
                    request = event,
                )

            return event
        }

        /**
         * Canonical Semantic Relay v2 REQUEST formation for a separately admitted external turn.
         *
         * Local direct turns continue to use [beginRequest] and retain exact v1 bytes. This method
         * consumes already-formed reference-only Relay metadata; it does not infer language,
         * interpretation, authority, or delivery truth.
         */
        fun beginRequestV2(
            turnRef: String,
            requestMessageRef: String,
            content: String,
            semanticRelay: JsonObject,
            formedAt: Instant = Instant.now(),
            admissionSnapshot: RequestAdmission? = null,
        ): Event {
            ensureAddressMaterializedForWrite(
                formedAt,
            )
            requireSafeRef(
                turnRef,
                "turnRef",
            )
            requireNonEmpty(
                requestMessageRef,
                "requestMessageRef",
            )
            require(
                content.isNotEmpty(),
            ) {
                "direct Conversation request content must be non-empty"
            }

            val before =
                requestAdmissionSnapshot(
                    admissionSnapshot = admissionSnapshot,
                    requestMessageRef =
                        requestMessageRef,
                )
            require(
                before.matchingCanonicalEvents.isEmpty() &&
                    before.matchingAbandonedAttempt ==
                    null
            ) {
                "direct Conversation turn/message identity is already durable; same failed attempt must not replay"
            }

            val sequence =
                before.head
                    ?.sequence
                    ?.plus(
                        1,
                    )
                    ?: 0L
            val prior =
                before.head
                    ?.eventHash
            val eventRef =
                "event.vexlife.request." +
                    UUID.randomUUID()
                        .toString()
                        .lowercase()
            val core =
                VexLifeConversationContract.RequestCoreV2(
                    schemaVersion = VexLifeConversationContract.EventSchemaV2,
                    eventRef = eventRef,
                    eventKind = VexLifeConversationContract.RequestKind,
                    homeRef = manifest.homeRef,
                    deviceRef = manifest.currentDeviceRef,
                    companionLineageRef = manifest.currentCompanionLineageRef,
                    instanceRef = instanceRef,
                    threadRef = threadRef,
                    channelRef = channelRef,
                    turnRef = turnRef,
                    messageRef = requestMessageRef,
                    speakerRef = installation.personRef,
                    recipientRefs =
                        listOf(
                            DirectConversationIdentity.CompanionRoleRef,
                        ),
                    sequence = sequence,
                    priorEventHash = prior,
                    content = content,
                    contentHash =
                        contentHash(
                            content,
                        ),
                    semanticRelay = semanticRelay,
                    privacyClass = VexLifeConversationContract.PrivacyClass,
                    formedAt = formedAt.toString(),
                )
                    .let(
                        VexLifeConversationContract::validateRequestCoreV2,
                    )
            val value =
                VexLifeConversationContract.RequestV2(
                    schemaVersion = core.schemaVersion,
                    eventRef = core.eventRef,
                    eventKind = core.eventKind,
                    homeRef = core.homeRef,
                    deviceRef = core.deviceRef,
                    companionLineageRef = core.companionLineageRef,
                    instanceRef = core.instanceRef,
                    threadRef = core.threadRef,
                    channelRef = core.channelRef,
                    turnRef = core.turnRef,
                    messageRef = core.messageRef,
                    speakerRef = core.speakerRef,
                    recipientRefs = core.recipientRefs,
                    sequence = core.sequence,
                    priorEventHash = core.priorEventHash,
                    content = core.content,
                    contentHash = core.contentHash,
                    semanticRelay = core.semanticRelay,
                    privacyClass = core.privacyClass,
                    formedAt = core.formedAt,
                    eventHash =
                        semanticHash(
                            core,
                        ),
                )
            val event =
                requestProjectionV2(
                    value,
                )

            validateEvent(
                event,
            )
            writeEvent(
                event,
            )
            pendingRequest =
                event
            pendingResponse =
                null
            attemptIndex
                ?.noteRequest(
                    sourceConversationHeadSha256 =
                        before.head
                            ?.conversationHeadSha256,
                    request = event,
                )
            return event
        }

        /**
         * Canonical RESPONSE formation. Runtime-observation/invocation refs remain arguments only so
         * the caller can bind the same evidence into the canonical context owner immediately after
         * this append; current VexLife RESPONSE bytes do not persist those product-only fields.
         */
        fun appendResponse(
            request: Event,
            responseMessageRef: String,
            content: String,
            model: String,
            endpointOrigin: String,
            runtimeObservationRef: String,
            invocationEvidenceRef: String,
            endpointProfileRef: String =
                HereticProductIdentity.CompanionEndpointProfileRef,
            formedAt: Instant = Instant.now(),
        ): Event {
            if (
                pendingRequest ==
                    request
            ) {
                require(
                    pendingResponse ==
                        null,
                ) {
                    "canonical writer lease already owns one response for this pending request"
                }
                validateOwnedPendingRequest(
                    request,
                )
            } else {
                validateRequestAsPending(
                    request,
                )
            }
            requireNonEmpty(
                responseMessageRef,
                "responseMessageRef",
            )
            requireNonEmpty(
                runtimeObservationRef,
                "runtimeObservationRef",
            )
            requireNonEmpty(
                invocationEvidenceRef,
                "invocationEvidenceRef",
            )
            requireNonEmpty(
                endpointProfileRef,
                "endpointProfileRef",
            )
            require(
                content.isNotEmpty(),
            ) {
                "direct Conversation response content must be non-empty"
            }
            requireNonEmpty(
                model,
                "model",
            )
            requireLoopbackOrigin(
                endpointOrigin,
            )

            val eventRef =
                "event.vexlife.response." +
                    UUID.randomUUID()
                        .toString()
                        .lowercase()
            val core =
                VexLifeConversationContract.ResponseCoreV1(
                    schemaVersion = VexLifeConversationContract.EventSchemaV1,
                    eventRef = eventRef,
                    eventKind = VexLifeConversationContract.ResponseKind,
                    homeRef = manifest.homeRef,
                    deviceRef = manifest.currentDeviceRef,
                    companionLineageRef = manifest.currentCompanionLineageRef,
                    instanceRef = request.instanceRef,
                    threadRef = request.threadRef,
                    channelRef = request.channelRef,
                    turnRef = request.turnRef,
                    messageRef = responseMessageRef,
                    speakerRef = DirectConversationIdentity.CompanionRoleRef,
                    recipientRefs =
                        listOf(
                            installation.personRef,
                        ),
                    sequence =
                        request.sequence +
                            1,
                    priorEventHash = request.eventHash,
                    content = content,
                    contentHash =
                        contentHash(
                            content,
                        ),
                    endpointProfileRef = endpointProfileRef,
                    sanitizedEndpointOrigin = endpointOrigin,
                    modelNameOrBoundedTestProfileRef = model,
                    privacyClass = VexLifeConversationContract.PrivacyClass,
                    formedAt = formedAt.toString(),
                )
                    .let(
                        VexLifeConversationContract::validateResponseCore,
                    )
            val value =
                VexLifeConversationContract.ResponseV1(
                    schemaVersion = core.schemaVersion,
                    eventRef = core.eventRef,
                    eventKind = core.eventKind,
                    homeRef = core.homeRef,
                    deviceRef = core.deviceRef,
                    companionLineageRef = core.companionLineageRef,
                    instanceRef = core.instanceRef,
                    threadRef = core.threadRef,
                    channelRef = core.channelRef,
                    turnRef = core.turnRef,
                    messageRef = core.messageRef,
                    speakerRef = core.speakerRef,
                    recipientRefs = core.recipientRefs,
                    sequence = core.sequence,
                    priorEventHash = core.priorEventHash,
                    content = core.content,
                    contentHash = core.contentHash,
                    endpointProfileRef = core.endpointProfileRef,
                    sanitizedEndpointOrigin = core.sanitizedEndpointOrigin,
                    modelNameOrBoundedTestProfileRef = core.modelNameOrBoundedTestProfileRef,
                    privacyClass = core.privacyClass,
                    formedAt = core.formedAt,
                    eventHash =
                        semanticHash(
                            core,
                        ),
                )
            val response =
                responseProjection(
                    value,
                )

            validateEvent(
                response,
            )
            writeEvent(
                response,
            )
            if (
                pendingRequest ==
                    request
            ) {
                pendingResponse =
                    response
            }
            attemptIndex
                ?.noteResponse(
                    request = request,
                    response = response,
                )

            return response
        }

        /**
         * Canonical external-provider RESPONSE v3 formation mirrored from source-proven VexLife
         * PR #991. Conversation records provenance only; provider invocation/currentness remains
         * owned by the caller and its evidence sidecar.
         */
        fun appendExternalResponseV3(
            request: Event,
            responseMessageRef: String,
            content: String,
            model: String,
            providerRef: String,
            endpointProfileRef: String,
            endpointOrigin: String,
            semanticRelay: JsonObject,
            observationRef: String,
            invocationEvidenceRef: String,
            formedAt: Instant = Instant.now(),
        ): Event {
            if (
                pendingRequest ==
                    request
            ) {
                require(
                    pendingResponse ==
                        null,
                ) {
                    "canonical writer lease already owns one response for this pending request"
                }
                validateOwnedPendingRequest(
                    request,
                )
            } else {
                validateRequestAsPending(
                    request,
                )
            }
            require(
                request.schemaVersion ==
                    VexLifeConversationContract.EventSchemaV2,
            ) {
                "external provider response v3 requires one canonical v2 request"
            }
            requireNonEmpty(
                responseMessageRef,
                "responseMessageRef",
            )
            requireNonEmpty(
                observationRef,
                "observationRef",
            )
            requireNonEmpty(
                invocationEvidenceRef,
                "invocationEvidenceRef",
            )
            require(
                content.isNotEmpty(),
            ) {
                "direct Conversation response content must be non-empty"
            }

            val eventRef =
                "event.vexlife.response." +
                    UUID.randomUUID()
                        .toString()
                        .lowercase()
            val core =
                VexLifeConversationContract.ResponseCoreV3(
                    schemaVersion = VexLifeConversationContract.EventSchemaV3,
                    eventRef = eventRef,
                    eventKind = VexLifeConversationContract.ResponseKind,
                    homeRef = manifest.homeRef,
                    deviceRef = manifest.currentDeviceRef,
                    companionLineageRef = manifest.currentCompanionLineageRef,
                    instanceRef = request.instanceRef,
                    threadRef = request.threadRef,
                    channelRef = request.channelRef,
                    turnRef = request.turnRef,
                    messageRef = responseMessageRef,
                    speakerRef = DirectConversationIdentity.CompanionRoleRef,
                    recipientRefs =
                        listOf(
                            installation.personRef,
                        ),
                    sequence =
                        request.sequence +
                            1,
                    priorEventHash = request.eventHash,
                    content = content,
                    contentHash =
                        contentHash(
                            content,
                        ),
                    semanticRelay = semanticRelay,
                    providerRef = providerRef,
                    endpointProfileRef = endpointProfileRef,
                    sanitizedEndpointOrigin = endpointOrigin,
                    modelNameOrBoundedTestProfileRef = model,
                    privacyClass = VexLifeConversationContract.PrivacyClass,
                    formedAt = formedAt.toString(),
                )
                    .let(
                        VexLifeConversationContract::validateResponseCoreV3,
                    )
            val value =
                VexLifeConversationContract.ResponseV3(
                    schemaVersion = core.schemaVersion,
                    eventRef = core.eventRef,
                    eventKind = core.eventKind,
                    homeRef = core.homeRef,
                    deviceRef = core.deviceRef,
                    companionLineageRef = core.companionLineageRef,
                    instanceRef = core.instanceRef,
                    threadRef = core.threadRef,
                    channelRef = core.channelRef,
                    turnRef = core.turnRef,
                    messageRef = core.messageRef,
                    speakerRef = core.speakerRef,
                    recipientRefs = core.recipientRefs,
                    sequence = core.sequence,
                    priorEventHash = core.priorEventHash,
                    content = core.content,
                    contentHash = core.contentHash,
                    semanticRelay = core.semanticRelay,
                    providerRef = core.providerRef,
                    endpointProfileRef = core.endpointProfileRef,
                    sanitizedEndpointOrigin = core.sanitizedEndpointOrigin,
                    modelNameOrBoundedTestProfileRef = core.modelNameOrBoundedTestProfileRef,
                    privacyClass = core.privacyClass,
                    formedAt = core.formedAt,
                    eventHash =
                        semanticHash(
                            core,
                        ),
                )
            val response =
                responseProjectionV3(
                    value,
                )
            validateEvent(
                response,
            )
            writeEvent(
                response,
            )
            if (
                pendingRequest ==
                    request
            ) {
                pendingResponse =
                    response
            }
            attemptIndex
                ?.noteResponse(
                    request = request,
                    response = response,
                )
            return response
        }

        /**
         * Advance the canonical current head only after the context owner has durably formed the
         * exact canonical context at its current VexLife path.
         *
         */
        fun commitCompletedTurn(
            request: Event,
            response: Event,
            contextSha256: String,
            formedAt: Instant = Instant.now(),
        ): Head {
            if (
                pendingRequest ==
                    request
            ) {
                require(
                    pendingResponse ==
                        response,
                ) {
                    "canonical completed head requires this writer lease's exact durable response"
                }
                validateOwnedPendingRequest(
                    request,
                )
            } else {
                validateRequestAsPending(
                    request,
                )
            }
            validateEvent(
                response,
            )
            require(
                response.eventKind ==
                    VexLifeConversationContract.ResponseKind &&
                    response.turnRef ==
                    request.turnRef &&
                    response.instanceRef ==
                    request.instanceRef &&
                    response.channelRef ==
                    request.channelRef &&
                    response.sequence ==
                    request.sequence +
                    1 &&
                    response.priorEventHash ==
                    request.eventHash,
            ) {
                "direct Conversation completed head requires the exact response to its pending request"
            }
            requireSha256(
                contextSha256,
                "contextSha256",
            )

            val durableResponse =
                readEventAt(
                    eventPath(
                        response,
                    ),
                )
            require(
                durableResponse ==
                    response,
            ) {
                "direct Conversation response is not durably exact before head commit"
            }

            val contextRelative =
                contextRelativePath(
                    request.turnRef,
                )
            validateContextBinding(
                relativePath = contextRelative,
                expectedContextSha256 = contextSha256,
                request = request,
                response = response,
            )

            val priorHead =
                readHeadRecord()
            val core =
                VexLifeConversationContract.HeadCore(
                    schemaVersion = VexLifeConversationContract.HeadSchema,
                    homeRef = manifest.homeRef,
                    deviceRef = manifest.currentDeviceRef,
                    companionLineageRef = manifest.currentCompanionLineageRef,
                    instanceRef = request.instanceRef,
                    threadRef = request.threadRef,
                    turnRef = request.turnRef,
                    requestMessageRef = request.messageRef,
                    responseMessageRef = response.messageRef,
                    eventHash = response.eventHash,
                    contextSha256 = contextSha256,
                    contextPath = contextRelative,
                    sequence = response.sequence,
                    priorConversationHeadSha256 =
                        priorHead
                            ?.conversationHeadSha256,
                    formedAt = formedAt.toString(),
                )
                    .let(
                        VexLifeConversationContract::validateHeadCore,
                    )
            val value =
                VexLifeConversationContract.Head(
                    schemaVersion = core.schemaVersion,
                    homeRef = core.homeRef,
                    deviceRef = core.deviceRef,
                    companionLineageRef = core.companionLineageRef,
                    instanceRef = core.instanceRef,
                    threadRef = core.threadRef,
                    turnRef = core.turnRef,
                    requestMessageRef = core.requestMessageRef,
                    responseMessageRef = core.responseMessageRef,
                    eventHash = core.eventHash,
                    contextSha256 = core.contextSha256,
                    contextPath = core.contextPath,
                    sequence = core.sequence,
                    priorConversationHeadSha256 = core.priorConversationHeadSha256,
                    formedAt = core.formedAt,
                    conversationHeadSha256 =
                        semanticHash(
                            core,
                        ),
                )
                    .let(
                        VexLifeConversationContract::validateHead,
                    )

            writeImmutableHead(
                value,
            )
            VexDurableContractFile.write(
                ownedRoot = productHome,
                path = currentHeadPath,
                value = value,
            )

            val current =
                requireNotNull(
                    readImmediatePriorCompletedTurn(),
                ) {
                    "canonical Conversation current head disappeared after commit"
                }
            require(
                current.head.conversationHeadSha256 ==
                    value.conversationHeadSha256 &&
                    current.requestEvent ==
                    request &&
                    current.responseEvent ==
                    response
            ) {
                "canonical Conversation current head did not commit exactly"
            }
            attemptIndex
                ?.noteCommitted(
                    head = current.head,
                    request = request,
                    response = response,
                )
            if (
                pendingRequest ==
                    request
            ) {
                pendingRequest =
                    null
                pendingResponse =
                    null
            }

            return current.head
        }

        private fun validateOwnedPendingRequest(
            request: Event,
        ) {
            validateEvent(
                request,
            )
            require(
                request.eventKind ==
                    VexLifeConversationContract.RequestKind,
            ) {
                "canonical response requires one request event"
            }

            val beforeHead =
                readHeadRecord()
            val expectedSequence =
                beforeHead
                    ?.sequence
                    ?.plus(
                        1,
                    )
                    ?: 0L
            val expectedPrior =
                beforeHead
                    ?.eventHash

            require(
                request.sequence ==
                    expectedSequence &&
                    request.priorEventHash ==
                    expectedPrior,
            ) {
                "canonical request no longer extends the exact current completed head"
            }

            val durable =
                readEventAt(
                    eventPath(
                        request,
                    ),
                )
            require(
                durable ==
                    request,
            ) {
                "canonical pending request is not the exact durable event"
            }
        }

        private fun requestAdmissionSnapshot(
            admissionSnapshot: RequestAdmission?,
            requestMessageRef: String,
        ): RequestAdmission {
            require(
                pendingRequest ==
                    null &&
                    pendingResponse ==
                    null
            ) {
                "canonical writer lease already owns one pending request"
            }
            val admission =
                admissionSnapshot
                    ?: run {
                        val snapshot =
                            readCurrentComplete()
                        rebuildAttemptIndexBestEffort(
                            snapshot,
                        )
                        admissionFromSnapshot(
                            snapshot = snapshot,
                            requestMessageRef =
                                requestMessageRef,
                            wholeHistoryEventEnumerationPerformed = true,
                        )
                    }
            if (
                admissionSnapshot !=
                    null
            ) {
                require(
                    admissionSnapshot ===
                        reusableAdmissionSnapshot &&
                        admissionSnapshot.requestMessageRef ==
                        requestMessageRef
                ) {
                    "canonical request admission snapshot was not issued for this exact writer lease/request identity"
                }
                val currentHead =
                    readHeadRecord()
                require(
                    currentHead
                        ?.conversationHeadSha256 ==
                        admission.head
                            ?.conversationHeadSha256
                ) {
                    "canonical request admission snapshot is no longer current"
                }
                reusableAdmissionSnapshot =
                    null
            }
            return admission
        }

        private fun admissionFromSnapshot(
            snapshot: Snapshot,
            requestMessageRef: String,
            wholeHistoryEventEnumerationPerformed: Boolean,
        ): RequestAdmission {
            val canonicalRequest =
                snapshot.canonicalEvents
                    .singleOrNull {
                        it.eventKind ==
                            VexLifeConversationContract.RequestKind &&
                            it.messageRef ==
                            requestMessageRef
                    }
            val canonicalEvents =
                canonicalRequest
                    ?.let {
                        request ->
                        snapshot.canonicalEvents
                            .filter {
                                it.turnRef ==
                                    request.turnRef
                            }
                            .also {
                                pair ->
                                require(
                                    pair.size ==
                                        2
                                ) {
                                    "canonical request identity does not own one complete pair"
                                }
                            }
                    }
                    .orEmpty()
            val abandoned =
                snapshot.abandonedAttempts
                    .singleOrNull {
                        it.requestEvent.messageRef ==
                            requestMessageRef
                    }
            require(
                canonicalEvents.isEmpty() ||
                    abandoned ==
                    null
            ) {
                "canonical request identity cannot be both committed and abandoned"
            }

            return RequestAdmission(
                requestMessageRef =
                    requestMessageRef,
                head =
                    snapshot.head,
                matchingCanonicalEvents =
                    canonicalEvents,
                matchingAbandonedAttempt =
                    abandoned,
                wholeHistoryEventEnumerationPerformed =
                    wholeHistoryEventEnumerationPerformed,
            )
        }
    }

    private val productHome: Path =
        VexOwnedPath.requireRoot(
            productHome,
            "canonical VexLife Home",
        )

    private val home =
        requireNotNull(
            VexLifeProdHomeFiles.observeExisting(
                this.productHome,
            ),
        ) {
            "direct Conversation requires one current canonical VexLife Home"
        }

    private val manifest =
        home.manifest

    private val installation =
        home.installation

    private val conversationRoot: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "conversations/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef,
        )

    private val eventsDirectory: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "conversations/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef +
                "/events",
        )

    private val headsDirectory: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "conversations/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef +
                "/heads",
        )

    private val currentHeadPath: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "conversations/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef +
                "/head.json",
        )

    private val addressPath: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "conversations/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef +
                "/address.json",
        )

    private val lockDirectory: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "runtime/thread-writer-locks/" +
                manifest.currentCompanionLineageRef,
        )

    private val lockPath: Path =
        VexOwnedPath.resolveInside(
            this.productHome,
            "runtime/thread-writer-locks/" +
                manifest.currentCompanionLineageRef +
                "/" +
                threadRef +
                ".lock",
        )

    fun <T> withWriterLease(
        instanceRef: String =
            currentProcessInstanceRef(),
        block: Locked.() -> T,
    ): T {
        requireCurrentLifecycle()
        prepareOwnedDirectories()
        requireSafeRef(
            instanceRef,
            "instanceRef",
        )

        return acquireThreadWriterLease(
            instanceRef,
        )
            .use {
                requireCurrentLifecycle()
                Locked(
                    instanceRef,
                )
                    .block()
            }
    }

    /**
     * Read the exact current completed turn without reconstructing lifetime Conversation history.
     *
     * This remains a Conversation-owned currentness question. Consumers may use the returned
     * request/response/head binding but do not gain Conversation mutation or semantic authority.
     */
    internal fun currentCompletedTurn(): ImmediatePriorCompletedTurn? {
        requireCurrentLifecycle()
        return readImmediatePriorCompletedTurn()
    }

    internal fun currentHeadCoordinate(): CurrentHeadCoordinate? {
        requireCurrentLifecycle()
        val current =
            readHeadRecord()
                ?: return null
        val immutable =
            requireNotNull(
                VexDurableContractFile.read<VexLifeConversationContract.Head>(
                    ownedRoot = productHome,
                    path =
                        immutableHeadPath(
                            current.conversationHeadSha256,
                        ),
                ),
            ) {
                "canonical Conversation current head lacks its immutable receipt"
            }
        validateCanonicalHeadRecord(
            immutable,
        )
        require(
            immutable ==
                current,
        ) {
            "canonical Conversation current head differs from its immutable receipt"
        }

        return CurrentHeadCoordinate(
            conversationHeadSha256 =
                current.conversationHeadSha256,
            priorConversationHeadSha256 =
                current.priorConversationHeadSha256,
            sequence =
                current.sequence,
        )
    }

    /**
     * Read one bounded newest/older window of complete canonical turns.
     *
     * [before] is exclusive and names one immutable completed turn already known to the caller.
     * Appending newer turns does not reinterpret that boundary.
     */
    internal fun readConversationWindow(
        maxCompletedTurns: Int,
        before: CompletedTurnCoordinate? = null,
    ): ConversationReadWindow =
        readCompletedConversationWindow(
            maxCompletedTurns = maxCompletedTurns,
            before = before,
        )

    /** Read only the exact latest completed turn without enumerating lifetime Conversation history. */
    internal fun latestCompletedTurn(): ImmediatePriorCompletedTurn? =
        readImmediatePriorCompletedTurn()

    fun threadWriterCurrentness(): ThreadWriterCurrentness {
        if (
            !Files.exists(
                lockPath,
                LinkOption.NOFOLLOW_LINKS,
            )
        ) {
            return ThreadWriterCurrentness(
                state = "IDLE",
                ownerState = null,
                instanceRef = null,
                leaseSha256 = null,
                recoveryRequired = false,
            )
        }

        val lease =
            requireNotNull(
                VexDurableContractFile.read<ThreadWriterLease>(
                    ownedRoot = productHome,
                    path = lockPath,
                ),
            ) {
                "thread writer lease exists but is unreadable"
            }
        require(
            validateThreadLease(
                lease,
            ),
        ) {
            "thread writer lease is invalid"
        }

        val ownerState =
            processState(
                lease.pid,
            )

        return ThreadWriterCurrentness(
            state =
                when (
                    ownerState
                ) {
                    "ABSENT" ->
                        "RECOVERY_REQUIRED"

                    "ACTIVE" ->
                        "ACTIVE"

                    else ->
                        "BLOCKED"
                },
            ownerState = ownerState,
            instanceRef = lease.instanceRef,
            leaseSha256 = lease.leaseSha256,
            recoveryRequired =
                ownerState ==
                    "ABSENT",
        )
    }

    /**
     * Explicit stale-writer recovery. Absence/active ownership never becomes delete authority.
     */
    fun recoverAbandonedWriterLease(
        expectedAbandonedInstanceRef: String,
        expectedLeaseSha256: String,
    ): Boolean {
        requireSafeRef(
            expectedAbandonedInstanceRef,
            "expectedAbandonedInstanceRef",
        )
        requireSha256(
            expectedLeaseSha256,
            "expectedLeaseSha256",
        )

        if (
            !Files.exists(
                lockPath,
                LinkOption.NOFOLLOW_LINKS,
            )
        ) {
            return false
        }

        val lease =
            requireNotNull(
                VexDurableContractFile.read<ThreadWriterLease>(
                    ownedRoot = productHome,
                    path = lockPath,
                ),
            )
        require(
            validateThreadLease(
                lease,
            ) &&
                lease.instanceRef ==
                expectedAbandonedInstanceRef &&
                lease.leaseSha256 ==
                expectedLeaseSha256,
        ) {
            "thread writer recovery evidence does not match the exact abandoned owner"
        }
        require(
            processState(
                lease.pid,
            ) ==
                "ABSENT",
        ) {
            "thread writer recovery requires an exactly absent prior process"
        }

        return Files.deleteIfExists(
            lockPath,
        )
    }

    fun readMaterializedAddress(): AddressRecord? {
        requireCurrentLifecycle()
        return VexDurableContractFile.read<AddressRecord>(
            ownedRoot = productHome,
            path = addressPath,
        )
            ?.also(
                ::validateAddressRecord,
            )
    }

    fun current(): Snapshot {
        readMaterializedAddress()
        return readCurrentComplete()
    }

    /**
     * Verify one immutable historical completed head against the exact current committed lineage.
     *
     * This is a read-only Conversation question. Memory/Score consumers borrow the answer rather
     * than re-owning Conversation chain/context validation.
     */
    fun historicalCompletedTurn(
        conversationHeadSha256: String,
    ): HistoricalCompletedTurn {
        requireCurrentLifecycle()
        requireSha256(
            conversationHeadSha256,
            "conversationHeadSha256",
        )

        val current =
            requireNotNull(
                readHeadRecord(),
            ) {
                "historical Conversation verification requires one current completed head"
            }

        val lineage =
            mutableSetOf<String>()
        var cursor: String? =
            current.conversationHeadSha256
        while (
            cursor !=
                null
        ) {
            require(
                lineage.add(
                    cursor,
                ),
            ) {
                "canonical immutable head lineage contains a cycle"
            }
            val historical =
                requireNotNull(
                    VexDurableContractFile.read<VexLifeConversationContract.Head>(
                        ownedRoot = productHome,
                        path =
                            immutableHeadPath(
                                cursor,
                            ),
                    ),
                ) {
                    "canonical immutable head lineage is missing a historical receipt"
                }
            validateCanonicalHeadRecord(
                historical,
            )
            cursor =
                historical.priorConversationHeadSha256
        }

        require(
            conversationHeadSha256 in
                lineage,
        ) {
            "requested historical Conversation head is not in the exact current committed lineage"
        }

        val historical =
            requireNotNull(
                VexDurableContractFile.read<VexLifeConversationContract.Head>(
                    ownedRoot = productHome,
                    path =
                        immutableHeadPath(
                            conversationHeadSha256,
                        ),
                ),
            )
                .also(
                    ::validateCanonicalHeadRecord,
                )
        val response =
            requireNotNull(
                readEventAt(
                    eventPath(
                        sequence = historical.sequence,
                        eventHash = historical.eventHash,
                    ),
                ),
            ) {
                "historical Conversation response event is missing"
            }
        val request =
            requireNotNull(
                response.priorEventHash
                    ?.let {
                        requestHash ->
                        readEventAt(
                            eventPath(
                                sequence =
                                    historical.sequence -
                                        1,
                                eventHash = requestHash,
                            ),
                        )
                    },
            ) {
                "historical Conversation request event is missing"
            }

        validateHeadAgainstPair(
            head = historical,
            request = request,
            response = response,
        )
        validateContextBinding(
            relativePath = historical.contextPath,
            expectedContextSha256 = historical.contextSha256,
            request = request,
            response = response,
        )

        return HistoricalCompletedTurn(
            head =
                headProjection(
                    value = historical,
                    requestEventHash = request.eventHash,
                ),
            requestEvent = request,
            responseEvent = response,
            exactEventFileReadCount = 2,
            currentCommittedLineageVerified = true,
        )
    }

    private fun rebuildAttemptIndexBestEffort(
        snapshot: Snapshot,
    ): Boolean {
        val index =
            attemptIndex
                ?: return false
        return runCatching {
            index.rebuild(
                snapshot,
            )
            true
        }
            .getOrElse {
                index.invalidate()
                false
            }
    }

    private sealed interface IndexedAttemptLookup {
        data class Found(
            val request: Event,
            val response: Event?,
            val committed: Boolean,
        ) : IndexedAttemptLookup

        data object CurrentMiss : IndexedAttemptLookup

        data object FallbackRequired : IndexedAttemptLookup
    }

    internal fun requestEventForMessageRef(
        requestMessageRef: String,
    ): RequestEventLookup {
        requireCurrentLifecycle()
        requireNonEmpty(
            requestMessageRef,
            "requestMessageRef",
        )

        return when (
            val indexed =
                readIndexedAttempt(
                    requestMessageRef,
                )
        ) {
            is IndexedAttemptLookup.Found ->
                RequestEventLookup(
                    requestEvent =
                        indexed.request,
                    wholeHistoryEventEnumerationPerformed = false,
                    derivedIndexRebuilt = false,
                )

            IndexedAttemptLookup.CurrentMiss ->
                RequestEventLookup(
                    requestEvent = null,
                    wholeHistoryEventEnumerationPerformed = false,
                    derivedIndexRebuilt = false,
                )

            IndexedAttemptLookup.FallbackRequired -> {
                val snapshot =
                    readCurrentComplete()
                val rebuilt =
                    rebuildAttemptIndexBestEffort(
                        snapshot,
                    )
                RequestEventLookup(
                    requestEvent =
                        snapshot.events
                            .singleOrNull {
                                it.eventKind ==
                                    VexLifeConversationContract.RequestKind &&
                                    it.messageRef ==
                                    requestMessageRef
                            },
                    wholeHistoryEventEnumerationPerformed = true,
                    derivedIndexRebuilt =
                        rebuilt,
                )
            }
        }
    }

    private fun readIndexedAttempt(
        requestMessageRef: String,
    ): IndexedAttemptLookup {
        val index =
            attemptIndex
                ?: return IndexedAttemptLookup.FallbackRequired
        val generation =
            when (
                val load =
                    index.load()
            ) {
                DirectConversationAttemptIndex.Load.Absent ->
                    return IndexedAttemptLookup.FallbackRequired

                is DirectConversationAttemptIndex.Load.Ready ->
                    load.generation
            }
        val currentHead =
            readHeadRecord()
        if (
            generation.threadRef !=
                threadRef ||
            generation.sourceConversationHeadSha256 !=
                currentHead
                    ?.conversationHeadSha256 ||
            generation.sourceConversationSequence !=
                currentHead
                    ?.sequence
        ) {
            index.invalidate()
            return IndexedAttemptLookup.FallbackRequired
        }

        val entry =
            generation.entriesByRequestMessageRef[
                requestMessageRef
            ]
                ?: return IndexedAttemptLookup.CurrentMiss

        return try {
            val request =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence =
                                entry.request.sequence,
                            eventHash =
                                entry.request.eventHash,
                        ),
                    ),
                ) {
                    "Conversation attempt index request source is missing"
                }
            require(
                request.eventRef ==
                    entry.request.eventRef &&
                    request.eventHash ==
                    entry.request.eventHash &&
                    request.messageRef ==
                    entry.requestMessageRef &&
                    request.turnRef ==
                    entry.turnRef &&
                    request.eventKind ==
                    VexLifeConversationContract.RequestKind
            ) {
                "Conversation attempt index request coordinate does not match canonical source"
            }

            val response =
                entry.response
                    ?.let {
                        address ->
                        requireNotNull(
                            readEventAt(
                                eventPath(
                                    sequence =
                                        address.sequence,
                                    eventHash =
                                        address.eventHash,
                                ),
                            ),
                        ) {
                            "Conversation attempt index response source is missing"
                        }
                            .also {
                                value ->
                                require(
                                    value.eventRef ==
                                        address.eventRef &&
                                        value.eventHash ==
                                        address.eventHash &&
                                        value.eventKind ==
                                        VexLifeConversationContract.ResponseKind &&
                                        value.turnRef ==
                                        request.turnRef &&
                                        value.sequence ==
                                        request.sequence +
                                            1 &&
                                        value.priorEventHash ==
                                        request.eventHash
                                ) {
                                    "Conversation attempt index response coordinate does not match canonical source"
                                }
                            }
                    }

            if (
                entry.committed
            ) {
                val committedResponse =
                    requireNotNull(
                        response,
                    ) {
                        "committed Conversation attempt index entry has no response"
                    }
                val exact =
                    readExactCommittedConversationEvents(
                        listOf(
                            entry.request,
                            requireNotNull(
                                entry.response,
                            ),
                        ),
                    )
                require(
                    exact.events ==
                        listOf(
                            request,
                            committedResponse,
                        )
                ) {
                    "Conversation attempt index committed pair is not exact current-lineage source"
                }
            }

            IndexedAttemptLookup.Found(
                request = request,
                response = response,
                committed =
                    entry.committed,
            )
        } catch (
            _: RuntimeException,
        ) {
            index.invalidate()
            IndexedAttemptLookup.FallbackRequired
        }
    }

    private fun requireCurrentLifecycle() {
        require(
            VexLifeConversationRetirementFrontier.readCurrent(
                productHome = productHome,
                threadRef = threadRef,
            ) ==
                null
        ) {
            "direct Conversation was retired by person: " +
                threadRef
        }
    }

    private fun prepareOwnedDirectories() {
        for (
            directory in
            listOf(
                conversationRoot,
                eventsDirectory,
                headsDirectory,
                lockDirectory,
            )
        ) {
            VexOwnedPath.ensureDirectory(
                productHome,
                directory,
            )
        }
    }

    private fun readCurrentComplete(): Snapshot {
        val events =
            readEvents()
        val headRecord =
            readHeadRecord()

        if (
            headRecord ==
                null
        ) {
            val abandoned =
                classifyAbandonedAttempts(
                    events = events,
                    canonicalChain = emptyList(),
                )

            return Snapshot(
                head = null,
                events = events,
                canonicalEvents = emptyList(),
                completedHeads = emptyList(),
                abandonedAttempts = abandoned,
            )
        }

        val byHash =
            events.associateBy(
                Event::eventHash,
            )
        require(
            byHash.size ==
                events.size,
        ) {
            "canonical Conversation contains duplicate event hashes"
        }

        val chain =
            mutableListOf<Event>()
        val visited =
            mutableSetOf<String>()
        var cursor: String? =
            headRecord.eventHash

        while (
            cursor !=
                null
        ) {
            require(
                visited.add(
                    cursor,
                ),
            ) {
                "canonical Conversation event chain contains a cycle"
            }
            val event =
                requireNotNull(
                    byHash[
                        cursor
                    ],
                ) {
                    "canonical Conversation head references a missing event"
                }
            chain +=
                event
            cursor =
                event.priorEventHash
        }

        chain.reverse()
        validateCompletedChain(
            chain,
        )

        val finalResponse =
            chain.last()
        val finalRequest =
            chain[
                chain.lastIndex -
                    1
            ]

        validateHeadAgainstPair(
            head = headRecord,
            request = finalRequest,
            response = finalResponse,
        )
        validateContextBinding(
            relativePath = headRecord.contextPath,
            expectedContextSha256 = headRecord.contextSha256,
            request = finalRequest,
            response = finalResponse,
        )

        val immutable =
            requireNotNull(
                VexDurableContractFile.read<VexLifeConversationContract.Head>(
                    ownedRoot = productHome,
                    path =
                        immutableHeadPath(
                            headRecord.conversationHeadSha256,
                        ),
                ),
            ) {
                "canonical Conversation current head lacks its immutable receipt"
            }
                .also {
                    validateCanonicalHeadRecord(
                        it,
                    )
                }
        require(
            immutable ==
                headRecord,
        ) {
            "canonical Conversation current head differs from its immutable receipt"
        }

        val completedHeads =
            validateImmutableHeadLineage(
                currentHead = headRecord,
                chain = chain,
            )

        val abandoned =
            classifyAbandonedAttempts(
                events = events,
                canonicalChain = chain,
            )

        return Snapshot(
            head =
                headProjection(
                    value = headRecord,
                    requestEventHash = finalRequest.eventHash,
                ),
            events = events,
            canonicalEvents = chain,
            completedHeads = completedHeads,
            abandonedAttempts = abandoned,
        )
    }

    private fun validateCompletedChain(
        chain: List<Event>,
    ) {
        require(
            chain.size >=
                2 &&
                chain.size %
                2 ==
                0,
        ) {
            "canonical completed Conversation must contain complete request/response pairs"
        }
        require(
            chain.first()
                .sequence ==
                0L &&
                chain.first()
                    .priorEventHash ==
                null,
        ) {
            "canonical completed Conversation must begin at genesis sequence zero"
        }

        chain.forEachIndexed {
            index,
            event,
            ->
            validateEvent(
                event,
            )
            require(
                event.sequence ==
                    index.toLong() &&
                    event.priorEventHash ==
                    if (
                        index ==
                            0
                    ) {
                        null
                    } else {
                        chain[
                            index -
                                1
                        ]
                            .eventHash
                    },
            ) {
                "canonical Conversation sequence/prior-event lineage is not contiguous"
            }
        }

        for (
            index in
            chain.indices step
                2
        ) {
            val request =
                chain[
                    index
                ]
            val response =
                chain[
                    index +
                        1
                ]

            require(
                request.eventKind ==
                    VexLifeConversationContract.RequestKind &&
                    response.eventKind ==
                    VexLifeConversationContract.ResponseKind &&
                    request.turnRef ==
                    response.turnRef &&
                    request.instanceRef ==
                    response.instanceRef &&
                    request.channelRef ==
                    response.channelRef &&
                    response.speakerRef ==
                    request.recipientRefs.first() &&
                    response.recipientRefs ==
                    listOf(
                        request.speakerRef,
                    ),
            ) {
                "canonical Conversation request/response pair semantics are invalid"
            }
        }
    }

    private fun classifyAbandonedAttempts(
        events: List<Event>,
        canonicalChain: List<Event>,
    ): List<AbandonedAttempt> {
        val canonicalHashes =
            canonicalChain
                .map(
                    Event::eventHash,
                )
                .toSet()
        val extras =
            events.filter {
                it.eventHash !in
                    canonicalHashes
            }

        if (
            extras.isEmpty()
        ) {
            return emptyList()
        }

        val canonicalResponseBySequence =
            canonicalChain
                .filter {
                    it.eventKind ==
                        VexLifeConversationContract.ResponseKind
                }
                .associateBy(
                    Event::sequence,
                )

        val canonicalTurnRefs =
            canonicalChain
                .map(
                    Event::turnRef,
                )
                .toSet()

        return extras
            .groupBy(
                Event::turnRef,
            )
            .values
            .map {
                group ->
                group.forEach(
                    ::validateEvent,
                )
                require(
                    group.size in
                        1..2,
                ) {
                    "canonical failed branch may contain only one request and optional response"
                }

                val request =
                    requireNotNull(
                        group.singleOrNull {
                            it.eventKind ==
                                VexLifeConversationContract.RequestKind
                        },
                    ) {
                        "canonical off-head branch requires one REQUEST"
                    }
                val response =
                    group.singleOrNull {
                        it.eventKind ==
                            VexLifeConversationContract.ResponseKind
                    }

                require(
                    request.turnRef !in
                        canonicalTurnRefs
                ) {
                    "canonical off-head request reuses one committed turn identity"
                }

                val expectedPrior =
                    if (
                        request.sequence ==
                            0L
                    ) {
                        null
                    } else {
                        requireNotNull(
                            canonicalResponseBySequence[
                                request.sequence -
                                    1
                            ],
                        ) {
                            "canonical failed request does not branch from one committed response"
                        }
                            .eventHash
                    }

                require(
                    request.priorEventHash ==
                        expectedPrior,
                ) {
                    "canonical failed request does not extend one exact historical completed head"
                }

                if (
                    response !=
                        null
                ) {
                    require(
                        response.sequence ==
                            request.sequence +
                                1 &&
                            response.priorEventHash ==
                            request.eventHash &&
                            response.turnRef ==
                            request.turnRef &&
                            response.instanceRef ==
                            request.instanceRef &&
                            response.speakerRef ==
                            request.recipientRefs.first() &&
                            response.recipientRefs ==
                            listOf(
                                request.speakerRef,
                            ),
                    ) {
                        "canonical failed response does not bind its exact off-head request"
                    }
                }

                AbandonedAttempt(
                    requestEvent = request,
                    responseEventOrNull = response,
                )
            }
            .sortedWith(
                compareBy(
                    { it.requestEvent.sequence },
                    { it.requestEvent.eventHash },
                ),
            )
    }

    private fun validateImmutableHeadLineage(
        currentHead: VexLifeConversationContract.Head,
        chain: List<Event>,
    ): List<Head> {
        val pairCount =
            chain.size /
                2
        val reversed =
            mutableListOf<VexLifeConversationContract.Head>()
        var cursor: String? =
            currentHead.conversationHeadSha256

        while (
            cursor !=
                null
        ) {
            require(
                reversed.none {
                    it.conversationHeadSha256 ==
                        cursor
                },
            ) {
                "canonical immutable head lineage contains a cycle"
            }

            val historical =
                requireNotNull(
                    VexDurableContractFile.read<VexLifeConversationContract.Head>(
                        ownedRoot = productHome,
                        path =
                            immutableHeadPath(
                                cursor,
                            ),
                    ),
                ) {
                    "canonical immutable head lineage is missing a historical receipt"
                }
                    .also {
                        validateCanonicalHeadRecord(
                            it,
                        )
                    }
            require(
                historical.conversationHeadSha256 ==
                    cursor,
            ) {
                "canonical immutable head is stored under the wrong identity"
            }

            reversed +=
                historical
            cursor =
                historical.priorConversationHeadSha256
        }

        reversed.reverse()
        require(
            reversed.size ==
                pairCount,
        ) {
            "canonical immutable head lineage count does not match completed turns"
        }

        val projections =
            mutableListOf<Head>()
        reversed.forEachIndexed {
            index,
            historical,
            ->
            val request =
                chain[
                    index *
                        2
                ]
            val response =
                chain[
                    index *
                        2 +
                        1
                ]
            val expectedPrior =
                if (
                    index ==
                        0
                ) {
                    null
                } else {
                    reversed[
                        index -
                            1
                    ]
                        .conversationHeadSha256
                }

            require(
                historical.sequence ==
                    response.sequence &&
                    historical.eventHash ==
                    response.eventHash &&
                    historical.turnRef ==
                    request.turnRef &&
                    historical.instanceRef ==
                    request.instanceRef &&
                    historical.requestMessageRef ==
                    request.messageRef &&
                    historical.responseMessageRef ==
                    response.messageRef &&
                    historical.priorConversationHeadSha256 ==
                    expectedPrior,
            ) {
                "canonical immutable head lineage does not bind the exact completed pair"
            }
            projections +=
                headProjection(
                    value = historical,
                    requestEventHash = request.eventHash,
                )
        }
        return projections
    }

    private fun readImmediatePriorCompletedTurn(): ImmediatePriorCompletedTurn? {
        val headRecord =
            readHeadRecord()
                ?: return null

        val immutable =
            requireNotNull(
                VexDurableContractFile.read<VexLifeConversationContract.Head>(
                    ownedRoot = productHome,
                    path =
                        immutableHeadPath(
                            headRecord.conversationHeadSha256,
                        ),
                ),
            )
        validateCanonicalHeadRecord(
            immutable,
        )
        require(
            immutable ==
                headRecord,
        ) {
            "canonical current head differs from its immutable receipt"
        }

        val response =
            requireNotNull(
                readEventAt(
                    eventPath(
                        sequence = headRecord.sequence,
                        eventHash = headRecord.eventHash,
                    ),
                ),
            ) {
                "canonical immediate prior response event is missing"
            }
        val requestHash =
            requireNotNull(
                response.priorEventHash,
            ) {
                "canonical current response has no request predecessor"
            }
        val request =
            requireNotNull(
                readEventAt(
                    eventPath(
                        sequence =
                            headRecord.sequence -
                                1,
                        eventHash = requestHash,
                    ),
                ),
            ) {
                "canonical immediate prior request event is missing"
            }

        validateHeadAgainstPair(
            head = headRecord,
            request = request,
            response = response,
        )
        validateContextBinding(
            relativePath = headRecord.contextPath,
            expectedContextSha256 = headRecord.contextSha256,
            request = request,
            response = response,
        )

        return ImmediatePriorCompletedTurn(
            head =
                headProjection(
                    value = headRecord,
                    requestEventHash = request.eventHash,
                ),
            requestEvent = request,
            responseEvent = response,
            exactEventFileReadCount = 2,
            wholeHistoryEventEnumerationPerformed = false,
        )
    }

    private fun readCompletedConversationWindow(
        maxCompletedTurns: Int,
        before: CompletedTurnCoordinate?,
    ): ConversationReadWindow {
        require(
            maxCompletedTurns >
                0,
        ) {
            "Conversation read window must request at least one completed turn"
        }

        val currentHead =
            readHeadRecord()
                ?: run {
                    require(
                        before ==
                            null
                    ) {
                        "Conversation read before boundary is not valid for an empty Conversation"
                    }
                    return ConversationReadWindow(
                        currentHead = null,
                        events = emptyList(),
                        oldestReturned = null,
                        newestReturned = null,
                        hasOlder = false,
                        exactEventFileReadCount = 0,
                        exactHeadFileReadCount = 0,
                        exactContextFileReadCount = 0,
                        wholeHistoryEventEnumerationPerformed = false,
                    )
                }

        var headReads =
            0
        var eventReads =
            0
        var contextReads =
            0

        fun immutableHead(
            hash: String,
        ): VexLifeConversationContract.Head =
            requireNotNull(
                VexDurableContractFile.read<VexLifeConversationContract.Head>(
                    ownedRoot = productHome,
                    path =
                        immutableHeadPath(
                            hash,
                        ),
                ),
            ) {
                "Conversation read window is missing an immutable completed head"
            }
                .also {
                    head ->
                    headReads +=
                        1
                    validateCanonicalHeadRecord(
                        head,
                    )
                    require(
                        head.conversationHeadSha256 ==
                            hash,
                    ) {
                        "Conversation read window immutable head is stored under the wrong identity"
                    }
                }

        val currentImmutable =
            immutableHead(
                currentHead.conversationHeadSha256,
            )
        require(
            currentImmutable ==
                currentHead,
        ) {
            "Conversation read window current head differs from its immutable receipt"
        }
        val currentCoordinate =
            CurrentHeadCoordinate(
                conversationHeadSha256 =
                    currentHead.conversationHeadSha256,
                priorConversationHeadSha256 =
                    currentHead.priorConversationHeadSha256,
                sequence =
                    currentHead.sequence,
            )

        val boundaryHead =
            before
                ?.let {
                    coordinate ->
                    requireSha256(
                        coordinate.conversationHeadSha256,
                        "Conversation read before.conversationHeadSha256",
                    )
                    requireSafeRef(
                        coordinate.turnRef,
                        "Conversation read before.turnRef",
                    )
                    require(
                        coordinate.responseSequence >=
                            1L,
                    ) {
                        "Conversation read before.responseSequence must identify one completed response"
                    }
                    val head =
                        if (
                            coordinate.conversationHeadSha256 ==
                                currentHead.conversationHeadSha256
                        ) {
                            currentImmutable
                        } else {
                            immutableHead(
                                coordinate.conversationHeadSha256,
                            )
                        }
                    require(
                        head.turnRef ==
                            coordinate.turnRef &&
                            head.sequence ==
                            coordinate.responseSequence
                    ) {
                        "Conversation read boundary does not match the exact immutable completed turn"
                    }
                    require(
                        head.sequence <=
                            currentHead.sequence
                    ) {
                        "Conversation read boundary cannot be newer than the current completed head"
                    }
                    head
                }

        var cursorSha: String? =
            if (
                boundaryHead ==
                    null
            ) {
                currentHead.conversationHeadSha256
            } else {
                boundaryHead.priorConversationHeadSha256
            }
        var prefetchedHead: VexLifeConversationContract.Head? =
            if (
                boundaryHead ==
                    null
            ) {
                currentImmutable
            } else {
                null
            }
        var newerHead =
            boundaryHead
        val newestFirst =
            mutableListOf<
                Triple<
                    VexLifeConversationContract.Head,
                    Event,
                    Event
                >
            >()

        while (
            cursorSha !=
                null &&
            newestFirst.size <
                maxCompletedTurns
        ) {
            val head =
                prefetchedHead
                    ?: immutableHead(
                        cursorSha,
                    )
            prefetchedHead =
                null

            newerHead
                ?.let {
                    newer ->
                    require(
                        newer.priorConversationHeadSha256 ==
                            head.conversationHeadSha256 &&
                            head.sequence ==
                            newer.sequence -
                            2 &&
                            head.homeRef ==
                            newer.homeRef &&
                            head.deviceRef ==
                            newer.deviceRef &&
                            head.companionLineageRef ==
                            newer.companionLineageRef &&
                            head.threadRef ==
                            newer.threadRef,
                    ) {
                        "Conversation read window head ancestry is not one canonical lineage"
                    }
                }

            val response =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence = head.sequence,
                            eventHash = head.eventHash,
                        ),
                    ),
                ) {
                    "Conversation read window response event is missing"
                }
            val request =
                requireNotNull(
                    response.priorEventHash
                        ?.let {
                            requestHash ->
                            readEventAt(
                                eventPath(
                                    sequence =
                                        head.sequence -
                                            1,
                                    eventHash =
                                        requestHash,
                                ),
                            )
                        },
                ) {
                    "Conversation read window request event is missing"
                }
            eventReads +=
                2

            validateHeadAgainstPair(
                head = head,
                request = request,
                response = response,
            )
            validateContextBinding(
                relativePath = head.contextPath,
                expectedContextSha256 = head.contextSha256,
                request = request,
                response = response,
            )
            contextReads +=
                1

            newestFirst +=
                Triple(
                    head,
                    request,
                    response,
                )
            newerHead =
                head
            cursorSha =
                head.priorConversationHeadSha256
        }

        val chronological =
            newestFirst
                .asReversed()
        fun coordinate(
            value: Triple<VexLifeConversationContract.Head, Event, Event>,
        ): CompletedTurnCoordinate =
            CompletedTurnCoordinate(
                conversationHeadSha256 =
                    value.first.conversationHeadSha256,
                turnRef =
                    value.first.turnRef,
                responseSequence =
                    value.first.sequence,
            )

        return ConversationReadWindow(
            currentHead =
                currentCoordinate,
            events =
                chronological.flatMap {
                    value ->
                    listOf(
                        value.second,
                        value.third,
                    )
                },
            oldestReturned =
                chronological
                    .firstOrNull()
                    ?.let(
                        ::coordinate,
                    ),
            newestReturned =
                chronological
                    .lastOrNull()
                    ?.let(
                        ::coordinate,
                    ),
            hasOlder =
                cursorSha !=
                    null,
            exactEventFileReadCount =
                eventReads,
            exactHeadFileReadCount =
                headReads,
            exactContextFileReadCount =
                contextReads,
            wholeHistoryEventEnumerationPerformed =
                false,
        )
    }

    private fun readRecentCompletedConversation(
        availableTokens: Int,
        estimatedMessageTokens: (String) -> Int,
    ): RecentCompletedConversation {
        require(
            availableTokens >=
                0,
        ) {
            "recent completed Conversation token budget must be non-negative"
        }

        val currentHead =
            readHeadRecord()
                ?: return RecentCompletedConversation(
                    events = emptyList(),
                    exactEventFileReadCount = 0,
                    exactHeadFileReadCount = 0,
                    wholeHistoryEventEnumerationPerformed = true,
                )

        val newestFirst =
            mutableListOf<List<Event>>()
        val visitedHeads =
            mutableSetOf<String>()
        var remaining =
            availableTokens
        var cursorSha =
            currentHead.conversationHeadSha256
        var expectedCurrentHead: VexLifeConversationContract.Head? =
            currentHead
        var newerHead: VexLifeConversationContract.Head? =
            null
        var eventReads =
            0
        var headReads =
            0
        var wholeHistoryEnumerated =
            false

        while (
            true
        ) {
            require(
                visitedHeads.add(
                    cursorSha,
                ),
            ) {
                "recent completed Conversation head lineage contains a cycle"
            }

            val head =
                requireNotNull(
                    VexDurableContractFile.read<VexLifeConversationContract.Head>(
                        ownedRoot = productHome,
                        path =
                            immutableHeadPath(
                                cursorSha,
                            ),
                    ),
                ) {
                    "recent completed Conversation is missing an immutable head receipt"
                }
                    .also(
                        ::validateCanonicalHeadRecord,
                    )
            headReads +=
                1

            expectedCurrentHead
                ?.let {
                    expected ->
                    require(
                        head ==
                            expected,
                    ) {
                        "recent completed Conversation current head differs from its immutable receipt"
                    }
                    expectedCurrentHead =
                        null
                }

            newerHead
                ?.let {
                    newer ->
                    require(
                        newer.priorConversationHeadSha256 ==
                            head.conversationHeadSha256 &&
                            head.sequence ==
                            newer.sequence -
                            2 &&
                            head.homeRef ==
                            newer.homeRef &&
                            head.deviceRef ==
                            newer.deviceRef &&
                            head.companionLineageRef ==
                            newer.companionLineageRef &&
                            head.threadRef ==
                            newer.threadRef,
                    ) {
                        "recent completed Conversation prior head does not continue the same canonical lineage"
                    }
                }

            val response =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence = head.sequence,
                            eventHash = head.eventHash,
                        ),
                    ),
                ) {
                    "recent completed Conversation response event is missing"
                }
            val requestHash =
                requireNotNull(
                    response.priorEventHash,
                ) {
                    "recent completed Conversation response has no request predecessor"
                }
            val request =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence =
                                head.sequence -
                                    1,
                            eventHash = requestHash,
                        ),
                    ),
                ) {
                    "recent completed Conversation request event is missing"
                }
            eventReads +=
                2

            validateHeadAgainstPair(
                head = head,
                request = request,
                response = response,
            )
            validateContextBinding(
                relativePath = head.contextPath,
                expectedContextSha256 = head.contextSha256,
                request = request,
                response = response,
            )

            val pairTokens =
                estimatedMessageTokens(
                    request.content,
                ) +
                    estimatedMessageTokens(
                        response.content,
                    )
            require(
                pairTokens >=
                    0,
            ) {
                "recent completed Conversation token estimator returned a negative value"
            }

            if (
                pairTokens >
                    remaining
            ) {
                break
            }

            newestFirst +=
                listOf(
                    request,
                    response,
                )
            remaining -=
                pairTokens

            val priorHeadSha =
                head.priorConversationHeadSha256
            if (
                priorHeadSha ==
                    null
            ) {
                wholeHistoryEnumerated =
                    true
                break
            }

            newerHead =
                head
            cursorSha =
                priorHeadSha
        }

        return RecentCompletedConversation(
            events =
                newestFirst
                    .asReversed()
                    .flatten(),
            exactEventFileReadCount = eventReads,
            exactHeadFileReadCount = headReads,
            wholeHistoryEventEnumerationPerformed =
                wholeHistoryEnumerated,
        )
    }

    private fun readExactCommittedConversationEvents(
        addresses: List<EventAddress>,
    ): ExactConversationReturn {
        require(
            addresses.isNotEmpty(),
        ) {
            "exact Conversation return requires at least one event address"
        }
        addresses.forEach {
            address ->
            require(
                address.sequence >=
                    0,
            ) {
                "exact Conversation return sequence must be non-negative"
            }
            requireNonEmpty(
                address.eventRef,
                "exact Conversation return eventRef",
            )
            requireSha256(
                address.eventHash,
                "exact Conversation return eventHash",
            )
        }
        require(
            addresses
                .map(
                    EventAddress::sequence,
                )
                .zipWithNext()
                .all {
                    pair ->
                    pair.first <
                        pair.second
                },
        ) {
            "exact Conversation return addresses must be strictly source-ordered by sequence"
        }

        val currentHead =
            requireNotNull(
                readHeadRecord(),
            ) {
                "exact Conversation return requires one current completed head"
            }
        require(
            addresses.last()
                .sequence <=
                currentHead.sequence,
        ) {
            "exact Conversation return requests an event newer than the current completed head"
        }

        attemptIndex
            ?.let {
                index ->
                readExactCommittedConversationEventsFromIndex(
                    addresses = addresses,
                    currentHead = currentHead,
                    index = index,
                )
            }
            ?.let {
                return it
            }

        val addressesByHeadSequence =
            addresses.groupBy {
                address ->
                if (
                    address.sequence %
                    2 ==
                    0L
                ) {
                    address.sequence +
                        1
                } else {
                    address.sequence
                }
            }
        val targetHeadSequences =
            addressesByHeadSequence.keys
        val resolved =
            mutableMapOf<Long, Event>()
        val visitedHeads =
            mutableSetOf<String>()
        var cursorSha =
            currentHead.conversationHeadSha256
        var expectedCurrentHead: VexLifeConversationContract.Head? =
            currentHead
        var newerHead: VexLifeConversationContract.Head? =
            null
        var eventReads =
            0
        var headReads =
            0
        var reachedGenesis =
            false

        while (
            resolved.size <
                addresses.size
        ) {
            require(
                visitedHeads.add(
                    cursorSha,
                ),
            ) {
                "exact Conversation return head lineage contains a cycle"
            }

            val head =
                requireNotNull(
                    VexDurableContractFile.read<VexLifeConversationContract.Head>(
                        ownedRoot = productHome,
                        path =
                            immutableHeadPath(
                                cursorSha,
                            ),
                    ),
                ) {
                    "exact Conversation return is missing an immutable head receipt"
                }
                    .also(
                        ::validateCanonicalHeadRecord,
                    )
            headReads +=
                1

            expectedCurrentHead
                ?.let {
                    expected ->
                    require(
                        head ==
                            expected,
                    ) {
                        "exact Conversation return current head differs from its immutable receipt"
                    }
                    expectedCurrentHead =
                        null
                }

            newerHead
                ?.let {
                    newer ->
                    require(
                        newer.priorConversationHeadSha256 ==
                            head.conversationHeadSha256 &&
                            head.sequence ==
                            newer.sequence -
                            2 &&
                            head.homeRef ==
                            newer.homeRef &&
                            head.deviceRef ==
                            newer.deviceRef &&
                            head.companionLineageRef ==
                            newer.companionLineageRef &&
                            head.threadRef ==
                            newer.threadRef,
                    ) {
                        "exact Conversation return head ancestry is not one canonical lineage"
                    }
                }

            if (
                head.sequence in
                    targetHeadSequences
            ) {
                val response =
                    requireNotNull(
                        readEventAt(
                            eventPath(
                                sequence = head.sequence,
                                eventHash = head.eventHash,
                            ),
                        ),
                    ) {
                        "exact Conversation return response event is missing"
                    }
                val requestHash =
                    requireNotNull(
                        response.priorEventHash,
                    ) {
                        "exact Conversation return response has no request predecessor"
                    }
                val request =
                    requireNotNull(
                        readEventAt(
                            eventPath(
                                sequence =
                                    head.sequence -
                                        1,
                                eventHash = requestHash,
                            ),
                        ),
                    ) {
                        "exact Conversation return request event is missing"
                    }
                eventReads +=
                    2

                validateHeadAgainstPair(
                    head = head,
                    request = request,
                    response = response,
                )
                validateContextBinding(
                    relativePath = head.contextPath,
                    expectedContextSha256 = head.contextSha256,
                    request = request,
                    response = response,
                )

                addressesByHeadSequence[
                    head.sequence
                ]
                    .orEmpty()
                    .forEach {
                        address ->
                        val event =
                            when (
                                address.sequence
                            ) {
                                request.sequence ->
                                    request

                                response.sequence ->
                                    response

                                else ->
                                    error(
                                        "exact Conversation return address does not belong to its completed turn",
                                    )
                            }
                        require(
                            event.eventRef ==
                                address.eventRef &&
                                event.eventHash ==
                                address.eventHash
                        ) {
                            "exact Conversation return address does not match canonical committed source"
                        }
                        resolved[
                            address.sequence
                        ] =
                            event
                    }
            }

            reachedGenesis =
                head.priorConversationHeadSha256 ==
                null
            if (
                resolved.size ==
                    addresses.size
            ) {
                break
            }
            require(
                !reachedGenesis
            ) {
                "exact Conversation return source is not present in the current committed lineage"
            }

            newerHead =
                head
            cursorSha =
                requireNotNull(
                    head.priorConversationHeadSha256,
                )
        }

        return ExactConversationReturn(
            events =
                addresses.map {
                    address ->
                    requireNotNull(
                        resolved[
                            address.sequence
                        ],
                    )
                },
            exactEventFileReadCount = eventReads,
            exactHeadFileReadCount = headReads,
            wholeHistoryHeadTraversalPerformed =
                reachedGenesis,
            effectsPerformed = false,
        )
    }

    private fun readExactCommittedConversationEventsFromCommittedHeads(
        addresses: List<EventAddress>,
        committedHeadSha256ByEventRef: Map<String, String>,
    ): ExactConversationReturn {
        require(
            addresses.isNotEmpty(),
        ) {
            "derived exact Conversation return requires at least one event address"
        }
        addresses.forEach {
            address ->
            require(
                address.sequence >=
                    0,
            ) {
                "derived exact Conversation return sequence must be non-negative"
            }
            requireNonEmpty(
                address.eventRef,
                "derived exact Conversation return eventRef",
            )
            requireSha256(
                address.eventHash,
                "derived exact Conversation return eventHash",
            )
        }
        require(
            addresses
                .map(
                    EventAddress::sequence,
                )
                .zipWithNext()
                .all {
                    pair ->
                    pair.first <
                        pair.second
                },
        ) {
            "derived exact Conversation return addresses must be strictly source-ordered by sequence"
        }
        val requestedEventRefs =
            addresses
                .map(
                    EventAddress::eventRef,
                )
                .toSet()
        require(
            committedHeadSha256ByEventRef.keys ==
                requestedEventRefs
        ) {
            "derived exact Conversation return head coordinates must exactly cover requested events"
        }
        committedHeadSha256ByEventRef.values.forEach {
            requireSha256(
                it,
                "derived exact Conversation return completedHeadSha256",
            )
        }

        val currentHead =
            requireNotNull(
                readHeadRecord(),
            ) {
                "derived exact Conversation return requires one current completed head"
            }
        require(
            addresses.last()
                .sequence <=
                currentHead.sequence,
        ) {
            "derived exact Conversation return requests an event newer than the current completed head"
        }

        val headCache =
            mutableMapOf<String, VexLifeConversationContract.Head>()
        var headReads =
            0
        fun readHead(
            sha256: String,
        ): VexLifeConversationContract.Head =
            headCache[
                sha256
            ]
                ?: requireNotNull(
                    VexDurableContractFile.read<VexLifeConversationContract.Head>(
                        ownedRoot = productHome,
                        path =
                            immutableHeadPath(
                                sha256,
                            ),
                    ),
                ) {
                    "derived exact Conversation return is missing an immutable head receipt"
                }
                    .also(
                        ::validateCanonicalHeadRecord,
                    )
                    .also {
                        head ->
                        require(
                            head.conversationHeadSha256 ==
                                sha256
                        ) {
                            "derived exact Conversation return head is stored under the wrong identity"
                        }
                        headCache[
                            sha256
                        ] =
                            head
                        headReads +=
                            1
                    }

        require(
            readHead(
                currentHead.conversationHeadSha256,
            ) ==
                currentHead
        ) {
            "derived exact Conversation return current head differs from its immutable receipt"
        }

        val addressesByHeadSha256 =
            addresses.groupBy {
                address ->
                requireNotNull(
                    committedHeadSha256ByEventRef[
                        address.eventRef
                    ],
                )
            }
        val resolved =
            mutableMapOf<Long, Event>()
        var eventReads =
            0

        addressesByHeadSha256.forEach {
            completedHeadSha256,
            requested,
            ->
            val head =
                readHead(
                    completedHeadSha256,
                )
            require(
                head.threadRef ==
                    threadRef &&
                    head.sequence <=
                        currentHead.sequence
            ) {
                "derived exact Conversation return completed head belongs to another source coordinate"
            }

            val response =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence = head.sequence,
                            eventHash = head.eventHash,
                        ),
                    ),
                ) {
                    "derived exact Conversation return response event is missing"
                }
            val requestHash =
                requireNotNull(
                    response.priorEventHash,
                ) {
                    "derived exact Conversation return response has no request predecessor"
                }
            val request =
                requireNotNull(
                    readEventAt(
                        eventPath(
                            sequence =
                                head.sequence -
                                    1,
                            eventHash =
                                requestHash,
                        ),
                    ),
                ) {
                    "derived exact Conversation return request event is missing"
                }
            eventReads +=
                2

            validateHeadAgainstPair(
                head = head,
                request = request,
                response = response,
            )
            validateContextBinding(
                relativePath = head.contextPath,
                expectedContextSha256 = head.contextSha256,
                request = request,
                response = response,
            )

            requested.forEach {
                address ->
                val event =
                    when (
                        address.sequence
                    ) {
                        request.sequence ->
                            request

                        response.sequence ->
                            response

                        else ->
                            error(
                                "derived exact Conversation return address does not belong to its completed turn",
                            )
                    }
                require(
                    event.eventRef ==
                        address.eventRef &&
                        event.eventHash ==
                            address.eventHash
                ) {
                    "derived exact Conversation return address does not match canonical committed source"
                }
                resolved[
                    address.sequence
                ] =
                    event
            }
        }

        return ExactConversationReturn(
            events =
                addresses.map {
                    address ->
                    requireNotNull(
                        resolved[
                            address.sequence
                        ],
                    )
                },
            exactEventFileReadCount =
                eventReads,
            exactHeadFileReadCount =
                headReads,
            wholeHistoryHeadTraversalPerformed = false,
            effectsPerformed = false,
        )
    }

    private fun readExactCommittedConversationEventsFromIndex(
        addresses: List<EventAddress>,
        currentHead: VexLifeConversationContract.Head,
        index: DirectConversationAttemptIndex,
    ): ExactConversationReturn? {
        val generation =
            when (
                val load =
                    index.load()
            ) {
                DirectConversationAttemptIndex.Load.Absent ->
                    return null

                is DirectConversationAttemptIndex.Load.Ready ->
                    load.generation
            }
        if (
            generation.threadRef !=
                threadRef ||
            generation.sourceConversationHeadSha256 !=
                currentHead.conversationHeadSha256 ||
            generation.sourceConversationSequence !=
                currentHead.sequence
        ) {
            index.invalidate()
            return null
        }

        return try {
            val entries =
                addresses.map {
                    address ->
                    requireNotNull(
                        generation.committedEntriesByEventRef[
                            address.eventRef
                        ],
                    ) {
                        "Conversation attempt index has no committed coordinate for exact source"
                    }
                        .also {
                            entry ->
                            require(
                                entry.committed &&
                                    entry.committedHeadSha256 !=
                                        null &&
                                    (
                                        entry.request ==
                                            address ||
                                        entry.response ==
                                            address
                                    )
                            ) {
                                "Conversation attempt index exact source coordinate is inconsistent"
                            }
                        }
                }
            val distinctEntries =
                entries.distinctBy {
                    entry ->
                    requireNotNull(
                        entry.committedHeadSha256,
                    )
                }
            val headCache =
                mutableMapOf<String, VexLifeConversationContract.Head>()
            var headReads =
                0
            fun readHead(
                sha256: String,
            ): VexLifeConversationContract.Head =
                headCache[
                    sha256
                ]
                    ?: requireNotNull(
                        VexDurableContractFile.read<VexLifeConversationContract.Head>(
                            ownedRoot = productHome,
                            path =
                                immutableHeadPath(
                                    sha256,
                                ),
                        ),
                    ) {
                        "indexed exact Conversation return is missing an immutable head receipt"
                    }
                        .also(
                            ::validateCanonicalHeadRecord,
                        )
                        .also {
                            head ->
                            require(
                                head.conversationHeadSha256 ==
                                    sha256
                            ) {
                                "indexed exact Conversation return head is stored under the wrong identity"
                            }
                            headCache[
                                sha256
                            ] =
                                head
                            headReads +=
                                1
                        }

            require(
                readHead(
                    currentHead.conversationHeadSha256,
                ) ==
                    currentHead
            ) {
                "indexed exact Conversation return current head differs from its immutable receipt"
            }

            val resolved =
                mutableMapOf<Long, Event>()
            var eventReads =
                0
            distinctEntries.forEach {
                entry ->
                val head =
                    readHead(
                        requireNotNull(
                            entry.committedHeadSha256,
                        ),
                    )
                val responseAddress =
                    requireNotNull(
                        entry.response,
                    ) {
                        "indexed exact Conversation return committed entry has no response"
                    }
                require(
                    head.sequence ==
                        responseAddress.sequence &&
                        head.eventHash ==
                            responseAddress.eventHash &&
                        head.turnRef ==
                            entry.turnRef
                ) {
                    "indexed exact Conversation return head does not bind its derived committed coordinate"
                }

                val response =
                    requireNotNull(
                        readEventAt(
                            eventPath(
                                sequence =
                                    responseAddress.sequence,
                                eventHash =
                                    responseAddress.eventHash,
                            ),
                        ),
                    ) {
                        "indexed exact Conversation return response event is missing"
                    }
                val request =
                    requireNotNull(
                        readEventAt(
                            eventPath(
                                sequence =
                                    entry.request.sequence,
                                eventHash =
                                    entry.request.eventHash,
                            ),
                        ),
                    ) {
                        "indexed exact Conversation return request event is missing"
                    }
                eventReads +=
                    2

                require(
                    request.eventRef ==
                        entry.request.eventRef &&
                        response.eventRef ==
                            responseAddress.eventRef
                ) {
                    "indexed exact Conversation return event identity differs from its derived coordinate"
                }
                validateHeadAgainstPair(
                    head = head,
                    request = request,
                    response = response,
                )
                validateContextBinding(
                    relativePath = head.contextPath,
                    expectedContextSha256 = head.contextSha256,
                    request = request,
                    response = response,
                )

                resolved[
                    request.sequence
                ] =
                    request
                resolved[
                    response.sequence
                ] =
                    response
            }

            ExactConversationReturn(
                events =
                    addresses.map {
                        address ->
                        requireNotNull(
                            resolved[
                                address.sequence
                            ],
                        )
                            .also {
                                event ->
                                require(
                                    event.eventRef ==
                                        address.eventRef &&
                                        event.eventHash ==
                                            address.eventHash
                                ) {
                                    "indexed exact Conversation return address does not match canonical committed source"
                                }
                            }
                    },
                exactEventFileReadCount =
                    eventReads,
                exactHeadFileReadCount =
                    headReads,
                wholeHistoryHeadTraversalPerformed = false,
                effectsPerformed = false,
            )
        } catch (
            _: RuntimeException,
        ) {
            index.invalidate()
            null
        }
    }

    private fun validateRequestAsPending(
        request: Event,
    ) {
        validateEvent(
            request,
        )
        require(
            request.eventKind ==
                VexLifeConversationContract.RequestKind,
        ) {
            "canonical response requires one request event"
        }

        val beforeHead =
            readHeadRecord()
        val expectedSequence =
            beforeHead
                ?.sequence
                ?.plus(
                    1,
                )
                ?: 0L
        val expectedPrior =
            beforeHead
                ?.eventHash

        require(
            request.sequence ==
                expectedSequence &&
                request.priorEventHash ==
                expectedPrior,
        ) {
            "canonical request no longer extends the exact current completed head"
        }

        val durable =
            readEventAt(
                eventPath(
                    request,
                ),
            )
        require(
            durable ==
                request,
        ) {
            "canonical pending request is not the exact durable event"
        }

        val all =
            readEvents()
        val completedHashes =
            readCompletedEventHashes(
                beforeHead,
                all,
            )
        val canonical =
            all.filter {
                it.eventHash in
                    completedHashes
            }
        val abandoned =
            classifyAbandonedAttempts(
                events = all,
                canonicalChain = canonical,
            )
        require(
            abandoned.singleOrNull {
                it.requestEvent.eventHash ==
                    request.eventHash
            } !=
                null,
        ) {
            "canonical pending request is not one exact off-head attempt"
        }
    }

    private fun readCompletedEventHashes(
        head: VexLifeConversationContract.Head?,
        events: List<Event>,
    ): Set<String> {
        if (
            head ==
                null
        ) {
            return emptySet()
        }
        val byHash =
            events.associateBy(
                Event::eventHash,
            )
        val result =
            mutableSetOf<String>()
        var cursor: String? =
            head.eventHash

        while (
            cursor !=
                null
        ) {
            require(
                result.add(
                    cursor,
                ),
            ) {
                "canonical Conversation event chain contains a cycle"
            }
            val event =
                requireNotNull(
                    byHash[
                        cursor
                    ],
                ) {
                    "canonical completed head references a missing event"
                }
            cursor =
                event.priorEventHash
        }

        return result
    }

    private fun writeEvent(
        event: Event,
    ) {
        validateEvent(
            event,
        )
        val path =
            eventPath(
                event,
            )

        val existing =
            readEventAt(
                path,
            )

        if (
            existing !=
                null
        ) {
            require(
                existing ==
                    event,
            ) {
                "canonical event address already contains different bytes"
            }
            return
        }

        when (
            event.schemaVersion to
                event.eventKind
        ) {
            VexLifeConversationContract.EventSchemaV1 to
                VexLifeConversationContract.RequestKind ->
                VexDurableContractFile.write(
                    ownedRoot = productHome,
                    path = path,
                    value =
                        requestRecord(
                            event,
                        ),
                )

            VexLifeConversationContract.EventSchemaV1 to
                VexLifeConversationContract.ResponseKind ->
                VexDurableContractFile.write(
                    ownedRoot = productHome,
                    path = path,
                    value =
                        responseRecord(
                            event,
                        ),
                )

            VexLifeConversationContract.EventSchemaV2 to
                VexLifeConversationContract.RequestKind ->
                VexDurableContractFile.write(
                    ownedRoot = productHome,
                    path = path,
                    value =
                        requestRecordV2(
                            event,
                        ),
                )

            VexLifeConversationContract.EventSchemaV2 to
                VexLifeConversationContract.ResponseKind ->
                VexDurableContractFile.write(
                    ownedRoot = productHome,
                    path = path,
                    value =
                        responseRecordV2(
                            event,
                        ),
                )

            VexLifeConversationContract.EventSchemaV3 to
                VexLifeConversationContract.ResponseKind ->
                VexDurableContractFile.write(
                    ownedRoot = productHome,
                    path = path,
                    value =
                        responseRecordV3(
                            event,
                        ),
                )

            else ->
                error(
                    "unsupported canonical event schema/kind",
                )
        }
    }

    private fun writeImmutableHead(
        head: VexLifeConversationContract.Head,
    ) {
        validateCanonicalHeadRecord(
            head,
        )
        val path =
            immutableHeadPath(
                head.conversationHeadSha256,
            )
        val existing =
            VexDurableContractFile.read<VexLifeConversationContract.Head>(
                ownedRoot = productHome,
                path = path,
            )

        if (
            existing !=
                null
        ) {
            validateCanonicalHeadRecord(
                existing,
            )
            require(
                existing ==
                    head,
            ) {
                "canonical immutable head address already contains different bytes"
            }
            return
        }

        VexDurableContractFile.write(
            ownedRoot = productHome,
            path = path,
            value = head,
        )
    }

    private fun readHeadRecord(): VexLifeConversationContract.Head? =
        VexDurableContractFile
            .read<VexLifeConversationContract.Head>(
                ownedRoot = productHome,
                path = currentHeadPath,
            )
            ?.also(
                ::validateCanonicalHeadRecord,
            )

    private fun readEvents(): List<Event> {
        if (
            VexOwnedPath.observeDirectory(
                productHome,
                eventsDirectory,
            ) ==
            VexOwnedPath.DirectoryState.Missing
        ) {
            return emptyList()
        }

        return Files
            .list(
                eventsDirectory,
            )
            .use {
                stream ->
                stream
                    .toList()
            }
            .sortedBy {
                it.fileName
                    .toString()
            }
            .map {
                path ->
                require(
                    Files.isRegularFile(
                        path,
                        LinkOption.NOFOLLOW_LINKS,
                    ) &&
                        !Files.isSymbolicLink(
                            path,
                        ),
                ) {
                    "canonical Conversation event directory contains a non-regular entry"
                }

                requireNotNull(
                    readEventAt(
                        path,
                    ),
                )
                    .also {
                        event ->
                        require(
                            path.fileName
                                .toString() ==
                                eventFilename(
                                    event,
                                ),
                        ) {
                            "canonical Conversation event is stored under the wrong address"
                        }
                    }
            }
    }

    private fun readEventAt(
        path: Path,
    ): Event? {
        val text =
            VexDurableContractFile.readText(
                ownedRoot = productHome,
                path = path,
            )
                ?: return null
        val objectValue =
            VexContractJson.Strict
                .parseToJsonElement(
                    text,
                )
                .jsonObject
        val schema =
            objectValue[
                "schemaVersion"
            ]
                ?.jsonPrimitive
                ?.content
        val kind =
            objectValue[
                "eventKind"
            ]
                ?.jsonPrimitive
                ?.content

        require(
            schema in
                setOf(
                    VexLifeConversationContract.EventSchemaV1,
                    VexLifeConversationContract.EventSchemaV2,
                    VexLifeConversationContract.EventSchemaV3,
                ),
        ) {
            "canonical Conversation event schema is not admitted"
        }

        val event =
            when (
                schema to
                    kind
            ) {
                VexLifeConversationContract.EventSchemaV1 to
                    VexLifeConversationContract.RequestKind ->
                    requestProjection(
                        VexContractJson.decode(
                            text,
                        ),
                    )

                VexLifeConversationContract.EventSchemaV1 to
                    VexLifeConversationContract.ResponseKind ->
                    responseProjection(
                        VexContractJson.decode(
                            text,
                        ),
                    )

                VexLifeConversationContract.EventSchemaV2 to
                    VexLifeConversationContract.RequestKind ->
                    requestProjectionV2(
                        VexContractJson.decode(
                            text,
                        ),
                    )

                VexLifeConversationContract.EventSchemaV2 to
                    VexLifeConversationContract.ResponseKind ->
                    responseProjectionV2(
                        VexContractJson.decode(
                            text,
                        ),
                    )

                VexLifeConversationContract.EventSchemaV3 to
                    VexLifeConversationContract.ResponseKind ->
                    responseProjectionV3(
                        VexContractJson.decode(
                            text,
                        ),
                    )

                else ->
                    error(
                        "canonical Conversation event kind is not admitted",
                    )
            }

        validateEvent(
            event,
        )
        return event
    }

    private fun validateEvent(
        event: Event,
    ) {
        require(
            event.homeRef ==
                manifest.homeRef &&
                event.deviceRef ==
                manifest.currentDeviceRef &&
                event.companionLineageRef ==
                manifest.currentCompanionLineageRef &&
                event.threadRef ==
                threadRef &&
                event.channelRef ==
                channelRef &&
                event.privacyClass ==
                VexLifeConversationContract.PrivacyClass &&
                event.content.isNotEmpty() &&
                event.contentHash ==
                contentHash(
                    event.content,
                ),
        ) {
            "canonical Conversation event identity/content is invalid"
        }
        requireSafeRef(
            event.instanceRef,
            "event.instanceRef",
        )
        requireSafeRef(
            event.turnRef,
            "event.turnRef",
        )
        requireSha256(
            event.eventHash,
            "event.eventHash",
        )

        when (
            event.schemaVersion to
                event.eventKind
        ) {
            VexLifeConversationContract.EventSchemaV1 to
                VexLifeConversationContract.RequestKind -> {
                val core =
                    requestCore(
                        event,
                    )
                        .let(
                            VexLifeConversationContract::validateRequestCore,
                        )
                require(
                    semanticHash(
                        core,
                    ) ==
                        event.eventHash &&
                        event.semanticRelay ==
                        null &&
                        event.speakerRef ==
                        installation.personRef &&
                        event.recipientRefs ==
                        listOf(
                            DirectConversationIdentity.CompanionRoleRef,
                        ) &&
                        event.endpointProfileRef ==
                        null &&
                        event.sanitizedEndpointOrigin ==
                        null &&
                        event.modelNameOrBoundedTestProfileRef ==
                        null,
                ) {
                    "canonical v1 REQUEST hash/participant semantics are invalid"
                }
            }

            VexLifeConversationContract.EventSchemaV1 to
                VexLifeConversationContract.ResponseKind -> {
                val core =
                    responseCore(
                        event,
                    )
                        .let(
                            VexLifeConversationContract::validateResponseCore,
                        )
                require(
                    semanticHash(
                        core,
                    ) ==
                        event.eventHash &&
                        event.semanticRelay ==
                        null &&
                        event.speakerRef ==
                        DirectConversationIdentity.CompanionRoleRef &&
                        event.recipientRefs ==
                        listOf(
                            installation.personRef,
                        ),
                ) {
                    "canonical v1 RESPONSE hash/participant semantics are invalid"
                }
            }

            VexLifeConversationContract.EventSchemaV2 to
                VexLifeConversationContract.RequestKind -> {
                val core =
                    requestCoreV2(
                        event,
                    )
                        .let(
                            VexLifeConversationContract::validateRequestCoreV2,
                        )
                require(
                    semanticHash(
                        core,
                    ) ==
                        event.eventHash &&
                        event.speakerRef ==
                        installation.personRef &&
                        event.recipientRefs ==
                        listOf(
                            DirectConversationIdentity.CompanionRoleRef,
                        ) &&
                        event.endpointProfileRef ==
                        null &&
                        event.sanitizedEndpointOrigin ==
                        null &&
                        event.modelNameOrBoundedTestProfileRef ==
                        null,
                ) {
                    "canonical v2 REQUEST hash/participant semantics are invalid"
                }
            }

            VexLifeConversationContract.EventSchemaV2 to
                VexLifeConversationContract.ResponseKind -> {
                val core =
                    responseCoreV2(
                        event,
                    )
                        .let(
                            VexLifeConversationContract::validateResponseCoreV2,
                        )
                require(
                    semanticHash(
                        core,
                    ) ==
                        event.eventHash &&
                        event.providerRef ==
                        null &&
                        event.speakerRef ==
                        DirectConversationIdentity.CompanionRoleRef &&
                        event.recipientRefs ==
                        listOf(
                            installation.personRef,
                        ),
                ) {
                    "canonical v2 RESPONSE hash/participant semantics are invalid"
                }
            }

            VexLifeConversationContract.EventSchemaV3 to
                VexLifeConversationContract.ResponseKind -> {
                val core =
                    responseCoreV3(
                        event,
                    )
                        .let(
                            VexLifeConversationContract::validateResponseCoreV3,
                        )
                require(
                    semanticHash(
                        core,
                    ) ==
                        event.eventHash &&
                        event.speakerRef ==
                        DirectConversationIdentity.CompanionRoleRef &&
                        event.recipientRefs ==
                        listOf(
                            installation.personRef,
                        ),
                ) {
                    "canonical v3 RESPONSE hash/participant semantics are invalid"
                }
            }

            else ->
                error(
                    "canonical Conversation event schema/kind is not admitted",
                )
        }
    }

    private fun validateCanonicalHeadRecord(
        head: VexLifeConversationContract.Head,
    ) {
        VexLifeConversationContract.validateHead(
            head,
        )
        require(
            head.homeRef ==
                manifest.homeRef &&
                head.deviceRef ==
                manifest.currentDeviceRef &&
                head.companionLineageRef ==
                manifest.currentCompanionLineageRef &&
                head.threadRef ==
                threadRef &&
                semanticHash(
                    VexLifeConversationContract.HeadCore(
                        schemaVersion = head.schemaVersion,
                        homeRef = head.homeRef,
                        deviceRef = head.deviceRef,
                        companionLineageRef = head.companionLineageRef,
                        instanceRef = head.instanceRef,
                        threadRef = head.threadRef,
                        turnRef = head.turnRef,
                        requestMessageRef = head.requestMessageRef,
                        responseMessageRef = head.responseMessageRef,
                        eventHash = head.eventHash,
                        contextSha256 = head.contextSha256,
                        contextPath = head.contextPath,
                        sequence = head.sequence,
                        priorConversationHeadSha256 = head.priorConversationHeadSha256,
                        formedAt = head.formedAt,
                    ),
                ) ==
                head.conversationHeadSha256,
        ) {
            "canonical Conversation head hash/address/identity is invalid"
        }
    }

    private fun validateHeadAgainstPair(
        head: VexLifeConversationContract.Head,
        request: Event,
        response: Event,
    ) {
        validateCanonicalHeadRecord(
            head,
        )
        require(
            response.eventKind ==
                VexLifeConversationContract.ResponseKind &&
                request.eventKind ==
                VexLifeConversationContract.RequestKind &&
                response.eventHash ==
                head.eventHash &&
                response.sequence ==
                head.sequence &&
                response.turnRef ==
                head.turnRef &&
                request.turnRef ==
                head.turnRef &&
                response.instanceRef ==
                head.instanceRef &&
                request.instanceRef ==
                head.instanceRef &&
                response.messageRef ==
                head.responseMessageRef &&
                request.messageRef ==
                head.requestMessageRef &&
                response.priorEventHash ==
                request.eventHash,
        ) {
            "canonical Conversation head does not bind its exact final request/response pair"
        }
    }

    private fun validateContextBinding(
        relativePath: String,
        expectedContextSha256: String,
        request: Event,
        response: Event,
    ) {
        require(
            relativePath ==
                contextRelativePath(
                    request.turnRef,
                ),
        ) {
            "canonical Conversation head does not reference the exact current context coordinate"
        }
        val contextPath =
            VexOwnedPath.resolveInside(
                productHome,
                relativePath,
            )
        val contextText =
            requireNotNull(
                VexDurableContractFile.readText(
                    ownedRoot = productHome,
                    path = contextPath,
                ),
            ) {
                "canonical bounded context record is missing"
            }
        val contextJson =
            VexContractJson.Strict
                .parseToJsonElement(
                    contextText,
                )
                .jsonObject
        val observedContextHash =
            requireNotNull(
                contextJson[
                    "serializedContextSha256"
                ]
                    ?.jsonPrimitive
                    ?.content,
            ) {
                "canonical bounded context has no serializedContextSha256"
            }
        val contextCoreJson =
            JsonObject(
                contextJson.filterKeys {
                    it !=
                        "serializedContextSha256"
                },
            )
        require(
            sha256(
                VexContractJson.canonicalEncodeElement(
                    contextCoreJson,
                ),
            ) ==
                observedContextHash,
        ) {
            "canonical bounded context hash does not match its exact durable JSON preimage"
        }
        val context =
            VexContractJson.decode<VexLifeConversationContract.Context>(
                contextText,
            )
                .also(
                    VexLifeConversationContract::validateContext,
                )
        require(
            context.serializedContextSha256 ==
                observedContextHash &&
                context.serializedContextSha256 ==
                expectedContextSha256 &&
                context.homeRef ==
                manifest.homeRef &&
                context.deviceRef ==
                manifest.currentDeviceRef &&
                context.companionLineageRef ==
                manifest.currentCompanionLineageRef &&
                context.instanceRef ==
                request.instanceRef &&
                context.threadRef ==
                request.threadRef &&
                context.turnRef ==
                request.turnRef &&
                context.requestEventHash ==
                request.eventHash &&
                context.responseEventHash ==
                response.eventHash &&
                context.contextSourceRefs.size >=
                2 &&
                context.contextSourceRefs[
                    context.contextSourceRefs.lastIndex -
                        1
                ] ==
                request.eventRef &&
                context.contextSourceRefs.last() ==
                response.eventRef,
        ) {
            "canonical bounded context does not bind the exact completed turn"
        }
    }

    private fun requestProjection(
        value: VexLifeConversationContract.RequestV1,
    ): Event =
        Event(
            schemaVersion = value.schemaVersion,
            eventKind = value.eventKind,
            eventRef = value.eventRef,
            eventHash = value.eventHash,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            channelRef = value.channelRef,
            turnRef = value.turnRef,
            messageRef = value.messageRef,
            speakerRef = value.speakerRef,
            recipientRefs = value.recipientRefs,
            sequence = value.sequence,
            priorEventHash = value.priorEventHash,
            content = value.content,
            contentHash = value.contentHash,
            semanticRelay = null,
            providerRef = null,
            endpointProfileRef = null,
            sanitizedEndpointOrigin = null,
            modelNameOrBoundedTestProfileRef = null,
            privacyClass = value.privacyClass,
            formedAt = value.formedAt,
        )

    private fun responseProjection(
        value: VexLifeConversationContract.ResponseV1,
    ): Event =
        Event(
            schemaVersion = value.schemaVersion,
            eventKind = value.eventKind,
            eventRef = value.eventRef,
            eventHash = value.eventHash,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            channelRef = value.channelRef,
            turnRef = value.turnRef,
            messageRef = value.messageRef,
            speakerRef = value.speakerRef,
            recipientRefs = value.recipientRefs,
            sequence = value.sequence,
            priorEventHash = value.priorEventHash,
            content = value.content,
            contentHash = value.contentHash,
            semanticRelay = null,
            providerRef = null,
            endpointProfileRef = value.endpointProfileRef,
            sanitizedEndpointOrigin = value.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = value.modelNameOrBoundedTestProfileRef,
            privacyClass = value.privacyClass,
            formedAt = value.formedAt,
        )

    private fun requestProjectionV2(
        value: VexLifeConversationContract.RequestV2,
    ): Event =
        Event(
            schemaVersion = value.schemaVersion,
            eventKind = value.eventKind,
            eventRef = value.eventRef,
            eventHash = value.eventHash,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            channelRef = value.channelRef,
            turnRef = value.turnRef,
            messageRef = value.messageRef,
            speakerRef = value.speakerRef,
            recipientRefs = value.recipientRefs,
            sequence = value.sequence,
            priorEventHash = value.priorEventHash,
            content = value.content,
            contentHash = value.contentHash,
            semanticRelay = value.semanticRelay,
            providerRef = null,
            endpointProfileRef = null,
            sanitizedEndpointOrigin = null,
            modelNameOrBoundedTestProfileRef = null,
            privacyClass = value.privacyClass,
            formedAt = value.formedAt,
        )

    private fun responseProjectionV2(
        value: VexLifeConversationContract.ResponseV2,
    ): Event =
        Event(
            schemaVersion = value.schemaVersion,
            eventKind = value.eventKind,
            eventRef = value.eventRef,
            eventHash = value.eventHash,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            channelRef = value.channelRef,
            turnRef = value.turnRef,
            messageRef = value.messageRef,
            speakerRef = value.speakerRef,
            recipientRefs = value.recipientRefs,
            sequence = value.sequence,
            priorEventHash = value.priorEventHash,
            content = value.content,
            contentHash = value.contentHash,
            semanticRelay = value.semanticRelay,
            providerRef = null,
            endpointProfileRef = value.endpointProfileRef,
            sanitizedEndpointOrigin = value.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = value.modelNameOrBoundedTestProfileRef,
            privacyClass = value.privacyClass,
            formedAt = value.formedAt,
        )

    private fun responseProjectionV3(
        value: VexLifeConversationContract.ResponseV3,
    ): Event =
        Event(
            schemaVersion = value.schemaVersion,
            eventKind = value.eventKind,
            eventRef = value.eventRef,
            eventHash = value.eventHash,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            channelRef = value.channelRef,
            turnRef = value.turnRef,
            messageRef = value.messageRef,
            speakerRef = value.speakerRef,
            recipientRefs = value.recipientRefs,
            sequence = value.sequence,
            priorEventHash = value.priorEventHash,
            content = value.content,
            contentHash = value.contentHash,
            semanticRelay = value.semanticRelay,
            providerRef = value.providerRef,
            endpointProfileRef = value.endpointProfileRef,
            sanitizedEndpointOrigin = value.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = value.modelNameOrBoundedTestProfileRef,
            privacyClass = value.privacyClass,
            formedAt = value.formedAt,
        )

    private fun requestCoreV2(
        event: Event,
    ): VexLifeConversationContract.RequestCoreV2 =
        VexLifeConversationContract.RequestCoreV2(
            schemaVersion = event.schemaVersion,
            eventRef = event.eventRef,
            eventKind = event.eventKind,
            homeRef = event.homeRef,
            deviceRef = event.deviceRef,
            companionLineageRef = event.companionLineageRef,
            instanceRef = event.instanceRef,
            threadRef = event.threadRef,
            channelRef = event.channelRef,
            turnRef = event.turnRef,
            messageRef = event.messageRef,
            speakerRef = event.speakerRef,
            recipientRefs = event.recipientRefs,
            sequence = event.sequence,
            priorEventHash = event.priorEventHash,
            content = event.content,
            contentHash = event.contentHash,
            semanticRelay =
                requireNotNull(
                    event.semanticRelay,
                ),
            privacyClass = event.privacyClass,
            formedAt = event.formedAt,
        )

    private fun responseCoreV2(
        event: Event,
    ): VexLifeConversationContract.ResponseCoreV2 =
        VexLifeConversationContract.ResponseCoreV2(
            schemaVersion = event.schemaVersion,
            eventRef = event.eventRef,
            eventKind = event.eventKind,
            homeRef = event.homeRef,
            deviceRef = event.deviceRef,
            companionLineageRef = event.companionLineageRef,
            instanceRef = event.instanceRef,
            threadRef = event.threadRef,
            channelRef = event.channelRef,
            turnRef = event.turnRef,
            messageRef = event.messageRef,
            speakerRef = event.speakerRef,
            recipientRefs = event.recipientRefs,
            sequence = event.sequence,
            priorEventHash =
                requireNotNull(
                    event.priorEventHash,
                ),
            content = event.content,
            contentHash = event.contentHash,
            semanticRelay =
                requireNotNull(
                    event.semanticRelay,
                ),
            endpointProfileRef =
                requireNotNull(
                    event.endpointProfileRef,
                ),
            sanitizedEndpointOrigin =
                requireNotNull(
                    event.sanitizedEndpointOrigin,
                ),
            modelNameOrBoundedTestProfileRef =
                requireNotNull(
                    event.modelNameOrBoundedTestProfileRef,
                ),
            privacyClass = event.privacyClass,
            formedAt = event.formedAt,
        )

    private fun responseCoreV3(
        event: Event,
    ): VexLifeConversationContract.ResponseCoreV3 =
        VexLifeConversationContract.ResponseCoreV3(
            schemaVersion = event.schemaVersion,
            eventRef = event.eventRef,
            eventKind = event.eventKind,
            homeRef = event.homeRef,
            deviceRef = event.deviceRef,
            companionLineageRef = event.companionLineageRef,
            instanceRef = event.instanceRef,
            threadRef = event.threadRef,
            channelRef = event.channelRef,
            turnRef = event.turnRef,
            messageRef = event.messageRef,
            speakerRef = event.speakerRef,
            recipientRefs = event.recipientRefs,
            sequence = event.sequence,
            priorEventHash =
                requireNotNull(
                    event.priorEventHash,
                ),
            content = event.content,
            contentHash = event.contentHash,
            semanticRelay =
                requireNotNull(
                    event.semanticRelay,
                ),
            providerRef =
                requireNotNull(
                    event.providerRef,
                ),
            endpointProfileRef =
                requireNotNull(
                    event.endpointProfileRef,
                ),
            sanitizedEndpointOrigin =
                requireNotNull(
                    event.sanitizedEndpointOrigin,
                ),
            modelNameOrBoundedTestProfileRef =
                requireNotNull(
                    event.modelNameOrBoundedTestProfileRef,
                ),
            privacyClass = event.privacyClass,
            formedAt = event.formedAt,
        )

    private fun requestCore(
        event: Event,
    ): VexLifeConversationContract.RequestCoreV1 =
        VexLifeConversationContract.RequestCoreV1(
            schemaVersion = event.schemaVersion,
            eventRef = event.eventRef,
            eventKind = event.eventKind,
            homeRef = event.homeRef,
            deviceRef = event.deviceRef,
            companionLineageRef = event.companionLineageRef,
            instanceRef = event.instanceRef,
            threadRef = event.threadRef,
            channelRef = event.channelRef,
            turnRef = event.turnRef,
            messageRef = event.messageRef,
            speakerRef = event.speakerRef,
            recipientRefs = event.recipientRefs,
            sequence = event.sequence,
            priorEventHash = event.priorEventHash,
            content = event.content,
            contentHash = event.contentHash,
            privacyClass = event.privacyClass,
            formedAt = event.formedAt,
        )

    private fun responseCore(
        event: Event,
    ): VexLifeConversationContract.ResponseCoreV1 =
        VexLifeConversationContract.ResponseCoreV1(
            schemaVersion = event.schemaVersion,
            eventRef = event.eventRef,
            eventKind = event.eventKind,
            homeRef = event.homeRef,
            deviceRef = event.deviceRef,
            companionLineageRef = event.companionLineageRef,
            instanceRef = event.instanceRef,
            threadRef = event.threadRef,
            channelRef = event.channelRef,
            turnRef = event.turnRef,
            messageRef = event.messageRef,
            speakerRef = event.speakerRef,
            recipientRefs = event.recipientRefs,
            sequence = event.sequence,
            priorEventHash =
                requireNotNull(
                    event.priorEventHash,
                ),
            content = event.content,
            contentHash = event.contentHash,
            endpointProfileRef =
                requireNotNull(
                    event.endpointProfileRef,
                ),
            sanitizedEndpointOrigin =
                requireNotNull(
                    event.sanitizedEndpointOrigin,
                ),
            modelNameOrBoundedTestProfileRef =
                requireNotNull(
                    event.modelNameOrBoundedTestProfileRef,
                ),
            privacyClass = event.privacyClass,
            formedAt = event.formedAt,
        )

    private fun requestRecord(
        event: Event,
    ): VexLifeConversationContract.RequestV1 {
        val core =
            requestCore(
                event,
            )
        return VexLifeConversationContract.RequestV1(
            schemaVersion = core.schemaVersion,
            eventRef = core.eventRef,
            eventKind = core.eventKind,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef = core.companionLineageRef,
            instanceRef = core.instanceRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            turnRef = core.turnRef,
            messageRef = core.messageRef,
            speakerRef = core.speakerRef,
            recipientRefs = core.recipientRefs,
            sequence = core.sequence,
            priorEventHash = core.priorEventHash,
            content = core.content,
            contentHash = core.contentHash,
            privacyClass = core.privacyClass,
            formedAt = core.formedAt,
            eventHash = event.eventHash,
        )
    }

    private fun responseRecord(
        event: Event,
    ): VexLifeConversationContract.ResponseV1 {
        val core =
            responseCore(
                event,
            )
        return VexLifeConversationContract.ResponseV1(
            schemaVersion = core.schemaVersion,
            eventRef = core.eventRef,
            eventKind = core.eventKind,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef = core.companionLineageRef,
            instanceRef = core.instanceRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            turnRef = core.turnRef,
            messageRef = core.messageRef,
            speakerRef = core.speakerRef,
            recipientRefs = core.recipientRefs,
            sequence = core.sequence,
            priorEventHash = core.priorEventHash,
            content = core.content,
            contentHash = core.contentHash,
            endpointProfileRef = core.endpointProfileRef,
            sanitizedEndpointOrigin = core.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = core.modelNameOrBoundedTestProfileRef,
            privacyClass = core.privacyClass,
            formedAt = core.formedAt,
            eventHash = event.eventHash,
        )
    }

    private fun requestRecordV2(
        event: Event,
    ): VexLifeConversationContract.RequestV2 {
        val core =
            requestCoreV2(
                event,
            )
                .let(
                    VexLifeConversationContract::validateRequestCoreV2,
                )
        return VexLifeConversationContract.RequestV2(
            schemaVersion = core.schemaVersion,
            eventRef = core.eventRef,
            eventKind = core.eventKind,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef = core.companionLineageRef,
            instanceRef = core.instanceRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            turnRef = core.turnRef,
            messageRef = core.messageRef,
            speakerRef = core.speakerRef,
            recipientRefs = core.recipientRefs,
            sequence = core.sequence,
            priorEventHash = core.priorEventHash,
            content = core.content,
            contentHash = core.contentHash,
            semanticRelay = core.semanticRelay,
            privacyClass = core.privacyClass,
            formedAt = core.formedAt,
            eventHash = event.eventHash,
        )
    }

    private fun responseRecordV2(
        event: Event,
    ): VexLifeConversationContract.ResponseV2 {
        val core =
            responseCoreV2(
                event,
            )
                .let(
                    VexLifeConversationContract::validateResponseCoreV2,
                )
        return VexLifeConversationContract.ResponseV2(
            schemaVersion = core.schemaVersion,
            eventRef = core.eventRef,
            eventKind = core.eventKind,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef = core.companionLineageRef,
            instanceRef = core.instanceRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            turnRef = core.turnRef,
            messageRef = core.messageRef,
            speakerRef = core.speakerRef,
            recipientRefs = core.recipientRefs,
            sequence = core.sequence,
            priorEventHash = core.priorEventHash,
            content = core.content,
            contentHash = core.contentHash,
            semanticRelay = core.semanticRelay,
            endpointProfileRef = core.endpointProfileRef,
            sanitizedEndpointOrigin = core.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = core.modelNameOrBoundedTestProfileRef,
            privacyClass = core.privacyClass,
            formedAt = core.formedAt,
            eventHash = event.eventHash,
        )
    }

    private fun responseRecordV3(
        event: Event,
    ): VexLifeConversationContract.ResponseV3 {
        val core =
            responseCoreV3(
                event,
            )
                .let(
                    VexLifeConversationContract::validateResponseCoreV3,
                )
        return VexLifeConversationContract.ResponseV3(
            schemaVersion = core.schemaVersion,
            eventRef = core.eventRef,
            eventKind = core.eventKind,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef = core.companionLineageRef,
            instanceRef = core.instanceRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            turnRef = core.turnRef,
            messageRef = core.messageRef,
            speakerRef = core.speakerRef,
            recipientRefs = core.recipientRefs,
            sequence = core.sequence,
            priorEventHash = core.priorEventHash,
            content = core.content,
            contentHash = core.contentHash,
            semanticRelay = core.semanticRelay,
            providerRef = core.providerRef,
            endpointProfileRef = core.endpointProfileRef,
            sanitizedEndpointOrigin = core.sanitizedEndpointOrigin,
            modelNameOrBoundedTestProfileRef = core.modelNameOrBoundedTestProfileRef,
            privacyClass = core.privacyClass,
            formedAt = core.formedAt,
            eventHash = event.eventHash,
        )
    }

    private fun headProjection(
        value: VexLifeConversationContract.Head,
        requestEventHash: String,
    ): Head =
        Head(
            schemaVersion = value.schemaVersion,
            conversationHeadSha256 = value.conversationHeadSha256,
            homeRef = value.homeRef,
            deviceRef = value.deviceRef,
            companionLineageRef = value.companionLineageRef,
            instanceRef = value.instanceRef,
            threadRef = value.threadRef,
            turnRef = value.turnRef,
            requestMessageRef = value.requestMessageRef,
            responseMessageRef = value.responseMessageRef,
            requestEventHash = requestEventHash,
            eventHash = value.eventHash,
            contextSha256 = value.contextSha256,
            contextPath = value.contextPath,
            sequence = value.sequence,
            priorConversationHeadSha256 = value.priorConversationHeadSha256,
            formedAt = value.formedAt,
        )

    private fun eventPath(
        event: Event,
    ): Path =
        eventPath(
            sequence = event.sequence,
            eventHash = event.eventHash,
        )

    private fun eventPath(
        sequence: Long,
        eventHash: String,
    ): Path =
        VexOwnedPath.resolveInside(
            eventsDirectory,
            eventFilename(
                sequence = sequence,
                eventHash = eventHash,
            ),
        )

    private fun eventFilename(
        event: Event,
    ): String =
        eventFilename(
            sequence = event.sequence,
            eventHash = event.eventHash,
        )

    private fun eventFilename(
        sequence: Long,
        eventHash: String,
    ): String =
        sequence
            .toString()
            .padStart(
                8,
                '0',
            ) +
            "-" +
            eventHash +
            ".json"

    private fun immutableHeadPath(
        hash: String,
    ): Path =
        VexOwnedPath.resolveInside(
            headsDirectory,
            "$hash.json",
        )

    private fun ensureAddressMaterializedForWrite(
        formedAt: Instant,
    ) {
        if (
            threadRef ==
                DirectConversationIdentity.ThreadRef &&
            channelRef ==
                DirectConversationIdentity.ChannelRef
        ) {
            return
        }
        materializeAddressRecord(
            formedAt,
        )
    }

    private fun materializeAddressRecord(
        formedAt: Instant,
    ): AddressRecord {
        val core =
            AddressCore(
                schemaVersion = AddressSchema,
                homeRef = manifest.homeRef,
                deviceRef = manifest.currentDeviceRef,
                companionLineageRef = manifest.currentCompanionLineageRef,
                projectRef = DirectConversationIdentity.ProjectRef,
                threadRef = threadRef,
                channelRef = channelRef,
                companionRoleRef = DirectConversationIdentity.CompanionRoleRef,
                formedAt = formedAt.toString(),
            )
        val record =
            AddressRecord(
                schemaVersion = core.schemaVersion,
                homeRef = core.homeRef,
                deviceRef = core.deviceRef,
                companionLineageRef = core.companionLineageRef,
                projectRef = core.projectRef,
                threadRef = core.threadRef,
                channelRef = core.channelRef,
                companionRoleRef = core.companionRoleRef,
                formedAt = core.formedAt,
                addressSha256 =
                    semanticHash(
                        core,
                    ),
            )
                .also(
                    ::validateAddressRecord,
                )
        val existing =
            VexDurableContractFile.read<AddressRecord>(
                ownedRoot = productHome,
                path = addressPath,
            )
        if (
            existing !=
                null
        ) {
            validateAddressRecord(
                existing,
            )
            return existing
        }
        VexDurableContractFile.write(
            ownedRoot = productHome,
            path = addressPath,
            value = record,
        )
        return requireNotNull(
            VexDurableContractFile.read<AddressRecord>(
                ownedRoot = productHome,
                path = addressPath,
            ),
        ) {
            "canonical direct Conversation address did not persist"
        }
            .also(
                ::validateAddressRecord,
            )
    }

    private fun validateAddressRecord(
        record: AddressRecord,
    ) {
        require(
            record.schemaVersion ==
                AddressSchema &&
                record.homeRef ==
                manifest.homeRef &&
                record.deviceRef ==
                manifest.currentDeviceRef &&
                record.companionLineageRef ==
                manifest.currentCompanionLineageRef &&
                record.projectRef ==
                DirectConversationIdentity.ProjectRef &&
                record.threadRef ==
                threadRef &&
                record.channelRef ==
                channelRef &&
                record.companionRoleRef ==
                DirectConversationIdentity.CompanionRoleRef &&
                semanticHash(
                    AddressCore(
                        schemaVersion = record.schemaVersion,
                        homeRef = record.homeRef,
                        deviceRef = record.deviceRef,
                        companionLineageRef = record.companionLineageRef,
                        projectRef = record.projectRef,
                        threadRef = record.threadRef,
                        channelRef = record.channelRef,
                        companionRoleRef = record.companionRoleRef,
                        formedAt = record.formedAt,
                    ),
                ) ==
                record.addressSha256,
        ) {
            "canonical direct Conversation address identity is invalid"
        }
        Instant.parse(
            record.formedAt,
        )
        requireSha256(
            record.addressSha256,
            "address.addressSha256",
        )
    }

    private fun contextRelativePath(
        turnRef: String,
    ): String =
        "context/" +
            manifest.currentCompanionLineageRef +
            "/" +
            threadRef +
            "/" +
            turnRef +
            ".json"

    private fun acquireThreadWriterLease(
        instanceRef: String,
    ): HeldThreadWriterLease {
        requireSafeRef(
            instanceRef,
            "instanceRef",
        )
        VexOwnedPath.ensureDirectory(
            productHome,
            lockDirectory,
        )

        val core =
            ThreadWriterLeaseCore(
                schemaVersion = ThreadWriterLeaseSchema,
                companionLineageRef = manifest.currentCompanionLineageRef,
                threadRef = threadRef,
                instanceRef = instanceRef,
                lockToken =
                    UUID.randomUUID()
                        .toString()
                        .lowercase(),
                pid = ProcessHandle.current().pid(),
                formedAt = Instant.now().toString(),
            )
        val lease =
            ThreadWriterLease(
                schemaVersion = core.schemaVersion,
                companionLineageRef = core.companionLineageRef,
                threadRef = core.threadRef,
                instanceRef = core.instanceRef,
                lockToken = core.lockToken,
                pid = core.pid,
                formedAt = core.formedAt,
                leaseSha256 =
                    semanticHash(
                        core,
                    ),
            )

        try {
            Files.newOutputStream(
                lockPath,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
            )
                .bufferedWriter(
                    StandardCharsets.UTF_8,
                )
                .use {
                    writer ->
                    writer.write(
                        VexContractJson.encode(
                            lease,
                        ),
                    )
                    writer.newLine()
                }
            VexDurableContractFile.secureFile(
                lockPath,
            )
        } catch (
            _: FileAlreadyExistsException,
        ) {
            val observed =
                requireNotNull(
                    VexDurableContractFile.read<ThreadWriterLease>(
                        ownedRoot = productHome,
                        path = lockPath,
                    ),
                ) {
                    "thread writer lease exists but is unreadable"
                }
            require(
                validateThreadLease(
                    observed,
                ),
            ) {
                "thread writer lease is invalid"
            }
            when (
                processState(
                    observed.pid,
                )
            ) {
                "ABSENT" ->
                    error(
                        "THREAD_WRITER_RECOVERY_REQUIRED: prior thread writer process is absent; preserve the lease for explicit recovery",
                    )

                "ACTIVE" ->
                    error(
                        "THREAD_WRITER_CONFLICT: another active thread writer owns this Conversation",
                    )

                else ->
                    error(
                        "THREAD_WRITER_CONFLICT: prior thread writer ownership is unverifiable",
                    )
            }
        }

        return HeldThreadWriterLease(
            lease,
        )
    }

    private fun validateThreadLease(
        lease: ThreadWriterLease,
    ): Boolean {
        if (
            lease.schemaVersion !=
                ThreadWriterLeaseSchema ||
            lease.companionLineageRef !=
                manifest.currentCompanionLineageRef ||
            lease.threadRef !=
                threadRef ||
            lease.pid <=
                0
        ) {
            return false
        }
        return try {
            requireSafeRef(
                lease.instanceRef,
                "thread lease instanceRef",
            )
            lease.leaseSha256 ==
                semanticHash(
                    ThreadWriterLeaseCore(
                        schemaVersion = lease.schemaVersion,
                        companionLineageRef = lease.companionLineageRef,
                        threadRef = lease.threadRef,
                        instanceRef = lease.instanceRef,
                        lockToken = lease.lockToken,
                        pid = lease.pid,
                        formedAt = lease.formedAt,
                    ),
                )
        } catch (
            _: Exception,
        ) {
            false
        }
    }

    private fun processState(
        pid: Long,
    ): String =
        try {
            ProcessHandle
                .of(
                    pid,
                )
                .map {
                    process ->
                    if (
                        process.isAlive
                    ) {
                        "ACTIVE"
                    } else {
                        "ABSENT"
                    }
                }
                .orElse(
                    "ABSENT",
                )
        } catch (
            _: Exception,
        ) {
            "UNVERIFIABLE"
        }

    private fun currentProcessInstanceRef(): String =
        InstancePrefix +
            "." +
            ProcessHandle.current()
                .pid()

    private fun contentHash(
        value: String,
    ): String =
        sha256(
            VexContractJson.canonicalEncode(
                value,
            ),
        )

    private inline fun <reified T> semanticHash(
        value: T,
    ): String =
        sha256(
            VexContractJson.canonicalEncode(
                value,
            ),
        )

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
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

    private fun requireSafeRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[a-z0-9](?:[a-z0-9._-]{0,126}[a-z0-9])?",
                ),
            ),
        ) {
            "$label must be one lowercase portable canonical ref"
        }
    }

    private fun requireNonEmpty(
        value: String,
        label: String,
    ) {
        require(
            value.isNotEmpty(),
        ) {
            "$label must be non-empty"
        }
    }

    private fun requireSha256(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[0-9a-f]{64}",
                ),
            ),
        ) {
            "$label must be one lowercase SHA-256"
        }
    }

    private fun requireLoopbackOrigin(
        value: String,
    ) {
        val uri =
            URI(
                value,
            )

        require(
            uri.scheme ==
                "http" &&
                uri.userInfo ==
                null &&
                uri.query ==
                null &&
                uri.fragment ==
                null &&
                (
                    uri.host ==
                        "127.0.0.1" ||
                        uri.host ==
                        "::1"
                ) &&
                uri.port >
                0 &&
                (
                    uri.path.isNullOrEmpty() ||
                        uri.path ==
                        "/"
                ),
        ) {
            "canonical Conversation response origin must be numeric-loopback HTTP"
        }
    }
}

// [VXG RealForever]
