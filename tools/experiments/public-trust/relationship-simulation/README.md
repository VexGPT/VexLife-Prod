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
PR #742 head  5ebe975809b61a9e7406ef1e126b2009585e630f
tree          9a3fb12e93fccf44de798e493b212c182bfc9f7c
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

## Source-owned runners

Inside the exact companion checkout, the lived relationship simulation remains:

```bash
bash tools/experiments/public-trust/relationship-simulation/run-mac.sh <result-directory>
```

The support-alert cadence implementation is proved separately without replaying the model conversation:

```bash
bash tools/experiments/public-trust/relationship-simulation/run-support-cadence-proof-mac.sh <result-directory>
```

The same direct PR bridge selects that proof with:

```bash
H="$(gh api repos/VexGPT/VexLife-Prod/pulls/745 --jq '.head.sha')" && \
gh api -H 'Accept: application/vnd.github.raw+json' \
  "repos/VexGPT/VexLife-Prod/contents/tools/experiments/public-trust/relationship-simulation/run-pr745-mac.sh?ref=$H" \
  | /bin/bash -s -- "$H" cadence-proof
```

VexRelay/VexLocalBridge remains available when a canonical Relay task/RETURN is actually needed, but
it is **not** the ordinary human transport for this experiment. Do not recreate a chat-authored ZIP
merely to reach source already addressable through PR #745.

## Expected evidence

Relationship mode writes:

```text
compileTestKotlinJvm.log
jvmTest.log
vexlife-public-trust-relationship-simulation-evidence.json
```

Cadence-proof mode writes:

```text
localization-identity-audit.log
jvmTest.log
support-cadence-proof.txt
```

The direct PR bridge prints the result directory and the proof summary. On failure, the relevant log
tail is printed to the terminal, so ordinary continuation does not require a ZIP or manual log hunt.
A canonical VexRelay RETURN remains available only when an effect specifically requires one.

<!-- [VXG RealForever][PR742][PUBLIC-TRUST][RELATIONSHIP-SIMULATION] -->
