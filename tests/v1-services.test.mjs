import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import vm from 'node:vm';

const source = readFileSync(new URL('../v1/services.js', import.meta.url), 'utf8');

function setup({ available = true, online = true, denied = false, service = true, text = 'Tak sakit lah, just tired.',
  refinement, storage = new Map() } = {}) {
  const native = { voices: [], canceled: 0, tracksStopped: 0, requests: [] };
  const window = {
    MyWordsCopy: { locales: { en: 'en-MY', ms: 'ms-MY', zh: 'zh-MY' } },
    speechSynthesis: {
      getVoices: () => native.voices,
      cancel() { native.canceled++; },
      speak(utterance) { native.utterance = utterance; }
    }
  };
  const navigator = { onLine: online };
  if (available) {
    navigator.mediaDevices = {
      async getUserMedia() {
        if (denied) throw new DOMException('Fixture microphone denial', 'NotAllowedError');
        return { getTracks: () => [{ stop() { native.tracksStopped++; } }] };
      }
    };
    window.MediaRecorder = class {
      static isTypeSupported(type) { return type.startsWith('audio/webm'); }
      constructor(stream, options) {
        this.options = options;
        native.recorder = this;
      }
      start() { this.state = 'recording'; }
      stop() { this.state = 'inactive'; }
    };
  }
  class SpeechSynthesisUtterance {
    constructor(text) { this.text = text; }
  }
  const timers = new Map();
  let sequence = 0;
  vm.runInNewContext(source, {
    window, navigator, SpeechSynthesisUtterance, AbortController, Blob, DOMException, URLSearchParams,
    localStorage: { getItem: key => storage.get(key), setItem: (key, value) => storage.set(key, value) },
    fetch: async (url, request) => {
      native.requests.push({ url, request });
      const payload = url === '/api/session' ? { user: { hybridPreview: true, members: { Others: [{ id: 'fictional' }] } } }
        : request.method === 'POST' ? { text, refinement } : { available: service };
      return { ok: true, json: async () => payload };
    },
    setTimeout: callback => { timers.set(++sequence, callback); return sequence; },
    clearTimeout: id => timers.delete(id)
  });
  return { ...window.MyWordsServices, native, timers };
}

const flush = () => new Promise(resolve => setImmediate(resolve));

test('Talk starts visually at the recording event and uploads one clip after Stop', async () => {
  const { speech, native } = setup();
  const events = [];
  const record = speech.record(active => events.push(active), (text, state) => events.push([text, state]));
  await flush();
  assert.deepEqual(events, []);
  assert.match(native.recorder.options.mimeType, /^audio\/webm/);
  native.recorder.onstart();
  native.recorder.ondataavailable({ data: new Blob(['first']) });
  native.recorder.ondataavailable({ data: new Blob(['second']) });
  assert.equal(native.requests.filter(entry => entry.request.method === 'POST').length, 0);
  record.stop();
  record.stop();
  native.recorder.onstop();
  await flush();
  assert.equal(native.tracksStopped, 1);
  const uploads = native.requests.filter(entry => entry.url === '/api/v1-transcribe' && entry.request.method === 'POST');
  assert.equal(uploads.length, 1);
  assert.equal(await uploads[0].request.body.text(), 'firstsecond');
  assert.equal(uploads[0].request.headers['X-MyWords-Audio-Consent'], 'yes');
  assert.deepEqual(events, [true, false, ['Tak sakit lah, just tired.', 'transcribed']]);
});

test('voice preference defaults safely and survives a fresh preferences load', () => {
  const storage = new Map();
  const { localData } = setup({ storage });
  assert.equal(localData.preferences().speechVoice, 'male');
  const updated = { ...localData.preferences(), speechVoice: 'female' };
  assert.equal(localData.write('preferences', updated), true);
  assert.equal(setup({ storage }).localData.preferences().speechVoice, 'female');
  localData.write('preferences', { ...updated, speechVoice: 'voice_5' });
  assert.equal(setup({ storage }).localData.preferences().speechVoice, 'male');
});

test('installed matching-language voices respect the preference where they can', () => {
  const { localAudio, native } = setup();
  native.voices = [
    { name: 'Daniel', lang: 'en-GB', localService: true },
    { name: 'Samantha', lang: 'en-US', localService: true },
    { name: 'Amira', lang: 'ms-MY', localService: true }
  ];
  localAudio.speak('No chest pain.', 'en', assert.fail, 'female');
  assert.equal(native.utterance.voice.name, 'Samantha');
  localAudio.speak('No chest pain.', 'en', assert.fail, 'male');
  assert.equal(native.utterance.voice.name, 'Daniel');
  localAudio.speak('Tak sakit.', 'ms', assert.fail, 'male');
  assert.equal(native.utterance.voice.name, 'Amira');
});

test('Talk handles permission denial, unavailable service and cancellation without uploading', async () => {
  const cases = [
    [{ available: false }, 'voiceUnsupported'], [{ online: false }, 'voiceOffline'],
    [{ denied: true }, 'voiceBlocked'], [{ service: false }, 'voiceOffline']
  ];
  for (const [options, hint] of cases) {
    const { speech, native } = setup(options);
    const events = [];
    speech.record(assert.fail, (text, state) => events.push([text, state]));
    await flush();
    assert.deepEqual(events, [['', hint]]);
    assert.equal(native.requests.filter(entry => entry.request.method === 'POST').length, 0);
  }
  const { speech, native } = setup();
  const record = speech.record(() => {}, () => {});
  await flush();
  native.recorder.onstart();
  record.cancel();
  native.recorder.onstop();
  await flush();
  assert.equal(native.tracksStopped, 1);
  assert.equal(native.requests.filter(entry => entry.request.method === 'POST').length, 0);
});

test('Talk preserves a long transcript and reports a recording with no audio', async () => {
  const words = 'Move the blue bag. '.repeat(22) + 'Actually no, leave it there.';
  for (const [hasAudio, expected] of [[true, [words, 'voiceLong']], [false, ['', 'voiceEmpty']]]) {
    const { speech, native } = setup({ text: words });
    const result = [];
    const record = speech.record(() => {}, (text, hint) => result.push([text, hint]));
    await flush();
    native.recorder.onstart();
    if (hasAudio) native.recorder.ondataavailable({ data: new Blob(['audio']) });
    record.stop();
    native.recorder.onstop();
    await flush();
    assert.deepEqual(result, [expected]);
  }
});

test('Talk preserves raw words, validates the edit and keeps uncertain wording for review', async () => {
  const raw = 'nak makan roti plantar';
  const edited = 'nak makan roti planta';
  const corrections = [{ start: 10, end: raw.length, original: 'roti plantar', replacement: 'roti planta' }];
  const cases = [
    [{ changed: true, text: edited, requiresReview: false, corrections }, edited, null],
    [{ changed: false, text: raw, requiresReview: true, corrections }, raw, { word: 'roti planta', text: edited }],
    [{ changed: true, text: 'I have chest pain', requiresReview: false, corrections }, raw, null]
  ];
  for (const [refinement, words, review] of cases) {
    const { speech, native } = setup({ text: raw, refinement });
    const events = [];
    const record = speech.record(() => {}, (text, hint, variants) => events.push({ text, hint, variants }));
    await flush();
    native.recorder.onstart();
    native.recorder.ondataavailable({ data: new Blob(['audio']) });
    record.stop();
    native.recorder.onstop();
    await flush();
    assert.deepEqual(JSON.parse(JSON.stringify(events)), [
      { text: words, hint: 'transcribed', variants: { raw, refined: words, review } }
    ]);
  }
});

test('Talk uses the checked Mandarin span and retains the original pinyin for editing', async () => {
  const raw = 'hungry yao chi nasi lemak';
  const corrected = 'hungry 要吃 nasi lemak';
  const refinement = { changed: true, text: corrected, requiresReview: false,
    corrections: [{ start: 7, end: 14, original: 'yao chi', replacement: '要吃' }] };
  const { speech, native } = setup({ text: raw, refinement });
  const events = [];
  const record = speech.record(() => {}, (text, hint, variants) => events.push({ text, hint, variants }));
  await flush();
  native.recorder.onstart();
  native.recorder.ondataavailable({ data: new Blob(['audio']) });
  record.stop();
  native.recorder.onstop();
  await flush();
  assert.deepEqual(JSON.parse(JSON.stringify(events)), [
    { text: corrected, hint: 'transcribed', variants: { raw, refined: corrected, review: null } }
  ]);
});

test('Speak passes exact edited wording to a matching local voice and ignores old audio callbacks', () => {
  const { localAudio, native, timers } = setup();
  native.voices = [
    { lang: 'ms-MY', localService: true },
    { lang: 'zh-CN', localService: true },
    { lang: 'en-MY', localService: false }
  ];
  const old = [];
  const updated = [];
  localAudio.speak('Boleh ambilkan air?', 'ms', value => old.push(value));
  const original = native.utterance;
  original.onstart();
  localAudio.speak('请拿蓝色的杯子。', 'zh', value => updated.push(value));
  original.onend();
  assert.equal(native.utterance.text, '请拿蓝色的杯子。');
  assert.equal(native.utterance.voice.lang, 'zh-CN');
  native.utterance.onstart();
  assert.equal(timers.size, 1, 'active speech retains a separate completion deadline');
  native.utterance.onend();
  assert.deepEqual(old, ['speaking']);
  assert.deepEqual(updated, ['speaking', 'spoken']);
  const unavailable = [];
  localAudio.speak('Please bring water.', 'en', value => unavailable.push(value));
  assert.deepEqual(unavailable, ['audioUnavailable']);
});

test('Talk discards known recognition markers but keeps short spoken words', async () => {
  for (const [transcript, expected] of [
    ['[BLANK_AUDIO]', ['', 'voiceEmpty']],
    ['[Music] [Inaudible]', ['', 'voiceEmpty']],
    ['…', ['', 'voiceEmpty']],
    ['No speech detected.', ['', 'voiceEmpty']],
    ['nak [Inaudible]', ['nak [Inaudible]', 'voiceFailed']],
    ['Tak.', ['Tak.', 'transcribed']],
    ['水', ['水', 'transcribed']]
  ]) {
    const { speech, native } = setup({ text: transcript });
    const result = [];
    const record = speech.record(() => {}, (text, hint) => result.push([text, hint]));
    await flush();
    native.recorder.onstart();
    native.recorder.ondataavailable({ data: new Blob(['audio']) });
    record.stop();
    native.recorder.onstop();
    await flush();
    assert.deepEqual(result, [expected]);
  }
});

test('Device speech selects an installed Mandarin voice even when Cantonese is listed first', () => {
  const { localAudio, native } = setup();
  native.voices = [
    { lang: 'zh-HK', localService: true },
    { lang: 'en-MY', localService: true },
    { lang: 'zh_CN', localService: true }
  ];
  localAudio.speak('我的头不痛。', 'zh', assert.fail);
  assert.equal(native.utterance.lang, 'zh_CN');
  native.voices.pop();
  const statuses = [];
  localAudio.speak('我的头不痛。', 'zh', status => statuses.push(status));
  assert.deepEqual(statuses, ['audioUnavailable']);
});
