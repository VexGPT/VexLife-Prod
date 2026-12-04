# Test Environment VexArchitecture

`[VXG RealForever]`

## Human question

How can tests vary platform, runtime, person/language and other environment conditions without
creating a second architecture, duplicating Product truth, or making unsupported combinations look
real?

## Architectural authority

This document applies the same VexArchitecture Development Standard used by Product source:

- VexArchitecture — The First Stable Body:
  https://vgong24.github.io/Vextreme/pages/vexarchitecture-first-stable-body.html
- VexArchitecture — Live Demonstration:
  https://vgong24.github.io/Vextreme/pages/vexarchitecture-live-demonstration.html

Pinned public-source witness at formation:
`vgong24/Vextreme@1e994418ede17f1ca6cafbb795b0fbbff0110bb6`.

The Builder Field Guide's governing posture is that architecture emerges from the exact question each
owner is allowed to answer. The Live Demonstration adds the traversal discipline: name the container,
member, kind of thing, why traversal arrived there and the exact next edge. Test code follows those
same rules.

## One question. One rightful owner. Also in tests.

A test is not exempt from architecture because its source set is `jvmTest` or `commonTest`.

```text
semantic meaning
  -> semantic Product owner

active work / cancellation
  -> execution owner

outside filesystem / provider / OS truth
  -> Store / provider / platform owner

construction and lifetime
  -> construction owner

chronology
  -> logger / evidence owner

relationship truth
  -> convergence owner only when earned

human-visible meaning
  -> projection / presentation owner
```

A fixture may arrange these owners. It may not impersonate them.

## Test environment is construction, not a new semantic owner

There is intentionally no universal `VexLifeTestWorld`, `TestEnvironmentManager`, or test-owned
platform/capability catalog.

A deterministic environment is a construction composition of exact truths already owned elsewhere:

```text
VexLifePlatformRealization.Target
        |
        +-> canonical Home installation meaning
        |     VexLifeProdHome
        |
        +-> exact runtime realization
        |     HereticRuntimeRealization
        |
        +-> capability availability
              VexLifeCapabilityAtlas / Definitions

DirectPromptContext.PersonContext
        -> current person / reply-language conditions

actual host/runtime/store/provider
        -> physical/lived truth when that is the claim
```

Construction identity never becomes semantic identity.

## Existing Home witness != fresh target-shaped Home

`CanonicalVexLifeHomeFixture` now exposes two intentionally different relationships.

### `form(...)` — predecessor compatibility witness

This preserves the established Mac-shaped canonical Home bytes used by compatibility tests.

Its question is:

> Can current Product source consume this established canonical Home identity without mutating or
> replacing it?

It is not the generic platform constructor.

### `formForTarget(...)` — fresh target-shaped construction

This asks:

> When a test needs a fresh canonical Home for this exact Product target, what Home installation
> should Product itself form?

The route is:

```text
VexLifePlatformRealization.Target
-> VexLifeProdHome.planForTarget(...)
-> VexLifeProdHomeFiles.bootstrap(...)
-> re-observed canonical Home
```

The fixture delegates the meaning to Product owners; it does not hand-write platform truth.

## Target metadata != physical-host proof

A Windows-shaped canonical Home can be formed deterministically on a non-Windows test host when the
claim is Home construction/serialization.

It cannot prove:

```text
Windows process behavior
Windows filesystem behavior
Windows runtime materialization
Windows service behavior
Windows capability parity
```

Those claims must enter the physical/accepted Windows realization that owns them.

```text
TARGET METADATA != PHYSICAL HOST PROOF
CONFIGURABLE != SUPPORTED
```

## Platform != language != capability availability

These conditions remain separate because they answer different questions.

```text
platform / architecture
  -> VexLifePlatformRealization.Target

runtime/model realization
  -> HereticRuntimeRealization.Value

reply language / person current settings
  -> DirectPromptContext.PersonContext

capability availability
  -> VexLifeCapabilityAtlas + each capability Definition
```

A matrix may compose these dimensions only when the scenario owns a claim that depends on them.
Matrix construction never grants support.

Current Workspace Check and Workspace Java Test definitions still advertise Mac only. A target-aware
Home fixture does not turn them into Windows capabilities.

## Reuse the questions, not one universal class diagram

Reusable foundations stay beside the owner whose mechanics they serve.

```text
home/
  CanonicalVexLifeHomeFixture

companion/
  DirectCompanionTurnFixture
  ScriptedCompanionTransport
```

Discoverability is centralized through Foundation documentation instead of moving all helpers into a
generic `testing` package.

Permanent:

```text
OWNER-ADJACENT IMPLEMENTATION
+
QUESTION-BASED DISCOVERY
```

A reusable foundation is incomplete when fresh workers cannot locate it from the repository's
accepted documentation route.

## Slow-regression accountability

Environment abstraction must not hide inferior realization mechanics.

```text
OBSERVABLE STATE
> POLLED APPROXIMATION

ONE CAUSAL CONTINUATION
> RETRY / WAIT LOOP

LIVE PROGRESS
> BUFFER THEN DUMP

MATERIAL NEW EVIDENCE
> REPEATED IDENTICAL REACH
```

A configurable test case must not add polling, arbitrary sleeps or hidden retries just to make an
environment converge.

## Admission rule for another test abstraction

Before adding another reusable noun, answer:

1. What exact recurring question is currently duplicated?
2. Which owner already knows the required truth?
3. What concrete consumer needs the shared construction?
4. What correctness is lost if the abstraction is removed?
5. Does the abstraction preserve distinctions between configuration, support and physical proof?
6. Can a fresh worker locate the reusable relationship without PR archaeology?

If those questions do not earn a new abstraction, use ordinary Kotlin and the existing owner.

## Current successor lineage

```text
PR #768 / VexWork #458
  deterministic DirectTurn mechanics
  MERGED / TERMINAL
        |
        v
VexWork #459 / PR #770
  VexArchitecture alignment for test environments
  target-aware canonical Home construction
  Windows setup tests stop consuming Mac-shaped Home metadata
```

Held beyond the current earned pressure:

```text
generic DirectTurn target matrix
Windows Workspace capability claims
universal language matrix
VexLifeTestWorld
generic TestRule architecture owner
```

The next consumer must earn the next form.

<!-- [VXG RealForever][TEST-ENVIRONMENT][VEXARCHITECTURE][PR770] -->
