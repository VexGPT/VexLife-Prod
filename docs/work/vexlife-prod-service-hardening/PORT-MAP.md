
# Product-service port ledger

[VXG RealForever]

This ledger maps the current PR719 God-file shape into the relationship body defined by README.md.
It is migration guidance, not a second architecture owner.

Historical baseline that exposed the locality pressure:

~~~text
VexLifeProdLocalService.kt
PR719 ccfff80b2d10f08ef971ba0c423801f7c259688b
9,423 lines
61 handle methods
~~~

Current hardening checkpoint:

~~~text
parent PR719 90cd754adcc52f61b819316dada5ad89dad9fa25
PR736 head   edb770198e585458b5894f9b673838d5f3dd6ff0
PR736 tree   1dec13e6b24abd0ebd57b66dae59e2fd33234293

first Conversation Turn custody seam extracted
SourceOwner A003 PASS
fresh affected Assurance pending
~~~

## Parent Product host: keep only sustained process composition

Keep in the top-level host:

~~~text
HttpServer + frame-host lifetime
shared ExecutorService lifetime
exact startup/session source binding
runtime Session reuse/replacement/close handoff
construction of already-earned owners
shared ConversationExecutionGate construction
child sustained-realization construction
top-level dispatch
close ordering
~~~

The host may retain children; it must not flatten their meaning back into itself.

## Shared transport membrane

Current transport-only responsibilities:

~~~text
handle dispatch
Host / Origin / Sec-Fetch admission
method / content-type admission
bounded request bytes
strict JSON decode
typed response encode
HTTP status / ErrorResponse
SSE carriage
~~~

Permanent:

~~~text
HTTP ROUTE != SEMANTIC OWNER
HTTP SUCCESS != PRODUCT OUTCOME
HTTP LOSS != PRODUCT FAILURE
SSE DELIVERY != PROVIDER CUSTODY
~~~

## Conversation Turn braid: first production extraction

Current relationship participants:

~~~text
VexLifeConversationTurnFamily
VexLifeConversationExecutionGate
activeTurn + cancellation
initialLocalStartPresentationPending
DirectCompanionTurn
local turn executors
Partner turn executors
stream projection
Conversation / Context durable result
~~~

Current God-file regions include:

~~~text
conversationTurnState
followUpReadinessProjection
conversationTurnProjection
handleConversationTurn
handleConversationCancel
handleSend
sendIntent
sendResponse
acceptsEventStream
handleStreamingSend
humanReasoningProjection
~~~

Meaningful split:

~~~text
Family
  owns READY / ACTIVE / CANCELLING and SEND / STOP meaning

Execution
  owns active custody / exclusion

Sustained turn realization
  owns one active attempt + cancellation token
  remains alive when browser transport disappears

DirectCompanionTurn
  composes existing Conversation / Memory / Context / capability / provider owners

Projection
  reports current turn and terminal/progress observations
  never becomes canonical turn truth
~~~

First code-port round — SOURCEOWNER COMPLETE:

~~~text
1. active-attempt / cancellation / first-local-start custody extracted into
   VexLifeConversationTurnServiceHost;
2. existing Send orchestration remains in VexLifeProdLocalService;
3. Turn State observation, begin/retire active attempt, Stop realization and initial-local-start
   one-way presentation fact delegate to the child host;
4. SourceOwner A003 PASS on exact head/tree;
5. fresh affected Assurance is the current gate;
6. only after Assurance CLEAR does the wider Send/stream realization move.
~~~

Acceptance:

~~~text
same Family State / DisplayState
same Stop lawfulness
same attempt identity
same cancellation token
same execution gate
same first-local-start behavior
same Send/stream result
no new persistent state
no new semantic owner
~~~

## Navigation braid

Keep distinct:

~~~text
VexLifeConversationNavigationFamily
VexLifeConversationNavigationOwner
selection/address source
shared execution exclusion where required
transport adapter
~~~

Navigation is not Turn merely because both carry a Conversation coordinate.

## Retirement braid

Keep distinct:

~~~text
VexLifeConversationRetirementFamily
shared ConversationExecutionGate
VexLifeConversationRetirementExecution
RetirementOwner
Frontier / prepared plan
Quarantine owner
artifact custody
transport adapter
~~~

This relationship earns sustained execution after the initiating HTTP caller disappears.
Transport timeout is not retirement truth.

## Title and Historical Reach

Keep their existing independent meaning:

~~~text
VexLifeConversationTitleFamily -> TitleStore
VexLifeConversationHistoricalReachFamily -> HistoricalReachStore
~~~

Neither earns a new Service merely because it has an endpoint.

Hardening pressure for Reach:

~~~text
mutation during admitted Send must not make source eligibility timing-dependent
~~~

Freeze the applicable policy at Send admission or share the rightful execution boundary if that
relationship is earned by source evidence.

## Conversation read side

Existing target pattern:

~~~text
VexLifeConversationServiceProjection
= read-only composition
!= semantic owner
~~~

Conversation window/read/resource projection should remain separate from active Turn custody.

## Inference braid

Preserve:

~~~text
VexLifeModelsFamily
  human model choice/configuration law

local Heretic runtime/provider
  local outside/runtime truth

Partner inference
  independently-owned provider/account/model participation

serving admission/current-state composition
  joins independently-owned current truths
  != model-selection owner
~~~

Localhost transport is not Partner. Another process is not automatically Partner.

## Context / continuity braid

Keep independent owners:

~~~text
Context Profile Family
Memory owners + Memory Family
Working Continuity owners
Foundational Field
DirectPromptContext
Prompt Preparation
Capability Frame/currentness
~~~

Prompt assembly is allowed to braid these truths for one provider request without becoming their owner.

## Perception / input braid

Keep distinct:

~~~text
Vision Family -> selected-scope realization
VoiceInput Family -> microphone/dictation meaning
Local ASR Models Family -> speech-model/provider relationship
Local ASR platform provider realization
~~~

Do not manufacture one generic media Family.

## Local Sources / Workspace authority braid

Keep:

~~~text
Local Source read grant
!= workspace effect/write grant
!= bounded process-check grant
!= bounded project-run grant
~~~

Existing Families remain distinct even when they share one source coordinate.

## Private braid

Preserve:

~~~text
VexLifePrivateModeFamily
VexLifePrivateConversation
~~~

Private transcript custody is intentionally service-local and ephemeral. That is a real sustained
lifetime, but it must never become canonical Conversation storage.

## Diagnostics / release / language

Preserve existing owners:

~~~text
VexLogger / diagnostics bounded chronology
VexLifeReleaseInboxFamily
VexLifeLanguageFamily + PersonSettingsStore
~~~

Settings projection may join read-side facts without becoming their semantic owner.

## Attachment braid

Preserve:

~~~text
AttachmentDraft Family
AttachmentDraftRuntime
LocalArtifactStore
canonical Conversation request-resource binding
~~~

Draft is ephemeral. Durable attachment identity is earned only at canonical request binding.

## Parent overlap law

The settled PR715 bidirectional residency correction and PR719 current-Conversation Delete restoration
are now carried in parent PR719 head `90cd754a...`. PR736 has been ordinary-forward currentized onto
that exact parent.

Current PR736 changed paths remain service-hardening-only and do not include the parent VexWeb
residency/Delete source.

If a later parent/currentization begins touching the same service regions:

~~~text
stop dependent edit
-> currentize
-> reconcile once
-> re-prove only materially invalidated evidence
-> continue
~~~

Do not maintain parallel implementations.

## Current structural progress

~~~text
Round 1 PASS + Assurance CLEAR
  Conversation Turn active custody

Round 2 PASS + Assurance CLEAR
  streaming session lifetime
  terminal Send projection
  stream progress/outcome projection

Round 3 PASS + Assurance CLEAR
  ConversationServiceHost parent construction/lifetime
  ConversationNavigationServiceProjection
  VexLifeProdHttpBoundary

Round 4 authored / SourceOwner pending
  VexLifeConversationServiceRoutes
    GET Navigation
    POST Navigation Control
    POST Title Control
    POST Retirement Control
    POST Historical Reach Control
~~~

Round-4 adapter law:

~~~text
HTTP request
-> stable service contract decode
-> existing Family Control / Store / Execution realization
-> re-observe existing Product truth
-> stable service contract response

adapter != semantic owner
adapter != durable lifecycle owner
adapter != browser truth
~~~

The Product service remains top-level process/route composition. The Conversation route adapter now
owns only the local transport-to-relationship wiring for its bounded neighborhood.

## Parallel parent evolution / overlap map

The service-hardening branch may move independently of the stacked Conversation UX branch only when the exact relationship and source overlap is understood.

Current durable split:

~~~text
Conversation UX parent
  owns VexWeb long-thread residency / pointer-start interaction
  owns Archives directory/menu/date presentation
  owns current-Conversation Delete browser orchestration
  owns its localization / token / generated Screen Lens consequences

Service hardening child
  owns source locality of the Product service body
  owns transport-to-existing-relationship adapters
  owns sustained service-local execution/lifetime composition
  does not rewrite the parent UX semantics merely to make a child proof green
~~~

Current parent coordinate carried into PR736:

~~~text
PR719 c20c5a37803020ae8fc708b03ad46952aec9d0c1
tree 67d5ad0dca27b819095333c29fedc11aa771bd34
PR736 currentization merge b4588303aacb24e8385da17c7d5f332d283b231c
~~~

The final parent delta into that coordinate is four VexWeb/proof paths and is source-disjoint from the service-hardening membrane.

When a future parent move touches `VexLifeProdLocalService.kt` or another child path, path overlap alone is not a winner-selection rule. Read the exact hunks and preserve both rightful meanings. A parent Conversation read/window/readiness change may coexist with a child extraction of Vision, ASR, Workspace, Private or another unrelated service braid.

### Round 5 — Vision service braid — AUTHORED / PROOF HELD BY PARENT FLOOR

~~~text
VexLifeVisionServiceRuntime
  exact service-local runtime port
  != Vision semantic State

VexLifeVisionServiceRoutes
  HTTP -> Vision Family/runtime -> projection
  six routes
  no persistent truth
  no runtime close ownership
~~~

The top-level service retains runtime construction and close ordering. All six Vision handlers moved out of the God file while preserving the existing Family resolution, runtime command identity checks, held/error responses and LOOK-not-yet-admitted boundary.

Current locality:

~~~text
VexLifeProdLocalService.kt 7929 lines
handle methods             50
Vision handlers in God     0
Vision route delegates     6
~~~

Round-5 source is allowed to exist while the parent Product floor is red for parent-owned localization/token/Lens currentness. Do not claim SourceOwner PASS or semantic clearance for Round 5 until the parent floor is repaired/current and the exact combined candidate is proved.

## Later port rounds

After Round-4 SourceOwner + fresh Assurance:

~~~text
continue remaining relationship-local service adapters
-> Context/Profile
-> Local ASR / perception
-> Local Sources / Workspace authorities
-> diagnostics/settings/release/private/foundational/memory
as each exact relationship earns a move

then:
  projection reconciliation + keyed snackbar notices
  adversarial/lived proof
~~~

Do not choose rounds by line count. Choose them by complete relationships with independently provable
behavior.



### Round 6 — Local ASR service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeLocalAsrServiceHost
  exact service-lifetime composition
  no semantic State

VexLifeLocalAsrServiceRoutes
  GET/POST Local ASR selection/projection
  POST model control
  POST spoken language
  POST Composer output
  POST provider prepare
  POST WAV transcription
~~~

Preserved owner split:

~~~text
VoiceInput Family
!= LocalAsrModelsFamily
!= LocalAsrSelectionStore
!= LocalAsrSpokenLanguageStore
!= LocalAsrComposerOutputStore
!= LocalAsrProvider / Runtime
!= Composer presentation
~~~

The Product service now delegates all six Local ASR routes and retains only child construction +
close ordering for the ASR realization.


### Round 7 — Local Sources + distinct Workspace grants — AUTHORED / PROOF NEXT

~~~text
VexLifeLocalSourcesServiceRoutes
  readable Local Source grant + folder-selection realization

VexLifeWorkspaceEffectsServiceRoutes
  separate workspace write/effect grant

VexLifeWorkspaceChecksServiceRoutes
  separate bounded process/check grant

VexLifeWorkspaceRunsServiceRoutes
  separate bounded project-run grant
~~~

Permanent:

~~~text
LOCAL SOURCE READ GRANT
!= WORKSPACE EFFECT GRANT
!= WORKSPACE CHECK GRANT
!= WORKSPACE RUN GRANT

shared sourceRef
!= shared authority
~~~

The existing LocalSourceStore plus three Workspace grant stores remain the truth owners. The same
mutation/currentness lock is shared only to preserve exact source-generation binding while grants
change; it is not a generic Workspace manager.


### Round 8 — Private service braid — AUTHORED / PROOF NEXT

~~~text
VexLifePrivateModeFamily
  kept/private semantic law

VexLifePrivateConversation
  one service-local in-memory transcript
  + ended interval/agreed-note realization

VexLifePrivateServiceRoutes
  six HTTP routes
  + fresh PrivateProjection
  + one private provider-call composition
~~~

Permanent:

~~~text
PRIVATE TRANSCRIPT != CANONICAL CONVERSATION
PRIVATE INTERVAL != PRIVATE TRANSCRIPT
AGREED NOTE != FULL PRIVATE MEMORY
~~~

The same `VexLifePrivateConversation` instance remains constructed by the sustained Product host
because ordinary Send, Attachment Draft and ordinary prompt context lawfully observe its current or
ended-gap truth. Extraction does not hide those cross-braid relationships behind a new manager.


### Round 9 — Attachment Draft service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeAttachmentDraftFamily
  pre-Send semantic draft meaning

VexLifeAttachmentDraftRuntime
  ephemeral staged-item / progress / cancellation / Send-lease custody

VexLifeAttachmentDraftServiceRoutes
  GET draft projection
  POST stage bytes
  POST cancel/remove Control

VexLifeLocalArtifactStore
  artifact byte/projection custody

canonical Conversation Send
  leases READY draft items
  -> forms exact request-resource binding
~~~

Permanent:

~~~text
STAGED != SENT
SENT != READ
READY DRAFT ITEM != REQUEST RESOURCE BINDING
REMOVE FROM DRAFT != DELETE ORIGINAL ARTIFACT
~~~

Draft mutability remains a Product-host cross-braid observation because it depends on Conversation
Turn readiness, current Send lease and Private mode. Visual-input qualification also remains owned by
its existing currentness source and is injected read-only into staging.


### Round 10 — Context Profile service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeContextProfileFamily
  which configuration constructs the next accepted Vex turn

VexLifeContextProfileStore
  immutable saved revisions + active selection

VexLifeContextProfileServiceRoutes
  GET profiles projection
  POST profile Control
  POST reveal profile directory
  GET portable export
~~~

Permanent:

~~~text
CONTEXT PROFILE != CONTEXT CONTENT
CONTEXT PROFILE != PROMPT ASSEMBLY
CONTEXT PROFILE != MEMORY
CONTEXT PROFILE != WORKING CONTINUITY
CONTEXT PROFILE != FOUNDATION
~~~

The same `contextProfiles` store instance remains in the Product host because prompt preparation,
Vex Labs and Send are consumers of the active profile. Product Foundation identity remains a fresh
outside observation injected into the route adapter.


### Round 11 — Language / Person Settings service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeLanguageFamily
  reply-language + screen-language semantic law

VexLifePersonSettingsStore
  durable Home value

VexLifeLanguageServiceRoutes
  GET Settings projection
  POST one Language Control
~~~

Permanent:

~~~text
REPLY LANGUAGE != SCREEN LANGUAGE
LANGUAGE CHOICE != LOCALIZATION CATALOG
LANGUAGE SETTINGS != LOCAL ASR SPOKEN-LANGUAGE SETTING
~~~

The same `personSettings` Store remains in the Product host because Local ASR, Private/ordinary
prompt context and keyed-string presentation consume it. String-scope rendering remains outside the
Language adapter; catalog completeness is used only to admit screen-language choices.



### Round 12 — Release Alerts service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeReleaseAlertsServiceRoutes
  GET Release Alerts projection
  POST View / Dismiss Control
~~~

Preserved relationship split:

~~~text
VexLifePublishedReleaseObservation / Availability
= outside published-release truth + installed/current applicability

VexLifeReleaseInboxFamily
= acknowledgement meaning for already-applicable release communication

VexLifeReleaseAcknowledgementStore
= durable local acknowledgement

VexLifeReleaseUpdates
= service-lifetime observation/re-observation + Family/Store composition

VexLifeReleaseAlertsServiceRoutes
= HTTP -> existing projection/control -> stable service response

release-alert strings
= separate presentation/catalog consumer
~~~

The Product service still constructs the same release runtime and keeps the same injected
projection/control seam used by tests. No release provider, acknowledgement, installation,
localization, or lifecycle owner moved.

Current locality:

~~~text
historical 9423 lines / 61 handle methods
after R11  5488 lines / 21 handle methods
after R12  5434 lines / 20 handle methods
~~~



### Round 13 — Diagnostics service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeDiagnosticsServiceRoutes
  GET Diagnostics projection
  POST Diagnostics Control
  GET bounded debug export
  POST Browser / Presentation chronology fact
~~~

Preserved relationship split:

~~~text
VexLifeDiagnosticsFamily
= lawful Start Enhanced / Stop Enhanced / Clear History meaning

VexLifeDiagnostics
= debug chronology/material + enhanced capture + bounded export + observer lifetime

VexLogger
= chronology sink/fact vocabulary

VexLifeDiagnosticsServiceRoutes
= HTTP admission/projection + bounded Browser/Presentation fact ingress

Conversation / Memory / runtime / setup truth
= separate owners; not writable through the chronology route
~~~

The Product host still constructs, starts and closes the same `VexLifeDiagnostics` instance. The
adapter does not own its scheduler or lifetime. Debug export remains bounded and still excludes
Conversation text, prompt text and model reasoning by the existing Diagnostics implementation/tests.

Current locality:

~~~text
historical 9423 lines / 61 handle methods
after R12  5434 lines / 20 handle methods
after R13  5401 lines / 17 handle methods
~~~



### Round 14 — String Presentation service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeStringsServiceRoutes
  GET Workspace strings
  GET Release Alerts strings
~~~

Preserved relationship split:

~~~text
VexLifeLanguageFamily
= reply-language + screen-language movement law

VexLifePersonSettingsStore
= durable Home language choices

VexLifeStrings
= shipped catalog + completeness + selected-language rule

VexLifeStringsServiceRoutes
= fixed-scope HTTP projection only
~~~

Permanent:

~~~text
LANGUAGE CHOICE != STRING CATALOG
CATALOG COMPLETENESS != SAVED LANGUAGE
STRING PROJECTION != LANGUAGE CONTROL
WORKSPACE STRINGS != RELEASE-ALERT SEMANTICS
~~~

The adapter exposes only the two existing Product string routes. It does not accept arbitrary scope
input, does not write Person Settings and does not move Language Controls.

Current locality:

~~~text
historical 9423 lines / 61 handle methods
after R13  5401 lines / 17 handle methods
after R14  5373 lines / 16 handle methods
~~~



### Round 15 — Foundational Field read-side service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeFoundationalFieldServiceRoutes
  GET current Foundational Field projection
~~~

Preserved relationship split:

~~~text
VexLifeFoundationalField
= shipped body/revision validation
= current Reading
= prompt-budget Projection
= Evidence truth
= effectAuthorityGranted=false

VexLifeFoundationalFieldServiceRoutes
= read-only HTTP projection

Context Profile identity / prompt preparation / completed-turn receipt
= separate consumers and evidence surfaces
~~~

Permanent:

~~~text
CURRENT FIELD OBSERVATION != COMPLETED TURN SUPPLY
FIELD EVIDENCE != EFFECT AUTHORITY
HTTP PROJECTION != FOUNDATION OWNER
HTTP READ != PROMPT EXECUTION
~~~

The Product host continues to read VexLifeFoundationalField directly for Context Profile foundation
identity and prompt preparation. The adapter is not inserted between those consumers and the owner.

Current locality:

~~~text
historical 9423 lines / 61 handle methods
after R14  5372 lines / 16 handle methods
after R15  5281 lines / 15 handle methods
~~~


Round-15 A024 proof correction:

~~~text
VexLifeFoundationalFieldServiceProjection
= shared service-wire mapping for Foundational Field Evidence

current Foundation GET
-> owner read/project -> shared wire mapping

historical Conversation Context receipt
-> already-recorded Evidence -> shared wire mapping
~~~

The mapper is shared because both surfaces use the same stable service contract. It does not read
Foundation source or turn history and therefore is neither the Foundation owner nor the HTTP owner.

### Round 16 — Memory read-side service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeCurrentMemoryReader
  canonical current Memory / Score / Daily source observation

VexLifeCurrentMemoryHotPath
  one volatile already-validated generation
  bounded owner-currentness reuse
  canonical rebuild fallback

VexLifeMemoryFamily
  human-facing Current / NotFormed / Behind / Unreadable meaning

VexLifeMemoryServiceRoutes
  GET current Memory projection
~~~

The extraction deliberately retains the existing host-supplied `memoryReader`. Production therefore
continues through the already-earned Memory-Depth hot path for the canonical thread; cache loss and
owner drift still fall back to canonical readers. Existing non-default thread reads remain canonical
direct reads in this round.

Permanent:

~~~text
MEMORY READ PROJECTION != MEMORY
HOT PATH != MEMORY
CACHE HIT != SOURCE AUTHORSHIP
MEMORY GET != MEMORY DREAM
MEMORY GET != PROMPT MEMORY SELECTION
~~~

No Memory Dream, Score append, semantic-acceptance writer, prompt Memory selection, Conversation,
runtime/cache policy or durable owner moves into the route adapter.


### Round 17 — Memory Dream service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeMemoryDreamProductExecution
  current selected-thread frontier observation
  exact request -> VexLifeDailyMemoryDream.commit

VexLifeMemoryDreamServiceRoutes
  GET current Dream frontier
  POST exact preflight / commit-or-replay / postcondition reconciliation
~~~

Preserved owner split:

~~~text
VexLifeCurrentMemoryReader
  source-frontier observation

VexLifeDailyMemoryDream
  durable deterministic Daily Memory Dream

VexLifeMemoryDreamProductExecution
  Product service realization only

VexLifeMemoryDreamServiceRoutes
  HTTP carriage + effect reconciliation only
~~~

Permanent:

~~~text
MEMORY GET != MEMORY DREAM
DREAM OBSERVATION != DREAM MUTATION
IDEMPOTENT REPLAY != NEW MUTATION
DAILY MEMORY DREAM != GENERATIVE DREAM / TRAINING / RHYTHM / MODEL CHANGE
~~~

The same explicit execution seam remains injectable for deterministic service tests. This extraction
does not change the Memory-Depth hot path or provider KV/prompt-cache policy.


### Round 18 — Partner Connection service braid — AUTHORED / PROOF NEXT

~~~text
VexLifePartnerConnectionServiceRoutes
  availability projection
  Connect / Replace / Remove / Recover / UpdateScope carriage
  bounded credential-secret decode + zeroization
  recovery-required transport projection
~~~

Preserved:

~~~text
Partner settings / credential custody / configured-currentness
= existing Partner owners

VexLifeProdPartnerInference
= existing Partner composition/realization

Models target + serving admission
= separate model/inference relationships

ordinary / streaming Partner Send
= later Send braid
~~~

Permanent:

~~~text
HTTP SECRET != CREDENTIAL OWNER
CONFIGURED PARTNER != SERVING PARTNER
PARTNER CONNECTION CONTROL != MODEL CONTROL
PARTNER CONNECTION CONTROL != PARTNER TURN
~~~

This round moves the remaining connection-specific transport/effect wiring only. It does not move
Partner serving admission, inference execution or the Product's model-source composition.


### Round 19 — Conversation read-side service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeConversationReadServiceRoutes
  current Conversation projection
  bounded completed-turn window
  sent request-resource metadata/content
  durable completed-turn Context

VexLifePromptContextServiceProjection
  shared durable receipt -> service-wire mapping
~~~

Preserved:

~~~text
canonical Conversation / Context / resource custody
= existing durable owners

active Turn / Cancel / Send / streaming
= separate Turn/Send braid

Navigation / Title / Retirement / Historical Reach Controls
= existing Conversation control adapter

prompt formation / Memory selection / provider execution
= separate owners
~~~

Permanent:

~~~text
READ != MUTATE
WINDOW != REACH EFFECT
CONTEXT RECEIPT != CURRENT PROMPT
RESOURCE HISTORY FAILURE != SERVICE CURRENTNESS FAILURE
~~~

This round is intentionally read-only. The stable prompt receipt mapper is shared with terminal Send
response projection rather than duplicated or left hidden in the Product host.


### Round 20 — Conversation Turn / Send service braid — AUTHORED / PROOF NEXT

~~~text
VexLifeConversationTurnServiceRoutes
  Turn projection
  Stop/Cancel carriage
  Send admission
  Local/Partner turn choice
  attachment lease coordination
  streaming session + bounded SSE carriage
  terminal response projection

VexLifeConversationTurnServiceHost
  sustained active-attempt + cancellation custody

VexLifeConversationTurnFamily
  READY / ACTIVE / CANCELLING + SEND / STOP semantic law
~~~

Preserved independently:

~~~text
Conversation / Context durability
Memory / prompt formation
Models target + serving truth
Partner credential/currentness owners
Attachment semantic/storage owners
provider execution
presentation/browser transport
~~~

Permanent:

~~~text
FAMILY != SERVICE ROUTE
CUSTODY != DURABLE TRUTH
SSE != PROVIDER EXECUTION
PARTNER SERVING != MODEL CHOICE
ATTACHMENT LEASE != ATTACHMENT OWNER
~~~

The top-level host now retains only the small Turn-state read required by attachment-draft mutability;
all active Turn HTTP realization is source-local.

<!-- [VXG RealForever][VEXLIFE-PROD][SERVICE-HARDENING][PORT-LEDGER] -->
