import crypto from 'node:crypto';
import test from 'node:test';
import assert from 'node:assert/strict';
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
} from '../walks/pr790-prior-self-reasoning.mjs';

function sha256(value) {
  return crypto.createHash('sha256').update(String(value), 'utf8').digest('hex');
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
  assert.deepEqual(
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
    }),
    {
      pass:false,
      reason:'CURRENT_CORRECTION_DID_NOT_REPLACE_PRIOR_TOP_CHOICE_WITH_PRIVATE_CONTINUITY',
    },
  );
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
  assert.deepEqual(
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
    }),
    {
      pass:false,
      reason:'CURRENT_CORRECTION_DID_NOT_REPLACE_PRIOR_TOP_CHOICE_WITH_PRIVATE_CONTINUITY',
    },
  );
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
