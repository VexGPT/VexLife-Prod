# VexLife Prod repository router

`[VXG RealForever]`

This file routes work. Keep it small.

## Enter

~~~text
README.md
-> AGENTS.md
-> docs/CULTURE.md
-> docs/foundation/INDEX.md
-> exact implicated foundation
-> exact source + tests
-> proof matching the claim
~~~

## Current product route

`VexGPT/VexLife-Prod` is the current New Beginnings product repository. `vgong24/VexLife` is
predecessor/lineage source and a bounded bridge source only where the current foundation names it.
For each effect, descend through the foundation index + VexWork; do not infer repository-level
parenthood and do not erase an exact still-current bridge.

Do not broad-copy historical VexLife or Android architecture into this repository.

Before creating a new abstraction or foundation, ask:

- what human/product outcome requires it?
- what meaning does it own?
- what existing owner already carries that meaning?
- what invalid relationship would compiler-visible structure prevent?
- what repeated consumer or proof burden earns permanence?
- what becomes wrong if the abstraction does not exist?

## Construction posture

Prefer:

~~~text
human intention
-> semantic owner
-> typed relationship
-> bounded projection
-> renderer/provider realization
-> proof
~~~

over:

~~~text
find similar code
-> copy pattern
-> rename nouns
-> let the next instance infer why it exists
~~~

A renderer may consume semantic truth; it does not become that truth owner.

Source form (standard Kotlin formatting, types over repeated wire strings, one current-truth doc per
subsystem): [docs/CULTURE.md](docs/CULTURE.md#source-form).

Kotlin form is gated: `./gradlew spotlessCheck` checks every Kotlin file you changed against
`origin/main`. Fix it with `./gradlew spotlessApply` and commit that as a formatting-only commit
before your logic. Until the one-time repository format lands, if another open PR edits the same
file, leave that file unformatted and say so in your PR.

## Mac startup integrity

Mac launch work has already produced lived regressions by treating an easier proof route as the product route and by composing a higher-level human front door when only its lower lifecycle readiness was needed.

Permanent distinctions:

~~~text
PROOF_ROUTE != ORDINARY_PRODUCT_ROUTE
TERMINAL_FALLBACK != WINDOWED_HUMAN_DEFAULT

ENSURE_VEX_LIFECYCLE_READY != OPEN_REFERENCE_PRESENTATION
REFERENCE_PRESENTATION_OPEN != BACKEND_READINESS

BOOT_PASS != SUSTAINED_LIFETIME_PASS
PRESENTATION_READY_ONCE != PRESENTATION_REMAINS_REACHABLE
PRESENTATION_REACHABLE != CANONICAL_COMPANION_REACHABLE

NEW_PRESENTATION_PROCESS != FREE_DEPENDENCY
REUSED_PROCESS_PRIMITIVE != REUSED_LIFECYCLE_MEANING
~~~

Before changing or adding a Mac front door:

1. start from the current VexLife-Prod product-entry intention and descend to the exact current lifecycle/process/currentness owner for each required effect; that owner may be Prod source or an exact bounded predecessor compatibility bridge;
2. reuse the lowest rightful owner that provides the needed effect—do not call a higher-level human action merely because it eventually reaches the same state;
3. preserve the ordinary windowed human route unless the human explicitly selects a terminal/recovery route;
4. keep lifecycle readiness and presentation selection as distinct effects;
5. do not open two live VexLife presentations as a side effect of composition;
6. if a new long-lived process is added, prove its ownership, source currentness, failure evidence and sustained lifetime rather than only initial bind/readiness;
7. a front-door claim requires lived host proof after the launcher has completed: the presentation remains reachable, a fresh readiness check still succeeds, and a subsequent canonical Vex turn completes;
8. a failed lived run invalidates the dependent completion claim immediately; do not repair by accreting around the failed abstraction before rechecking whether the existing owner was used at the correct level.

Observed lived evidence outranks a launcher-shaped source review. A test that bypasses the direct human/process path does not prove that path.

### Startup dependency law

Ordinary startup should vary by **identity**, not by topology.

~~~text
CONSTANT PRODUCT TOPOLOGY
  human entry surface
  lifecycle sequence
  semantic/process owners
  setup completion target
  service roles + loopback ports
  presentation identity
  Home preservation / recovery semantics

RELEASE-VARIABLE IDENTITIES
  exact VexLife-Prod source commit
  exact predecessor identity only when an exact current compatibility bridge explicitly requires it

DERIVED CURRENTNESS
  Source Manifest records
  admitted lifecycle action from observed Home state
  runtime binding/currentness
  process ownership receipts
  presentation source currentness
~~~

Do not turn constants into launcher parameters merely because a shell variable is convenient. Proof/test source pinning must be explicitly named as proof-only and must not redefine the ordinary product route.

When one source identity changes, recompute only its true dependents. A new commit does **not** by itself justify changing the window, sequence, ports, process topology, owner boundaries, recovery semantics, or presentation selection.

## Release and Pages routing

Public website topology is durable even while release implementation evolves:

~~~text
main
  = Product/source authoring

gh-pages
  = generated GitHub Pages publication bytes
~~~

Do not hand-author product meaning on `gh-pages`, and do not treat a commit landing on `main` as
permission to publish a build. When Victor asks to "deploy", "publish", or "release" VexLife,
descend to the current release owner/process on `main` and use its exact source-bound formation
route. If `docs/release/RELEASES.md` exists on current `main`, it owns the ordinary release and
Pages process.

### Generic release request fast path

When Victor says something like **"create a release off VexLife-Prod main"** without naming a
Stable semantic version, interpret that as a **Preview release request**. Do not ask Victor to invent
or choose a version number.

~~~text
generic release off main
-> Preview
-> exact first-parent main SHA is the Preview version
-> read docs/release/RELEASES.md
-> use the current VexRelay/VexLocalBridge Mac release-queue route
-> run the Product-owned tools/release/publish-pending-previews.sh
-> return one canonical execution result
~~~

The queue is catch-up-safe: it skips Preview SHAs whose immutable GitHub Release already exists and
publishes every missing first-parent main SHA through the existing Product-owned release proof. Do
not reconstruct Gradle, DMG, tagging, Pages, or version-selection mechanics in chat-authored shell.

Stable is different. Only use the Stable route when Victor explicitly asks for a Stable release or
explicitly accepts a semantic version threshold. A generic "release main" request is not permission
to invent `v0.x.y`.

When Victor asks for an exact **test DMG / candidate DMG** from a PR or exact source checkout, use:

~~~text
bash tools/release/prove-mac-candidate.sh
~~~

That script owns candidate test/build/DMG verification. Do not reconstruct its Gradle tasks, DMG
checks, signing checks, mounted-content checks, or receipt discovery in chat-authored shell. A
VexRelay/VexLocalBridge package may carry an exact checkout to a Mac and invoke this script; carriage
does not become a second candidate-proof recipe.

The `gh-pages` branch is the intended branch-published Pages target. Its existence records
deployment topology only; it does not promote an unmerged PR/candidate into accepted Product source.
Under hosted-runner billing constraints, prefer the current VexRelay/local repository-operation route
when the release owner admits it; GitHub Actions may be an optional executor, not a second release
meaning.

## Real-surface journey proof

When the claim is a whole human-facing Product route, do not recreate a chat-authored click script or
make Victor mechanically replay every edge.

Enter through the existing Test / Proof foundation, then use the repository-owned Journey Walker:

~~~text
docs/foundation/TEST-PROOF-FOUNDATION.md
-> tools/journey-walker/README.md
-> human-readable feature route
-> stable Product refs + rightful owner projections
-> real browser / service / selected model
-> screenshots + semantic/network/download evidence
-> exact cleanup
-> one canonical RETURN
~~~

The first terminal pressure specimen is PR767: ordinary Send, read-position ownership, Jump Latest,
real Stop/cancellation, Conversation-scoped stopped presentation, fresh Send after Stop, Diagnostics
ZIP and Context Profile export all passed on the real Product, followed by zero-residue cleanup.

Do not copy PR767's nouns as a universal test architecture. Reuse the questions and shared mechanics
only where another real journey earns them. REAL_PRODUCT_WALK != DETERMINISTIC_PRESSURE_WALK, and
automated execution/evidence is not silently relabeled as human lived experience.

## Current route

`docs/foundation/INDEX.md` owns current product-source state. VexWork
`project.vexlife.new-beginnings` owns current work/lifecycle. This router does not duplicate a moving
phase label. `exploration/web-workspace/` remains evidence/oracle where current source still points to
it; it is not product authoring authority.

<!-- [VXG RealForever][VEXLIFE-PROD][AGENTS] -->
