# Releases: intentional previews, stable versions and the VexLife home

`[VXG RealForever]`

This is the process a person or an AI instance follows to publish VexLife. It is short on purpose:
every mechanical step is carried by source-owned build/workflow paths, and every page that lists
builds reads what those workflows actually published. Nothing here decides that a build is good; a
stable version records that Victor accepted a lived feature threshold.

## Fresh-instance release request

A fresh ChatGPT/worker does not need prior conversation history to service an ordinary release
request. The repository front door is:

~~~text
README.md
-> AGENTS.md
-> docs/release/RELEASES.md
~~~

For the ordinary request:

> create a release off VexLife-Prod main

the default meaning is **Preview**, unless Victor explicitly asks for Stable.

~~~text
ordinary generic request
-> observe exact current VexLife-Prod main
-> Preview version = exact first-parent main SHA
-> do not ask Victor for a version number
-> use VexRelay/VexLocalBridge Mac carriage
-> invoke tools/release/publish-pending-previews.sh
-> the queue skips already-published SHAs
-> the queue proves/builds/publishes every missing Preview SHA oldest-first
-> the queue converges Pages from newest exact main
-> consume the canonical RETURN
~~~

The worker should use the smallest current accepted carriage that invokes that Product-owned queue.
It must not substitute Local Workspace, GitHub Actions cadence, hand-authored Gradle/DMG commands, or
a second release ledger.

If every expected Preview already exists, the correct result is an observed no-op/already-current
release queue, not a fabricated new version.

Stable is intentionally not inferred:

~~~text
generic "release main"          -> Preview SHA identity
explicit "Stable release"       -> Stable route
Stable semantic version         -> explicit lived/accepted threshold
~~~

A worker may only ask Victor for a Stable semantic version when the requested effect is actually
Stable and no exact accepted version has already been supplied by current authority.

## Channels

| Channel | What it is | Made by | Tag |
|---|---|---|---|
| Pull-request proof | Exact candidate app/DMG proof. Never a public release. | Product-owned proof via local/Mac carriage; manual `mac-app-proof` workflow optional | workflow artifact only |
| Preview | A proof-gated immutable downloadable snapshot of an admitted first-parent `main` commit. | VexRelay/VexLocalBridge Mac release queue; manual hosted wrapper remains recovery/optional | `private-service-image-<sha>` prerelease |
| Stable | A feature threshold on `main` that was lived and accepted. | `release` workflow, run by hand with channel = `stable` and a version | `v<major>.<minor>.<patch>`, marked latest |

## [VexLife Prod versioning]

Release identity is projected all the way into the human Mac distribution without creating a second
installed Product identity.

~~~text
candidate
  release identity   = exact source SHA
  DMG                = VexLife-Candidate-<sha7>-macOS-AppleSilicon.dmg
  mounted volume     = VexLife Candidate <sha7>

preview
  release identity   = exact source SHA
  DMG                = VexLife-Preview-<sha7>-macOS-AppleSilicon.dmg
  mounted volume     = VexLife Preview <sha7>

stable
  release identity   = semantic version + exact source SHA
  DMG                = VexLife-<version>-macOS-AppleSilicon.dmg
  mounted volume     = VexLife <version>

all channels
  installed app      = VexLife.app
  bundle identifier  = com.vexlife.prod
~~~

The distribution name tells the person and macOS which exact delivery artifact is mounted. The
installed application remains one canonical Product so update/currentness, Home, service lifetime,
Conversation and Memory do not fork merely because two release artifacts exist.

Permanent:

~~~text
RELEASE IDENTITY
-> DISTRIBUTION IDENTITY
-> VERSIONED DMG + VERSIONED MOUNTED VOLUME

VERSIONED DISTRIBUTION != SECOND PRODUCT
VERSIONED DISTRIBUTION != SECOND HOME
VERSIONED DISTRIBUTION != SECOND SERVICE TOPOLOGY

VexLife.app + com.vexlife.prod
= canonical installed Product identity
~~~

For an update, the ordinary human route is therefore:

~~~text
download exact newer distribution
-> open its distinctly named DMG
-> drag VexLife.app to Applications
-> Replace the older VexLife.app when Finder asks
-> launch the Applications copy
-> Product Entry observes installed/running currentness
-> Update & Restart / Repair & Restart only when the observed Product state admits it
~~~

Launching a second copy directly from a mounted DMG is not the update mechanism. Distribution
versioning exists so several downloaded/mounted release artifacts remain intelligible while the
installed Product remains singular.

Migration is forward-only. Releases published before this contract remain immutable with their
historical asset/volume names; they are not renamed or rebuilt. The Pages catalog accepts both legacy
and release-identified DMG names by the exact admitted tag/distribution relationship rather
than one fixed basename or an arbitrary platform suffix. The first release formed after this v2 contract begins the versioned
distribution line.

The realized app also embeds `VexLifeProdDistributionChannel` and
`VexLifeProdDistributionIdentity` beside its exact source SHA. Those fields are diagnostic/currentness
projection only; they do not create another Product identity.

The historical preview tag name remains `private-service-image-<sha>` for compatibility with the current
release/page catalog, but a published preview or stable release carries the Product artifacts below:

- **preferred human download:** one release-identified DMG
  (`VexLife-Preview-<sha7>-macOS-AppleSilicon.dmg` or
  `VexLife-<version>-macOS-AppleSilicon.dmg`), containing the canonical `VexLife.app` plus
  an Applications shortcut;
- **recovery/predecessor carriage:** the exact private service image archive/receipt and
  source-bound bootstrap `.command`.

`VexLife.app` embeds the same exact source-bound private service image beneath its Resources and
uses the existing native Setup Journey / Product Entry owners. Packaging does not create a second
setup decision tree.

## Release-update experience and integrity witness

A release being present on GitHub is not the same as the installed Product recognizing an update.
The human outcome is an **unread, accurate update notification**, a deliberate View action leading
to that exact downloadable distribution, and disappearance of the outdated alert once the newer
canonical Product is actually serving. Opening or dismissing an alert is not installation.

| Relationship / owner | Invariant and reason | Witness |
|---|---|---|
| Build / `packaging/macos-app/release-contract.json` and `prove-mac-candidate.sh` | Candidate, Preview and Stable carry their exact distribution identity and source; staged and mounted app agree. One app identifier and one Home remain. | Mac artifact proof (requires Mac). |
| Publish / `publish-mac-release.sh` | Publish only an admitted distribution; read back canonical tag, channel, source, DMG name, reported size, checksum metadata and exact URL before reporting publication success or refreshing Pages. A held readback is not permission to republish. | `verify-release-publication.py`, fixture tests, live readback at publication. |
| Observe / `VexLifeGitHubReleaseProvider` | Accept historical unversioned DMG and exact current tag-derived DMG; reject candidate, wrong version/architecture, wrong tag URL. Read fixed public GitHub API, without credentials or Home data; complete pagination (maximum 10 pages, 8 MiB total) or retain prior observation as unavailable. | Historical wire records plus adversarial JVM tests. |
| Resolve / `VexLifeInstalledReleaseIdentity`, `VexLifeMacInstalledRelease` | For ordinary `/Applications/VexLife.app`, observe embedded channel, identity, version and serving SHA. Same-SHA Preview and Stable are distinct. No cross-channel promotion, downgrade, candidate masquerade or ambiguous legacy match; legacy absent metadata may resolve only a unique source. Noncanonical installs are not claimed by this witness. | JVM identity/projection tests; actual replacement still requires Mac witness. |
| Project / `VexLifeReleaseUpdates`, release Inbox and runtime carrier | Preserve durable acknowledgement and channel selection, serialize publication/control projection, give startup, foreground, Inbox open, online and bounded active-session opportunities. Product owns network fresh/retry cadence (12h/15min), not Vision polling. No auto-download, install or restart. | Release JVM tests and generated runtime carrier contracts. |
| Navigate / `site/assets/site.js` and Pages catalog | Default public selection remains latest Stable (or Preview before any Stable). Notification carries `?release=<tag>#download`; exact verified DMG only, including when Pages lags and the exact public tag API is available. Missing/malformed exact release stays unavailable; never silently substitute another release. | Actual public page browser pressure walk using the Product snapshot generator. |

### When and why to run

On any PR or admitted main change, `release-update-integrity` runs the same read-only Product-owned
entry point, retaining checkout SHA/tree, test XML and logs:

~~~bash
bash tools/release/prove-release-update.sh all
# bounded diagnosis only:
bash tools/release/prove-release-update.sh jvm
bash tools/release/prove-release-update.sh browser
~~~

The full witness requires Java 21, the repo Gradle wrapper, Node 24, Python 3 and an installed
Chrome/Chromium (set `VEXLIFE_CHROME` when not discovered by Journey Walker).
Browser proof and readback tests also run before the publisher's public effects. Neither the
read-only job nor browser proof runs a publishing command, uses live account credentials, or
touches Home. The manual hosted Mac wrapper is not the ordinary release cadence.

Regression provenance: distribution v2 (PR #693) introduced release-derived filenames while the
consumer still admitted only the original fixed DMG basename. Existing Stable 1.0.2 and 1.0.3
are not replaced or repaired retroactively; their reduced, actually published public wire records
and a versioned Preview record live under `src/jvmTest/resources/release/`. Keep those fixtures
independent of the reader's constants. On an intentional distribution schema change update
producer, consumer, page and witnesses together; do not weaken the real historical cases.

### Completion is scoped to the evidence

Source tests and browser checks must pass on the exact candidate, not a predecessor. Mac
candidate proof must then inspect the real staged and mounted application and deliver the
exact receipt through the existing VexRelay/VexLocalBridge carriage. A lived replacement
witness should start from an older canonical app (or an explicit channel-matched test fixture),
observe the newer publication, View its exact file, replace the app via Applications, verify
serving identity, notification currentness, existing Home/Conversation continuity and normal
startup; include same-source Preview/Stable separation. Record held/unavailable outcomes
instead of claiming a successful journey. A candidate is never itself a public update.

A future authorized release repeats source and Mac artifact gates, then verifies the real
publication record and Pages convergence. A Relay is terminal only with the existing exact
RETURN evidence and applicable review/acceptance dispositions; a green source check or
upload alone is not a terminal release or lived Stable threshold. No Stable version is inferred
from a repair, and historical release assets/tags are not rewritten by this contract.

## Current Mac trust boundary

The public Mac build is intentionally honest about what exists today:

~~~text
GitHub repository + exact release + source SHA + SHA-256
+ ad-hoc macOS bundle signature
= open-source provenance / exact release identity

Developer ID
+ Apple notarization
= NOT PRESENT
~~~

There are no paid Apple credentials in the repository or workflow. The DMG can therefore be built and
published without an Apple Developer Program membership, but macOS may require the person to
explicitly allow the app before first launch. The Apple-owned Gatekeeper alert cannot be customized
by VexLife. After a blocked launch, the download page provides a direct Privacy & Security deep-link
plus the ordinary Apple menu -> System Settings -> Privacy & Security fallback. The person still makes
the protected `Open Anyway` decision in System Settings. VexLife never clears quarantine or changes
Gatekeeper policy. The DMG carries no second executable/helper just to navigate Settings.

If a future legitimate Developer ID/notarization capability becomes available, it should extend this
same application artifact boundary; absence of that credential must not block ordinary app/DMG
formation.

## Forming the Mac artifact

The Product-owned Gradle route targets **Apple silicon on macOS 14.0 or later** and is:

~~~text
archiveVexLifeProdMacApplication
  -> archiveVexLifeProdServiceImage
  -> exact source-bound private image
  -> osacompile existing native Setup Journey as VexLife.app
  -> render the Vextreme mark through a source-owned 1024x1024 app-icon canvas
  -> replace the applet-native applet.icns with that full-canvas artwork
  -> remove osacompile's generated Assets.car / CFBundleIconName precedence
  -> embed exact private image in Contents/Resources
  -> bind bundle/source/trust metadata
  -> restore an ad-hoc bundle seal
  -> reuse the branded applet.icns as the mounted DMG volume icon
  -> project candidate/preview/stable release identity into the DMG filename + mounted volume name
  -> form + verify the exact release-identified DMG
  -> SHA-256 + release receipt
~~~

The current Vision runtime contract remains
`LOCAL_QUALIFIED_NOT_DISTRIBUTABLE / LOCAL_ONLY_NO_RELEASE`. A public app build therefore refuses
to embed that local-only Vision runtime. Vision distribution remains separately held rather than
laundered into the DMG.

For stable runs, the workflow supplies the requested semantic version as
`-PvexlifeAppVersion=<major.minor.patch>` and distribution channel `stable`. A preview uses
`0.0.0` internally, distribution channel `preview`, and remains release-identified by its exact
source SHA/release tag. Candidate proof defaults to distribution channel `candidate` and likewise
uses the exact source SHA. The bundle embeds the exact expected source SHA in every channel.
Every new first-parent commit admitted to `main` defines one source-identified Preview version.
Its Preview version is the exact Git source SHA, not an automatically invented semantic version.
The VexRelay/VexLocalBridge Mac release cycle drains any missing Preview versions through the same
Product-owned proof/publish owner. Publication still requires the full release proof to pass. Stable
`v<major>.<minor>.<patch>` remains an intentional lived/accepted threshold chosen explicitly.

## One Mac candidate-proof process

When Victor or a continuing instance asks for an exact PR/test DMG, the source-owned command is:

~~~text
bash tools/release/prove-mac-candidate.sh
~~~

Release callers pass both the semantic version and the distribution channel explicitly:

~~~text
bash tools/release/prove-mac-candidate.sh 0.1.0 stable
~~~

Ordinary PR/candidate proof takes no arguments and therefore forms the exact source-identified
`candidate` distribution.

The candidate proof requires a clean exact checkout on Apple-silicon macOS and owns the whole
non-public artifact-proof sequence:

~~~text
exact HEAD
-> candidate/preview/stable distribution identity
-> jvmTest + checkVexLifeStrings
-> archiveVexLifeProdMacApplication
-> exact canonical VexLife.app + source binding
-> release-identified DMG filename + volume-name verification
-> DMG recorded SHA verification
-> hdiutil verify
-> strict ad-hoc codesign verification
-> read-only mount
-> mounted app/source/icon/private-service-image/provider checks
-> distribution-trust contract check
-> exact DMG + Product receipt
~~~

It **does not publish** a GitHub Release, move a tag, update Pages, install the app, reset Home, choose
a model, or claim lived Product acceptance.

The existing executors now consume this one owner:

~~~text
mac-app-proof workflow
  -> prove-mac-candidate.sh

publish-mac-release.sh
  -> exact-main / channel / version admission
  -> prove-mac-candidate.sh
  -> publication only after proof
~~~

A VexLocalBridge/VexRelay host package may clone or check out one exact candidate and invoke this
script, then return its output/receipt. The package owns transport only. It must not re-author the test
ordering, Gradle formation route, DMG verification, codesign verification, or mounted-content checks.

Permanent:

~~~text
CANDIDATE PROOF != RELEASE PUBLICATION
CANDIDATE PROOF != LIVED PRODUCT ACCEPTANCE
HOST CARRIAGE != BUILD RECIPE AUTHORITY
EXACT SOURCE CHANGE != PERMISSION TO CHANGE PACKAGING TOPOLOGY
~~~

## One release process; executor chosen by current constraints

There is no required calendar schedule. Preview publication follows source integration; Stable
publication remains an intentional accepted threshold. The release meaning does not change based on
who executes it.

### VexRelay-driven Product cycle

The first formalized Preview is the durable baseline:

~~~text
baseline
13606a471543ce9d9e4fecd5fb471971b581d6db
~~~

Every first-parent `main` commit after that baseline is one expected Preview version. GitHub
Releases themselves are the consumed-edge record; there is no second release ledger.

~~~text
main merge
-> exact main SHA becomes an expected Preview version

VexRelay / VexLocalBridge Mac cycle
-> acquire exact current main
-> tools/release/publish-pending-previews.sh
-> enumerate first-parent main SHAs after baseline, oldest first
-> private-service-image-<sha> already exists? consumed / skip
-> otherwise run that SHA's own publish-mac-release.sh preview "" <sha>
-> full Product tests + Mac app/DMG proof
-> publish VexLife-Preview-<sha7>-macOS-AppleSilicon.dmg
-> continue to the next missing SHA
-> re-fetch current main after the potentially long queue drain
-> form Pages from that newest exact main in a temporary worktree
-> retry only the Pages projection if main advances during that short transaction
~~~

If Victor's Mac is off for several merges, no version identity is lost. The next admitted Relay
cycle catches up every missing main SHA. If `main` advances while a Mac proof is running, the queue
does not reinterpret the already-published cutoff; it re-grounds the final Pages projection from the
newest exact current main. A proof failure leaves only that SHA unreleased; it does not rewrite
history or manufacture success. A later fixing SHA may still prove and publish.

~~~text
MAIN SHA IDENTITY = DURABLE PREVIEW VERSION
PREVIEW RELEASE EXISTS = THAT VERSION'S RELEASE EFFECT COMPLETED
MISSING RELEASE = PENDING OR FAILED, NOT FORGOTTEN
~~~

A truly zero-touch cadence requires an admitted always-on Mac/Relay wake surface. That host wake is a
separate substrate concern; this Product source owns the deterministic queue and release effects, not
a hidden daemon installation. The ordinary current route remains VexRelay/VexLocalBridge carriage on
Victor's Mac, with no Local Workspace dependency and no GitHub Actions requirement.

Stable remains separate:

~~~text
Preview  = exact main SHA, drained by the Relay release queue
Stable   = explicit SemVer after lived acceptance
~~~

The source-owned Mac publication process is:

~~~text
tools/release/publish-mac-release.sh preview
tools/release/publish-mac-release.sh stable 0.1.0
~~~

Manual Preview and Stable publication require a clean exact current `origin/main`. Queue-driven
historical Preview publication instead binds one exact main SHA and admits it only while that SHA
remains an ancestor of current `origin/main`; this lets pending main commits retain their immutable
Preview identity. Every route runs the Product tests and forms/verifies the DMG before publication.
A queue-driven historical cutoff defers the Pages projection to `publish-pending-previews.sh`, which
refreshes once from newest current main after the queue pass. For a stable version,
`gh release create` creates the `vX.Y.Z` tag at that exact source automatically. Victor never
manually creates/moves a tag, edits a version file, builds a DMG or uploads assets.

If the GitHub Release succeeds but the following Pages publication fails, the release already exists.
Do **not** rebuild, move, or replay the release merely to repair its public catalog projection. Resume
with the read-only/site-owned recovery route:

~~~text
bash tools/site/publish-gh-pages.sh
~~~

Two executors may lawfully invoke that same source-owned process:

- **VexLocalBridge direct release host package on Victor's Mac — billing-aware primary route.**
  The human carriage is intentionally the same simple shape used by Relay-hosted work: one bounded
  package, one exact Mac command, one canonical RETURN. The inner lifecycle effect is **not** a
  `vex.relay.task/v2` RELEASE operation. VexRelay's current action catalog does not own release
  lifecycle effects; release publication stays with this Product release owner and is carried through
  a qualified direct VexLocalBridge host package. The package runs
  `tools/release/publish-mac-release.sh` rather than reproducing release semantics.
- **VexRelay / VexLocalBridge proof — pre-publication evidence when needed.** Relay may prove the
  exact source/build/artifact candidate through its admitted repository/host proof contracts without
  claiming that proof itself published the release.
- **GitHub Actions — optional manual wrapper only.** It is not the ordinary Preview cadence owner.
  **Actions → release → Run workflow** remains available only as an explicit hosted fallback/manual
  surface for Preview or Stable publication when intentionally selected.

The similar human carriage is deliberate:

~~~text
one host invocation + one canonical return
!= one shared inner effect schema

VEXRELAY_PROOF != RELEASE_LIFECYCLE_EFFECT
VEXLOCALBRIDGE_RELEASE_CARRIAGE != VEXRELAY_RELEASE_TASK
~~~

The first real Preview publication and later clean Preview publication both used the direct
VexLocalBridge host-package pattern. A canonical RETURN allowed the continuing AI instance to
observe partial publication, diagnose the initial Pages caller-working-directory failure, repair
only that held projection, and continue without making Victor interpret logs or manually reconstruct
the release state.

Every admitted first-parent `main` commit extends the expected Preview queue. VexRelay/VexLocalBridge
on the Mac drains that queue through `publish-pending-previews.sh`; the hosted workflow is not
required. Stable publication still requires an explicit semantic version and is never inferred from
a merge.

Versions follow semver while VexLife is before 1.0:

- `0.1.0 → 0.2.0`: a new accepted feature threshold;
- `0.1.0 → 0.1.1`: a fix to that accepted line.

A version that already exists is never rebuilt or moved; a correction gets a new version.

## The VexLife home (GitHub Pages)

`site/` remains the authored site source. Formation is source-owned by:

~~~text
tools/site/form-pages-site.sh
~~~

That process copies the authored site, forms `data/models.json` from the Product's model/host owners,
forms `data/releases.json` from actual GitHub Releases, and adds `.nojekyll`. The resulting directory
is the complete static site; neither GitHub Actions nor VexRelay owns alternate page meaning.

### Recommended billing-aware publication profile: gh-pages branch

The direct publication process is:

~~~text
tools/site/publish-gh-pages.sh
~~~

It requires a clean exact current `origin/main`, forms the site through the same source-owned process,
then pushes only the formed static bytes to the root of a dedicated `gh-pages` branch.

For this profile the one repository setting is:

~~~text
Settings
-> Pages
-> Build and deployment
-> Source: Deploy from a branch
-> Branch: gh-pages
-> Folder: /(root)
~~~

VexRelay can run that publication script through the current repository-operations route. A connected
provider worker with exact repository authority can also realize the equivalent `gh-pages` update
directly. GitHub may still show its internal Pages deployment run after the branch changes, but no
custom VexLife site-build workflow is required to form the bytes.

### Optional GitHub Actions publication profile

`.github/workflows/pages.yml` is retained as a **manual-only** wrapper around
`tools/site/form-pages-site.sh`. It applies only while the repository Pages source is configured as
**GitHub Actions**. It does not run on ordinary pushes/releases.

The repository can use either final Pages profile, but Pages has one active source mode at a time.
Switching executor must not fork site formation logic.

The page prefers a Mac `.dmg` when a release contains one and falls back to the predecessor
bootstrap otherwise. Public download availability is intentionally singular: once any Stable release
exists, the selector exposes only the newest Stable release. Before the first Stable exists, it exposes
only the newest Preview. Older Stable and Preview releases remain immutable GitHub Releases/provenance,
but they are not offered as current public download choices. Windows remains visibly in preparation
until a Windows realization actually exists and has real-machine proof.

Current observed setting as of 2026-11-15: **Deploy from a branch → gh-pages → /(root)**.
Victor switched the repository to this profile and the public VexLife page loaded successfully from
the formed `gh-pages` branch. Future publication should therefore update `gh-pages` through the
source-owned branch-publish route unless the repository setting is intentionally changed again.

Walkthrough screenshots remain lived evidence: `site/walkthrough/<step>.png` for the steps in
`site/data/walkthrough.json` (language, home, model, setup, ready). A step without its screenshot
says so.

## Preview update-alert acceptance checkpoint

The first Preview that contains the lived/merged Mac service-lifetime correction was published from:

~~~text
Preview B
source 7345cc2e366e918a9298f0a03c96950c9bae4ac0
tag    private-service-image-7345cc2e366e918a9298f0a03c96950c9bae4ac0
published 2026-11-18T10:53:35Z
~~~

Its GitHub prerelease and the source-owned `gh-pages` release catalog independently read back that exact
source. The immediate release-alert acceptance sequence intentionally uses a later Preview cut from a
new exact `main` source so both sides of the comparison run the current Product lifetime/release logic:

~~~text
install/open published Preview B
-> Product identifies its installed source as one published Preview
-> publish later Preview C from exact current main
-> release observer sees Preview C as the newest intentionally published Preview
-> Release Inbox projects one unread Preview update
-> collapsed Spiral host shows the update dot
-> expanded Alerts child owns the dot instead
-> View update opens the public VexLife download surface
-> install/open Preview C
-> installed Preview identity becomes current
~~~

The later Preview does not need a fabricated feature merely to change identity. A truthful source-owned
documentation/currentization change may create the next exact source cutoff; the release script still
re-runs Product tests, rebuilds the exact source-bound DMG and publishes a distinct immutable Preview.

Permanent:

~~~text
UNPUBLISHED CANDIDATE SOURCE != INSTALLED PUBLISHED PREVIEW IDENTITY
SOURCE SHA CHANGE != FEATURE CLAIM
NEWER PUBLISHED PREVIEW != AUTOMATIC INSTALL
RELEASE ALERT != RELEASE PUBLICATION AUTHORITY
VIEW UPDATE != INSTALL EFFECT
~~~

## Proof boundary

A macOS runner can prove that the exact source:

- passes the repository JVM/string checks;
- compiles the existing native AppKit setup renderer;
- forms `VexLife.app` with the exact embedded private image;
- verifies the ad-hoc bundle seal;
- forms and verifies the DMG;
- emits exact hashes/receipt.

That is **artifact proof**, not lived product completion. The remaining human/host proof after an
exact PR DMG exists is the ordinary route:

~~~text
download exact release-identified PR/Preview/Stable DMG
-> open the distinctly named DMG
-> drag the canonical VexLife.app to Applications (Replace the older app when updating)
-> explicitly allow the unsigned app if macOS requires it
-> macOS may separately confirm the bundled `java` runtime; choose Open only for the trusted exact release
-> launch
-> existing Setup Journey
-> Product CURRENT
-> real Vex turn
~~~

The repository's Mac startup integrity rule still applies: packaging PASS is not sustained-lifetime
or Conversation PASS.

<!-- [VXG RealForever][VEXLIFE-PROD][RELEASES] -->
