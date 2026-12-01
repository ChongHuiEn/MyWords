(() => {
  const { locales, needPhrase } = window.MyWordsCopy;
  const defaults = { language: 'en', suggestionLanguage: 'match', size: 'regular', theme: 'light' };
  const profileFields = ['name', 'people', 'routines', 'phrase', 'trigger', 'preferences'];
  const keyPrefix = 'mywords-v1:';
  const apiLanguages = { en: 'en-MY', ms: 'ms-MY', zh: 'zh-MY', mix: 'my-mix' };
  const recordingFormats = ['audio/webm;codecs=opus', 'audio/mp4', 'audio/ogg;codecs=opus'];
  const maxAudioBytes = 3 * 1024 * 1024;
  const voiceEndpoint = '/api/v1-transcribe';

  function speechLanguage(value, fallback = 'en') {
    const han = /\p{Script=Han}/u.test(value);
    const malay = /\b(air kosong|nak|minum|boleh|tolong|makan|lapar|tandas|saya|penat|rehat|tapau|bungkus|kejap|lepas)\b/iu.test(value);
    const english = /\b(please|want|can|could|for|me|later|help|after|need|where|the)\b/iu.test(value);
    if ((malay || han) && english) return 'mix';
    if (han) return 'zh';
    if (malay) return 'ms';
    return english ? 'en' : fallback;
  }

  function read(name, fallback) {
    try {
      return JSON.parse(localStorage.getItem(keyPrefix + name)) ?? fallback;
    } catch {
      return fallback;
    }
  }

  function write(name, value) {
    try {
      localStorage.setItem(keyPrefix + name, JSON.stringify(value));
      return true;
    } catch {
      return false;
    }
  }

  function preferences() {
    const saved = read('preferences', {});
    return {
      language: Object.hasOwn(locales, saved.language) ? saved.language : defaults.language,
      suggestionLanguage: ['match', 'en', 'ms', 'zh', 'mix'].includes(saved.suggestionLanguage) ? saved.suggestionLanguage : defaults.suggestionLanguage,
      size: ['regular', 'large', 'largest'].includes(saved.size) ? saved.size : defaults.size,
      theme: saved.theme === 'dark' ? 'dark' : defaults.theme
    };
  }

  async function post(action, fields = {}, signal) {
    const request = new AbortController();
    const cancel = () => request.abort();
    const deadline = setTimeout(cancel, 11000);
    signal?.addEventListener('abort', cancel, { once: true });
    if (signal?.aborted) cancel();
    try {
      const response = await fetch('/api/' + action, {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: action === 'v1-cancel',
        body: new URLSearchParams(fields),
        signal: request.signal
      });
      if (!response.ok) throw new Error('MyWords request failed');
      return await response.json();
    } finally {
      clearTimeout(deadline);
      signal?.removeEventListener('abort', cancel);
    }
  }

  let sessionJob;
  async function session() {
    if (!sessionJob) {
      sessionJob = post('session').then(async info => {
        const user = info.user ?? (await post('demo')).user;
        const partner = user?.members?.Others?.[0]?.id;
        if (!user?.hybridPreview || !partner) throw new Error('MyWords V1 session unavailable');
        return { partner };
      }).finally(() => { sessionJob = undefined; });
    }
    return sessionJob;
  }

  async function consent(enabled, signal) {
    await session();
    await post('consent', { enabled }, signal);
  }

  async function suggest(keywords, settings, sharing, turn, signal) {
    const { partner } = await session();
    if (signal.aborted) throw new DOMException('Suggestion canceled', 'AbortError');
    const fields = { partner, keywords, turn, interfaceLanguage: settings.language,
      language: apiLanguages[settings.suggestionLanguage] || '', online: sharing === 'allowed' && navigator.onLine,
      offerOnline: sharing === 'ask' && navigator.onLine };
    let result;
    try {
      result = await post('v1-suggest', fields, signal);
    } catch (error) {
      if (!fields.online || signal.aborted) throw error;
      result = await post('v1-suggest', { ...fields, online: false }, signal);
    }
    if (result.version !== 1 || typeof result.request !== 'string' || !Array.isArray(result.suggestions)
        || result.suggestions.length > 3 || !['suggest', 'clarify', 'urgent', 'check', 'fallback'].includes(result.action)) {
      throw new Error('Invalid MyWords response');
    }
    const language = Object.keys(apiLanguages).find(key => apiLanguages[key] === result.language);
    const candidates = result.suggestions.map((candidate, index) => {
      if (typeof candidate?.text !== 'string' || !candidate.text.trim() || candidate.text.length > 500
          || !['AI', 'LOCAL', 'SAVED', 'BUILTIN'].includes(candidate.source)) throw new Error('Invalid MyWords suggestion');
      return { index, text: candidate.text, source: candidate.source, language: speechLanguage(candidate.text, language) };
    });
    return {
      request: result.request, candidates, action: result.action,
      message: typeof result.message === 'string' ? result.message.slice(0, 1000) : '',
      emergency: Array.isArray(result.emergencyPhrases)
        ? result.emergencyPhrases.filter(value => typeof value === 'string' && value.length <= 500).slice(0, 3) : [],
      answers: Array.isArray(result.answers)
        ? result.answers.filter(value => typeof value === 'string' && value.length <= 300).slice(0, 2) : [],
      offerOnline: result.offerOnline === true,
      assistance: result.assistance === 'online' ? 'online' : 'offline',
      language
    };
  }

  async function review(action, fields) {
    const { partner } = await session();
    return post(action, { ...fields, partner });
  }

  async function profile(fields) {
    await session();
    return post('v1-profile', fields);
  }

  async function feedback(clear = false) {
    const { partner } = await session();
    return post('v1-feedback', { partner, clear });
  }

  function recordingFormat() {
    if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) return '';
    return recordingFormats.find(type => window.MediaRecorder.isTypeSupported(type)) || '';
  }

  function record(onAudio, onEnd) {
    const format = recordingFormat();
    if (!navigator.onLine) { onEnd('', 'voiceOffline'); return null; }
    if (!format) { onEnd('', 'voiceUnsupported'); return null; }

    const request = new AbortController();
    const chunks = [];
    let bytes = 0;
    let stream;
    let recorder;
    let deadline;
    let phase = 'starting';
    let atLimit = false;

    const releaseStream = () => {
      stream?.getTracks().forEach(track => track.stop());
      stream = undefined;
    };

    const finish = (hint, transcript = '', refinement = null) => {
      if (phase === 'done') return;
      phase = 'done';
      clearTimeout(deadline);
      request.abort();
      if (recorder?.state === 'recording') {
        try { recorder.stop(); } catch { /* The browser already stopped. */ }
      }
      releaseStream();
      chunks.length = 0;
      onEnd(transcript, hint, refinement);
    };

    const stop = (atTimeLimit = false) => {
      if (phase !== 'recording') return;
      atLimit = atTimeLimit;
      phase = 'processing';
      clearTimeout(deadline);
      onAudio(false);
      deadline = setTimeout(() => finish('voiceFailed'), 45000);
      try { recorder.stop(); } catch { finish('voiceFailed'); }
    };

    const upload = async () => {
      releaseStream();
      if (phase !== 'processing') return;
      if (!bytes) { finish('voiceEmpty'); return; }
      if (!navigator.onLine) { finish('voiceOffline'); return; }
      const audio = new Blob(chunks, { type: format });
      chunks.length = 0;
      try {
        await session();
        if (phase !== 'processing') return;
        const response = await fetch(voiceEndpoint, {
          method: 'POST',
          credentials: 'same-origin',
          headers: { 'Content-Type': format, 'X-MyWords-Audio-Consent': 'yes' },
          body: audio,
          signal: request.signal
        });
        if (response.status === 413 || response.status === 422) { finish('voiceTooLong'); return; }
        if (!response.ok) { finish('voiceOffline'); return; }
        const { text: raw, refinement } = await response.json();
        if (typeof raw !== 'string') { finish('voiceFailed'); return; }
        if (raw.length > 2000) { finish('voiceTooLong'); return; }
        const edit = refinement?.corrections?.length === 1 ? refinement.corrections[0] : null;
        const matches = edit && Number.isInteger(edit.start) && Number.isInteger(edit.end)
          && edit.start >= 0 && edit.end > edit.start && edit.end <= raw.length
          && raw.slice(edit.start, edit.end) === edit.original
          && typeof edit.replacement === 'string' && edit.replacement.trim();
        const replacement = matches ? raw.slice(0, edit.start) + edit.replacement + raw.slice(edit.end) : '';
        const usable = Boolean(replacement) && replacement.length <= 300;
        const corrected = usable && refinement.changed === true && refinement.requiresReview === false
          && refinement.text === replacement;
        const text = corrected ? replacement : raw;
        const review = usable && refinement.requiresReview === true && refinement.changed === false
          ? { word: edit.replacement, text: replacement } : null;
        const hint = !text ? 'voiceEmpty' : text.length > 300 ? 'voiceLong' : atLimit ? 'voiceLimit' : 'transcribed';
        finish(hint, text, raw ? { raw, refined: text, review } : null);
      } catch {
        if (phase !== 'done') finish('voiceOffline');
      }
    };

    async function start() {
      try {
        const response = await fetch(voiceEndpoint, { credentials: 'same-origin', signal: request.signal });
        if (!response.ok || (await response.json()).available !== true) { finish('voiceOffline'); return; }
        if (phase !== 'starting') return;
        stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1 } });
      } catch (error) {
        finish(['NotAllowedError', 'NotFoundError', 'NotReadableError', 'SecurityError'].includes(error.name)
          ? 'voiceBlocked' : 'voiceOffline');
        return;
      }
      if (phase !== 'starting') { releaseStream(); return; }

      try {
        recorder = new window.MediaRecorder(stream, { mimeType: format, audioBitsPerSecond: 64000 });
        recorder.onstart = () => {
          if (phase !== 'starting') return;
          phase = 'recording';
          clearTimeout(deadline);
          deadline = setTimeout(() => stop(true), 90000);
          onAudio(true);
        };
        recorder.ondataavailable = ({ data }) => {
          if (phase === 'done' || !data.size) return;
          bytes += data.size;
          if (bytes > maxAudioBytes) { finish('voiceTooLong'); return; }
          chunks.push(data);
        };
        recorder.onerror = () => finish('voiceFailed');
        recorder.onstop = () => {
          if (phase === 'recording' || phase === 'starting') { finish('voiceFailed'); return; }
          upload();
        };
        recorder.start(1000);
      } catch {
        finish('voiceUnsupported');
      }
    }

    deadline = setTimeout(() => finish('voiceFailed'), 45000);
    start();
    return { stop, cancel: () => finish('voiceFailed') };
  }

  let context;
  let chimeGain;
  let speechSequence = 0;
  let speechDeadline;
  window.speechSynthesis?.getVoices();

  async function chime() {
    const Context = window.AudioContext || window.webkitAudioContext;
    if (!Context) return false;
    try {
      context ||= new Context();
      if (context.state !== 'running') await context.resume();
      if (context.state !== 'running') return false;
      const now = context.currentTime;
      if (chimeGain) {
        chimeGain.gain.cancelScheduledValues(now);
        chimeGain.gain.setTargetAtTime(0, now, .015);
      }
      const channel = context.createGain();
      chimeGain = channel;
      channel.connect(context.destination);
      [659.25, 880, 1046.5].forEach((pitch, index, notes) => {
        const start = now + index * .18;
        const oscillator = context.createOscillator();
        const gain = context.createGain();
        oscillator.type = 'sine';
        oscillator.frequency.value = pitch;
        gain.gain.setValueAtTime(.0001, start);
        gain.gain.exponentialRampToValueAtTime(.38, start + .035);
        gain.gain.exponentialRampToValueAtTime(.0001, start + .36);
        oscillator.connect(gain).connect(channel);
        oscillator.start(start);
        oscillator.stop(start + .37);
        if (index === notes.length - 1) oscillator.onended = () => {
          channel.disconnect();
          if (chimeGain === channel) chimeGain = undefined;
        };
      });
      return true;
    } catch {
      return false;
    }
  }

  function stopSpeech() {
    speechSequence++;
    clearTimeout(speechDeadline);
    window.speechSynthesis?.cancel();
  }

  function speak(text, language, update) {
    stopSpeech();
    const synth = window.speechSynthesis;
    const primary = language === 'mix' ? (/\p{Script=Han}/u.test(text) ? 'zh' : 'en') : language;
    const requested = locales[primary] || locales.en;
    const voices = synth?.getVoices().filter(voice => voice.localService) || [];
    const voice = voices.find(entry => entry.lang.toLowerCase() === requested.toLowerCase())
      || voices.find(entry => entry.lang.split(/[-_]/)[0].toLowerCase() === requested.split('-')[0]);
    if (!voice || typeof SpeechSynthesisUtterance !== 'function') {
      update('audioUnavailable');
      return;
    }
    const run = speechSequence;
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.voice = voice;
    utterance.lang = voice.lang;
    utterance.rate = .88;
    speechDeadline = setTimeout(() => {
      if (run !== speechSequence) return;
      stopSpeech();
      update('audioUnavailable');
    }, 25000);
    const done = status => {
      if (run !== speechSequence) return;
      clearTimeout(speechDeadline);
      update(status);
    };
    utterance.onstart = () => {
      if (run !== speechSequence) return;
      clearTimeout(speechDeadline);
      update('speaking');
    };
    utterance.onend = () => done('spoken');
    utterance.onerror = () => done('audioUnavailable');
    try {
      synth.speak(utterance);
    } catch {
      done('audioUnavailable');
    }
  }

  window.MyWordsServices = {
    backend: { suggest, consent, profile, feedback, review, post },
    speech: { record, speechLanguage, supported: () => Boolean(recordingFormat()) },
    localAudio: { chime, speak, stopSpeech },
    localData: { preferences, profileFields, write },
    quickPhrase: needPhrase
  };
})();
