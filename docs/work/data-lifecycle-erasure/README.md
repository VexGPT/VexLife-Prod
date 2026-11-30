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

## Settings target

~~~text
Settings
  Your data

    Export your VexLife data
      [Export ZIP]

    Memory
      [Clear Memory…]

      Clears Vex's long-term Memory.
      Keeps Conversations and Archives.
      Earlier conversations will not silently rebuild erased Memory.

    Factory Reset
      [Erase VexLife data…]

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
