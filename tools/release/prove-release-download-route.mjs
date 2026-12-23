#!/usr/bin/env node
// Deterministic pressure walk of the actual public download page, using the existing CDP driver.
// Historical GitHub wire records are inputs; the Product's site snapshot owner forms its catalog.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { launchBrowser } from '../journey-walker/lib/cdp.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const scratch = fs.mkdtempSync(path.join(os.tmpdir(), 'vexlife-release-route-'));
const fixture = (name) => JSON.parse(fs.readFileSync(path.join(root, 'src/jvmTest/resources/release', name)));
const stable = fixture('published-stable-1.0.2-1.0.3.json');
const [preview] = fixture('published-versioned-preview.json');
const apiBase = 'https://api.github.com/repos/VexGPT/VexLife-Prod/releases/tags/';
const dmg = (release) => release.assets.find((asset) => asset.name.endsWith('.dmg')).browser_download_url;
function formCatalog(records, name) {
  const input = path.join(scratch, name + '-wire.json');
  const output = path.join(scratch, name + '-catalog.json');
  fs.writeFileSync(input, JSON.stringify(records));
  const formed = spawnSync('python3', [
    path.join(root, '.github/release/releases-snapshot.py'), '--repository', 'VexGPT/VexLife-Prod',
    '--main-sha', 'f2c4017a2d5d066af87bd1575c3b76002daff9f5', '--from-file', input, '--out', output,
  ], {encoding:'utf8'});
  assert.equal(formed.status, 0, formed.stderr);
  return fs.readFileSync(output);
}
let catalog = formCatalog([...stable, preview], 'complete');
const stale = formCatalog(stable, 'stale');
const site = path.join(root, 'site');
const types = {'.html':'text/html', '.js':'application/javascript', '.css':'text/css', '.svg':'image/svg+xml', '.json':'application/json', '.png':'image/png'};
const server = http.createServer((req, res) => {
  const part = new URL(req.url, 'http://localhost').pathname;
  if (part === '/data/releases.json') {
    res.writeHead(200, {'content-type':'application/json', 'cache-control':'no-store'});
    res.end(catalog);
    return;
  }
  const file = path.resolve(site, '.' + (part === '/' ? '/index.html' : part));
  if (!file.startsWith(site + path.sep) || !fs.existsSync(file) || !fs.statSync(file).isFile()) {
    res.writeHead(404).end();
    return;
  }
  res.writeHead(200, {'content-type':types[path.extname(file)] ?? 'application/octet-stream', 'cache-control':'no-store'});
  fs.createReadStream(file).pipe(res);
});
let browser;
const checks = [];
try {
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const origin = 'http://127.0.0.1:' + server.address().port;
  browser = await launchBrowser({
    origin: 'about:blank', chromePath: process.env.VEXLIFE_CHROME,
    profileRoot: path.join(scratch, 'profile'), downloadRoot: path.join(scratch, 'downloads'),
    headed: false,
  });
  let exactApiHits = 0;
  // Only this exact read-only API fallback is simulated; no real release or network effect.
  await browser.cdp.send('Fetch.enable', {patterns:[{urlPattern:'http*://*/*'}]}, browser.sessionId);
  const off = browser.cdp.on('Fetch.requestPaused', (event, session) => {
    if (session !== browser.sessionId) return;
    const url = event.request.url;
    if (url.startsWith(origin + '/')) {
      void browser.cdp.send('Fetch.continueRequest', {requestId:event.requestId}, session);
      return;
    }
    const found = [...stable, preview].find(release => url === apiBase + release.tag_name);
    if (found) exactApiHits++;
    void browser.cdp.send('Fetch.fulfillRequest', {
      requestId:event.requestId, responseCode:found ? 200 : 404,
      responseHeaders:[{name:'Content-Type',value:'application/json'},{name:'Access-Control-Allow-Origin',value:'*'}],
      body:Buffer.from(JSON.stringify(found ?? {})).toString('base64'),
    }, session);
  });
  async function expectRelease(label, query, release) {
    await browser.navigate(origin + '/' + query + '#download');
    await browser.wait('document.querySelector("#mac-badge").textContent !== "Loading"', {label});
    const result = await browser.evaluate(`({
      badge:document.querySelector('#mac-badge').textContent,
      options:document.querySelector('#mac-version').options.length,
      download:document.querySelector('#mac-download').href,
      notes:document.querySelector('#mac-notes').href
    })`);
    assert.equal(result.options, 1, label);
    assert.equal(result.download, dmg(release), label);
    assert.equal(result.notes, release.html_url, label);
    assert.equal(result.badge, release.prerelease ? 'Preview' : 'Stable', label);
    checks.push({label, result:'PASS', tag:release.tag_name});
  }
  await expectRelease('ordinary public latest Stable', '', stable[0]);
  await expectRelease('exact Preview despite Stable', '?release='+preview.tag_name, preview);
  await expectRelease('exact older Stable', '?release='+stable[1].tag_name, stable[1]);
  catalog = stale;
  await expectRelease('Pages lag: exact Preview readback', '?release='+preview.tag_name, preview);
  assert.equal(exactApiHits, 1);
  for (const tag of ['v9.9.9', 'not-a-release']) {
    await browser.navigate(origin + '/?release=' + tag + '#download');
    await browser.wait('document.querySelector("#mac-badge").textContent === "Unavailable"', {label:tag});
    assert.equal(await browser.evaluate("document.querySelector('#mac-download').getAttribute('aria-disabled')"), 'true');
    assert.equal(await browser.evaluate("document.querySelector('#mac-version').disabled"), true);
    checks.push({label:'no silent substitute: '+tag, result:'PASS'});
  }
  off();
  console.log(JSON.stringify({mode:'DETERMINISTIC_PRESSURE_WALK', checks}, null, 2));
} finally {
  try { if (browser) await browser.close(); } finally {
    await new Promise(resolve => server.close(resolve));
    fs.rmSync(scratch, {recursive:true, force:true});
  }
}
