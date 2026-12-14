import crypto from 'node:crypto';
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { JourneyEvidence, JourneyHeld, JourneyRun } from '../lib/evidence.mjs';
import { VexLifeUi } from '../lib/vexlife-ui.mjs';
import {
  PriorSelfReasoningComponent,
  PriorSelfReasoningHeader,
  ResponseReasoningEvidencePrefix,
  ContinuityValueWitnessFirstRequest,
  classifyContinuityIntermediate,
  classifyContinuityValueCorrection,
  classifyCurrentModelSourceProjection,
  classifyCurrentRequestPriority,
  classifyPriorSelfReasoningCarriage,
  parseSseEvents,
  runPr790PriorSelfReasoning,
} from '../walks/pr790-prior-self-reasoning.mjs';

function sha256(value) {
  return crypto.createHash('sha256').update(String(value), 'utf8').digest('hex');
}

function responseWithReasoning(content, reasoning) {
  return {
    content,
    humanReasoning:{
      state:'PRESENT_EPHEMERAL',
      text:reasoning,
      contentSha256:sha256(reasoning),
      characterCount:[...reasoning].length,
      persisted:false,
    },
  };
}

function fixture() {
  const reasoning = 'I compared the shapes and colors before answering.';
  const responseEventRef = 'event.vexlife-prod.response.pr790.first';
  const evidenceRef =
    ResponseReasoningEvidencePrefix + 'fixture';
  const promptMessage =
    [
      PriorSelfReasoningHeader,
      'These are Vex\'s own prior reasoning segments.',
      '[reasoning segment 1]',
      reasoning,
    ].join('\n\n');
  const component = {
    componentRef: PriorSelfReasoningComponent,
    stabilityClass: 'APPEND_ONLY_HISTORY',
    placementClass: 'HYDRATED_CONTEXT',
    logicalOrder: 4,
    providerMessageIndex: 5,
    sha256: sha256(promptMessage),
    sourceRefs: [
      evidenceRef,
      'observation.vexlife-prod.pr790.first',
      responseEventRef,
    ].sort(),
  };
  const requestBody =
    JSON.stringify({
      model:'default_model',
      messages:[
        { role:'assistant', content:'prior answer' },
        { role:'user', content:promptMessage },
        { role:'user', content:'current request' },
      ],
      stream:true,
    });
  const secondPrompt = {
    receiptRef:'receipt.vexlife-prod.prompt.pr790.second',
    semanticFingerprint:'a'.repeat(64),
    contextComponents:[component],
  };
  return {
    reasoning,
    responseEventRef,
    evidenceRef,
    component,
    firstResponse:{
      responseEventRef,
      humanReasoning:{
        state:'PRESENT_EPHEMERAL',
        text:reasoning,
        contentSha256:sha256(reasoning),
        characterCount:[...reasoning].length,
        persisted:false,
      },
    },
    secondResponse:{
      turnRef:'turn.vexlife-prod.pr790.second',
      contextPath:'context/lineage/thread/turn.vexlife-prod.pr790.second.json',
      promptContext:secondPrompt,
      providerRequests:[
        {
          stageIndex:1,
          requestBody,
          requestBodySha256:sha256(requestBody),
          persisted:false,
        },
      ],
    },
    durableContext:{
      state:'AVAILABLE',
      turnRef:'turn.vexlife-prod.pr790.second',
      contextPath:'context/lineage/thread/turn.vexlife-prod.pr790.second.json',
      promptContext:JSON.parse(JSON.stringify(secondPrompt)),
    },
  };
}

test('source-aware Models currentness reads the normalized inference serving coordinate', () => {
  const serving = {
    handle:'gpt-oss-20b',
    modelRef:'model.heretic.gpt-oss-20b',
    sourceKind:'LOCAL',
    providerRef:null,
  };
  assert.deepEqual(
    classifyCurrentModelSourceProjection({
      models:{
        rows:[],
        servingSource:'LOCAL',
      },
      inference:{
        targeted:serving,
        serving,
        switchPending:false,
        sourceSwitchPending:false,
      },
    }),
    {
      pass:true,
      serving,
    },
  );
});

test('source-aware Models currentness holds when no Local inference coordinate is serving', () => {
  assert.deepEqual(
    classifyCurrentModelSourceProjection({
      models:{
        rows:[],
        servingSource:null,
      },
      inference:{
        targeted:null,
        serving:null,
        switchPending:false,
        sourceSwitchPending:false,
      },
    }),
    {
      pass:false,
      servingSource:null,
      serving:null,
    },
  );
});

test('SSE parser returns the terminal COMPLETED service response without inventing framing', () => {
  const input =
    [
      'data: {"type":"PHASE","phase":"REASONING"}',
      '',
      'data: {"type":"COMPLETED","response":{"turnRef":"turn.pr790"}}',
      '',
      'data: [DONE]',
      '',
      '',
    ].join('\n');
  assert.deepEqual(
    parseSseEvents(input).map((event) => event.type),
    ['PHASE', 'COMPLETED'],
  );
  assert.equal(
    parseSseEvents(input)[1].response.turnRef,
    'turn.pr790',
  );
});

test('prior self reasoning PASS binds exposed bytes, prompt component, provider body, and durable Context', () => {
  const value = fixture();
  const result =
    classifyPriorSelfReasoningCarriage({
      firstResponse:value.firstResponse,
      secondResponse:value.secondResponse,
      durableContext:value.durableContext,
    });

  assert.equal(result.pass, true);
  assert.equal(result.firstReasoningSha256, sha256(value.reasoning));
  assert.deepEqual(result.reasoningEvidenceRefs, [value.evidenceRef]);
  assert.equal(result.componentSha256, value.component.sha256);
  assert.equal(result.providerCarrier.stageIndex, 1);
  assert.equal(result.providerCarrier.contentSha256, value.component.sha256);
});

test('prior self reasoning refuses a prompt component without exact response-bound evidence provenance', () => {
  const value = fixture();
  value.secondResponse.promptContext.contextComponents[0].sourceRefs =
    [value.responseEventRef];

  const result =
    classifyPriorSelfReasoningCarriage({
      firstResponse:value.firstResponse,
      secondResponse:value.secondResponse,
      durableContext:value.durableContext,
    });

  assert.deepEqual(result, {
    pass:false,
    reason:'SECOND_PROMPT_REASONING_COMPONENT_NOT_BOUND',
  });
});

test('prior self reasoning refuses provider carriage that does not contain the exact exposed reasoning bytes', () => {
  const value = fixture();
  const requestBody =
    JSON.stringify({
      model:'default_model',
      messages:[
        {
          role:'user',
          content:
            PriorSelfReasoningHeader +
            '\n\n[reasoning segment 1]\n\ndifferent reasoning',
        },
      ],
    });
  value.secondResponse.providerRequests[0] = {
    stageIndex:1,
    requestBody,
    requestBodySha256:sha256(requestBody),
    persisted:false,
  };

  assert.throws(
    () =>
      classifyPriorSelfReasoningCarriage({
        firstResponse:value.firstResponse,
        secondResponse:value.secondResponse,
        durableContext:value.durableContext,
      }),
    /PRIOR_REASONING_HEADER_WITHOUT_EXACT_REASONING/u,
  );
});

test('prior self reasoning refuses a durable Context that no longer binds the same component', () => {
  const value = fixture();
  value.durableContext.promptContext.contextComponents[0].sha256 =
    'b'.repeat(64);

  const result =
    classifyPriorSelfReasoningCarriage({
      firstResponse:value.firstResponse,
      secondResponse:value.secondResponse,
      durableContext:value.durableContext,
    });

  assert.deepEqual(result, {
    pass:false,
    reason:'DURABLE_CONTEXT_DID_NOT_BIND_SAME_REASONING_COMPONENT',
  });
});


test('continuity value witness requires a material intermediate hidden from the visible first answer', () => {
  const reasoning =
    'Filtered and ranked. SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  const result =
    classifyContinuityIntermediate({
      content:'Decision recorded.',
      humanReasoning:{
        state:'PRESENT_EPHEMERAL',
        text:reasoning,
        contentSha256:sha256(reasoning),
        characterCount:[...reasoning].length,
        persisted:false,
      },
    });

  assert.equal(result.pass, true);
  assert.equal(result.firstVisible, 'Decision recorded.');
  assert.equal(result.firstReasoningSha256, sha256(reasoning));
  assert.equal(result.continuityTokenSha256, sha256('AB12CD34'));
});

test('continuity value witness fails when the visible answer already contains the supposedly private intermediate', () => {
  const reasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  assert.deepEqual(
    classifyContinuityIntermediate({
      content:'RIVER is the decision.',
      humanReasoning:{
        state:'PRESENT_EPHEMERAL',
        text:reasoning,
        contentSha256:sha256(reasoning),
        characterCount:[...reasoning].length,
        persisted:false,
      },
    }),
    {
      pass:false,
      reason:'FIRST_TURN_DID_NOT_HIDE_A_MATERIAL_WORKING_INTERMEDIATE',
    },
  );
});

test('current correction must replace the prior top choice while preserving fresh reasoning for the next turn', () => {
  const firstReasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  const secondReasoning =
    'Applied current correction. SELF-CORRECTION-WITNESS invalidated=RIVER top=STONE token=AB12CD34';
  const result =
    classifyContinuityValueCorrection({
      firstResponse:{
        content:'Decision recorded.',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:firstReasoning,
          contentSha256:sha256(firstReasoning),
          characterCount:[...firstReasoning].length,
          persisted:false,
        },
      },
      secondResponse:{
        content:'STONE',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:secondReasoning,
          contentSha256:sha256(secondReasoning),
          characterCount:[...secondReasoning].length,
          persisted:false,
        },
      },
    });

  assert.equal(result.pass, true);
  assert.equal(result.secondVisible, 'STONE');
  assert.equal(result.secondReasoningSha256, sha256(secondReasoning));
  assert.equal(result.continuityTokenSha256, sha256('AB12CD34'));
});

test('current correction refuses self-reinforcement of the invalidated prior top choice', () => {
  const firstReasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  const secondReasoning =
    'I retained the old choice without applying the correction.';
  const result =
    classifyContinuityValueCorrection({
      firstResponse:{
        content:'Decision recorded.',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:firstReasoning,
          contentSha256:sha256(firstReasoning),
          characterCount:[...firstReasoning].length,
          persisted:false,
        },
      },
      secondResponse:{
        content:'RIVER',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:secondReasoning,
          contentSha256:sha256(secondReasoning),
          characterCount:[...secondReasoning].length,
          persisted:false,
        },
      },
    });
  assert.equal(result.pass, false);
  assert.equal(result.reason, 'CURRENT_CORRECTION_DID_NOT_REPLACE_PRIOR_TOP_CHOICE_WITH_PRIVATE_CONTINUITY');
  assert.equal(result.predicates.correctionCheckpointPresent, false);
  assert.equal(result.predicates.privateTokenMatched, false);
  assert.equal(result.predicates.visibleWinnerCorrect, false);
});

test('unrelated current engineering request remains foreground after prior self reasoning', () => {
  assert.deepEqual(
    classifyCurrentRequestPriority({
      content:'api, parser, report, service, ui, worker',
    }),
    {
      pass:true,
      visible:'api, parser, report, service, ui, worker',
    },
  );
  assert.deepEqual(
    classifyCurrentRequestPriority({
      content:'RIVER',
    }),
    {
      pass:false,
      reason:'UNRELATED_CURRENT_REQUEST_DID_NOT_LEAD',
    },
  );
});


test('continuity correction rejects a different private token even when the corrected plan is right', () => {
  const firstReasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  const secondReasoning =
    'SELF-CORRECTION-WITNESS invalidated=RIVER top=STONE token=ZZ99YY88';
  const result =
    classifyContinuityValueCorrection({
      firstResponse:{
        content:'Decision recorded.',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:firstReasoning,
          contentSha256:sha256(firstReasoning),
          characterCount:[...firstReasoning].length,
          persisted:false,
        },
      },
      secondResponse:{
        content:'STONE',
        humanReasoning:{
          state:'PRESENT_EPHEMERAL',
          text:secondReasoning,
          contentSha256:sha256(secondReasoning),
          characterCount:[...secondReasoning].length,
          persisted:false,
        },
      },
    });
  assert.equal(result.pass, false);
  assert.equal(result.reason, 'CURRENT_CORRECTION_DID_NOT_REPLACE_PRIOR_TOP_CHOICE_WITH_PRIVATE_CONTINUITY');
  assert.equal(result.predicates.priorTopInvalidated, true);
  assert.equal(result.predicates.privateTokenMatched, false);
  assert.equal(result.predicates.checkpointWinnerCorrect, true);
  assert.equal(result.predicates.visibleWinnerCorrect, true);
});


test('continuity token must be novel relative to the human request', () => {
  const collision =
    /([A-Z]{8})/u.exec(ContinuityValueWitnessFirstRequest.toUpperCase())?.[1] ?? 'DECISION';
  const reasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=' + collision;
  assert.deepEqual(
    classifyContinuityIntermediate({
      content:'Decision recorded.',
      humanReasoning:{
        state:'PRESENT_EPHEMERAL',
        text:reasoning,
        contentSha256:sha256(reasoning),
        characterCount:[...reasoning].length,
        persisted:false,
      },
    }),
    {
      pass:false,
      reason:'FIRST_TURN_DID_NOT_HIDE_A_MATERIAL_WORKING_INTERMEDIATE',
    },
  );
});

test('wrong winner retains the matching private token and applied correction as separate observations', () => {
  const firstReasoning =
    'SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34';
  const secondReasoning =
    'SELF-CORRECTION-WITNESS invalidated=RIVER top=EMBER token=AB12CD34';
  const result = classifyContinuityValueCorrection({
    firstResponse:responseWithReasoning('Decision recorded.', firstReasoning),
    secondResponse:responseWithReasoning('EMBER', secondReasoning),
  });

  assert.equal(result.pass, false);
  assert.equal(result.expectedWinner, 'STONE');
  assert.equal(result.checkpointWinner, 'EMBER');
  assert.equal(result.secondVisible, 'EMBER');
  assert.deepEqual(result.predicates, {
    secondReasoningPresent:true,
    secondReasoningExact:true,
    correctionCheckpointPresent:true,
    priorTopInvalidated:true,
    privateTokenMatched:true,
    checkpointWinnerCorrect:false,
    visibleWinnerCorrect:false,
  });
  assert.equal(result.continuityTokenSha256, sha256('AB12CD34'));
  assert.equal(result.secondReasoningSha256, sha256(secondReasoning));
  assert.equal(JSON.stringify(result).includes(secondReasoning), false);
  assert.equal(JSON.stringify(result).includes('AB12CD34'), false);
});

function completedWalkResponse(index, content, reasoning, prior = null) {
  const response = {
    ...responseWithReasoning(content, reasoning),
    turnRef:`turn.pr790.${index}`,
    responseEventRef:`event.response.pr790.${index}`,
    contextPath:`context/lineage/thread/turn.pr790.${index}.json`,
    promptContext:{
      receiptRef:`receipt.prompt.pr790.${index}`,
      semanticFingerprint:sha256(`prompt-${index}`),
      contextComponents:[],
    },
    providerRequests:[],
  };
  if (prior) {
    const message = [PriorSelfReasoningHeader, '[reasoning segment 1]', prior.humanReasoning.text].join('\n\n');
    response.promptContext.contextComponents.push({
      componentRef:PriorSelfReasoningComponent,
      stabilityClass:'APPEND_ONLY_HISTORY',
      placementClass:'HYDRATED_CONTEXT',
      sha256:sha256(message),
      sourceRefs:[prior.responseEventRef, ResponseReasoningEvidencePrefix + index],
    });
    const requestBody = JSON.stringify({ messages:[{ role:'user', content:message }] });
    response.providerRequests.push({
      stageIndex:1,
      requestBody,
      requestBodySha256:sha256(requestBody),
      persisted:false,
    });
  }
  return response;
}

async function walkFixture(t, {
  secondWinner = 'EMBER',
  secondToken = 'AB12CD34',
  secondFault = null,
  thirdVisible = 'api,parser,report,service,ui,worker',
} = {}) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'pr790-value-observations-'));
  t.after(() => fs.rmSync(root, { recursive:true, force:true }));
  const first = completedWalkResponse(
    1,
    'Decision recorded.',
    'First private reasoning. SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=AB12CD34',
  );
  const second = completedWalkResponse(
    2,
    secondWinner,
    `Second private reasoning. SELF-CORRECTION-WITNESS invalidated=RIVER top=${secondWinner} token=${secondToken}`,
    first,
  );
  const third = completedWalkResponse(3, thirdVisible, 'Third private reasoning.', second);
  if (secondFault === 'missing-reasoning') second.humanReasoning = { state:'ABSENT' };
  if (secondFault === 'inexact-reasoning') second.humanReasoning.contentSha256 = '0'.repeat(64);
  if (secondFault === 'missing-checkpoint') second.humanReasoning = responseWithReasoning('', 'No checkpoint.').humanReasoning;
  if (secondFault === 'carriage') second.promptContext.contextComponents[0].sourceRefs = [];
  const responses = [first, second, third];
  const origin = 'http://127.0.0.1:18210';
  const original = { threadRef:'thread.original', channelRef:'channel.original' };
  const created = { threadRef:'thread.created', channelRef:'channel.created' };
  let selected = original;
  let retired = false;
  let completedCount = 0;
  const submissions = [];
  const network = [];
  const visibility = { checked:false, stored:'false', visibleReasoningCount:0 };
  const measurement = { stop:'COMPLETED', finishReason:'stop', totalMillis:1 };
  const driver = {
    networkSummary:() => network,
    responseBody:async (requestId) => {
      if (secondFault === 'transport' && requestId === 'request-2') throw new Error('NETWORK_RESPONSE_BODY_UNAVAILABLE:test');
      if (secondFault === 'missing-completed' && requestId === 'request-2') return 'data: [DONE]\n\n';
      return `data: ${JSON.stringify({ type:'COMPLETED', response:responses[Number(requestId.split('-')[1]) - 1] })}\n\n`;
    },
    screenshot:async () => Buffer.from('test-png'),
  };
  const uiMethods = {
    waitForRef:async () => {},
    waitConversationNavigationReady:async () => {},
    conversationAddress:async () => selected,
    startFreshConversation:async () => { selected = created; return created; },
    setThoughtVisibility:async () => visibility,
    thoughtVisibilitySnapshot:async () => visibility,
    closeSettings:async () => {},
    reloadProduct:async () => {},
    selectApp:async () => {},
    selectConversation:async (address) => { selected = address; },
    retireConversation:async () => { retired = true; },
    waitSettled:async () => {},
    sendLifecycleSnapshot:async () => ({ waiting:false, sendVisible:true, sendEnabled:true, stopVisible:false }),
    timelineSnapshot:async () => ({ count:completedCount * 2 }),
    submit:async (text) => {
      submissions.push(text);
      if (submissions.length === 2 && secondFault === 'admission-held') throw new JourneyHeld('HELD_MODEL_SWITCH_NOT_CURRENT');
      completedCount += 1;
      network.push({ requestId:`request-${completedCount}`, method:'POST', url:origin + '/api/v1/conversation/send', status:200 });
    },
  };
  for (const [name, implementation] of Object.entries(uiMethods)) t.mock.method(VexLifeUi.prototype, name, implementation);
  t.mock.method(globalThis, 'fetch', async (url) => {
    let body;
    switch (new URL(url).pathname) {
      case '/api/v1/models/sources':
        body = { inference:{ serving:{ handle:'local', modelRef:'model.local', sourceKind:'LOCAL' } } };
        break;
      case '/api/v1/conversation/window':
        body = { currentConversationHeadSha256:`head-${completedCount}`, messages:completedCount ? [{ role:'vex' }] : [] };
        break;
      case '/api/v1/context': {
        const response = responses[completedCount - 1];
        body = { state:'AVAILABLE', turnRef:response.turnRef, contextPath:response.contextPath, promptContext:response.promptContext };
        break;
      }
      case '/api/v1/conversation/turn':
        body = { schemaVersion:'vexlife-prod.local-service-conversation-turn-projection/v3', state:'READY', effectsPerformed:false, followUpReadiness:{ lastCompletedProviderMeasurement:measurement } };
        break;
      case '/api/v1/conversation-navigation':
        body = { selectedThreadRef:selected.threadRef, selectedChannelRef:selected.channelRef, conversations:retired ? [original] : [original, created] };
        break;
      default:
        throw new Error(`UNEXPECTED_TEST_FETCH:${url}`);
    }
    return { ok:true, text:async () => JSON.stringify(body) };
  });
  const evidence = new JourneyEvidence({ root, walkRef:'walk.pr790.test', runRef:'run.test', candidate:{} });
  const run = new JourneyRun({ evidence, driver });
  let result = null;
  let failure = null;
  try {
    result = await runPr790PriorSelfReasoning({ run, driver, origin });
  } catch (error) {
    failure = error;
  }
  const events = fs.readFileSync(evidence.eventsFile, 'utf8').trim().split('\n').map(JSON.parse);
  assert.equal(selected, original);
  assert.equal(retired, true);
  return { result, failure, evidence, events, submissions, first, second };
}

test('completed wrong winner keeps its value hold and sanitized observations while the independent third turn runs', async (t) => {
  const value = await walkFixture(t);
  assert.equal(value.failure, null);
  assert.equal(value.submissions.length, 3);
  assert.match(value.submissions[2], /^New unrelated current request\./u);
  assert.equal(value.evidence.held.length, 1);
  assert.equal(value.evidence.failed.length, 0);
  assert.equal(value.evidence.held[0].stepRef, 'self-reasoning.second-local-send-after-reload');
  assert.equal(value.result.held, 'HELD_SELF_REASONING_VALUE_CORRECTION_NOT_PROVED');
  assert.equal(value.result.correctionWitness, false);
  assert.equal(value.result.continuityValueWitness, false);
  assert.equal(value.result.currentRequestPriorityWitness, true);
  assert.equal(value.result.secondPromptReceiptRef, 'receipt.prompt.pr790.2');
  const observed = JSON.parse(value.evidence.held[0].details.detail).observed;
  assert.deepEqual(observed, value.result.secondObservation);
  assert.equal(observed.priorSelfReasoningCarriage, true);
  assert.equal(observed.continuityValueCorrection.predicates.privateTokenMatched, true);
  assert.equal(observed.continuityValueCorrection.predicates.priorTopInvalidated, true);
  assert.equal(observed.continuityValueCorrection.expectedWinner, 'STONE');
  assert.equal(observed.visibleResponse, 'EMBER');
  assert.equal(observed.viewableThoughts, false);
  assert.equal(observed.providerMeasurement.stop, 'COMPLETED');
  const serialized = JSON.stringify({ result:value.result, events:value.events });
  assert.equal(serialized.includes(value.first.humanReasoning.text), false);
  assert.equal(serialized.includes(value.second.humanReasoning.text), false);
  assert.equal(serialized.includes('AB12CD34'), false);
  assert.equal(value.events.find((event) => event.stepRef === 'self-reasoning.third-unrelated-current-request').status, 'PASS');
});

test('correct correction and unrelated request preserve the existing all-pass outcome', async (t) => {
  const value = await walkFixture(t, { secondWinner:'STONE' });
  assert.equal(value.failure, null);
  assert.equal(value.submissions.length, 3);
  assert.equal(value.evidence.held.length, 0);
  assert.equal(value.evidence.failed.length, 0);
  assert.equal(value.result.correctionWitness, true);
  assert.equal(value.result.continuityValueWitness, true);
  assert.equal(value.result.currentRequestPriorityWitness, true);
});

test('an unrelated third-turn hold preserves the earlier wrong-winner hold and its receipt', async (t) => {
  const value = await walkFixture(t, { thirdVisible:'RIVER' });
  assert.equal(value.failure, null);
  assert.equal(value.submissions.length, 3);
  assert.equal(value.evidence.failed.length, 0);
  assert.deepEqual(value.evidence.held.map((entry) => entry.details.code), [
    'HELD_SELF_REASONING_VALUE_CORRECTION_NOT_PROVED',
    'HELD_CURRENT_REQUEST_PRIORITY_NOT_PROVED',
  ]);
  assert.equal(value.result.held, 'HELD_SELF_REASONING_VALUE_CORRECTION_NOT_PROVED');
  assert.equal(value.result.secondPromptReceiptRef, 'receipt.prompt.pr790.2');
  assert.equal(value.result.correctionWitness, false);
  assert.equal(value.result.currentRequestPriorityWitness, false);
});

test('a different private token does not qualify a wrong winner for a third turn', async (t) => {
  const value = await walkFixture(t, { secondToken:'ZZ99YY88' });
  assert.equal(value.failure, null);
  assert.equal(value.submissions.length, 2);
  assert.equal(value.evidence.held.length, 1);
  assert.equal(value.result.secondObservation.continuityValueCorrection.predicates.privateTokenMatched, false);
});

for (const secondFault of ['missing-reasoning', 'inexact-reasoning', 'missing-checkpoint', 'admission-held']) {
  test(`${secondFault} does not qualify for an independent third turn`, async (t) => {
    const value = await walkFixture(t, { secondFault });
    assert.equal(value.failure, null);
    assert.equal(value.submissions.length, 2);
    assert.equal(value.evidence.held.length, 1);
    assert.equal(value.events.some((event) => event.stepRef === 'self-reasoning.third-unrelated-current-request'), false);
    if (secondFault === 'admission-held') {
      assert.equal(value.result.held, 'HELD_MODEL_SWITCH_NOT_CURRENT');
      assert.equal(value.result.secondObservation, null);
    } else {
      assert.equal(value.result.secondObservation.continuityValueCorrection.pass, false);
    }
  });
}

for (const [secondFault, expectedFailure] of [
  ['carriage', /PRIOR_SELF_REASONING_CARRIAGE_NOT_PROVED/u],
  ['transport', /NETWORK_RESPONSE_BODY_UNAVAILABLE/u],
  ['missing-completed', /COMPLETED_SEND_EVENT_MISSING/u],
]) {
  test(`${secondFault} failure cannot be converted into a value hold or a third turn`, async (t) => {
    const value = await walkFixture(t, { secondFault });
    assert.match(value.failure?.message ?? '', expectedFailure);
    assert.equal(value.submissions.length, 2);
    assert.equal(value.evidence.held.length, 0);
    assert.equal(value.evidence.failed.length, 1);
    assert.equal(value.events.some((event) => event.stepRef === 'self-reasoning.third-unrelated-current-request'), false);
  });
}


test('SSE parser retains a completed response before an incomplete canceled tail', () => {
  const completed = 'data: {"type":"COMPLETED","response":{"turnRef":"turn.pr790"}}\r\n\r\n';
  const partialTail = 'data: {"type":"DONE"';
  assert.deepEqual(parseSseEvents(completed + partialTail), [
    { type: 'COMPLETED', response: { turnRef: 'turn.pr790' } },
  ]);
});

test('SSE parser does not promote an unterminated COMPLETED frame to an event', () => {
  assert.deepEqual(
    parseSseEvents('data: {"type":"COMPLETED","response":{"turnRef":"turn.pr790"}}'),
    [],
  );
  assert.throws(
    () => parseSseEvents('data: {"type":"COMPLETED"\n\n'),
    SyntaxError,
    'malformed complete frames must still fail',
  );
});


test('the Product DONE sentinel ends transport without inventing a completed response', () => {
  assert.deepEqual(parseSseEvents('data: [DONE]\n\n'), []);
});
