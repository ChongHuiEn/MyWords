import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import vm from 'node:vm';

const flush = () => new Promise(resolve => setImmediate(resolve));

function setup({ online = true } = {}) {
  const requests = [], plays = [], deviceCalls = [], sources = [], clips = [], timers = new Map();
  const audioOrder = [];
  let timer = 0;
  const window = {
    MyWordsServices: {
      backend: { session: async () => ({ partner: 'fictional' }) },
      localAudio: {
        speak(text, language, update, voice) { deviceCalls.push({ text, language, voice }); update('speaking'); },
        stopSpeech() {},
        stopFeedback() { audioOrder.push('stop cue'); }
      }
    },
    Audio: class {
      constructor(url) { this.url = url; clips.push(this); }
      play() { this.started = true; return Promise.resolve(); }
      pause() { this.stopped = true; }
    },
    AudioContext: class {
      state = 'running';
      destination = {};
      resume() { return Promise.resolve(); }
      async decodeAudioData(bytes) {
        if (bytes.byteLength === 0) throw new Error('Invalid audio fixture');
        return { duration: 1 };
      }
      createBufferSource() {
        const source = {
          connect() {}, disconnect() {},
          start() { audioOrder.push('speak'); plays.push(this); },
          stop() { this.stopped = true; }
        };
        sources.push(source);
        return source;
      }
    }
  };
  vm.runInNewContext(readFileSync(new URL('../v1/playback.js', import.meta.url), 'utf8'), {
    window, AbortController, URLSearchParams, navigator: { onLine: online },
    setTimeout(callback) { const id = ++timer; timers.set(id, callback); return id; },
    clearTimeout(id) { timers.delete(id); },
    fetch(path, options) { return new Promise(resolve => requests.push({ path, options, resolve })); }
  });
  return { playback: window.MyWordsPlayback, requests, plays, deviceCalls, sources, clips, timers, audioOrder };
}

function audio(ok = true, length = 1) {
  return { ok, headers: { get: () => 'audio/wav' }, arrayBuffer: async () => new ArrayBuffer(length) };
}

test('selected text and speech language reach cloud unchanged and one tap plays once', async () => {
  const { playback, requests, plays, audioOrder } = setup();
  const statuses = [];
  const phrase = { text: '我不要吃药。', language: 'en' };
  playback.speak(phrase, true, value => statuses.push(value));
  playback.speak(phrase, true, assert.fail);
  await flush();
  assert.equal(requests.length, 1);
  assert.equal(requests[0].path, '/api/v1-speak');
  assert.equal(requests[0].options.headers['X-MyWords-TTS-Consent'], 'yes');
  assert.equal(requests[0].options.body.get('text'), phrase.text);
  assert.equal(requests[0].options.body.get('language'), 'zh');
  requests[0].resolve(audio());
  await flush();
  assert.equal(plays.length, 1);
  assert.deepEqual(audioOrder, ['stop cue', 'speak']);
  assert.equal(playback.isSpeaking(), true);
  assert.deepEqual(statuses, ['speaking']);
  plays[0].onended();
  assert.equal(playback.isSpeaking(), false);
  assert.deepEqual(statuses, ['speaking', 'spoken']);
});

test('mixed text uses automatic synthesis and stale responses cannot play or fall back', async () => {
  const { playback, requests, plays, deviceCalls, sources } = setup();
  playback.speak({ text: '我 nak minum air.', language: 'zh' }, true, assert.fail);
  await flush();
  const first = requests[0];
  assert.equal(first.options.body.get('language'), 'auto');
  const statuses = [];
  playback.speak({ text: 'Tak sakit lah, just tired.', language: 'en' }, true, value => statuses.push(value));
  await flush();
  assert.equal(requests[1].options.body.get('language'), 'auto');
  assert.equal(first.options.signal.aborted, true);
  first.resolve(audio());
  requests[1].resolve(audio());
  await flush();
  assert.equal(plays.length, 1);
  playback.stop();
  assert.equal(sources[0].stopped, true);
  assert.deepEqual(statuses, ['speaking']);
  assert.deepEqual(deviceCalls, []);
});

test('failed, timed out, offline and declined cloud requests preserve device playback', async () => {
  for (const mode of ['failed', 'decode', 'timeout', 'offline', 'declined']) {
    const { playback, requests, deviceCalls, timers } = setup({ online: mode !== 'offline' });
    const statuses = [];
    const phrase = { text: 'Boleh tolong ambilkan air?', language: 'en', voice: 'male' };
    playback.speak(phrase, mode !== 'declined', value => statuses.push(value));
    await flush();
    if (mode === 'failed') requests[0].resolve(audio(false));
    if (mode === 'decode') requests[0].resolve(audio(true, 0));
    if (mode === 'timeout') [...timers.values()][0]();
    await flush();
    assert.deepEqual(deviceCalls, [{ text: phrase.text, language: 'ms', voice: 'male' }], mode);
    assert.equal(statuses.at(-1), 'speaking');
    assert.equal(requests.length, ['offline', 'declined'].includes(mode) ? 0 : 1);
  }
});

test('device fallback retains the selected language when the online language hint is automatic', async () => {
  const { playback, requests, deviceCalls } = setup();
  const phrase = { text: 'Apa khabar?', language: 'ms', voice: 'female' };
  playback.speak(phrase, true, () => {});
  await flush();
  assert.equal(requests[0].options.body.get('language'), 'auto');
  requests[0].resolve(audio(false));
  await flush();
  assert.deepEqual(deviceCalls, [{ text: phrase.text, language: 'ms', voice: 'female' }]);
});

test('Quick Needs forwards the fixed language and changing voice replaces an identical pending request', async () => {
  const { playback, requests, plays } = setup();
  const quick = { origin: 'quick', text: 'Ya.', language: 'ms', voice: 'female' };
  playback.speak(quick, true, assert.fail);
  await flush();
  assert.equal(requests[0].options.body.get('language'), 'ms');
  assert.equal(requests[0].options.body.get('voicePreference'), 'female');
  const statuses = [];
  playback.speak({ ...quick, voice: 'male' }, true, (...status) => statuses.push(status));
  await flush();
  assert.equal(requests[0].options.signal.aborted, true);
  assert.equal(requests[1].options.body.get('text'), 'Ya.');
  assert.equal(requests[1].options.body.get('voicePreference'), 'male');
  requests[0].resolve(audio());
  requests[1].resolve(audio());
  await flush();
  assert.equal(plays.length, 1);
  assert.deepEqual(statuses, [['speaking', 'online']]);
});

test('a busy provider falls back only for the latest selection in a three-tap burst', async () => {
  const { playback, requests, plays, deviceCalls } = setup();
  playback.speak({ text: 'Some water, please.', origin: 'final' }, true, assert.fail);
  await flush();
  playback.speak({ text: 'Can I rest?', origin: 'final' }, true, assert.fail);
  await flush();
  const latest = { text: 'I need help now.', origin: 'final', voice: 'female' };
  const statuses = [];
  playback.speak(latest, true, (...status) => statuses.push(status));
  await flush();

  assert.equal(requests.length, 3);
  assert.ok(requests.slice(0, 2).every(request => request.options.signal.aborted));
  requests[2].resolve({ status: 429, ok: false });
  await flush();
  requests[1].resolve(audio());
  requests[0].resolve(audio());
  await flush();

  assert.deepEqual(deviceCalls, [{ text: latest.text, language: 'en', voice: latest.voice }]);
  assert.deepEqual(plays, []);
  assert.deepEqual(statuses, [['audioUsingDevice', 'device'], ['speaking', 'device']]);
});

test('manual urgent help cancels pending cloud speech and plays a local language and voice clip', async () => {
  const { playback, requests, plays, clips, deviceCalls } = setup();
  playback.speak({ text: 'Some water, please.' }, true, assert.fail);
  await flush();
  const updates = [];
  playback.urgent({ language: 'ms', voice: 'female' }, status => updates.push(status));
  assert.equal(requests[0].options.signal.aborted, true);
  assert.equal(clips[0].url, '/urgent-help-ms-female.wav');
  assert.equal(clips[0].started, true);
  clips[0].onplaying();
  playback.speak({ text: 'Wait a minute.' }, false, assert.fail);
  requests[0].resolve(audio());
  await flush();
  assert.deepEqual(plays, []);
  assert.deepEqual(deviceCalls, []);
  assert.deepEqual(updates, ['urgentPlaying']);
  const stale = clips[0].onended;
  playback.stop();
  assert.equal(clips[0].stopped, true);
  stale();
  assert.deepEqual(updates, ['urgentPlaying']);
});

test('a finished or failed urgent clip releases playback without requesting online speech', () => {
  const { playback, requests, clips, timers } = setup({ online: false });
  const updates = [];
  const phrase = { language: 'zh', voice: 'male' };
  playback.urgent(phrase, status => updates.push(status));
  clips[0].onplaying();
  clips[0].onended();
  playback.urgent(phrase, status => updates.push(status));
  clips[1].onerror();
  assert.deepEqual(updates, ['urgentPlaying', 'urgentDone', 'audioUnavailable']);
  assert.equal(timers.size, 0);
  assert.deepEqual(requests, []);
});
