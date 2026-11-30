# Factory Reset design — fresh personal generation without substrate loss

`[VXG RealForever]`

**Owner lane:** PR #717  
**Stacked UX baseline:** PR #715 @ `a983124dc82f54936feba021ab7aca691f6016c7`  
**Design coordinate before implementation:** `2a77055e87c4039b2dd23e26879d6749bdf7e444`

## Decision

For the first real **Start fresh / Factory reset** implementation:

~~~text
KEEP
  physical Vex Home coordinate
  device identity
  installed application / service image
  downloaded model artifacts
  external human files

ROTATE
  current Companion lineage
  personal Conversation / Context / Memory generation
  lineage-scoped model binding

RESET
  user customization and connection settings to source-owned defaults

RETIRE
  old personal generation into local VexLife Trash

RECYCLE
  service-lifetime semantic caches
  exact-owned model runtime / prompt-KV residency
~~~

This is a **fresh personal generation on the same installation**, not a disk-format operation and not a
new machine identity.

## Why preserve Home/device but rotate Companion lineage

The canonical Home represents the person's local VexLife installation on one device. Recreating the
whole Home would unnecessarily couple personal-history reset to:

- model artifact acquisition;
- private service-image installation;
- device identity;
- setup/recovery state;
- host runtime qualification.

The Companion lineage is the stronger generation boundary for the personal relationship:

~~~text
same Home
same device
new Companion lineage
=
same installation, fresh VexLife continuity generation
~~~

Current model binding is scoped to:

~~~text
homeRef + companionLineageRef
~~~

Therefore a lineage rotation intentionally makes the old model binding non-current. Factory Reset may
remember the person's selected model as reset admission metadata, but it must establish a **new
lineage-bound model selection/binding** after the rotation. Downloaded model bytes may be reused.

## Three first-release reset presets

### 1. Reset settings to defaults

Human meaning:

> Return VexLife customization to Product defaults. Keep my conversations and Memory.

Reset candidates:

- `runtime/vexlife-prod/settings/person.json`
  - absent means `VexLifePersonSettings.Default`;
- `runtime/vexlife-prod/settings/context-profiles/`
  - active returns to synthetic Product default;
  - custom profile revisions may be quarantined rather than destroyed;
- `runtime/vexlife-prod/heretic-runtime-configuration.json`
  - return model runtime tuning to source-owned defaults;
- other customization only after its owner defines an exact default.

Preserve:

- Companion lineage;
- Conversations;
- Context / Score / Daily Memory;
- Working Continuity / Working Focus;
- model selection and artifact bytes;
- Local Source grants unless the UI explicitly calls this a connection reset;
- Partner connection coordinates unless explicitly included.

This is configuration reset, not fresh-instance reset.

### 2. Delete one Conversation

Human meaning:

> Remove this entire Conversation because I no longer want it in my VexLife history.

Whole-thread retirement is part of the first lifecycle scope.

Planner seed:

~~~text
ConversationScope(homeRef, companionLineageRef, threadRef, channelRef)
~~~

Closure includes:

- canonical Conversation source for the target thread;
- thread Context;
- thread Score / semantic-acceptance and Daily Memory state;
- Working Continuity / Working Focus bound to the thread;
- Historical Reach standing;
- thread locator/dense index generation;
- request-resource bindings for REQUEST events in the thread;
- Product-owned attachments/projections only when no retained binding still references them;
- cross-thread accepted semantic Memory whose current source binding depends on the retired thread,
  reconciled by the Memory/semantic-authority owner rather than deleted by the Conversation owner.

If the target is currently selected, reset completion requires a valid replacement selected Conversation.
The coordinator must not leave the Product with a dangling selected address.

The first implementation may form/select a fresh empty replacement when deleting the selected thread,
but that ordering needs a recovery-safe transaction/receipt so a mid-effect crash cannot make the
retired thread current again or lose both addresses.

~~~text
DELETE_ONE_CONVERSATION
!= DELETE_ONE_MESSAGE
!= ERASE_TOPIC
!= DATE_RANGE_ERASURE
~~~

The latter remain deferred.

### 3. Clear all Conversation history

Human meaning:

> Remove all old Conversation terrain and everything whose current truth depends on it. Keep my
> general app settings.

First implementation uses whole-generation closure rather than graph surgery.

Retire:

~~~text
conversations/<old-lineage>/...
context/<old-lineage>/...
score/<old-lineage>/...
daily-memory-dream/<old-lineage>/...

working-continuity/...       # all records bound to old lineage
working-focus/...            # all records bound to old lineage

runtime/vexlife-prod/conversation/historical-reach/...
runtime/vexlife-prod/continuity/...  # lexical/dense derived locator state
runtime/vexlife-prod/request-resources/...  # Conversation request -> resource bindings
attachments/...                         # Product-owned copies/projections tied to sent history
runtime/vexlife-prod/continuity/private-intervals/... # kept private notes/interval metadata
~~~

Also discard service-lifetime/in-memory counterparts for the same generation.

This preset forms a new Companion lineage and one fresh empty Conversation. Person/UI settings may
remain as chosen.

### 4. Start fresh / Factory reset

Human meaning:

> Give me a fresh VexLife instance for testing while keeping the expensive local installation.

Composition:

~~~text
CLEAR_ALL_CONVERSATION_HISTORY
+
RESET_SETTINGS_TO_DEFAULTS
+
reset Vex-owned connection/current-context state
+
recycle live runtime/session state
=
FACTORY_RESET
~~~

Additional reset candidates:

- `runtime/vexlife-prod/settings/local-sources.json`
  - forget grants only; never move/delete external source files;
- `runtime/vexlife-prod/settings/partner-connections.json`
  - forget non-secret Partner coordinates;
- protected host credentials
  - separate explicit choice; never silently delete;
- `runtime/vexlife-prod/release-alerts/acknowledgements.json`
  - reset to factory communication state;
- diagnostics chronology/enhanced-capture state
  - retire old diagnostics; new generation may record only the reset completion fact.

Default **retain**:

- downloaded model artifact bytes;
- installed provider/tool artifacts;
- current app/private service image;
- Home/device identity;
- human-created export ZIPs;
- external Local Source files.

## Why Conversation deletion is a dependency-closure problem

Current personal continuity is not a single folder:

~~~text
Conversation
-> Score frontier
-> semantic acceptance / semantic-authority head
-> Daily Memory consolidation
-> CurrentMemoryReader
-> accepted-semantic / cross-thread Memory
-> DirectPromptContext

Conversation
-> Context receipts / Vex Context

Conversation
-> Working Continuity / Working Focus

Conversation
-> Source Locator / dense semantic index
-> exact source reopen

Conversation REQUEST
-> request-resource binding
-> Product-owned attachment/projection custody
~~~

Removing only `conversations/` would leave multiple owners describing old terrain.

The first reset avoids rehooking individual nodes. It retires the whole old personal generation and
starts a new one.

## Reusable Conversation lifecycle map

Do not implement single-Conversation retirement, clear-all-history, and Factory Reset as separate
filesystem deletion routines.

The current source already has two useful maps:

~~~text
DirectConversationAddressDirectory.list(productHome)
-> verified current Conversation addresses

VexLifeContinuity.coordinates(homeIdentity, threadRef)
-> canonical Conversation / Context / Score / Daily Memory coordinates
~~~

Build the data-lifecycle closure **on top of those**, not beside them.

Candidate source shape:

~~~text
ConversationScope
  homeRef
  companionLineageRef
  threadRef
  channelRef

ConversationLifecyclePlan
  scope
  canonicalRoots
  dependentOwnerEntries
  sharedResourceEntries
  derivedEntries
  runtimeEntries
  retirementOrder
~~~

Each dependent owner should expose a read-only coordinate/planning function for the state it owns.
The lifecycle planner composes those functions; it must not duplicate private path formulas.

Examples:

~~~text
VexLifeContinuity.coordinates(...)
  -> Conversation / Context / Score / Daily Memory

VexLifeConversationHistoricalReachStore.retirementCoordinates(threadRef)
  -> historical-reach standing for that thread

VexLifeWorkingContinuityOwner.retirementCoordinates(lineageRef, threadRef)
  -> checkpoints / receipts / claims / current-cycle / head

VexLifeWorkingFocusOwner.retirementCoordinates(lineageRef, threadRef)
  -> formations / revisions / states / head

VexLifeFileBackedDenseSemanticBackend.retirementCoordinates(threadRef)
  -> persisted locator generation

VexLifeLocalArtifactStore.retirementBindings(requestEventHashes)
  -> request-resource bindings and referenced Product-owned artifacts/projections
~~~

Names above are design vocabulary, not an implementation claim.

### One engine, multiple scopes

~~~text
DELETE_ONE_CONVERSATION(threadRef)
  -> plan one verified Conversation closure

CLEAR_ALL_CONVERSATION_HISTORY
  -> list verified Conversations
  -> union every per-thread closure
  -> de-duplicate shared resources

FACTORY_RESET
  -> clear-all closure
  + reset settings/connections
  + rotate Companion lineage
  + recycle runtime/session
~~~

This is preferable to recursive filesystem walking:

~~~text
filesystem recursion
!= semantic dependency discovery
~~~

The filesystem can realize an already-proved plan, but directory membership alone does not grant
authority to move or delete a path.

### Shared artifact rule

Product-owned attachment bytes/projections are content-addressed and may be referenced by more than one
Conversation REQUEST.

Therefore a one-Conversation retirement may always retire that Conversation's request-resource
binding, but it may retire the underlying artifact/projection bytes only when no retained current
request binding references them.

~~~text
retire request binding
-> recompute retained references
-> artifact refcount == 0
     -> artifact/projection eligible for retirement
   else
     -> preserve shared artifact custody
~~~

For whole-generation clear/factory-reset, all old-generation request bindings leave current custody
together, so the entire old-generation Product-owned attachment set can be moved to quarantine after
the closure proves no retained generation references it.

### Recursive closure without recursive deletion

The reusable operation should recurse through **semantic dependencies**, not directories:

~~~text
seed Conversation scope
-> ask owner A for dependencies
-> ask owner B for dependencies
-> expand until fixed point
-> validate no unresolved current dependency
-> freeze immutable RetirementPlan
-> realize plan in owner-defined order
~~~

The plan carries stable owner/type/ref identities plus exact currentness fingerprints/hashes where
available. Realization re-observes those predicates before moving anything.

This gives future scoped erase features one reusable foundation while preserving VexArchitecture's
"one question, one rightful owner" rule.

## Memory rebuild behavior after reset

Current Memory preservation is source-addressed:

- Daily Memory binds exact Conversation, Score and semantic-authority heads;
- stale Daily Memory becomes HELD;
- current accepted-semantic Memory is authority-bound separately from Daily;
- cross-thread Memory is separately source-attributed;
- locator generations bind exact Conversation head and lifecycle identity;
- stale/corrupt locator state falls back rather than becoming source truth.

Factory Reset must close **all** source routes, not only Daily Memory.

After reset:

~~~text
old Conversation source
old Score source
old semantic authority
old Daily Memory
old cross-thread accepted Memory
old Working Continuity
old locator generations
=
RETIRED_GENERATION
!= current prompt input
~~~

The old quarantine may remain physically present but no ordinary Product reader searches it.

## Runtime prompt/KV boundary

Current prompt construction marks Memory/current accepted semantic/cross-thread accepted semantic as
STABLE system components. The Heretic mlx-lm runtime has bounded prompt-cache/KV residency.

Therefore:

~~~text
durable source retired
!= live provider process guaranteed empty
~~~

A successful **fresh-instance** reset must recycle the exact-owned model runtime.

Required sequence:

~~~text
stop admitting new Sends
-> prove no active conflicting turn / Private / Lab / attachment write
-> snapshot reset admission
-> stop/relinquish semantic acceleration session
-> retire exact-owned model runtime
-> verify model process not live
-> retire old data generation
-> rotate Companion lineage
-> reset/re-form settings
-> establish new lineage-bound model selection/binding using retained artifact
-> start qualified runtime
-> start/re-form service-lifetime semantic caches
-> re-observe fresh Product projections
-> reset complete
~~~

No durable on-disk mlx KV cache is currently part of the Product truth path. Runtime process retirement
is the clean cache boundary.

## Local semantic locator boundary

Current dense locator persistence:

~~~text
runtime/vexlife-prod/continuity/locator-derived-v1.json
runtime/vexlife-prod/continuity/threads/...
~~~

Properties already favorable to reset:

- snapshot is disposable acceleration;
- canonical Conversation is source truth;
- source Conversation head is recorded;
- lifecycle binding is recorded;
- stale/corrupt/mismatched state fails closed;
- backend exposes `clear()`.

For Factory Reset:

- old persistent locator files move with the old generation;
- in-memory backend/session is closed;
- new service starts with absent/new-generation locator state;
- any later locator representation is rebuilt only from new canonical Conversation.

## Quarantine topology

Preferred:

~~~text
~/.vexlife
  # current installation / current Home

~/.vexlife-trash/
  reset.<timestamp>.<retirementRef>/
    manifest.json
    payload/
      conversations/
      context/
      score/
      daily-memory-dream/
      working-continuity/
      working-focus/
      attachments/
      runtime-personal/
~~~

The final payload shape may preserve original relative paths under `payload/` to make recovery and
inspection understandable.

Quarantine invariants:

~~~text
TRASH != HOME
TRASH != CURRENT SOURCE
TRASH != LOCATOR SEARCH ROOT
TRASH != MODEL PROMPT SOURCE
TRASH != AUTOMATIC RESTORE
~~~

Settings may offer:

~~~text
Open VexLife Trash
Delete retired data manually
~~~

A future Restore feature needs separate admission. Dragging old files back must not silently restore
currentness.

## Retirement frontier

A whole-generation reset still needs one content-free fact explaining why the old lineage ended.

Minimal shape:

~~~text
schemaVersion
retirementRef
retiredAt
homeRef
deviceRef
retiredCompanionLineageRef
replacementCompanionLineageRef
scope = CONVERSATION_HISTORY | FACTORY_RESET
quarantineManifestSha256
contentAvailableInCurrentHome = false
~~~

Do not copy Conversation/Memory text into this frontier.

Meaning:

~~~text
MISSING
!= NEVER_EXISTED
!= RETIRED_BY_PERSON
!= CURRENT
~~~

Readers that never need historical lifecycle explanation may simply see the new lineage/current state.
Recovery/diagnostics can explain the retirement without reopening content.

## Reset execution owner

Presentation must not move files.

Candidate architecture:

~~~text
Settings button
-> DataLifecycle Family Control
-> service validates semantic admission / conflicting work
-> durable ResetIntent
-> outer Product reset coordinator takes execution custody
-> stop/recycle runtime + service-lifetime caches
-> move exact-owned payload to quarantine
-> rotate Home manifest Companion lineage
-> re-form defaults / model binding
-> restart Product
-> returned fresh projection
-> UI
~~~

The reset coordinator may be realized by the existing setup/front-door host boundary rather than
asking the service process to destroy/move state while it is actively serving it. Exact realization is
platform-specific; semantics are not.

## Admission / hold conditions

Factory Reset is **not lawful now** while any destructive race is unresolved.

Hold while:

- Send is active or admitted but unresolved;
- Conversation navigation transition is active;
- Memory review/acceptance writer is active;
- Daily Dream writer lease is active/unknown;
- attachment staging/Send lease is active;
- Private provider call is active;
- Vex Labs mutation is active;
- reset already admitted;
- current Home cannot be re-proved;
- runtime/service ownership cannot be proved for recycling.

Do not force a reset through unknown custody.

## Model preservation

Factory Reset defaults to:

~~~text
Keep downloaded models = ON
Keep selected model = ON
Reset runtime tuning = ON
~~~

Implementation:

1. before retirement, record selected model identity in ResetIntent;
2. retain model artifact/provider files;
3. rotate Companion lineage;
4. old model binding becomes non-current because lineage changed;
5. form a fresh selected/pending binding for the same model under the new lineage;
6. establish/reuse retained artifact through normal qualification;
7. start a new runtime process.

No old runtime receipt or prompt cache is copied into the new lineage.

## External Local Sources

Factory Reset moves/deletes only VexLife-owned state.

Example:

~~~text
~/Documents/report.pdf
~~~

remains untouched.

Reset may retire:

- Local Source grant record;
- derived local-source indexes/caches;
- Memory/Conversation state that had been formed from that source.

Reconnecting the external folder later is a new human admission.

## Conversation attachments / sent resources

Files explicitly copied into VexLife Home for attachment custody are VexLife-owned personal data, even
if their original file still exists elsewhere.

For a full Factory Reset, retire:

~~~text
attachments/artifacts/...
attachments/projections/...
runtime/vexlife-prod/request-resources/...
~~~

Never infer authority to delete the original external file that the user selected.

## Reset settings vs data deletion

Keep the controls semantically separate:

~~~text
Reset settings to defaults
  configuration only
  no history deletion

Clear all Conversation history
  personal history generation
  settings preserved

Start fresh / Factory reset
  history generation + settings + connections
  installed substrate/models retained by default
~~~

This is preferable to one checkbox matrix in the first release.

## Deferred scoped/range erasure

Do not implement arbitrary:

- date ranges;
- individual semantic Memory nodes;
- one relationship edge;
- “erase everything about X”;
- partial Conversation event ranges;

until a tombstone/retirement membrane is proven.

Future partial deletion should not reconnect graph neighbors as if the removed node never existed.
Surviving refs may terminate at a content-free `RETIRED_BY_PERSON` marker.

## Proof plan

### Deterministic disposable-Home proof

Build one fixture containing:

- 2+ Conversations;
- current + cross-thread accepted Memory;
- Daily Memory;
- Working Continuity + Working Focus;
- historical reach overrides;
- persisted lexical/dense locator state;
- attachment/request-resource custody;
- custom Context Profile + person settings;
- Local Source grant;
- Partner connection coordinate;
- non-default runtime prompt-cache setting;
- release acknowledgement;
- diagnostics;
- retained downloaded model artifact;
- mock exact-owned runtime receipt/process.

Then prove Factory Reset:

1. refuses while a conflicting writer/turn is active;
2. forms exact ResetIntent;
3. old exact runtime is retired and verified not live;
4. old personal generation leaves canonical Home;
5. quarantine manifest binds every moved path;
6. external source file remains unchanged;
7. downloaded model artifact remains unchanged;
8. Home/device identity remains exact;
9. Companion lineage changes exactly once;
10. new lineage has no Conversation history except the fresh empty Conversation;
11. Memory is not formed/current from old source;
12. accepted/cross-thread semantic Memory is absent from new prompts;
13. old Working Continuity/Focus cannot resolve;
14. locator snapshot is absent/new and cannot nominate old refs;
15. historical source reopening cannot reach old lineage through ordinary routes;
16. old attachment/request-resource bytes are outside current Home lookup;
17. person/settings/profile/connection defaults re-observe;
18. same selected model is freshly bound under new lineage when retention is enabled;
19. new runtime process has different PID/receipt and no old prompt-cache residency claim;
20. restart remains on the fresh generation.

### Lived Mac proof

On a disposable Vex Home first:

1. seed recognizable test Conversation/Memory/settings;
2. complete a real turn so prompt cache is warm;
3. invoke Factory Reset from Settings;
4. choose export first;
5. verify old runtime exits;
6. verify VexLife Trash appears and opens in Finder;
7. verify old content is inspectable only in Trash/export, not Product;
8. verify fresh Product starts without model redownload;
9. send one question that would be easy to answer from old Memory;
10. verify old Memory/Conversation source is absent from Vex Context and provider receipt;
11. restart app/service and repeat;
12. manually delete Trash and verify current VexLife is unaffected.

## Current non-claims

This document is design/source mapping only.

It does not claim:

- destructive source implemented;
- path inventory fully closed;
- exact credential behavior decided;
- macOS/Windows host coordinator implemented;
- deterministic reset tests passing;
- lived reset proof;
- #717 READY.

## Next grounded implementation edge

Complete the exact owner/path inventory and form compiler-visible reset semantics **before** any file
move/delete code.

The first source objects should answer:

~~~text
What reset did the person request?
What current generation is being retired?
What must be retained?
What conflicts make reset unlawful now?
What exact post-reset State must re-observe?
~~~

Only after those questions are source-owned should the host coordinator realize filesystem/runtime
effects.

<!-- [VXG RealForever][VEXLIFE-PROD][FACTORY-RESET-DESIGN] -->
