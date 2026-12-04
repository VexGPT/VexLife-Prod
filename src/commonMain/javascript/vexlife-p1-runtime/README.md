# VexLife P1 browser runtime fragments

`[VXG RealForever]`

The P1 browser runtime is one JavaScript closure. It is authored here as owner-named fragments
instead of as one Kotlin raw string, so each Family's browser realization has its own file and
parallel work on different Families stops editing the same text.

~~~text
src/commonMain/javascript/vexlife-p1-runtime/NNN-owner.js
  -> :generateVexLifeWebP1RuntimeSource
  -> build/generated/vexlife-p1-runtime/kotlin/vexlife/web/VexLifeWebP1RuntimeSource.kt
  -> VexLifeWebP1RuntimeArtifacts.runtimeJavascript(...)
  -> vexweb.js
~~~

Permanent:

~~~text
FRAGMENT
!= SEMANTIC OWNER          Kotlin Families own meaning; fragments realize it in the browser

GENERATED vexweb.js
!= AUTHORING SOURCE        edit fragments, never build output
~~~

## Rules

- **Order is meaning.** Fragments are concatenated in filename order into one closure that shares
  one scope. Renaming a fragment can move code. Choose a number that keeps declarations before use.
- **Name the owner.** `NNN-owner.js`, lower-case words joined by `-`. Leading `//!` lines are fragment
  metadata (owner) and are not emitted.
- **Kotlin values cross by token, never by copy.**
  - `{{kotlin:EXPR}}` inserts a Kotlin expression, fully qualified, compiled inside
    `VexLifeWebP1RuntimeSource`. A renamed or removed contract value fails compilation.
    Example: `{{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.ConversationPath)}}`.
  - `{{slot:name}}` inserts a value that `VexLifeWebP1RuntimeArtifacts` computes. The assembler
    fails when a slot is missing or unused.
  - Do not write `{{kotlin:` or `{{slot:` for any other purpose.
- **Indentation is the emitted indentation.** Top-level closure statements sit at two spaces.

## Proof

| Claim | Proof |
|---|---|
| The runtime parses | `./gradlew checkVexLifeWebP1RuntimeSyntax` (`node --check` on generated `vexweb.js`) |
| A move or split changed no behavior | `vexweb.js` SHA-256 before == after (`./gradlew generateVexLifeWebP1`) |
| No hard-coded human copy | `node tools/localization-identity-audit.mjs` scans every fragment |
| Contract values still exist | compiling `commonMain` (JVM + JS) |

## Not yet

The fragments still share one closure and one `state` object (`040-shared-state.js`). Every Family
can read and write every other Family's browser state. The next step is Family-owned state slices
with small explicit interfaces, after Journey Walker browser proof exists to show that behavior is
unchanged. Many runtime tests still match output text; `docs/CULTURE.md` treats that as a last resort.
