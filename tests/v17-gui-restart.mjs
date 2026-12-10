import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { cp, mkdir, mkdtemp, readFile, rename, rmdir } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';

const { chromium } = await import(process.env.MYWORDS_PLAYWRIGHT || 'playwright');
const root = await mkdtemp(join(tmpdir(), 'mywords-v17-gui-'));
const port = process.env.MYWORDS_TEST_PORT || '18741';
const origin = 'http://127.0.0.1:' + port;
const name = 'Fictional GUI';
const sentence = 'Please pass the blue umbrella.';
const term = 'audit kopi';
const contact = 'Fictional Lin';
let server;
let browser;
for (const path of ['src', 'v1', 'run-v1.sh']) await cp(path, join(root, path), { recursive: true });

async function start() {
  server = spawn('sh', ['./run-v1.sh', '--offline', port], { cwd: root, stdio: ['ignore', 'ignore', 'pipe'] });
  let stderr = '';
  server.stderr.setEncoding('utf8').on('data', value => { stderr += value; });
  for (let i = 0; i < 100; i++) {
    if (server.exitCode !== null) throw Error('Java exited before opening HTTP: ' + stderr);
    try {
      const response = await fetch(origin);
      if (response.ok && (await response.text()).includes('MyWords')) return server.pid;
    } catch { /* Wait for compilation and listener. */ }
    await delay(150);
  }
  throw Error('Java startup timed out: ' + stderr);
}

async function stop() {
  if (!server || server.exitCode !== null || server.signalCode !== null) return;
  const exited = once(server, 'exit');
  server.kill('SIGTERM');
  await exited;
}

async function initialize(page, profileName) {
  await page.goto(origin);
  await page.click('#meetSkip');
  await page.fill('#pName', profileName);
  await page.check('#pConsent');
  await page.click('#meetNext');
  await page.click('[data-g="f"]');
  await page.click('[data-k="hair"][data-v="tudung"]');
  await page.click('#meetNext');
  await page.locator('#meet.gone').waitFor({ state: 'attached' });
}

async function changed(page, path, action, status = 200) {
  const [response] = await Promise.all([
    page.waitForResponse(r => r.request().method() === 'POST' && r.url() === origin + '/api/' + path),
    action()
  ]);
  assert.equal(response.status(), status, await response.text());
  return response;
}

async function welcomeLanguages(page) {
  let saves = 0;
  const count = r => { if (r.url().endsWith('/api/v17-settings')) saves++; };
  page.on('request', count);
  await page.goto(origin);
  await page.click('#meet [data-v="ms"]');
  assert.equal(await page.locator('html').getAttribute('lang'), 'ms-MY');
  assert.match(await page.locator('#pConsentL').textContent(), /log teks pelayan/);
  assert.match(await page.locator('[data-t="aiDetail"]').textContent(), /log teks pelayan/);
  await page.click('#meet [data-v="zh"]');
  assert.equal(await page.locator('html').getAttribute('lang'), 'zh-MY');
  assert.match(await page.locator('#pConsentL').textContent(), /服务器文字日志/);
  assert.match(await page.locator('[data-t="aiDetail"]').textContent(), /服务器文字日志/);
  await page.click('#meet [data-v="en"]');
  assert.match(await page.locator('#pConsentL').textContent(), /server text log/);
  assert.match(await page.locator('[data-t="aiDetail"]').textContent(), /server text log/);
  await page.click('#meet [data-v="ms"]');
  assert.equal(saves, 0, 'Welcome locale must not write before the guest is created.');
  await page.click('#meetSkip');
  await page.fill('#pName', name);
  await page.check('#pConsent');
  await page.click('#meetNext');
  await page.click('[data-g="f"]');
  await page.click('[data-k="hair"][data-v="tudung"]');
  const reply = await changed(page, 'v17-settings', () => page.click('#meetNext'));
  assert.equal((await reply.json()).settings.locale, 'ms');
  await page.locator('#meet.gone').waitFor({ state: 'attached' });
  await page.click('#menu');
  await changed(page, 'v17-settings', () => page.click('#drawer [data-v="en"]'));
  await page.click('#closeMenu');
  page.off('request', count);
}

async function chooseWords(page, words, status = 200) {
  await page.click('[data-tab="home"]');
  await page.click('#goType');
  await page.fill('#typed', words);
  return changed(page, 'v1-suggest', () => page.click('#makeBtn'), status);
}

async function verifyReviewAndErrors(page) {
  let dismissals = 0;
  const count = request => { if (request.url().endsWith('/api/v17-dismiss')) dismissals++; };
  page.on('request', count);
  await chooseWords(page, 'audit lantern');
  await changed(page, 'v17-recent', () => page.click('#cards .plain'));
  await changed(page, 'v17-dismiss', () => page.click('#wrong'));
  await page.locator('#v-choose.on').waitFor();
  await page.click('[data-tab="home"]');
  await changed(page, 'v17-recent', () => page.locator('#quick [data-fixed]').last().click());
  await page.click('#wrong');
  await page.locator('#v-home.on').waitFor();
  await page.click('#openSheet');
  await changed(page, 'v17-recent', () => page.locator('#savedList [data-say]').first().click());
  await page.click('#wrong');
  await page.locator('#v-home.on').waitFor();
  assert.equal(dismissals, 1, 'Fixed and saved selections must not dismiss an unrelated turn.');

  const old = await chooseWords(page, 'old lantern');
  const oldId = (await old.json()).request;
  await changed(page, 'v17-recent', () => page.click('#cards .plain'));
  await page.evaluate(async () => {
    const request = fields => ({ method: 'POST', body: new URLSearchParams(fields) });
    const session = await fetch('/api/session', request({})).then(r => r.json());
    await fetch('/api/v1-suggest', request({ partner: session.user.members.Others[0].id,
      keywords: 'fresh candle', turn: crypto.randomUUID(), managed: true, online: false }));
  });
  const stale = await changed(page, 'v17-dismiss', () => page.click('#wrong'), 400);
  assert.equal(new URLSearchParams(stale.request().postData()).get('request'), oldId);
  assert.match((await stale.json()).error, /suggestions have changed/i);
  page.off('request', count);

  const invalidInput = ' a' + String.fromCharCode(1) + 'b ';
  const response = await chooseWords(page, invalidInput, 400);
  const { error } = await response.json();
  await page.locator('#v-type.on #typeNote').filter({ hasText: error }).waitFor();
  assert.equal(await page.locator('#typed').inputValue(), invalidInput);

  const abort = route => route.abort();
  await page.route('**/api/v1-suggest', abort);
  await page.fill('#typed', 'fictional outage words');
  await page.click('#makeBtn');
  await page.locator('#chooseNote').filter({ hasText: 'MyWords could not reach its service.' }).waitFor();
  assert.equal(await page.locator('#cards .plain .note').textContent(), '“fictional outage words”');
  await page.click('#cards .plain');
  await page.waitForFunction(() => window.testSpeech.includes('fictional outage words'));
  await page.unroute('**/api/v1-suggest', abort);
}

async function verifyFailedWithdrawal(context, page) {
  await page.click('[data-tab="home"]');
  await page.click('#menu');
  await changed(page, 'v17-settings', () => page.click('#aiToggle'));
  await changed(page, 'v17-settings', () => page.click('#ttsToggle'));
  assert.equal(await page.locator('#aiToggle').getAttribute('aria-checked'), 'true');
  assert.equal(await page.locator('#ttsToggle').getAttribute('aria-checked'), 'true');

  const blockWithdrawal = route => {
    const request = new URLSearchParams(route.request().postData());
    if (request.get('ai') === 'false') return route.abort();
    if (request.get('voice') === 'false') return route.fulfill({ status: 500, json: { error: 'Fixture write failed.' } });
    return route.continue();
  };
  const providerAttempts = [];
  context.on('request', request => {
    if (request.method() !== 'POST') return;
    const path = new URL(request.url()).pathname;
    const online = new URLSearchParams(request.postData()).get('online');
    if (['/api/v1-speak', '/api/v1-transcribe'].includes(path) || (path === '/api/v1-suggest' && online === 'true')) {
      providerAttempts.push(path);
    }
  });
  await context.route('**/api/v17-settings', blockWithdrawal);
  // Advertise a capable online voice so a mistaken sharing decision produces an observable POST.
  await context.route('**/api/v1-speak', route => route.request().method() === 'GET'
    ? route.fulfill({ json: { available: true } }) : route.continue());

  const state = async tab => (await tab.request.post(origin + '/api/v17-state', {
    headers: { Origin: origin }, form: {}
  })).json();
  const assertPending = async tab => {
    for (const scope of ['ai', 'tts']) {
      await tab.locator('#' + scope + 'Text').filter({ hasText: 'Turning off is not saved yet.' }).waitFor({ state: 'attached' });
      assert.equal(await tab.locator('#' + scope + 'Toggle').getAttribute('aria-checked'), 'false');
    }
  };
  await page.click('#aiToggle');
  await changed(page, 'v17-settings', () => page.click('#ttsToggle'), 500);
  await assertPending(page);
  const uncommitted = (await state(page)).settings;
  assert.equal(uncommitted.ai, true);
  assert.equal(uncommitted.voice, true);

  await page.reload();
  await page.locator('#meet.gone').waitFor({ state: 'attached' });
  await assertPending(page);
  const tab = await context.newPage();
  await tab.goto(origin);
  await tab.locator('#meet.gone').waitFor({ state: 'attached' });
  await assertPending(tab);
  await tab.click('#goTalk');
  await tab.locator('#v-type.on').waitFor();
  await chooseWords(tab, 'fictional offline suggestion');
  await changed(tab, 'v17-recent', () => tab.click('#cards .plain'));
  assert.deepEqual(providerAttempts, []);

  await tab.waitForFunction(() => ['aiToggle', 'ttsToggle'].every(id => !document.getElementById(id).disabled));
  await page.waitForFunction(() => ['aiToggle', 'ttsToggle'].every(id => !document.getElementById(id).disabled));
  // Hold a genuine settings response obtained while both scopes are still committed on.
  let captured, release, refresh;
  const staleSettings = new Promise(resolve => { captured = resolve; });
  const releaseSettings = new Promise(resolve => { release = resolve; });
  const releaseRefresh = new Promise(resolve => { refresh = resolve; });
  await page.route('**/api/v17-settings', async route => {
    const reply = await route.fetch();
    captured(await reply.json());
    await releaseSettings;
    await route.fulfill({ response: reply });
  });
  // A racing refresh must not mask the effect of applying the stale response.
  await page.route('**/api/v17-state', async route => {
    await releaseRefresh;
    await route.continue();
  });
  try {
    await page.click('#menu');
    await page.click('#drawer [data-v="ms"]');
    const staleState = (await staleSettings).settings;
    assert.equal(staleState.ai, true);
    assert.equal(staleState.voice, true);
    await context.unroute('**/api/v17-settings', blockWithdrawal);
    await tab.evaluate(() => window.dispatchEvent(new Event('online')));
    await page.locator('#aiText').filter({ hasText: 'Off: only your saved sentences' }).waitFor();
    await page.locator('#ttsText').filter({ hasText: "Off: your phone's own voice reads aloud" }).waitFor();
    const afterRetry = (await state(tab)).settings;
    assert.equal(afterRetry.ai, false);
    assert.equal(afterRetry.voice, false);
    release();
    await page.locator('html[lang="ms-MY"]').waitFor({ state: 'attached' });
    assert.equal(await page.locator('#aiToggle').getAttribute('aria-checked'), 'false');
    assert.equal(await page.locator('#ttsToggle').getAttribute('aria-checked'), 'false');
    await page.click('#closeMenu');
    await page.click('#goTalk');
    await page.locator('#v-type.on').waitFor();
  } finally {
    release();
    refresh();
    await page.unrouteAll({ behavior: 'wait' });
  }
  await page.reload();
  await page.locator('#meet.gone').waitFor({ state: 'attached' });
  const committed = (await state(page)).settings;
  assert.equal(committed.ai, false);
  assert.equal(committed.voice, false);
  assert.equal(await page.locator('#aiToggle').getAttribute('aria-checked'), 'false');
  assert.equal(await page.locator('#ttsToggle').getAttribute('aria-checked'), 'false');
  assert.deepEqual(providerAttempts, []);
  await page.click('#menu');
  await changed(page, 'v17-settings', () => page.click('#aiToggle'));
  await changed(page, 'v17-settings', () => page.click('#ttsToggle'));
  await page.locator('#aiToggle[aria-checked="true"]').waitFor();
  await page.locator('#ttsToggle[aria-checked="true"]').waitFor();
  assert.equal(await page.evaluate(() => localStorage.length), 0);
  await tab.close();
}

async function verifyContactWriteFailure(page) {
  const remove = page.locator('#mainContact [data-remove]');
  const id = await remove.getAttribute('data-remove');
  const file = join(root, 'data/v1/browser.txt');
  const previous = file + '.fixture';
  await rename(file, previous);
  await mkdir(file);
  try {
    await remove.click();
    await changed(page, 'partner-delete', () => remove.click(), 500);
    assert.ok((await readFile(join(root, 'data/v1/partners.txt'), 'utf8')).includes(contact));
  } finally {
    await rmdir(file);
    await rename(previous, file);
  }
  await page.reload();
  await page.locator('#meet.gone').waitFor({ state: 'attached' });
  await page.click('#menu');
  await page.click('#toContacts');
  await page.locator('#mainContact').getByText(contact, { exact: true }).waitFor();
  await remove.click();
  await changed(page, 'partner-delete', () => remove.click());
  const repeated = await page.request.post(origin + '/api/partner-delete', {
    headers: { Origin: origin }, form: { partner: id }
  });
  assert.equal(repeated.status(), 200);
  assert.ok(!(await readFile(file, 'utf8')).includes('|' + id + '|'));
}

async function verifyDelayedGrants(browser, context, page) {
  const state = async tab => (await tab.request.post(origin + '/api/v17-state', {
    headers: { Origin: origin }, form: {}
  })).json();
  const tabs = [
    { scope: 'ai', button: '#aiToggle', other: 'voice' },
    { scope: 'voice', button: '#ttsToggle', other: 'ai' }
  ];
  const delayedForms = [];
  for (const { scope, button, other } of tabs) {
    await changed(page, 'v17-settings', () => page.click(button));
    await page.locator(button + '[aria-checked="false"]:not([disabled])').waitFor();
    const newer = await context.newPage();
    await newer.goto(origin);
    await newer.locator('#meet.gone').waitFor({ state: 'attached' });
    await newer.click('#menu');
    const before = await state(newer);
    let capture, release;
    const captured = new Promise(resolve => { capture = resolve; });
    const gate = new Promise(resolve => { release = resolve; });
    const holdGrant = async route => {
      const fields = new URLSearchParams(route.request().postData());
      if (fields.get(scope) === 'true') {
        capture(Object.fromEntries(fields));
        await gate;
      }
      await route.continue();
    };
    await page.route('**/api/v17-settings', holdGrant);
    const delayed = changed(page, 'v17-settings', () => page.click(button), 409);
    // Wait for the actual outgoing body before issuing the newer decisions in the other tab.
    try {
      const form = await Promise.race([captured, delayed]);
      assert.equal(form[scope + 'Revision'], before[scope + 'Revision']);
      delayedForms.push(form);
      await changed(newer, 'v17-settings', () => newer.click(button));
      await newer.locator(button + '[aria-checked="true"]:not([disabled])').waitFor();
      const acknowledgement = await changed(newer, 'v17-settings', () => newer.click(button));
      const withdrawn = await acknowledgement.json();
      assert.equal(withdrawn.settings[scope], false);
      assert.equal(withdrawn.settings[other], before.settings[other]);
      assert.notEqual(withdrawn[scope + 'Revision'], form[scope + 'Revision']);
      assert.equal(withdrawn[other + 'Revision'], before[other + 'Revision']);
    } finally {
      release();
      await delayed;
      await page.unroute('**/api/v17-settings', holdGrant);
    }
    await page.locator(button + '[aria-checked="false"]:not([disabled])').waitFor();
    const current = await state(newer);
    assert.equal(current.settings[scope], false);
    // Send competing decisions from different tabs using the same Java revision.
    const sendDecision = (tab, enabled) => tab.evaluate(async fields => (await fetch('/api/v17-settings', {
      method: 'POST', body: new URLSearchParams(fields)
    })).status, { [scope]: enabled, [scope + 'Revision']: current[scope + 'Revision'] });
    const [grantStatus, withdrawalStatus] = await Promise.all([sendDecision(page, true), sendDecision(newer, false)]);
    assert.ok([200, 409].includes(grantStatus));
    assert.equal(withdrawalStatus, 200);
    const concurrent = await state(newer);
    assert.equal(concurrent.settings[scope], false);
    assert.equal(concurrent.settings[other], before.settings[other]);
    await newer.close();
  }

  const cookies = await context.cookies(origin);
  assert.equal(cookies.length, 1);
  assert.equal(cookies[0].httpOnly, true);
  const committed = await state(page);
  const row = (await readFile(join(root, 'data/v1/browser.txt'), 'utf8')).split('\n')
    .find(line => line.startsWith('V17_SETTINGS|') && line.includes('|' + name + '|'));
  assert.equal(row.split('|')[8].slice(0, 2), '00');
  const priorPid = server.pid;
  await stop();
  await assert.rejects(fetch(origin));
  assert.notEqual(await start(), priorPid);
  const clean = await browser.newContext();
  try {
    await clean.addCookies(cookies);
    const restored = await clean.newPage();
    await restored.goto(origin);
    await restored.locator('#meet.gone').waitFor({ state: 'attached' });
    assert.equal(await restored.evaluate(() => localStorage.length), 0);
    await restored.click('#menu');
    for (const { scope, button } of tabs) {
      const afterRestart = await state(restored);
      assert.equal(afterRestart[scope + 'Revision'], committed[scope + 'Revision']);
      assert.equal(afterRestart.settings[scope], false);
      assert.equal(await restored.locator(button).getAttribute('aria-checked'), 'false');
    }
    for (const form of delayedForms) {
      const repeated = await restored.request.post(origin + '/api/v17-settings', { headers: { Origin: origin }, form });
      assert.equal(repeated.status(), 409);
    }
    for (const { scope, button, other } of tabs) {
      const before = await state(restored);
      const reply = await changed(restored, 'v17-settings', () => restored.click(button));
      const granted = await reply.json();
      assert.equal(granted.settings[scope], true);
      assert.equal(granted.settings[other], before.settings[other]);
      await restored.locator(button + '[aria-checked="true"]').waitFor();
    }
    await verifyLostAcknowledgements(browser, restored, cookies, tabs);
    console.log('Chrome rejected delayed AI and voice grants, then restored both withdrawals in a new JVM and cookie-only context.');
  } finally {
    await clean.close();
  }
}

async function verifyLostAcknowledgements(browser, page, cookies, tabs) {
  for (const { scope, button } of tabs) {
    const loseReply = async route => {
      const committed = await route.fetch();
      assert.equal((await committed.json()).settings[scope], false);
      await route.abort();
    };
    await page.route('**/api/v17-settings', loseReply);
    await Promise.all([
      page.waitForEvent('requestfailed', request => request.url().endsWith('/api/v17-settings')),
      page.click(button)
    ]);
    await page.locator(button + ':not([disabled])').waitFor();
    await page.unroute('**/api/v17-settings', loseReply);
  }

  const fresh = await browser.newContext();
  try {
    await fresh.addCookies(cookies);
    const other = await fresh.newPage();
    await other.goto(origin);
    await other.locator('#meet.gone').waitFor({ state: 'attached' });
    await other.click('#menu');
    for (const { button } of tabs) {
      assert.equal(await other.locator(button).getAttribute('aria-checked'), 'false');
      await changed(other, 'v17-settings', () => other.click(button));
      await other.locator(button + '[aria-checked="true"]').waitFor();
    }
    const retries = tabs.map(({ scope }) => page.waitForResponse(response =>
      response.url().endsWith('/api/v17-settings') && response.request().method() === 'POST'
      && new URLSearchParams(response.request().postData()).get(scope) === 'false'));
    await page.reload();
    for (const retry of await Promise.all(retries)) assert.equal(retry.status(), 409);
    const reply = await other.request.post(origin + '/api/v17-state', { headers: { Origin: origin }, form: {} });
    const { settings } = await reply.json();
    assert.equal(settings.ai, true);
    assert.equal(settings.voice, true);
    await page.click('#menu');
    for (const { button } of tabs) {
      await page.locator(button + '[aria-checked="false"]:not([disabled])').waitFor();
      await changed(page, 'v17-settings', () => page.click(button));
    }
    console.log('Lost withdrawal responses retried the original revisions. A newer explicit grant survived until a new withdrawal.');
  } finally {
    await fresh.close();
  }
}

try {
  const firstPid = await start();
  browser = await chromium.launch({
    executablePath: process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
  });
  const context = await browser.newContext();
  await context.addInitScript(() => {
    window.testDial = [];
    const activate = HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click = function () {
      if (/^(tel|sms):/.test(this.href)) window.testDial.push(this.href);
      else activate.call(this);
    };
  });
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await welcomeLanguages(page);
  await page.click('#menu');
  await changed(page, 'v17-settings', () => page.click('#aiToggle'));
  await changed(page, 'v17-settings', () => page.click('#ttsToggle'));
  await changed(page, 'v17-settings', () => page.click('[data-group="size"] [data-v="1.3"]'));
  await page.click('#closeMenu');
  await page.click('#goTalk');
  await page.locator('#v-type.on').waitFor();
  await page.fill('#typed', sentence);
  await changed(page, 'v1-suggest', () => page.click('#makeBtn'));
  await changed(page, 'v17-recent', () => page.click('#cards .plain'));
  await changed(page, 'v17-save', () => page.click('#saveSay'));

  await page.click('[data-tab="words"]');
  await page.fill('#newWord', term);
  await changed(page, 'v17-word-save', () => page.click('#saveWord'));
  await page.getByRole('button', { name: 'Edit word ' + term }).filter({ hasText: term }).click();
  await page.fill('#newMeaning', 'fictional order');
  await changed(page, 'v17-word-save', () => page.click('#saveWord'));
  await page.click('#menu');
  await page.click('#toContacts');
  await page.click('#addContact');
  await page.fill('#contactForm [name="name"]', contact);
  await page.fill('#contactForm [name="phone"]', '+12025550117');
  await changed(page, 'partner-add', () => page.locator('#contactForm [type="submit"]').click());
  await page.locator('#mainContact').getByText(contact, { exact: true }).waitFor();
  await page.click('[data-tab="home"]');
  await page.click('#homeSos');
  await page.click('#cancelCall');
  await delay(3150);
  assert.deepEqual(await page.evaluate(() => window.testDial), []);

  const browserRows = await readFile(join(root, 'data/v1/browser.txt'), 'utf8');
  for (const kind of ['V17_SETTINGS', 'V17_WORD', 'V17_SAVED', 'V17_RECENT', 'CALL']) assert.ok(browserRows.includes(kind));
  for (const value of [name, sentence, term, 'fictional order']) assert.ok(browserRows.includes(value));
  assert.ok((await readFile(join(root, 'data/v1/partners.txt'), 'utf8')).includes(contact));
  const authorizedCookies = await context.cookies(origin);
  await context.close();
  await stop();
  await assert.rejects(fetch(origin));
  assert.notEqual(await start(), firstPid);

  const restarted = await browser.newContext();
  await restarted.addInitScript(() => {
    window.testSpeech = [];
    window.SpeechSynthesisUtterance = class { constructor(text) { this.text = text; } };
    window.speechSynthesis.getVoices = () => [
      { lang: 'en-MY', name: 'Fictional voice', localService: true, default: true }
    ];
    window.speechSynthesis.speak = utterance => {
      window.testSpeech.push(utterance.text);
      utterance.onend?.();
    };
  });
  await restarted.addCookies(authorizedCookies);
  const restored = await restarted.newPage();
  restored.on('pageerror', error => errors.push(error.message));
  await restored.goto(origin);
  await restored.locator('#meet.gone').waitFor({ state: 'attached' });
  await restored.getByText(name, { exact: false }).first().waitFor();
  assert.equal(await restored.evaluate(() => localStorage.length), 0);
  assert.equal(await restored.evaluate(() => document.documentElement.style.getPropertyValue('--s')), '1.3');
  await restored.click('#openSheet');
  await restored.locator('#savedList').getByText(sentence, { exact: true }).waitFor();
  await restored.locator('#recentList').getByText(sentence, { exact: true }).waitFor();
  await restored.click('#sheetClose');
  await restored.click('[data-tab="words"]');
  await restored.getByText('fictional order', { exact: true }).waitFor();
  await restored.click('#menu');
  await restored.click('#toContacts');
  await restored.locator('#mainContact').getByText(contact, { exact: true }).waitFor();

  await verifyContactWriteFailure(restored);
  await verifyReviewAndErrors(restored);
  await verifyFailedWithdrawal(restarted, restored);
  await verifyDelayedGrants(browser, restarted, restored);

  const unlinked = await browser.newContext();
  const other = await unlinked.newPage();
  await initialize(other, 'Fictional Other');
  await other.click('[data-tab="words"]');
  assert.equal(await other.getByText(term, { exact: true }).count(), 0);
  assert.deepEqual(errors, []);
  console.log('V17 GUI wrote Java text files, restored them after JVM restart and isolated a second guest. Welcome language, dismissal, validation and failed-withdrawal regressions passed.');
} finally {
  if (browser) await browser.close();
  await stop();
}
