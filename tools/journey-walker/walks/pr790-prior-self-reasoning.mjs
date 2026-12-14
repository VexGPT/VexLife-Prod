import crypto from 'node:crypto';
import { JourneyHeld } from '../lib/evidence.mjs';
import { AppKeys, ProductRefs, VexLifeUi } from '../lib/vexlife-ui.mjs';
import { fetchJson, settledSend } from './pr767-conversation-reliability.mjs';

export const PriorSelfReasoningComponent =
  'component.vexlife-prod.prompt.prior-self-reasoning';
export const PriorSelfReasoningHeader =
  'VEXLIFE_PRIOR_SELF_REASONING/v1';
export const ResponseReasoningEvidencePrefix =
  'evidence.vexlife-prod.response-reasoning.';

const SEND_PATH = '/api/v1/conversation/send';
const CONTEXT_PATH = '/api/v1/context';
const MODEL_SOURCES_PATH = '/api/v1/models/sources';
const NAVIGATION_PATH = '/api/v1/conversation-navigation';
const SEND_EDGES = ['ready-send-new-message', 'active-completes', 'draining-settles'];
const FRESH_EDGES = ['ready-start-fresh-conversation', 'fresh-conversation-ready'];

function sha256(value) {
  return crypto.createHash('sha256').update(String(value), 'utf8').digest('hex');
}

export function parseSseEvents(text) {
  const events = [];
  for (const block of String(text ?? '').split(/\r?\n\r?\n/u)) {
    const data = block
      .split(/\r?\n/u)
      .filter((line) => line.startsWith('data:'))
      .map((line) => line.slice(5).trim())
      .join('\n');
    if (!data) continue;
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

async function currentModelSource(origin) {
  const projection = await fetchJson(origin + MODEL_SOURCES_PATH);
  const serving = (projection?.rows ?? []).find((row) => row?.serving) ?? null;
  if (!serving || serving.sourceKind !== 'LOCAL') {
    throw new JourneyHeld(
      'HELD_LOCAL_MODEL_NOT_SERVING',
      JSON.stringify({
        servingSource: projection?.servingSource ?? null,
        serving: serving
          ? {
              handle: serving.handle ?? null,
              modelRef: serving.modelRef ?? null,
              sourceKind: serving.sourceKind ?? null,
            }
          : null,
      }),
    );
  }
  return serving;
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
    navigation = await fetchJson(origin + NAVIGATION_PATH);
    const residue = (navigation?.conversations ?? []).some(
      (entry) =>
        entry?.threadRef === created.threadRef &&
        entry?.channelRef === created.channelRef,
    );
    if (
      residue ||
      navigation?.selectedThreadRef !== original.threadRef ||
      navigation?.selectedChannelRef !== original.channelRef
    ) {
      throw new Error(
        `PR790_CLEANUP_DID_NOT_CONVERGE:${JSON.stringify({
          original,
          created,
          selectedThreadRef: navigation?.selectedThreadRef ?? null,
          selectedChannelRef: navigation?.selectedChannelRef ?? null,
          residue,
        })}`,
      );
    }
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
          text:
            'Journey Walker self-perception witness. Think carefully about whether a blue triangle and a green circle are the same shape and color, then answer with one concise sentence.',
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
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (visibility.checked || visibility.visibleReasoningCount !== 0) {
          throw new Error(
            `VIEWABLE_THOUGHTS_LEAKED_FIRST_REASONING:${JSON.stringify(visibility)}`,
          );
        }
        return {
          afterHead:settled.afterHead,
          modelRef:serving.modelRef,
          modelHandle:serving.handle,
          responseEventRef:completed.response.responseEventRef,
          humanReasoningState:reasoning.state,
          humanReasoningSha256:reasoning.contentSha256,
          humanReasoningCharacters:reasoning.characterCount,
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
    const second = await run.step({
      ref:'self-reasoning.second-local-send-after-reload',
      edgeRefs:SEND_EDGES,
      action:() =>
        settledSend({
          ui,
          origin,
          text:
            'Journey Walker continuation witness. Answer the present question: what is two plus two? Keep the answer concise.',
        }),
      observe:async (settled) => {
        const completed = await completedSendResponse({
          driver,
          origin,
          beforeRequestIds:secondBeforeNetwork,
        });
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
        const visibility = await ui.thoughtVisibilitySnapshot();
        if (visibility.checked || visibility.visibleReasoningCount !== 0) {
          throw new Error(
            `VIEWABLE_THOUGHTS_LEAKED_SECOND_REASONING:${JSON.stringify(visibility)}`,
          );
        }
        return {
          afterHead:settled.afterHead,
          modelRef:serving.modelRef,
          modelHandle:serving.handle,
          firstReasoningSha256:classified.firstReasoningSha256,
          firstReasoningCharacters:classified.firstReasoningCharacters,
          firstResponseEventRef:classified.firstResponseEventRef,
          reasoningEvidenceRefs:classified.reasoningEvidenceRefs,
          priorSelfReasoningComponentSha256:classified.componentSha256,
          providerCarrier:classified.providerCarrier,
          secondPromptReceiptRef:classified.secondPromptReceiptRef,
          secondContextPath:classified.secondContextPath,
          durableContextState:durableContext.state,
          viewableThoughts:false,
          visibleReasoningCount:visibility.visibleReasoningCount,
        };
      },
    });

    if (second.status === 'HELD') {
      return {
        original,
        created,
        model:{
          handle:serving.handle,
          modelRef:serving.modelRef,
          sourceKind:serving.sourceKind,
        },
        firstReasoningSha256:firstStep.observed.humanReasoningSha256,
        held:second.error?.code ?? 'HELD_SECOND_LOCAL_SEND',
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
      secondPromptReceiptRef:second.observed.secondPromptReceiptRef,
      browserReloadedBetweenTurns:true,
      viewableThoughts:false,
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
