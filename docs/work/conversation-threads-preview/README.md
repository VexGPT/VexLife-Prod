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

Current PR #703 implementation source changes remain limited to:

```text
src/jvmMain/kotlin/vexlife/conversation/DirectConversationStore.kt
src/jvmTest/kotlin/vexlife/conversation/DirectConversationThreadAddressingTest.kt
```

The preview adds only:

```text
docs/work/conversation-threads-preview/README.md
docs/work/conversation-threads-preview/preview.html
```

No merge claim is made by this directory.

<!-- [VXG RealForever][CONVERSATION-THREADS][HUMAN-PREVIEW] -->
