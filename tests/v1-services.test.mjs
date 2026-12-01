import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import vm from 'node:vm';

const source = readFileSync(new URL('../v1/services.js', import.meta.url), 'utf8');

function setup({ available = true, online = true } = {}) {
  const native = { voices: [], canceled: 0 };
  const window = {
    MyWordsCopy: { locales: { en: 'en-MY', ms: 'ms-MY', zh: 'zh-MY' } },
    speechSynthesis: {
      getVoices: () => native.voices,
      cancel() { native.canceled++; },
      speak(utterance) { native.utterance = utterance; }
    }
  };
  if (available) {
    window.SpeechRecognition = class {
      constructor() { native.recognizer = this; }
      start() {}
      stop() {}
      abort() { this.onend(); }
    };
  }
  class SpeechSynthesisUtterance {
    constructor(text) { this.text = text; }
  }
  const timers = new Map();
  let sequence = 0;
  vm.runInNewContext(source, {
    window, navigator: { onLine: online }, SpeechSynthesisUtterance,
    setTimeout: callback => { timers.set(++sequence, callback); return sequence; },
    clearTimeout: id => timers.delete(id)
  });
  return { ...window.MyWordsServices, native, timers };
}

test('Talk reports listening only after audio starts and returns final text for review', () => {
  const { speech, native } = setup();
  const events = [];
  const record = speech.record('zh', active => events.push(active), (text, state) => events.push([text, state]));
  assert.deepEqual(events, []);
  assert.equal(native.recognizer.lang, 'cmn-Hans-CN');
  native.recognizer.onaudiostart();
  record.stop();
  native.recognizer.onaudioend();
  native.recognizer.onresult({ results: {
    0: { isFinal: true, 0: { transcript: '想喝水' } },
    1: { isFinal: false, 0: { transcript: '再来一次' } },
    length: 2
  }});
  native.recognizer.onend();
  assert.deepEqual(events, [true, false, ['想喝水', 'transcribed']]);
});

test('Talk maps failure, offline and unsupported states without inserting sample text', () => {
  for (const [options, state] of [[{ available: false }, 'voiceUnsupported'], [{ online: false }, 'voiceOffline']]) {
    const { speech } = setup(options);
    const events = [];
    speech.record('en', assert.fail, (text, outcome) => events.push([text, outcome]));
    assert.deepEqual(events, [['', state]]);
  }
  const { speech, native } = setup();
  const events = [];
  speech.record('ms', assert.fail, (text, outcome) => events.push([text, outcome]));
  native.recognizer.onerror({ error: 'not-allowed' });
  native.recognizer.onend();
  assert.deepEqual(events, [['', 'voiceBlocked']]);
  const second = speech.record('en', assert.fail, (text, outcome) => events.push([text, outcome]));
  second.cancel();
  native.recognizer.onend();
  assert.deepEqual(events, [['', 'voiceBlocked'], ['', 'voiceFailed']]);
});

test('Talk retains the final correction in an over-limit transcript for manual review', () => {
  const { speech, native } = setup();
  const events = [];
  speech.record('en', assert.fail, (text, outcome) => events.push([text, outcome]));
  const words = 'Move the blue bag. '.repeat(22) + 'Actually no, leave it there.';
  native.recognizer.onresult({ results: [{ isFinal: true, 0: { transcript: words } }] });
  native.recognizer.onend();
  assert.deepEqual(events, [[words, 'voiceLong']]);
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
  assert.equal(timers.size, 0, 'the startup deadline cannot cut off active speech');
  native.utterance.onend();
  assert.deepEqual(old, ['speaking']);
  assert.deepEqual(updated, ['speaking', 'spoken']);
  const unavailable = [];
  localAudio.speak('Please bring water.', 'en', value => unavailable.push(value));
  assert.deepEqual(unavailable, ['audioUnavailable']);
});
