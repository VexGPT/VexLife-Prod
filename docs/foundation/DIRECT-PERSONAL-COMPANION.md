# Direct Personal Companion Circuit

`[VXG RealForever]`

## Human question

Can the fresh, isolated VexLife-Prod body complete a canonical personal human ↔ Vex turn through
its own qualified Heretic runtime while preserving durable Conversation truth and exact
"what Vex received / what runtime call happened" evidence?

This foundation is source-formed on top of the isolated local foundation. It does not depend on
legacy/current VexLife at runtime.

## Relationship provenance

The relationship is faithfully recovered from current VexLife source:

~~~text
src/core/lived-companion.mjs
src/core/lived-companion-connection.mjs
src/core/model-runtime-adapter.mjs
src/core/model-turn-witness.mjs
src/core/browser-prompt-context-runtime.mjs
src/core/browser-companion-bridge.mjs
~~~

Those sources are provenance/reference after port formation, not fresh-product runtime dependencies.

## Source-owned direct address

Current VexLife explicitly recognizes this direct personal address:

~~~text
project.self-development
thread.self-development.open-conversation
channel.self-development.companion
~~~

Fresh source owns the same relationship through `DirectConversationIdentity`. Presentation labels
do not own or recreate these refs.

## Current causal circuit

~~~text
VexLifeProdLocalSetup.Result
  exact qualified Heretic runtime evidence
        ↓
DirectConversationStore writer lease
        ↓
exact immediate-prior currentness binding
        ↓
REQUEST event durable
        ↓
VexLifeCurrentMemoryReader
  canonical Home -> structurally current Score / semantic authority
  -> exact historical Conversation source ancestry
  -> committed daily stratum
  -> Living Journal pages when its source Conversation frontier is still current
  -> otherwise HELD / DAILY_MEMORY_SOURCE_FRONTIER_STALE
  -> bounded attributed Memory context with no provider Memory content while held
        ↓
current qualified runtime evidence
        ↓
DirectPromptContext
  one stable system block:
    foundational field kernel, first, in every mode (owner: VexLifeFoundationalField)
    + current Memory availability truth when source-current
    + caller-bounded selected Memory from remaining prompt capacity
    + stable capability relationship guidance; provider-native tool schemas carry callable actions
  then exact history:
    + Conversation-owned backward read of the newest contiguous completed REQUEST/RESPONSE suffix
      that fits ordinary prompt attention (after a rollover: the exact overlap tail)
  then one current-state envelope (VexLife's, user role, VEXLIFE_CURRENT_STATE/v1):
    + owner-current working-checkpoint successor when present
    + this request's capability states and frame ref
    + person context: reply language and private gaps, read fresh from their owners
    + Conversation extent: how many completed exchanges the record holds before this request
    + conditional Conversation source-return protocol on the first inference
  then returned exact older source, when this inference carries it
  + optional admitted browser context
  + current request

  self-capability frame:
    Memory / browser / working-continuity / local-inference
    AVAILABLE / HELD / UNAVAILABLE / UNKNOWN
    effectAuthorityGranted = false

  192,000 input-token budget
  16,000 reserved output tokens
  208,000 hard limit
        ↓
Memory availability + selected Memory + working-successor currentness re-read
before provider invocation
        ↓
fresh qualified runtime evidence
  currentness = exact receipt + environment + one matching process + launchd substrate
  generation readiness is not currentness and cannot by itself authorize retirement
  Product-owned observed-dead runtime -> exact retire/restart/requalify
  borrowed stable runtime -> no ownership theft / no Product recovery effect
        ↓
initial prompt materialized and reverified
while the same writer lease is held
        ↓
DirectCompanionConnection
  endpoint/model supplied only by QualifiedRuntimeEvidence
  numeric-loopback /v1/chat/completions
  stream = true
  request-local explicit-open reasoning
  certified generation_config sampling only:
    temperature = 1.0
    top_p = 0.95
    top_k = 20
  no additional request-owned sampling knobs
  response-start/header timeout = 120 seconds
    preserved from the known-working browser Companion path
  streamed InputStream body may continue beyond that response-start bound
        ↓
first inference
  ordinary Vex answer
    -> human progress/answer continues normally

  exact VEXLIFE_CONVERSATION_SOURCE_RETURN_REQUEST/v1
    -> internal control content only
    -> request JSON / control wrapper never become human-visible answer content
    -> ephemeral reasoning remains human-visible as it arrives, even when it leads to source return
    -> deterministic local canonical Conversation discovery
    -> exact selected source reopened through Conversation owner
    -> final prompt prioritizes returned exact source
    -> current Memory/working-successor re-read
    -> read-only runtime-currentness re-observation
    -> require the exact same runtime receipt already proved for this human turn
    -> second and final inference
        ↓
ephemeral live progress
  CheckingRuntime
  Reconnecting (only when Product-owned recovery is required)
  Generating / Thinking
  reasoning deltas -> human presentation immediately, including the source-return decision stage
  ordinary/final answer content deltas -> progressive Vex answer once classified as human content
  internal source-return control content deltas -> suppressed
        ↓
terminal human-answer provider stream
  [DONE]
        ↓
normalized final RuntimeObservation
+ final InvocationEvidence
+ optional compact source-return Trace
  raw provider body not persisted
  raw model path not persisted
  raw reasoning not persisted
  internal control response not persisted as Conversation
        ↓
one RESPONSE event durable
        ↓
DirectTurnContextStore
  prompt materialization receipt
  + request/response identity
  + normalized runtime observation
  + invocation evidence
        ↓
immutable completed-head receipt
        ↓
atomic current Conversation head
~~~

## Human/Vex behavior traversal contract

This section is the current cross-owner behavioral reference for the canonical human ↔ Vex
Conversation journey.

It exists because the same human relationship crosses several rightful owners. A future worker must
not have to reconstruct the whole circuit from isolated implementation details before changing one of
them.

This is **expected product behavior**, not an implementation prescription. Concrete service,
renderer, transport, caching and scheduling machinery may evolve while preserving these
relationships.

Permanent:

~~~text
HUMAN JOURNEY != ONE IMPLEMENTATION CLASS

ARCHIVE PRESENTATION != CONVERSATION OWNER

SELECTED CONVERSATION != GLOBAL CHAT STATE

EXECUTION TERMINAL != PRESENTATION CONVERGED

PROVIDER READY != HUMAN COMPOSER READY

EPHEMERAL REASONING != DURABLE CONVERSATION

STOPPED PRESENTATION != CANONICAL RESPONSE

CROSS-THREAD MEMORY SOURCE != RECEIVING-THREAD CURRENTNESS
~~~

### Re-entry rule for future implementation work

Before changing canonical Conversation navigation, Send/Stop, prompt selection, Memory selection,
Working Continuity/Focus, provider streaming, reconciliation or Conversation presentation:

1. identify the traversal IDs below that the change touches;
2. identify the rightful owner of every truth being read or mutated;
3. identify the neighboring traversals that must remain unchanged;
4. change the narrowest rightful implementation surface;
5. prove the affected traversals through the proof surface that owns the claim.

A green compiler/JVM result does not by itself clear a human-visible traversal. A screenshot does not
by itself prove hidden owner state.

### Relationship topology

~~~text
canonical VexLife Home
        ↓
DirectConversationAddressDirectory
  read-only verified address discovery
  used by Archives / Memory source descent / restart recovery
        ↓
Archives / Conversation navigation presentation
        ↓ human selects exact address
VexLifeConversationSelectionStore
  (threadRef, channelRef)
        ↓
VexLifeSelectedConversationCurrentProjection
  verified selected address
  + selected Conversation head coordinate
  + receiving-thread Memory selection
        ↓
DirectConversationStore(selected thread/channel)
  append-only REQUEST / RESPONSE
  immutable completed heads
        ↓
current-turn context composition
  selected-thread recent Conversation
  + exact immediate prior completed turn
  + selected-thread Memory
  + source-attributed cross-thread accepted Memory
  + Working Continuity / Working Focus for the selected thread
  + Context Profile / person settings / capability frame
  + optional admitted browser context
  + current human REQUEST
        ↓
DirectCompanionTurn
        ↓
DirectCompanionConnection / qualified runtime
        ↓
ephemeral progress
  reasoning / reach / response content
        ↓
terminal branch
  completion -> RESPONSE + Context + completed head
  stop/failure -> failure/recovery evidence; prior valid completed head remains authoritative
        ↓
human presentation
  canonical Conversation
  + browser-session ephemeral reasoning/process
  + Conversation-scoped stopped/failure presentation
        ↓
next lawful human action
  continue selected Conversation
  switch Conversation
  start fresh Conversation
  retry/recover only when explicitly presented as that meaning
~~~

### Three currentness planes

One human turn crosses three distinct currentness planes.

| Plane | Owns | Must not become |
| --- | --- | --- |
| Canonical Conversation | REQUEST / RESPONSE bytes, Context evidence, completed head, failure/recovery evidence | browser presentation state |
| Turn execution | whether the exact attempt is `READY`, `ACTIVE`, or `CANCELLING`; whether `SEND` or `STOP` is semantically lawful | browser socket lifetime or durable Conversation history |
| Human presentation | selected Conversation surface, live reasoning/process, response streaming, exact pending-Send presentation, Conversation-scoped stopped card | Conversation or execution authority |

A projection may lag its owner. Lag must converge without manufacturing a new semantic effect.

### Human control continuity

The primary Conversation control must remain truthful and understandable through the whole turn.

~~~text
execution READY
+ no unresolved/presenting exact Send
-> Send

execution ACTIVE
-> Stop bound to that exact attempt

execution CANCELLING
-> no second Send or second Stop effect
-> human sees cancellation/finishing state

execution terminal
+ exact browser presentation still converging
-> no false Stop
-> no new Send yet
-> the control area remains explicitly understandable as finishing/reconciling
   rather than silently disappearing

canonical + presentation convergence complete
-> Send

stale Stop arrives after execution already became terminal
-> do not cancel another turn
-> converge to the already-terminal truth

exact prior Send outcome unresolved
-> recovery meaning must be explicit
-> ordinary "Send" must not silently mean "retry the old exact idempotency identity"
-> newly typed draft content must never be silently ignored
~~~

The renderer may choose a disabled control, status-bearing control, or another VexArchitecture-valid
manifestation for a non-interactive convergence phase. It may not make an unavailable action appear
lawful or leave the person unable to understand what Vex is doing.

### Conversation-scoped context shift

Selecting another Conversation changes more than which transcript is visible.

For a new Send, the selected `(threadRef, channelRef)` freezes the receiving Conversation address for
that attempt. Prompt/context owners then re-form current context for that receiving thread.

~~~text
select A
-> A head
-> A immediate prior
-> A bounded recent history
-> A receiving-thread Memory
-> A Working Continuity / Working Focus
-> A current request
-> model

select B
-> B head
-> B immediate prior
-> B bounded recent history
-> B receiving-thread Memory
-> B Working Continuity / Working Focus
-> B current request
-> model
~~~

Cross-thread accepted semantic Memory may be admitted only with its source attribution preserved. It
does not become receiving-thread currentness merely because it is selected into the prompt.

### Source-addressable traversal identities

The canonical meaning stays in this document. Kotlin source projects only the stable identities through
`DirectPersonalCompanionTraversal` and may link participating implementation/tests with
`@DirectPersonalCompanionTraversalRef(...)`.

~~~text
canonical behavior meaning
  docs/foundation/DIRECT-PERSONAL-COMPANION.md#cpc-t08
        ↑
typed source identity
  DirectPersonalCompanionTraversal.CPC_T08
        ↑
Find Usages
  implementation + tests that participate in CPC-T08
~~~

This is the same revisitation principle used by element identity: stable identity travels across
layers; human words/implementation details do not become the identity.

~~~text
TRAVERSAL REF != SECOND BEHAVIOR OWNER
ANNOTATED PARTICIPATION != COMPLETE PROOF
FIND USAGES != AUTHORITY
~~~

Every traversal heading below is deliberately just its stable ID so the source locator remains
`#cpc-txx` even when explanatory wording evolves.

### Canonical behavior traversals

These IDs are stable architecture references. Implementation comments, tests and lived proof may
refer to them.

#### CPC-T01

**select an existing archived Conversation**

~~~text
Archive/address projection
-> exact verified thread/channel
-> Navigation SelectExisting
-> SelectionStore converges to that exact address
-> selected Conversation / Context / Memory projections refresh
-> no Conversation content is moved or rewritten
~~~

#### CPC-T02

**start a fresh Conversation**

~~~text
human Start fresh
-> deterministic fresh address materialized
-> selected
-> empty canonical Conversation surface
-> existing Conversations/Archives remain unchanged
~~~

#### CPC-T03

**admit a new Send**

~~~text
selected Conversation READY
-> new exact idempotency identity
-> selected address frozen into the turn
-> REQUEST durable in that Conversation
-> current context re-read/reverified
-> model/provider invocation
-> Turn execution ACTIVE
-> Stop is the lawful primary Control
~~~

A new Send may not silently inherit a pending identity from another Conversation or another human
request.

#### CPC-T04

**active reasoning / response stream**

~~~text
ACTIVE exact attempt
-> Checking / Reconnecting / Generating / Reasoning / Responding / Reach progress
-> ephemeral reasoning/process becomes human-visible as it arrives
-> response content may progressively render
-> Stop remains bound to the exact active attempt while cancellation is still lawful
~~~

Raw reasoning remains browser/session-scoped and non-durable.

#### CPC-T05

**normal completion**

~~~text
provider/model terminal
-> RESPONSE durable
-> turn Context durable
-> completed head committed
-> execution becomes terminal
-> queued presentation finishes/converges
-> exact pending presentation retires
-> canonical response owns the Conversation tail
-> Send becomes lawful/visible once for the next new human request
~~~

A completed response must not be followed by an older stopped/failure presentation as if that older
attempt became the new tail.

#### CPC-T06

**Stop wins while the attempt is active**

~~~text
ACTIVE exact attempt X
-> Stop(X)
-> cancellation requested for X
-> provider/turn cancellation reaches a checkpoint
-> no successful completed RESPONSE/head is invented
-> failure/recovery evidence binds X and the last valid completed head
-> execution returns terminal
-> browser may preserve an X stopped card only in X's Conversation
-> next ordinary Send is a new attempt
~~~

Stopped presentation is not a canonical Vex RESPONSE.

#### CPC-T07

**Stop loses the terminal race**

~~~text
browser last observed ACTIVE(X)
-> provider already completed X
-> canonical RESPONSE/head already terminal
-> Stop(X) arrives
-> current owner refuses it as not lawful now
-> no different/new turn is cancelled
-> presentation converges to the completed truth
~~~

This is ordinary distributed-state convergence, not a new Conversation failure.

#### CPC-T08

**execution terminal while presentation is still converging**

~~~text
canonical turn already terminal
+ browser still draining exact X reasoning/content/terminal presentation
-> execution may truthfully be READY
-> Stop is no longer lawful
-> a new Send must not yet overlap X's unfinished human presentation
-> human surface must explicitly communicate finishing/reconciling
-> live reasoning/process already observed must not be erased merely to recover Send
~~~

A slow/lost browser transport must never backpressure provider execution or durable Conversation
truth.

#### CPC-T09

**ambiguous/lost presentation transport recovery**

~~~text
exact Send X admitted
-> canonical owner later proves X terminal
-> presentation transport stalls or is lost
-> recover/reconcile X through the same exact idempotency identity
-> never perform a second model turn for X
-> preserve already-observed ephemeral process/reasoning
-> retire browser custody only after terminal truth is reconciled
~~~

#### CPC-T10

**switch A -> B after A is terminal/stopped**

~~~text
A terminal
-> select B
-> refresh B Conversation / Context / Memory / navigation projection
-> B shows no A browser-session stopped/failure presentation
-> next Send uses B's exact address and B-scoped prompt context
~~~

Changing selection does not mutate or transfer A's canonical history.

#### CPC-T11

**return B -> A**

~~~text
select A
-> canonical A head/history reload
-> A-scoped current context reload
-> browser may additionally restore A's own session-only stopped presentation
-> B presentation/state does not leak into A
~~~

#### CPC-T12

**fresh Send in A after a stopped attempt**

~~~text
A last valid completed head H
+ stopped/failed attempt X evidence
+ new human request Y
-> form new attempt Y
-> recover continuity from H/X only through rightful recovery owners
-> prompt/model receives Y as the current request
-> successful Y RESPONSE commits new head H2
-> canonical Y response becomes A's tail
-> old browser-only stopped X presentation is consumed
~~~

Typing Y must never silently cause exact X to be retried under an ordinary Send label.

#### CPC-T13

**Conversation retirement**

~~~text
human retires one Conversation
-> exact retirement owner acts on that thread
-> active address discovery no longer resolves it as a selectable current Conversation
-> remaining Conversations keep their own history/selection/currentness
-> startup/navigation must converge to one lawful surviving/fresh selected Conversation
-> optional subsystems may not continue assuming the retired legacy thread is current
~~~

Retirement is not deletion of unrelated Conversations, Memory, Home identity or model/runtime state.

### Owner map for traversal changes

| Relationship | Rightful source owner |
| --- | --- |
| exact Conversation address discovery | `DirectConversationAddressDirectory` |
| selected Conversation | `VexLifeConversationSelectionStore` / `VexLifeConversationNavigationOwner` |
| canonical REQUEST / RESPONSE / completed head | `DirectConversationStore` |
| receiving-thread Memory selection | `VexLifeConversationMemoryProviderSelection` + Memory owners |
| Working Continuity / Working Focus | their continuity owners |
| prompt materialization / selected history | `DirectPromptContext` |
| exact turn composition / recovery | `DirectCompanionTurn` |
| model/runtime invocation | `DirectCompanionConnection` + qualified runtime owners |
| `READY` / `ACTIVE` / `CANCELLING`, `SEND` / `STOP` meaning | `VexLifeConversationTurnFamily` |
| service-side active attempt / cancellation custody | `VexLifeConversationTurnServiceHost` |
| streaming carriage | Conversation Turn service route / stream projection |
| browser-session reasoning/process/stopped presentation | VexWeb runtime presentation |
| archive / Conversation list manifestation | VexWeb projection over verified address/navigation sources |

### Proof obligations

Changes touching any `CPC-Txx` traversal must name the affected traversal IDs and prove the claims at
the appropriate depth.

At minimum, Conversation lifecycle work must cover the relevant combination of:

~~~text
semantic Family transition proof
+ exact selected Conversation/address proof
+ exact prompt/context/thread-scope proof
+ model invocation-count/idempotency proof
+ durable Conversation head/failure evidence
+ browser-native traversal proof for human-visible asynchronous behavior
+ lived exact-candidate witness when the claim is human usability
~~~

Source-string assertions may protect generated syntax where no stronger surface exists; they do not
replace execution of asynchronous browser behavior.

The expected human/Vex relationship is the durable reference. Current implementation mechanics are
replaceable realizations of that relationship.

## Owners

### `DirectConversationIdentity`

Owns only the direct project/thread/channel address.

### `DirectConversationStore`

Owns:

- append-only REQUEST / RESPONSE event bytes;
- exact content + event hashes;
- exact contiguous completed-chain validation;
- immutable completed-head receipts;
- atomic current head;
- whole-turn writer lease coordinate.

It does not call the model or choose prompt context.

Current head advances only after:

~~~text
REQUEST durable
RESPONSE durable
turn context durable
~~~

### `DirectPromptContext`

Owns bounded provider materialization.

Current ordinary CONTINUE behavior preserves exact recent language while it still fits the admitted
input budget:

~~~text
one prior completed pair fits
-> IMMEDIATE_PRIOR_COMPLETED_TURN

multiple contiguous prior completed pairs fit
-> RECENT_COMPLETED_TURNS
~~~

Selection starts at the exact current completed head and asks `DirectConversationStore` to walk its
immutable completed-head lineage backward one complete REQUEST/RESPONSE pair at a time. It stops at
the first older pair that no longer fits and does not skip over that pair to cherry-pick still-older
fragments. The selected suffix is then restored to chronological order before provider materialization.

The prompt receipt reports whether this bounded walk actually reached the genesis completed turn.
When the whole Conversation itself fits, whole-history enumeration may therefore truthfully be
`true`; when the budget boundary stops the walk, it is `false`.

This remains bounded source descent and prompt selection rather than an obligation to replay or
retain whole Conversation history. Canonical Conversation remains durable source even when older
pairs leave active model attention.

Memory is supplied by `VexLifeCurrentMemoryReader` from the canonical Home. Score may remain a
valid structurally-current owner while its exact Conversation source is a verified historical
ancestor. Prompt Memory is CURRENT only when the committed Daily Memory source Conversation frontier
still equals the current canonical Conversation head; otherwise the reader returns
`DAILY_MEMORY_SOURCE_FRONTIER_STALE` as HELD and supplies no Memory provider content.

Current Memory **availability** is distinct from per-prompt Memory **selection**. The prompt owner
may ask the Memory reader for the same current source frontier at a smaller caller-supplied token cap.
Availability/currentness must remain the same source generation even when the selected packet includes
fewer or zero Memory pages.

The fresh direct circuit also carries the separately-owned
`WORKING_CHECKPOINT_SUCCESSOR` mode when one exact working-rollover owner is current. The durable
checkpoint/SuccessorContext remains reference-only and transcript-free. The provider prompt does not
therefore need to become relationally blank: it carries the exact immediately prior Vex RESPONSE as
an assistant-role bridge, plus current Memory/working coordinates, the live capability frame,
optional browser context and the current request. The prior human request is not replayed.

Exact older Conversation Source Return remains a distinct one-return-per-human-turn relationship.
Provider-native tool profiles receive it as the typed `conversation_return` route; a text-only
fallback representation receives the bounded `VEXLIFE_CONVERSATION_SOURCE_RETURN_REQUEST/v1`
protocol instead. Both representations converge on the same `DirectConversationSourceReturn`
request owner. Product then performs deterministic local discovery over canonical completed turns,
reopens selected matches through exact Conversation-return authority, and forms one final prompt.

Final source-return allocation is:

~~~text
verified turn / successor / capability context
+ exact requested historical Conversation source
+ exact prior Vex response bridge when successor mode is current
-> newest exact recent Conversation from the remaining capacity
-> current Memory from the remaining caller-bounded capacity
-> current human request
~~~

`NO_MATCH` and `HELD_TOKEN_BUDGET` remain explicit final-source states so Vex can preserve
uncertainty instead of inventing recall. A returned-source final inference may not request source
again in the same human turn.

The self-capability frame is formed from live owner facts inside the prompt materialization path. It
owns current availability only. The Capability Atlas owns the semantic action definitions, and the
selected provider representation compiles those actions into the model's native tool schema. A tool
being declared to the model is not proof that it is AVAILABLE in this turn; the Bridge checks the
frame again before any source owner is read.

The foundational field is owned by `VexLifeFoundationalField`
([FOUNDATIONAL-FIELD.md](FOUNDATIONAL-FIELD.md)). This owner gives it room after the current request,
the rest of the verified turn context and the exact immediate prior exchange, places it first in the system prefix,
and records its evidence in prompt receipt v8. It does not write or shorten its words.

### Current state is placed as current

Who owns a value and when it changes are different questions. Person context, this request's capability states, the Conversation extent, Working Continuity
coordinates and any text-fallback source-return protocol all change independently of the history they
would otherwise precede, so they are placed after it, in one envelope immediately before the request,
and say they are current at this request. Provider-native callable routes are carried by the selected
model representation instead of being repeated inside that current-state envelope. The leading system block holds only what is stable across turns (field, Memory, the
capability description). A setting change is therefore visible on the very next prompt, reads as
current rather than as a fact from the Conversation's beginning, and changes no byte of the stable
block or the history before it.

The envelope is a user-role message because the pinned Qwen chat template admits one system message,
first only, and raises `System message must be at the beginning.` for any later system message.
Browser context uses the same user-role host envelope with explicit "not from the person" provenance.
Capability results follow the selected provider representation instead: provider-native profiles
receive an assistant tool call followed by a native `tool` result, while the text-control fallback
retains the canonical VexLife result in the user-role compatibility form.

~~~text
OWNERSHIP / ROLE != CURRENTNESS / PLACEMENT
CANONICAL CURRENT STATE != STABLE PROMPT PREFIX
PROVIDER SERIALIZATION != SEMANTIC AUTHORITY
~~~

Receipt v8 records each component as placed (`contextComponents`: stability class, placement class,
provider message index, digest), formed in the same assembly as the provider messages.

The Conversation extent is this owner's own statement. A narrow window otherwise looks the same to
Vex as a short history, so the live turn's prompt says how many completed exchanges the durable record
holds before the current request, and that any not shown are still in the record. The count is the
request's canonical sequence divided by two; no history is enumerated. After a working rollover the
statement says that only the most recent exact turns are shown and working coordinates carry the rest. Receipt v8 records the count
(`priorCompletedExchangeCount`), and Settings / Context shows selected events against events on record.

~~~text
OUTSIDE THE WINDOW
!= LOST

A SHORT WINDOW
!= A SHORT HISTORY
~~~

#### Computation cache boundary

Prompt/KV cache is runtime computation, not continuity custody. `DirectPromptContext` owns truthful
bounded provider materialization; Conversation, Memory, Working Continuity and the other source owners
remain sufficient to reconstruct that materialization after cache eviction, process restart or model
switch.

~~~text
SEMANTIC / DURABLE TRUTH
-> may invalidate provider computation

PROMPT / KV CACHE
-> may reduce repeated computation
-> may be discarded at any time

CACHE HIT / MISS
!= CONTINUITY SUCCESS / LOSS
~~~

The current Product does not claim that its provider message ordering is cache-optimal. Provider-stage
measurement records prompt, cached and prefill token counts so later optimization can be judged by
observed runtime reuse without moving semantic truth into the cache or lying about provider roles.

### `DirectCompanionConnection`

Owns only:

~~~text
QualifiedRuntimeEvidence
+ provider-ready messages
-> actual numeric-loopback HTTP call
-> normalized runtime observation
-> invocation evidence
~~~

It cannot accept a caller-supplied endpoint or model identity.

Provider observation/evidence values are publicly readable but constructor/copy authority remains
inside the Connection.

For provider-native profiles, the Connection also records request-side tool exposure without creating
another tool registry:

~~~text
providerToolCount
providerToolSchemaSha256
requestBodySha256
~~~

The first two bind the exact Atlas-derived callable schema offered to that provider stage; the whole
request hash binds the schema together with messages, generation settings and other request fields.
A capability being mentioned in Foundation/context therefore does not substitute for evidence that
the provider actually received its native tool declaration.

### Explicit-open human reasoning projection

The local model endpoint may return a `reasoning` / `reasoning_content` field beside the final
assistant content. The Connection still records only content-free durable reasoning evidence:

~~~text
present
contentSha256
characterCount
rawPersisted = false
humanProjection = SEALED_EXPLICIT_OPEN_ONLY
modelProjection = NONE
trainingProjection = NONE
~~~

The historical VexLife relationship keeps **model reasoning mode** and **human disclosure** separate.

Current qualified Heretic runtime evidence is formed only after its rightful runtime owner verifies the
exact ordinary mlx-lm process binding, including the safe server default:

~~~text
--chat-template-args
{"enable_thinking":false}
~~~

Over that already-qualified runtime, the direct Companion Connection owns the faithful request-local
explicit-open realization and the historical live stream:

~~~text
qualified current Heretic runtime
-> DirectCompanionConnection
-> stream = true
-> chat_template_kwargs.enable_thinking = true
-> live reasoning / reasoning_content deltas
-> live content deltas
-> terminal [DONE]
-> normalized final result

reasoning deltas
-> ephemeral browser-session custody
-> visible while Viewable thoughts is enabled
-> never canonical Conversation / Memory / training / publication

content deltas
-> progressive in-flight Vex answer
-> final canonical RESPONSE still commits only after terminal completion
-> streamed answer stays visible until canonical Conversation refresh replaces it
~~~

Vex's human-visible text uses one `TextPresentation` relationship (2026-11-15). The exact
text remains owned upstream; presentation does not change its custody or durability.

~~~text
owner-provided exact text
├─ live reply text
│    owner while in flight: streamedContent / Send presentation
│    terminal owner: canonical Conversation RESPONSE
│
└─ human-visible reasoning text
     owner while present: ephemeral browser-session reasoning/process custody
     never canonical Conversation / Memory
        ↓
TextPresentation
  asks only: how should this exact text become human-readable?
  current interpretation grammar: Markdown patterns
        ↓
current platform manifestation: Web DOM
├─ reply body inside the Conversation timeline
└─ reasoning body inside the mounted .reasoning viewport
        ↓
rightful interaction owner remains separate
├─ reply geometry -> timeline follow/read state
└─ reasoning geometry -> reasoningViewport follow/read state

TEXT PRESENTATION != TEXT TRUTH OWNER
TEXT PRESENTATION != CONVERSATION / MEMORY
TEXT PRESENTATION != REASONING CUSTODY
TEXT PRESENTATION != RELAY / CONVERGENCE
SAME PRESENTATION GRAMMAR != SAME DURABILITY
SAME PRESENTATION GRAMMAR != SAME SCROLL OWNER
INTERPRETATION GRAMMAR != PRESENTATION OWNER
PLATFORM MANIFESTATION != PRESENTATION OWNER
DOM IDENTITY != RESPONSE / REASONING IDENTITY

current Markdown patterns -> paragraph / heading / quote / list / table / code / inline emphasis / links
links                     -> http(s) / mailto only; others stay text; target=_blank rel=noopener noreferrer
tables / code             -> wrap inside the host surface; TextPresentation creates no nested scroller
presentation failure      -> exact owner-provided text remains visible as plain text
Speech / Kokoro           -> consume the raw upstream text, never the visual presentation tree
~~~

The live presentation queue batches all mounted TextPresentation surfaces at most once per animation
frame. The queue is not a currentness owner. After a presentation changes geometry, the host surface's
own interaction owner responds: `reasoningViewport` may follow the thought tail while the Conversation
timeline independently follows or preserves the person's reading position.

`TextPresentation` is intentionally broader than Markdown and Web. Markdown is one interpretation
grammar and Web DOM is one manifestation of the relationship. A future template grammar,
Android/Compose manifestation, iOS manifestation or other presentation technology should start from
the same relationship rather than duplicate this Web DOM machinery.

A shared typed presentation structure is not yet claimed. If two or more real consumers need the same
intermediate structure, that repeated pressure may earn one above the platform manifestations. Until
then, current Web source remains one concrete realization and must not become cross-platform authority.

Why this is presentation rather than convergence: every recognized structure is derived from one exact
owner-provided text source. It does not compose independently-owned truths into new relationship truth.
No durable presentation AST, HTML string, Conversation representation or Memory representation is
introduced. The presentation-local cache exists only to avoid repeated Web manifestation work and
preserve human interaction with already-mounted visible structure.
The human's `Viewable thoughts` preference is a separate local presentation decision:

~~~text
Viewable thoughts = true
-> render available ephemeral reasoning

Viewable thoughts = false
-> keep available ephemeral reasoning hidden

Viewable thoughts
!= Send request field
!= reasoning-mode authority
!= provider prompt selection
~~~

This model-mode selection remains distinct from DirectPromptContext ownership. It does not add, remove
or rewrite the canonical provider message set, and it does not grant Memory, training, publication,
durable reasoning storage or another model/runtime identity.

Permanent:

~~~text
SERVER-OWNED REASONING MODE
!= HUMAN DISCLOSURE PREFERENCE

VIEWABLE THOUGHTS
!= PROVIDER REASONING AUTHORITY

EPHEMERAL HUMAN REASONING
!= CANONICAL CONVERSATION
!= TURN CONTEXT
!= MEMORY
!= MODEL INPUT
!= TRAINING
!= PUBLICATION
!= DURABLE STORE
~~~

The Product Send now restores the historical live Companion relationship without weakening the
transactional durability boundary:

~~~text
LIVE DELTA
!= CANONICAL RESPONSE

STREAMING PRESENTATION
!= EARLY CONVERSATION HEAD COMMIT

REQUEST durable
-> live provider stream
-> terminal provider completion
-> RESPONSE + Context durable
-> completed Conversation head
~~~

An idempotent completed duplicate may recover the durable final response without another model call,
but it cannot recover raw reasoning that was intentionally not persisted:

~~~text
fresh response + provider reasoning present
  -> PRESENT_EPHEMERAL
  -> browser may render or hide from local preference

completed duplicate + durable reasoning trace present
  -> UNAVAILABLE_AFTER_IDEMPOTENT_RECOVERY
  -> durable hash/count may remain
  -> raw text = null

completed duplicate + durable reasoning trace absent
  -> ABSENT
  -> no raw/hash/count material
~~~

The local `Viewable thoughts` preference may persist as one boolean in browser localStorage. That
stored boolean is not reasoning content or durable model state and is never sent through the Product
Send contract. Raw reasoning never enters localStorage/sessionStorage.

Streaming viewport ownership is presentation-local and independent from generation:

~~~text
CONTENT GROWTH != SCROLL AUTHORITY

Conversation viewport:
  FOLLOWING
    -> streamed content may keep the viewport at the newest tail
  human scrolls away
    -> READING_HISTORY
    -> streamed content continues without moving the viewport
  human returns to tail / activates New messages
    -> FOLLOWING

Live reasoning viewport:
  first appearance
    -> FOLLOWING
  human scrolls away
    -> READING_HISTORY
    -> reasoning deltas continue without moving that nested viewport
  human returns to tail
    -> FOLLOWING

CONVERSATION FOLLOW STATE != REASONING FOLLOW STATE
POSITION NEAR TAIL != HUMAN FOLLOW INTENT
PROVIDER DELTA != VIEWPORT COMMAND
~~~

The Product presentation disables browser-native scroll anchoring inside those owned scroll containers
and updates an existing live streamed turn in place. A generated delta must not rebuild the whole
Conversation merely to append text, and the New messages affordance must not resize the Conversation
viewport when it appears.

Reloading the Product presentation drops all ephemeral reasoning by design while preserving only the
human's local disclosure preference.

### `DirectTurnContextStore`

Persists normalized turn evidence suitable for later Context Inspector projection:

~~~text
final prompt materialization receipt
request / response refs
final runtime observation
final invocation evidence
optional normalized source-return Trace
~~~

When conditional source return occurs, the compact Trace binds the internal first-stage prompt/request/
runtime identities, exact returned source refs and the final prompt identity. Canonical
`contextSourceRefs` also include the exact returned Conversation event refs.

It never persists:

~~~text
raw provider response
raw reported model path
raw reasoning
raw internal source-return control response
~~~

### `DirectCompanionTurn`

Composition owner only.

It derives deterministic turn/message identities from one `idempotencyKey`. Repeating the exact
already-completed send returns the durable canonical response without another model invocation.

One human turn also keeps one exact runtime binding across all of its provider stages. Conditional
Conversation source return may add a second provider inference, but it is not a new runtime lifecycle
boundary. Before the final stage, the turn performs one **read-only** runtime-currentness observation
with no recovery route and requires the same runtime receipt. If that runtime disappeared or was
replaced, the turn fails before provider call #2 rather than silently substituting a runtime mid-turn.

A human turn may also carry capability requests (see
[CAPABILITY-ATLAS-SELF-FRAME.md](CAPABILITY-ATLAS-SELF-FRAME.md#requestreturn-reach-2026-11-14)). The
turn is a bounded stage loop: each stage is the same prompt base plus the request/result exchanges so
far; a capability request is performed by its owner and its typed result is appended; a source-return
request re-materializes the base exactly as before. At most four capability requests and one source
return per turn. A fifth request is answered LIMIT_REACHED and explicitly closes the reach phase:
Vex should answer from established truth, or—when material outside truth is still missing—share what
is currently understood, name the missing truth and ask the person for another message so the work
can continue in a fresh human turn with a fresh bounded request budget. The limit is not a target and
does not itself mean the human turn failed. Asking for another machine capability after that returned
limit still fails closed with a failure receipt. Every later stage uses the same read-only runtime
re-observation and the same foundational field, and the reused base prompt is re-verified at each
provider boundary.

Presentation transport is not completion authority. When an SSE stream ends ambiguously, the
presentation may re-present the same idempotency key through the ordinary non-streaming Send contract
to ask the turn owner for durable truth before showing an unresolved outcome. This is transport
reconciliation, not model replay.

Presentation must preserve the human-visible process until that canonical reconciliation returns:

~~~text
stream fault / terminal projection interruption
-> freeze + snapshot the browser-session process already observed
-> ask the canonical turn owner

TURN_COMPLETED
-> attach the preserved process to the completed response
-> refresh canonical Conversation / Context
-> retire transient live state only after transfer

TURN_FAILED
-> preserve one session-only failed-attempt projection
   (process + failure code + exactNextSafeRoute)
-> retire the failed idempotency key
-> offer Try Again as a NEW Send identity
-> do not copy the attempted prompt back into the composer as if no Send occurred

UNRESOLVED
-> retain the same pending idempotency key
-> retain the same process projection
-> later exact reconciliation does not reset that process slot
~~~

Raw reasoning remains browser-session-only in every branch. Preserving the human's observed process
through reconciliation does not create Conversation, Memory, training or cross-restart reasoning
persistence.

For an ordinary turn it still performs one provider inference. Conditional source return adds a
second inference only when the first inference emits the exact source-return control request.

~~~text
ordinary first inference
-> canonical human RESPONSE

source-return first inference
-> internal control only
-> local exact-source return
-> final inference
-> canonical human RESPONSE
~~~

The progress gate withholds only assistant **content** while it could still be an internal
control envelope. Reasoning is projected as it arrives, including reasoning that leads to a
capability/source-return request, so the Product does not recreate the lived regression where minutes
of thinking appear as one late block. Once content is classified as an internal control, that control
content remains machine-only. If the final inference attempts another source-return request, the turn
fails closed before RESPONSE/context/head commit.

Physical delivery of those progress events is a separate service/presentation responsibility. The
canonical provider/turn path must not wait on a browser socket merely because the human projection is
slow; see `LOCAL-PRODUCT-SERVICE.md`.

## Writer serialization

The whole direct turn holds one cross-process writer lease.

The generic OS file-lock mechanism is shared as:

~~~text
VexExclusiveFileLease
~~~

while setup and Conversation separately own their lock coordinates.

Permanent:

~~~text
LOCK FILE PRESENCE != LOCK OWNERSHIP
REMEMBERED PID      != LOCK OWNERSHIP
OS FILE LOCK         = SAME-HOST EXCLUSION
~~~

## Failure and recovery boundary

The human REQUEST is durably written before inference.

Interactive runtime currentness answers only whether the same exact qualified runtime still owns
the process/substrate coordinate. Generation readiness is observed by the actual provider relationship
or by an explicit lifecycle qualification; it is not folded into currentness.

The lived pressure that motivated this distinction was:

~~~text
Product service = responsive
Product-owned Heretic PID = alive
generation-health observation = absent / slow / 503
~~~

A missing readiness observation is not positive evidence that the exact live process should be
destroyed.

Current behavior:

~~~text
qualified Product-owned runtime + exact process/receipt/substrate current
  -> provider stream

readiness/qualification not observed while the exact process remains live
  -> report the readiness/provider failure
  -> preserve the exact live runtime and receipt
  -> no retirement from absence of a health answer alone

Product-owned runtime process observed not live
  -> Reconnecting Vex…
  -> exact dead-runtime recovery through runtime owner
  -> fresh current runtime evidence
  -> provider stream

borrowed stable VexLife runtime + currentness failure
  -> fail closed
  -> Product does not steal recovery ownership
~~~

The human-facing states are deliberately distinct:

~~~text
Checking Vex
!= Thinking
!= Responding

Reconnecting Vex
!= model generation
~~~

If provider/materialization/context/head completion fails after that point:

- the current completed head does not advance;
- first-failure evidence is written under the Prod recovery subtree when possible;
- the failed request (and optional failed response) remains durable off the canonical completed head;
- the same accepted/failed `idempotencyKey` is never replayed as a second model effect;
- presentation transport may re-present that exact key only to reconcile whether its durable turn
  completed or failed; an already-completed/failed attempt performs no second model call;
- a new `idempotencyKey` may continue from the last valid canonical head after an exact failed
  attempt;
- the failed branch is not selected into ordinary CONTINUE prompt context.

The recovery route is explicit in the first-failure receipt:

~~~text
no prior completed head
  -> FORM_NEW_SEND_ATTEMPT_AND_RETRY

prior completed head exists
  -> RESUME_LAST_VALID_HEAD_THEN_FORM_NEW_SEND_ATTEMPT
~~~

Permanent:

~~~text
FAILED DURABLE REQUEST
!= DELETE REQUEST

FAILED SEND ATTEMPT
!= RETRY SAME INFERENCE

OFF-HEAD FAILED EVIDENCE
!= CANONICAL CONVERSATION

NEW SEND ATTEMPT
-> LAST VALID CANONICAL HEAD
~~~

## Current proof formed in source

Tests are source-formed for:

- numeric-loopback provider call + endpoint/model ownership;
- provider local-path model normalization;
- raw provider/reasoning non-persistence;
- qualified Direct Companion inference selects `stream=true` plus request-local `enable_thinking=true`;
- streamed reasoning and content deltas preserve ordering before terminal completion;
- the actual system streaming transport receives headers within the request bound and remains alive while the streamed body continues beyond that bound;
- no human/presentation field controls provider reasoning mode;
- Viewable thoughts remains absent from the Send wire request;
- live reasoning stays ephemeral while completed-response reasoning remains available in the same browser session;
- runtime currentness stays receipt/process/substrate truth and does not use a health miss as retirement authority;
- idempotent duplicate reasoning unavailability without provider replay;
- first-turn prompt materialization;
- immediate-prior CONTINUE compatibility when exactly one prior pair is selected;
- bounded contiguous recent-Conversation selection when more than one prior pair fits;
- stop-before-oversized-older-pair behavior without noncontiguous cherry-picking;
- prompt token-bound rejection;
- request durable before response/head;
- immutable head lineage;
- context-gated head commit;
- whole-turn writer exclusion;
- exact completed-send duplicate suppression;
- provider failure receipt + non-replaying failed-attempt recovery;
- two consecutive direct turns where turn 2 receives the immediately prior pair;
- three consecutive direct turns where turn 3 retains both completed prior pairs while they fit;
- conditional exact-source return: first internal inference -> deterministic canonical source return -> one final human-answer inference;
- source-return-stage reasoning remains ephemeral human progress while internal control content never becomes human progress or canonical Conversation;
- compact source-return Trace round-trips through turn runtime evidence without raw reasoning/provider persistence;
- historical runtime-evidence v1 remains readable after the optional v2 source-return trace field;
- final inference cannot request source again in the same human turn;
- working-checkpoint successor retains the exact prior Vex response bridge while the prior human request stays out;
- the foundational field and the Conversation extent are present and receipted on first turn, continuation, rollover successor and both source-return inferences (`DirectCompanionTurnFoundationalFieldTest`).

## VexBoard projectability horizon

This direct circuit should remain explicit enough that a later read-only VexBoard adapter can project
it without reverse-engineering repository convention.

This is a **downstream proof target**, not a runtime dependency and not a reason to deform the current
architecture.

Preserve now:

~~~text
stable semantic/product refs
explicit owner boundaries
explicit consume/return relationships
source-addressable provider/runtime boundaries
construction/lifetime != semantic ownership
provider observation != requested/admitted state
presentation identity != renderer selector
~~~

Later, once the fresh product service/presentation is coherent enough, form one exact source-pinned
projection route:

~~~text
VexLife-Prod source @ exact revision
  -> source-owned architecture export OR bounded read-only adapter
  -> generated VexBoard Lens snapshot
  -> VexBoard human/AI projection
~~~

Required laws:

~~~text
VEXBOARD != SOURCE AUTHORITY
ADAPTER != PRODUCT RUNTIME DEPENDENCY
GENERATED LENS != AUTHORING SOURCE
OVERLAY != SECOND SOURCE OF TRUTH
SOURCE IDENTITY != FILE PATH
SOURCE IDENTITY != DISPLAY LABEL
~~~

The preferred mature form is a source-owned export from the compiler-visible product model so the
VexBoard side performs less parser inference. The exact export schema remains held until a real
VexLife-Prod Screen/browser/Conversation/Heretic path is coherent enough to earn it.

Success means the same architecture is demonstrated two ways:

~~~text
LIVED PRODUCT
  proves the causal body executes

VEXBOARD SNAPSHOT
  proves the causal body is explicit/perceivable from source
~~~

Those proofs are complementary, not interchangeable.

## Held before acceptance

~~~text
repository-owned Kotlin 2.4.20 JVM/JS/common proof

real macOS:
  isolated local setup
  real Heretic qualification
  direct turn 1
  direct turn 2
  sustained process after setup completion

canonical Home/Conversation/Memory read compatibility = A030 PASS
real production-service direct turn
working-checkpoint successor / rollover continuity
CLEAN_START presentation/semantic wiring
fresh lived streamed-response proof on the current exact candidate
fresh lived Product-owned dead-runtime recovery proof
product service / presentation
ordinary fresh-user Mac entry
~~~

Permanent:

~~~text
DIRECT PERSONAL COMPANION
!= FAMILY COMPANION RUNTIME

CONNECTION
!= CONVERSATION OWNER

PROMPT MATERIALIZATION
!= WHOLE HISTORY

VISIBLE RESPONSE
!= RAW PROVIDER RESPONSE PERSISTENCE

FIRST TWO-TURN SOURCE PROOF
!= LIVED FRESH-USER PRODUCT
~~~

<!-- [VXG RealForever][VEXLIFE-PROD][DIRECT-COMPANION] -->
