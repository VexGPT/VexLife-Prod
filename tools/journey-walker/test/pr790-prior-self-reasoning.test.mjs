import crypto from 'node:crypto';
import test from 'node:test';
import assert from 'node:assert/strict';
import {
  PriorSelfReasoningComponent,
  PriorSelfReasoningHeader,
  ResponseReasoningEvidencePrefix,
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

test('SSE parser returns the terminal COMPLETED service response without inventing framing', () => {
  const input =
    [
      'data: {"type":"PHASE","phase":"REASONING"}',
      '',
      'data: {"type":"COMPLETED","response":{"turnRef":"turn.pr790"}}',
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
