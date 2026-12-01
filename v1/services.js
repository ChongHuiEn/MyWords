(() => {
  const { locales, needPhrase } = window.MyWordsCopy;
  const defaults = { language: 'en', suggestionLanguage: 'match', size: 'regular', theme: 'light' };
  const profileFields = ['name', 'people', 'routines', 'phrase', 'trigger', 'preferences'];
  const keyPrefix = 'mywords-v1:';
  const apiLanguages = { en: 'en-MY', ms: 'ms-MY', zh: 'zh-MY', mix: 'my-mix' };
  const speechLanguages = { en: 'en-MY', ms: 'ms-MY', zh: 'cmn-Hans-CN' };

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

  function record(language, onAudio, onEnd) {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) { onEnd('', 'voiceUnsupported'); return null; }
    if (!navigator.onLine) { onEnd('', 'voiceOffline'); return null; }
    let recognizer;
    try {
      recognizer = new Recognition();
    } catch {
      onEnd('', 'voiceUnsupported');
      return null;
    }
    recognizer.lang = speechLanguages[language] || speechLanguages.en;
    recognizer.interimResults = true;
    recognizer.continuous = true;
    let completed = false;
    let transcript = '';
    let deadline;
    let processing;
    const end = (hint, abort = false) => {
      if (completed) return;
      completed = true;
      clearTimeout(deadline);
      clearTimeout(processing);
      if (abort) {
        try { recognizer.abort(); } catch { /* Already stopped. */ }
      }
      const outcome = transcript.length > 300 ? 'voiceLong' : transcript ? 'transcribed' : 'voiceEmpty';
      onEnd(transcript, hint || outcome);
    };
    const stop = () => {
      if (completed || processing) return;
      clearTimeout(deadline);
      processing = setTimeout(() => end('voiceFailed', true), 5000);
      try { recognizer.stop(); } catch { end('voiceFailed', true); }
    };
    recognizer.onaudiostart = () => {
      if (!completed && !processing) onAudio(true);
    };
    recognizer.onaudioend = () => {
      if (!completed) onAudio(false);
    };
    recognizer.onresult = event => {
      const chunks = [];
      for (let i = 0; i < event.results.length; i++) {
        const result = event.results[i];
        if (result.isFinal) chunks.push(result[0].transcript.trim());
      }
      transcript = chunks.join(language === 'zh' ? '' : ' ').trim();
      if (transcript.length > 2000) {
        transcript = '';
        end('voiceTooLong', true);
      }
    };
    recognizer.onerror = event => {
      const hint = { 'not-allowed': 'voiceBlocked', 'service-not-allowed': 'voiceBlocked',
        'audio-capture': 'voiceBlocked', 'no-speech': 'voiceEmpty', network: 'voiceOffline' }[event.error];
      end(hint || 'voiceFailed', true);
    };
    recognizer.onend = () => end();
    try {
      deadline = setTimeout(() => { onAudio(false); stop(); }, 30000);
      recognizer.start();
    } catch {
      end('voiceUnsupported', true);
      return null;
    }
    return { stop, cancel: () => end('voiceFailed', true) };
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
    speech: { record, speechLanguage },
    localAudio: { chime, speak, stopSpeech },
    localData: { preferences, profileFields, write },
    quickPhrase: needPhrase
  };
})();
