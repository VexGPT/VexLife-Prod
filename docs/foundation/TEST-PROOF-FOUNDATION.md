# Test / Proof Foundation

`[VXG RealForever]`

## Human question

How can a fresh human or AI worker choose the rightful VexLife-Prod proof and reuse repeated test
mechanics without learning a hidden test language or rebuilding a second Product inside the suite?

## Why this exists

Current owner-local tests are generally strong. Repetition appears mainly in higher
`DirectCompanionTurn` integration tests, where several scenarios independently form:

```text
scratch canonical Home
-> serving-runtime prerequisite
-> provider-stage transport
-> DirectCompanionTurn hooks / Send identity
-> scenario-specific owner
-> cleanup
```

The first proven duplicate pair is:

- `VexLifeWorkspaceCheckTurnIntegrationTest`;
- `VexLifeWorkspaceJavaTestTurnIntegrationTest`.

A001 extracted only the mechanics those two tests already repeated. After side-by-side proof and
fresh Assurance, A002 migrated the two named original tests onto the proved fixture and removed the
temporary shadow lineage. Larger multi-turn/lived consumers may pressure later reuse, but they do
not pre-author new abstractions.

## Governing law

```text
TEST THE TRANSFORMATION AT ITS RIGHTFUL OWNER
HIDE REPEATED MECHANICS
KEEP SCENARIO MEANING VISIBLE
TEST FIXTURE != PRODUCT OWNER
```

## VexArchitecture alignment

Test environments do not receive a parallel architecture. They consume the same rightful-owner
questions as Product source. This foundation owns that reusable test/proof relationship; Culture and
VexArchitecture remain the governing architecture sources.

The stable rule is:

```text
TEST CLAIM
  -> rightful Product owner

TEST ENVIRONMENT
  -> construction of exact owner-owned conditions

TEST FIXTURE
  -> repeated mechanics only

TEST CONFIGURATION
  != Product truth
```

VexArchitecture's reusable unit is the question and relationship, not a universal helper class. A
fixture may compose platform target, Home, runtime realization, person context and capability truth,
but it may not become the owner of any of them.

## Reusable foundation map

Start from the question, then enter the owner-adjacent reusable source:

```text
Need a canonical existing-Home compatibility witness?
  -> CanonicalVexLifeHomeFixture.form(...)

Need a fresh canonical Home for an exact Product target?
  -> CanonicalVexLifeHomeFixture.formForTarget(...)
  -> VexLifeProdHome.planForTarget(...)
  -> VexLifeProdHomeFiles.bootstrap(...)

Need deterministic Direct Companion mechanics?
  -> DirectCompanionTurnFixture
  -> macCanonical(...) remains the current earned DirectTurn entry

Need deterministic provider stages?
  -> ScriptedCompanionTransport

Need platform truth?
  -> VexLifePlatformRealization.Target / VexLifeJvmPlatformTarget

Need runtime realization truth?
  -> HereticRuntimeRealization.Value

Need current reply-language/person conditions?
  -> DirectPromptContext.PersonContext

Need capability availability?
  -> VexLifeCapabilityAtlas + capability Definitions
```

Owner-adjacent source prevents a generic test-helper bucket from becoming a second architecture.
Canonical documentation prevents reusable foundations from becoming invisible and being rebuilt.

A target-aware Home fixture is truthful only at a fresh/formable Home coordinate. An established
Home remains an existing-Home relationship and must not be silently reinterpreted as another target.

Before using the DirectTurn fixture, ask whether a cheaper proof owns the claim.

```text
Family / Contract
  State + Control -> Effect / Display / relationship law

Plan
  Inputs -> no-effect decision / request / rejection

Process
  Inputs + dependencies -> ordered effects -> result

Owner / Store
  durable before + command -> durable after / receipt / current head

Composition / Service
  boundary input -> rightful owner interactions -> boundary output

Journey / lived proof
  human path across owners -> observable real-substrate outcome
```

Do not form a whole Companion turn merely because another test did.

## Current reusable entry

The global foundation doc routes the decision; reusable code stays beside the production/test owner it
supports. A001 therefore places the DirectTurn fixture in the existing `vexlife.companion` test
package rather than creating a generic test-helper bucket.

```text
src/jvmTest/kotlin/vexlife/companion/
  DirectCompanionTurnFixture.kt
  VexLifeWorkspaceCheckTurnIntegrationTest.kt
  VexLifeWorkspaceJavaTestTurnIntegrationTest.kt
```

`DirectCompanionTurnFixture.kt` is the one reusable entry point for this slice. It contains only
mechanics consumed by the two migrated integration proofs:

- `TestRefs` — deterministic fake identities where identity is not the claim;
- fixture-private synthetic serving evidence — exact Product realization -> assumed serving
  prerequisite for the upper-layer DirectTurn proof;
- `ScriptedCompanionTransport` — provider-stage counting + valid assistant response formation;
- `DirectCompanionTurnFixture` — canonical Home + portable runtime foundation + cleanup.

Do not split these into more fixture files until repeated consumers make separate addresses useful.

## No hidden scenario DSL

A fresh worker should be able to read the test without learning chaining grammar.

Avoid:

```text
scenario().given(...).then(...).withCapability(...).until(...)
```

Keep ordinary Kotlin visible:

```kotlin
val result =
    fixture.performTurn(
        human = "Check whether README.md says ready.",
        hooks = hooks,
    )
```

If a later scenario needs loops, restart, context pressure or corrections, keep those branches and
loops in that scenario. A reusable multi-turn host is not part of A001; a real multi-turn consumer
must earn that shape first.

## Runtime evidence is not model admission

Current production composition uses
`HereticModelConfiguration.QualifiedRuntimeEvidence` for an exact serving-runtime relationship.

In this test foundation:

```text
syntheticServing(realization)
==
assume the lower runtime prerequisite
so an upper-layer owner can be tested
```

It does **not** mean:

```text
this model was approved/certified by Vex
therefore it may be tested
```

Any model may enter a test at the lowest truthful seam. If runtime health, process currentness,
qualification, model exposure or realization matching is the claim, test that runtime/platform owner
directly instead of manufacturing the prerequisite.

Optional model/provider representation evidence must not become Product capability admission
authority.

## Platform meaning

Test infrastructure consumes Product platform truth. It does not create a second platform catalog.

Prefer production coordinates such as:

```text
VexLifePlatformRealization.Target
HereticRuntimeRealization.Value
VexLifeProdRuntimeSession.Foundation / Session
VexLifeProdHome.plan(...)
VexLifeProdHomeFiles.bootstrap(...)
```

### Mac DirectTurn convenience

`DirectCompanionTurnFixture.macCanonical(...)` remains explicitly Mac. Its construction may use the
predecessor-compatible `CanonicalVexLifeHomeFixture.form(...)`; the existence of
`formForTarget(...)` does not make DirectTurn platform-generic.

### Target-aware Home construction

`CanonicalVexLifeHomeFixture.formForTarget(...)` is now earned by the Windows setup consumer. It
forms only a fresh canonical Home through Product-owned target truth. It does not establish runtime,
capability, DirectTurn or physical-host support for that target.

For a non-Mac DirectTurn proof, first earn that relationship from a real consumer and the exact
runtime/capability owners.

Do not pair a Windows runtime with a Mac-shaped Home and call it Windows parity.

Keep these claims distinct:

1. portable Product semantics;
2. platform runtime realization;
3. capability availability on that platform.

Current Workspace Check / Java Test definitions advertise Mac only. This foundation does not invent
Windows capability support.

## What remains explicit in each test

Reuse owner constants/types where the Product owns identity:

```text
VexLifeWorkspaceJavaTestDefinitions.Handle
VexLifeWorkspaceJavaTestDefinitions.CommandRef
VexLifeWorkspaceCheckDefinitions.Handle
HereticRuntimeRealization.Value
```

Keep scenario inputs visible when they are the point of the test:

```text
README.md
src/Calculator.java
human conversation text
expected owner result
```

Keep raw wire syntax visible in parser/codec tests where the wire itself is the claim.

Capability grants and owner bindings should remain explicit through ordinary
`fixture.hooks(transport).copy(...)`. The fixture must never silently enable a capability.

## Comment / locatability rule

Reusable test source should make these answers easy to find:

```text
WHY
  What repeated burden caused this helper to exist?

OWNS
  Which test-only mechanics are centralized?

DOES NOT OWN
  Which Product semantics remain with the caller?

USE / DO NOT USE
  Which proof layer should consume or bypass it?

PLATFORM
  Portable or target-specific?
```

Comments should expose boundaries and reasons, not narrate implementation line by line.

## How to author a new deterministic Companion test

1. Name the claim and rightful owner.
2. Stay at a lower Family/Plan/Owner/runtime proof if that is sufficient.
3. If DirectTurn is required, choose the exact Product realization.
4. `DirectCompanionTurnFixture` remains Mac-only. Target-aware Home construction does not make
   DirectTurn generic. For a non-Mac DirectTurn proof, first earn that relationship from a real
   consumer and the exact runtime/capability owners.
5. Script only provider stages needed by the claim.
6. Keep grants, capability owner behavior, human input and assertions in the test.
7. Call `fixture.performTurn(...)`.
8. Assert the owner-visible outcome, not fixture internals.

A good refactor should make the test's human input, owner interaction and resulting Vex behavior
obvious **without opening the fixture implementation**.

## Migration rule: shadow before replace

```text
old proof remains
-> fixture-backed shadow proof passes beside it
-> compare the exact owned claim
-> confirm the fixture-backed proof is easier to perceive
-> migrate the original named proof onto the proved fixture
-> delete the temporary shadow lineage
```

Same Experience Graph edge participation does not prove test equivalence.

A001 completed the shadow-first proof. A002 then preserved the original class/test identities while
moving their bodies onto the proved fixture and deleting the temporary shadow files.

## Relationship to Journey / Experience Graph work

Journey / Experience Graph work remains a separate higher proof layer.

This foundation sits below that work and must not create or replace Journey topology.

```text
Journey / lived proof
        ↑
Composition / Service
        ↑
focused deterministic owner proof
        ↑
reusable test mechanics
```

Do not build a second Journey engine here.

## What not to build

```text
VexLifeTestWorld
FakeVexLife
universal scenario DSL
generic Builder test owner
test-owned platform catalog
test-owned capability semantics
```

Add another reusable abstraction only after a real consumer demonstrates recurring burden.

<!-- [VXG RealForever][VEXLIFE-PROD][TEST-PROOF-FOUNDATION][A001] -->
