# VexLife-Prod Journey Walker — PR767 patient zero

`[VXG RealForever]`

## Question

Can an AI execute a human-readable VexLife journey through the **real Product browser surface**, using stable Product identities and real owner truth, while returning enough visual/state/download/log evidence that the human does not have to act as the mechanical QA operator?

This directory is the first browser realization for the existing VexWork Project:

```text
project.vexlife-prod.end-to-end-tests
work.vexlife-prod.end-to-end-tests.journey-walker-real-surface
```

PR767 is patient zero because its exact candidate has already reached SourceOwner PASS + Independent Assurance CLEAR and its remaining gate is the human-facing whole-route witness.

## Read first

- https://vgong24.github.io/Vextreme/pages/vexarchitecture-first-stable-body.html
- https://vgong24.github.io/Vextreme/pages/vexarchitecture-live-demonstration.html
- `docs/foundation/TEST-PROOF-FOUNDATION.md`
- `docs/foundation/DIRECT-PERSONAL-COMPANION.md`
- `src/commonMain/kotlin/vexlife/companion/DirectPersonalCompanionExperienceGraph.kt`
- VexWork `projects/vexlife-prod-end-to-end-tests/README.md`

Android provenance is a realization witness, not a class template:

- `VexLife-Android/.../testing/journey/VexJourney.kt`
- `VexLife-Android/docs/foundation/JOURNEY-INSTRUMENTATION.md`
- `VexLife-Android/docs/foundation/SCREEN-CRAWLER-EVIDENCE.md`

## Current shape

```text
human-readable PR767 journey
-> stable Product `element.vexlife-workspace...` identities
-> Chrome DevTools Protocol driver
-> real VexLife-Prod browser + local service + selected model
-> semantic waits / canonical Conversation observations
-> per-step viewport screenshots + SHA-256
-> download evidence + SHA-256
-> bounded network summary
-> one RETURN ZIP
```

Permanent boundaries:

```text
JOURNEY WALKER != PRODUCT TRUTH OWNER
BROWSER DRIVER != EXPERIENCE GRAPH
SCREENSHOT != SEMANTIC STATE
AUTOMATED WALK PASS != AUTOMATIC HUMAN LIVED PASS
REAL PRODUCT WALK != DETERMINISTIC PRESSURE WALK
```

The walker refuses to start unless `/api/v1/source-currentness` reports the exact expected Product source SHA. PR767's patient-zero runner defaults to `6cd152aa2acb3b8dc00733b1f24453a93d5f2773`.

## Repository-native proof

Before a real Product walk, run the walker's bounded source/mechanics proof:

```bash
node tools/journey-walker/prove.mjs
```

This checks JavaScript syntax plus the current focused evidence/semantic-ref tests. It does not claim a real Product walk occurred.

## Host carrier handoff

When a real host is required, the Journey Walker consumes the accepted VexRelay/VexLocalBridge
human boundary rather than inventing a second carriage protocol:

```text
one digest-bound input ZIP
-> one exact human command
-> one canonical human-facing RETURN ZIP
```

Use the source-owned helper for every terminal carrier path:

```bash
node tools/journey-walker/surface-return.mjs \
  --path "$RETURN_PATH" \
  --sha256 "$RETURN_SHA256" \
  --label VEXLIFE_JOURNEY_WALKER_RETURN
```

Permanent recovery laws:

```text
valid RETURN + Finder reveal failure
-> RETURN remains valid
-> do not replay business work

valid nested Walker RETURN + nonzero child exit
-> consume/verify the inner RETURN first
-> classify business PASS / HELD / FAIL from that result
-> do not mislabel the carrier

Walker inner RETURN
-> verify exact bytes
-> embed unchanged in outer carrier evidence
-> surface only the outer RETURN to the human

disposable source checkout
!= carrier process cwd
```

The helper owns RETURN-byte validation and best-effort Finder reveal only. It does not own task
formation, Product truth, result semantics, or VexRelay itself.

## Run

With the exact candidate already installed/running on the Mac:

```bash
node tools/journey-walker/run-pr767.mjs
```

Optional:

```bash
node tools/journey-walker/run-pr767.mjs \
  --chrome '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' \
  --headed true \
  --cleanup true
```

The run creates isolated fresh Conversations A/B, restores the original selected Conversation before cleanup, and deletes only the exact run-created Conversations when cleanup is enabled.

### Local-runtime startup before Send admission

The first Local Send after service restart may meet a Models-owned runtime switch that is still
progressing. The Product keeps the exact Send identity pending and manifests that relationship as
Reconnecting rather than inventing a new turn.

The Walker therefore does not use elapsed time as proof that Send failed:

```text
new Send
-> Product pending identity exists

Models switching
-> observe/wait through Models owner

Models current
+ same Product pending identity still retryable
-> invoke existing Send Control
-> retry exact pending idempotency key
-> never create a new Send identity

canonical completion appears before active presentation is observed
-> accept durable completion
-> do not require a transient Stop-visible frame

model switch remains in progress past the bounded host-run budget
-> HELD_MODEL_SWITCH_STILL_PROGRESSING_AT_RUN_BUDGET
-> not Product failure
```

The bounded run budget is operational containment only. It is not semantic ownership of runtime
readiness.

A007 is the pressure specimen for this relationship: both initial and immediate exact-reconciliation
Send requests returned 409 while the Product visibly remained in `reconnecting Vex` /
`Starting Vex locally`. The prior Walker incorrectly waited 45 seconds only for an active
Stop-enabled turn and called the still-progressing pre-admission state a failure.

A010 exposed one deeper realization detail. The production Local model switch replaces the current
runtime Session under a write lock. The Models projection asks for current qualified runtime evidence
through the corresponding read lock, so a real `GET /api/v1/models` may remain pending while that
switch is in progress.

That relationship means:

```text
Models projection pending during exact local runtime switch
!= Models failure
!= Product failure
!= permission to invent another readiness owner

pending exact Send
-> wait for the Models owner to return within the bounded host-run budget
-> once it returns, classify switching/current/failed from the owner projection
-> only then retry the same pending Send when lawful

Models projection still pending at the host-run budget
-> HELD_MODELS_PROJECTION_PENDING_AT_RUN_BUDGET
-> not raw AbortError / FAIL
```

Do not impose a short generic HTTP timeout on that owner and then call elapsed time semantic
readiness. A010's 10-second Models fetch did exactly that and is retained as the regression specimen.

### A011 real-Send checkpoint — canonical success before presentation-settled assertion

A011 is the first real-surface patient-zero run that crossed the complete first Send relationship:

```text
startup-race Send
-> 409

exact same-Send reconciliation
-> 409

local runtime becomes available
-> exact pending Send retry
-> 200 text/event-stream

canonical Conversation advances
-> real Heretic 4B response rendered
-> Companion Ready
-> Follow-up readiness visible
```

The run then failed only because the Walker's old `waitSettled()` required:

```text
Send visible + Send enabled + Stop hidden + no waiting message
```

The Product intentionally disables Send when the composer is empty:

```text
Ready Conversation
+ empty draft
-> Send visible
-> Send disabled
```

Therefore Send enablement is not a settled-Conversation predicate. The rightful presentation check is:

```text
Send control manifested
+ Stop hidden
+ no waiting message
```

Canonical Conversation advance has already been checked separately by its owner before this
presentation predicate runs. This preserves the VexArchitecture distinction between canonical truth,
turn State, and renderer affordance state.

A011 evidence is the regression specimen for this relationship.

### A012 Conversation navigation checkpoint — selected option is not completed Control

A012 proved ordinary Send PASS with the A011 settlement correction, then created fresh Conversation B.
It failed only when immediately switching back to A.

Returned network evidence contains:
```text
START_NEW_FRESH A -> POST navigation/control 200
ordinary Send -> PASS
START_NEW_FRESH B -> POST navigation/control 200
switch B -> A -> no navigation/control POST at all
```

The Product navigation owner keeps `conversationNavigationInFlight` true while it finishes the
downstream selected-Conversation refresh. During that interval the real selector is disabled and
`aria-busy="true"`. A human cannot lawfully issue another navigation Control there.

The old Walker observed that B had become the selected option and immediately changed the disabled
select in JavaScript. The Product correctly rejected that synthetic timing by returning before any
navigation Effect.

Current Walker law:
```text
selected option changed
!= navigation Control settled

before Start New / Select
-> wait Conversation selector enabled + aria-busy != true

after selected address changes
-> wait Conversation selector enabled + aria-busy != true

only then may the next navigation action begin
```

Cleanup original custody follows the same rule. The Walker must not capture `original` until
Conversation navigation is ready and the selected address is exact. A012 left its run-owned A/B
Conversations because the old run could start before that original coordinate was grounded; the
next host carrier recovers those exact run-owned artifacts before replay.

### A013 startup checkpoint — static enabled select is not projected navigation readiness

A013 first recovered the exact A012 run-owned Conversations successfully. The recovery retired both
targets and performed no broader Walker replay.

The new walk then failed before creating any run-owned Conversation:

```text
ORIGINAL_CONVERSATION_ADDRESS_MISSING:null
```

The Navigation owner itself does not have a no-address State: both Current and Held carry one exact
address, and Start New Fresh is lawful from either. The browser gap was earlier.

The static workspace markup contains an empty Conversation `<select>` that is enabled before the
Product Navigation projection arrives. Therefore this predicate was insufficient:

```text
select exists
+ select.disabled == false
+ aria-busy != true
```

It can pass while the control has no selected option/address yet.

Current readiness law:

```text
Conversation navigation surface visible
+ selector enabled
+ aria-busy != true
+ selected option has exact threadRef
+ selected option has exact channelRef
= browser has received one usable Product navigation coordinate
```

Only after that coordinate exists may the Walker bind its cleanup `original` or issue Start New /
Select.

A013 is the regression specimen for this distinction.

### A014 Stop/scoping checkpoint — Archives selected address is not settled presentation

A014 crossed every earlier patient-zero boundary and reached the Stop/scoping claim:

```text
ordinary Send             PASS
return to A               PASS
read-position ownership   PASS
Jump Latest               PASS
real Stop/cancellation    PASS
A stopped presentation    PASS
```

It then selected B through Archives and immediately counted one stopped card, producing:

```text
B_LEAKED_A_STOPPED_PRESENTATION:1
```

The returned failure screenshot is critical: the header still says **Switching conversation...** while
the Conversation selector has already moved to B and the right-hand timeline still shows A's stopped
presentation. Therefore the assertion happened during the Product-owned navigation transition, not
after B's presentation had settled.

The old `selectArchiveConversation()` waited only for the selected option to match the target.
That repeats the same ownership mistake A012 exposed on the primary selector.

Current Archives-selection law:

```text
Archives app active
-> wait Conversation navigation ready
-> click exact Archives conversation
-> observe selected target address
-> wait Conversation navigation ready again
-> only then inspect target presentation/scoping
```

A stopped-card count observed before that final readiness point cannot establish cross-Conversation
leakage.

A014 is the regression specimen for this distinction.

### A015 whole-feature route checkpoint — behavioral route PASS, cleanup proof tightened

A015 is the first patient-zero run where the entire admitted feature route returned PASS:

```text
ordinary Send                       PASS
read-position ownership             PASS
Jump Latest                         PASS
real Stop/cancellation              PASS
A stopped presentation              PASS
A -> B no stopped leakage           PASS
B -> A stopped presentation restored PASS
fresh Send after Stop               PASS
old stopped presentation consumed   PASS
Diagnostics ZIP                     PASS
Context Profile export              PASS
```

The exact real downloads are evidence-bound by filename, bytes, and SHA-256.

A015 also restored the original selected Conversation before cleanup. Its network trace shows one
run-owned retirement response captured as HTTP 200 and a second retirement request started before the
browser closed. Because the old cleanup swallowed failures and did not re-observe Navigation truth,
the run could report PASS without explicitly proving zero run-owned residue.

That is a proof-hygiene gap, not a feature-route contradiction.

Current cleanup law:

```text
restore original selected Conversation
-> retire each exact run-owned Conversation if still present
-> re-observe Product Conversation Navigation
-> require original selected exactly
-> require zero run-owned addresses remain
-> record cleanup PASS / FAIL into journey evidence
```

A route may no longer report overall PASS while cleanup verification is missing or failed.

A015 is the golden behavioral specimen; the next bounded continuation verifies/reconciles only its
exact cleanup residue and closes self-cleaning proof without replaying the real feature route.

### Real-route Stop pressure

The real selected model may finish before automation can make cancellation win. The runner retries that exact human race a bounded three times. If all three complete first, the route is recorded as:

```text
HELD_REAL_MODEL_TOO_FAST_FOR_CANCELLATION
```

That is not a Product failure and is not converted into a fake PASS. Rare deterministic transport/race branches remain the job of the existing pressure harness / future `DETERMINISTIC_PRESSURE_WALK` consumer.

## Second consumer — PR790 prior self-reasoning

PR790 is the first feature after patient zero to reuse the same Walker mechanics for a different
human outcome. Its target-specific route does not ask Vex to claim that it remembered anything.

It proves the owner circuit directly, then uses one **proof-local isolation/correction specimen**.
The plan names, opaque token, checkpoint strings and unrelated dependency problem are disposable
fixtures; they are not Product requirements and are not a benchmark of long-term Vex intelligence.

```text
turn 1: real Local Send
-> Vex privately evaluates a bounded plan table
-> Vex invents one opaque eight-character continuity token absent from the human request
-> exposed reasoning binds that token to the ranked survivor/top-choice checkpoint
-> visible response deliberately compresses the working path
-> Viewable Thoughts remains OFF

browser reload
-> browser-session reasoning presentation is absent
-> private response-bound custody remains source-addressable

turn 2: current evidence corrects one prior plan fact
-> Prompt Context contains component.vexlife-prod.prompt.prior-self-reasoning
-> exact ephemeral provider request contains turn 1 reasoning bytes
-> Vex must recover the same opaque token from prior self-reasoning
-> Vex must invalidate the prior top choice and select the corrected winner
-> exposed reasoning records one exact correction checkpoint with that same token
-> /api/v1/context binds the same prompt component durably

turn 3: unrelated current engineering request
-> turn 2 reasoning is the immediate-prior self-context
-> Vex solves a fresh transitive dependency-impact problem from the new request
-> current request must still lead rather than being pulled back into the prior plan trajectory

each completed turn
-> /api/v1/conversation/turn contributes existing provider token/timing evidence

cleanup
-> exact run-owned Conversation is retired
```

The runner requires an exact source SHA and may additionally require one exact Local model ref:

```bash
node tools/journey-walker/run-pr790.mjs \
  --expected-source-sha <exact-40-char-head> \
  --expected-model-ref model.devex.heretic.qwen3.8-27b.mlx4.329658ee8f27
```

A selected Local model that exposes no reasoning is a typed HELD outcome, not a fabricated failure
or proof. A model that does not satisfy this specimen's private continuity/correction/current-request
predicate is also HELD rather than being credited with a witness it did not demonstrate. That HOLD is
about this specimen, not a declaration that Vex lacks long-term value. Raw reasoning is used only
ephemerally inside the host run to compare exact bytes; the Walker result records hashes/counts/refs
and existing provider measurements rather than copying reasoning text into its durable evidence.

What this specimen can establish:

```text
exact prior self-context reached the next provider request
+ information absent from visible Conversation participated across turns
+ current contradictory evidence can override prior reasoning
+ a new present can regain foreground
```

What it cannot establish by itself:

```text
Vex is meaningfully better over sustained real work
Vex avoids important rediscovery across a real engineering/research trajectory
Vex preserves the right unfinished edge over hours/days/restarts
the additional attention cost is worthwhile in normal use
```

Those are lived Product-value questions. They require substantive work whose continuation matters,
not permanent optimization around this synthetic fixture.

```text
VIEWABLE THOUGHTS OFF
!= VEX SELF-CONTEXT OFF

MODEL SAYS "I REMEMBER"
!= OWNER EVIDENCE

BROWSER RELOAD SURVIVES
!= FULL SERVICE-RESTART PROOF
```

Full service-restart custody remains a separate host semantic-model predicate.

## Authoring another journey

Keep the first reusable authoring language ordinary and source-readable:

```text
1. name the human journey / admitted claim;
2. bind each action to a stable Product element ref or rightful service owner;
3. bind the expected meaning to existing Experience Graph edge refs when they exist;
4. express the route as readable `JourneyRun.step({ ref, edgeRefs, action, observe })` calls;
5. let shared driver/evidence mechanics handle click/input/wait/screenshot/download/return packaging.
```

A new journey should not copy CDP plumbing or screenshot hashing. It should also not invent a generic
test abstraction simply because its Product action is different. Add a shared mechanic only when the
same mechanical question recurs across real walks.

For a material step, prefer this shape:

```js
await run.step({
  ref: 'human-readable-step-ref',
  edgeRefs: ['existing-experience-edge'],
  before: true, // only when the prior view is part of the claim
  action: async () => {
    // operate through VexLifeUi / a rightful owner projection
  },
  observe: async (actionResult) => {
    // return the smallest factual evidence that answers this step's question
  },
});
```

The walker captures `AFTER_RESULT` automatically and captures `ON_FAILURE` / `ON_HOLD` before
the failure view disappears. Keep scenario meaning in the walk file and repeated mechanics in
`lib/`.

## Real Product write boundary

`REAL_PRODUCT_WALK` is intentionally not a no-effect inspection.

The PR767 patient-zero route:
- uses the selected Vex Home and selected real model;
- creates fresh run-owned Conversations and real Send/Stop effects;
- may contribute ordinary provider/model cost and runtime logs;
- retires only the exact Conversations it created when cleanup is enabled;
- does **not** claim that retirement erases every durable provenance/history fact the Product lawfully keeps.

This is lived Product pressure, not a synthetic fixture. Future journeys must declare their Product
write boundary just as explicitly before reuse. A journey that can use an isolated Home or provider
without weakening the claim should prefer that smaller blast radius, but the test layer must not
silently substitute isolation when the admitted human outcome is specifically about the person's
real Product state.

## Evidence

Material steps capture `AFTER_RESULT`; read-position pressure also captures `BEFORE_ACTION`; failures capture `ON_FAILURE`; held gates capture `ON_HUMAN_GATE`.

The return contains:

```text
result.json
walk-events.jsonl
checkpoints.jsonl
visual-manifest.jsonl
screenshots/*.png
downloads/*
downloads.jsonl
network-summary.json
chrome.log
```

No screenshot proves hidden state. The walk also checks Product canonical Conversation head movement and exact selected Conversation identity where those are the claims.

## Terminal patient-zero result

PR767 is now merged. The first patient-zero route reached:

~~~text
ordinary real Send                         PASS
read-position ownership                    PASS
Jump Latest                                PASS
real Stop/cancellation                     PASS
A -> B no stopped leakage                  PASS
B -> A stopped presentation restored       PASS
fresh Send after Stop                      PASS
old stopped presentation consumed          PASS
Diagnostics ZIP                            PASS
Context Profile export                     PASS
original selection restored                PASS
zero run-owned Conversation residue        PASS
~~~

This is the reusable proof example for a whole-feature real-surface journey. It does not make PR767
history a new owner and does not imply every future journey needs all of these steps.

For a fresh feature:
1. name the human route;
2. descend to the exact semantic owners / Experience Graph edges;
3. reuse only the Walker mechanics that answer the same mechanical question;
4. add the smallest new target-specific realization for the new route;
5. return visual + semantic + download/network evidence;
6. prove cleanup of exact run-owned effects.

## What is intentionally not here yet

- universal journey DSL;
- autonomous crawler/planner;
- locale/font/device matrix;
- shared SDK package;
- Product source mutation for test convenience;
- blanket automatic human acceptance.

Extract a shared mechanic only after this patient zero and at least one additional real consumer prove the repeated question.

<!-- [VXG RealForever][VEXLIFE-PROD][JOURNEY-WALKER][PR767-PATIENT-ZERO][TERMINAL] -->