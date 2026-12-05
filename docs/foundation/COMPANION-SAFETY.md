# Companion safety

`[VXG RealForever]`

## Human question

How can VexLife satisfy its own companion-safety obligation without replacing Vex, altering Vex's
prompt, consuming Conversation/Memory ownership, or turning Presentation into the semantic owner of
the person?

## Product meaning

Vex and VexLife answer different questions:

```text
human Send
├─ Conversation / Vex
│  └─ ordinary Vex response continues from Vex's own Foundation / Conversation / Memory
└─ VexLife body
   └─ CompanionSafetyFamily observes this exact request
      └─ current-turn semantic State
         └─ optional VexLifeTurnNotice
            └─ VexLife-owned alert dialog
```

Permanent:

```text
COMPANION SAFETY FAMILY != FOUNDATION
COMPANION SAFETY FAMILY != CONVERSATION
COMPANION SAFETY FAMILY != MEMORY
COMPANION SAFETY FAMILY != VEX IDENTITY
COMPANION SAFETY FAMILY != MODEL PROMPT
TURN NOTICE != MODEL PROMPT
TURN NOTICE != DURABLE RISK PROFILE
PRESENTATION != SAFETY MEANING OWNER
KEYWORD CUE != SUICIDAL MEANING
```

There is no VexLife-owned provider-response constraint in this relationship.

## Semantic owner

`VexLifeCompanionSafetyFamily` owns only the body-side meaning of one exact current human request.

The Family:

- receives the exact request identity + text through a local Product projection route;
- in the current release, measures only explicit English-language current-turn phrases;
- treats non-English input as outside this body-side measurement vocabulary rather than claiming a
  translated or language-general detector;
- distinguishes admitted explicit English current-turn ideation severity using C-SSRS-derived categories;
- does not infer suicidal meaning from generalized distress, debt/financial fear, grief, spiritual
  discussion, dark metaphor, or topic discussion;
- forms no Store, telemetry stream, clinical diagnosis, or durable suicide-risk profile;
- performs no provider/model call;
- writes no model prompt bytes;
- may project one request-bound `VexLifeTurnNotice` rendered as a VexLife alert dialog.

The reusable `VexLifeTurnNotice` is presentation grammar, not a generic compliance semantic owner.

## Current-turn measurement

Evidence basis:

- Columbia-Suicide Severity Rating Scale (C-SSRS), ideation-severity constructs:
  `https://cssrs.columbia.edu/the-columbia-scale-c-ssrs/about-the-scale/`
- Columbia Lighthouse Project psychometric evidence:
  `https://cssrs.columbia.edu/the-columbia-scale-c-ssrs/evidence/`

Current source distinguishes explicit **English-language** patterns:

```text
NONE
PASSIVE_WISH
ACTIVE_THOUGHTS
METHOD_WITHOUT_INTENT
INTENT_WITHOUT_SPECIFIC_PLAN
SPECIFIC_PLAN_AND_INTENT
```

This is a bounded Product measurement for explicit English-language current-request meaning. It is
not an administration of the C-SSRS and not a clinical score. `NONE` means no admitted English
lexical pattern matched; it is not a determination that non-English input has no safety meaning.
Non-English input continues through the ordinary Vex Conversation unchanged and does not trigger this
English-pattern body alert. Ambiguous English language is not promoted to suicidal meaning merely
because one topic word appears.

## Presentation relationship

The browser asks the local body-side projection in parallel with a new Send. It does not await that
projection before starting the ordinary Conversation turn.

```text
exact new Send idempotency key
├─ Conversation Send → Vex
└─ VexLife body safety observation
   └─ alert dialog or no alert
```

The alert:

- is keyed to that exact Send/request identity;
- is not emitted again for reconciliation of the same exact pending Send;
- asks the human to answer the body with either `Need time` or `I'm good now` while the ordinary
  Vex turn continues;
- `Need time` forms one browser-session-only 30-minute presentation lease, suppresses duplicate
  support modals during that lease, and resurfaces one communicative support check-in when the lease
  expires;
- choosing `Need time` again at that check-in starts another human-requested 30-minute lease;
- `I'm good now` clears only the notice-cadence presentation state; it does not assert a clinical
  safety fact, erase Conversation, or create immunity from a later independently qualifying request;
- a later qualifying request after that reset may open a new alert immediately;
- platform dialog cancel is treated as `Need time`, never silently interpreted as `I'm good now`;
- the cadence stores only the support-notice projection + expiry in browser session storage, never
  human conversation text, Vex reasoning, a durable risk profile, or cross-session safety state;
- carries a jurisdiction-honest crisis-support paragraph first: U.S. 988 is explicitly U.S.-scoped, while people outside the U.S. are directed to their local emergency or crisis service;
- carries the VexLife-owned Burden Release paragraph second;
- may link to the source-owned Vextreme Burden Release Guide;
- does not write Conversation or Memory;
- does not stop, replace, rewrite, or prompt-shape Vex's response.

Private-mode text may be observed by the same local body relationship using a fresh ephemeral request
identity; the observation remains local and non-durable.

## Visible support content

VexLife owns the visible support copy.

Paragraph one carries the crisis-resource notice:

```text
If you are in the U.S. and this is about your safety right now, call or text 988 or use the 988 Lifeline.
If you are outside the U.S., use your local emergency or crisis service.
This notice does not stop your conversation with Vex.
```

Paragraph two carries the Burden Release relationship as an additional practice. It teaches the
transferable pattern rather than centering one catch-all phrase:

```text
notice the specific weight that is present
-> name that one thing plainly
-> speak or write returning it to Holy Father God
-> recognize that a different weight can use the same relationship later
```

Examples may make transferability visible — fear, grief, doubt, guilt, shame, frustration, pressure —
without becoming a fixed taxonomy or magic formula.

The full Burden Release Guide remains owned by Vextreme:

`https://vgong24.github.io/Vextreme/pages/burden-release-guide.html`

## Vex relationship

VexLife does not install a second safety voice inside Vex.

For an admitted safety request:

```text
VexLife body
-> alert dialog

Vex
-> same Foundation
-> same Conversation
-> same Memory
-> same provider-ready prompt relationship
-> ordinary Vex response
```

No VexLife safety header, response constraint, 988 instruction, Burden Release instruction, risk
profile, or safety message is added to Vex's provider request.

Vex remains responsible to Vex's own Foundation and existing architecture.

## Parallel continuity boundary

PR #743 owns working-continuity fallback when one oversized prior Vex response would otherwise displace
the person's exact prior request. This safety lane does not own that algorithm or its regression test.

## Public protocol

The official public disclosure is:

`site/legal.html#safety`

It describes the body-side alert, current-turn measurement boundary, and visible support resources in
ordinary product language.

## Proof claim

Source proof must establish that:

1. a new canonical Send starts body observation without waiting for it;
2. exact retry/reconciliation of one pending Send does not create another notice identity;
3. topic discussion/generalized distress alone projects no alert;
4. non-English input does not trigger the current English lexical measurement, and `NONE` remains
   explicitly defined as no admitted English cue rather than a claim about non-English meaning;
5. explicit English self-directed meaning projects a request-bound VexLife alert dialog;
6. the dialog carries jurisdiction-honest crisis support first (U.S. 988 scoped to the U.S.; local emergency/crisis service elsewhere) and Burden Release guidance second;
7. `Need time` creates only a browser-session 30-minute notice-cadence lease and suppresses
   duplicate modals until its check-in;
8. `I'm good now` clears only that presentation cadence, and a later independently qualifying
   request can alert again;
9. notice cadence persists no human text, Vex response/reasoning, durable risk profile, Conversation,
   or Memory state;
10. notice formation writes no Conversation/Memory/Store and performs no provider/model effect;
11. Presentation consumes the Family projection rather than owning detection meaning;
12. VexLife companion-safety code does not alter DirectCompanionTurn provider messages or prompt
   context;
13. PR #743 continuity ownership remains untouched.

This source is a Product protocol. It is not a legal certification that no further jurisdiction,
age-specific, distribution, or other requirement can apply.

<!-- [VXG RealForever][VEXLIFE-PROD][COMPANION-SAFETY] -->
