package vexlife.continuity

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationStore
import vexlife.memory.VexLifeCurrentMemoryReader

/**
 * Bounded federation over independently owned direct Conversation Locators.
 *
 * Each source thread remains one exact Conversation + Memory lifecycle + derived Locator generation.
 * This owner does not merge generations, rank one thread above another semantically, or reinterpret a
 * thread-local miss as global absence.
 *
 * Permanent:
 *
 * MISS_IN_ONE_THREAD != NOT_FOUND_GLOBALLY
 * FALLBACK_IN_ONE_THREAD != FALLBACK_IN_ANOTHER
 * FEDERATED_FOUND != SEMANTIC_ACCEPTANCE
 * FEDERATED_FOUND != SOURCE MERGE
 * THREAD_FRONTIER_PRESENT != EXHAUSTIVE_SEARCH
 *
 * The current active turn should normally exclude its own thread and keep using its already-held
 * Conversation/Revisit custody. Historical threads are read one at a time through their own writer
 * lease so Locator currentness and exact reopen remain source-thread fenced.
 */
internal object VexLifeFederatedContinuitySourceLocator {
    const val StateReturned =
        "RETURNED"

    const val StatePartial =
        "PARTIAL"

    const val StateNotFound =
        "NOT_FOUND"

    const val DefaultMaximumThreads =
        8

    const val MaximumThreads =
        32

    const val MaximumFrontierThreadRefs =
        24

    data class Request(
        val queryTerms: List<String>,
        val speakerScope: VexLifeContinuitySourceLocator.SpeakerScope,
        val excludedThreadRefs: Set<String> = emptySet(),
        val preferredThreadRefs: List<String> = emptyList(),
        val maximumThreads: Int = DefaultMaximumThreads,
    ) {
        init {
            require(
                queryTerms.isNotEmpty() &&
                    queryTerms.size <=
                        VexLifeContinuitySourceLocator.MaximumQueryTerms &&
                    queryTerms.all {
                        it.trim().length in
                            3..VexLifeContinuitySourceLocator.MaximumQueryTermCharacters
                    }
            ) {
                "federated Locator query terms are outside the admitted Locator range"
            }
            require(
                maximumThreads in
                    1..MaximumThreads
            ) {
                "federated Locator maximumThreads is outside the admitted range"
            }
            require(
                preferredThreadRefs.distinct().size ==
                    preferredThreadRefs.size
            ) {
                "federated Locator preferred thread refs must be unique"
            }
            (
                excludedThreadRefs +
                    preferredThreadRefs
            )
                .forEach {
                    requirePortableRef(
                        it,
                        "threadRef",
                    )
                }
        }
    }

    fun interface BackendProvider {
        fun backendFor(
            address: DirectConversationAddressDirectory.Binding,
        ): VexLifeContinuitySourceLocator.Backend
    }

    fun interface ThreadAdmission {
        fun allowed(
            address: DirectConversationAddressDirectory.Binding,
        ): Boolean
    }

    sealed interface ThreadOutcome {
        val threadRef: String
        val channelRef: String
        val sourceLifecycleBindingRef: String
        val currentConversationHeadSha256: String?
    }

    data class Found(
        override val threadRef: String,
        override val channelRef: String,
        override val sourceLifecycleBindingRef: String,
        override val currentConversationHeadSha256: String?,
        val generationConversationHeadSha256: String?,
        val historicalCurrentizedEventRefs: Set<String>,
        val candidates: List<VexLifeContinuitySourceLocator.ResolvedCandidate>,
        val exactEventFileReadCount: Int,
        val exactHeadFileReadCount: Int,
        val wholeHistoryHeadTraversalPerformed: Boolean,
        val derivedEntryScanCount: Int,
        val derivedPostingLookupCount: Int,
    ) : ThreadOutcome

    data class CurrentMiss(
        override val threadRef: String,
        override val channelRef: String,
        override val sourceLifecycleBindingRef: String,
        override val currentConversationHeadSha256: String?,
        val generationConversationHeadSha256: String?,
        val derivedEntryScanCount: Int,
        val derivedPostingLookupCount: Int,
    ) : ThreadOutcome

    data class FallbackRequired(
        override val threadRef: String,
        override val channelRef: String,
        override val sourceLifecycleBindingRef: String,
        override val currentConversationHeadSha256: String?,
        val generationConversationHeadSha256: String?,
        val reason: VexLifeContinuitySourceLocator.FallbackReason,
    ) : ThreadOutcome

    data class Gap(
        override val threadRef: String,
        override val channelRef: String,
        override val sourceLifecycleBindingRef: String,
        override val currentConversationHeadSha256: String?,
        val reason: String,
    ) : ThreadOutcome {
        init {
            require(
                reason.isNotBlank()
            ) {
                "federated Locator gap reason must be non-empty"
            }
        }
    }

    data class Result(
        val state: String,
        val request: Request,
        val outcomes: List<ThreadOutcome>,
        val scannedThreadRefs: List<String>,
        val frontierThreadRefs: List<String>,
        val frontierThreadCount: Int,
        val foundCandidateCount: Int,
        val exactEventFileReadCount: Int,
        val exactHeadFileReadCount: Int,
        val wholeHistoryHeadTraversalPerformed: Boolean,
        val effectsPerformed: Boolean = false,
    ) {
        init {
            require(
                state in
                    setOf(
                        StateReturned,
                        StatePartial,
                        StateNotFound,
                    )
            ) {
                "federated Locator state is invalid"
            }
            require(
                scannedThreadRefs.distinct().size ==
                    scannedThreadRefs.size &&
                    frontierThreadRefs.distinct().size ==
                    frontierThreadRefs.size &&
                    scannedThreadRefs
                        .toSet()
                        .intersect(
                            frontierThreadRefs.toSet(),
                        )
                        .isEmpty()
            ) {
                "federated Locator scanned/frontier thread identity is invalid"
            }
            require(
                frontierThreadCount >=
                    frontierThreadRefs.size
            ) {
                "federated Locator frontier count is invalid"
            }
            require(
                !effectsPerformed
            ) {
                "federated Locator result may not claim an effect"
            }
        }
    }

    fun locate(
        productHome: Path,
        request: Request,
        backendProvider: BackendProvider,
        threadAdmission: ThreadAdmission =
            ThreadAdmission {
                true
            },
    ): Result {
        val addresses =
            DirectConversationAddressDirectory.list(
                productHome = productHome,
                limit = 1000,
            )
                .filter {
                    it.threadRef !in
                        request.excludedThreadRefs &&
                        threadAdmission.allowed(
                            it,
                        )
                }
        val byThread =
            addresses.associateBy(
                DirectConversationAddressDirectory.Binding::threadRef,
            )
        val preferred =
            request.preferredThreadRefs
                .mapNotNull(
                    byThread::get,
                )
        val preferredRefs =
            preferred
                .map(
                    DirectConversationAddressDirectory.Binding::threadRef,
                )
                .toSet()
        val ordered =
            preferred +
                addresses
                    .filter {
                        it.threadRef !in
                            preferredRefs
                    }
                    .sortedWith(
                        compareByDescending<DirectConversationAddressDirectory.Binding> {
                            it.formedAt !=
                                null
                        }
                            .thenByDescending {
                                it.formedAt
                                    .orEmpty()
                            }
                            .thenBy(
                                DirectConversationAddressDirectory.Binding::threadRef,
                            ),
                    )

        val scanned =
            ordered.take(
                request.maximumThreads,
            )
        val frontier =
            ordered.drop(
                request.maximumThreads,
            )
        val outcomes =
            scanned.map {
                address ->
                locateOne(
                    productHome = productHome,
                    address = address,
                    request = request,
                    backendProvider = backendProvider,
                )
            }

        val foundCandidateCount =
            outcomes
                .filterIsInstance<Found>()
                .sumOf {
                    it.candidates.size
                }
        val incomplete =
            frontier.isNotEmpty() ||
                outcomes.any {
                    it is
                        FallbackRequired ||
                        it is
                        Gap
                }
        val state =
            when {
                incomplete ->
                    StatePartial

                foundCandidateCount >
                    0 ->
                    StateReturned

                else ->
                    StateNotFound
            }

        return Result(
            state = state,
            request = request,
            outcomes = outcomes,
            scannedThreadRefs =
                scanned.map(
                    DirectConversationAddressDirectory.Binding::threadRef,
                ),
            frontierThreadRefs =
                frontier
                    .take(
                        MaximumFrontierThreadRefs,
                    )
                    .map(
                        DirectConversationAddressDirectory.Binding::threadRef,
                    ),
            frontierThreadCount =
                frontier.size,
            foundCandidateCount =
                foundCandidateCount,
            exactEventFileReadCount =
                outcomes
                    .filterIsInstance<Found>()
                    .sumOf(
                        Found::exactEventFileReadCount,
                    ),
            exactHeadFileReadCount =
                outcomes
                    .filterIsInstance<Found>()
                    .sumOf(
                        Found::exactHeadFileReadCount,
                    ),
            wholeHistoryHeadTraversalPerformed =
                outcomes
                    .filterIsInstance<Found>()
                    .any(
                        Found::wholeHistoryHeadTraversalPerformed,
                    ),
        )
    }

    private fun locateOne(
        productHome: Path,
        address: DirectConversationAddressDirectory.Binding,
        request: Request,
        backendProvider: BackendProvider,
    ): ThreadOutcome {
        val lifecycle =
            runCatching {
                VexLifeCurrentMemoryReader
                    .readConversationRecallMembrane(
                        productHome = productHome,
                        threadRef = address.threadRef,
                    )
            }
                .getOrElse {
                    error ->
                    return Gap(
                        threadRef = address.threadRef,
                        channelRef = address.channelRef,
                        sourceLifecycleBindingRef =
                            VexLifeContinuitySourceLocator.UnboundSourceLifecycleBindingRef,
                        currentConversationHeadSha256 =
                            DirectConversationStore(
                                productHome = productHome,
                                threadRef = address.threadRef,
                                channelRef = address.channelRef,
                            )
                                .currentHeadCoordinate()
                                ?.conversationHeadSha256,
                        reason =
                            "MEMORY_RECALL_MEMBRANE_UNAVAILABLE:" +
                                error.javaClass.simpleName,
                    )
                }
        val currentHead =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .currentHeadCoordinate()
        if (
            currentHead ==
                null
        ) {
            return CurrentMiss(
                threadRef = address.threadRef,
                channelRef = address.channelRef,
                sourceLifecycleBindingRef =
                    lifecycle.bindingRef,
                currentConversationHeadSha256 =
                    null,
                generationConversationHeadSha256 =
                    null,
                derivedEntryScanCount =
                    0,
                derivedPostingLookupCount =
                    0,
            )
        }

        val backend =
            runCatching {
                backendProvider.backendFor(
                    address,
                )
            }
                .getOrElse {
                    error ->
                    return Gap(
                        threadRef = address.threadRef,
                        channelRef = address.channelRef,
                        sourceLifecycleBindingRef =
                            lifecycle.bindingRef,
                        currentConversationHeadSha256 =
                            DirectConversationStore(
                                productHome = productHome,
                                threadRef = address.threadRef,
                                channelRef = address.channelRef,
                            )
                                .currentHeadCoordinate()
                                ?.conversationHeadSha256,
                        reason =
                            "LOCATOR_BACKEND_UNAVAILABLE:" +
                                error.javaClass.simpleName,
                    )
                }

        return runCatching {
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .withWriterLease(
                    instanceRef =
                        "instance.vexlife-prod.federated-locator." +
                            sha256(
                                address.threadRef,
                            )
                                .take(
                                    24,
                                ),
                ) {
                    val located =
                        VexLifeContinuitySourceLocator.locate(
                            conversationOwner = this,
                            queryTerms = request.queryTerms,
                            speakerScope = request.speakerScope,
                            backend = backend,
                            excludedEventRefs =
                                lifecycle.blockedEventRefs,
                            sourceLifecycleBindingRef =
                                lifecycle.bindingRef,
                        )
                    when (
                        located
                    ) {
                        is VexLifeContinuitySourceLocator.LocateOutcome.Found ->
                            Found(
                                threadRef = address.threadRef,
                                channelRef = address.channelRef,
                                sourceLifecycleBindingRef =
                                    lifecycle.bindingRef,
                                currentConversationHeadSha256 =
                                    located.currentConversationHeadSha256,
                                generationConversationHeadSha256 =
                                    located.generationConversationHeadSha256,
                                historicalCurrentizedEventRefs =
                                    lifecycle.historicalCurrentizedEventRefs,
                                candidates =
                                    located.candidates,
                                exactEventFileReadCount =
                                    located.exactEventFileReadCount,
                                exactHeadFileReadCount =
                                    located.exactHeadFileReadCount,
                                wholeHistoryHeadTraversalPerformed =
                                    located.wholeHistoryHeadTraversalPerformed,
                                derivedEntryScanCount =
                                    located.derivedEntryScanCount,
                                derivedPostingLookupCount =
                                    located.derivedPostingLookupCount,
                            )

                        is VexLifeContinuitySourceLocator.LocateOutcome.CurrentMiss ->
                            CurrentMiss(
                                threadRef = address.threadRef,
                                channelRef = address.channelRef,
                                sourceLifecycleBindingRef =
                                    lifecycle.bindingRef,
                                currentConversationHeadSha256 =
                                    located.currentConversationHeadSha256,
                                generationConversationHeadSha256 =
                                    located.generationConversationHeadSha256,
                                derivedEntryScanCount =
                                    located.derivedEntryScanCount,
                                derivedPostingLookupCount =
                                    located.derivedPostingLookupCount,
                            )

                        is VexLifeContinuitySourceLocator.LocateOutcome.FallbackRequired ->
                            FallbackRequired(
                                threadRef = address.threadRef,
                                channelRef = address.channelRef,
                                sourceLifecycleBindingRef =
                                    lifecycle.bindingRef,
                                currentConversationHeadSha256 =
                                    located.currentConversationHeadSha256,
                                generationConversationHeadSha256 =
                                    located.generationConversationHeadSha256,
                                reason =
                                    located.reason,
                            )
                    }
                }
        }
            .getOrElse {
                error ->
                Gap(
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                    sourceLifecycleBindingRef =
                        lifecycle.bindingRef,
                    currentConversationHeadSha256 =
                        DirectConversationStore(
                            productHome = productHome,
                            threadRef = address.threadRef,
                            channelRef = address.channelRef,
                        )
                            .currentHeadCoordinate()
                            ?.conversationHeadSha256,
                    reason =
                        "SOURCE_THREAD_READ_UNAVAILABLE:" +
                            error.javaClass.simpleName,
                )
            }
    }

    private fun requirePortableRef(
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
}

// [VXG RealForever]
