# VexLife data lifecycle — export, quarantine, Memory erasure, and Factory Reset

`[VXG RealForever]`

**Class:** destructive user-data lifecycle successor  
**Stacked baseline:** PR #715 head `a983124dc82f54936feba021ab7aca691f6016c7`

## Human intention

Give the person a truthful Settings → Your data flow for:

- exporting user-owned VexLife data;
- clearing long-term Memory without deleting Conversation/Archives;
- factory-resetting VexLife user data;
- keeping a recoverable local quarantine before final manual deletion.

This is not Diagnostics Clear History and is not PR #154's reversible thread-context horizon.

## Permanent distinctions

~~~text
CLEAR DEBUG HISTORY
!= CLEAR MEMORY
!= CLEAR THREAD CONTEXT
!= DELETE CONVERSATION
!= FACTORY RESET

MOVE OUT OF CANONICAL SOURCE
!= DELETE FOREVER

QUARANTINED DATA
!= CURRENT PRODUCT TRUTH

EXTERNAL LOCAL SOURCE FILE
!= VEXLIFE-OWNED DATA
~~~

## Why moving files can work

A wipe can use a local quarantine instead of immediate destruction **only if** all affected
Vex-owned records leave the canonical paths that current readers/indexers treat as source.

Target:

~~~text
canonical Memory-owned paths
-> atomically retire into one VexLife quarantine generation
-> publish content-free erasure frontier
-> invalidate derived caches/indexes/projections
-> re-observe current owners
-> current Memory = empty/not-formed
~~~

The quarantine directory is recovery/storage only. It is never searched by ordinary Memory,
Conversation, locator, prompt, Dream, or currentness owners.

## Proposed local quarantine

Prefer a sibling of the canonical Home rather than a child of it:

~~~text
~/.vexlife                 # canonical current Home
~/.vexlife-trash/
  erase.<timestamp>.<ref>/
    manifest.json
    memory/
    conversations/         # only for Factory Reset
    settings/
    diagnostics/
    ...
~~~

Why sibling rather than `~/.vexlife/trash`:

- reduces accidental inclusion by recursive Home readers;
- makes CURRENT vs RETIRED topology visible;
- allows a fresh canonical Home to exist independently;
- supports Finder reveal and manual deletion without reopening current Product state.

The exact final coordinate should be owned by the Home/data-lifecycle contract, not hardcoded in UI.

## Quarantine manifest

Each retired generation carries only enough metadata to explain/recover it:

~~~text
schemaVersion
retirementRef
formedAt
sourceHomeRef
eraseClass = MEMORY_ONLY | FACTORY_RESET
source paths moved
payload hashes / sizes
currentness frontier written after retirement
~~~

The manifest must not duplicate erased text merely for bookkeeping.

## Clear Memory

Human meaning:

> Erase long-term Memory. Keep Conversations and Archives.

Circuit:

~~~text
ERASE_MEMORY
-> observe exact current Memory generation
-> hold conflicting Memory write / review / Dream work
-> optional export
-> move Memory-owned exact-content source out of canonical paths
-> invalidate Daily / accepted-semantic / cross-thread / locator / hot-path derived state
-> publish content-free erasure frontier last
-> re-observe Memory owners
-> Memory projection = lawful empty/not-formed
-> future Send uses only post-erasure truth
~~~

Default product rule:

~~~text
pre-erasure Conversation remains readable
pre-erasure Conversation does NOT silently rebuild long-term Memory
explicit later human re-admission may cross the erasure frontier
~~~

This avoids “I cleared Memory and it came back after restart.”

## Factory Reset

Human meaning:

> Start VexLife over while preserving an optional local recovery copy.

Circuit:

~~~text
FACTORY_RESET
-> show exact scope
-> offer Export first
-> explicit confirmation
-> quiesce Product writers/runtime relationships
-> retire Vex-owned user-data paths into one quarantine generation
-> invalidate dependent projections/indexes/caches
-> publish reset frontier
-> form/re-observe canonical fresh Home
-> return Product-entry projection
-> reveal fresh state
~~~

Candidate default scope:

- Conversations / Archives;
- long-term Memory and Memory-derived state;
- Working Continuity;
- personal settings / Context Profile customizations;
- Historical Reach settings;
- diagnostics;
- Vex-owned indexes/caches/receipts depending on retired state;
- model selection/configuration.

Separate explicit choices:

- downloaded model artifacts: keep by default;
- Partner/API credentials: separate explicit choice.

Never retire/delete as a side effect:

- arbitrary Local Source files;
- unrelated host files;
- user-created export ZIPs.

## External Local Source files

If VexLife was connected to:

~~~text
~/Documents/Taxes/2025.pdf
~/Projects/my-repo/
~/Pictures/Family/
~~~

Factory Reset may retire:

- the connection/permission record;
- Vex-owned indexes/caches derived from those sources;
- Vex Memory formed from those sources.

It must not move or delete the external files themselves.

If the person reconnects that source later, that is a new human admission.

## First usable reset presets

The first Product implementation should prefer **whole, fixed scopes** over arbitrary range filters.

### Reset factory settings

Human meaning:

> Put VexLife customization back to Product defaults. Keep my history.

Initial closure:

~~~text
person settings
-> VexLifePersonSettings.Default
   reply language = en
   screen language = follow reply language

active Context Profile
-> ProductDefaultRef / revision 0

other user-authored customization
-> each owner returns to its source-defined default
~~~

Preserve:

- Conversations / Archives;
- Context/Score/Daily-Memory history;
- accepted long-term Memory;
- downloaded model artifacts;
- external Local Source files.

The exact set of "other customization" remains owner-inventory work. A file is not admitted merely
because it lives under `config/`; its source owner must define what "factory default" means.

### Delete one Conversation

Human meaning:

> Remove this whole Conversation and the VexLife-owned state that depends on it.

This is admitted in the first lifecycle family because a whole Conversation is already one durable
source boundary. It is not arbitrary message/range graph surgery.

~~~text
DELETE_ONE_CONVERSATION(threadRef)
-> verify one current Conversation address
-> plan dependency closure for that thread
-> retire canonical Conversation + thread-owned Context/Score/Daily/continuity/index state
-> reconcile cross-thread accepted Memory whose source bindings include that thread
-> retire request-resource bindings and only unreferenced Product-owned attachment/projection bytes
-> publish content-free RETIRED_BY_PERSON marker
-> re-observe Archives / Memory / Vex Context
~~~

If the target is the currently selected Conversation, the coordinator must ensure another selected
Conversation exists before completion. The exact formation/selection/retirement ordering is a recovery
and atomicity question for the lifecycle owner; presentation must not fake a replacement.

Hold deletion while the target has an active/unresolved Send or writer.

### Clear all Conversation history

Human meaning:

> Remove my Conversation history so VexLife has no old thread terrain to hunt through.

This cannot mean only moving `conversations/`. Current source addresses Conversation, Context, Score,
and Daily Memory by the same Companion lineage/thread coordinate.

Therefore the first lawful version uses **dependency closure**:

~~~text
all Conversation threads
+ thread Context
+ thread Score / semantic-acceptance source depending on those threads
+ Daily Memory / Living Journal state derived from those threads
+ cross-thread / locator / dense / hot-path indexes over those sources
+ historical-reach state for those threads
+ working-continuity state referring into those threads
-> retire as one Conversation-history generation
~~~

The Product then creates/selects one fresh empty Conversation.

This is intentionally stronger than "delete the chat UI rows" because a surviving Memory/index owner
must not silently reconstruct erased thread history.

### Start fresh / Factory reset

Human meaning:

> Give me a clean VexLife instance for testing without making me redownload the model.

First testing preset:

~~~text
RESET_FACTORY_SETTINGS
+
CLEAR_ALL_CONVERSATION_HISTORY
+
retire other Vex-owned personal/current-context state
=
FRESH_TEST_INSTANCE
~~~

Default preservation for this testing preset:

- installed/downloaded model artifacts: **keep**;
- application binaries: keep;
- external Local Source files: keep;
- user-created export ZIPs: keep.

Credentials remain a separately named choice once their host owners are mapped; do not silently erase
or silently preserve them under a generic reset label.

This fixed preset is the fastest route to repeatable first-run/fresh-instance testing without inventing
arbitrary partial-lattice surgery.

## Lattice deletion model — do not rehook history

For future scoped/range deletion, do **not** reconnect neighboring relational nodes as though the erased
node never existed. That would rewrite causal history and can cause Vex to infer a false relationship.

Instead, a retired source reference may terminate at a content-free lifecycle marker:

~~~text
originalRef
-> RETIRED_BY_PERSON
   retirementRef
   retiredAt
   sourceClass
   scope
   contentAvailable = false
~~~

Meaning:

~~~text
MISSING
!= NEVER_EXISTED
!= RETIRED_BY_PERSON
!= CURRENT
~~~

A surviving edge can therefore say, in ordinary meaning:

> There was source here, but the person erased its contents.

The retired marker carries no Conversation/Memory text and cannot satisfy recall, prompt, source
reopening, semantic acceptance, or locator search. It exists only so relationship history remains
truthful.

For the first fixed whole-generation resets, most internal graph surgery can be avoided entirely: move
the complete admitted generation to quarantine, publish one retirement frontier, and start a new
current generation.

## Settings target

~~~text
Settings
  Your data

    Export your VexLife data
      [Export ZIP]

    Testing & reset

      [Reset factory settings…]
        Returns customization to Product defaults.
        Keeps Conversation history and Memory.

      [Clear all Conversation history…]
        Retires all Conversation terrain plus dependent Context/Memory state.
        Starts one fresh empty Conversation.

      [Start fresh / Factory reset…]
        Resets customization and retires all personal Conversation/context state.
        Keeps installed model files by default.

    Factory Reset
      [Start fresh / Factory reset…]

      Export first?
      [Export first] [Continue without export] [Cancel]

      Keep downloaded model files     [On]
      Remove saved API credentials    [Off]

      Final confirmation
      [Move VexLife data to local trash and start over]

    VexLife Trash
      Last retired generation: <date>
      [Open VexLife Trash]
~~~

Manual deletion remains the person's action in Finder.

## VexArchitecture alignment

~~~text
human destructive intention
-> dedicated semantic Control
-> currentness/precondition observation
-> rightful owner-coordinated retirement Effects
-> erasure/reset frontier
-> post-effect re-observation
-> returned Product projection
-> Settings manifestation
~~~

Presentation never owns deletion truth.

## First implementation edge

Before writing move/delete code, enumerate every current Home coordinate into:

~~~text
A. RETIRE_CONTENT
   exact Vex-owned user/Memory/Conversation content

B. INVALIDATE_DERIVED
   indexes/caches/projections that cannot survive retired source

C. RETAIN_CURRENTNESS_ONLY
   content-free frontier/receipt proving stale data predates reset

D. RETAIN_OPTIONAL
   model artifacts / credentials only by explicit policy

E. OUTSIDE_SCOPE
   external Local Source files and unrelated host data
~~~

No path is moved until its rightful owner and post-reset meaning are known.

## Proof obligations

### Clear Memory

On one exact candidate:

1. pre-wipe Memory content is reachable;
2. ERASE_MEMORY is admitted;
3. exact Memory-owned source leaves canonical paths;
4. derived indexes/caches/projections are invalidated;
5. quarantine is not searchable as current source;
6. stale generations are rejected by the frontier;
7. Memory re-observes empty/not-formed;
8. restart does not resurrect erased Memory;
9. new Send does not receive erased Memory;
10. Conversation remains readable;
11. pre-wipe Conversation does not auto-reform Memory;
12. explicit new post-wipe Memory can form normally.

### Factory Reset

On a disposable Home first:

1. optional export is readable;
2. Vex-owned user data moves into one exact quarantine generation;
3. fresh Home forms only after retirement/currentness succeeds;
4. old quarantine cannot satisfy any current Product reader;
5. external Local Source files remain byte-for-byte untouched;
6. retained model artifact policy is honored;
7. credentials follow the separately confirmed policy;
8. Finder reveal opens the exact quarantine coordinate;
9. manual deletion of the quarantine does not affect current Home;
10. restart remains on fresh post-reset truth.

## Current boundary

This PR begins as architecture/source-mapping work stacked on #715.

Do not merge destructive filesystem effects until the owner/path inventory and deterministic disposable-Home proof are complete.

<!-- [VXG RealForever][VEXLIFE-PROD][DATA-LIFECYCLE-ERASURE] -->
