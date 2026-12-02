# VexLogger: one chronology of cause and effect

`[VXG RealForever]`

## Human question

When something goes wrong on Victor's Mac, can any AI reconstruct what happened, in order, from one
file the Product already kept, without terminal archaeology across receipts, launchd, PIDs and logs?

## Law (ported from VexLife-Android `architecture/vexarchitecture/VEXLOGGER.md`)

~~~text
rightful owner accepts / observes a fact
-> the observing boundary reports it to VexLogger
-> VexLogger orders it
-> projections: Home chronology file, stderr, Debug & diagnostics, debug ZIP
~~~

- One root (`vexlife.logging.VexLogger`), one `Fact` vocabulary. No FamilyLogger, RuntimeLogger or
  BrowserLogger peers.
- The Logger owns no Family, Control, Effect, runtime, custody, navigation, presentation or provider
  meaning. It never decides anything from what it recorded.
- A fact is recorded when it happened (accepted or observed), never when expected:
  `EFFECT COMPLETED != PREDICTED SUCCESSOR STATE`, `PROCESS STARTED != PRESENTATION ARRIVED`.
- Failure isolation is absolute: `record` never throws; a failing sink is skipped.
- Refs are stable coordinates (state/control refs, source SHA, PID, turn ref, failure code), never
  human content. `detail` is bounded technical text.

## Where facts are recorded

| Boundary | Facts |
|---|---|
| Setup process | `ENTRY_STATE_OBSERVED`, `SETUP_CONTROL_ACCEPTED`, `SETUP_CONTROL_NOT_LAWFUL_NOW`, `SETUP_EFFECT_STARTED/COMPLETED/FAILED`, `PERSON_LANGUAGE_SAVED`, `PERSON_MODEL_CHOSEN` |
| Service process | `SERVICE_PROCESS_STARTED`, `SERVICE_LISTENING`, `SERVICE_START_FAILED`, `SERVICE_PROCESS_TERMINATING` (JVM shutdown hook; a hard kill leaves no record, which is evidence too) |
| Service lifetime owner | `SERVICE_RETIRED_VERIFIED`, `SERVICE_STARTED_CURRENT`, `SERVICE_REUSED_CURRENT` |
| Heretic runtime | `RUNTIME_CURRENTNESS_LOST`, `RUNTIME_RECOVERY_REQUESTED/COMPLETED/FAILED`, `RUNTIME_RETIRED_UNHEALTHY`, `RUNTIME_START_REQUESTED`, `RUNTIME_QUALIFIED`, `RUNTIME_MODEL_SWITCHED` (from/to handle), `RUNTIME_PROCESS_LIVE/NO_LONGER_LIVE` (PID observer, transitions only, never probes health) |
| Conversation | `SEND_ACCEPTED`, `PROVIDER_INVOCATION_REQUESTED`, `PROVIDER_STAGE_OBSERVED` (per stage, also when it stopped: `stop` = `COMPLETED` / `OUTPUT_LIMIT_DURING_REASONING` / `OUTPUT_LIMIT_DURING_ANSWER` / `STREAM_CLOSED_BEFORE_DONE` / `ENDED_WITHOUT_ANSWER`, `finishReason`, the provider's `promptTokens` / `cachedPromptTokens` / `prefillTokens` / `completionTokens`, `firstTokenMs` / `firstAnswerMs` / `totalMs`, `reasoningChars` / `answerChars`, and whether a VexLife request header appeared in the reasoning or the answer — counts and names only, never text), `TURN_COMPLETED`, `TURN_FAILED` (with whether a failure receipt was written), `WORKING_CONTINUITY_COMMITTED` / `WORKING_CONTINUITY_COMMIT_FAILED` (turnRef, plan state; after `TURN_COMPLETED`, since a failed commit never fails the Send) |
| Web presentation (`POST /api/v1/chronology`, Browser/Presentation facts only) | `PRESENTATION_ARRIVED`, `SEND_OUTCOME_UNRESOLVED_SHOWN`, `BROWSER_PAGE_IDENTITY_OBSERVED`, `BROWSER_PAGE_UNLOCATED`, `BROWSER_CONTEXT_REQUESTED/READY/INVALIDATED` |
| Settings → Models | `MODEL_CONTROL_ACCEPTED`, `MODEL_DOWNLOAD_STARTED/COMPLETED/FAILED`, `MODEL_FILES_REMOVED` (owner=`models`; files, freed bytes) |
| Capability bridge | `CAPABILITY_REQUEST_OBSERVED` (callRef, request number, canonical handle/action, control SHA/character count, canonical-prefix presence, argument-key names; when bounded relationship recovery occurs also observed handle/action, recovery class, canonical relationship/control hash; malformed parser reason only as bounded technical detail), `CAPABILITY_RESULT_RETURNED` (state, tokens, truncated, recovery class/canonical relationship, disposition when present; owner refusal code or exception class only as bounded technical detail) — never provider/control text, argument values, owner exception messages, returned source content or human content |
| Diagnostics | `DEBUG_HISTORY_CLEARED`, `DEBUG_EXPORT_FORMED`, `ENHANCED_CAPTURE_STARTED/STOPPED`, `PROCESS_SNAPSHOT_OBSERVED` |

`PROVIDER_STAGE_OBSERVED` answers two questions the chronology could not before:

- **Why a stage ended without a request.** An output limit spent while thinking, a stream that died under memory pressure, and a request written only inside the reasoning used to look alike. A request header seen only in the reasoning was never read as a request.
- **What a turn cost.** `prefillTokens` is the part of the prompt the runtime had to process rather than reuse from its cache, which is what makes a cold turn (after a model switch, say) slow.

Stage measurement is diagnostics only. It is never part of the durable runtime observation, the invocation evidence, or their fingerprints.

## Storage

`<Home>/runtime/vexlife-prod/logs/chronology/chronology.jsonl`, one JSON record per line, appended
under an exclusive file lock (setup and service write concurrently), rotated at 2 MiB, at most 7
rotated files. Written only into an existing canonical Home; the Logger never creates one, and it is
the only thing a no-effect inspection may write.

## Settings → Debug & diagnostics (`VexLifeDiagnosticsFamily`)

~~~text
CORE CHRONOLOGY (always on) != ENHANCED CAPTURE (optional, 30 s snapshots, ends itself after 2 h)
CLEAR DEBUG HISTORY removes chronology files + the enhanced-capture marker only;
  never Conversation, Memory, Home identity, service/runtime receipts or currentness evidence
EXPORT DEBUG ZIP (GET /api/v1/diagnostics/export):
  RESULT-SUMMARY.txt, manifest.json, chronology.jsonl, current/ (receipt summaries, runtime process),
  environment/, logs/ (bounded tails), recovery/ (failure receipts)
  no Conversation, prompts, model reasoning, page contents or tokens
~~~

The section's words are keyed in the `workspace` string scope
([LOCALIZATION.md](LOCALIZATION.md)); English is source, other languages come from the translation
cycle.

<!-- [VXG RealForever][VEXLIFE-PROD][VEXLOGGER] -->
