# VexLife convo UX refinement

`[VXG RealForever]`

**Class:** Product UX refinement front door  
**Scope:** Human legibility / interaction projection over the already-landed Conversation Threads body  
**Baseline:** `main@158ab70baf9fb93ce9d63e54170a5fba26dff61c`  
**Baseline tree:** `a70eef2ef125945829a0b0dc4213184c0c329df2`  
**Origin:** Conversation Threads PR #703

## Why this effort exists

Conversation Threads crossed a product threshold: VexLife now has multiple durable human-chosen
Conversations, selected-thread Send custody, thread-qualified Memory/currentness, Archives navigation,
historical Conversation reach, cross-thread exact source reopening, and Vex Context provenance.

The underlying relationship is substantially stronger than the first visible controls.

The refinement problem is therefore:

```text
do not redesign Conversation Threads
do not create a second thread/history owner

make the already-correct relationships
obvious, navigable, legible, and trustworthy to a person
```

This work exists so a future UI worker can improve the human surface without first rediscovering the
entire #703 trajectory and without accidentally collapsing edge-case protections that are easy to miss
when looking only at HTML/CSS.

## Terminal baseline — do not re-prove by assumption

Conversation Threads source lifecycle is terminally landed.

```text
PR #703 merge commit
158ab70baf9fb93ce9d63e54170a5fba26dff61c

landed / SourceOwner-proved tree
a70eef2ef125945829a0b0dc4213184c0c329df2

SourceOwner A002
PASS

Independent Assurance
CLEAR_ON_EXACT_HEAD

lived Product A004
PASS

LifecycleCurrentness L001
PASS

OwnerMergeDuty M002
PASS

ordinary expected-head merge
PASS

PostMergeVerification
outer 1e00bc6cefb0222eea86ea498455b47b0070f9d00ce28a5d7168adf8a6a0c0ef
inner 5f5cd2c44ba303f01d255cd7c5b4d424906226a46ac02aef225795cdd73674c3
PASS
```

A UI refinement should start from current `main`, not revive the old #703 authoring branch.

Open PR #706 touches the same VexWeb presentation files but is a proof-only historical branch that is
diverged far behind current `main`. Its existence is context, not current ownership of this UX
refinement.

## Human mental model to preserve

```text
Conversation
= the durable thread the person is inhabiting now

Archives
= navigation / organization over preserved Conversation terrain

Vex Context
= causal explanation of what shaped one reply

Memory
= separately accepted, source-attributed continuity meaning
```

Permanent non-collapse:

```text
CONVERSATION != MEMORY
CONVERSATION != PROJECT
CONVERSATION != TIME BUCKET
CONVERSATION != PROMPT ROLLOVER
ARCHIVES != SECOND CONVERSATION OWNER
VEX_CONTEXT != SECOND SOURCE OWNER

EXCLUDE HISTORICAL REACH
!= DELETE CONVERSATION
!= HIDE FROM ARCHIVES
!= FORGET ACCEPTED MEMORY
!= DISABLE CURRENT CONVERSATION

PARTNER SERVING
!= AUTOMATIC PRIVATE CROSS-THREAD CONVERSATION ACCESS
!= AUTOMATIC CROSS-THREAD MEMORY ACCESS
```

## Read these owners before moving their projection

A future UI worker does **not** need to redesign these owners, but should read enough to understand
what the UI is presenting.

### Semantic / source owners — read, do not casually move

- `src/commonMain/kotlin/vexlife/conversation/VexLifeConversationNavigationFamily.kt`
  - owns SELECT EXISTING and START NEW FRESH meaning;
  - START NEW FRESH is a new durable empty Conversation address;
  - it does not imply Memory reset, Private, Lab, rollover, or historical-reach denial.
- `src/commonMain/kotlin/vexlife/conversation/VexLifeConversationHistoricalReachFamily.kt`
  - owns ALLOW / EXCLUDE historical Conversation reach only.
- `src/jvmMain/kotlin/vexlife/conversation/VexLifeConversationNavigationOwner.kt`
  - realizes navigation against canonical Conversation/address custody.
- `src/jvmMain/kotlin/vexlife/conversation/VexLifeConversationHistoricalReachStore.kt`
  - persists historical-reach standing separately from Conversation source.
- `src/jvmMain/kotlin/vexlife/conversation/DirectConversationStore.kt`
  - canonical per-thread Conversation source.
- `src/jvmMain/kotlin/vexlife/companion/DirectCompanionTurn.kt`
  - freezes the selected Conversation at Send admission.
- `src/jvmMain/kotlin/vexlife/companion/DirectPromptContext.kt`
  - keeps current-thread Memory, cross-thread accepted semantic continuity, and exact historical
    Conversation as separate prompt components.
- `src/jvmMain/kotlin/vexlife/continuity/VexLifeFederatedContinuitySourceLocator.kt`
  - preserves per-thread miss / partial / fallback / frontier distinctions.
- `src/jvmMain/kotlin/vexlife/continuity/VexLifeFederatedConversationSourceProjection.kt`
  - reopens exact canonical historical source after nomination.

### Projection / realization surfaces — expected refinement area

- `src/commonMain/kotlin/vexlife/service/VexLifeProdServiceContract.kt`
- `src/jvmMain/kotlin/vexlife/service/VexLifeProdLocalService.kt`
- `src/commonMain/kotlin/vexlife/web/VexLifeWebP1.kt`
- `src/commonMain/kotlin/vexlife/web/VexLifeWebP1ExperienceMarkup.kt`
- `src/commonMain/kotlin/vexlife/web/VexLifeWebP1ExperienceStyle.kt`
- `src/commonMain/kotlin/vexlife/web/VexLifeWebP1RuntimeArtifacts.kt`
- `localization/strings/source/workspace.json`
- Blueprint/Lens/generated consequences only when a stable element identity actually changes.

Renderer / service projection may make truth easier to understand. They do not become a second owner
of Conversation identity, Memory acceptance, historical-reach law, or Send custody.

## Current lived UI relationship

### Companion header

The current live product exposes:

```text
engagement mode
  Conversation / Private / Lab

when Conversation is active:
  Conversation selector
  + Conversation
  service / model status
  Settings
```

Current strengths:

- controls are present in the normal Conversation surface;
- selector and New are disabled while a conflicting transition is active;
- responsive layout keeps the selector usable as the Companion region narrows;
- at narrow widths the New label collapses to the plus glyph instead of forcing overflow.

Current UX debt:

- Conversation identity is primarily `Conversation · <formed timestamp>`;
- Archives also exposes raw `threadRef` in the primary row;
- New reuses the generic Conversation string instead of a dedicated “New conversation” label;
- at narrow widths the icon remains but its human naming is weak;
- the first visible surface does not explain what “fresh” preserves.

### Conversation switch transition

Current behavior is intentionally authoritative rather than optimistic:

```text
person selects B
-> conversationNavigationInFlight = true
-> selector/New become disabled + aria-busy
-> POST conversation-navigation Control
-> Product owner verifies + changes selection
-> Product starts prompt preparation for selected source
-> browser receives authoritative navigation projection
-> refresh in parallel:
     selected Conversation
     Vex Context
     Memory
     active Conversation turn
-> rerender header/timeline/composer/Context/Archives
-> navigation in-flight clears
```

Preserve this ordering.

Do **not** update the visible selected Conversation as final truth before the Product effect returns.

### New Conversation transition

Current behavior:

```text
person chooses + Conversation
-> unique requestRef
-> START_NEW_FRESH
-> Product materializes durable empty Conversation
-> selects it
-> prompt preparation restarts
-> browser refreshes selected Conversation + Context + Memory + turn state
```

The old Conversation remains preserved.

### Historical Reach transition

Archives currently exposes one switch-like control per Conversation:

```text
✓ Conversation source
○ Conversation source
```

The transition is:

```text
person toggles reach
-> disable conflicting Conversation controls
-> POST ALLOW / EXCLUDE
-> historical-reach store persists only this standing
-> service returns fresh navigation projection
-> Archives + Conversation navigation rerender
```

No Conversation deletion or Memory rewrite is part of this effect.

### Vex Context

Vex Context can already distinguish and present:

- exact selected Conversation messages;
- receiving-thread Memory;
- cross-thread accepted semantic Memory;
- exact federated historical Conversation source;
- source thread refs and source event refs;
- bounded-out source turns/threads;
- partial/frontier/fallback/gap evidence.

This is a major strength. Refinement should make the human label clearer while retaining raw refs in a
secondary disclosure for proof/debugging.

## UX review snapshot

Subjective product review over the merged implementation:

| Area | Current read |
|---|---:|
| State correctness | 9.5 / 10 |
| Transition safety | 9.5 / 10 |
| Restart / independent-thread integrity | 9.5 / 10 |
| Conversation switching usability | 8.5 / 10 |
| Archives relationship | 8 / 10 |
| Vex Context transparency | 9 / 10 |
| Responsive behavior | 8 / 10 |
| Discoverability | 6.5 / 10 |
| Human-friendly Conversation identity | 5.5 / 10 |
| Historical Reach wording | 6.5 / 10 |
| Overall current UX | ~8 / 10 |

Interpretation:

```text
implementation maturity > presentation maturity
```

The next work is not to reopen architecture. It is to make correct relationships feel obvious.

## Refinement recommendations

### R1 — give controls their own human words

Replace generic Conversation wording where the action is actually more specific.

Desired examples:

```text
New conversation
Switch conversation
Current conversation

Use in other conversations     [On / Off]

Allow Vex to use relevant parts of this conversation
when answering in another conversation.
```

Avoid using “Memory” as the label for historical Conversation reach.

Required localization rule:

```text
new visible words
-> keyed Product strings
-> same key identity across languages
-> no hardcoded display strings in renderer
```

### R2 — make selected / pending / completed state visible

The current disable + `aria-busy` behavior is good but visually quiet.

Add bounded visible state such as:

```text
Switching conversation…
Starting conversation…
Updating conversation access…
```

The label must describe the Product effect in flight; it must not claim completion before the returned
projection says it happened.

On failure:

- keep / restore the last authoritative projection;
- surface the existing error;
- do not leave the selector visually pointing at an uncommitted target.

### R3 — make “fresh” understandable without a semantic redesign

After START_NEW_FRESH succeeds, the empty-state surface should explain the consequence in ordinary
language.

Suggested meaning:

```text
Fresh conversation

Start here with an empty recent Conversation.
Your other conversations remain in Archives.
Starting fresh does not delete your existing Memory or other conversations.
```

Do not promise that every prior Memory item is automatically injected into this new thread. The
semantic claim is preservation / non-deletion, not global prompt inclusion.

### R4 — improve Conversation identity without inventing titles

Current identity is timestamp + raw ref.

First refinement should prefer a human-readable presentation such as:

```text
Current · Today, 3:21 PM
Nov 27, 8:42 PM
Nov 26, 4:54 PM
```

with raw `threadRef` demoted to Details / title / debug disclosure.

Do **not** silently convert a model-generated topic summary into the canonical Conversation name.

A real editable durable title/rename feature would create new semantic ownership and is outside this
presentation-only refinement unless separately admitted.

If timestamps alone prove insufficient, a bounded read-only projection may be enriched from canonical
Conversation source (for example last activity time or message count) without persisting a second
identity. That is a projection change, not a new Conversation owner.

### R5 — make Archives feel like navigation, not a debug directory

For each row/card, make these states obvious:

```text
Current
last-active / formed time
historical reach: On / Off
```

Prefer raw thread identity as secondary evidence.

Keep “Open this Conversation” and “Use in other conversations” as different controls.

Do not add Hide / Share / Delete merely because the old browser-local preview contains them; those
remain separate successor effects.

### R6 — humanize Historical Reach

Current state integrity is excellent; the wording is not yet self-explanatory.

Preferred control concept:

```text
Use in other conversations    [On]
```

secondary explanation:

```text
When relevant, Vex may reopen exact parts of this conversation
while answering in another conversation.
```

Off explanation:

```text
This conversation remains here, but Vex will not automatically
use it as historical source in other conversations.
```

Never imply:

```text
Off = delete
Off = forget Memory
Off = hide
```

### R7 — humanize Vex Context without hiding provenance

Prefer a first layer such as:

```text
Current conversation
Another conversation
Accepted Memory
Browser context
Working continuity
```

For cross-thread exact source, show human context first:

```text
From another conversation · Nov 26
2 exact messages used
```

Then preserve raw thread/event refs behind “Show reference” / evidence disclosure.

Do not collapse exact Conversation source into Memory merely to shorten the UI.

### R8 — preserve the strong interaction locks

Conversation navigation / Historical Reach must remain unavailable while the current Product says the
operation would conflict with:

- navigation already in flight;
- Send in flight;
- an active Conversation turn;
- Private transition;
- Vex Labs transition.

Do not “improve responsiveness” by removing these locks.

If the disabled state is confusing, explain **why it is disabled** instead.

### R9 — responsive + accessibility refinement

Current region-container behavior is good and should remain.

Preserve:

- Conversation selector stays available on narrow Companion regions;
- New becomes compact rather than overflowing;
- reduced-motion support;
- `aria-current` on selected Archives Conversation;
- `aria-busy` during navigation;
- switch semantics for Historical Reach.

Improve:

- dedicated accessible name for icon-only New;
- minimum comfortable target size;
- visible focus state;
- transition status in a live region where appropriate;
- do not steal focus on ordinary selector switching;
- after a successfully created fresh Conversation, focusing the composer is acceptable if it remains
  predictable for keyboard/screen-reader use.

## Edge cases that UX work must not erase

### E1 — Send freezes Conversation custody

```text
A selected
-> Send admitted
-> later UI selects B
-> admitted turn remains A
```

The UI may disable selection during the active turn, but correctness must not depend only on that
disable.

### E2 — same idempotency key in A and B is independent

Thread identity participates in request identity. Do not introduce browser-global deduping that would
collapse A and B.

### E3 — A -> B -> A resumes exact independent heads

Switching is not “load a copy into one global conversation.” Each thread remains canonical.

### E4 — restart restores the selected source

The service can restart and recover the directory, selected Conversation, and independent histories.
Presentation initialization should re-observe Product truth rather than resetting selection locally.

### E5 — PARTIAL is not NOT_FOUND

Historical federation may be partial when a thread is stale, bounded out, fallback-required, or has a
gap. UI wording must not convert “not exhaustively resolved” into “nothing exists.”

### E6 — exact historical source is reopened, not trusted from search index

The Locator nominates. Canonical Conversation source is reopened/verified before prompt use.

### E7 — Historical Reach is independent

Toggling historical reach must not mutate Conversation source or accepted Memory.

### E8 — Partner privacy remains default-deny for cross-thread private context

A Partner-served turn must not receive federated historical Conversation or cross-thread accepted
Memory merely because those sources are available to local Product serving.

### E9 — Vex Context is evidence, not authority

Do not add controls to Vex Context that directly mutate Conversation/Memory unless routed through the
rightful owner.

### E10 — Private / Lab are different engagement modes

Conversation selector/New are intentionally hidden in Private, Lab, and Settings contexts. Refinement
must not make them appear active where their relationship is not lawful.

## Source boundary for future implementation

### Usually safe UI work

- keyed wording / descriptions;
- layout / spacing / hierarchy;
- selected / busy / disabled / empty-state presentation;
- Archives row/card presentation;
- responsive behavior;
- accessibility semantics;
- human-first Vex Context labels;
- read-only derived presentation values from an existing Product projection.

### Requires explicit re-evaluation before crossing

- durable Conversation rename/title ownership;
- Hide / Unhide;
- Share;
- Delete / tombstones;
- Working Continuity transfer into a new Conversation;
- changing historical-reach meaning;
- changing Memory acceptance/currentness;
- changing Send custody / idempotency;
- changing Partner cross-thread privacy;
- creating a second search/history store;
- making renderer/browser state authoritative over Product source.

If a proposed UX cannot be expressed without one of those changes, stop and split the semantic
evolution from this refinement rather than hiding it inside presentation code.

## Implementation checkpoint — U1 through U5 source candidate

Current implementation head before executable/lived proof:

~~~text
090b038c6d9a6660eddc48fe8b82bd5c373cd820
~~~

The refinement has now crossed the planned presentation slices without moving semantic owners:

- **U1 — keyed copy / accessible names:** dedicated New/Switch words and Control-bound data keys;
- **U2 — selected / busy / fresh state:** Current Conversation labeling, Product-effect pending status,
  and a bounded fresh-Conversation explanation;
- **U3 — Archives / Historical Reach:** raw thread refs are secondary evidence, while ALLOW/EXCLUDE is
  manifested as "Use in other conversations" with On/Off and an explicit non-delete explanation;
- **U4 — Vex Context provenance:** current Conversation, exact historical Conversation source,
  accepted cross-thread Memory, PARTIAL, and NOT_FOUND are human-first; exact refs remain available
  under evidence disclosure;
- **U5 — responsive/accessibility:** focus-visible navigation, minimum target floors, narrow
  Companion-region layout, retained aria-busy/live status, and icon-only New keeps its keyed name.

### VexArchitecture circuit crosswalk

This implementation follows the current VexArchitecture owner questions rather than treating HTML/JS
placement as authority:

~~~text
human intention
-> ConversationNavigationFamily / ConversationHistoricalReachFamily Control
-> rightful Product realization
-> returned ConversationNavigation / Context projection
-> VexWeb element identity
-> browser manifestation
-> exact evidence remains inspectable
~~~

The renderer carries only short-lived presentation facts required to manifest an admitted effect
(e.g. switch/start/reach currently in flight). It does not persist selected Conversation truth,
Historical Reach standing, Memory acceptance, source nomination, or Send custody.

~~~text
PRESENTATION_PENDING != PRODUCT_STATE
DISPLAY_LABEL != SEMANTIC_IDENTITY
ARCHIVES_ROW != CONVERSATION_OWNER
VEX_CONTEXT_SUMMARY != SOURCE_OWNER

Control
-> rightful owner
-> returned projection
-> presentation

never

presentation
-> direct foreign Effect / Store mutation
~~~

This is the same VexArchitecture relationship used by the stable body and live demonstration:
presentation is a bounded UI membrane over already-owned truth, while Controls return through the
rightful owner and exact evidence stays available without becoming the first human layer.

### U6 disposition

The optional read-only projection enrichment is **not currently earned**. The existing
`ConversationAddressProjection` already carries enough lawful data for the first human identity
pass (selected standing + formed time), and the renderer can demote raw refs without creating another
title/activity store.

Do not add last-activity, topic title, message count, or a persisted presentation identity merely to
complete the numbered sequence. Reopen U6 only if lived comparison shows a concrete legibility gap
that the existing projection cannot answer truthfully.

### Current proof boundary

The source candidate has static transformation/integrity checks and focused renderer regression
coverage authored, but this checkpoint does **not** claim:

- Gradle/JVM/browser proof passed;
- generated-currentness passed;
- SourceOwner PASS;
- lived Product acceptance;
- Independent Assurance;
- READY or merge.

Those remain the pre-merge proof path.

## Proof / acceptance plan

### Deterministic source floor

At minimum preserve current focused owners and generated-currentness checks around:

- `VexLifeConversationNavigationFamilyTest`
- `VexLifeConversationNavigationOwnerTest`
- `VexLifeConversationHistoricalReachStoreTest`
- `DirectCompanionTurnThreadSwapTest`
- `DirectPromptCrossThreadContextTest`
- `VexLifeFederatedContinuitySourceLocatorTest`
- `VexLifeSelectedConversationCurrentProjectionTest`
- `VexLifeWebP1RuntimeArtifactsTest`
- `VexLifeWebP1ResponsiveLayoutTest`
- `VexLifeWebP1DesignTokenTest`
- `VexLifeWebP1Test`
- `VexLifeWorkspaceBlueprintTest`
- Product string/currentness checks;
- generated VexWeb / Lens currentness when their authored sources change.

Run the repository's current broad Product floor before claiming the refinement source-ready.

### Human/lived UX acceptance

A credible UX completion should exercise one real Product session:

1. start with Conversation A selected;
2. verify the selector clearly communicates A as current;
3. create B;
4. verify B is visibly fresh and A remains discoverable in Archives;
5. send in B;
6. switch to A and verify A's exact timeline returns;
7. switch back to B and verify B's exact timeline returns;
8. during an active Send, verify switch/New/reach controls are visibly held rather than silently failing;
9. restart Product/service and verify selected Conversation + labels recover from Product truth;
10. in Archives, toggle B historical reach Off and verify:
    - visible state changes only after returned projection;
    - B still exists;
    - B remains selectable;
    - Memory is not presented as deleted;
11. toggle B On again;
12. perform a backward-looking local turn from A whose exact source is in B and verify Vex Context shows
    human-friendly cross-thread source plus retained evidence refs;
13. run the same Partner-serving privacy boundary and verify cross-thread Conversation / Memory remains
    absent by default;
14. inspect narrow Companion widths:
    - selector remains usable;
    - New remains discoverable;
    - no clipped primary state;
15. inspect keyboard focus, screen-reader names, reduced motion, light/dark presentation.

A screenshot proves layout only. The acceptance claim requires Product state transitions and resulting
projections to agree.

## Recommended implementation order

```text
U1 keyed copy / accessible names
-> U2 selected + busy + empty-state presentation
-> U3 Archives row / Historical Reach legibility
-> U4 Vex Context human-first provenance labels
-> U5 responsive/accessibility polish
-> U6 only if still needed: bounded read-only projection enrichment
-> human lived acceptance
```

Do not start with durable titles. First see how far the existing canonical data can carry the UX.

## What success should feel like

A person should be able to answer, without understanding thread refs:

```text
Which conversation am I in?
How do I start another one?
Did starting fresh erase anything?
Where did my older conversations go?
Can Vex use this old conversation elsewhere?
Is that on or off right now?
Why did Vex use something from another conversation?
Did Memory or exact Conversation source shape this reply?
Why can't I switch right now?
```

If the person can answer those from the surface while all #703 ownership/edge-case laws remain true,
this effort has succeeded.

## Historical preview warning

`docs/work/conversation-threads-preview/preview.html` is useful visual research but is not live
Product authority.

It contains exploratory Hide / Share / Delete / continuation concepts that did **not** land in #703.
Do not copy those controls into Product under this UX refinement without separately earning their
semantic effects.

<!-- [VXG RealForever][VEXLIFE-CONVO-UX-REFINEMENT][PR703-SUCCESSOR] -->
