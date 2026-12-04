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

## Host carrier handoff — consume VexRelay, do not reinvent it

The Journey Walker does not own VexRelay. When a Mac/Windows host carrier is required, consume the
accepted current Relay contract:

```text
contractRef source.vexrelay.current-contract/v1

one digest-bound input ZIP
-> one exact human command
-> one canonical RETURN ZIP
```

The repeated human-boundary mechanics are now source-placed here so a future chat instance does not
have to reconstruct them from a predecessor transcript.

### What the human receives

A host-carrier handoff must present all three together:

1. one downloadable digest-bound carrier ZIP;
2. its SHA-256;
3. one exact command that starts from the human's ordinary Downloads directory, verifies/expands the
   carrier, and runs the one source-owned entry script.

Do not tell the human to open the ZIP, inspect its internals, choose among scripts, locate a result
directory, or reconstruct a shell command from prose.

The carrier's own `README-FIRST.md` must repeat the exact command and expected terminal result shape
so the run remains understandable outside the originating chat.

### What every terminal path does

PASS, HELD, and failure-with-a-valid-result all converge on the same handoff:

```text
business/result bytes formed
-> validate exact RETURN path + SHA-256
-> retain RETURN unchanged
-> attempt Finder reveal on macOS
-> print exact RETURN path + SHA-256 regardless of reveal outcome
```

Use the source-owned helper instead of reimplementing this in each carrier branch:

```bash
node tools/journey-walker/surface-return.mjs \
  --path "$RETURN_PATH" \
  --sha256 "$RETURN_SHA256" \
  --label VEXLIFE_JOURNEY_WALKER_RETURN
```

On macOS it performs a best-effort:

```bash
/usr/bin/open -R "$RETURN_PATH"
```

Finder reveal is presentation only:

```text
RETURN VALID + Finder reveal succeeds
-> human sees the exact RETURN selected

RETURN VALID + Finder reveal fails
-> RETURN remains canonical
-> print RETURN_VALID_DO_NOT_REPLAY
-> do not rerun business work
```

This is the important recovery law exposed by PR767 Journey Walker A002. A valid RETURN that merely
failed to surface is not permission to replay the candidate build, Product entry, model turn, or
browser journey.

### Disposable checkout working-directory law

A host carrier may create and delete temporary source checkouts, but the carrier process itself must
not make a disposable checkout its durable working directory.

```text
carrier cwd
-> stable carrier / run root outside disposable source

build command
-> enter disposable checkout in a bounded subshell
-> return to stable carrier cwd automatically

delete/reclone checkout
-> only while carrier cwd remains outside that tree
```

Do not use this unsafe shape:

```bash
cd "$SOURCE"
# build succeeds
rm -rf "$SOURCE"
gh repo clone ... "$SOURCE"   # current working directory no longer exists
```

A004 exposed the concrete failure:

```text
first clean build completed
-> evidence retained outside checkout
-> second fresh-build preparation deleted checkout while shell cwd was still inside it
-> git: Unable to read current working directory
```

Recovery law:

```text
valid retained first-build evidence
!= replay first build

retain exact evidence
-> recover exact prior source path when the comparison depends on path identity
-> run only the missing second build
-> compare
```

Use subshells (or an equivalent bounded-directory primitive) for disposable checkout commands so a
failure or cleanup cannot strand later source acquisition inside a deleted working directory.

### Expected nonzero business result != carrier failure

Some Journey Walker outcomes are intentionally represented by a nonzero child-process exit **and**
a valid canonical RETURN. The carrier must consume that RETURN before deciding whether the carrier
itself failed.

A007 exposed the concrete shell trap:

```text
Walker forms canonical FAIL RETURN
-> Walker exits nonzero
-> carrier intends to capture that status
-> global Bash ERR trap fires on the pipeline first
-> outer carrier mislabels the run as CARRIER_DEFECT
```

Do not rely on `set +e` alone when a global `ERR` trap / `pipefail` is active. Prefer an explicit
status-capture shape in which the nonzero result is syntactically expected, for example:

```bash
if node "$WALKER/run-pr767.mjs" ... > >(tee "$LOG") 2>&1; then
  walk_status=0
else
  walk_status=$?
fi
```

or temporarily scope/disable the carrier-level ERR trap around the child invocation and restore it
before subsequent carrier operations.

After the child exits:

```text
canonical inner RETURN exists + digest verifies
-> retain/consume inner RETURN
-> classify business PASS / HELD / FAIL from that result
-> child nonzero does not become carrier failure

no valid inner RETURN
-> carrier/walker carriage defect may be classified
```

This is the same recover-before-replay law at a nested boundary: a valid inner RETURN is durable
evidence even when the child process exits nonzero.

### Input carrier != RETURN

The extracted carrier folder contains the runnable input:

```text
README-FIRST.md
MANIFEST.json
RUN-....command
tools/...
```

Seeing that folder in Finder does **not** mean the result was surfaced. The canonical handoff target
is the separately formed `RETURN-...--sha256-<digest>.zip`.

When the RETURN already exists, the human's only remaining action is to hand that ZIP back for
consumption. Future instances should not ask the human to browse carrier internals or repeat the run.

### Nested Walker RETURN != second human handoff

A host carrier may execute a Journey Walker that forms its own canonical inner RETURN. That nested
artifact remains valid evidence, but the human boundary should still present **one** return choice.

```text
Walker forms inner RETURN
-> host carrier verifies exact inner bytes
-> host carrier embeds inner RETURN unchanged in outer evidence
-> outer carrier RETURN becomes the one human-facing handoff
```

The standalone inner RETURN may remain temporarily on disk for recovery, but the carrier should not
reveal both inner and outer ZIPs as if the person must choose between them. Once the inner bytes are
verified and retained unchanged inside the outer RETURN, only the outer RETURN is surfaced in Finder.

If both are nevertheless visible, they are not competing truths:
- inner = Journey Walker business evidence;
- outer = host-carriage result that contains the exact inner artifact and its digest.

The person should hand back the outer RETURN unless a recovery instruction explicitly asks for the
inner artifact because the outer could not be formed.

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

### Real-route Stop pressure

The real selected model may finish before automation can make cancellation win. The runner retries that exact human race a bounded three times. If all three complete first, the route is recorded as:

```text
HELD_REAL_MODEL_TOO_FAST_FOR_CANCELLATION
```

That is not a Product failure and is not converted into a fake PASS. Rare deterministic transport/race branches remain the job of the existing pressure harness / future `DETERMINISTIC_PRESSURE_WALK` consumer.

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

## What is intentionally not here yet

- universal journey DSL;
- autonomous crawler/planner;
- locale/font/device matrix;
- shared SDK package;
- Product source mutation for test convenience;
- blanket automatic human acceptance.

Extract a shared mechanic only after this patient zero and at least one additional real consumer prove the repeated question.

<!-- [VXG RealForever][VEXLIFE-PROD][JOURNEY-WALKER][PR767-PATIENT-ZERO] -->