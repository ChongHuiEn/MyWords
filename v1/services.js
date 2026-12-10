(() => {
  const { locales, needPhrase } = window.MyWordsCopy;
  const defaults = { language: 'en', suggestionLanguage: 'match', size: 'regular', theme: 'light', speechVoice: 'male' };
  const keyPrefix = 'mywords-v1:';
  const demoPausedKey = 'demo-paused';
  const aiConsentKey = 'ai-consent-gemini-v1';
  const speechConsentKey = 'online-speech-consent';
  const apiLanguages = { en: 'en-MY', ms: 'ms-MY', zh: 'zh-MY', mix: 'my-mix' };
  const recordingSampleRate = 16000;
  const recordingSeconds = 90;
  const wavHeaderBytes = 44;
  const voiceEndpoint = '/api/v1-transcribe';
  // Known device voices by gender: Apple (Daniel, Samantha…) and Windows (Microsoft David, Zira…)
  const deviceVoiceNames = {
    male: /^(?:Microsoft )?(Daniel|Eddy|David|Mark|George|James|Ravi|Rizwan|Kangkang|Yunxi|Yunyang|Danny)(?:$| \(| -| Online)/i,
    female: /^(?:Microsoft )?(Amira|Samantha|Meijia|Tingting|Flo|Zira|Hazel|Susan|Heera|Huihui|Yaoyao|Xiaoxiao|Hanhan|Yasmin|Karen|Moira)(?:$| \(| -| Online)/i
  };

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
      theme: saved.theme === 'dark' ? 'dark' : defaults.theme,
      speechVoice: saved.speechVoice === 'female' ? 'female' : defaults.speechVoice
    };
  }

  function savedConsent(key) {
    const decision = read(key, null);
    if (decision === 1) return true;
    if (decision === 0) return false;
    return null;
  }

  let demoPaused = false;
  let demoGeneration = 0;
  let logoutPending = demoPaused;
  let logoutJob;

  function requireDemo(generation = demoGeneration) {
    if (demoPaused || generation !== demoGeneration) throw new DOMException('Demo session ended', 'AbortError');
  }

  async function post(action, fields = {}, signal) {
    if (action !== 'logout') requireDemo();
    const request = new AbortController();
    const cancel = () => request.abort();
    const deadline = setTimeout(cancel, 11000);
    signal?.addEventListener('abort', cancel, { once: true });
    if (signal?.aborted) cancel();
    try {
      const response = await fetch('/api/' + action, {
        method: 'POST',
        credentials: 'same-origin',
        keepalive: action === 'v1-cancel' || action === 'logout',
        body: new URLSearchParams(fields),
        signal: request.signal
      });
      if (!response.ok) {
        // Keep Java's validation message (for example InvalidInputException) so the page can show it.
        const detail = await response.json().catch(() => ({}));
        const failure = new Error('MyWords request failed');
        failure.status = response.status;
        failure.serverMessage = typeof detail.error === 'string' ? detail.error : '';
        throw failure;
      }
      return await response.json();
    } finally {
      clearTimeout(deadline);
      signal?.removeEventListener('abort', cancel);
    }
  }

  let sessionJob;
  async function session() {
    const generation = demoGeneration;
    requireDemo(generation);
    if (logoutPending) await requestLogout().catch(() => {});
    requireDemo(generation);
    if (!sessionJob) {
      sessionJob = post('session').then(async info => {
        requireDemo(generation);
        const user = info.user ?? (await post('demo')).user;
        requireDemo(generation);
        const partner = user?.members?.Others?.[0]?.id;
        if (!user?.hybridPreview || !partner) throw new Error('MyWords V1 session unavailable');
        return { partner, aiSharing: user.aiSharing === true };
      }).finally(() => { sessionJob = undefined; });
    }
    return sessionJob;
  }

  // The caregiver is the person the phone button calls. Java stores them as a ConversationPartner
  // plus a PARTNER record with the phone number, and a CALL record that points at them.
  function callContact(user) {
    const target = user?.callTarget;
    if (!target) return null;
    for (const [category, people] of Object.entries(user.members || {})) {
      const person = people.find(member => member.id === target);
      if (person?.phone) return { id: person.id, name: person.name, phone: person.phone, category };
    }
    return null;
  }

  async function caregiver() {
    await session();
    return callContact((await post('session')).user);
  }

  async function saveCaregiver(name, phone) {
    const current = await caregiver();
    const fields = { name, phone, role: 'Caregiver', callPhrase: '', tone: '' };
    const reply = current
      ? await post('partner-edit', { ...fields, partner: current.id, category: current.category })
      : await post('partner-add', { ...fields, category: 'Family' });
    let contact = callContact(reply.user);
    if (!contact && reply.partnerId) contact = callContact((await post('call-target', { partner: reply.partnerId })).user);
    return contact;
  }

  async function removeCaregiver() {
    const current = await caregiver();
    if (!current) return null;
    await post('partner-delete', { partner: current.id });
    return null;
  }

  function pauseDemo() {
    if (!demoPaused) demoGeneration++;
    demoPaused = true;
  }

  function requestLogout() {
    logoutJob ||= Promise.resolve(sessionJob).catch(() => {}).then(() => post('logout'))
      .then(() => { logoutPending = false; })
      .catch(error => { demoPaused = false; logoutPending = false; throw error; })
      .finally(() => { logoutJob = undefined; });
    return logoutJob;
  }

  function logout() {
    pauseDemo();
    logoutPending = true;
    return requestLogout();
  }

  let consentJob = Promise.resolve();
  function consent(enabled, signal) {
    const generation = demoGeneration;
    const update = consentJob.catch(() => {}).then(async () => {
      requireDemo(generation);
      const guest = await session();
      requireDemo(generation);
      if (signal?.aborted) throw new DOMException('Canceled', 'AbortError');
      // Complete any sent update before sending the next choice, including a withdrawal.
      if (guest.aiSharing !== enabled) await post('consent', { enabled });
      return guest;
    });
    consentJob = update;
    return update;
  }

  async function suggest(keywords, settings, sharing, turn, signal) {
    let online = sharing === 'allowed' && navigator.onLine;
    const { partner } = await (online && !settings.managed ? consent(true, signal).catch(() => {
      online = false;
      return session();
    }) : session());
    if (signal.aborted) throw new DOMException('Suggestion canceled', 'AbortError');
    const fields = { partner, keywords, turn, interfaceLanguage: settings.language,
      language: apiLanguages[settings.suggestionLanguage] || '', online };
    if (settings.managed) Object.assign(fields, { managed: true, retry: settings.retry, previous: settings.previous });
    let result;
    try {
      result = await post('v1-suggest', fields, signal);
    } catch (error) {
      if (settings.managed || !fields.online || signal.aborted) throw error;
      result = await post('v1-suggest', { ...fields, online: false }, signal);
    }
    if (result.version !== 1 || typeof result.request !== 'string' || !Array.isArray(result.suggestions)
        || result.suggestions.length > 3 || !['suggest', 'clarify', 'fallback'].includes(result.action)) {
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
      canRetry: result.canRetry === true, common: result.common === true,
      words: typeof result.words === "string" ? result.words : keywords,
      message: typeof result.message === 'string' ? result.message.slice(0, 1000) : '',
      answers: Array.isArray(result.answers)
        ? result.answers.filter(value => typeof value === 'string' && value.length <= 300).slice(0, 2) : [],
      // Java's reviewed everyday phrases, offered when no sentence matched.
      manual: Array.isArray(result.manualPhrases)
        ? result.manualPhrases.filter(value => typeof value === 'string' && value.length <= 300).slice(0, 30) : [],
      assistance: result.assistance === 'online' ? 'online' : 'offline',
      language
    };
  }

  async function review(action, fields) {
    const { partner } = await session();
    return post(action, { ...fields, partner });
  }

  async function savedDetails(clear = false) {
    await session();
    return post('v1-profile', { clear });
  }

  async function feedback(clear = false) {
    const { partner } = await session();
    return post('v1-feedback', { partner, clear });
  }

  function recordingSupported() {
    return Boolean(navigator.mediaDevices?.getUserMedia && window.AudioContext && window.AudioWorkletNode);
  }

  function withoutRecognitionMarkers(text) {
    return text.replace(/(?:\[([^\[\]]+)\]|\(([^()]+)\))/g, (match, square, round) =>
      /^(?:blank[ _]audio|no speech(?: detected)?|silence|inaudible|unintelligible|music)$/i.test(square || round) ? '' : match);
  }

  function record(onAudio, onEnd, authorize = session) {
    if (!navigator.onLine) { onEnd('', 'voiceOffline'); return null; }
    if (!recordingSupported()) {
      onEnd('', 'voiceUnsupported');
      return null;
    }

    const request = new AbortController();
    let stream;
    let captureContext;
    let recorder;
    let deadline;
    let phase = 'starting';
    let atLimit = false;

    const releaseRecording = () => {
      stream?.getTracks().forEach(track => track.stop());
      stream = undefined;
      if (recorder) {
        recorder.port.onmessage = null;
        recorder.disconnect();
        recorder = undefined;
      }
      if (captureContext && captureContext.state !== 'closed') captureContext.close().catch(() => {});
      captureContext = undefined;
    };

    const finish = (hint, transcript = '', refinement = null) => {
      if (phase === 'done') return;
      phase = 'done';
      clearTimeout(deadline);
      request.abort();
      releaseRecording();
      onEnd(transcript, hint, refinement);
    };

    const beginProcessing = (atTimeLimit) => {
      atLimit = atTimeLimit;
      phase = 'processing';
      clearTimeout(deadline);
      onAudio(false);
      deadline = setTimeout(() => finish('voiceFailed'), 45000);
    };

    const stop = (atTimeLimit = false) => {
      if (phase !== 'recording') return;
      beginProcessing(atTimeLimit);
      try { recorder.port.postMessage('stop'); } catch { finish('voiceFailed'); }
    };

    const upload = async ({ data: wav }) => {
      if (phase === 'recording') beginProcessing(true);
      if (phase !== 'processing') return;
      if (wav.byteLength === wavHeaderBytes + recordingSeconds * recordingSampleRate * 2) atLimit = true;
      releaseRecording();
      if (wav.byteLength <= wavHeaderBytes) { finish('voiceEmpty'); return; }
      if (!navigator.onLine) { finish('voiceOffline'); return; }
      const audio = new Blob([wav], { type: 'audio/wav' });
      try {
        await authorize(request.signal);
        if (phase !== 'processing') return;
        const response = await fetch(voiceEndpoint, {
          method: 'POST',
          credentials: 'same-origin',
          headers: { 'Content-Type': 'audio/wav', 'X-MyWords-Audio-Consent': 'gemini-fictional-v1' },
          body: audio,
          signal: request.signal
        });
        if (response.status === 413 || response.status === 422) { finish('voiceTooLong'); return; }
        if (response.status === 429 || response.status === 503) { finish('voiceOffline'); return; }
        if (!response.ok) { finish(navigator.onLine ? 'voiceFailed' : 'voiceOffline'); return; }
        const { text: raw, refinement } = await response.json();
        if (typeof raw !== 'string') { finish('voiceFailed'); return; }
        if (raw.length > 2000) { finish('voiceTooLong'); return; }
        const recognized = withoutRecognitionMarkers(raw);
        if (!/[\p{L}\p{N}]/u.test(recognized) || /^no speech detected[.!]?$/i.test(recognized.trim())) {
          finish('voiceEmpty');
          return;
        }
        if (recognized !== raw) { finish('voiceFailed', raw); return; }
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
        // Resume on the Talk gesture, before asynchronous permission and service checks.
        captureContext = new window.AudioContext({ sampleRate: recordingSampleRate });
        if (captureContext.sampleRate !== recordingSampleRate || !captureContext.audioWorklet) {
          finish('voiceUnsupported');
          return;
        }
        const [, response] = await Promise.all([
          captureContext.resume(), fetch(voiceEndpoint, { credentials: 'same-origin', signal: request.signal })
        ]);
        if (!response.ok || (await response.json()).available !== true) { finish('voiceOffline'); return; }
        if (phase !== 'starting') return;
        await captureContext.audioWorklet.addModule('/recorder.js');
        if (phase !== 'starting') return;
        stopFeedback();
        stream = await navigator.mediaDevices.getUserMedia({ audio: {
          channelCount: 1, echoCancellation: false, noiseSuppression: false, autoGainControl: false
        } });
        if (phase !== 'starting') { releaseRecording(); return; }
        recorder = new window.AudioWorkletNode(captureContext, 'wav-recorder', {
          channelCount: 1, channelCountMode: 'explicit'
        });
        recorder.port.onmessage = upload;
        recorder.onprocessorerror = () => finish('voiceFailed');
        stream.getAudioTracks().forEach(track => {
          track.addEventListener('ended', () => {
            if (phase === 'recording') finish('voiceFailed');
          }, { once: true });
        });
        captureContext.createMediaStreamSource(stream).connect(recorder);
        recorder.connect(captureContext.destination);
        phase = 'recording';
        clearTimeout(deadline);
        deadline = setTimeout(() => stop(true), recordingSeconds * 1000);
        onAudio(true);
      } catch (error) {
        finish(['NotAllowedError', 'NotFoundError', 'NotReadableError', 'SecurityError'].includes(error.name)
          ? 'voiceBlocked' : 'voiceOffline');
      }
    }

    deadline = setTimeout(() => finish('voiceFailed'), 45000);
    start();
    return { stop, cancel: () => finish('voiceFailed') };
  }

  let context;
  let activeChime;
  let feedbackGeneration = 0;
  let feedbackEnvelope;
  let feedbackUntil = 0;
  const feedbackTones = {
    tap: [660, 465, .055, .042],
    slide: [520, 295, .115, .042],
    save: [550, 740, .135, .052]
  };
  let speechSequence = 0;
  let speechDeadline;
  window.speechSynthesis?.getVoices();

  async function feedback(kind) {
    const Context = window.AudioContext || window.webkitAudioContext;
    if (!Context || activeChime || !Object.hasOwn(feedbackTones, kind)) return;
    const generation = feedbackGeneration;
    try {
      context ||= new Context();
      if (context.state !== 'running') await context.resume();
      if (context.state !== 'running' || activeChime || generation !== feedbackGeneration) return;
      const now = context.currentTime;
      if (now < feedbackUntil) return;

      const [from, to, duration, volume] = feedbackTones[kind];
      const end = now + duration;
      const note = context.createOscillator();
      const envelope = context.createGain();
      note.frequency.setValueAtTime(from, now);
      note.frequency.exponentialRampToValueAtTime(to, end);
      envelope.gain.setValueAtTime(.0001, now);
      envelope.gain.exponentialRampToValueAtTime(volume, now + .008);
      envelope.gain.exponentialRampToValueAtTime(.0001, end);
      note.connect(envelope);
      envelope.connect(context.destination);
      note.onended = () => {
        note.disconnect(); envelope.disconnect();
        if (feedbackEnvelope === envelope) feedbackEnvelope = undefined;
      };
      note.start(now);
      note.stop(end);
      feedbackEnvelope = envelope;
      feedbackUntil = end;
    } catch { /* Audio can be blocked without blocking the control. */ }
  }

  function stopFeedback() {
    feedbackGeneration++;
    feedbackEnvelope?.disconnect();
    feedbackEnvelope = undefined;
    feedbackUntil = 0;
  }

  function stopChime() {
    const job = activeChime;
    activeChime = undefined;
    if (!job) return;
    clearTimeout(job.deadline);
    job.channel?.disconnect();
    for (const note of job.notes) {
      note.onended = null;
      note.stop();
    }
  }

  async function chime(update) {
    if (activeChime) return;
    const job = { notes: [] };
    activeChime = job;
    const finish = status => {
      if (activeChime !== job) return;
      stopChime();
      update(status);
    };
    job.deadline = setTimeout(() => finish('callFailed'), 4500);
    try {
      const Context = window.AudioContext || window.webkitAudioContext;
      context ||= new Context();
      if (context.state !== 'running') await context.resume();
      if (activeChime !== job) return;
      if (context.state !== 'running') { finish('callFailed'); return; }
      const now = context.currentTime;
      job.channel = context.createGain();
      job.channel.connect(context.destination);
      // Two soft notes, then one repeat after a longer pause.
      const pattern = [[523.25, 0, .29], [698.46, .34, .41], [523.25, 1.39, .29], [698.46, 1.73, .41]];
      pattern.forEach(([pitch, offset, duration], index) => {
        const start = now + offset;
        const oscillator = context.createOscillator();
        const envelope = context.createGain();
        oscillator.type = 'triangle';
        oscillator.frequency.value = pitch;
        envelope.gain.setValueAtTime(.0001, start);
        envelope.gain.exponentialRampToValueAtTime(.32, start + .045);
        envelope.gain.setValueAtTime(.32, start + .10);
        envelope.gain.exponentialRampToValueAtTime(.0001, start + duration);
        oscillator.connect(envelope).connect(job.channel);
        oscillator.start(start);
        job.notes.push(oscillator);
        oscillator.stop(start + duration + .01);
        if (index === pattern.length - 1) oscillator.onended = () => finish('callSent');
      });
      update('calling');
    } catch {
      finish('callFailed');
    }
  }

  function stopSpeech() {
    speechSequence++;
    clearTimeout(speechDeadline);
    window.speechSynthesis?.cancel();
  }

  function speak(text, language, update, preference) {
    stopSpeech();
    const synth = window.speechSynthesis;
    const primary = language === 'mix' ? (/\p{Script=Han}/u.test(text) ? 'zh' : 'en') : language;
    const requested = (locales[primary] || locales.en).toLowerCase();
    const voices = synth?.getVoices().filter(voice => voice.localService) || [];
    const locale = entry => entry.lang.replaceAll('_', '-').toLowerCase();
    const compatible = voices.filter(entry => primary === 'zh'
      ? /^(?:zh(?:-(?:my|cn|tw|sg|hans(?:-(?:cn|sg|my))?|hant(?:-tw)?))?|cmn(?:-.+)?)$/.test(locale(entry))
      : locale(entry).split('-')[0] === requested.split('-')[0]);
    // Browser voice objects provide no gender field. Match known device voices only within the correct language.
    const matchesPreference = entry => deviceVoiceNames[preference]?.test(entry.name);
    const voice = compatible.find(entry => locale(entry) === requested && matchesPreference(entry))
      || compatible.find(matchesPreference)
      || compatible.find(entry => locale(entry) === requested)
      || compatible[0];
    if (!voice || typeof SpeechSynthesisUtterance !== 'function') {
      update('audioUnavailable');
      return;
    }
    const run = speechSequence;
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.voice = voice;
    utterance.lang = voice.lang;
    utterance.rate = .88;
    // No voice of the person's gender on this phone: shift the pitch so it still sounds female or male
    if (!matchesPreference(voice)) utterance.pitch = preference === 'female' ? 1.3 : preference === 'male' ? .75 : 1;
    const expire = () => {
      if (run !== speechSequence) return;
      stopSpeech();
      update('audioUnavailable');
    };
    speechDeadline = setTimeout(expire, 25000);
    const done = status => {
      if (run !== speechSequence) return;
      clearTimeout(speechDeadline);
      speechSequence++;
      update(status);
    };
    utterance.onstart = () => {
      if (run !== speechSequence) return;
      stopFeedback();
      clearTimeout(speechDeadline);
      speechDeadline = setTimeout(expire, Math.max(25000, text.length * 240));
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
    backend: { session, suggest, consent, savedDetails, feedback, review, post, pauseDemo, logout, caregiver, saveCaregiver, removeCaregiver,
      resumeDemo: () => { demoPaused = false; } },
    speech: { record, speechLanguage, supported: recordingSupported },
    localAudio: { feedback, stopFeedback, chime, stopChime, speak, stopSpeech },
    // Compatibility exports for previous V1 clients and tests. V17 does not use them.
    localData: { preferences, write, demoPaused: () => read(demoPausedKey, false) === true,
      setDemoPaused: paused => write(demoPausedKey, paused), demoPausedStorageKey: keyPrefix + demoPausedKey,
      aiConsent: () => savedConsent(aiConsentKey), saveAiConsent: decision => write(aiConsentKey, Number(decision)),
      aiConsentStorageKey: keyPrefix + aiConsentKey, speechConsent: () => savedConsent(speechConsentKey),
      saveSpeechConsent: decision => write(speechConsentKey, Number(decision)),
      speechConsentStorageKey: keyPrefix + speechConsentKey },
    quickPhrase: needPhrase
  };
})();
