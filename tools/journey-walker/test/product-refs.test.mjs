import test from 'node:test';
import assert from 'node:assert/strict';
import { AppKeys, ProductRefs, VexLifeUi } from '../lib/vexlife-ui.mjs';
import { classifyCleanupProjection } from '../walks/pr767-conversation-reliability.mjs';

test('patient-zero authored selectors are Product semantic refs, not visible copy', () => {
  for (const ref of Object.values(ProductRefs)) {
    assert.match(ref, /^element\.vexlife-workspace\.[a-z0-9.-]+$/u);
  }
  assert.equal(ProductRefs.Send, 'element.vexlife-workspace.companion.conversation.send');
  assert.equal(ProductRefs.DiagnosticsExport, 'element.vexlife-workspace.companion.settings.diagnostics.export');
  assert.equal(ProductRefs.ThoughtVisibility, 'element.vexlife-workspace.companion.settings.thought-visibility');
  assert.equal(ProductRefs.ContextProfilePortability, 'element.vexlife-workspace.browser.vex-context.profile.portability');
});

test('workspace app keys remain source-owned wire identities', () => {
  assert.deepEqual(AppKeys, {
    SourceTemplate:'source-template',
    Archives:'archives',
    VexContext:'vex-context',
    Browser:'browser',
  });
});


test('workspace readiness waits for semantic Product identity after generic document load', async () => {
  const calls = [];
  const driver = {
    wait: async (expression, options) => {
      calls.push({ expression, options });
      return true;
    },
    evaluate: async () => ({
      found: true,
      tag: 'SELECT',
      id: 'app-selector',
      ref: ProductRefs.AppSelector,
    }),
  };
  const ui = new VexLifeUi(driver);
  const result = await ui.waitForRef(ProductRefs.AppSelector, 30_000);
  assert.equal(result.ref, ProductRefs.AppSelector);
  assert.equal(calls.length, 1);
  assert.match(calls[0].expression, /data-vex-ref/u);
  assert.equal(calls[0].options.timeoutMs, 30_000);
  assert.equal(calls[0].options.label, `Product ref ${ProductRefs.AppSelector}`);
});


test('pending Send identity is read from Product event-ref, not a presentation CSS role class', async () => {
  let expression = '';
  const driver = {
    evaluate: async (value) => {
      expression = value;
      return {
        waiting: true,
        pendingAttemptEventRef: 'presentation.pending.send.123',
        sendVisible: true,
        sendEnabled: true,
        stopVisible: false,
        stopEnabled: false,
      };
    },
  };
  const ui = new VexLifeUi(driver);
  const snapshot = await ui.sendLifecycleSnapshot();
  assert.equal(snapshot.pendingAttemptEventRef, 'presentation.pending.send.123');
  assert.match(expression, /\.message\[data-event-ref\^="presentation\.pending\."\]/u);
  assert.doesNotMatch(expression, /message-human/u);
  assert.doesNotMatch(expression, /message-you/u);
});


test('settled Conversation does not require Send enabled when the draft is empty', async () => {
  let expression = '';
  const driver = {
    wait: async (value, options) => {
      expression = value;
      assert.equal(options.label, 'Conversation presentation settled');
      return true;
    },
  };
  const ui = new VexLifeUi(driver);
  await ui.waitSettled(1_000);
  assert.match(expression, /stop\.hidden === true/u);
  assert.match(expression, /!document\.querySelector\('#timeline \.message\.waiting'\)/u);
  assert.match(expression, /send\.hidden === false/u);
  assert.doesNotMatch(expression, /send\.disabled === false/u);
});


test('Conversation navigation waits for Product control readiness, not selected option alone', async () => {
  let expression = '';
  const driver = {
    wait: async (value, options) => {
      expression = value;
      assert.equal(options.label, 'Conversation navigation ready');
      return true;
    },
  };
  const ui = new VexLifeUi(driver);
  await ui.waitConversationNavigationReady(30_000);
  assert.match(expression, /select\.disabled === false/u);
  assert.match(expression, /aria-busy/u);
  assert.match(expression, /!== 'true'/u);
});


test('Conversation navigation readiness requires one projected selected address', async () => {
  let expression = '';
  const driver = {
    wait: async (value, options) => {
      expression = value;
      assert.equal(options.label, 'Conversation navigation ready');
      return true;
    },
  };
  const ui = new VexLifeUi(driver);
  await ui.waitConversationNavigationReady(30_000);
  assert.match(expression, /navigation\.hidden === false/u);
  assert.match(expression, /selected\?\.dataset\.threadRef/u);
  assert.match(expression, /selected\?\.dataset\.channelRef/u);
  assert.match(expression, /select\.disabled === false/u);
  assert.match(expression, /aria-busy/u);
});


test('Archives conversation selection waits for navigation ready before and after the switch', async () => {
  const calls = [];
  const driver = {
    evaluate: async () => true,
    wait: async (_expression, options) => {
      calls.push(`driver:${options.label}`);
      return true;
    },
  };
  const ui = new VexLifeUi(driver);
  ui.selectApp = async (appKey) => {
    calls.push(`app:${appKey}`);
  };
  ui.waitConversationNavigationReady = async () => {
    calls.push('navigation-ready');
    return true;
  };

  await ui.selectArchiveConversation({
    threadRef:'thread.self-development.conversation.test-a',
    channelRef:'channel.self-development.companion.test-a',
  });

  assert.deepEqual(calls, [
    'app:archives',
    'navigation-ready',
    'driver:Archives select thread.self-development.conversation.test-a',
    'navigation-ready',
  ]);
});


test('cleanup PASS requires original selected and all run-owned Conversations absent', () => {
  const original = {
    threadRef:'thread.self-development.conversation.original',
    channelRef:'channel.self-development.companion.original',
  };
  const created = [
    {
      threadRef:'thread.self-development.conversation.a',
      channelRef:'channel.self-development.companion.a',
    },
    {
      threadRef:'thread.self-development.conversation.b',
      channelRef:'channel.self-development.companion.b',
    },
  ];

  assert.deepEqual(
    classifyCleanupProjection({
      original,
      created,
      projection:{
        selectedThreadRef:original.threadRef,
        selectedChannelRef:original.channelRef,
        conversations:[
          {
            threadRef:original.threadRef,
            channelRef:original.channelRef,
          },
        ],
      },
    }),
    {
      selectedExact:true,
      remainingRunOwned:[],
      pass:true,
    },
  );

  const residue = classifyCleanupProjection({
    original,
    created,
    projection:{
      selectedThreadRef:original.threadRef,
      selectedChannelRef:original.channelRef,
      conversations:[
        {
          threadRef:original.threadRef,
          channelRef:original.channelRef,
        },
        created[1],
      ],
    },
  });
  assert.equal(residue.pass, false);
  assert.deepEqual(residue.remainingRunOwned, [created[1]]);

  const wrongSelection = classifyCleanupProjection({
    original,
    created,
    projection:{
      selectedThreadRef:'thread.self-development.conversation.other',
      selectedChannelRef:'channel.self-development.companion.other',
      conversations:[],
    },
  });
  assert.equal(wrongSelection.pass, false);
  assert.equal(wrongSelection.selectedExact, false);
});
