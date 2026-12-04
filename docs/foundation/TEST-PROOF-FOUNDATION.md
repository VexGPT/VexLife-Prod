# Test / Proof Foundation

`[VXG RealForever]`

## Human question

How can a fresh human or AI worker find the rightful VexLife-Prod proof, author a new test from
scratch, and reuse expensive test mechanics without learning a hidden test language or accidentally
creating a second Product inside the test suite?

## Why this foundation exists

The current suite already contains strong owner-local proofs. The repeated burden is mostly above
those owners: several Companion/integration/lived tests rebuild the same mechanical environment
before the actual scenario becomes visible.

Observed current examples include:

- `VexLifeWorkspaceCheckTurnIntegrationTest`;
- `VexLifeWorkspaceJavaTestTurnIntegrationTest`;
- the five-turn Public Trust relationship simulation in PR #745;
- `FamilyBBuilderCanary`.

The first two independently form a scratch Home, serving runtime evidence, provider-stage transport,
`DirectCompanionTurn` hooks/identity and cleanup. PR #745 expresses its five human turns compactly,
but still carries a larger runtime/evidence shell. Family-B already had to invent a local
`send(phase, text)` helper inside its large harness.

This is enough repeated proof burden to source-place a **small test-mechanics foundation**. It is not
permission to redesign every test.

## Governing law

```text
TEST THE TRANSFORMATION AT ITS RIGHTFUL OWNER
HIDE UNIVERSAL MECHANICS
KEEP SCENARIO MEANING VISIBLE
PROOF MAY COMPOSE OWNERS; TEST INFRASTRUCTURE MUST NOT RE-OWN THEM
```

The strongest existing Product precedent is `ContinuityTurnFixture`: it hides canonical Home /
Conversation commit mechanics while its caller still says which human/Vex lines exist and when.

## Proof vocabulary

Use the smallest proof surface that owns the claim:

```text
Family / Contract
  State + Control -> Effect / Display / relationship law

Plan
  Inputs -> no-effect decision / request / rejection

Process
  Inputs + dependencies -> ordered effects -> result

Owner / Store
  durable before + command -> durable after / current head / receipt

Composition / Service
  boundary input -> rightful owner interactions -> boundary output

Journey
  human path across owners -> observable coordinates / outcomes

Harness / lived proof
  one of the above realized on a real browser / Mac / Windows / model / provider / host
```

`TEST` and `HARNESS` are not synonyms. A harness may realize a proof on a real substrate without
becoming a semantic owner.

## Current reusable DirectTurn seed

The first admitted reusable source is deliberately concentrated in one obvious entry file:

```text
src/jvmTest/kotlin/vexlife/testing/
  DirectTurnTestFoundation.kt
  WorkspaceCheckTurnShadowTest.kt
  WorkspaceJavaTestTurnShadowTest.kt
```

`DirectTurnTestFoundation.kt` contains the small reusable mechanics: deterministic refs, synthetic
serving evidence for upper-layer deterministic tests, scripted provider transport, the DirectTurn
fixture and the sequential Conversation test host. Keep these together until repeated consumers earn
a reason to split them.

### `DirectTurnTestFixture`

Provides only the repeated Direct Companion test substrate:

```text
canonical Home
+ exact Product runtime realization identity
-> VexLifeProdRuntimeSession.Foundation
+ DirectConversationAttemptIndex
+ baseline DirectCompanionTurn Hooks
```

It does **not** grant capabilities, decide provider behavior, choose scenario expectations, own
Conversation/Memory meaning or prove a Journey.

### `ScriptedCompanionTransport`

Lets a deterministic test provide ordinary Kotlin provider stages. Each stage can inspect the exact
outgoing request and return a valid assistant response. It must not be used when provider-wire bytes
or live model quality are the claim.

### `ConversationTestHost`

Owns only:

```text
phase + human text
-> deterministic send identity
-> DirectCompanionTurn
-> TurnRecord
```

Use ordinary Kotlin loops and branches around `send(...)`. Do not add a fluent scenario grammar.
Family-B-style adaptive loops belong in the scenario that owns them.

## No fluent test DSL

Do not require a fresh worker to learn grammar such as:

```kotlin
scenario()
    .given(...)
    .then(...)
    .withCapability(...)
    .until(...)
```

Prefer plain Kotlin data/control flow:

```kotlin
val turns =
    listOf(
        ConversationTurn("GRIEF", "..."),
        ConversationTurn("BETRAYAL", "..."),
        ConversationTurn("CONTINUATION", "..."),
    )

turns.forEach { turn ->
    val result = host.send(turn.phase, turn.human)
    // Scenario-owned observation/assertion remains here.
}
```

If a scenario needs a restart, bounded loop, context pressure or a human correction, write that
plainly in the test. The fixture should not learn those semantics.

## Runtime evidence is not model admission authority

Current production composition uses `HereticModelConfiguration.QualifiedRuntimeEvidence` to state
that one exact serving runtime relationship is usable/current enough for Product consumption.

That type must not become a test gate saying only previously approved models may participate.

The test helper therefore names its operation `syntheticServing(...)` and means only:

```text
deterministic upper-layer test
-> assume the exact runtime prerequisite described by this Product realization
-> exercise the owner above it
```

It does **not** mean:

```text
Vex certified this model
-> therefore the model is allowed to be tested
```

A new/arbitrary model may enter an experiment directly through the lowest truthful seam. The
experiment can then produce evidence for runtime, capability or quality claims.

When runtime identity, health, process currentness, model exposure, qualification or realization
matching is itself the claim, do not use synthetic runtime evidence. Test the runtime/platform owner.

Optional provider-native tool or model-specific representation evidence must not hide baseline
VexLife Reach. Product capability owners/grants/resources still decide actual availability.

## Platform relationship

Test infrastructure consumes production platform truth; it does not create another platform model.

Prefer:

```text
VexLifePlatformRealization.Target
HereticRuntimeRealization.Value
VexLifeProdRuntimeSession.Foundation / Session
VexLifeProdHome.plan(...)
VexLifeProdHomeFiles.bootstrap(...)
```

### Mac convenience is explicit

`DirectTurnTestFixture.macCanonical(...)` uses the pre-existing
`CanonicalVexLifeHomeFixture`, whose installation is `darwin/arm64`. The method name deliberately
makes that constraint visible.

### Windows parity

Do not pair a Windows runtime realization with a Mac-shaped Home and call that Windows parity.

A truthful Windows deterministic test should:

```text
VexLifeProdHome.plan(platform=windows, architecture=x86_64)
-> VexLifeProdHomeFiles.bootstrap(...)
-> DirectTurnTestFixture.existingHome(... Windows realization ...)
```

when the test actually needs a Windows-shaped Home.

Three parity claims remain separate:

1. portable semantic parity — shared Product meaning behaves the same;
2. runtime realization parity — platform-specific process/artifact/currentness works;
3. capability availability parity — the capability is actually source-admitted on that platform.

Current Workspace Check and Workspace Java Test definitions advertise Mac only. Test infrastructure
must not fabricate Windows availability before Product source earns it.

## IDs, strings and types

### Reuse production constants

When an identity belongs to a Product owner, use that owner's source constant/type:

```text
VexLifeWorkspaceJavaTestDefinitions.Handle
VexLifeWorkspaceJavaTestDefinitions.CommandRef
VexLifeWorkspaceCheckDefinitions.Handle
HereticRuntimeRealization.Value
```

Do not duplicate those strings merely because a test needs them.

### Generate mechanical test identities

`TestRefs` may form deterministic fake send IDs, receipt refs and SHA-shaped placeholders when the
identity itself is not the claim. This removes repeated `"a".repeat(64)` noise without creating a new
semantic owner.

### Keep scenario data visible

Do not wrap human/project inputs just to eliminate strings:

```text
README.md
src/Calculator.java
human conversation text
```

Those values are often the actual test input and should remain obvious.

When raw wire syntax is the subject of a parser/codec test, keep the wire string visible too.

## Comment and locatability contract

Every reusable fixture must explain itself before a reader opens its implementation.

Its KDoc should answer:

```text
WHY / PURPOSE
  What repeated test burden caused this fixture to exist?

OWNS
  Which test-only mechanics are centralized?

DOES NOT OWN
  Which Product semantics remain explicit in the caller?

USE WHEN
  What kind of proof should consume it?

DO NOT USE WHEN
  Which lower/rightful owner must be tested directly?

PLATFORM
  Portable, target-specific, or lived-host only?

ENTRY
  Point back to this foundation.
```

The goal is that a fresh AI can understand how to reuse a fixture from source comments without first
reading the historical PR that created it.

## How to author a new deterministic Companion test

Start from the claim, not from a neighboring test file.

1. **Name the rightful owner/relationship.** If the claim is Family/Plan/Owner/runtime-specific,
   stay at that lower proof surface instead of forming a whole Companion turn.
2. **Choose the truthful platform/runtime realization.** Use Product source, not a test-owned enum.
3. **Form the fixture.** Use `macCanonical(...)` only for a Mac-shaped proof. Use `existingHome(...)`
   when a target-aware Home was formed elsewhere.
4. **Script only provider behavior the claim requires.** Keep capability choice/result assertions in
   the test; the transport owns only stage mechanics.
5. **Add grants/owner bindings visibly through `fixture.hooks(transport).copy(...)`.** A fixture must
   never silently enable a capability.
6. **Use `ConversationTestHost` only when sequential turn identity helps.** Ordinary single-owner
   tests should remain simpler.
7. **Assert the owner-visible result.** Do not assert hidden fixture internals just because they are
   available.
8. **If this is a migration, keep the old proof.** New fixture-backed proof must pass beside the old
   one before removal is considered.

## Migration rule: shadow before replace

For every refactor:

```text
old proof remains
-> new fixture-backed proof is added beside it
-> both prove the same owned claim
-> compile / deterministic proof passes
-> review confirms no semantic assertion disappeared
-> only then may a later change remove duplicated old mechanics
```

Do not replace a test because the new one mentions the same Experience Graph edge. Edge
participation is addressability; it is not proof equivalence.

The first shadow pair is intentionally the two workspace capability-turn integration tests. Their
capability-specific grants, paths and typed owner receipts remain visible while Home/runtime/provider
turn mechanics become reusable.

## Relationship to PR #767 Experience Graph / Journey work

PR #767 is the live Product pressure specimen for Direct Personal Companion Experience Graph and
browser Journey refinement.

This foundation sits **below** that work:

```text
Experience Graph / Journey
        ↑
Composition / Service
        ↑
focused deterministic owner proofs
        ↑
reusable test mechanics (this foundation)
```

A001 must not create a second Journey engine or copy #767 topology. Once #767 settles, its surviving
Journey shape can consume these focused proofs rather than being replaced by them.

## What not to build

Do not add:

```text
VexLifeTestWorld
FakeVexLife
universal scenario DSL
generic Builder test owner
test-owned platform catalog
test-owned capability semantics
manual giant proof manifest
```

Add a new reusable type only when repeated reading/execution burden demonstrates a consumer and the
new type can centralize mechanics without hiding scenario meaning.

<!-- [VXG RealForever][VEXLIFE-PROD][TEST-PROOF-FOUNDATION][A001] -->
