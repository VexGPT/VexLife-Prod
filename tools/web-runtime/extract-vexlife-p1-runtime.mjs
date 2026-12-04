#!/usr/bin/env node
/**
 * One-shot, re-runnable move of the VexLife P1 browser runtime out of the Kotlin raw string in
 * VexLifeWebP1RuntimeArtifacts.kt into owner-named JavaScript fragments.
 *
 * Why a script instead of a hand edit: several open PRs edit the embedded JavaScript. The move is
 * therefore re-formed on the latest main at merge time instead of being rebased by hand. Every
 * boundary is an exact anchor line, not a line number; a missing or ambiguous anchor stops the run.
 *
 * Proof contract (see src/commonMain/javascript/vexlife-p1-runtime/README.md): after this script, generateVexLifeWebP1 must
 * emit a vexweb.js byte-identical to the pre-move build.
 *
 * Run from the VexLife-Prod repository root:
 *   node tools/web-runtime/extract-vexlife-p1-runtime.mjs
 */
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const kotlinFile = path.join(root, 'src/commonMain/kotlin/vexlife/web/VexLifeWebP1RuntimeArtifacts.kt');
const fragmentDirectory = path.join(root, 'src/commonMain/javascript/vexlife-p1-runtime');

// Closure indentation after the original `.trimIndent()`: the raw string body sat at 12 columns,
// so every top-level closure statement is at 2 columns in the emitted vexweb.js.
const RAW_STRING_MARGIN = 12;
const TOP_LEVEL = '  ';

// [file, owner, anchor] — the fragment starts at the top-level line beginning with `anchor`
// (plus any comment lines directly above it). Order is the closure's statement order and is
// therefore part of the runtime's meaning; filenames sort in exactly this order.
const FRAGMENTS = [
  ['000-runtime-entry.js', 'VexLifeWebP1RuntimeArtifacts closure entry + VexWebProjectionConvergenceRelay', null],
  ['010-service-contract.js', 'VexLifeProdServiceContract (paths, headers, codes)', 'const service = Object.freeze({'],
  ['020-family-contracts.js', 'Family contract projections: partner providers, apps, browser, Conversation Turn, Attachment Draft, Local Sources, Workspace Effects/Checks/Runs, Voice Input', 'const partnerProviders = '],
  ['030-ui-elements.js', 'VexLifeWebP1ExperienceMarkup element bindings', 'const byId = '],
  ['040-shared-state.js', 'Shared browser state for every Family (one object; Family-owned slices are a follow-up)', 'const state = {'],
  ['050-vex-labs-support.js', 'Vex Labs (Context Profiles) draft helpers', 'const vexLabsProfileBudgetFieldRef = '],
  ['060-voice-input.js', 'VexLifeVoiceInputFamily + VexLifeLocalAsrModelsFamily dictation', 'const dictation = {'],
  ['070-quick-actions.js', 'Quick actions configuration', 'const quickActionSvg = '],
  ['080-service-transport.js', 'Local Product service transport (fetch, event stream, notify)', 'const readJson = async'],
  ['090-presentation-preferences.js', 'Thought visibility + theme presentation preferences', 'const THOUGHT_VISIBILITY_KEY = '],
  ['100-speech.js', 'Speech output (system voices + local Kokoro)', 'const SPEECH_SETTINGS = '],
  ['110-language.js', 'Reply/screen language selection', 'const LANGUAGE_FLAGS = '],
  ['120-release-alerts.js', 'VexLifeReleaseInboxFamily', 'const releaseAlertControl = async'],
  ['130-quick-actions-render.js', 'Quick actions rendering', 'const renderQuickActions = () =>'],
  ['140-memory-vision-render.js', 'Memory + Vision rendering', 'const renderMemory = () =>'],
  ['150-companion-status-and-browser-frame.js', 'Companion status + browser frame / page context', 'const setCompanionStatus = '],
  ['160-conversation-process.js', 'Conversation live process, reasoning viewports, reach', 'const SCROLL_END_EPSILON = '],
  ['170-text-presentation.js', 'Markdown + text presentation', 'const markdownElement = '],
  ['180-conversation-timeline.js', 'Conversation timeline nodes, sent resources, live turn, ticket', 'const sentResourceHeaders = '],
  ['190-private-mode.js', 'VexLifePrivateModeFamily', 'const isPrivate = () =>'],
  ['200-apps.js', 'Workspace apps + source templates', 'const inSourceTemplate = '],
  ['210-conversation-navigation.js', 'VexLifeConversationNavigationFamily + archives', 'const conversationAddressKey = '],
  ['220-context-presentation.js', 'Vex Context presentation helpers + Context Profile rendering', 'const shortIdentity = '],
  ['230-vex-labs-render.js', 'Vex Labs rendering', 'const renderVexLabs = () =>'],
  ['240-vex-context-render.js', 'Vex Context rendering', 'const renderVexContext = () =>'],
  ['250-context-profile-controls.js', 'Context Profile + Vex Labs loads and controls', 'const loadContextProfiles = async'],
  ['260-composer.js', 'Composer, attachments rendering, active Conversation controller', 'const chooseApp = '],
  ['270-local-sources-and-workspace.js', 'VexLifeLocalSourcesFamily + Workspace Effects/Checks/Runs Families', 'const setMeter = '],
  ['280-settings.js', 'Settings rendering', 'const renderSettings = () =>'],
  ['290-render-root.js', 'Root render + currentness loads', 'const renderConversationNavigation = () =>'],
  ['300-workspace-strings.js', 'Keyed workspace strings', 'const workspaceText = '],
  ['310-diagnostics.js', 'VexLifeDiagnosticsFamily', 'const reportFact = '],
  ['320-models-and-partners.js', 'VexLifeModelsFamily + partner API connections', 'const gibText = '],
  ['330-local-asr.js', 'VexLifeLocalAsrModelsFamily', 'const localAsrSelectionValue = '],
  ['340-memory-vision-load.js', 'Memory + Vision loads', 'const loadMemory = async'],
  ['350-conversation-turn.js', 'VexLifeConversationTurnFamily + send presentation convergence', 'const conversationRenderIdentity = '],
  ['360-attachment-draft-load.js', 'VexLifeAttachmentDraftFamily load', 'const loadAttachmentDraft = async'],
  ['370-conversation-controls.js', 'Conversation Navigation, Title, Retirement, Historical Reach controls', 'const applyConversationNavigationProjection = ('],
  ['380-conversation-window.js', 'Conversation window + DOM recycling', 'const conversationWindowAddressKey = '],
  ['390-send.js', 'Context load + canonical Send', 'const loadContext = async'],
  ['400-layout-and-inspector.js', 'Draft sizing, Browser/Companion split, inspector', 'const sizeDraft = () =>'],
  ['410-startup-and-header-wiring.js', 'Startup + header/private wiring', 'loadThoughtVisibility();'],
  ['420-context-profile-and-labs-wiring.js', 'Context Profile + Vex Labs wiring', 'const markContextProfileDirty = '],
  ['430-browser-frame-wiring.js', 'Browser frame + Vision wiring', "window.addEventListener('message',"],
  ['440-speech-wiring.js', 'Speech wiring', 'loadSpeechSettings();'],
  ['450-conversation-and-companion-wiring.js', 'Keyboard, companion mode, Conversation choice, Local Sources, context share wiring', "document.addEventListener('keydown',"],
  ['460-attachments-and-composer-wiring.js', 'Attachment Draft + composer wiring', 'const applyAttachmentControl = async'],
  ['470-timeline-wiring.js', 'Timeline scroll/selection wiring', "ui.timeline.addEventListener('scroll',"],
  ['475-layout-wiring.js', 'Inspector, thought visibility, seam, resize, visibility wiring', "ui.ticketView.addEventListener('click',"],
  ['480-voice-asr-models-diagnostics-wiring.js', 'Voice Input, Local ASR, Models, Diagnostics wiring', 'observeVoiceInputCapability();'],
  ['490-startup-load-and-observation.js', 'Initial loads + remaining observation cadence', 'void Promise.all(['],
];

const fail = (message) => {
  console.error(`extract-vexlife-p1-runtime: ${message}`);
  process.exit(1);
};

const source = fs.readFileSync(kotlinFile, 'utf8');
if (fs.existsSync(fragmentDirectory) && fs.readdirSync(fragmentDirectory).length > 0) {
  fail(`${path.relative(root, fragmentDirectory)} already holds fragments; the move has already run`);
}

// 1. The raw string returned by runtimeJavascript(...).
const functionStart = source.indexOf('private fun runtimeJavascript(');
if (functionStart < 0) fail('runtimeJavascript(...) not found');
const returnMarker = 'return """';
const returnStart = source.indexOf(returnMarker, functionStart);
if (returnStart < 0) fail('raw-string return not found');
const templateStart = returnStart + returnMarker.length;
const templateEnd = source.indexOf('"""', templateStart);
if (templateEnd < 0) fail('raw-string end not found');
const template = source.slice(templateStart, templateEnd);

// 2. Kotlin imports, so static interpolations can name their owner fully qualified.
const imports = new Map();
for (const match of source.matchAll(/^import ([\w.]+)$/gm)) {
  imports.set(match[1].split('.').pop(), match[1]);
}
const qualify = (expression) =>
  expression.replace(/(?<![.\w])([A-Z]\w*)/g, (name) => imports.get(name) ?? name);

// 3. Locals of runtimeJavascript(...) that the template interpolates become named slots.
const functionPrefix = source.slice(functionStart, returnStart);
const locals = new Set([...functionPrefix.matchAll(/\b(?:val|fun) (\w+)/g)].map((match) => match[1]));
locals.add('presentationSourceSha');
const slotValues = new Map(); // slot name -> Kotlin expression supplying it
const slotFor = (expression) => {
  if (/^\w+$/.test(expression) && locals.has(expression)) {
    slotValues.set(expression, expression);
    return `{{slot:${expression}}}`;
  }
  if (expression === 'jsNullable(presentationSourceSha)') {
    slotValues.set('presentationSourceSha', expression);
    return '{{slot:presentationSourceSha}}';
  }
  const identifiers = expression.match(/(?<![.\w])[a-z]\w*/g) ?? [];
  const local = identifiers.find((identifier) => identifier !== 'jsString' && locals.has(identifier));
  if (local) fail(`interpolation needs a named slot: \${${expression}}`);
  return `{{kotlin:${qualify(expression)}}}`;
};

// 4. Rewrite Kotlin interpolations to fragment tokens, in one left-to-right pass.
let tokenized = '';
let interpolationCount = 0;
for (let index = 0; index < template.length; ) {
  const dollar = template.indexOf('$', index);
  if (dollar < 0) {
    tokenized += template.slice(index);
    break;
  }
  tokenized += template.slice(index, dollar);
  if (template[dollar + 1] === '{') {
    let depth = 0;
    let end = dollar + 1;
    for (; end < template.length; end++) {
      if (template[end] === '{') depth++;
      else if (template[end] === '}' && --depth === 0) break;
    }
    tokenized += slotFor(template.slice(dollar + 2, end));
    interpolationCount++;
    index = end + 1;
  } else if (/[A-Za-z_]/.test(template[dollar + 1] ?? '')) {
    const name = /^[A-Za-z_]\w*/.exec(template.slice(dollar + 1))[0];
    tokenized += slotFor(name);
    interpolationCount++;
    index = dollar + 1 + name.length;
  } else {
    tokenized += '$';
    index = dollar + 1;
  }
}
if (tokenized.includes('{{') && (tokenized.match(/\{\{(kotlin|slot):/g) ?? []).length !== interpolationCount) {
  fail('template already contained "{{"; token markers would be ambiguous');
}

// 5. Reproduce `.trimIndent()` at the raw string's margin. The convergence relay line is the only
//    line below the margin: it is a multi-line slot whose value is re-indented in Kotlin.
const rawLines = tokenized.split('\n');
if (rawLines[0] !== '' || rawLines[rawLines.length - 1].trim() !== '') {
  fail('raw string no longer starts and ends with blank lines');
}
const bodyLines = rawLines.slice(1, -1).map((line) => {
  if (line === '{{slot:projectionConvergenceRuntime}}') return line;
  if (line.trim() === '') return line.slice(RAW_STRING_MARGIN);
  if (!line.startsWith(' '.repeat(RAW_STRING_MARGIN))) fail(`line below the raw-string margin: ${line}`);
  return line.slice(RAW_STRING_MARGIN);
});

// 6. Cut at anchors.
const isComment = (line) => line.startsWith(`${TOP_LEVEL}//`);
const starts = FRAGMENTS.map(([file, , anchor]) => {
  if (anchor === null) return 0;
  const hits = bodyLines.flatMap((line, index) =>
    line.startsWith(TOP_LEVEL + anchor) && line[TOP_LEVEL.length] !== ' ' ? [index] : [],
  );
  if (hits.length !== 1) fail(`${file}: anchor "${anchor}" matched ${hits.length} top-level lines`);
  let start = hits[0];
  while (start > 0 && isComment(bodyLines[start - 1])) start--;
  return start;
});
for (let index = 1; index < starts.length; index++) {
  if (starts[index] <= starts[index - 1]) fail(`${FRAGMENTS[index][0]} starts before ${FRAGMENTS[index - 1][0]}`);
}

// 7. Write fragments. Leading `//!` lines are fragment metadata; the generator strips them.
fs.mkdirSync(fragmentDirectory, { recursive: true });
FRAGMENTS.forEach(([file, owner], index) => {
  const body = bodyLines.slice(starts[index], starts[index + 1] ?? bodyLines.length);
  const header = [
    `//! Owner: ${owner}`,
    '//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.',
  ];
  fs.writeFileSync(path.join(fragmentDirectory, file), [...header, ...body].join('\n') + '\n');
});

// 8. Rewrite the Kotlin owner: assemble from the generated source instead of the raw string.
const slotLines = [...slotValues.entries()]
  .sort(([left], [right]) => left.localeCompare(right))
  .map(([name, expression]) =>
    expression === 'authoredBrowserShare'
      ? `                "${name}" to ${expression}.toString(),`
      : `                "${name}" to ${expression},`,
  );
const assembly = [
  'return VexLifeWebP1RuntimeSource.assemble(',
  '            jsString = this::jsString,',
  '            slots =',
  '                mapOf(',
  ...slotLines.map((line) => '    ' + line),
  '                ),',
  '        )',
].join('\n');
let rewritten = source.slice(0, returnStart) + assembly + source.slice(templateEnd + 3);

const convergenceIndent = /(val projectionConvergenceRuntime =[\s\S]*?\.prependIndent\(\s*)"( {14})"/;
if (!convergenceIndent.test(rewritten)) fail('projectionConvergenceRuntime indentation not found');
rewritten = rewritten.replace(convergenceIndent, '$1"  "');

const trimmedCall = /runtimeJavascript\(\s*presentationSourceSha,\s*\)\.trimIndent\(\) \+\s*"\\n",/;
if (!trimmedCall.test(rewritten)) fail('generate(...) no longer trims the runtime raw string');
rewritten = rewritten.replace(trimmedCall, 'runtimeJavascript(presentationSourceSha),');

// Imports now used only inside fragments are dropped from the Kotlin owner.
rewritten = rewritten.replace(/^import ([\w.]+)\n/gm, (line, fqn) => {
  const name = fqn.split('.').pop();
  const rest = rewritten.replace(/^import .*$/gm, '');
  return new RegExp(`(?<![\\w.])${name}(?!\\w)`).test(rest) ? line : '';
});

fs.writeFileSync(kotlinFile, rewritten);
console.log(
  `moved ${bodyLines.length} lines into ${FRAGMENTS.length} fragments; ` +
    `${interpolationCount} interpolations -> ${slotValues.size} slots + ${interpolationCount - [...tokenized.matchAll(/\{\{slot:/g)].length} compile-checked Kotlin values`,
);
