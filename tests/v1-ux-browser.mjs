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
  async function load() {
    const previous = await js('performance.timeOrigin');
    await cdp('Page.navigate', { url: origin + '/' });
    await until(async () => {
      try { return await js('performance.timeOrigin') !== previous && await exists('#talk'); }
      catch { return false; }
    }, 'homepage');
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
        if (method === 'POST') await new Promise(resolve => setTimeout(resolve, 250));
        return Response.json(method === 'GET' ? { available: true } : { text: window.fixture.transcript });
      }
      if (action === 'v1-suggest' && window.fixture.failSuggest) throw Error('Fixture service outage');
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
  await viewport(390, 844);
  await load();
  assert.equal(await js('getComputedStyle(document.querySelector(".talk-wrap"), "::before").animationIterationCount'), '2');
  const size = await js('(() => { const b = document.querySelector("#talk").getBoundingClientRect();'
    + 'return {x:Math.floor(b.left)-13,y:Math.floor(b.top)-13,width:Math.ceil(b.width)+26,height:Math.ceil(b.height)+26,scale:1}; })()');
  if (!liveAudio) {
    for (let i = 0; i < 12; i++) {
      await screenshot('ripple-' + String(i).padStart(2, '0'), size);
      await delay(130);
    }
  }
  if (liveTts) {
    await click('#nav-action');
    await wait('#speechVoice-male + svg + span');
    assert.equal(await js('document.querySelector("#speechVoice-male").checked'), true);
    if (voice === 'female') await click('#speechVoice-female + svg + span');
    await click('input[name="onlineSpeech"]');
    assert.equal(await js('document.querySelector("[name=onlineSpeech]").checked'), true);
    await click('#nav-action');
  }
  await click('#talk');
  assert.equal(await exists('.talk-wrap[data-guide="true"]'), false);
  assert.match(await text('#work-hint'), /ILMU/);
  await click('[data-action="allow-mic"]');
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
  await until(async () => await exists('.results-panel') || await exists('[data-action="allow-ai"]')
    || await exists('#compose-form'), 'transcript and suggestions', 65000);
  assert.equal(await exists('#compose-form'), false, 'usable speech skips the composer: '
    + await text('#work-hint') + ' (ASR status: ' + await js('fixture.asrStatuses.at(-1)') + ')');
  assert.equal(await js('fixture.requests.filter(r => r.action === "v1-transcribe" && r.method === "POST" && r.bytes > 0).length'), 1);
  if (await exists('[data-action="allow-ai"]')) {
    assert.equal(await js('fixture.requests.filter(r => r.action === "v1-suggest" && r.online === "true").length'), 0);
    await click(liveAudio ? '[data-action="allow-ai"]' : '[data-action="offline-only"]');
    await wait('.results-panel');
  }
  const count = await js('document.querySelectorAll(".candidate-option").length');
  assert.ok(count <= 3);
  if (!journeyCase) assert.ok(count > 0, await text('#communication'));
  assert.equal(await js('fixture.synth.starts'), 0);
  assert.match(await text('#transcript-edit'), /Heard/);
  report(liveAudio ? 'Chrome MediaRecorder → live ILMU ASR → Java suggestions' : 'Chrome MediaRecorder → stub ASR reply → real Java suggestions');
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
      if (!(await js('fixture.requests.some(r => r.online === "true")'))) {
        await click('[data-action="allow-ai"]');
      }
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
        assert.equal(await js('document.querySelector("[name=onlineSpeech]").checked'), false);
        await click('input[name="onlineSpeech"]');
        await click('#nav-action');
        await click('[data-need="water"]');
        await wait('#quick-output');
        await until(() => js('fixture.audio[0]?.ended'), 'live Quick Needs audio ends');
        assert.deepEqual((await speechRequests()).map(r => [r.speechText, r.voice, r.language]),
          [[await text('#quick-phrase'), otherVoice, 'en']]);
        assert.match(await text('#quick-status'), /online/i);
        report('male/female switching, real voice preview, preference persistence, fresh consent and exact Quick Needs playback');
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
    assert.match(await text('#work-hint'), /Edit your words or talk again/);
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

    await click('#call');
    await wait('#call[data-active="true"]');
    assert.match(await text('#call'), /Stop call/);
    await click('#call');
    assert.equal(await exists('#call[data-active="true"]'), false);
    await click('#call');
    await until(async () => /Chime played/.test(await text('#call')), 'chime end callback', 6000);
    report('real local Web Audio chime start, stop and finish');

    await cdp('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] });
    await js('localStorage.setItem("mywords-v1:preferences", JSON.stringify({size:"largest",theme:"dark",language:"ms"}))');
    await load();
    assert.equal(await js('getComputedStyle(document.querySelector(".talk-wrap"), "::before").display'), 'none');
    assert.equal(await js('document.documentElement.dataset.size'), 'largest');
    for (const width of [320, 430, 768]) {
      await viewport(width, 920);
      assert.equal(await js('document.documentElement.scrollWidth'), width);
      await screenshot('home-dark-largest-' + width);
    }
    await viewport(320, 844);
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
    assert.deepEqual(errors, []);
  }
  console.log('Evidence:', evidence);
} finally {
  socket?.close();
  chrome.kill();
}
