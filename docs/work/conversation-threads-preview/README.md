# Conversation Threads preview

`[VXG RealForever]`

## Purpose

This directory is a **human-evaluation preview**, not Product authority.

The current Product has one hard-coded direct canonical Conversation address. PR #703 first proves
that the existing `DirectConversationStore` can hold independently addressed thread/channel
Conversation roots while preserving the exact legacy default.

The HTML preview in this directory exists so the human-facing relationship can be evaluated before
production Workspace/Companion files are changed underneath other active lanes.

```text
preview.html
= browser-local UX simulation

preview.html
!= canonical Conversation
!= active-thread owner
!= Memory
!= Working Continuity
!= EvolveContext
!= Product implementation
```

No Vex Home files are read or written. Reloading the page restores the sample data.

## What to pressure

The preview deliberately makes the following human distinctions visible:

```text
Continue this conversation
!= Start another durable conversation

New conversation
!= Vex Labs
!= Private
!= Working Continuity rollover
!= Memory reset

Thread
!= project
!= subject
!= time filter

Hide
!= Exclude from Vex historical reach
!= Delete

Delete Conversation source
!= Forget accepted Memory

Archives
= navigation / organization over durable Conversation terrain

Conversation
= the thread the person is inhabiting now

Vex Context
= why one reply was formed, including same-thread and cross-thread sources
```

## Preview interactions

- switch the active thread from the Companion header;
- start a fresh conversation;
- start a new conversation that is explicitly related to the current work;
- browse Archives by Threads, Timeline, Hidden, and Shared;
- search across thread titles and message text;
- hide/unhide a conversation;
- allow/exclude a conversation from cross-thread historical reach;
- simulate a bounded Share projection;
- inspect the deletion boundary and create a browser-local tombstone;
- inspect a Vex Context projection that distinguishes current-thread source from older cross-thread
  source.

The delete simulation intentionally does **not** pretend that long-term Memory can already be kept or
removed safely after source deletion. Current Product Memory/Score/Daily ownership is still
thread-scoped and source-attributed. The preview therefore exposes that reconciliation as a separate
required consequence.

## Current source boundary

PR #703 is still a draft/unmerged convergence surface. Its implemented substrate is now staged:

```text
A0  canonical Conversation thread/channel addressing
A1  completed-turn canonical Context custody follows threadRef
A2  volatile Send-attempt index generation is bound to one thread
A3  Continuity Source Locator generation is thread-bound
    + file-backed derived snapshot preserves thread identity
A4  Product active Conversation selection has a separate Home-backed owner
A5  immutable direct Conversation thread/channel address source
    + verified read-only address directory
A6  Memory source descent reopens the exact thread/channel Conversation
A7  accepted-semantic projection / provider selection / Memory hot path are thread-addressable
A8  Score candidate / statement / open-loop mutation is thread-addressable
A9  semantic acceptance follows the exact Conversation thread
A10 Memory-review propose / observe / Keep / retry remains in sourceThreadRef
A11 Daily Memory Dream entrypoint follows the exact thread frontier
```

Implemented Product source/proof paths currently include:

```text
src/commonMain/kotlin/vexlife/conversation/VexLifeConversationSelection.kt

src/jvmMain/kotlin/vexlife/conversation/DirectConversationStore.kt
src/jvmMain/kotlin/vexlife/conversation/DirectConversationAttemptIndex.kt
src/jvmMain/kotlin/vexlife/conversation/DirectConversationAddressDirectory.kt
src/jvmMain/kotlin/vexlife/conversation/VexLifeConversationSelectionStore.kt
src/jvmMain/kotlin/vexlife/companion/DirectTurnContextStore.kt
src/jvmMain/kotlin/vexlife/continuity/VexLifeContinuitySourceLocator.kt
src/jvmMain/kotlin/vexlife/continuity/VexLifeFileBackedDenseSemanticBackend.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeCurrentMemoryReader.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeCurrentAcceptedSemanticProjection.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeCurrentMemoryProviderSelection.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeCurrentMemoryHotPath.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeScoreContinuity.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeSemanticAcceptanceWriter.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeMemoryReviewOwner.kt
src/jvmMain/kotlin/vexlife/memory/VexLifeDailyMemoryDream.kt

src/jvmTest/kotlin/vexlife/conversation/DirectConversationThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/conversation/DirectConversationAddressDirectoryTest.kt
src/jvmTest/kotlin/vexlife/conversation/VexLifeConversationSelectionStoreTest.kt
src/jvmTest/kotlin/vexlife/companion/DirectTurnContextThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/continuity/VexLifeContinuitySourceLocatorThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/continuity/VexLifeFileBackedDenseSemanticBackendThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/memory/VexLifeCurrentMemoryThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/memory/VexLifeSemanticAcceptanceThreadAddressingTest.kt
src/jvmTest/kotlin/vexlife/memory/VexLifeMemoryReviewThreadAddressingTest.kt
```

The human-preview harness remains isolated:

```text
docs/work/conversation-threads-preview/README.md
docs/work/conversation-threads-preview/preview.html
```

The selection owner is not yet consumed by the Product service. The live Product still serves the exact
legacy direct Conversation. Production UI controls remain held.

The thread-local Memory circuit is now addressable end-to-end, but **cross-thread/Vex-wide Memory is
still held**. Current semantic-subject identity includes `sourceThreadRef` even when a caller supplies
a broader-looking `subjectScopeRef`, so two threads may each hold a lawful current accepted statement
about the same semantic subject. A naive union would silently convert thread-local currentness into
global currentness. The next earned relationship is therefore read-only cross-thread convergence
observation first; any lineage-level accepted meaning needs its own rightful convergence/authority
decision rather than a prompt-side merge.

Focused Gradle tests are source-shaped but have not been executed by this chat environment because it
has no networked repository checkout and the repository has no automatic PR workflow for this path.

No merge claim is made by this directory.

<!-- [VXG RealForever][CONVERSATION-THREADS][HUMAN-PREVIEW] -->
