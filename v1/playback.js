(() => {
  const { backend, localAudio } = window.MyWordsServices;
  const endpoint = '/api/v1-speak';
  const malayWords = /\b(nak|minum|boleh|tolong|ambilkan|makan|lapar|tandas|saya|penat|rehat|tapao|tapau|bungkus|kejap|jap|lepas|sakit|susah|tak|tidak|kurang|cuma|panas|sejuk|selamat|terima|kasih|dan)\b/iu;
  const englishWords = /\b(i|it|is|was|too|just|very|water|please|want|can|could|for|me|later|help|after|need|where|the|tired|no|chest|pain|breathe|and|wait|really)\b/iu;
  let context;
  let current;

  function speechLanguage(text) {
    if (/\p{Script=Han}/u.test(text)) return /\p{Script=Latin}/u.test(text) ? 'auto' : 'zh';
    const malay = malayWords.test(text);
    const english = englishWords.test(text);
    if (malay === english) return 'auto';
    return malay ? 'ms' : 'en';
  }

  async function available() {
    try {
      const response = await fetch(endpoint, { credentials: 'same-origin' });
      return response.ok && (await response.json()).available === true;
    } catch {
      return false;
    }
  }

  function stop() {
    const job = current;
    current = undefined;
    if (!job) return;
    clearTimeout(job.deadline);
    job.request?.abort();
    if (job.clip) {
      job.clip.onplaying = job.clip.onended = job.clip.onerror = null;
      job.clip.pause();
    }
    if (job.source) {
      job.source.onended = null;
      job.source.stop();
      job.source.disconnect();
    }
    localAudio.stopSpeech();
  }

  function finish(job, status) {
    if (current !== job) return;
    if (job.clip) {
      stop();
      job.update(status, 'local');
      return;
    }
    current = undefined;
    clearTimeout(job.deadline);
    job.update(status, job.device ? 'device' : 'online');
  }

  function useDevice(job, failed) {
    if (current !== job || job.device) return;
    job.device = true;
    clearTimeout(job.deadline);
    job.request.abort();
    if (failed) job.update('audioUsingDevice', 'device');
    const { text, voice, language } = job.phrase;
    const fallbackLanguage = /\p{Script=Han}/u.test(text) ? 'zh' : language || 'en';
    const deviceLanguage = job.language === 'auto' ? fallbackLanguage : job.language;
    localAudio.speak(text, deviceLanguage, status => {
      if (current !== job) return;
      if (status === 'speaking') job.update(status, 'device');
      else finish(job, status);
    }, voice);
  }

  async function useIlmu(job, Context) {
    try {
      context ||= new Context();
      // Resume during the tap, before waiting for the request or audio decoding.
      const ready = context.resume();
      const audio = (async () => {
        await backend.session();
        if (job.request.signal.aborted) return null;
        const response = await fetch(endpoint, {
          method: 'POST', credentials: 'same-origin', signal: job.request.signal,
          headers: { 'X-MyWords-TTS-Consent': 'yes' },
          body: new URLSearchParams({ text: job.phrase.text, language: job.language, voicePreference: job.phrase.voice || 'male' })
        });
        if (!response.ok || response.headers.get('Content-Type') !== 'audio/wav') {
          throw new Error('MyWords audio unavailable');
        }
        return response.arrayBuffer();
      })();
      const [, bytes] = await Promise.all([ready, audio]);
      if (current !== job || job.device) return;
      const buffer = await context.decodeAudioData(bytes);
      if (current !== job || job.device) return;
      if (context.state !== 'running' || !buffer.duration) throw new Error('Audio playback is unavailable');
      const source = context.createBufferSource();
      source.buffer = buffer;
      source.connect(context.destination);
      source.onended = () => {
        source.disconnect();
        finish(job, 'spoken');
      };
      try {
        localAudio.stopFeedback();
        source.start();
      } catch (error) {
        source.disconnect();
        throw error;
      }
      job.source = source;
      clearTimeout(job.deadline);
      job.update('speaking', 'online');
    } catch {
      useDevice(job, true);
    }
  }

  function speak(phrase, online, update) {
    if (current?.clip) return;
    if (current?.phrase.text === phrase.text && current.phrase.origin === phrase.origin
        && current.phrase.language === phrase.language
        && current.phrase.voice === phrase.voice
        && current.online === online) return;
    stop();
    const fixedLanguage = phrase.origin === 'quick' || phrase.origin === 'preview';
    const job = { phrase, online, update, language: fixedLanguage ? phrase.language : speechLanguage(phrase.text),
      request: new AbortController() };
    current = job;
    const Context = window.AudioContext || window.webkitAudioContext;
    if (!online || !navigator.onLine || !Context) {
      useDevice(job, false);
      return;
    }
    job.deadline = setTimeout(() => useDevice(job, true), 6000);
    useIlmu(job, Context);
  }

  function urgent(phrase, update) {
    if (current?.clip) return;
    stop();
    const language = ['en', 'ms', 'zh'].includes(phrase.language) ? phrase.language : 'en';
    const voice = phrase.voice === 'female' ? 'female' : 'male';
    const job = { update };
    try {
      const clip = new window.Audio(`/urgent-help-${language}-${voice}.wav`);
      job.clip = clip;
      current = job;
      const failed = () => finish(job, 'audioUnavailable');
      job.deadline = setTimeout(failed, 4500);
      clip.onplaying = () => {
        if (current !== job) return;
        localAudio.stopFeedback();
        clip.onplaying = null;
        clearTimeout(job.deadline);
        job.deadline = setTimeout(failed, 9000);
        update('urgentPlaying', 'local');
      };
      clip.onended = () => finish(job, 'urgentDone');
      clip.onerror = failed;
      clip.play().catch(failed);
    } catch {
      if (current === job) finish(job, 'audioUnavailable');
      else update('audioUnavailable', 'local');
    }
  }

  window.MyWordsPlayback = { available, speak, urgent, stop,
    isSpeaking: () => !!(current?.source || current?.clip || window.speechSynthesis?.speaking) };
})();
