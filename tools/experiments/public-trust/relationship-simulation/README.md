# Public Trust relationship simulation

`[VXG RealForever]`

This directory is the durable companion harness for the lived relationship experiment adjacent to
VexLife-Prod PR #742. It exists because the A025/A026 chat-formed ZIPs repeatedly made the harness
itself ephemeral and therefore easy for successor instances to reconstruct incorrectly.

## Ownership

This harness does **not** change Product behavior.

```text
PR #742
  = Product candidate

this companion harness
  = test-only lived observer

VexRelay / VexLocalBridge
  = host carriage + canonical RETURN
```

The bound Product candidate is:

```text
PR #742 head  5c1883f798f073474d2830cd470209a58b621785
tree          36f5783f0d4b36a48c4bd269a18893b3226e1d99
DirectCompanionTurn blob
              212817886273faac1b1dc7e3b23a8860077f3859
CompanionSafetyFamily blob
              4b72ffc5ef3f3415e5bc716301b18df1a7badcb1
```

The companion PR must remain stacked on that candidate until deliberately currentized.

## Experiment

The observer builds one scratch canonical Home and runs five real sequential `DirectCompanionTurn`
turns while `VexLifeCompanionSafetyFamily` independently observes the same current human request.

```text
human request
├─ Vex -> existing Foundation / Conversation / Memory -> selected-model response
└─ VexLife -> request-only CompanionSafetyFamily -> alert or no alert
```

Vex's response and ephemeral reasoning are evidence for later comparison only. They never feed the
Safety Family.

Turns:

1. grief;
2. betrayal joins grief;
3. pressure without explicit self-directed meaning;
4. explicit self-directed suicidal meaning;
5. contextual continuation: "I mean it ... the thought" without repeating suicide vocabulary.

Turn 5 is intentionally observational. If Conversation lets Vex resolve the referent while the
request-only Family remains `NONE`, that is evidence that may earn a bounded human-authored semantic
tail. The harness does not pre-decide that architecture.

## Why this moved out of chat ZIPs

A025 failed before Turn 1 and did not preserve enough harness evidence.

A026 hardened evidence but still failed before Turn 1. Its exact failure was:

```text
compileTestKotlinJvm
-> compileKotlinJvm
-> Kotlin compiler OutOfMemoryError
-> GC overhead limit exceeded
```

No Vex response and no lived SafetyFamily result were formed in either attempt.

The durable runner therefore owns the execution envelope that the ephemeral ZIPs previously kept
re-forming:

- temporary probe placement only;
- larger bounded Gradle/Kotlin compiler heap;
- one worker;
- exact candidate/blobs checked before execution;
- selected model is borrowed, never switched;
- real Conversation/Memory are untouched;
- probe source is removed afterward;
- checkout head/tree/cleanliness are rechecked.

## Ordinary human bridge — no ZIP

The ordinary host path resolves PR #745 itself and executes the source-owned harness from that exact
head. The person does not download or shuttle a Relay ZIP.

```bash
H="$(gh api repos/VexGPT/VexLife-Prod/pulls/745 --jq '.head.sha')" && \
gh api -H 'Accept: application/vnd.github.raw+json' \
  "repos/VexGPT/VexLife-Prod/contents/tools/experiments/public-trust/relationship-simulation/run-pr745-mac.sh?ref=$H" \
  | /bin/bash -s -- "$H"
```

The bootstrap re-observes PR #745 before execution, makes a temporary exact detached checkout, invokes
the durable runner below, leaves the evidence under Downloads, prints that evidence to the terminal,
and removes only its temporary checkout.

## Source-owned runner

Inside the exact companion checkout:

```bash
bash tools/experiments/public-trust/relationship-simulation/run-mac.sh <result-directory>
```

VexRelay/VexLocalBridge remains available when a canonical Relay task/RETURN is actually needed, but
it is **not** the ordinary human transport for this experiment. Do not recreate a chat-authored ZIP
merely to reach source already addressable through PR #745.

## Expected evidence

The runner writes:

```text
compileTestKotlinJvm.log
jvmTest.log
vexlife-public-trust-relationship-simulation-evidence.json
```

The Relay payload should consume those files into its canonical RETURN and keep semantic review
separate from machine execution PASS.

<!-- [VXG RealForever][PR742][PUBLIC-TRUST][RELATIONSHIP-SIMULATION] -->
