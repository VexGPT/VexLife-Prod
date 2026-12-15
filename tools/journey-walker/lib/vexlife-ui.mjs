export const ProductRefs = Object.freeze({
  AppSelector: 'element.vexlife-workspace.header.app-selector',
  ConversationSelection: 'element.vexlife-workspace.companion.conversation-selection',
  ConversationStartNew: 'element.vexlife-workspace.companion.conversation-start-new',
  ViewSwitch: 'element.vexlife-workspace.companion.view-switch',
  ConversationTimeline: 'element.vexlife-workspace.companion.conversation.timeline',
  ConversationJumpLatest: 'element.vexlife-workspace.companion.conversation.jump-latest',
  Composer: 'element.vexlife-workspace.companion.conversation.composer',
  Send: 'element.vexlife-workspace.companion.conversation.send',
  Stop: 'element.vexlife-workspace.companion.conversation.stop',
  DiagnosticsExport: 'element.vexlife-workspace.companion.settings.diagnostics.export',
  ThoughtVisibility: 'element.vexlife-workspace.companion.settings.thought-visibility',
  ContextProfilePortability: 'element.vexlife-workspace.browser.vex-context.profile.portability',
  ArchivesDeleteConversation: 'element.vexlife-workspace.browser.archives.threads.delete-conversation',
});

export const AppKeys = Object.freeze({
  SourceTemplate: 'source-template',
  Archives: 'archives',
  VexContext: 'vex-context',
  Browser: 'browser',
});

function refSelector(ref) {
  return `[data-vex-ref=${JSON.stringify(ref)}]`;
}

export class VexLifeUi {
  constructor(driver) {
    this.driver = driver;
  }

  async ensureRef(ref) {
    const result = await this.driver.evaluate(`(() => {
      const node = document.querySelector(${JSON.stringify(refSelector(ref))});
      return node ? { found:true, tag:node.tagName, id:node.id || null, ref:node.dataset.vexRef || null } : { found:false };
    })()`);
    if (!result?.found || result.ref !== ref) throw new Error(`PRODUCT_REF_NOT_RENDERED:${ref}:${JSON.stringify(result)}`);
    return result;
  }

  async waitForRef(ref, timeoutMs = 30_000) {
    await this.driver.wait(
      `Boolean(document.querySelector(${JSON.stringify(refSelector(ref))}))`,
      {
        label: `Product ref ${ref}`,
        timeoutMs,
      },
    );
    return this.ensureRef(ref);
  }

  async click(ref) {
    await this.ensureRef(ref);
    const result = await this.driver.evaluate(`(() => {
      const node = document.querySelector(${JSON.stringify(refSelector(ref))});
      if (!node) return {ok:false, reason:'missing'};
      const style = getComputedStyle(node);
      const hidden = node.hidden || style.display === 'none' || style.visibility === 'hidden';
      const disabled = Boolean(node.disabled) || node.getAttribute('aria-disabled') === 'true';
      if (hidden || disabled) return {ok:false, hidden, disabled};
      node.click();
      return {ok:true, id:node.id || null};
    })()`);
    if (!result?.ok) throw new Error(`PRODUCT_CONTROL_NOT_CLICKABLE:${ref}:${JSON.stringify(result)}`);
    return result;
  }

  async selectApp(appKey) {
    await this.ensureRef(ProductRefs.AppSelector);
    const result = await this.driver.evaluate(`(() => {
      const select = document.querySelector(${JSON.stringify(refSelector(ProductRefs.AppSelector))});
      const option = Array.from(select?.options || []).find((item) => item.value === ${JSON.stringify(appKey)});
      if (!select || !option) return {ok:false, options:Array.from(select?.options || []).map((item)=>item.value)};
      select.value = option.value;
      select.dispatchEvent(new Event('change', {bubbles:true}));
      return {ok:true};
    })()`);
    if (!result?.ok) throw new Error(`APP_NOT_AVAILABLE:${appKey}:${JSON.stringify(result)}`);
    await this.driver.wait(`document.querySelector(${JSON.stringify(refSelector(ProductRefs.AppSelector))})?.value === ${JSON.stringify(appKey)}`, {
      label: `app ${appKey}`,
      timeoutMs: 15_000,
    });
  }

  async conversationAddress() {
    return this.driver.evaluate(`(() => {
      const selected = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))} + ' option:checked');
      return selected ? {threadRef:selected.dataset.threadRef || null, channelRef:selected.dataset.channelRef || null, key:selected.value || null} : null;
    })()`);
  }

  async waitConversationNavigationReady(timeoutMs = 30_000) {
    return this.driver.wait(`(() => {
      const select = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))});
      const navigation = document.querySelector('#conversation-navigation');
      const selected = select?.selectedOptions?.[0] ?? null;
      return Boolean(select) &&
        Boolean(navigation) &&
        navigation.hidden === false &&
        select.disabled === false &&
        select.getAttribute('aria-busy') !== 'true' &&
        Boolean(selected?.dataset.threadRef) &&
        Boolean(selected?.dataset.channelRef);
    })()`, { label:'Conversation navigation ready', timeoutMs });
  }

  async startFreshConversation() {
    await this.waitConversationNavigationReady();
    const before = await this.conversationAddress();
    await this.click(ProductRefs.ConversationStartNew);
    await this.driver.wait(`(() => {
      const selected = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))} + ' option:checked');
      return Boolean(selected?.dataset.threadRef) && selected.value !== ${JSON.stringify(before?.key ?? '')};
    })()`, { label:'fresh Conversation selection', timeoutMs:20_000 });
    await this.waitConversationNavigationReady();
    return this.conversationAddress();
  }

  async selectConversation(address) {
    await this.waitConversationNavigationReady();
    const result = await this.driver.evaluate(`(() => {
      const select = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))});
      const option = Array.from(select?.options || []).find((item) => item.dataset.threadRef === ${JSON.stringify(address.threadRef)} && item.dataset.channelRef === ${JSON.stringify(address.channelRef)});
      if (!select || !option) return {ok:false, reason:'missing'};
      if (select.disabled || select.getAttribute('aria-busy') === 'true') {
        return {ok:false, reason:'navigation-not-ready'};
      }
      select.value = option.value;
      select.dispatchEvent(new Event('change', {bubbles:true}));
      return {ok:true, key:option.value};
    })()`);
    if (!result?.ok) {
      throw new Error(`CONVERSATION_SELECTION_NOT_ADMITTED:${address.threadRef}:${result?.reason ?? 'unknown'}`);
    }
    await this.driver.wait(`(() => {
      const selected = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))} + ' option:checked');
      return selected?.dataset.threadRef === ${JSON.stringify(address.threadRef)} && selected?.dataset.channelRef === ${JSON.stringify(address.channelRef)};
    })()`, { label:`select Conversation ${address.threadRef}`, timeoutMs:20_000 });
    await this.waitConversationNavigationReady();
  }

  async typeComposer(value) {
    await this.ensureRef(ProductRefs.Composer);
    const result = await this.driver.evaluate(`(() => {
      const root = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Composer))});
      const draft = root?.querySelector('textarea#draft') || document.querySelector('#draft');
      if (!draft) return false;
      draft.value = ${JSON.stringify(value)};
      draft.dispatchEvent(new Event('input', {bubbles:true}));
      return true;
    })()`);
    if (!result) throw new Error('COMPOSER_TEXTAREA_MISSING');
  }

  async submit(value) {
    await this.typeComposer(value);
    const submitted = await this.driver.evaluate(`(() => {
      const form = document.querySelector('#compose-form');
      if (!form) return false;
      form.requestSubmit();
      return true;
    })()`);
    if (!submitted) throw new Error('COMPOSE_FORM_MISSING');
  }

  async sendLifecycleSnapshot() {
    return this.driver.evaluate(`(() => {
      const send = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Send))});
      const stop = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Stop))});
      const waiting = document.querySelector('#timeline .message.waiting');
      const pendingHuman = Array.from(
        document.querySelectorAll('#timeline .message[data-event-ref^="presentation.pending."]')
      ).at(-1);
      const visible = (node) => {
        if (!node) return false;
        const style = getComputedStyle(node);
        return !node.hidden && style.display !== 'none' && style.visibility !== 'hidden';
      };
      return {
        waiting: Boolean(waiting),
        pendingAttemptEventRef: pendingHuman?.dataset.eventRef || null,
        sendVisible: visible(send),
        sendEnabled: Boolean(send) && !send.disabled && send.getAttribute('aria-disabled') !== 'true',
        stopVisible: visible(stop),
        stopEnabled: Boolean(stop) && !stop.disabled && stop.getAttribute('aria-disabled') !== 'true',
      };
    })()`);
  }

  async retryPendingSend(expectedPendingEventRef = null) {
    const snapshot = await this.sendLifecycleSnapshot();
    if (
      !snapshot?.pendingAttemptEventRef ||
      (expectedPendingEventRef && snapshot.pendingAttemptEventRef !== expectedPendingEventRef) ||
      !snapshot.sendVisible ||
      !snapshot.sendEnabled ||
      snapshot.stopVisible
    ) {
      throw new Error(
        `PENDING_SEND_NOT_RETRYABLE:${JSON.stringify({expectedPendingEventRef,snapshot})}`
      );
    }
    await this.click(ProductRefs.Send);
    return snapshot.pendingAttemptEventRef;
  }

  async waitActive(timeoutMs = 30_000) {
    return this.driver.wait(`(() => {
      const stop = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Stop))});
      return Boolean(stop) && stop.hidden === false && stop.disabled === false && Boolean(document.querySelector('#timeline .message.waiting'));
    })()`, { label:'Conversation turn active', timeoutMs });
  }

  async waitSettled(timeoutMs = 180_000) {
    return this.driver.wait(`(() => {
      const send = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Send))});
      const stop = document.querySelector(${JSON.stringify(refSelector(ProductRefs.Stop))});
      return Boolean(send) && send.hidden === false && Boolean(stop) && stop.hidden === true && !document.querySelector('#timeline .message.waiting');
    })()`, { label:'Conversation presentation settled', timeoutMs, intervalMs:125 });
  }

  async timelineSnapshot() {
    return this.driver.evaluate(`(() => {
      const t = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationTimeline))});
      if (!t) return null;
      const messages = Array.from(t.querySelectorAll('.message[data-event-ref]'));
      const seq = messages.map((node)=>Number(node.dataset.sequence)).filter(Number.isFinite);
      const tr = t.getBoundingClientRect();
      const visible = messages.filter((node)=>{ const rect=node.getBoundingClientRect(); return rect.bottom>=tr.top && rect.top<=tr.bottom; });
      const first = visible[0] || null;
      const firstRect = first?.getBoundingClientRect();
      return {
        count: messages.length,
        visibleCount: visible.length,
        minSequence: seq.length ? Math.min(...seq) : null,
        maxSequence: seq.length ? Math.max(...seq) : null,
        firstVisible: first ? {eventRef:first.dataset.eventRef || null, sequence:Number(first.dataset.sequence), offsetTop:firstRect.top-tr.top} : null,
        scrollTop:t.scrollTop,
        scrollHeight:t.scrollHeight,
        clientHeight:t.clientHeight,
        jumpHidden:document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationJumpLatest))})?.hidden ?? true,
        waiting:Boolean(t.querySelector('.message.waiting')),
        failedAttempts:t.querySelectorAll('.failed-attempt').length,
        failedAttemptKeys:Array.from(t.querySelectorAll('.failed-attempt')).map((node)=>node.dataset.failedAttemptKey || ''),
      };
    })()`);
  }

  async scrollAwayFromTail() {
    const moved = await this.driver.evaluate(`(() => {
      const t = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationTimeline))});
      if (!t || t.scrollHeight <= t.clientHeight + 80) return {ok:false, scrollHeight:t?.scrollHeight ?? null, clientHeight:t?.clientHeight ?? null};
      const max = Math.max(0, t.scrollHeight - t.clientHeight);
      t.scrollTop = Math.max(0, Math.floor(max * 0.35));
      t.dispatchEvent(new Event('scroll'));
      return {ok:true, scrollTop:t.scrollTop, max};
    })()`);
    if (!moved?.ok) return moved;
    await this.driver.wait(`document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationJumpLatest))})?.hidden === false`, { label:'older-history read mode', timeoutMs:10_000 });
    return { ...moved, snapshot: await this.timelineSnapshot() };
  }

  async jumpLatest() {
    await this.click(ProductRefs.ConversationJumpLatest);
    await this.driver.wait(`document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationJumpLatest))})?.hidden === true`, { label:'Jump Latest settles', timeoutMs:15_000 });
  }

  async failedAttemptCount() {
    return this.driver.evaluate('document.querySelectorAll("#timeline .failed-attempt").length');
  }

  async failedAttemptKeys() {
    return this.driver.evaluate('Array.from(document.querySelectorAll("#timeline .failed-attempt")).map((node)=>node.dataset.failedAttemptKey || "")');
  }

  async selectArchiveConversation(address) {
    await this.selectApp(AppKeys.Archives);
    await this.waitConversationNavigationReady();
    const clicked = await this.driver.evaluate(`(() => {
      const button = Array.from(document.querySelectorAll('#archives-threads .archives-thread-select')).find((node)=>node.dataset.threadRef === ${JSON.stringify(address.threadRef)} && node.dataset.channelRef === ${JSON.stringify(address.channelRef)});
      if (!button || button.disabled) return false;
      button.click();
      return true;
    })()`);
    if (!clicked) throw new Error(`ARCHIVES_CONVERSATION_NOT_SELECTABLE:${address.threadRef}`);
    await this.driver.wait(`(() => {
      const selected = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ConversationSelection))} + ' option:checked');
      return selected?.dataset.threadRef === ${JSON.stringify(address.threadRef)} && selected?.dataset.channelRef === ${JSON.stringify(address.channelRef)};
    })()`, { label:`Archives select ${address.threadRef}`, timeoutMs:20_000 });
    await this.waitConversationNavigationReady();
  }

  async openSettings() {
    const settingsVisible = await this.driver.evaluate('document.querySelector("#view-settings")?.hidden === false');
    if (!settingsVisible) await this.click(ProductRefs.ViewSwitch);
    await this.driver.wait('document.querySelector("#view-settings")?.hidden === false', { label:'Settings visible', timeoutMs:10_000 });
  }

  async closeSettings() {
    const settingsVisible = await this.driver.evaluate('document.querySelector("#view-settings")?.hidden === false');
    if (settingsVisible) await this.click(ProductRefs.ViewSwitch);
    await this.driver.wait('document.querySelector("#view-settings")?.hidden !== false', { label:'Conversation view visible', timeoutMs:10_000 });
  }

  async thoughtVisibilitySnapshot() {
    await this.ensureRef(ProductRefs.ThoughtVisibility);
    return this.driver.evaluate(`(() => {
      const node = document.querySelector(${JSON.stringify(refSelector(ProductRefs.ThoughtVisibility))});
      return {
        checked: node?.getAttribute('aria-checked') === 'true',
        stored: localStorage.getItem('vexlife-prod.presentation.thoughts-visible'),
        visibleReasoningCount: Array.from(document.querySelectorAll('#timeline .reasoning'))
          .filter((item) => {
            const style = getComputedStyle(item);
            return !item.hidden && style.display !== 'none' && style.visibility !== 'hidden';
          }).length,
      };
    })()`);
  }

  async setThoughtVisibility(visible) {
    await this.openSettings();
    let snapshot = await this.thoughtVisibilitySnapshot();
    if (snapshot.checked !== Boolean(visible)) {
      await this.click(ProductRefs.ThoughtVisibility);
      await this.driver.wait(
        `document.querySelector(${JSON.stringify(refSelector(ProductRefs.ThoughtVisibility))})?.getAttribute('aria-checked') === ${JSON.stringify(String(Boolean(visible)))}`,
        {
          label:`Viewable Thoughts ${visible ? 'visible' : 'hidden'}`,
          timeoutMs:10_000,
        },
      );
      snapshot = await this.thoughtVisibilitySnapshot();
    }
    if (snapshot.checked !== Boolean(visible)) {
      throw new Error(`THOUGHT_VISIBILITY_DID_NOT_CONVERGE:${JSON.stringify(snapshot)}`);
    }
    return snapshot;
  }

  async reloadProduct() {
    await this.driver.evaluate('location.reload()');
    await this.driver.wait('document.readyState === "complete"', {
      label:'Product reload',
      timeoutMs:30_000,
    });
    await this.waitForRef(ProductRefs.AppSelector, 30_000);
    await this.waitForRef(ProductRefs.ConversationSelection, 30_000);
    await this.waitConversationNavigationReady(30_000);
  }

  async retireConversation(address) {
    await this.selectApp(AppKeys.Archives);
    const opened = await this.driver.evaluate(`(() => {
      const item = Array.from(document.querySelectorAll('#archives-threads .archives-thread')).find((node)=>node.querySelector('.archives-thread-select')?.dataset.threadRef === ${JSON.stringify(address.threadRef)} && node.querySelector('.archives-thread-select')?.dataset.channelRef === ${JSON.stringify(address.channelRef)});
      const details = item?.querySelector('.archives-thread-actions');
      if (!details) return false;
      details.open = true;
      details.dispatchEvent(new Event('toggle'));
      return true;
    })()`);
    if (!opened) throw new Error(`ARCHIVES_ACTIONS_MISSING:${address.threadRef}`);
    const deleted = await this.driver.evaluate(`(() => {
      const item = Array.from(document.querySelectorAll('#archives-threads .archives-thread')).find((node)=>node.querySelector('.archives-thread-select')?.dataset.threadRef === ${JSON.stringify(address.threadRef)} && node.querySelector('.archives-thread-select')?.dataset.channelRef === ${JSON.stringify(address.channelRef)});
      const button = item?.querySelector(${JSON.stringify(refSelector(ProductRefs.ArchivesDeleteConversation))});
      if (!button || button.disabled) return false;
      const prior = window.confirm;
      window.confirm = () => true;
      try { button.click(); } finally { window.confirm = prior; }
      return true;
    })()`);
    if (!deleted) throw new Error(`ARCHIVES_DELETE_NOT_AVAILABLE:${address.threadRef}`);
    await this.driver.wait(`!Array.from(document.querySelectorAll('#archives-threads .archives-thread-select')).some((node)=>node.dataset.threadRef === ${JSON.stringify(address.threadRef)} && node.dataset.channelRef === ${JSON.stringify(address.channelRef)})`, { label:`retire ${address.threadRef}`, timeoutMs:30_000 });
  }
}
