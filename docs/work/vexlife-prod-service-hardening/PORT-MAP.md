
# Product-service port ledger

[VXG RealForever]

This ledger maps the current PR719 God-file shape into the relationship body defined by README.md.
It is migration guidance, not a second architecture owner.

Baseline:

~~~text
VexLifeProdLocalService.kt
PR719 ccfff80b2d10f08ef971ba0c423801f7c259688b
9,423 lines
61 handle methods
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

First code-port round:

~~~text
1. extract active-attempt / cancellation / first-local-start custody into one service-lifetime
   Conversation Turn host;
2. keep existing Send orchestration in VexLifeProdLocalService temporarily;
3. delegate Turn State observation, begin/retire active attempt, Stop realization and initial-local-start
   one-way presentation fact to the child host;
4. run broad proof;
5. only after that seam survives, move wider Send/stream realization.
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

Current PR715 human-acceptance correction touches VexWeb residency/probe source, not the Product-service
host. Current-Conversation Delete restoration is expected in VexWeb orchestration over existing
Navigation + Retirement owners.

Therefore service-host decomposition may proceed while provider truth continues to show no same-source
overlap.

If a parent/currentization begins touching the same service regions:

~~~text
stop dependent edit
-> currentize
-> reconcile once
-> continue
~~~

Do not maintain parallel implementations.

## Later port rounds

After Conversation Turn custody is proven:

~~~text
Round 2: wider Send + streaming realization
Round 3: Retirement sustained host
Round 4: remaining semantic realization adapters by relationship depth
Round 5: shared HTTP membrane
Round 6: projection reconciliation + keyed snackbar notices
Round 7: adversarial/lived proof
~~~

Do not choose rounds by line count. Choose them by complete relationships with independently provable
behavior.

<!-- [VXG RealForever][VEXLIFE-PROD][SERVICE-HARDENING][PORT-LEDGER] -->
