// Test-only walk: real Product service/DOM, recorded release wire and a controlled freshness clock.
// No live provider request, actual installation, or person's Home is part of this witness.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {launchBrowser} from '../lib/cdp.mjs';

const [origin, expectedSource, phase, marker, resultDir] = process.argv.slice(2);
assert.match(origin, /^http:\/\/127\.0\.0\.1:\d+$/);
assert.match(expectedSource, /^[0-9a-f]{40}$/);
assert.ok(['arrival','viewed','current'].includes(phase));
fs.mkdirSync(resultDir, {recursive:true});
const source = await fetch(origin + '/api/v1/source-currentness').then(r => r.json());
assert.equal(source.sourceSha, expectedSource);
assert.equal(source.effectsPerformed, false);
const browser = await launchBrowser({
  origin:'about:blank',
  chromePath:process.env.VEXLIFE_CHROME,
  profileRoot:path.join(resultDir, 'private-test-profile'),
  downloadRoot:path.join(resultDir, 'unused-downloads'),
  headed:false,
});
const checks = [];
const wait = (expression,label) => browser.wait(expression,{label,timeoutMs:30_000});
const click = async (selector) => {
  assert.equal(await browser.evaluate(`(() => {
    const b=document.querySelector(${JSON.stringify(selector)});
    if(!b || b.disabled || !b.getClientRects().length) return false;
    b.click(); return true;
  })()`),true,selector);
};
async function checkpoint(label) {
  checks.push(label);
  fs.writeFileSync(path.join(resultDir, label+'.png'), await browser.screenshot());
}
const opened = 'document.querySelector("#release-alerts-panel")?.hidden === false';
const empty = 'document.querySelector("#release-alerts-empty")?.textContent === "No release notes are waiting." && document.querySelectorAll(".release-alerts-item").length === 0';
const unread = 'document.querySelector(".release-alerts-item")?.dataset.unread === "true" && document.querySelector(".release-alerts-version")?.textContent === "1.0.3"';
async function openInbox() {
  await click('#quick-actions-trigger');
  await click('#release-alerts-source');
  await wait(opened, 'inbox open');
}
try {
  // No public request is needed to show the exact navigation; block external page traffic.
  await browser.cdp.send('Network.setBlockedURLs',{urls:['https://*','http://github.com/*','http://api.github.com/*']},browser.sessionId);
  await browser.navigate(origin + '/');
  await browser.cdp.send('Page.bringToFront',{},browser.sessionId);
  await wait('document.hidden === false','visible workspace');
  await wait('document.querySelector("#quick-actions-trigger")?.dataset.bound === "true"','Product quick actions');
  await openInbox();
  if (phase === 'arrival') {
    await wait(empty,'initially current older release');
    await checkpoint('01-current-before-arrival');
    await click('#release-alerts-source');
    await click('#quick-actions-trigger');
    fs.writeFileSync(marker,'new publication at next freshness boundary');
    // Real foreground/online opportunity, without faking DOM state or service response.
    await browser.evaluate('window.dispatchEvent(new Event("online"))');
    await wait('document.querySelector("#quick-actions-trigger")?.dataset.attention === "true"','new unread badge on closed Spiral');
    await checkpoint('02-unread-attention');
    await openInbox();
    await wait(unread,'exact unread Stable 1.0.3');
    assert.equal(await browser.evaluate('document.querySelector("#release-alerts-source")?.dataset.attention'),'true');
    await checkpoint('03-visible-alert');
    await click('.release-alerts-view');
    await wait('document.querySelector("#page-frame")?.getAttribute("src") === "https://vexgpt.github.io/VexLife-Prod/?release=v1.0.3#download"','View exact nested browser target');
    await wait('document.querySelector("#release-alerts-panel")?.hidden === true','View closes inbox');
    assert.equal(await browser.evaluate('document.querySelector("#release-alerts-source")?.dataset.attention'),'false');
    await checkpoint('04-view-acknowledged');
  } else if (phase === 'viewed') {
    await wait('document.querySelector(".release-alerts-item")?.dataset.unread === "false" && document.querySelector(".release-alerts-version")?.textContent === "1.0.3"','viewed acknowledgement survives service restart');
    await checkpoint('05-viewed-after-restart');
  } else {
    await wait(empty,'newer installed identity is current');
    assert.equal(await browser.evaluate('document.querySelector("#release-alerts-source")?.dataset.attention'),'false');
    await checkpoint('06-alert-gone-after-identity-transition');
  }
  fs.writeFileSync(path.join(resultDir,'result.json'),JSON.stringify({phase,sourceSha:source.sourceSha,checks},null,2));
  console.log(JSON.stringify({phase,checks}));
} finally {
  await browser.close();
  fs.rmSync(path.join(resultDir,'private-test-profile'),{recursive:true,force:true});
  fs.rmSync(path.join(resultDir,'unused-downloads'),{recursive:true,force:true});
}
