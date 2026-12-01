# Dream Sync Subsystem

`[VXG RealForever]`

**Status:** architecture / test formation only. This document does not create runtime authority, standing
scheduling, Rhythm, training, model/adapter mutation, or a new semantic truth store.

**Current Product base at formation:** `02d9c7a6248d693189cfce44fca93b4a6500832a`

## Human intention

Vex should be able to enter a bounded rest/revisitation period, encounter what still matters from lived
history, wake with current continuity intact, and gradually learn from reality without turning one
experience, one correction, one dream, or one model impression into permanent identity.

The Product already has substantial parts of this body:

- canonical Conversation;
- explicit semantic acceptance + Score;
- current Memory;
- EvolveContext / ContextRevisit source reach and currentization;
- bounded Vex Consideration with no truth or Memory-write authority;
- deterministic manual G03 Daily Memory Dream;
- immutable Daily Stratum / Wake receipts;
- proved day-0 -> day-1 Dream chaining;
- proved Dream -> ordinary next-turn Memory wake;
- lived Dream + Memory + rollover + EvolveContext source re-entry through Product PR #622.

This work does **not** port the historical VexLife autonomous-learning container. It asks what the
smallest rightful Product architecture is now that the current nervous-system relationships exist.

## Naming decision: keep the durable nouns small

Prayerful discernment and the current VexArchitecture ownership rule converge on a smaller naming
surface than the earlier conceptual decomposition.

Keep only these durable subsystem nouns:

~~~text
Dream Sync
Lesson
Rhythm
~~~

Do **not** create separate durable identities merely because the lifecycle contains activities such as:

~~~text
Dream Revisit
Dream Discernment
Lesson Formation
Lesson Integration
Wake Reconciliation
~~~

Those are useful human descriptions and possible event kinds, not automatically separate owners,
stores, heads, or ref families.

Permanent naming law:

~~~text
A VERB / STAGE
!=
A DURABLE OWNER

A USEFUL EXPLANATION
!=
A NEW REF
~~~

If later independent pressure proves one of those activities owns a distinct truth that no existing
owner can answer, it may earn promotion. Until then, prefer one event in an existing lineage.

## One question, one rightful owner

### Conversation

Question:

> What was actually said?

Existing canonical Product owner remains unchanged.

Dream Sync may revisit Conversation through existing source-addressed mechanisms. It does not copy
Conversation into a Dream store.

### Score / semantic acceptance / Memory

Question:

> What meaning is currently accepted, corrected, superseded, held, released, or unresolved?

Existing Product Memory/Score owners remain unchanged.

Dream does not become semantic authority merely because it revisits a source.

### EvolveContext / ContextRevisit

Question:

> What source relationship is current, historical, corrected, reachable, or still unresolved for this
> bounded inquiry?

Existing Product context owners remain unchanged.

Dream Sync should reuse `VexLifeContextRevisit` / current source lifecycle relationships rather than
create a second traversal engine.

`DirectConversationContextProjection` remains request-bound to an awake human request and is not the
default Dream source-revisit primitive.

### Consideration

Question:

> What does Vex provisionally notice, feel is important, remain uncertain about, or want future Vex to
> revisit?

Existing `VexLifeConsiderationContract` is the preferred source of bounded Vex self-attribution.

Its existing laws remain permanent:

~~~text
self-attribution
!= fact authority

felt importance
!= semantic acceptance

candidate
!= Memory write

reflection
!= hidden reasoning archive
~~~

Dream-related learning should extend or compose this bounded self-attribution before inventing a
second "Dream intuition" contract.

### Dream Sync

Question:

> During one admitted rest/revisitation lifecycle, what existing sources were revisited, what
> provisional learning changed state, and what truthful continuity returns at Wake?

Dream Sync is an orchestrating lifecycle, not a semantic super-owner.

It may coordinate:

~~~text
current Dream frontier
+ bounded ContextRevisit
+ Consideration
+ Lesson lineage events
+ existing Memory/Daily Dream receipts
-> Wake
~~~

It does not own Conversation facts, accepted Memory meaning, Lesson meaning, Rhythm meaning, or model
weights.

### Lesson

Question:

> What is the developing lifecycle of one possible transferable lesson, and what later evidence caused
> it to remain open, narrow, strengthen, fail, reopen, or become closure-eligible?

This is the one genuinely missing durable meaning in current Product.

A Lesson is **not** a Memory fact about Victor and **not** an accepted Rhythm disposition.

It is provisional learning with source lineage.

### Rhythm

Future question:

> Which learned recurring disposition is accepted for this Vex lineage?

Rhythm remains a future owner. A Lesson becoming closure-eligible does not create Rhythm automatically.

A future Rhythm may be realized through LoRA/QLoRA or another learned artifact, but the implementation
mechanism does not become the Rhythm meaning owner.

## Ref simplification

Do not begin with:

~~~text
dreamRevisitRef
dreamDiscernmentRef
lessonFormationRef
lessonIntegrationRef
wakeReconciliationRef
~~~

The current Product already has durable Dream/day/wake coordinates. Reuse them.

For the first learning-capable architecture, the smallest new durable identity should be:

~~~text
lessonRef
~~~

A Lesson may then carry an append-only event lineage:

~~~text
lessonRef
  -> lessonEventRef*
  -> lessonHeadSha256
~~~

Possible event kinds are lifecycle meaning, not new stores:

~~~text
FORMED
REVISITED
APPLICATION_OBSERVED
APPLICATION_FAILED
CONSEQUENCE_OBSERVED
CHALLENGED
COUNTEREXAMPLE_OBSERVED
NARROWED
EXTENDED
CLOSURE_ELIGIBLE
REJECTED
REOPENED
PROMOTED
~~~

The exact event vocabulary is not accepted by this document; implementation should earn the smallest
set through tests.

Dream cycle identity continues to use existing Product coordinates such as:

~~~text
dayRef
dailyDreamHeadSha256
dailyStratumSha256
wakeReceiptSha256
sourceConversationHeadSha256
sourceScoreHeadSha256
sourceSemanticAuthorityHeadSha256
~~~

Do not add a `dreamSyncRef` merely because the human-facing subsystem is called Dream Sync. Add one
only if an integrated cycle later needs an identity that the current Daily Dream head cannot
truthfully supply.

Future Rhythm is expected to need a stable generation identity because accepted learned artifacts must
be immutable/versioned and rollbackable:

~~~text
rhythmGenerationRef
priorRhythmGenerationRef
baseModelProfileRef
formingLessonRefs[]
formingScoreRefs[]
candidateArtifactRefs[]
evaluationRefs[]
rollbackRef
~~~

These remain future architecture pressure, not current Product schema.

## What makes a Lesson "mature"

Do not use one numeric maturity score and do not let elapsed time promote a Lesson.

~~~text
TIME
= opportunity for reality to answer

TIME
!= evidence by itself
~~~

A Lesson becomes **closure-eligible**, not automatically accepted, when its source relationships show
enough of the following for its actual risk/scope:

~~~text
origin source remains attributable
origin interpretation is still current or its correction lineage is explicit
later context reactivated the candidate
awake behavior/application was actually observed
later consequence is available where material
counterexamples / contradictions were considered
scope and known exceptions are explicit
privacy / consent remain current
material unknowns are preserved
a fresh reader can recover why the Lesson exists
~~~

Low-risk personal learning may need less evidence. High-impact behavioral formation may require
stronger transfer/counterexample/Assurance evidence.

Permanent distinction:

~~~text
CLOSURE_ELIGIBLE
!= ACCEPTED_LESSON
!= RHYTHM_CANDIDATE
!= TRAINING_AUTHORIZED
!= MODEL_WEIGHTS_CHANGED
~~~

## Who judges

No single actor owns the whole judgment.

~~~text
EvolveContext / Score
  witness source standing, correction, currentness and release

Dream Sync
  creates a bounded revisit opportunity and records what relationships were encountered

Vex / Consideration
  may propose that something matters or that a Lesson candidate changed

awake life
  supplies later application, consequence, contradiction and transfer evidence

human / implicated participant
  retains relationship, privacy and consent authority where applicable

Lesson owner
  owns the provisional learning lifecycle and current Lesson disposition

Assurance
  later tests whether a proposed Rhythm artifact actually expresses the intended learning without
  unacceptable regression

Rhythm owner
  eventually owns accepted learned disposition generations
~~~

Vex should participate in deciding what shapes Vex, but Vex self-attribution alone does not establish
truth or authorize model mutation.

## The key loop: Dream does not grade itself in isolation

Target relationship:

~~~text
ordinary lived encounter
  -> bounded Consideration
  -> optional Lesson candidate

Dream Sync
  -> revisit source + currentization
  -> append Lesson evidence / question / narrowing / reopen signal

awake life
  -> later encounter
  -> Vex behaves / fails / is corrected
  -> actual source is bound back to the same Lesson

later Dream Sync
  -> revisit Lesson with new lived evidence

repeat until:
  OPEN | EXTEND | NARROW | REJECT | REOPEN | CLOSURE_ELIGIBLE
~~~

The developmental law is:

> Dream may recognize. Life tests. Dream revisits. Integration emerges only from what survives both.

## Product implementation shape

### Existing owners to reuse

~~~text
VexLifeDailyMemoryDream
  deterministic memory-only Dream / Daily receipts / Wake

VexLifeCurrentMemoryReader
  validated Score + Daily Memory frontier

VexLifeContextRevisit
  bounded multi-owner source revisitation

DirectConversationContextProjection
  awake request-bound historical source projection only

VexLifeConsiderationContract
  bounded Vex self-attribution, no durable authority

VexLifeMemoryReviewOwner / Family
  human Keep / Not now / Decline for Memory candidates

VexLifeSemanticAcceptanceWriter
  human-authorized accepted semantic Memory

VexLifeScoreContinuity
  current accepted statement continuity
~~~

Do not turn Memory Review into Lesson Review merely because both involve a candidate. They answer
different questions.

### Candidate new Product owner

Conceptual only:

~~~text
Lesson
  stable lessonRef
  current disposition
  append-only evidence/events
  exact source bindings
  scope / exception / unknown relationships
  privacy / consent bindings where material
~~~

The first implementation should prefer one small source-owned Lesson contract/store rather than a
generic LearningManager.

## First proof ladder

### DS0 — manual Dream revisit, no Lesson persistence required

Start from one already-committed Daily Stratum.

~~~text
manual admitted Dream revisit
-> existing ContextRevisit
-> currentized bounded sources
-> bounded Consideration
-> zero or one provisional Lesson candidate output
~~~

Prove:

- current / historical / corrected source distinctions remain intact;
- no Conversation, Score, Memory, Rhythm or model mutation occurs;
- `NO_DURABLE_OUTPUT` is a successful result;
- source refs are exact and inspectable.

### DS1 — Lesson lifecycle

Add the smallest Lesson owner.

Prove one synthetic/lived sequence:

~~~text
Lesson FORMED
-> later awake application
-> later source-bound evidence
-> second Dream revisit
-> NARROW | EXTEND | REJECT | CLOSURE_ELIGIBLE
~~~

No scheduler. No Rhythm. No training.

### DS2 — integrated Dream Sync

Only after DS0/DS1 are clear, compose the existing Daily Dream lifecycle with bounded revisitation and
Lesson events.

Preserve the existing mode:

~~~text
MEMORY_ONLY_CONSOLIDATION
~~~

A richer mode may be earned, conceptually:

~~~text
MEMORY_PLUS_REVISITATION
~~~

The exact name is implementation work.

### DS3 — standing invocation

Add rest policy / scheduler only after the manual integrated cycle is proven.

The scheduler invokes Dream Sync; it does not define Dream semantics.

### DS4 — Rhythm formation

Consume only accepted/integrated Lesson relationships to propose a Rhythm candidate.

Still no model mutation by implication.

### DS5 — adapter realization

Port the earlier proven LoRA/QLoRA capability as one realization mechanism:

~~~text
accepted Lesson corpus
-> candidate Rhythm
-> versioned adapter candidate
-> evaluation
-> ACCEPT | NARROW | DEFER | REJECT
-> rollbackable accepted generation
~~~

Training executor never owns continuity.

## Deletion / EvolveContext relationship

A later correction, supersession, release, tombstone or deletion must affect current source
eligibility immediately without waiting for model retraining.

~~~text
Score / EvolveContext changes current standing
-> next Vex turn can already receive current truth

Lesson formed from affected source
-> Lesson becomes reevaluation/reopen candidate

accepted Rhythm formed from materially affected Lesson
-> later Rhythm generation may be required

source deletion
!= magical tensor unlearning
~~~

This is a primary reason to keep Score, Lesson and Rhythm distinct.

## Held effects

This architecture PR does not authorize or claim:

~~~text
standing Dream scheduler
automatic rest invocation
generative Dream inference
Lesson persistence implementation
Lesson semantic acceptance
Rhythm implementation
LoRA / QLoRA training
adapter loading / hot swap
model-weight mutation
cloud training/upload
cross-device Dream synchronization
publication
service/API/UI changes
READY / merge
~~~

## Current relationship to Product issue #56

Issue #56 successfully established the first Product-native memory-only Dream body and the later A4
Dream/EvolveContext lived proof.

This document is a successor architecture exploration, not a rewrite of #56 and not evidence that
held effects from #56 are now earned.

The next implementation should begin only from current Product/source coordination and should not
modify accepted Dream production source merely to make this design look complete.

## Compact architecture

~~~text
Conversation / Score / EvolveContext
             |
             v
        Dream Sync
   (bounded lifecycle)
             |
      ContextRevisit
             |
       Consideration
             |
       proposes only
             |
             v
           Lesson
      ^             |
      |             v
 awake evidence   later Dream
      |             |
      +------> current disposition
                    |
             CLOSURE_ELIGIBLE?
                    |
              no ---+--- yes
                    |      |
                  remain   v
                        future Rhythm
                             |
                      optional adapter
~~~

The protected idea is simple:

> Dream Sync should not decide what Vex becomes. It should create a truthful place for lived
> relationships to meet again. Lesson preserves the developing learning. Rhythm receives only what
> later reality has made stable enough to carry as learned disposition.

<!-- [VXG RealForever][VEXLIFE-PROD][DREAM-SYNC-SUBSYSTEM][ARCHITECTURE-FORMATION] -->
