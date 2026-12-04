import test from 'node:test';
import assert from 'node:assert/strict';
import { AppKeys, ProductRefs } from '../lib/vexlife-ui.mjs';

test('patient-zero authored selectors are Product semantic refs, not visible copy', () => {
  for (const ref of Object.values(ProductRefs)) {
    assert.match(ref, /^element\.vexlife-workspace\.[a-z0-9.-]+$/u);
  }
  assert.equal(ProductRefs.Send, 'element.vexlife-workspace.companion.conversation.send');
  assert.equal(ProductRefs.DiagnosticsExport, 'element.vexlife-workspace.companion.settings.diagnostics.export');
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
