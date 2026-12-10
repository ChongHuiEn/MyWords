import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { cp, mkdtemp, readFile } from 'node:fs/promises';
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

async function changed(page, path, action) {
  const [response] = await Promise.all([
    page.waitForResponse(r => r.request().method() === 'POST' && r.url() === origin + '/api/' + path),
    action()
  ]);
  assert.equal(response.status(), 200, await response.text());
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
  await initialize(page, name);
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

  const unlinked = await browser.newContext();
  const other = await unlinked.newPage();
  await initialize(other, 'Fictional Other');
  await other.click('[data-tab="words"]');
  assert.equal(await other.getByText(term, { exact: true }).count(), 0);
  assert.deepEqual(errors, []);
  console.log('V17 GUI wrote Java text files, restored them after JVM restart and isolated a second guest.');
} finally {
  if (browser) await browser.close();
  await stop();
}
