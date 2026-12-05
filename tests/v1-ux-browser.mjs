import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { mkdir, mkdtemp, readFile, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';

const origin = process.argv[2] || 'http://127.0.0.1:18163';
const profile = await mkdtemp(join(tmpdir(), 'mywords-ux-chrome-'));
const evidence = process.env.MYWORDS_UX_EVIDENCE || profile;
const livePath = process.env.MYWORDS_UX_RECORDING;
const liveTts = process.env.MYWORDS_UX_LIVE_TTS === '1';
const journeyCase = process.env.MYWORDS_UX_JOURNEY_CASE;
const voice = process.env.MYWORDS_UX_VOICE || 'female';
assert.ok(!journeyCase || liveTts, 'a journey case requires live TTS');
assert.ok(['male', 'female'].includes(voice), 'unknown test voice');
assert.ok(!liveTts || livePath, 'live TTS requires the synthetic recording fixture');
const liveAudio = livePath ? (await readFile(livePath)).toString('base64') : '';
await mkdir(evidence, { recursive: true });
const binary = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const chrome = spawn(binary, [
  '--headless', '--no-first-run', '--disable-background-networking', '--remote-debugging-port=0',
  '--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream',
  '--user-data-dir=' + profile, 'about:blank'
], { stdio: 'ignore' });

let socket;
async function until(check, label, timeout = 10000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    if (await check()) return;
    await delay(40);
  }
  throw Error('Timed out: ' + label);
}

try {
  let port;
  await until(async () => {
    try { [port] = (await readFile(join(profile, 'DevToolsActivePort'), 'utf8')).split('\n'); }
    catch { return false; }
    return true;
  }, 'Chrome startup');
  const [tab] = await (await fetch('http://127.0.0.1:' + port + '/json/list')).json();
  socket = new WebSocket(tab.webSocketDebuggerUrl);
  await new Promise((resolve, reject) => {
    socket.addEventListener('open', resolve, { once: true });
    socket.addEventListener('error', reject, { once: true });
  });
  let sequence = 0;
  const pending = new Map();
  const errors = [];
  socket.addEventListener('message', event => {
    const { id, result, error, method, params } = JSON.parse(event.data);
    if (method === 'Runtime.exceptionThrown') errors.push(params.exceptionDetails);
    if (!pending.has(id)) return;
    const { resolve, reject } = pending.get(id);
    pending.delete(id);
    if (error) reject(Error(error.message));
    else resolve(result);
  });
  const cdp = (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++sequence;
    pending.set(id, { resolve, reject });
    socket.send(JSON.stringify({ id, method, params }));
  });
  async function js(expression) {
    const response = await cdp('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (response.exceptionDetails) throw Error(response.exceptionDetails.exception?.description || expression);
    return response.result.value;
  }
  const query = selector => 'document.querySelector(' + JSON.stringify(selector) + ')';
  const exists = selector => js('Boolean(' + query(selector) + ')');
  const text = selector => js(query(selector) + '?.textContent.trim()');
  const visible = selector => js(query(selector) + '?.checkVisibility({visibilityProperty:true})');
  const wait = selector => until(() => visible(selector), selector);
  async function click(selector) {
    await wait(selector);
    const point = await js('(() => { const e = ' + query(selector) + '; e.scrollIntoView({block:"center"});'
      + 'const b = e.getBoundingClientRect(); return { x: b.x + b.width / 2, y: b.y + b.height / 2 }; })()');
    await cdp('Input.dispatchMouseEvent', { ...point, type: 'mousePressed', button: 'left', clickCount: 1 });
    await cdp('Input.dispatchMouseEvent', { ...point, type: 'mouseReleased', button: 'left', clickCount: 1 });
  }
  async function fill(selector, value) {
    await js(query(selector) + '.select()');
    await cdp('Input.insertText', { text: value });
    assert.equal(await js(query(selector) + '.value'), value);
  }
  async function screenshot(name, clip) {
    const { data } = await cdp('Page.captureScreenshot', { format: 'png', ...(clip ? { clip } : {}) });
    await writeFile(join(evidence, name + '.png'), Buffer.from(data, 'base64'));
  }
  const viewport = (width, height) => cdp('Emulation.setDeviceMetricsOverride', {
    width, height, deviceScaleFactor: 1, mobile: width < 600
  });
  let loadCount = 0;
  async function load(path = '/') {
    const previous = await js('performance.timeOrigin');
    const [pathname, fragment] = path.split('#');
    const url = origin + pathname + '?test-load=' + ++loadCount + (fragment ? '#' + fragment : '');
    await cdp('Page.navigate', { url });
    await until(async () => {
      try { return await js('performance.timeOrigin') !== previous && await js('Boolean(window.fixture && document.querySelector(".quick-button"))'); }
      catch { return false; }
    }, 'MyWords page');
  }
  const report = message => console.log('PASS ' + message);
  await cdp('Page.enable');
  await cdp('Runtime.enable');
  await cdp('Page.addScriptToEvaluateOnNewDocument', { source: '(' + function (live, measureAudio) {
    const requests = [];
    const synth = { starts: 0, stops: 0, current: null, history: [] };
    window.fixture = { requests, synth, transcript: 'nak minum air', responses: [], transcriptions: [], asrStatuses: [], wavReplies: [], audio: [] };
    const realFetch = window.fetch;
    window.fetch = async (url, options = {}) => {
      const action = String(url).split('/').at(-1);
      const method = options.method || 'GET';
      requests.push({ action, method, bytes: options.body?.size, words: options.body?.get?.('keywords'),
        online: options.body?.get?.('online'), voice: options.body?.get?.('voicePreference'),
        language: options.body?.get?.('language'),
        speechText: options.body?.get?.('text') });
      if (!live && action === 'v1-transcribe') {
        if (method === 'POST') {
          const wave = new DataView(await options.body.arrayBuffer());
          window.fixture.capture = {
            mime: options.headers['Content-Type'],
            consent: options.headers['X-MyWords-Audio-Consent'],
            riff: wave.getUint32(0),
            size: wave.getUint32(4, true),
            channels: wave.getUint16(22, true),
            rate: wave.getUint32(24, true),
            bits: wave.getUint16(34, true)
          };
          await new Promise(resolve => setTimeout(resolve, 250));
        }
        return Response.json(method === 'GET' ? { available: true } : { text: window.fixture.transcript });
      }
      if (action === 'v1-suggest' && window.fixture.failSuggest) throw Error('Fixture service outage');
      if (action === 'v1-suggest' && window.fixture.holdSuggestion) {
        await new Promise(resolve => { window.fixture.releaseSuggestion = resolve; });
        return Response.json({version:1, action:'suggest', request:'ended-demo', language:'en-MY',
          suggestions:[{text:'This stale result should never show.',source:'LOCAL'}]});
      }
      if (action === 'v1-speak' && sessionStorage.getItem('test-speech-offer') === 'yes') {
        if (method === 'GET') return Response.json({ available: true });
        if (window.fixture.failSpeech) return Response.json({}, { status: 503 });
        if (window.fixture.holdSpeech) {
          await new Promise((_, reject) => options.signal.addEventListener('abort', () => {
            window.fixture.speechAborted = true;
            reject(options.signal.reason);
          }, { once: true }));
        }
        return realFetch('/urgent-help-en-male.wav', { signal: options.signal });
      }
      const response = await realFetch(url, options);
      if (action === 'v1-transcribe' && method === 'POST') {
        window.fixture.asrStatuses.push(response.status);
        if (response.ok) window.fixture.transcriptions.push(await response.clone().json());
      }
      if (action === 'v1-speak' && method === 'POST') {
        window.fixture.wavReplies.push({ status: response.status, type: response.headers.get('Content-Type') });
      }
      if (action === 'v1-suggest') {
        const result = await response.clone().json();
        window.fixture.responses.push(result);
        if (window.fixture.alternate && result.suggestions.length === 1) {
          return Response.json({ ...result, suggestions: [...result.suggestions, { text: 'Saya nak berehat.', source: 'LOCAL' }] });
        }
      }
      return response;
    };
    if (measureAudio) {
      // Observe native Web Audio at the output destination. Leave decoding, playback and callbacks intact.
      const outputs = new WeakMap();
      const connect = AudioNode.prototype.connect;
      AudioNode.prototype.connect = function (destination, ...parameters) {
        const connected = connect.call(this, destination, ...parameters);
        if (this instanceof AudioBufferSourceNode && destination === this.context.destination) {
          outputs.set(this, null);
        }
        return connected;
      };
      const start = AudioBufferSourceNode.prototype.start;
      AudioBufferSourceNode.prototype.start = function (...parameters) {
        const result = start.apply(this, parameters);
        if (outputs.has(this)) {
          const audio = {
            duration: this.buffer.duration, running: this.context.state === 'running',
            nonSilent: this.buffer.getChannelData(0).some(sample => Math.abs(sample) > .002),
            ended: false, stopped: false
          };
          outputs.set(this, audio);
          window.fixture.audio.push(audio);
          this.addEventListener('ended', () => { audio.ended = true; }, { once: true });
        }
        return result;
      };
      const stop = AudioBufferSourceNode.prototype.stop;
      AudioBufferSourceNode.prototype.stop = function (...parameters) {
        const result = stop.apply(this, parameters);
        const audio = outputs.get(this);
        if (audio) audio.stopped = true;
        return result;
      };
    }
    if (live) {
      navigator.mediaDevices.getUserMedia = async () => {
        const context = new AudioContext();
        await context.resume();
        const bytes = Uint8Array.from(atob(live), char => char.charCodeAt(0));
        const source = context.createBufferSource();
        source.buffer = await context.decodeAudioData(bytes.buffer);
        const destination = context.createMediaStreamDestination();
        source.connect(destination);
        source.start(context.currentTime + .25);
        return destination.stream;
      };
      return;
    }
    const getUserMedia = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
    navigator.mediaDevices.getUserMedia = async (...args) => {
      const stream = await getUserMedia(...args);
      window.fixture.lastMic = stream;
      return stream;
    };
    const urgentClips = window.fixture.urgentClips = [];
    const nativePlay = HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play = function () {
      if (this.src.includes('/urgent-help-')) {
        urgentClips.push(this);
        if (window.fixture.failUrgent) return Promise.reject(Error('Fixture local audio failure'));
      }
      return nativePlay.call(this);
    };
    const chimeNotes = window.fixture.chimeNotes = [];
    const pendingNotes = new WeakMap();
    const originalStart = OscillatorNode.prototype.start;
    const originalStop = OscillatorNode.prototype.stop;
    OscillatorNode.prototype.start = function (at) {
      originalStart.call(this, at);
      const note = { at, pitch: this.frequency.value, stopped: false };
      pendingNotes.set(this, note);
      chimeNotes.push(note);
    };
    OscillatorNode.prototype.stop = function (...times) {
      originalStop.apply(this, times);
      if (!times.length && pendingNotes.has(this)) pendingNotes.get(this).stopped = true;
    };
    const createOscillator = AudioContext.prototype.createOscillator;
    AudioContext.prototype.createOscillator = function () {
      if (window.fixture.failChime) throw new Error('Fixture chime failure');
      return createOscillator.call(this);
    };
    window.SpeechSynthesisUtterance = class {
      constructor(text) { this.text = text; }
    };
    Object.defineProperty(window, 'speechSynthesis', { value: {
      getVoices: () => ['en-MY', 'ms-MY', 'zh-CN'].map(lang => ({ lang, localService: true })),
      cancel() { synth.current = null; synth.stops++; },
      speak(utterance) {
        synth.starts++;
        synth.history.push(utterance.text);
        synth.current = utterance;
        queueMicrotask(() => {
          if (synth.current !== utterance) return;
          if (synth.fail) { synth.fail = false; utterance.onerror(); }
          else utterance.onstart();
        });
      }
    } });
  }.toString() + ')(' + JSON.stringify(liveAudio) + ',' + liveTts + ')' });
  const radio = (name, value) => `#setup label:has(input[name="${name}"][value="${value}"])`;
  const water = '[data-need="water"]';
  const speechRequests = () => js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST")');
  const onlineStatus = () => until(async () => await text('#quick-status') === 'Speaking…', 'online speech starts');
  const deviceStatus = () => until(async () => /Speaking with device voice/.test(await text('#quick-status')), 'device speech starts');
  async function choose(ai, voice) {
    await click('#try-demo');
    await click(radio('ai', ai));
    await click(radio('voice', voice));
    await click('#get-started');
    await wait('#talk');
  }
  await viewport(390, 752);
  await load('/#home');
  await wait('#welcome');
  assert.match(await text('#welcome-title'), /Your words matter/);
  assert.equal(await exists('#welcome input, #welcome form'), false);
  assert.equal(await js('fixture.requests.length'), 0);
  assert.deepEqual(await js(`(() => {
    const dots = [...document.querySelectorAll('.welcome-dot')];
    const animations = dots.map(dot => dot.getAnimations()[0]);
    const counts = [360, 765, 1170, 1780].map(time => {
      animations.forEach(animation => { animation.pause(); animation.currentTime = 650 + time; });
      return dots.filter(dot => Number(getComputedStyle(dot).opacity) > .75).length;
    });
    animations.forEach(animation => animation.play());
    return counts;
  })()`), [1, 2, 3, 0]);
  assert.equal(await js('getComputedStyle(document.querySelector(".welcome-mark")).animationIterationCount'), '2');
  await delay(1170);
  assert.equal(await js('document.documentElement.scrollHeight'), 752);
  await screenshot('welcome-mobile');
  await click('#prototype-sign-in');
  assert.match(await text('#sign-in-status'), /Try Demo/);
  assert.equal(await js('fixture.requests.length'), 0, 'prototype never sends credentials');
  await js('document.getElementById("try-demo").focus()');
  const selectPermission = { key: ' ', code: 'Space', windowsVirtualKeyCode: 32 };
  await cdp('Input.dispatchKeyEvent', { ...selectPermission, type: 'keyDown', text: ' ', unmodifiedText: ' ' });
  await cdp('Input.dispatchKeyEvent', { ...selectPermission, type: 'keyUp' });
  await wait('#setup');
  assert.equal(await exists('#setup input:checked'), false);
  assert.equal(await exists('#get-started:disabled'), true);
  assert.match(await text('#setup-ai-note'), /Google Gemini.*ILMU.*Google may use and review this data.*avoid real names/);
  assert.match(await text('#setup-voice-note'), /ILMU receives the text you choose to speak/);
  assert.deepEqual(await js(`Array.from(document.querySelectorAll('#setup .setup-options, #setup .setup-options label'),
    control => getComputedStyle(control).animationName)`),
    ['none', 'setup-invitation', 'none', 'none', 'setup-invitation', 'none']);
  assert.deepEqual(await js(`Array.from(document.querySelectorAll('#setup label:has(input[value="allow"])'), label => {
    const style = getComputedStyle(label);
    return [style.animationDuration, style.animationDelay, style.animationTimingFunction, style.animationIterationCount];
  })`), Array(2).fill(['1.05s', '0.65s', 'ease-in-out', '2']));
  await delay(740);
  assert.equal(await js('document.documentElement.scrollHeight'), 752);
  await screenshot('setup-mobile');
  if (!liveAudio) {
    const stages = [0, 180, 360, 546, 730, 900, 1049];
    for (const [index, stage] of stages.entries()) {
      await js('document.querySelectorAll(\'#setup label:has(input[value="allow"])\').forEach(label => {' +
        'const glow = label.getAnimations().find(animation => animation.animationName === "setup-invitation");' +
        'glow.pause(); glow.currentTime = ' + (650 + stage) + '; })');
      await screenshot('setup-glow-' + index);
    }
    await js('document.querySelectorAll(\'#setup label:has(input[value="allow"])\').forEach(label =>' +
      'label.getAnimations().find(animation => animation.animationName === "setup-invitation").play())');
  }
  await js('document.querySelector(\'#setup input[name="ai"][value="allow"]\').focus()');
  await cdp('Input.dispatchKeyEvent', { ...selectPermission, type: 'keyDown', text: ' ', unmodifiedText: ' ' });
  await cdp('Input.dispatchKeyEvent', { ...selectPermission, type: 'keyUp' });
  assert.equal(await exists('#setup input[name="ai"][value="allow"]:checked'), true);
  assert.equal(await js(query(radio('ai', 'allow')) + ' && getComputedStyle(' + query(radio('ai', 'allow')) + ').animationName'), 'none');
  assert.equal(await js(query(radio('ai', 'allow')) + '.matches(":has(input:focus-visible)")'), true);
  assert.equal(await exists('#get-started:disabled'), true);
  assert.equal(await js('fixture.requests.length'), 0);
  await click(radio('voice', liveTts ? 'allow' : 'decline'));
  await click('#get-started');
  await wait('#talk');
  if (liveTts) {
    await click(water);
    await until(() => js('fixture.audio[0]?.ended'), 'first Quick Need plays live ILMU WAV');
    assert.equal((await speechRequests())[0].voice, 'male');
    assert.match(await text('#quick-status'), /online/i);
  }
  report('animated Welcome, cumulative dots, disabled credential collection, neutral consent and functional Demo entry');
  const expectedNeeds = [['help', 'urgentHelp'], ['water', 'hungry'], ['toilet', 'pain'], ['yes', 'no']];
  const quickNeedsRows = () => js(`(() => {
    const tiles = [...document.querySelectorAll('.quick-button')];
    const rows = Object.groupBy(tiles, tile => Math.round(tile.getBoundingClientRect().top));
    return Object.values(rows).map(row => row.map(tile => tile.dataset.need));
  })()`);
  await viewport(1280, 900);
  await load();
  assert.deepEqual(await quickNeedsRows(), expectedNeeds, 'Quick Needs order on desktop');
  for (const [width, height] of [[375, 768], [390, 752], [412, 800], [430, 820]]) {
    await viewport(width, height);
    await load();
    assert.deepEqual(await quickNeedsRows(), expectedNeeds, `Quick Needs order at ${width}px`);
    assert.equal(await js('document.documentElement.scrollHeight'), height, `full homepage at ${width} × ${height}`);
    assert.ok(await js(`Array.from(document.querySelectorAll('#talk, #type, #call, .quick-button')).every(control => {
      const { width, height } = control.getBoundingClientRect();
      return width >= 44 && height >= 44;
    })`));
  }
  report('four rows in the requested order and a complete homepage at four common mobile viewport sizes');
  await viewport(390, 844);
  await load();
  assert.deepEqual(await quickNeedsRows(), expectedNeeds, 'Quick Needs order on mobile');
  assert.deepEqual(await js(`(() => {
    const wrap = document.querySelector('.talk-wrap');
    const buttonMotion = getComputedStyle(wrap);
    const haloMotion = getComputedStyle(wrap, '::before');
    return [buttonMotion.animationName, buttonMotion.animationDuration, buttonMotion.animationIterationCount,
      haloMotion.animationName, haloMotion.animationDuration, haloMotion.animationIterationCount, haloMotion.pointerEvents];
  })()`), ['talk-invitation', '3s', '2', 'talk-halo', '3s', '2', 'none']);
  const size = await js('(() => { const b = document.querySelector("#talk").getBoundingClientRect();'
    + 'return {x:Math.floor(b.left)-13,y:Math.floor(b.top)-13,width:Math.ceil(b.width)+26,height:Math.ceil(b.height)+26,scale:1}; })()');
  if (!liveAudio) {
    await until(() => js(`(() => {
      const wrap = document.querySelector('.talk-wrap');
      const scale = new DOMMatrix(getComputedStyle(wrap).transform).a;
      return scale > 1.03 && Number(getComputedStyle(wrap, '::before').opacity) > .4;
    })()`), 'whole Talk button and halo peak together');
    await screenshot('invitation-peak', size);
    await until(() => exists('.talk-wrap[data-guide="false"]'), 'two Talk invitation cycles settle', 6800);
    assert.equal(await js('getComputedStyle(document.querySelector(".talk-wrap")).transform'), 'none');
    await click('#nav-action');
    await wait('#settings');
    assert.equal(await exists('#profile-details, #profile-form, #profile-save'), false);
    assert.equal(await visible('#log-out'), true);
    assert.equal(await js('document.querySelectorAll("#settings .segment-track").length'), 4);
    const segment = id => `label:has(#${id})`;
    const sizePosition = () => js(`(() => {
      const track = document.getElementById('size-regular').closest('.segment-track');
      return new DOMMatrixReadOnly(getComputedStyle(track, '::before').transform).m41;
    })()`);
    const segmentWidth = () => js('document.querySelector("#size-regular").parentElement.getBoundingClientRect().width');
    await screenshot('settings-regular');
    await click(segment('size-large'));
    assert.equal(await js('document.documentElement.dataset.size'), 'large');
    await until(async () => { const x = await sizePosition(); return x > 2 && x < await segmentWidth() - 2; }, 'indicator passes between segments');
    await screenshot('settings-sliding');
    await until(async () => Math.abs(await sizePosition() - await segmentWidth()) < 1, 'indicator settles at Large');
    await screenshot('settings-large');
    await click(segment('size-largest'));
    await click(segment('size-regular'));
    await click(segment('size-large'));
    await until(async () => Math.abs(await sizePosition() - await segmentWidth()) < 1, 'indicator settles after repeated changes');
    assert.equal(await js('document.querySelector("#size-large").checked'), true);
    await click(segment('theme-dark'));
    assert.equal(await js('document.documentElement.dataset.theme'), 'dark');
    await js('fixture.appLanguageTrack = document.getElementById("language-en").closest(".segment-track")');
    await click(segment('language-ms'));
    assert.equal(await js('document.documentElement.lang'), 'ms-MY');
    assert.equal(await js('fixture.appLanguageTrack === document.querySelector("#language-ms").closest(".segment-track")'), true);
    assert.equal(await text('#settings-title'), 'Tetapan');
    await click(segment('language-zh'));
    assert.equal(await text('#settings-title'), '设置');
    await click(segment('language-en'));
    await click(segment('speechVoice-female'));
    await load('/#settings');
    await wait('#settings');
    assert.equal(await js('document.querySelector("#speechVoice-female").checked'), true);
    assert.equal(await js('document.querySelector("#size-large").checked && document.querySelector("#theme-dark").checked'), true);
    await viewport(320, 640);
    await click(segment('size-largest'));
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    assert.equal(await js(`(() => {
      const labels = [...document.querySelectorAll('[aria-labelledby="language-title"] .segment-track label')];
      return new Set(labels.map(label => label.getBoundingClientRect().top)).size;
    })()`), 1);
    await until(async () => Math.abs(await sizePosition() - 2 * await segmentWidth()) < 1, 'largest-text indicator settles');
    assert.equal(await js(`(() => {
      const words = document.createRange();
      words.selectNodeContents(document.querySelector('#size-regular + svg + span'));
      return words.getClientRects().length;
    })()`), 1, 'the Regular label stays readable at 320px in the largest setting');
    await screenshot('settings-dark-largest');
    await cdp('Emulation.setEmulatedMedia', { features: [{name:'prefers-reduced-motion', value:'reduce'}] });
    await click(segment('size-regular'));
    assert.equal(await sizePosition(), 0);
    await cdp('Emulation.setEmulatedMedia', { features: [{name:'prefers-reduced-motion', value:'no-preference'}] });
    await click(segment('theme-light'));
    await click(segment('speechVoice-male'));
    await viewport(390, 844);
    report('four stable sliding groups, live and saved values, rapid changes, dark largest 320px layout and immediate reduced-motion selection');
    await click('#nav-action');
    await wait('#talk');
    assert.equal(await exists('.talk-wrap[data-guide="true"]'), true);
    report('Talk invitation expands with its halo, settles after two cycles and returns on Home');
  }
  if (liveTts) {
    await click('#nav-action');
    await wait('#speechVoice-male + svg + span');
    assert.equal(await js('document.querySelector("#speechVoice-male").checked'), true);
    if (voice === 'female') await click('#speechVoice-female + svg + span');
    assert.equal(await js('document.querySelector("[name=onlineSpeech]").checked'), true);
    await click('#nav-action');
  }
  await click('#talk');
  assert.equal(await exists('.talk-wrap[data-guide="true"]'), false);
  const stopRecording = '#talk[data-recording="true"]';
  await wait(stopRecording);
  assert.equal(await visible('.wave'), true);
  assert.equal(await js('fixture.requests.filter(r => r.action === "v1-transcribe" && r.method === "POST").length'), 0);
  await delay(liveAudio ? 4200 : 320);
  await click(stopRecording);
  assert.equal(await exists('.wave'), false);
  if (!liveAudio) {
    assert.match(await text('#talk-label'), /Turning speech/);
    await click('#talk-status');
    assert.equal(await exists('#talk'), false, 'a repeated tap at the Stop location does not cancel transcription');
  }
  await until(async () => await exists('.results-panel') || await exists('#compose-form'), 'transcript and suggestions', 65000);
  assert.equal(await exists('#compose-form'), false, 'usable speech skips the composer: '
    + await text('#work-hint') + ' (ASR status: ' + await js('fixture.asrStatuses.at(-1)') + ')');
  assert.equal(await js('fixture.requests.filter(r => r.action === "v1-transcribe" && r.method === "POST" && r.bytes > 0).length'), 1);
  if (!liveAudio) {
    const capture = await js('fixture.capture');
    const bytes = await js('fixture.requests.find(r => r.action === "v1-transcribe" && r.method === "POST").bytes');
    assert.deepEqual(capture, { mime: 'audio/wav', consent: 'gemini-fictional-v1', riff: 0x52494646,
      size: bytes - 8, channels: 1, rate: 16000, bits: 16 });
  }
  assert.equal(await exists('[data-action="allow-ai"], [data-action="allow-mic"], #speech-consent'), false);
  const count = await js('document.querySelectorAll(".candidate-option").length');
  assert.ok(count <= 3);
  if (!journeyCase) assert.ok(count > 0, await text('#communication'));
  assert.equal(await js('fixture.synth.starts'), 0);
  assert.match(await text('#transcript-edit'), /Heard/);
  report(liveAudio ? 'Chrome PCM WAV → live Gemini ASR → Java suggestions' : 'Chrome PCM WAV → stub ASR reply → real Java suggestions');
  if (liveAudio) {
    const transcript = await js('fixture.transcriptions.at(-1)');
    const suggestionWords = await js('fixture.requests.find(r => r.action === "v1-suggest").words');
    assert.equal(typeof transcript.refinement?.changed, 'boolean');
    assert.equal(suggestionWords, transcript.refinement.changed ? transcript.refinement.text : transcript.text);
    const expectedRefinement = process.env.MYWORDS_UX_EXPECT_REFINEMENT;
    if (journeyCase || expectedRefinement) {
      console.log('Synthetic ASR and refinement:', JSON.stringify({ transcript, suggestionWords }));
    }
    if (expectedRefinement) {
      assert.equal(transcript.refinement.changed, true);
      assert.equal(transcript.refinement.text.toLowerCase().replace(/[.!?]+$/, ''), expectedRefinement.toLowerCase());
    }
    console.log('Transcript refinement changed wording:', transcript.refinement.changed);
    console.log('Java assistance after ASR:', await js('fixture.responses.at(-1).assistance'));
    if (journeyCase) {
      const candidate = '#candidate-0';
      const result = await js('fixture.responses.at(-1)');
      const offered = await exists(candidate);
      const phrase = offered ? await text(candidate + ' .candidate-text') : suggestionWords;
      if (offered) await click(candidate);
      else {
        await click('#transcript-edit');
        await click('[data-action="speak-own"]');
      }
      await until(() => js('fixture.requests.some(r => r.action === "v1-speak" && r.method === "POST")'),
        'selection starts a real online TTS request');
      await until(() => js('fixture.audio[0]?.ended'), 'real output audio ended');
      const [audio] = await js('fixture.audio');
      assert.ok(audio.duration > 0 && audio.nonSilent && audio.running && !audio.stopped);
      assert.deepEqual(await js('fixture.wavReplies'), [{ status: 200, type: 'audio/wav' }]);
      const [speech, ...more] = await js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST")');
      assert.deepEqual(more, []);
      assert.equal(speech.speechText, phrase);
      assert.equal(speech.voice, voice);
      assert.deepEqual(errors, []);
      console.log('JOURNEY ' + JSON.stringify({
        id: journeyCase, assistance: result.assistance, action: result.action,
        candidates: result.suggestions.map(item => item.text), played: phrase, voice,
        speechLanguage: speech.language, audioSeconds: audio.duration
      }));
    } else if (liveTts) {
      const candidate = '#candidate-0';
      const phrase = await text(candidate + ' .candidate-text');
      const speechRequests = () => js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST")');
      assert.deepEqual(await speechRequests(), []);
      await click(candidate);
      await until(() => js('fixture.audio[0]?.ended'), 'real output audio ended');
      assert.match(await text('#final-status'), /online/i);
      assert.equal(await exists('.results-panel'), true);
      assert.equal(await js(query(candidate) + '.getAttribute("aria-pressed")'), 'true');
      await click(candidate);
      await until(() => js('fixture.audio.length === 2'), 'repeat real output audio starts');
      await click('#stop-result');
      await until(() => js('fixture.audio[1]?.stopped && fixture.audio[1].ended'), 'real output audio stopped');
      assert.match(await text('#final-status'), /stopped/i);
      const audio = await js('fixture.audio');
      for (const play of audio) assert.ok(play.duration > 0 && play.nonSilent && play.running, JSON.stringify(play));
      assert.equal(audio[0].stopped, false);
      assert.deepEqual(await js('fixture.wavReplies'), Array.from({ length: 2 }, () => ({ status: 200, type: 'audio/wav' })));
      assert.deepEqual((await speechRequests()).map(r => [r.speechText, r.voice]), [[phrase, voice], [phrase, voice]]);
      await click('[data-action="reject"]');
      await wait('#undo-0');
      assert.equal((await speechRequests()).length, 2);
      await click('#undo-0');
      assert.equal(await text(candidate + ' .candidate-text'), phrase);
      const countRequests = () => js('fixture.requests.filter(r => r.action === "v1-suggest").length');
      const previous = await countRequests();
      await click('#retry');
      await until(async () => (await countRequests()) > previous && await exists('.results-panel'), 'real retry result');
      assert.equal((await speechRequests()).length, 2);
      await click('[data-action="talk-again"]');
      await wait(stopRecording);
      await click('#type');
      await wait('#compose-form');
      report('real ILMU WAV playback and repeat on Chrome output, Stop, rejection, Undo, Try again and Talk again');
    }
    if (!journeyCase) {
      if (!(await exists('#compose-form'))) {
        await click('[data-action="close"]');
        await click('#type');
      }
      await fill('#words', 'printer, paper');
      await click('#compose-form [type="submit"]');
      await wait('.results-panel');
      assert.equal(await js('fixture.responses.at(-1).assistance'), 'online', 'ILMU live sentence generation');
      assert.ok(await exists('.candidate-option[data-action="speak-candidate"]'));
      report('live ILMU sentence generation with explicit consent');

      if (liveTts) {
        const otherVoice = voice === 'male' ? 'female' : 'male';
        const selectedVoice = name => js(query('#speechVoice-' + name) + '.checked');
        const speechRequests = () => js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST")');
        await click('#nav-action');
        await wait('#speechVoice-' + otherVoice + ' + svg + span');
        assert.equal(await selectedVoice(voice), true);
        await click('#speechVoice-' + otherVoice + ' + svg + span');
        const priorAudio = await js('fixture.audio.length');
        await click('#preview-voice');
        await until(() => js(`fixture.audio[${priorAudio}]?.ended`), 'live voice preview ends');
        assert.equal((await speechRequests()).at(-1).voice, otherVoice);
        assert.match(await text('#preview-status'), /online/i);

        await load();
        await click('#nav-action');
        await wait('input[name="onlineSpeech"]');
        assert.equal(await selectedVoice(otherVoice), true);
        assert.equal(await js('document.querySelector("[name=onlineSpeech]").checked'), true);
        await click('#nav-action');
        await click('[data-need="water"]');
        await wait('#quick-output');
        await until(() => js('fixture.audio[0]?.ended'), 'live Quick Needs audio ends');
        assert.deepEqual((await speechRequests()).map(r => [r.speechText, r.voice, r.language]),
          [[await text('#quick-phrase'), otherVoice, 'en']]);
        assert.match(await text('#quick-status'), /online/i);
        report('male/female switching, real voice preview, saved consent and exact Quick Needs playback');
      }
    }
    assert.deepEqual(errors, []);
  } else {
    const candidate = '#candidate-0';
    await screenshot('suggestions-mobile');
    await click('[data-action="reject"]');
    assert.equal(await js('fixture.synth.starts'), 0);
    await click('#undo-0');
    const phrase = await text(candidate + ' .candidate-text');
    await click(candidate);
    await wait('.candidate[data-playback="speaking"]');
    await click(candidate);
    assert.deepEqual(await js('fixture.synth.history'), [phrase], 'a second tap on the speaking card is ignored');
    assert.equal(await js('fixture.synth.current.text'), phrase);
    await click('#stop-result');
    assert.match(await text('#final-status'), /stopped/i);
    await click(candidate);
    await js('fixture.synth.current.onend()');
    assert.equal(await exists('.results-panel'), true);
    assert.equal(await js(query(candidate) + '.getAttribute("aria-pressed")'), 'true');
    assert.match(await text('#final-status'), /Spoken/);
    await js('fixture.synth.fail = true');
    await click(candidate);
    await wait('#stop-result:not(:disabled)');
    assert.match(await text('#stop-result'), /Retry audio/);
    await click('#stop-result');
    await wait('.candidate[data-playback="speaking"]');
    assert.equal(await js('fixture.synth.starts'), 4);
    await click('[data-action="reject"]');
    await js('fixture.failSuggest = true');
    await click('#retry');
    await wait('#undo-0');
    assert.match(await text('#communication'), /Your suggestions are still here/);
    await click('#undo-0');
    await js('fixture.failSuggest = false');
    report('tap-to-speak, repeated taps, stop, repeat, completion, failure and retry; Not right and Undo');

    await click('#transcript-edit');
    await fill('#words', 'porridge');
    await click('[data-action="speak-own"]');
    assert.equal(await js('fixture.synth.current.text'), 'porridge');
    await click('#spoken-words-form [type="submit"]');
    await wait('#candidate-0');
    const getSuggestions = () => js('fixture.requests.filter(r => r.action === "v1-suggest").map(r => r.words)');
    const before = (await getSuggestions()).length;
    await click('#retry');
    await until(async () => (await getSuggestions()).length === before + 1 && await exists('.results-panel'), 'first regeneration');
    assert.equal((await getSuggestions()).at(-1), 'porridge');
    assert.equal(await exists('.candidate-option'), false, 'previous local result is filtered');
    assert.equal(await exists('#retry'), false, 'no repeat request once the offline phrasebook is exhausted');
    assert.match(await text('#work-hint'), /Say your own words, add a word, or tap a Quick need/);
    assert.equal(await visible('.result-actions [data-action="speak-own"]'), true, 'no-result screen offers the own words');
    assert.equal(await visible('#transcript-edit'), true);
    assert.equal(await visible('[data-action="talk-again"]'), true);
    await click('[data-action="talk-again"]');
    await wait(stopRecording);
    await js('fixture.transcript = "[BLANK_AUDIO]"');
    await delay(320);
    await click(stopRecording);
    await wait('#compose-form');
    assert.match(await text('#work-hint'), /No words/i);
    assert.equal((await getSuggestions()).length, before + 1);
    assert.equal(await js(query('#words') + '.value'), '');
    report('edit, original playback, regeneration cap, new recording and unusable transcript recovery');

    await fill('#words', 'tired need rest');
    await click('#compose-form [type="submit"]');
    await wait('#candidate-0');
    assert.match(await text('#candidate-0'), /need to rest/i);
    await js('fixture.transcript = "penat nak rehat"');
    await click('[data-action="talk-again"]');
    await wait(stopRecording);
    await delay(320);
    await click(stopRecording);
    await wait('#candidate-0');
    assert.match(await text('#candidate-0'), /nak rehat/i);
    report('Type and Talk still suggest rest-related phrases from Offline Intelligence');

    await js('fixture.bell = document.querySelector("#call .call-bell-body")');
    assert.equal(await text('#call'), 'Call for attention');
    await click('#call');
    await wait('#call[data-ringing="true"]');
    assert.match(await text('#call'), /Calling….*Tap to stop/s);
    assert.equal(await js('fixture.bell === document.querySelector("#call .call-bell-body")'), true);
    assert.equal(await js('document.querySelector("#call").getAttribute("aria-label")'), 'Calling… Tap to stop');
    await until(() => js(`(() => {
      const bell = document.querySelector('.call-bell-body');
      const lines = document.querySelector('.call-bell-lines');
      return Math.abs(new DOMMatrix(getComputedStyle(bell).transform).b) > .1
        && Number(getComputedStyle(lines).opacity) > .3;
    })()`), 'bell and side lines visibly ring');
    await click('#call');
    assert.equal(await exists('#call[data-active="true"]'), false);
    assert.equal(await text('#call'), 'Call for attention');
    assert.equal(await js('getComputedStyle(document.querySelector(".call-bell-lines")).visibility'), 'hidden');
    assert.equal(await js('fixture.chimeNotes.length === 4 && fixture.chimeNotes.every(n => n.stopped)'), true);
    await click('#call');
    await wait('#call[data-ringing="true"]');
    await until(async () => /Chime played/.test(await text('#notice')), 'chime end callback', 6000);
    assert.equal(await text('#call'), 'Call for attention');
    assert.equal(await exists('#call[data-ringing="true"]'), false);
    assert.deepEqual(await js(`fixture.chimeNotes.slice(4).map(n => [
      Number((n.at - fixture.chimeNotes[4].at).toFixed(2)), Math.round(n.pitch)
    ])`), [[0, 523], [.34, 698], [1.39, 523], [1.73, 698]]);
    await js(`(() => {
      const call = document.querySelector('#call');
      call.click();
      call.click();
      call.click();
      call.click();
    })()`);
    assert.equal(await js('fixture.chimeNotes.length === 16 && fixture.chimeNotes.every(n => n.stopped)'), true);
    assert.equal(await exists('#call[data-ringing="true"]'), false);
    await js('fixture.failChime = true');
    await click('#call');
    assert.match(await text('#call'), /Sound unavailable/);
    assert.equal(await exists('#call[data-ringing="true"]'), false);
    await js('fixture.failChime = false');
    await until(async () => (await text('#call')) === 'Call for attention', 'failure status clears', 3000);
    report('native chime schedule, retained bell, synchronized motion, Stop, failure, completion and rapid taps');

    const urgentTile = '[data-need="urgentHelp"]';
    assert.equal(await js('document.querySelector("[data-need=help]").nextElementSibling.dataset.need'), 'urgentHelp');
    const tileSize = () => js(`(() => { const tile = ${query(urgentTile)};
      return [tile.offsetWidth, tile.offsetHeight, tile.offsetTop]; })()`);
    const initialSize = await tileSize();
    const ttsCount = await js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST").length');
    await click('[data-need="help"]');
    assert.equal(await js('fixture.synth.current.text'), 'I need help, please.');
    await click('#call');
    await wait('#call[data-ringing="true"]');
    const chimeCount = await js('fixture.chimeNotes.length');
    await click(urgentTile);
    await until(async () => /Alert playing/.test(await text('#quick-status')), 'local urgent clip plays');
    assert.equal(await text('#quick-phrase'), 'Please help me now!');
    assert.equal(await exists(urgentTile + '[aria-pressed="true"]'), true);
    assert.equal(await js(query(urgentTile) + '.getAttribute("aria-label")'), 'Urgent help · Tap to stop');
    assert.deepEqual(await tileSize(), initialSize);
    assert.equal(await visible('#quick-stop'), false);
    assert.equal(await exists('#call[data-ringing="true"]'), false);
    assert.equal(await js('fixture.chimeNotes.slice(-4).every(note => note.stopped)'), true);
    assert.equal(await js('fixture.synth.current'), null);
    assert.equal(await js('new URL(fixture.urgentClips[0].currentSrc).pathname'), '/urgent-help-en-male.wav');
    const duration = await js('fixture.urgentClips[0].duration');
    assert.ok(duration >= 6 && duration <= 8, `unexpected alert duration ${duration}`);
    await click('[data-need="help"]');
    await click('#call');
    assert.equal(await exists(urgentTile + '[aria-pressed="true"]'), true);
    assert.equal(await js('fixture.chimeNotes.length'), chimeCount);
    assert.equal(await js('fixture.synth.current'), null);
    await screenshot('urgent-playing-mobile');
    await click(urgentTile);
    assert.equal(await js('fixture.urgentClips[0].paused'), true);
    assert.equal(await exists(urgentTile + '[aria-pressed="false"]'), true);

    await click(urgentTile);
    await until(async () => /Alert finished/.test(await text('#quick-status')), 'urgent clip finishes', 10000);
    assert.equal(await exists(urgentTile + '[aria-pressed="false"]'), true);
    assert.equal(await js('fixture.urgentClips[1].ended'), true);
    await js('fixture.failUrgent = true');
    await click(urgentTile);
    await until(async () => /Sound unavailable/.test(await text('#quick-status')), 'local urgent audio unavailable');
    assert.equal(await text('#quick-phrase'), 'Please help me now!');
    assert.equal(await exists(urgentTile + '[aria-pressed="false"]'), true);
    assert.equal(await js('fixture.requests.filter(r => r.action === "v1-speak" && r.method === "POST").length'), ttsCount);
    report('manual urgent help plays offline, wins audio priority, stops, completes and retains the visible message on failure');

    await js('localStorage.setItem("mywords-v1:preferences", JSON.stringify({size:"largest",theme:"dark",language:"ms"}))');
    await viewport(320, 844);
    await load();
    await until(() => js(`new DOMMatrix(getComputedStyle(document.querySelector('.talk-wrap')).transform).a > 1.025`),
      'invitation expands at 320px with largest dark text');
    await screenshot('talk-dark-largest-320');
    const pausedTypePosition = await js('document.querySelector("#type").getBoundingClientRect().top + window.scrollY');
    await click('#call');
    await wait('#call[data-ringing="true"]');
    assert.equal(await exists('.talk-wrap[data-guide="true"]'), false);
    assert.equal(await js('document.querySelector("#type").getBoundingClientRect().top + window.scrollY'), pausedTypePosition);
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    await screenshot('call-dark-largest-320');
    await click('#call');

    await cdp('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] });
    await viewport(320, 568);
    await load();
    assert.equal(await js('getComputedStyle(document.querySelector(".talk-wrap"), "::before").display'), 'none');
    assert.equal(await js('getComputedStyle(document.querySelector(".talk-wrap")).transform'), 'none');
    assert.equal(await js('document.documentElement.dataset.size'), 'largest');
    assert.deepEqual(await quickNeedsRows(), expectedNeeds);
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    const noTile = '[data-need="no"]';
    assert.ok(await js(query(noTile) + '.getBoundingClientRect().bottom > innerHeight'));
    await js(query(noTile) + '.scrollIntoView({block:"end"})');
    await until(() => js('scrollY > 0 && ' + query(noTile) + '.getBoundingClientRect().bottom <= visualViewport.height + 1'),
      'last Quick Needs tile is reachable by scrolling with largest text');
    for (const width of [320, 430, 768]) {
      await viewport(width, 920);
      assert.equal(await js('document.documentElement.scrollWidth'), width);
      await screenshot('home-dark-largest-' + width);
    }
    await viewport(320, 844);
    const idleCallLayout = await js('document.querySelector("#call").offsetHeight');
    await js('document.querySelector("#call").focus()');
    assert.equal(await js('document.activeElement.id'), 'call');
    const callSpace = { key: ' ', code: 'Space', windowsVirtualKeyCode: 32 };
    await cdp('Input.dispatchKeyEvent', { ...callSpace, type: 'keyDown', text: ' ', unmodifiedText: ' ' });
    await cdp('Input.dispatchKeyEvent', { ...callSpace, type: 'keyUp' });
    await until(async () => await exists('#call[data-ringing="true"]')
      || /Bunyi tidak tersedia/.test(await text('#call')), 'keyboard starts the chime');
    assert.equal(await exists('#call[data-ringing="true"]'), true, await text('#call'));
    assert.match(await text('#call'), /Memanggil….*Tekan untuk berhenti/s);
    assert.equal(await js('getComputedStyle(document.querySelector(".call-bell-body")).animationName'), 'none');
    assert.equal(await js('getComputedStyle(document.querySelector(".call-bell-lines")).visibility'), 'visible');
    assert.equal(await js('document.querySelector("#call").offsetHeight'), idleCallLayout);
    assert.equal(await js('document.activeElement.id'), 'call');
    assert.equal(await js('getComputedStyle(document.querySelector("#call")).outlineStyle'), 'solid');
    await screenshot('call-dark-largest-reduced-320');
    await click('#call');
    report('320px largest Malay text, keyboard focus and static reduced-motion ringing state');

    const urgentMobileSize = await tileSize();
    await js(query(urgentTile) + '.focus()');
    await cdp('Input.dispatchKeyEvent', { ...callSpace, type: 'keyDown', text: ' ', unmodifiedText: ' ' });
    await cdp('Input.dispatchKeyEvent', { ...callSpace, type: 'keyUp' });
    await until(async () => /Isyarat sedang dimainkan/.test(await text('#quick-status')), 'Malay urgent audio plays by keyboard');
    assert.equal(await text('#quick-phrase'), 'Tolong bantu saya sekarang!');
    assert.equal(await js('new URL(fixture.urgentClips[0].currentSrc).pathname'), '/urgent-help-ms-male.wav');
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    assert.deepEqual(await tileSize(), urgentMobileSize);
    await screenshot('urgent-dark-largest-reduced-320');
    await click(urgentTile);
    await js('fixture.alternate = true');
    await click('#type');
    await fill('#words', 'porridge');
    await click('#compose-form [type="submit"]');
    await wait('.results-panel');
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    assert.ok(await js('Array.from(document.querySelectorAll(".results-panel button")).filter(b => b.checkVisibility({visibilityProperty:true})).every(b => b.getBoundingClientRect().height >= 44 && b.getBoundingClientRect().width >= 44)'));
    await screenshot('results-dark-largest-320');
    await js('document.querySelector("#candidate-0").focus()');
    assert.equal(await js('document.activeElement.id'), 'candidate-0');
    const space = { key: ' ', code: 'Space', windowsVirtualKeyCode: 32 };
    await cdp('Input.dispatchKeyEvent', { ...space, type: 'keyDown', text: ' ', unmodifiedText: ' ' });
    await cdp('Input.dispatchKeyEvent', { ...space, type: 'keyUp' });
    await wait('#stop-result:not(:disabled)');
    const stopBounds = await js('(() => { const b = document.querySelector("#stop-result").getBoundingClientRect(); return [b.top, b.bottom, innerHeight]; })()');
    assert.ok(stopBounds[0] >= 0 && stopBounds[1] <= stopBounds[2], 'Stop audio stays in the viewport');
    await js('fixture.previousUtterance = fixture.synth.current');
    await click('#candidate-1');
    await js('fixture.previousUtterance.onend()');
    await wait('.candidate[data-index="1"][data-playback="speaking"]');
    assert.equal(await js('fixture.synth.current.text'), 'Saya nak berehat.');
    await click('#stop-result');
    await click('[data-need="water"]');
    await wait('#quick-output');
    assert.match(await text('#quick-phrase'), /air kosong/);
    report('keyboard playback, switching sentences, Quick Needs, reduced motion, dark theme, largest Malay text, no horizontal overflow and 44px result controls');

    await js('localStorage.setItem("mywords-v1:preferences", JSON.stringify({size:"largest",theme:"dark"}));'
      + 'sessionStorage.setItem("test-speech-offer", "yes");');
    for (const ai of ['allow', 'decline']) {
      for (const voiceChoice of ['allow', 'decline']) {
        await js('localStorage.removeItem(MyWordsServices.localData.aiConsentStorageKey);'
          + 'localStorage.removeItem(MyWordsServices.localData.speechConsentStorageKey)');
        await viewport(320, 640);
        await load();
        await wait('#welcome');
        assert.equal(await js('getComputedStyle(document.querySelector(".welcome-mark")).animationName'), 'none');
        assert.equal(await js('document.documentElement.scrollWidth'), 320);
        await screenshot('welcome-dark-largest-reduced');
        await choose(ai, voiceChoice);
        await click(water);
        if (voiceChoice === 'allow') {
          await onlineStatus();
          assert.equal((await speechRequests())[0].voice, 'male');
        } else {
          await deviceStatus();
          assert.equal(await js('fixture.synth.current.rate'), .88);
        }
        assert.equal((await speechRequests()).length, voiceChoice === 'allow' ? 1 : 0);
        await click('#quick-stop');
        await click('#type');
        await fill('#words', 'printer, paper');
        await click('#compose-form [type="submit"]');
        await wait('.results-panel');
        assert.equal(await js('fixture.requests.filter(r => r.action === "v1-suggest").at(-1).online'), String(ai === 'allow'));
        assert.equal(await exists('#speech-consent, [data-action="allow-ai"]'), false);
        await click('#nav-action');
        await wait('[name="aiAssistance"]');
        assert.equal(await js(query('[name="aiAssistance"]') + '.checked'), ai === 'allow');
        assert.equal(await js(query('[name="onlineSpeech"]') + '.checked'), voiceChoice === 'allow');
        await load('/#welcome');
        await click('#try-demo');
        await wait('#talk');
        assert.equal(await visible('#setup'), false);
        if (ai === 'decline') {
          await click('#talk');
          await wait('#compose-form');
          assert.match(await text('#work-hint'), /Settings/);
          assert.equal(await js('fixture.requests.some(r => r.action === "v1-transcribe")'), false);
        }
      }
    }
    report('all four consent combinations, independent services, remembered settings and returning Demo entry');

    await js('localStorage.removeItem(MyWordsServices.localData.aiConsentStorageKey)');
    await load();
    await click('#try-demo');
    await wait('#setup');
    assert.equal(await exists('#setup input[name="ai"]:checked'), false);
    assert.equal(await exists('#setup input[name="voice"][value="decline"]:checked'), true);
    assert.equal(await js('document.documentElement.scrollWidth'), 320);
    await screenshot('setup-dark-largest-reduced');
    await click(radio('ai', 'allow'));
    await click(radio('voice', 'allow'));
    await click('#get-started');
    await wait('#talk');
    await click(water);
    await onlineStatus();
    await click('#quick-stop');
    await js('fixture.failSpeech = true');
    await click(water);
    await deviceStatus();
    await click('#quick-stop');
    await js('Object.defineProperty(navigator, "onLine", { configurable:true, value:false })');
    await click(water);
    await deviceStatus();
    assert.equal((await speechRequests()).length, 2);
    await click('#quick-stop');
    await js('delete navigator.onLine; fixture.failSpeech = false');
    await click(water);
    await onlineStatus();
    assert.equal((await speechRequests()).length, 3);
    await click('#quick-stop');
    await js('fixture.holdSpeech = true');
    await click(water);
    await until(async () => (await speechRequests()).length === 4, 'online speech is pending');
    await js(`(() => {
      const otherPage = document.createElement('iframe');
      otherPage.hidden = true;
      document.body.append(otherPage);
      otherPage.contentWindow.localStorage.setItem(MyWordsServices.localData.speechConsentStorageKey, '0');
      otherPage.remove();
    })()`);
    await until(() => js('fixture.speechAborted === true'), 'withdrawal in another page aborts online speech');
    await click('#nav-action');
    await wait('[name="aiAssistance"]');
    await click('[name="aiAssistance"]');
    await load();
    await click(water);
    await deviceStatus();
    assert.equal((await speechRequests()).length, 0);
    await click('#talk');
    await wait('#compose-form');
    assert.match(await text('#work-hint'), /Settings/);
    assert.equal(await js('fixture.requests.some(r => r.action === "v1-transcribe")'), false);
    report('old voice refusal preserved, device fallback and recovery, Settings withdrawal and cancellation across pages');

    await fill('#words', 'unsaved words before logout');
    await click('#nav-action');
    await wait('#settings');
    await click('#preview-voice');
    await until(() => js('Boolean(fixture.synth.current)'), 'Settings voice preview active before logout');
    await click('#log-out');
    await wait('#welcome');
    assert.equal(await js('fixture.synth.current'), null);
    await load('/#home');
    await wait('#welcome');
    await click('#try-demo');
    await wait('#talk');
    assert.equal(await visible('#setup'), false);
    await click('#type');
    assert.equal(await js(query('#words') + '.value'), '');
    const logoutStorageEvent = () => js(`(() => {
      const otherPage = document.createElement('iframe');
      otherPage.hidden = true;
      document.body.append(otherPage);
      otherPage.contentWindow.localStorage.setItem(MyWordsServices.localData.demoPausedStorageKey, 'true');
      otherPage.remove();
    })()`);
    await fill('#words', 'fictional pending request');
    await js('fixture.holdSuggestion = true');
    await click('#compose-form [type="submit"]');
    await until(() => js('typeof fixture.releaseSuggestion === "function"'), 'pending suggestion started');
    await logoutStorageEvent();
    await wait('#welcome');
    await js('fixture.releaseSuggestion()');
    await click('#try-demo');
    await wait('#talk');
    assert.equal(await exists('.results-panel'), false);
    await click('#call');
    await wait('#call[data-ringing="true"]');
    await logoutStorageEvent();
    await wait('#welcome');
    assert.equal(await js('fixture.chimeNotes.slice(-4).every(note => note.stopped)'), true);
    await click('#try-demo');
    await wait('#talk');
    await click('#nav-action');
    await wait('[name="aiAssistance"]');
    assert.equal(await js(query('[name="onlineSpeech"]') + '.checked'), false);
    await click('[name="aiAssistance"]');
    await click('#nav-action');
    await click('#talk');
    await wait(stopRecording);
    await logoutStorageEvent();
    await wait('#welcome');
    assert.ok(await js('fixture.lastMic.getTracks().every(track => track.readyState === "ended")'));
    report('logout stops speech, chime and recording, suppresses late results, preserves consent and returns directly to a clean demo');
    assert.deepEqual(errors, []);
  }
  console.log('Evidence:', evidence);
} finally {
  socket?.close();
  chrome.kill();
}
