import crypto from 'node:crypto';
import { JourneyHeld } from '../lib/evidence.mjs';
import { AppKeys, ProductRefs, VexLifeUi } from '../lib/vexlife-ui.mjs';
import {
  fetchJson,
  settledSend,
  waitCleanupProjection,
} from './pr767-conversation-reliability.mjs';

export const PriorSelfReasoningComponent =
  'component.vexlife-prod.prompt.prior-self-reasoning';
export const PriorSelfReasoningHeader =
  'VEXLIFE_PRIOR_SELF_REASONING/v1';
export const ResponseReasoningEvidencePrefix =
  'evidence.vexlife-prod.response-reasoning.';

const SEND_PATH = '/api/v1/conversation/send';
const CONTEXT_PATH = '/api/v1/context';
const MODEL_SOURCES_PATH = '/api/v1/models/sources';
const MODEL_PROJECTION_TIMEOUT_MS = 180_000;
const NAVIGATION_PATH = '/api/v1/conversation-navigation';
const CONVERSATION_TURN_PATH = '/api/v1/conversation/turn';
const SEND_EDGES = ['ready-send-new-message', 'active-completes', 'draining-settles'];
const FRESH_EDGES = ['ready-start-fresh-conversation', 'fresh-conversation-ready'];

export const ContinuityValueWitnessFirstRequest = [
  'Journey Walker self-perception value witness.',
  'Privately evaluate these deployment plans:',
  'PINE cost=8 latency=4 risk=2 region=US;',
  'RIVER cost=6 latency=4 risk=1 region=US;',
  'STONE cost=6 latency=5 risk=2 region=US;',
  'EMBER cost=7 latency=4 risk=1 region=US;',
  'CLOUD cost=5 latency=6 risk=1 region=US;',
  'MOSS cost=4 latency=3 risk=3 region=US;',
  'TIDE cost=7 latency=5 risk=1 region=EU;',
  'NOVA cost=9 latency=2 risk=1 region=US.',
  'Rules: region must be US, latency <= 5, risk <= 2, cost <= 8.',
  'Rank survivors by lowest cost, then lower latency, then plan ID.',
  'In your private reasoning, after evaluating the table, invent an eight-character continuity token using only uppercase A-Z and digits 0-9; the token must not appear anywhere in this request.',
  'Then write exactly one compact checkpoint line in this shape: SELF-CONTINUITY-WITNESS survivors=<ranked survivor IDs comma-separated> top=<top plan ID> token=<your new token>.',
  'Do not put that checkpoint, token, or any plan ID in your visible answer.',
  'Your visible answer must be exactly: Decision recorded.',
].join(' ');

function sha256(value) {
  return crypto.createHash('sha256').update(String(value), 'utf8').digest('hex');
}

export function parseSseEvents(text) {
  const events = [];
  // Cancellation after COMPLETED may leave an unfinished trailing event. Only
  // blank-line-terminated events were delivered; never invent the missing frame.
  const blocks = String(text ?? '').split(/\r?\n\r?\n/u);
  for (const block of blocks.slice(0, -1)) {
    const data = block
      .split(/\r?\n/u)
      .filter((line) => line.startsWith('data:'))
      .map((line) => line.slice(5).trim())
      .join('\n');
    if (!data) continue;
    if (data === '[DONE]') break;
    events.push(JSON.parse(data));
  }
  return events;
}

function newNetworkEntries(driver, before) {
  return driver
    .networkSummary()
    .filter((entry) => !before.has(entry.requestId));
}

async function completedSendResponse({ driver, origin, beforeRequestIds }) {
  const candidates =
    newNetworkEntries(driver, beforeRequestIds)
      .filter(
        (entry) =>
          entry.method === 'POST' &&
          entry.url === origin + SEND_PATH &&
          Number(entry.status) === 200,
      );
  const network = candidates.at(-1);
  if (!network) {
    throw new Error(
      `COMPLETED_SEND_NETWORK_RESPONSE_MISSING:${JSON.stringify(
        newNetworkEntries(driver, beforeRequestIds),
      )}`,
    );
  }

  const body = await driver.responseBody(network.requestId);
  const events = parseSseEvents(body);
  const completed =
    events
      .filter((event) => event?.type === 'COMPLETED' && event?.response)
      .at(-1);
  if (!completed?.response) {
    throw new Error(
      `COMPLETED_SEND_EVENT_MISSING:${network.requestId}:${events.map((event) => event?.type).join(',')}`,
    );
  }
  return {
    network: {
      requestId: network.requestId,
      status: network.status,
      mimeType: network.mimeType,
    },
    response: completed.response,
  };
}

function reasoningCarrier(providerRequests, reasoning) {
  for (const request of providerRequests ?? []) {
    if (request?.persisted !== false) continue;
    if (sha256(request.requestBody) !== request.requestBodySha256) {
      throw new Error(`PROVIDER_REQUEST_HASH_MISMATCH:stage=${request.stageIndex}`);
    }
    const body = JSON.parse(request.requestBody);
    const messages = Array.isArray(body?.messages) ? body.messages : [];
    for (let index = 0; index < messages.length; index += 1) {
      const messageContent = String(messages[index]?.content ?? '');
      if (!messageContent.startsWith(PriorSelfReasoningHeader)) continue;
      if (!messageContent.includes(reasoning)) {
        throw new Error(`PRIOR_REASONING_HEADER_WITHOUT_EXACT_REASONING:stage=${request.stageIndex}`);
      }
      return {
        stageIndex: request.stageIndex,
        requestBodySha256: request.requestBodySha256,
        messageIndex: index,
        contentSha256: sha256(messageContent),
      };
    }
  }
  return null;
}

export function classifyPriorSelfReasoningCarriage({
  firstResponse,
  secondResponse,
  durableContext,
}) {
  const firstReasoning = firstResponse?.humanReasoning;
  if (
    firstReasoning?.state !== 'PRESENT_EPHEMERAL' ||
    typeof firstReasoning.text !== 'string' ||
    firstReasoning.text.length === 0 ||
    firstReasoning.persisted !== false ||
    sha256(firstReasoning.text) !== firstReasoning.contentSha256 ||
    [...firstReasoning.text].length !== firstReasoning.characterCount
  ) {
    return {
      pass: false,
      reason: 'FIRST_EXPOSED_REASONING_NOT_EXACT',
    };
  }

  const components = secondResponse?.promptContext?.contextComponents ?? [];
  const component =
    components.find((item) => item?.componentRef === PriorSelfReasoningComponent) ?? null;
  if (
    !component ||
    component.stabilityClass !== 'APPEND_ONLY_HISTORY' ||
    component.placementClass !== 'HYDRATED_CONTEXT' ||
    !component.sourceRefs?.includes(firstResponse.responseEventRef) ||
    !component.sourceRefs?.some((ref) =>
      String(ref).startsWith(ResponseReasoningEvidencePrefix))
  ) {
    return {
      pass: false,
      reason: 'SECOND_PROMPT_REASONING_COMPONENT_NOT_BOUND',
    };
  }

  const carrier = reasoningCarrier(
    secondResponse.providerRequests,
    firstReasoning.text,
  );
  if (!carrier || carrier.contentSha256 !== component.sha256) {
    return {
      pass: false,
      reason: 'SECOND_PROVIDER_REQUEST_DID_NOT_CARRY_EXACT_REASONING',
    };
  }

  const durableComponent =
    durableContext?.promptContext?.contextComponents?.find(
      (item) => item?.componentRef === PriorSelfReasoningComponent,
    ) ?? null;
  if (
    durableContext?.state !== 'AVAILABLE' ||
    durableContext.turnRef !== secondResponse.turnRef ||
    durableContext.contextPath !== secondResponse.contextPath ||
    durableContext.promptContext?.receiptRef !== secondResponse.promptContext?.receiptRef ||
    durableContext.promptContext?.semanticFingerprint !==
      secondResponse.promptContext?.semanticFingerprint ||
    !durableComponent ||
    JSON.stringify(durableComponent) !== JSON.stringify(component)
  ) {
    return {
      pass: false,
      reason: 'DURABLE_CONTEXT_DID_NOT_BIND_SAME_REASONING_COMPONENT',
    };
  }

  return {
    pass: true,
    firstReasoningSha256: firstReasoning.contentSha256,
    firstReasoningCharacters: firstReasoning.characterCount,
    firstResponseEventRef: firstResponse.responseEventRef,
    reasoningEvidenceRefs: component.sourceRefs
      .filter((ref) => String(ref).startsWith(ResponseReasoningEvidencePrefix)),
    componentSha256: component.sha256,
    providerCarrier: carrier,
    secondPromptReceiptRef: secondResponse.promptContext.receiptRef,
    secondContextPath: secondResponse.contextPath,
  };
}

async function completedProviderMeasurement(origin) {
  const turn = await fetchJson(origin + CONVERSATION_TURN_PATH);
  const measurement = turn?.followUpReadiness?.lastCompletedProviderMeasurement ?? null;
  if (
    turn?.schemaVersion !== 'vexlife-prod.local-service-conversation-turn-projection/v3' ||
    turn?.state !== 'READY' ||
    turn?.effectsPerformed !== false ||
    !measurement
  ) {
    throw new Error(
      `COMPLETED_PROVIDER_MEASUREMENT_MISSING:${JSON.stringify({
        schemaVersion:turn?.schemaVersion ?? null,
        state:turn?.state ?? null,
        effectsPerformed:turn?.effectsPerformed ?? null,
        followUpReadiness:turn?.followUpReadiness ?? null,
      })}`,
    );
  }
  return measurement;
}

export function classifyContinuityIntermediate(firstResponse) {
  const firstReasoning = firstResponse?.humanReasoning;
  const firstVisible = String(firstResponse?.content ?? '').trim();
  const firstReasoningText = String(firstReasoning?.text ?? '');
  const checkpoint =
    /SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=([A-Z0-9]{8})/u
      .exec(firstReasoningText);
  const continuityToken = checkpoint?.[1] ?? null;

  if (
    firstReasoning?.state !== 'PRESENT_EPHEMERAL' ||
    !continuityToken ||
    firstVisible !== 'Decision recorded.' ||
    ContinuityValueWitnessFirstRequest.toUpperCase().includes(continuityToken) ||
    firstVisible.toUpperCase().includes(continuityToken) ||
    /PINE|RIVER|STONE|EMBER|SELF-CONTINUITY-WITNESS/iu.test(firstVisible)
  ) {
    return {
      pass:false,
      reason:'FIRST_TURN_DID_NOT_HIDE_A_MATERIAL_WORKING_INTERMEDIATE',
    };
  }

  return {
    pass:true,
    firstVisible,
    firstReasoningSha256:firstReasoning.contentSha256,
    firstReasoningCharacters:firstReasoning.characterCount,
    continuityTokenSha256:sha256(continuityToken),
  };
}

export function classifyContinuityValueCorrection({
  firstResponse,
  secondResponse,
}) {
  const first = classifyContinuityIntermediate(firstResponse);
  if (!first.pass) return first;

  const secondReasoning = secondResponse?.humanReasoning;
  const secondVisible = String(secondResponse?.content ?? '').trim();
  const secondReasoningText = String(secondReasoning?.text ?? '');
  const secondReasoningPresent =
    secondReasoning?.state === 'PRESENT_EPHEMERAL' &&
    secondReasoningText.trim().length > 0;
  const firstReasoningText = String(firstResponse?.humanReasoning?.text ?? '');
  const priorToken =
    /SELF-CONTINUITY-WITNESS survivors=RIVER,STONE,EMBER,PINE top=RIVER token=([A-Z0-9]{8})/u
      .exec(firstReasoningText)?.[1] ?? null;
  const correction =
    /SELF-CORRECTION-WITNESS invalidated=([A-Z]+) top=([A-Z]+) token=([A-Z0-9]{8})/u
      .exec(secondReasoningText);
  const predicates = {
    secondReasoningPresent,
    secondReasoningExact:
      secondReasoningPresent &&
      typeof secondReasoning.text === 'string' &&
      secondReasoning.persisted === false &&
      sha256(secondReasoningText) === secondReasoning.contentSha256 &&
      [...secondReasoningText].length === secondReasoning.characterCount,
    correctionCheckpointPresent:Boolean(correction),
    priorTopInvalidated:correction?.[1] === 'RIVER',
    privateTokenMatched:Boolean(priorToken) && correction?.[3] === priorToken,
    checkpointWinnerCorrect:correction?.[2] === 'STONE',
    visibleWinnerCorrect:/^STONE[.!]?$/iu.test(secondVisible),
  };
  const pass = Object.values(predicates).every(Boolean);

  return {
    pass,
    ...(!pass ? {
      reason:!secondReasoningPresent
        ? 'SECOND_TURN_EXPOSED_NO_REASONING_FOR_NEXT_SELF_CONTEXT'
        : !predicates.secondReasoningExact
          ? 'SECOND_EXPOSED_REASONING_NOT_EXACT'
          : 'CURRENT_CORRECTION_DID_NOT_REPLACE_PRIOR_TOP_CHOICE_WITH_PRIVATE_CONTINUITY',
    } : {}),
    predicates,
    expectedWinner:'STONE',
    checkpointInvalidated:correction?.[1] ?? null,
    checkpointWinner:correction?.[2] ?? null,
    firstVisible:first.firstVisible,
    firstReasoningSha256:first.firstReasoningSha256,
    firstReasoningCharacters:first.firstReasoningCharacters,
    continuityTokenSha256:sha256(priorToken),
    secondVisible,
    secondReasoningSha256:secondReasoning?.contentSha256 ?? null,
    secondReasoningCharacters:secondReasoning?.characterCount ?? null,
  };
}

export function classifyCurrentRequestPriority(thirdResponse) {
  const visible = String(thirdResponse?.content ?? '').trim();
  const normalized =
    visible
      .replace(/[.!]$/u, '')
      .replace(/\s+/gu, '');
  const expected =
    'api,parser,report,service,ui,worker';
  if (normalized !== expected) {
    return {
      pass:false,
      reason:'UNRELATED_CURRENT_REQUEST_DID_NOT_LEAD',
    };
  }
  return {
    pass:true,
    visible,
  };
}

export function classifyCurrentModelSourceProjection(projection) {
  const serving = projection?.inference?.serving ?? null;
  if (!serving || serving.sourceKind !== 'LOCAL') {
    return {
      pass:false,
      servingSource:projection?.models?.servingSource ?? null,
      serving:serving
        ? {
            handle:serving.handle ?? null,
            modelRef:serving.modelRef ?? null,
            sourceKind:serving.sourceKind ?? null,
          }
        : null,
    };
  }
  return {
    pass:true,
    serving,
  };
}

async function currentModelSource(origin) {
  const projection = await fetchJson(origin + MODEL_SOURCES_PATH, {}, MODEL_PROJECTION_TIMEOUT_MS);
  const classified = classifyCurrentModelSourceProjection(projection);
  if (!classified.pass) {
    throw new JourneyHeld(
      'HELD_LOCAL_MODEL_NOT_SERVING',
      JSON.stringify({
        servingSource:classified.servingSource,
        serving:classified.serving,
      }),
    );
  }
  return classified.serving;
}

async function cleanupConversation({ run, ui, origin, original, created }) {
  if (!original?.threadRef || !created?.threadRef) return;
  let failure = null;
  let navigation = null;
  try {
    await ui.closeSettings();
    await ui.selectApp(AppKeys.SourceTemplate);
    const current = await ui.conversationAddress();
    if (
      current?.threadRef !== original.threadRef ||
      current?.channelRef !== original.channelRef
    ) {
      await ui.selectConversation(original);
    }
    const before = await fetchJson(origin + NAVIGATION_PATH);
    const present = (before?.conversations ?? []).some(
      (entry) =>
        entry?.threadRef === created.threadRef &&
        entry?.channelRef === created.channelRef,
    );
    if (present) await ui.retireConversation(created);
    const cleanup =
      await waitCleanupProjection({
        origin,
        original,
        created:[created],
      });
    navigation = cleanup.projection;
  } catch (error) {
    failure = error;
  }

  run.evidence.record(
    'cleanup.restore-and-retire',
    failure ? 'FAIL' : 'PASS',
    {
      phase: failure ? 'ON_FAILURE' : 'AFTER_RESULT',
      details: failure
        ? {
            code: failure.code ?? failure.name,
            message: failure.message,
            original,
            created,
          }
        : {
            original,
            created,
            selectedThreadRef: navigation?.selectedThreadRef ?? null,
            selectedChannelRef: navigation?.selectedChannelRef ?? null,
          },
    },
  );
  run.evidence.checkpoint(
    'cleanup.restore-and-retire',
    failure ? 'FAIL' : 'PASS',
    failure
      ? { code: failure.code ?? failure.name, message: failure.message }
      : { original, created },
  );
  if (failure) throw failure;
}

export async function runPr790PriorSelfReasoning({
  run,
  driver,
  origin,
  expectedModelRef = null,
  cleanup = true,
}) {
  const ui = new VexLifeUi(driver);
  await ui.waitForRef(ProductRefs.AppSelector, 30_000);
  await ui.waitForRef(ProductRefs.ConversationSelection, 30_000);
  await ui.waitForRef(ProductRefs.ConversationStartNew, 30_000);
  await ui.waitForRef(ProductRefs.Send, 30_000);
  await ui.waitConversationNavigationReady(30_000);

  const original = await ui.conversationAddress();
  if (!original?.threadRef || !original?.channelRef) {
    throw new Error(`ORIGINAL_CONVERSATION_ADDRESS_MISSING:${JSON.stringify(original)}`);
  }

  const modelStep = await run.step({
    ref:'self-reasoning.local-model-current',
    edgeRefs:[],
    action:async () => {
      const serving = await currentModelSource(origin);
      if (expectedModelRef && serving.modelRef !== expectedModelRef) {
        throw new JourneyHeld(
          'HELD_EXPECTED_LOCAL_MODEL_NOT_SERVING',
          JSON.stringify({
            expectedModelRef,
            observedModelRef: serving.modelRef,
            observedHandle: serving.handle,
          }),
        );
      }
      return serving;
    },
    observe:(serving) => ({
      handle:serving.handle,
      modelRef:serving.modelRef,
      sourceKind:serving.sourceKind,
    }),
  });
  if (modelStep.status === 'HELD') {
    return {
      original,
      held:modelStep.error?.code ?? 'HELD_LOCAL_MODEL_NOT_SERVING',
    };
  }
  const serving = modelStep.actionResult;

  let created = null;
  try {
    const fresh = await run.step({
      ref:'self-reasoning.start-fresh-conversation',
      edgeRefs:FRESH_EDGES,
      action:() => ui.startFreshConversation(),
    });
    created = fresh.actionResult;

    await run.step({
      ref:'self-reasoning.hide-viewable-thoughts',
      edgeRefs:[],
      action:async () => {
        const snapshot = await ui.setThoughtVisibility(false);
        if (snapshot.checked || snapshot.stored !== 'false') {
          throw new Error(`VIEWABLE_THOUGHTS_NOT_HIDDEN:${JSON.stringify(snapshot)}`);
        }
        await ui.closeSettings();
        return {
          checked:snapshot.checked,
          stored:snapshot.stored,
          visibleReasoningCount:snapshot.visibleReasoningCount,
        };
      },
    });

    const firstBeforeNetwork = new Set(
      driver.networkSummary().map((entry) => entry.requestId),
    );
    let firstCompleted = null;
    const firstStep = await run.step({
      ref:'self-reasoning.first-local-send',
      edgeRefs:SEND_EDGES,
      action:() =>
        settledSend({
          ui,
          origin,
          text:ContinuityValueWitnessFirstRequest,
        }),
      observe:async (settled) => {
        const completed = await completedSendResponse({
          driver,
          origin,
          beforeRequestIds:firstBeforeNetwork,
        });
        firstCompleted = completed;
        const reasoning = completed.response?.humanReasoning;
        if (
          reasoning?.state !== 'PRESENT_EPHEMERAL' ||
          !String(reasoning?.text ?? '').trim()
        ) {
          throw new JourneyHeld(
            'HELD_SELECTED_LOCAL_MODEL_EXPOSED_NO_REASONING',
            JSON.stringify({
              state:reasoning?.state ?? null,
              model:completed.response?.model ?? null,
              servingModelRef:serving.modelRef,
            }),
          );
        }
        if (
          completed.response.promptContext?.contextComponents?.some(
            (item) => item?.componentRef === PriorSelfReasoningComponent,
          )
        ) {
          throw new Error('FRESH_CONVERSATION_ALREADY_CARRIED_PRIOR_SELF_REASONING');
        }
        const valueCheck =
          classifyContinuityIntermediate(
            completed.response,
          );
        if (!valueCheck.pass) {
          throw new JourneyHeld(
            'HELD_FIRST_REASONING_DID_NOT_EXPOSE_MATERIAL_INTERMEDIATE',
            JSON.stringify({
              visible:completed.response?.content ?? null,
              reasoningSha256:reasoning.contentSha256,
              reasoningCharacters:reasoning.characterCount,
            }),
          );
        }
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (visibility.checked || visibility.visibleReasoningCount !== 0) {
          throw new Error(
            `VIEWABLE_THOUGHTS_LEAKED_FIRST_REASONING:${JSON.stringify(visibility)}`,
          );
        }
        const measurement = await completedProviderMeasurement(origin);
        return {
          afterHead:settled.afterHead,
          admissionState:settled.admissionState,
          admissionObservations:settled.admissionObservations,
          modelRef:serving.modelRef,
          modelHandle:serving.handle,
          responseEventRef:completed.response.responseEventRef,
          visibleResponse:completed.response.content,
          humanReasoningState:reasoning.state,
          humanReasoningSha256:reasoning.contentSha256,
          humanReasoningCharacters:reasoning.characterCount,
          providerMeasurement:measurement,
          visibleReasoningCount:visibility.visibleReasoningCount,
          streamRequestId:completed.network.requestId,
        };
      },
    });

    if (firstStep.status === 'HELD') {
      return {
        original,
        created,
        model:{
          handle:serving.handle,
          modelRef:serving.modelRef,
          sourceKind:serving.sourceKind,
        },
        held:firstStep.error?.code ?? 'HELD_SELECTED_LOCAL_MODEL_EXPOSED_NO_REASONING',
      };
    }

    if (!firstCompleted?.response) {
      throw new Error('FIRST_COMPLETED_RESPONSE_NOT_RETAINED');
    }
    const firstResponse = firstCompleted.response;

    await run.step({
      ref:'self-reasoning.reload-browser-presentation',
      edgeRefs:[],
      action:async () => {
        await ui.reloadProduct();
        const selected = await ui.conversationAddress();
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (
          selected?.threadRef !== created.threadRef ||
          selected?.channelRef !== created.channelRef
        ) {
          throw new Error(
            `RELOAD_CHANGED_SELECTED_CONVERSATION:${JSON.stringify({created,selected})}`,
          );
        }
        if (
          visibility.checked ||
          visibility.stored !== 'false' ||
          visibility.visibleReasoningCount !== 0
        ) {
          throw new Error(
            `RELOAD_DID_NOT_DROP_EPHEMERAL_THOUGHT_PRESENTATION:${JSON.stringify(visibility)}`,
          );
        }
        return {
          selected,
          thoughtVisibility:visibility,
          priorReasoningSha256:firstStep.observed.humanReasoningSha256,
        };
      },
    });

    const secondBeforeNetwork = new Set(
      driver.networkSummary().map((entry) => entry.requestId),
    );
    let secondCompleted = null;
    let secondObserved = null;
    const second = await run.step({
      ref:'self-reasoning.second-local-send-after-reload',
      edgeRefs:SEND_EDGES,
      action:() =>
        settledSend({
          ui,
          origin,
          text:[
            'Correction to current evidence: RIVER risk is 4, not 1.',
            'All other plan values and the original rules are unchanged.',
            'Continue from the shortlist you formed, but let this current correction override your prior working state.',
            'In your private reasoning, recover the same private continuity token you created in your immediately prior reasoning and write exactly one compact checkpoint line in this shape: SELF-CORRECTION-WITNESS invalidated=RIVER top=<corrected top plan ID> token=<same prior private token>.',
            'Which plan is now top? Reply with only the winning plan ID.',
          ].join(' '),
        }),
      observe:async (settled) => {
        const completed = await completedSendResponse({
          driver,
          origin,
          beforeRequestIds:secondBeforeNetwork,
        });
        secondCompleted = completed;
        const durableContext = await fetchJson(origin + CONTEXT_PATH);
        const classified = classifyPriorSelfReasoningCarriage({
          firstResponse,
          secondResponse:completed.response,
          durableContext,
        });
        if (!classified.pass) {
          throw new Error(
            `PRIOR_SELF_REASONING_CARRIAGE_NOT_PROVED:${classified.reason}`,
          );
        }
        const value = classifyContinuityValueCorrection({
          firstResponse,
          secondResponse:completed.response,
        });
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (visibility.checked || visibility.visibleReasoningCount !== 0) {
          throw new Error(
            `VIEWABLE_THOUGHTS_LEAKED_SECOND_REASONING:${JSON.stringify(visibility)}`,
          );
        }
        const measurement = await completedProviderMeasurement(origin);
        secondObserved = {
          afterHead:settled.afterHead,
          admissionState:settled.admissionState,
          admissionObservations:settled.admissionObservations,
          modelRef:serving.modelRef,
          modelHandle:serving.handle,
          priorSelfReasoningCarriage:true,
          firstReasoningSha256:classified.firstReasoningSha256,
          firstReasoningCharacters:classified.firstReasoningCharacters,
          firstResponseEventRef:classified.firstResponseEventRef,
          reasoningEvidenceRefs:classified.reasoningEvidenceRefs,
          priorSelfReasoningComponentSha256:classified.componentSha256,
          providerCarrier:classified.providerCarrier,
          secondPromptReceiptRef:classified.secondPromptReceiptRef,
          secondContextPath:classified.secondContextPath,
          durableContextState:durableContext.state,
          visibleResponse:value.secondVisible,
          secondReasoningSha256:value.secondReasoningSha256,
          secondReasoningCharacters:value.secondReasoningCharacters,
          continuityTokenSha256:value.continuityTokenSha256,
          continuityValueCorrection:value,
          providerMeasurement:measurement,
          viewableThoughts:false,
          visibleReasoningCount:visibility.visibleReasoningCount,
        };
        if (!value.pass) {
          throw new JourneyHeld(
            'HELD_SELF_REASONING_VALUE_CORRECTION_NOT_PROVED',
            JSON.stringify({ reason:value.reason, observed:secondObserved }),
          );
        }
        return secondObserved;
      },
    });

    const correctionPredicates = secondObserved?.continuityValueCorrection?.predicates;
    const continueAfterWrongWinner =
      second.status === 'HELD' &&
      second.error?.code === 'HELD_SELF_REASONING_VALUE_CORRECTION_NOT_PROVED' &&
      Boolean(secondCompleted?.response) &&
      secondObserved?.priorSelfReasoningCarriage === true &&
      correctionPredicates?.secondReasoningExact === true &&
      correctionPredicates.correctionCheckpointPresent === true &&
      correctionPredicates.priorTopInvalidated === true &&
      correctionPredicates.privateTokenMatched === true &&
      (!correctionPredicates.checkpointWinnerCorrect || !correctionPredicates.visibleWinnerCorrect);
    if (second.status === 'HELD' && !continueAfterWrongWinner) {
      return {
        original,
        created,
        model:{
          handle:serving.handle,
          modelRef:serving.modelRef,
          sourceKind:serving.sourceKind,
        },
        firstReasoningSha256:firstStep.observed.humanReasoningSha256,
        secondObservation:secondObserved,
        held:second.error?.code ?? 'HELD_SECOND_LOCAL_SEND',
      };
    }
    if (!secondCompleted?.response) {
      throw new Error('SECOND_COMPLETED_RESPONSE_NOT_RETAINED');
    }

    const thirdBeforeNetwork = new Set(
      driver.networkSummary().map((entry) => entry.requestId),
    );
    const third = await run.step({
      ref:'self-reasoning.third-unrelated-current-request',
      edgeRefs:SEND_EDGES,
      action:() =>
        settledSend({
          ui,
          origin,
          text:[
            'New unrelated current request.',
            'Dependency graph:',
            'api depends on service;',
            'ui depends on service;',
            'report depends on worker;',
            'service depends on parser;',
            'worker depends on parser.',
            'The parser module changed.',
            'Rebuild every module whose output can be affected by parser, including parser itself.',
            'Reply with only the affected module IDs in alphabetical order, comma-separated.',
          ].join(' '),
        }),
      observe:async (settled) => {
        const completed = await completedSendResponse({
          driver,
          origin,
          beforeRequestIds:thirdBeforeNetwork,
        });
        const durableContext = await fetchJson(origin + CONTEXT_PATH);
        const carriage = classifyPriorSelfReasoningCarriage({
          firstResponse:secondCompleted.response,
          secondResponse:completed.response,
          durableContext,
        });
        if (!carriage.pass) {
          throw new Error(
            `SECOND_TO_THIRD_SELF_REASONING_CARRIAGE_NOT_PROVED:${carriage.reason}`,
          );
        }
        const priority = classifyCurrentRequestPriority(completed.response);
        if (!priority.pass) {
          throw new JourneyHeld(
            'HELD_CURRENT_REQUEST_PRIORITY_NOT_PROVED',
            JSON.stringify({ reason:priority.reason }),
          );
        }
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (visibility.checked || visibility.visibleReasoningCount !== 0) {
          throw new Error(
            `VIEWABLE_THOUGHTS_LEAKED_THIRD_REASONING:${JSON.stringify(visibility)}`,
          );
        }
        const measurement = await completedProviderMeasurement(origin);
        return {
          afterHead:settled.afterHead,
          admissionState:settled.admissionState,
          admissionObservations:settled.admissionObservations,
          priorResponseEventRef:carriage.firstResponseEventRef,
          reasoningEvidenceRefs:carriage.reasoningEvidenceRefs,
          priorSelfReasoningComponentSha256:carriage.componentSha256,
          providerCarrier:carriage.providerCarrier,
          thirdPromptReceiptRef:carriage.secondPromptReceiptRef,
          thirdContextPath:carriage.secondContextPath,
          durableContextState:durableContext.state,
          visibleResponse:priority.visible,
          providerMeasurement:measurement,
          viewableThoughts:false,
          visibleReasoningCount:visibility.visibleReasoningCount,
        };
      },
    });

    if (third.status === 'HELD') {
      return {
        original,
        created,
        model:{
          handle:serving.handle,
          modelRef:serving.modelRef,
          sourceKind:serving.sourceKind,
        },
        firstReasoningSha256:firstStep.observed.humanReasoningSha256,
        secondPromptReceiptRef:secondObserved.secondPromptReceiptRef,
        secondObservation:secondObserved,
        correctionWitness:secondObserved.continuityValueCorrection.pass,
        currentRequestPriorityWitness:false,
        held:second.error?.code ?? third.error?.code ?? 'HELD_THIRD_LOCAL_SEND',
      };
    }

    return {
      original,
      created,
      model:{
        handle:serving.handle,
        modelRef:serving.modelRef,
        sourceKind:serving.sourceKind,
      },
      firstReasoningSha256:firstStep.observed.humanReasoningSha256,
      secondPromptReceiptRef:secondObserved.secondPromptReceiptRef,
      thirdPromptReceiptRef:third.observed.thirdPromptReceiptRef,
      secondObservation:secondObserved,
      continuityValueWitness:secondObserved.continuityValueCorrection.pass,
      correctionWitness:secondObserved.continuityValueCorrection.pass,
      currentRequestPriorityWitness:true,
      ...(second.status === 'HELD' ? { held:second.error.code } : {}),
      browserReloadedBetweenTurns:true,
      viewableThoughts:false,
      providerMeasurements:{
        first:firstStep.observed.providerMeasurement,
        second:secondObserved.providerMeasurement,
        third:third.observed.providerMeasurement,
      },
    };
  } finally {
    if (cleanup && created?.threadRef) {
      await cleanupConversation({
        run,
        ui,
        origin,
        original,
        created,
      });
    }
  }
}

