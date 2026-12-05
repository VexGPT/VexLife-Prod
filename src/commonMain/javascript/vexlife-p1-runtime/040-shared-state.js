//! Owner: Shared browser state for every Family (one object; Family-owned slices are a follow-up)
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const state = {
    conversation: null,
    // Browser-session read projection over canonical Conversation truth. These values
    // never become Conversation identity/source; they only remember what exact history
    // this browser has loaded so polling can merge new tail source without discarding it.
    conversationWindowOldestReturned: null,
    conversationWindowHasOlder: false,
    conversationWindowLoadingOlder: false,
    // Mounted canonical-history neighborhood. Loaded history remains in
    // state.conversation; these bounds own presentation residency only.
    conversationDomStartSequence: null,
    conversationDomEndSequence: null,
    conversationDomAdjusting: false,
    conversationAverageMessageHeight: null,
    conversationNavigation: null,
    conversationNavigationInFlight: false,
    // Browser-session manifestation of the one Product Control currently in flight.
    // It never becomes Conversation or Historical Reach truth; returned projections do.
    conversationNavigationPendingKind: null,
    conversationNavigationPendingThreadRef: null,
    conversationTitleRequestInFlight: false,
    // Browser-session projection for the exact Product retirement request currently being
    // presented. The retirementRef itself is re-formable from the portable threadRef, so
    // presentation reload does not strand the durable RETIRED_BY_PERSON + prepared Plan.
    conversationRetirementPending: null,
    conversationRetirementRequestInFlight: false,
    // Browser-session menu residency only. Navigation remains Product-owned; this key
    // merely prevents a harmless poll from replacing an open Archives action menu.
    archivesOpenActionKey: null,
    freshConversationAddressKey: null,
    conversationTurn: null,
    attachmentDraft: null,
    // Browser-only upload transport/progress. Semantic draft truth remains service-owned.
    attachmentUploads: new Map(),
    context: null,
    currentness: null,
    currentState: null,
    vision: null,
    visionInFlight: false,
    privateMode: null,
    privateInFlight: false,
    settings: null,
    releaseAlerts: null,
    releaseAlertsOpen: false,
    quickActionsOpen: false,
    languageOpen: false,
    privatePending: null,
    app: (() => {
      try {
        const saved = localStorage.getItem(apps.storageKey);
        if (saved && apps.keys.includes(saved)) return saved;
      } catch {}
      return apps.sourceTemplate;
    })(),
    memory: null,
    contextProfiles: null,
    foundationalField: null,
    vexLabs: null,
    vexLabsDraft: null,
    vexLabsLastResult: null,
    vexLabsInFlight: false,
    vexLabsPending: null,
    companionMode: 'CONVERSATION',
    contextProfileDirty: false,
    contextProfileInFlight: false,
    // Browser-session presentation preference only. Never part of a portable Context Profile.
    contextProcessRetention: 'SESSION_ONLY',
    // Browser-session presentation state only. Conversation remains the exact owner;
    // this map only remembers which long projected message cards the person collapsed.
    contextConversationTurnRef: null,
    contextConversationCollapsedByEventRef: new Map(),
    diagnostics: null,
    diagnosticsInFlight: false,
    // Settings → Models keeps Local detail plus one provider-neutral source projection.
    models: null,
    modelSources: null,
    modelsInFlight: false,
    modelImportInFlight: false,
    partnerConnectionAvailability: null,
    partnerConnectionInFlight: false,
    // Local microphone recognition is independent from the serving reasoning model.
    localAsr: null,
    localAsrInFlight: false,
    localSources: null,
    localSourcesInFlight: false,
    workspaceEffects: null,
    workspaceEffectsInFlight: false,
    workspaceChecks: null,
    workspaceChecksInFlight: false,
    workspaceRuns: null,
    workspaceRunsInFlight: false,
    workspaceStrings: null,
    browserContext: null,
    includePage: false,
    humanPageUrl: null,
    humanFrameLoadExpected: false,
    contextTargetPageUrl: null,
    contextLoading: false,
    view: 'conversation',
    allocation: null,
    collapsed: 'none',
    pending: null,
    sendInFlight: false,
    // Presentation transport is not ConversationTurn truth.
    // Conversation Send presentation relationship:
    // - ConversationTurn owns whether Send/Stop is semantically lawful.
    // - pending + sendInFlight keep one exact browser Send in custody until canonical
    //   Conversation/Context refresh has completed and that pending identity is retired.
    // - the Send SSE carries ephemeral progress plus an optional exact terminal result.
    // - if the exact terminal result arrives first, presentation settles normally.
    // - if ConversationTurn reports terminal READY for this exact Send first while its
    //   terminal presentation is still unresolved, presentation immediately abandons only
    //   that stale stream and reconciles the same idempotency key.
    // - initial/stale READY for another attempt is not evidence that this Send completed.
    // Elapsed time never becomes relationship State.
    sendTransportAbortController: null,
    sendTransportAdmitted: false,
    sendTerminalObserved: false,
    sendCancelInFlight: false,
    sendCancelRequested: false,
    streamPhase: null,
    streamedContent: '',
    streamedReasoning: '',
    thoughtsVisible: true,
    humanReasoningByResponse: new Map(),
    // Exact provider requests returned only by the live Send. Never persisted or re-formed.
    providerRequestsByResponse: new Map(),
    // Human-readable browser-session projection of facts already emitted by the Send
    // stream. This is deliberately not a turn/stage owner: it may open/freeze visual
    // containers, but it never feeds DirectCompanionTurn, capability execution, or the
    // raw streamedReasoning/streamedContent buffers consumed by Speech/Kokoro.
    liveProcessEntries: [],
    processEntriesByResponse: new Map(),
    // Session-only presentation of terminal failed Sends. Conversation/recovery remains
    // the semantic owner; this only preserves what the human already saw in this browser
    // so terminal failure does not erase the process before the next lawful Control.
    // Browser-session presentation keyed by exact Conversation address. A stopped or
    // terminally failed attempt belongs only to the Conversation in which it occurred.
    // Canonical Conversation remains the durable owner; this map is never persisted.
    failedAttemptsByConversation: new Map(),
    liveProcessExpanded: true,
    liveProcessManuallyToggled: false,
    // What Vex reached during the live turn (bridge uses: handle/action/target/state), and
    // per completed response for this browser session. Reach, never the content.
    liveReaches: [],
    reachesByResponse: new Map(),
    expandedThoughts: new Set(),
    timelineFollowTail: true,
    timelineScrollTop: 0,
    // Native Selection becomes non-collapsed only after a pointer drag begins. Pin the
    // mounted timeline from pointer-down so a selectionchange collapse/recycle cannot
    // replace the exact text node the human started from before the new range exists.
    timelineSelectionPointerId: null,
    reasoningViewports: new Map(),
    theme: null
  };

