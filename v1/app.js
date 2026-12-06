(() => {
  const copy = window.MyWordsCopy;
  const { backend, speech, localAudio, localData, quickPhrase } = window.MyWordsServices;
  const playback = window.MyWordsPlayback;
  const $ = id => document.getElementById(id);
  const paths = {
    brand: '<path d="M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-5 3v-3H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Z"/><path d="M8 10h8m-8 3h5"/>',
    settings: '<circle cx="12" cy="12" r="3"/><path d="m9.3 3-.5 2.4-2 .9-2.1-1.1-2.1 3.7L4.3 11v2l-1.7 2.1 2.1 3.7 2.1-1.1 2 .9.5 2.4h5.4l.5-2.4 2-.9 2.1 1.1 2.1-3.7-1.7-2.1v-2l1.7-2.1-2.1-3.7-2.1 1.1-2-.9-.5-2.4Z"/>',
    home: '<path d="m3 10 9-7 9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
    phone: '<path d="M5 3h3l2 5-2.5 1.5a11 11 0 0 0 5 5L14 12l5 2v3a2 2 0 0 1-2 2A15 15 0 0 1 3 5a2 2 0 0 1 2-2"/>',
    mic: '<rect x="9" y="3" width="6" height="12" rx="3"/><path d="M5 11v1a7 7 0 0 0 14 0v-1m-7 8v3m-3 0h6"/>',
    bell: '<path class="call-bell-body" d="M18 8a6 6 0 0 0-12 0c0 7-3 8-3 8h18s-3-1-3-8m-8 11a2 2 0 0 0 4 0"/>'
      + '<path class="call-bell-lines" stroke-width="1.35" d="M3.9 4.1A8 8 0 0 0 2.5 8M2.4 2.4A11 11 0 0 0 .4 8M20.1 4.1A8 8 0 0 1 21.5 8M21.6 2.4A11 11 0 0 1 23.6 8"/>',
    keyboard: '<rect x="2.5" y="5.5" width="19" height="13" rx="2"/><path d="M6 9.5h.01m4 0h.01m4 0h.01m4 0h.01m-12 4h.01m4 0h4m4 0h.01"/>',
    water: '<path d="M5 4h14l-1.6 15a1 1 0 0 1-1 .9H7.6a1 1 0 0 1-1-.9Z"/><path d="M6 10c2-1.6 4-1.6 6 0s4 1.6 6 0"/>',
    hungry: '<path d="M3 12h18a9 9 0 0 1-18 0zm5 9h8M9 4c-2 2 2 3 0 5m6-5c-2 2 2 3 0 5"/>',
    toilet: '<path d="M3.5 3.5h7v9h-7zm7 7h9a1 1 0 0 1 0 2h-9m9 0A6 6 0 0 1 14 18.5h-1v2.5H7l1.3-4.3a6 6 0 0 1-4.8-4.2M6 6h2"/>',
    help: '<path d="M8 13V5a1.5 1.5 0 0 1 3 0v6-7a1.5 1.5 0 0 1 3 0v7-6a1.5 1.5 0 0 1 3 0v7-4a1.5 1.5 0 0 1 3 0v7a7 7 0 0 1-7 7h-.5a6 6 0 0 1-4.4-2l-4.5-5a1.6 1.6 0 0 1 2.3-2.2L8 15"/>',
    urgentHelp: '<circle cx="12" cy="12" r="9"/><path d="M12 7.5v5.5m0 3.5h.01"/>',
    pain: '<circle cx="9" cy="5" r="3"/><path d="M2.5 21v-3.5a6.5 6.5 0 0 1 11.6-4M6 21v-4m5 4v-3m8-8-2.5 4.5h4L18 19"/>',
    yes: '<circle cx="12" cy="12" r="9"/><path d="m8 12 2.5 2.5L16 9"/>',
    no: '<circle cx="12" cy="12" r="9"/><path d="m9 9 6 6m0-6-6 6"/>',
    check: '<path d="m5 12 4.5 4.5L19 7"/>',
    close: '<path d="m6 6 12 12m0-12L6 18"/>',
    lock: '<rect x="5" y="10" width="14" height="11" rx="2"/><path d="M8 10V7a4 4 0 1 1 8 0v3m-4 4v3"/>',
    logout: '<path d="M10 4H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h5m7-12 4 4-4 4m4-4H8"/>',
    mail: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m4 7 8 6 8-6"/>',
    speaker: '<path d="M11 4 6 8H3v8h3l5 4zm4 4a6 6 0 0 1 0 8m3-11a10 10 0 0 1 0 14"/>',
    stop: '<rect x="6" y="6" width="12" height="12" rx="2"/>'
  };
  const icon = name => `<svg class="icon" viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round">${paths[name]}</svg>`;
  const escape = value => String(value).replace(/[&<>"']/g, match => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[match]);
  const languages = [['en', 'English'], ['ms', 'Bahasa Melayu'], ['zh', '中文']];
  const warmNeeds = new Set(['hungry', 'help', 'pain']);
  const bars = [18, 31, 51, 72, 42, 65, 112, 88, 52, 77, 48, 24, 36, 16];
  const settings = localData.preferences();
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');
  let callNoticeTimer;
  let hasSavedDetails = false;
  let demoPaused = localData.demoPaused();
  let remembered = 0;
  let aiConsent = localData.aiConsent();
  let onlineSpeechConsent = localData.speechConsent();
  const transient = [];
  const state = {
    route: '', mode: 'idle', words: '', composerHint: '', candidates: [], rejections: [], selected: -1, final: null,
    feedback: null, quick: '', audio: null, call: '', callRun: 0, voice: null, voiceRun: 0,
    search: null, result: null, sharing: aiConsent === true ? 'allowed' : 'offline', transcript: null, retryCount: 0, talkGuide: false
  };
  const t = key => copy.translate(key, settings.language);
  const lang = language => copy.locales[language] || copy.locales.en;
  const text = id => $(id)?.value.trim() || '';
  const button = (key, action, style = 'secondary', glyph = '', extra = '') =>
    `<button type="button" class="${style}" data-action="${action}" ${extra}>${glyph ? icon(glyph) : ''}<span data-copy="${key}">${t(key)}</span></button>`;

  function announce(message) {
    $('notice').textContent = message;
  }

  function applyPreferences() {
    const root = document.documentElement;
    root.lang = lang(settings.language);
    root.dataset.theme = settings.theme;
    root.dataset.size = settings.size;
    for (const node of document.querySelectorAll('[data-copy]')) node.textContent = t(node.dataset.copy);
    for (const node of document.querySelectorAll('[data-aria]')) node.setAttribute('aria-label', t(node.dataset.aria));
    $('quick-stop').innerHTML = icon('stop') + t('stop');
    updateNav();
  }

  function updateNav() {
    const home = state.route === 'settings';
    const nav = $('nav-action');
    nav.href = home ? '#home' : '#settings';
    nav.innerHTML = icon(home ? 'home' : 'settings') + t(home ? 'home' : 'settings');
  }

  function panelHeading(title, hint, closeKey = 'close', action = 'close') {
    return `<div class="panel-heading">
      <div><h2 id="work-title" tabindex="-1">${t(title)}</h2>${hint ? `<p id="work-hint">${t(hint)}</p>` : ''}</div>
      ${button(closeKey, action, 'quiet', 'close', 'data-panel-close')}
    </div>`;
  }

  function loadingDots() {
    return '<span class="loading-dots" aria-hidden="true"><i class="loading-dot"></i><i class="loading-dot"></i><i class="loading-dot"></i></span>';
  }

  function idlePanel() {
    const listening = state.mode === 'recording';
    const pending = ['voice-starting', 'voice-processing'].includes(state.mode);
    const label = listening ? 'recording' : state.mode === 'voice-starting' ? 'voiceStarting'
      : pending ? 'voiceProcessing' : 'talk';
    const hint = listening ? 'recordingHint' : pending ? '' : 'talkHint';
    const tag = pending ? 'div' : 'button';
    const control = pending ? 'id="talk-status" tabindex="-1" role="group"'
      : 'id="talk" type="button" data-action="talk" aria-describedby="talk-description"';
    const wave = bars.map((height, index) => `<i style="--bar:${height}px;--delay:${index * -95}ms"></i>`).join('');
    return `<div class="talk-wrap" data-guide="${state.mode === 'idle' && state.talkGuide}">
      <${tag} class="talk-button" ${control} data-recording="${listening}" aria-labelledby="talk-label">
        <span class="talk-glyph">${icon(listening ? 'stop' : 'mic')}</span>
        <span class="talk-text"><strong id="talk-label">${t(label)}</strong>
        ${hint ? `<small id="talk-description">${listening ? '<i class="record-dot" aria-hidden="true"></i>' : ''}${t(hint)}</small>` : loadingDots()}</span>
        ${listening ? `<span class="wave" aria-hidden="true">${wave}</span>` : ''}
      </${tag}></div>
      <div class="${pending ? 'voice-actions' : ''}">
        <button type="button" class="type-button" id="type" data-action="type">
          ${icon('keyboard')}<span>${t('typed')}</span>
        </button>
        ${pending ? button('cancel', 'cancel-voice', 'quiet') : ''}
      </div>`;
  }

  function composePanel(editing) {
    const title = editing ? 'editSentence' : ['transcribed', 'voiceLong', 'voiceLimit'].includes(state.composerHint) ? 'transcript' : 'typeTitle';
    const hint = editing ? 'editSentenceHint' : state.composerHint;
    return `<form id="compose-form" class="work-panel">
      ${panelHeading(title, hint, editing ? 'cancel' : 'close', editing ? 'cancel-edit' : 'close')}
      <label class="field" for="words">${t('words')}
        <textarea id="words" name="words" maxlength="${editing ? 500 : 300}" aria-describedby="words-error" placeholder="${t('placeholder')}">${escape(editing ? state.final.text : state.words)}</textarea>
      </label>
      <p id="words-error" class="error" hidden></p>
      <div class="actions">
        <button type="submit" class="primary">${t(editing ? 'editDone' : 'find')}</button>
        ${editing ? '' : button('ownWords', 'manual', 'quiet')}
        ${!editing && state.composerHint.startsWith('voice') ? button('talkAgain', 'talk-again', 'secondary', 'mic') : ''}
        ${!editing && state.transcript && state.words !== state.transcript.raw
          ? button('restoreTranscript', 'restore-transcript', 'quiet') : ''}
      </div>
    </form>`;
  }

  function loadingPanel() {
    return `<div class="work-panel loading-panel">
      <h2 id="work-title" tabindex="-1">${t('finding')}${loadingDots()}</h2>
      <div class="actions">${button('editWords', 'edit-words', 'secondary')}${button('talkAgain', 'talk-again', 'quiet', 'mic')}</div>
    </div>`;
  }

  function feedbackPanel() {
    if (state.feedback === null) return '';
    const candidate = state.candidates[state.feedback];
    return `<form class="feedback-panel" id="feedback-form" aria-labelledby="feedback-title">
      <h3 id="feedback-title" tabindex="-1">${t('feedbackTitle')}</h3>
      <blockquote lang="${lang(candidate.language)}">${escape(candidate.text)}</blockquote>
      <div class="settings-columns">
        <label class="field">${t('reason')}<select name="reason"><option value="">${t('noReason')}</option>
          ${['wrongMeaning', 'wrongWords', 'other'].map(key => `<option value="${key}">${t(key)}</option>`).join('')}
        </select></label>
        <label class="field">${t('correction')}<input name="correction" type="text" maxlength="500"></label>
      </div>
      <label class="checkbox-label"><input name="remember" type="checkbox">${t('remember')}</label>
      <div class="actions"><button type="submit" class="primary" ${state.rejections[state.feedback]?.pending ? 'disabled' : ''}>${t('feedbackDone')}</button>${button('cancel', 'skip-feedback', 'secondary')}</div>
    </form>`;
  }

  function candidateCard(index) {
    const item = state.candidates[index];
    const rejection = state.rejections[index];
    const target = `data-index="${index}"`;
    if (rejection) {
      return `<div class="dismissed-card">
        <span class="dismissal-status">${t(rejection.notice || 'rejected')}</span>
        ${button('undo', 'undo-rejection', 'quiet', '', `${target} id="undo-${index}" ${rejection.pending ? 'disabled' : ''} aria-label="${t('undo')}: ${escape(item.text)}"`)}
        ${rejection.hasFeedback ? '' : button('addReason', 'rejection-reason', 'quiet', '', `${target} id="reason-${index}" aria-expanded="${state.feedback === index}" aria-controls="reason-region" aria-label="${t('addReason')}: ${escape(item.text)}"`)}
      </div>`;
    }
    const selected = state.selected === index;
    return `<div class="candidate" ${target} data-selected="${selected}">
      <button type="button" class="candidate-option" id="candidate-${index}" data-action="speak-candidate"
        ${target} aria-pressed="${selected}">
        <span class="candidate-speaker">${icon('speaker')}</span>
        <span class="candidate-text" lang="${lang(item.language)}">${escape(item.text)}</span>
        <span class="sr-only"> · ${t('speak')}</span>
      </button>
      ${button('notRight', 'reject', 'quiet reject-button', '', `${target} aria-label="${t('notRight')}: ${escape(item.text)}"`)}
    </div>`;
  }

  function transcriptPanel(review) {
    const heard = state.transcript && state.words === state.transcript.refined;
    return `<details class="transcript-panel" id="spoken-words">
      <summary id="transcript-edit">
        <span class="heard"><strong>${t(heard ? 'heard' : 'words')}</strong> ${escape(state.words)}</span>
        <span class="edit-label">${t('edit')}</span>
      </summary>
      <form id="spoken-words-form" class="feedback-panel">
        <label class="field" for="words">${t('words')}
          <textarea id="words" name="words" maxlength="300" aria-describedby="words-error">${escape(state.words)}</textarea>
        </label>
        <p id="words-error" class="error" hidden></p>
        <div class="actions">
          <button type="submit" class="primary">${t('find')}</button>
          ${button('ownWords', 'speak-own', 'quiet', 'speaker')}
          ${state.transcript && state.words !== state.transcript.raw ? button('restoreTranscript', 'restore-transcript', 'quiet') : ''}
          ${review ? `<button type="button" class="quiet" data-action="use-transcript-correction">
            ${t('useTranscriptCorrection')} ${escape(review.word)}</button>` : ''}
        </div>
      </form>
    </details>`;
  }

  function resultPanel() {
    const hasResults = state.candidates.length > 0;
    const result = state.result;
    const review = state.transcript?.raw === state.words && state.transcript.review;
    const title = result?.action === 'clarify' ? 'clarifyResult'
      : hasResults ? 'choose' : result?.failed ? 'findingFailed' : state.retryCount ? 'noNewResults' : 'noMatches';
    const offlineExhausted = result?.assistance === 'offline' && !hasResults;
    const canRetry = result?.action !== 'clarify' && !offlineExhausted && state.retryCount < 2;
    // No sentence found: never leave the communicator at a dead end (judge UX fix, Dec 2026).
    const noSentence = !hasResults && result?.action !== 'clarify';
    const hint = hasResults ? 'chooseHint' : noSentence ? 'noMatchesSayOwn' : '';
    const status = result?.retryFailed ? 'retryFailed' : result?.failed ? 'serverUnavailable'
      : result?.assistance === 'offline' && state.sharing === 'allowed' ? 'aiUnavailable' : '';
    const message = result?.message && result.action !== 'fallback' ? `<p class="status-text">${escape(result.message)}</p>` : '';
    const answers = result?.answers?.length ? `<div class="actions">${result.answers.map((phrase, index) =>
      `<button class="secondary" type="button" data-action="clarify-answer" data-index="${index}">${escape(phrase)}</button>`).join('')}</div>` : '';
    return `<div class="work-panel results-panel">
      <div class="results-heading">
        <h2 id="work-title" tabindex="-1">${t(title)}</h2>
        ${button('back', 'close', 'quiet', '', `aria-label="${t('close')}"`)}
        <p id="work-hint" ${hint ? '' : 'hidden'}>${hint ? t(hint) : ''}</p>
      </div>
      ${message}
      ${status ? `<p class="status-text">${t(status)}</p>` : ''}
      ${answers}
      ${transcriptPanel(review)}
      ${hasResults ? `<div id="candidate-list" class="candidates" role="group" aria-labelledby="work-title">
        ${state.candidates.map((_, index) => `<div class="candidate-slot" id="slot-${index}">${candidateCard(index)}</div>`).join('')}
      </div>` : ''}
      <div class="result-actions">
        ${noSentence ? button('sayOwnWords', 'speak-own', 'primary', 'speaker') : ''}
        ${canRetry ? button('retry', 'reject-all', 'secondary', '', 'id="retry"') : ''}
        ${button('talkAgain', 'talk-again', 'secondary', 'mic')}
      </div>
      <div class="result-playback">
        <p id="final-status" class="status-text"></p>
        ${button('stop', 'stop-result', 'quiet stop-audio', 'stop', 'id="stop-result" data-reserved="true" disabled')}
        ${hasResults ? button('editSentence', 'edit-sentence', 'quiet', '', 'id="edit-sentence" data-reserved="true" disabled') : ''}
      </div>
      ${hasResults && !canRetry ? `<p class="form-hint">${t('tryHint')}</p>` : ''}
      <div id="reason-region" ${state.feedback === null ? 'hidden' : ''}>${feedbackPanel()}</div>
    </div>`;
  }

  function readyPanel() {
    return `<div class="work-panel">
      ${panelHeading('ready', 'sayHint')}
      <p class="final-line" lang="${lang(state.final.language)}">${escape(state.final.text)}</p>
      <div class="actions">
        ${button('speak', 'speak-final', 'primary', 'speaker', 'id="speak-final"')}
        ${button('editSentence', 'edit-sentence', 'secondary', '', 'id="edit-sentence"')}
        ${button('editWords', 'edit-words', 'quiet')}
      </div>
      <p id="final-status" class="status-text" hidden></p>
    </div>`;
  }

  function renderCommunication(focus) {
    const markup = {
      idle: idlePanel, recording: idlePanel, 'voice-starting': idlePanel, 'voice-processing': idlePanel,
      compose: () => composePanel(false), editing: () => composePanel(true),
      loading: loadingPanel, results: resultPanel, ready: readyPanel
    };
    $('home-title').classList.toggle('sr-only', !['idle', 'recording', 'voice-starting', 'voice-processing'].includes(state.mode));
    $('communication').innerHTML = markup[state.mode]();
    updateResultSummary();
    updateAudioUI();
    if (focus) $(focus)?.focus();
  }

  function setMode(mode, focus = 'work-title') {
    const enteringResults = state.mode === 'loading' && mode === 'results';
    state.talkGuide = mode === 'idle' && state.mode !== 'idle' && state.route === 'home'
      && !reducedMotion.matches && !state.audio?.active;
    state.mode = mode;
    renderCommunication(focus);
    if (enteringResults) $('candidate-list')?.classList.add('candidates-enter');
  }

  function currentCandidate() {
    return state.mode === 'ready' ? state.final : state.candidates[state.selected];
  }

  function rememberRejection(candidate) {
    const item = { input: state.words, text: candidate.text };
    transient.push(item);
    if (transient.length > 30) transient.shift();
    return item;
  }

  function dismissFeedback() {
    state.feedback = null;
  }

  function cancelVoice() {
    state.voiceRun++;
    state.voice?.cancel();
    state.voice = null;
  }

  function startTalk() {
    if (state.mode === 'recording') {
      state.voice?.stop();
    } else if (state.mode === 'idle') {
      startNewTalk();
    }
  }

  function startNewTalk() {
    if (urgentActive() || state.rejections.some(item => item?.pending)) return;
    cancelSearch();
    if (aiConsent !== true) {
      if (state.transcript) state.words = '';
      state.transcript = null;
      compose('aiConsentRequired', 'work-title');
      return;
    }
    listen();
  }

  function listen() {
    stopAudio();
    stopCall();
    dismissFeedback();
    Object.assign(state, { words: '', transcript: null, result: null, final: null,
      candidates: [], rejections: [], selected: -1, retryCount: 0 });
    const run = ++state.voiceRun;
    setMode('voice-starting', 'talk-status');
    state.voice = speech.record(active => {
      if (run !== state.voiceRun) return;
      setMode(active ? 'recording' : 'voice-processing', active ? 'talk' : 'talk-status');
      announce(t(active ? 'recordingHint' : 'voiceProcessing'));
    }, (transcript, hint, versions) => {
      if (run !== state.voiceRun) return;
      state.voice = null;
      const focus = $('communication').contains(document.activeElement);
      if (transcript) {
        state.words = transcript;
        state.transcript = versions || { raw: transcript, refined: transcript };
      }
      state.composerHint = hint;
      if (transcript && hint === 'transcribed') {
        generate({ focus: focus ? 'work-title' : '' });
      } else {
        setMode('compose', focus ? 'work-title' : '');
        announce(transcript ? `${t(hint)} ${transcript}` : t(hint));
      }
    }, signal => backend.consent(true, signal));
  }

  function cancelSearch() {
    if (!state.search) return;
    const { controller, turn } = state.search;
    state.search = null;
    controller.abort();
    backend.post('v1-cancel', { turn }).catch(() => {});
  }

  function compose(hint = '', focus = 'words') {
    cancelVoice();
    cancelSearch();
    dismissFeedback();
    stopAudio();
    state.composerHint = hint;
    setMode('compose', focus);
  }

  function readWords(limit) {
    const input = $('spoken-words')?.open === false ? null : $('words');
    const value = input ? text('words') : state.words;
    const problem = !value ? 'empty' : value.length > limit ? 'shortenWords' : '';
    if (!problem) return value;
    if (input) {
      $('words-error').hidden = false;
      $('words-error').textContent = t(problem);
      input.setAttribute('aria-invalid', 'true');
      input.focus();
    }
    announce(t(problem));
    return '';
  }

  async function generate({ focus = 'work-title', retry = false } = {}) {
    if (state.search || state.rejections.some(item => item?.pending)) return;
    const value = retry ? state.words : readWords(300);
    if (!value) return;
    if (value !== state.words) state.retryCount = 0;
    const previous = retry ? { result: state.result, rejections: state.rejections, selected: state.selected } : null;
    dismissFeedback();
    state.words = value;
    state.selected = -1;
    state.rejections = [];
    stopAudio();
    const search = { controller: new AbortController(), turn: crypto.randomUUID() };
    state.search = search;
    setMode('loading', focus);
    announce(t('finding'));
    try {
      const result = await backend.suggest(value.replace(/[\r\n\t]+/g, ' '), settings,
        state.sharing, search.turn, search.controller.signal);
      if (state.search !== search) return;
      state.result = result;
      if (previous) {
        state.candidates.forEach((candidate, index) => {
          if (!previous.rejections[index]) rememberRejection(candidate);
        });
        state.retryCount++;
      }
    } catch {
      if (state.search !== search) return;
      if (previous) {
        const restoreFocus = $('communication').contains(document.activeElement);
        Object.assign(state, previous);
        state.result = { ...previous.result, retryFailed: true };
        state.search = null;
        setMode('results', restoreFocus ? 'work-title' : '');
        announce(t('retryFailed'));
        return;
      }
      state.result = { failed: true, candidates: [] };
    }
    state.search = null;
    showResults();
  }

  function sentenceKey(text) {
    return text.normalize('NFC').toLowerCase().trim().replace(/\s+/g, ' ').replace(/[.。]+$/, '');
  }

  function showResults() {
    const focus = $('communication').contains(document.activeElement);
    const dismissed = new Set(transient.filter(item => item.input === state.words).map(item => sentenceKey(item.text)));
    state.candidates = state.result.candidates.filter(item => !dismissed.has(sentenceKey(item.text)));
    setMode('results', focus ? 'work-title' : '');
    announce($('work-title').textContent);
  }

  function selectCandidate(index) {
    state.selected = index;
    for (const card of $('communication').querySelectorAll('.candidate')) {
      const selected = Number(card.dataset.index) === index;
      card.dataset.selected = String(selected);
      card.querySelector('button.candidate-option')?.setAttribute('aria-pressed', String(selected));
    }
    updateAudioUI();
  }

  function useOwnWords() {
    const value = readWords(500);
    if (!value) return;
    dismissFeedback();
    state.words = value;
    state.final = { text: value, language: speech.speechLanguage(value, settings.language) };
    stopAudio();
    setMode('ready');
  }

  function startEdit() {
    const candidate = currentCandidate();
    if (!candidate) return;
    dismissFeedback();
    stopAudio();
    state.editFrom = state.mode;
    state.final = candidate;
    setMode('editing', 'words');
  }

  function confirmEdit() {
    const value = readWords(500);
    if (!value) return;
    state.final = { text: value, language: speech.speechLanguage(value, settings.language) };
    setMode('ready');
  }

  function rejectOne(index) {
    if (state.rejections[index]) return;
    const wasSelected = state.selected === index;
    if (wasSelected) {
      state.selected = -1;
      if (state.audio?.origin === 'final') stopAudio();
    }
    state.rejections[index] = { record: rememberRejection(state.candidates[index]), wasSelected };
    refreshCandidate(index, `undo-${index}`);
    announce(t('rejected'));
  }

  function refreshCandidate(index, focus) {
    $(`slot-${index}`).innerHTML = candidateCard(index);
    updateResultSummary();
    updateAudioUI();
    $(focus)?.focus({ preventScroll: true });
  }

  function updateResultSummary() {
    if (!$('candidate-list')) return;
    const allDismissed = state.rejections.filter(Boolean).length === state.candidates.length;
    $('work-title').textContent = t(allDismissed ? 'allDismissed' : 'choose');
    const hint = allDismissed ? ($('retry') ? 'noMatchesHint' : 'tryHint') : 'chooseHint';
    $('work-hint').textContent = t(hint);
    const retry = $('retry');
    if (retry) retry.className = allDismissed ? 'primary' : 'secondary';
  }

  function updateReasonRegion(focus) {
    const region = $('reason-region');
    region.hidden = state.feedback === null;
    region.innerHTML = feedbackPanel();
    for (const reason of $('candidate-list').querySelectorAll('[data-action="rejection-reason"]')) {
      reason.setAttribute('aria-expanded', String(state.feedback === Number(reason.dataset.index)));
    }
    $(focus)?.focus();
  }

  function reviewFields(index) {
    return { request: state.result.request, index: state.candidates[index].index };
  }

  async function finishFeedback(form) {
    const index = state.feedback;
    if (index === null) return;
    const rejection = state.rejections[index];
    if (rejection.pending) return;
    const details = form && new FormData(form);
    let message = details?.get('reason') || details?.get('correction') ? 'feedbackUsed' : '';
    if (details?.has('remember')) {
      rejection.pending = true;
      form.querySelector('[type="submit"]').disabled = true;
      refreshCandidate(index);
      try {
        rejection.receipt ??= crypto.randomUUID();
        const result = await backend.review('v1-reject', {
          ...reviewFields(index), receipt: rejection.receipt, remember: true, reason: details.get('reason'), correction: details.get('correction')
        });
        if (!result.remembered) throw new Error('Feedback not retained');
        rejection.remembered = true;
        if (state.rejections[index] === rejection) remembered++;
        message = 'feedbackSaved';
      } catch {
        message = 'feedbackFailed';
        // A response can be lost after Java has saved the record. Undo still checks Java.
        rejection.maybeSaved = true;
      } finally {
        rejection.pending = false;
      }
    }
    if (state.rejections[index] !== rejection || state.mode !== 'results' || state.route !== 'home') return;
    dismissFeedback();
    if (message) {
      rejection.notice = message;
      rejection.hasFeedback = message !== 'feedbackFailed';
      refreshCandidate(index);
      announce(t(message));
    }
    updateReasonRegion(rejection.hasFeedback ? `undo-${index}` : `reason-${index}`);
  }

  async function undoRejection(index) {
    const rejection = state.rejections[index];
    if (!rejection || rejection.pending) return;
    const { record, wasSelected, remembered: saved, maybeSaved } = rejection;
    if (saved || maybeSaved) {
      rejection.pending = true;
      refreshCandidate(index);
      try {
        await backend.review('v1-undo', { receipt: rejection.receipt });
        if (saved && state.rejections[index] === rejection) remembered = Math.max(0, remembered - 1);
      } catch {
        rejection.notice = 'undoFailed';
        return;
      } finally {
        rejection.pending = false;
        if (state.rejections[index] === rejection && state.mode === 'results' && state.route === 'home') {
          refreshCandidate(index, `undo-${index}`);
          if (rejection.notice === 'undoFailed') announce(t('undoFailed'));
        }
      }
    }
    const sessionIndex = transient.indexOf(record);
    if (sessionIndex !== -1) transient.splice(sessionIndex, 1);
    if (state.rejections[index] !== rejection) return;
    delete state.rejections[index];
    if (state.feedback === index) dismissFeedback();
    if (wasSelected && state.selected === -1) state.selected = index;
    if (state.mode !== 'results' || state.route !== 'home') return;
    updateReasonRegion();
    refreshCandidate(index, `candidate-${index}`);
    $(`slot-${index}`).firstElementChild.classList.add('candidate-restored');
    announce(t('restored'));
  }

  function rejectAll() {
    if (state.search || state.retryCount >= 2 || state.rejections.some(item => item?.pending)) return;
    generate({ retry: true });
  }

  function renderQuickNeeds() {
    const grid = $('quick-grid');
    const output = $('quick-output');
    grid.innerHTML = copy.needs.map(key => {
      const urgent = key === 'urgentHelp';
      const tone = urgent ? 'urgent' : warmNeeds.has(key) ? 'warm' : 'green';
      const detail = urgent ? `<small class="urgent-tile-hint" aria-hidden="true">${t('tapToStop')}</small>` : '';
      return `<button class="quick-button" type="button" data-action="quick" data-need="${key}" data-tone="${tone}" aria-pressed="false">
        <span class="quick-icon">${icon(key)}</span><span class="quick-label">${t(key)}${detail}</span>
        <span class="quick-check" aria-hidden="true">${icon('check')}</span>
      </button>`;
    }).join('');
    grid.append(output);
  }

  function placeQuickOutput() {
    if (!state.quick) return;
    const grid = $('quick-grid');
    const columns = Number(getComputedStyle(grid).getPropertyValue('--quick-columns'));
    const rowEnd = Math.min(Math.ceil((copy.needs.indexOf(state.quick) + 1) / columns) * columns, copy.needs.length);
    const anchor = grid.querySelectorAll('.quick-button')[rowEnd - 1];
    const output = $('quick-output');
    if (anchor.nextElementSibling !== output) anchor.after(output);
  }

  function playbackStatus(sound) {
    if (sound.engine === 'device' && sound.status === 'speaking') return 'speakingDevice';
    if (sound.engine === 'device' && sound.status === 'spoken') return 'spokenDevice';
    if (sound.engine === 'online' && sound.status === 'spoken') return 'spokenOnline';
    return sound.status;
  }

  function updateVoicePreview() {
    const control = $('preview-voice');
    if (!control) return;
    const sound = state.audio?.origin === 'preview' ? state.audio : null;
    control.innerHTML = icon(sound?.active ? 'stop' : 'speaker')
      + t(sound?.active ? 'stopPreview' : 'previewVoice');
    const status = $('preview-status');
    status.hidden = !sound;
    status.textContent = sound ? t(playbackStatus(sound)) : '';
  }

  function updateAudioUI() {
    const sound = state.audio;
    const quick = sound?.origin === 'quick';
    const final = sound?.origin === 'final';
    for (const control of $('quick-grid').querySelectorAll('.quick-button')) {
      const selected = state.quick === control.dataset.need;
      const urgent = control.dataset.need === 'urgentHelp';
      const pressed = selected && (!urgent || sound?.active);
      control.setAttribute('aria-pressed', String(pressed));
      if (urgent) {
        control.setAttribute('aria-label', pressed ? `${t('urgentHelp')} · ${t('tapToStop')}` : t('urgentHelp'));
      }
      if (selected && quick) control.setAttribute('aria-describedby', 'quick-phrase quick-status');
      else control.removeAttribute('aria-describedby');
    }
    const output = $('quick-output');
    output.hidden = !quick;
    if (quick) {
      placeQuickOutput();
      $('quick-phrase').lang = lang(sound.language);
      $('quick-phrase').textContent = sound.text;
      const status = sound.status === 'audioUnavailable'
        ? (sound.need === 'urgentHelp' ? 'urgentUnavailable' : 'voiceUnavailable') : playbackStatus(sound);
      $('quick-status').textContent = t(status);
    }
    const stop = $('quick-stop');
    const canStopHere = quick && sound.active && sound.need !== 'urgentHelp';
    const returnFocus = document.activeElement === stop && !canStopHere;
    stop.hidden = !canStopHere;
    if (returnFocus) $('quick-grid').querySelector('[aria-pressed="true"]')?.focus({ preventScroll: true });
    const speak = $('speak-final');
    if (speak) {
      const playing = final && sound.active;
      speak.disabled = !currentCandidate();
      speak.dataset.playing = String(playing);
      speak.setAttribute('aria-label', t(playing ? 'stop' : 'speak'));
      speak.innerHTML = icon(playing ? 'stop' : 'speaker') + t(playing ? 'stopShort' : 'speak');
    }
    const edit = $('edit-sentence');
    if (edit) {
      edit.disabled = !currentCandidate();
      if ($('stop-result')) edit.dataset.reserved = String(edit.disabled);
    }
    const finalStatus = $('final-status');
    if (finalStatus) {
      const status = final && $('stop-result') && sound.status === 'audioUnavailable' ? 'voiceUnavailable' : final ? playbackStatus(sound) : '';
      finalStatus.textContent = final ? t(status) : '';
      if (!$('stop-result')) finalStatus.hidden = !final;
    }
    for (const card of $('communication').querySelectorAll('.candidate')) {
      const selected = Number(card.dataset.index) === state.selected;
      const status = selected && final && currentCandidate()?.text === sound.text ? sound.status : '';
      card.dataset.playback = status;
      const control = card.querySelector('.candidate-option');
      if (status) control.setAttribute('aria-describedby', 'final-status');
      else control.removeAttribute('aria-describedby');
    }
    const resultStop = $('stop-result');
    if (resultStop) {
      const playing = final && sound.active;
      const failed = final && sound.status === 'audioUnavailable';
      if (!playing && !failed && document.activeElement === resultStop) {
        ($(`candidate-${state.selected}`) || $('transcript-edit')).focus({ preventScroll: true });
      }
      resultStop.closest('.result-playback').dataset.active = String(playing || failed);
      resultStop.disabled = !playing && !failed;
      resultStop.dataset.reserved = String(resultStop.disabled);
      const label = failed ? 'retryPlayback' : 'stop';
      resultStop.innerHTML = icon(failed ? 'speaker' : 'stop') + t(label);
    }
    updateVoicePreview();
  }

  function urgentActive() {
    return state.audio?.need === 'urgentHelp' && state.audio.active;
  }

  function updateAiConsent(decision) {
    aiConsent = decision;
    state.sharing = decision === true ? 'allowed' : 'offline';
    const control = $('ai-consent-control');
    if (control) control.checked = decision === true;
    if (decision !== true && (state.search || state.voice)) compose('aiConsentRequired', 'work-title');
    if (decision !== null) backend.consent(decision).catch(() => {});
  }

  function updateSpeechConsent(decision) {
    onlineSpeechConsent = decision;
    const control = $('tts-control')?.querySelector('input');
    if (control) control.checked = decision === true;
    const sound = state.audio;
    if (decision !== true && sound?.active && sound.online && sound.engine !== 'device') stopAudio(true);
  }

  function reportConsentSave(saved) {
    if (state.route === 'settings') settingsNotice(saved ? 'preferenceSaved' : 'localUnavailable');
    else if (!saved) announce(t('localUnavailable'));
  }

  function playPhrase(origin, phrase) {
    if (!phrase || urgentActive()
        || (state.audio?.active && state.audio.origin === origin && state.audio.text === phrase.text)) return;
    const urgent = phrase.need === 'urgentHelp';
    stopTalkGuide();
    stopCall();
    const sound = { ...phrase, origin, voice: settings.speechVoice, status: 'audioPreparing', active: true,
      online: !urgent && onlineSpeechConsent === true && navigator.onLine };
    state.quick = phrase.need || '';
    state.audio = sound;
    updateAudioUI();
    announce(origin === 'quick' ? `${t(sound.status)} ${sound.text}` : t(sound.status));
    const update = (status, engine) => {
      if (state.audio !== sound) return;
      sound.status = status;
      sound.engine = engine;
      sound.active = status === 'speaking' || status === 'audioUsingDevice' || status === 'urgentPlaying';
      updateAudioUI();
      const statusText = t(playbackStatus(sound));
      announce(origin === 'quick' ? `${statusText} ${sound.text}` : statusText);
    };
    if (urgent) playback.urgent(sound, update);
    else playback.speak(sound, sound.online, update);
  }

  function stopAudio(report = false, cancelUrgent = false) {
    if (!state.audio || (urgentActive() && !cancelUrgent)) return;
    playback.stop();
    const sound = state.audio;
    if (report) {
      sound.status = 'audioStopped';
      sound.active = false;
      announce(t('audioStopped'));
    } else {
      if (sound.origin === 'quick') state.quick = '';
      state.audio = null;
    }
    updateAudioUI();
  }

  function updateCall() {
    const ringing = state.call === 'calling';
    const active = ringing || state.call === 'callStarting';
    const label = t(active ? 'calling' : 'call');
    const detail = active ? t('tapToStop') : state.call === 'callFailed' ? t('callFailed') : '';
    const callButton = $('call');
    callButton.dataset.active = String(active);
    callButton.dataset.ringing = String(ringing);
    callButton.setAttribute('aria-label', active ? `${label} ${detail}` : label);
    $('call-label').textContent = label;
    $('call-detail').textContent = detail;
    $('call-detail').hidden = !detail;
  }

  function stopCall(report = false) {
    clearTimeout(callNoticeTimer);
    if (!state.call) return;
    state.callRun++;
    localAudio.stopChime();
    state.call = '';
    updateCall();
    if (report) announce(t('audioStopped'));
  }

  function call() {
    if (urgentActive()) return;
    if (['callStarting', 'calling'].includes(state.call)) { stopCall(true); return; }
    clearTimeout(callNoticeTimer);
    stopTalkGuide();
    if (state.audio?.active) stopAudio(true);
    const run = ++state.callRun;
    state.call = 'callStarting';
    updateCall();
    localAudio.chime(status => {
      if (run !== state.callRun) return;
      state.call = status === 'callSent' ? '' : status;
      updateCall();
      announce(t(status));
      if (status === 'callFailed') callNoticeTimer = setTimeout(stopCall, 1800);
    });
  }

  function choices(key, label, options) {
    return `<fieldset class="choice"><legend data-copy="${label}">${t(label)}</legend>
      <div class="segment-track" style="--segments:${options.length}">
        ${options.map(([value, name, copyKey]) => `<label><input class="sr-only" type="radio" id="${key}-${value}" name="${key}" value="${value}" ${settings[key] === value ? 'checked' : ''}>${icon('check')}<span ${copyKey ? `data-copy="${copyKey}"` : ''}>${name}</span></label>`).join('')}
      </div>
    </fieldset>`;
  }

  function renderSettings() {
    const named = keys => keys.map(key => [key, t(key), key]);
    $('settings').innerHTML = `
      <div class="settings-intro"><h1 id="settings-title" tabindex="-1" data-copy="settings">${t('settings')}</h1><p data-copy="settingsIntro">${t('settingsIntro')}</p><p id="settings-status" class="status-text" hidden></p></div>
      <div class="settings-grid">
        <section class="settings-panel" aria-labelledby="appearance-title">
          <h2 id="appearance-title" data-copy="appearance">${t('appearance')}</h2>
          <div class="settings-columns">
            ${choices('size', 'size', named(['regular', 'large', 'largest']))}
            ${choices('theme', 'theme', named(['light', 'dark']))}
          </div>
        </section>
        <section class="settings-panel" aria-labelledby="language-title">
          <h2 id="language-title" data-copy="language">${t('language')}</h2>
          <div class="settings-columns">
            ${choices('language', 'interfaceLanguage', [['en', 'English'], ['ms', 'Melayu'], ['zh', '中文']])}
            <label class="field"><span data-copy="suggestionLanguage">${t('suggestionLanguage')}</span><select name="suggestionLanguage">
              ${[['match', t('match'), 'match'], ...languages, ['mix', t('rojak'), 'rojak']].map(([key, label, copyKey]) => `<option value="${key}" ${copyKey ? `data-copy="${copyKey}"` : ''} ${settings.suggestionLanguage === key ? 'selected' : ''}>${label}</option>`).join('')}
            </select></label>
          </div>
        </section>
        <section class="settings-panel" aria-labelledby="profile-title">
          <h2 id="profile-title" tabindex="-1" data-copy="personalization">${t('personalization')}</h2>
          ${choices('speechVoice', 'voicePreference', named(['male', 'female']))}
          <div>
            <label class="checkbox-label"><input type="checkbox" name="aiAssistance" id="ai-consent-control" aria-describedby="ai-consent-note"
              ${aiConsent === true ? 'checked' : ''}><span data-copy="aiAssistance">${t('aiAssistance')}</span></label>
            <p id="ai-consent-note" class="form-hint" data-copy="aiConsentNote">${t('aiConsentNote')}</p>
          </div>
          <div id="tts-control">
            <label class="checkbox-label"><input type="checkbox" name="onlineSpeech" aria-describedby="tts-note"
              ${onlineSpeechConsent === true ? 'checked' : ''}><span data-copy="ttsAllow">${t('ttsAllow')}</span></label>
            <p id="tts-note" class="form-hint" data-copy="ttsSharing">${t('ttsSharing')}</p>
          </div>
          <div class="actions">${button('previewVoice', 'preview-voice', 'secondary', 'speaker', 'id="preview-voice"')}</div>
          <p id="preview-status" class="status-text" hidden></p>
          <div id="settings-data-actions" class="actions" hidden>
            ${button('profileClear', 'confirm-profile', 'quiet', '', 'id="confirm-profile" hidden')}
            ${button('feedbackClear', 'confirm-clear-feedback', 'quiet', '', 'id="confirm-clear-feedback" hidden')}
          </div>
          <div id="profile-confirmation" class="feedback-panel" hidden></div>
          <div id="feedback-confirmation" class="feedback-panel" hidden></div>
          <p id="settings-data-status" class="status-text" hidden></p>
        </section>
      </div>
      <section class="settings-panel" aria-labelledby="caregiver-title">
        <h2 id="caregiver-title">${t('caregiverTitle')}</h2>
        <p class="form-hint" id="caregiver-hint">${t('caregiverHint')}</p>
        <form id="caregiver-form" class="caregiver-fields" aria-describedby="caregiver-hint">
          <label class="field" for="caregiver-name">${t('caregiverName')}
            <input id="caregiver-name" name="name" maxlength="60" autocomplete="off" required></label>
          <label class="field" for="caregiver-phone">${t('caregiverPhone')}
            <input id="caregiver-phone" name="phone" type="tel" inputmode="tel" maxlength="24" placeholder="012-345 6789" required></label>
          <div class="actions"><button type="submit" class="primary">${t('caregiverSave')}</button>
            <button type="button" class="secondary" id="caregiver-edit" hidden data-copy="caregiverEdit">${t('caregiverEdit')}</button>
            <button type="button" class="log-out" id="caregiver-remove" hidden data-copy="caregiverRemove">${t('caregiverRemove')}</button></div>
          <p id="caregiver-status" class="status-text" role="status" hidden></p>
        </form>
      </section>
      <div class="settings-session">${button('logOut', 'log-out', 'secondary log-out', 'logout', 'id="log-out"')}</div>`;
    updateVoicePreview();
    updateDataControls();
  }

  function updateDataControls() {
    $('confirm-profile').hidden = !hasSavedDetails;
    $('confirm-clear-feedback').hidden = !remembered;
    $('settings-data-actions').hidden = !hasSavedDetails && !remembered;
  }

  function settingsNotice(key, id = 'settings-status') {
    $(id).textContent = t(key);
    $(id).hidden = false;
    announce(t(key));
  }

  function clearConfirmation(kind, open) {
    const box = $(`${kind}-confirmation`);
    const trigger = kind === 'profile' ? 'confirm-profile' : 'confirm-clear-feedback';
    box.hidden = !open;
    if (open) {
      const heading = `${kind}-confirm-heading`;
      box.innerHTML = `<h3 id="${heading}" tabindex="-1" data-copy="${kind === 'profile' ? 'confirmClear' : 'confirmFeedbackClear'}">${t(kind === 'profile' ? 'confirmClear' : 'confirmFeedbackClear')}</h3>
      <div class="actions">${button('clearYes', `clear-${kind}`, 'primary')}${button('cancel', `cancel-clear-${kind}`, 'secondary')}</div>`;
      $(heading).focus();
    } else {
      $(trigger).focus();
    }
  }

  function changeSetting(control) {
    const field = control.name;
    if (field === 'speechVoice' && state.audio?.active) stopAudio(true);
    settings[field] = control.value;
    const saved = localData.write('preferences', settings);
    applyPreferences();
    if (field === 'language') {
      updateVoicePreview();
      renderQuickNeeds();
      renderCommunication();
      updateCall();
      $(`language-${control.value}`).focus();
    }
    settingsNotice(saved ? 'preferenceSaved' : 'localUnavailable');
  }

  function resetDemo() {
    cancelSearch();
    cancelVoice();
    stopAudio(false, true);
    stopCall();
    stopTalkGuide();
    demoPaused = true;
    backend.pauseDemo();
    localData.setDemoPaused(true);
    hasSavedDetails = false;
    remembered = 0;
    transient.length = 0;
    Object.assign(state, { words: '', composerHint: '', transcript: null, candidates: [], rejections: [],
      selected: -1, result: null, final: null, feedback: null, quick: '', retryCount: 0, editFrom: undefined });
    setMode('idle', '');
    $('settings').replaceChildren();
    announce('');
    location.hash = 'welcome';
    route();
  }

  const resetSetup = window.MyWordsOnboarding.panel({
    choices: () => ({ ai: aiConsent, voice: onlineSpeechConsent }),
    save: (ai, voice) => {
      const aiSaved = localData.saveAiConsent(ai);
      const voiceSaved = localData.saveSpeechConsent(voice);
      updateAiConsent(ai);
      updateSpeechConsent(voice);
      reportConsentSave(aiSaved && voiceSaved);
    },
    open: routeName => {
      if (demoPaused && routeName !== 'welcome') {
        demoPaused = false;
        backend.resumeDemo();
        localData.setDemoPaused(false);
      }
      location.hash = routeName;
      route();
    }
  });

  function route(initial = false) {
    const requested = location.hash.slice(1);
    const complete = aiConsent !== null && onlineSpeechConsent !== null;
    let next = requested === 'settings' ? 'settings' : 'home';
    if (requested === 'welcome' || !complete) next = !complete && requested === 'setup' ? 'setup' : 'welcome';
    if (demoPaused) next = 'welcome';
    if (state.route === next) return;
    const previous = state.route;
    state.route = next;
    if (next === 'home') refreshCaregiver();
    const entering = next === 'welcome' || next === 'setup';
    if (entering) {
      stopTalkGuide();
      stopAudio(false, true);
      stopCall();
      cancelVoice();
      cancelSearch();
      if (state.mode.startsWith('voice-') || state.mode === 'recording') setMode('idle', '');
      if (state.mode === 'loading') compose('', '');
      if (next === 'setup') resetSetup();
    } else if (previous !== 'home' && previous !== 'settings' && previous !== 'setup') {
      backend.consent(aiConsent === true).catch(() => {});
    }
    if (next === 'settings') {
      stopTalkGuide();
      stopCall();
      if ($('compose-form') && state.mode === 'compose') state.words = $('words').value;
      dismissFeedback();
      stopAudio(false, true);
      cancelVoice();
      if (state.mode.startsWith('voice-') || state.mode === 'recording') setMode('idle', '');
      if (state.mode === 'loading') compose('', '');
      renderSettings();
      loadSettings();
    } else if (next === 'home') {
      if (state.audio?.origin === 'preview') stopAudio();
      state.talkGuide = state.mode === 'idle' && !reducedMotion.matches && !state.audio?.active;
      if (state.mode !== 'editing') renderCommunication();
      $('home').classList.toggle('setup-arrival', previous === 'setup');
    }
    for (const page of ['home', 'settings', 'welcome', 'setup']) $(page).hidden = page !== next;
    document.querySelector('.site-header').hidden = entering;
    document.querySelector('.site-footer').hidden = entering;
    updateNav();
    if (!initial) {
      window.scrollTo(0, 0);
      const heading = next === 'home' && $('home-title').classList.contains('sr-only') ? 'work-title' : `${next}-title`;
      $(heading)?.focus({ preventScroll: true });
    }
  }

  const actions = {
    talk: startTalk,
    'cancel-voice': () => {
      cancelVoice();
      setMode('idle', 'talk');
    },
    'talk-again': startNewTalk,
    type: () => {
      state.transcript = null;
      compose();
    },
    close: () => {
      if (state.rejections.some(item => item?.pending)) return;
      cancelVoice();
      cancelSearch();
      if (state.mode === 'compose' && $('words')) state.words = $('words').value;
      dismissFeedback();
      stopAudio();
      if (state.transcript) {
        state.transcript = null;
        state.words = '';
        state.result = null;
        state.final = null;
        state.candidates = [];
      }
      setMode('idle', 'talk');
    },
    'restore-transcript': () => {
      if (!state.transcript || state.rejections.some(item => item?.pending)) return;
      const input = $('words');
      if (!input) return;
      input.value = state.transcript.raw;
      input.focus();
      input?.dispatchEvent(new Event('input', { bubbles: true }));
    },
    'use-transcript-correction': () => {
      const proposed = state.transcript?.review;
      const input = $('words');
      if (!proposed || !input || input.value !== state.transcript.raw
          || state.rejections.some(item => item?.pending)) return;
      input.value = proposed.text;
      generate();
    },
    'speak-candidate': control => {
      const index = Number(control.dataset.index);
      if (state.rejections[index]) return;
      selectCandidate(index);
      playPhrase('final', currentCandidate());
    },
    'speak-own': () => {
      const value = readWords(500);
      if (!value) return;
      selectCandidate(-1);
      playPhrase('final', { text: value, language: speech.speechLanguage(value, settings.language) });
    },
    'stop-result': () => {
      const sound = state.audio;
      if (sound?.origin !== 'final') return;
      if (sound.active) stopAudio(true);
      else if (sound.status === 'audioUnavailable') playPhrase('final', sound);
    },
    manual: useOwnWords,
    'edit-words': () => compose(),
    'edit-sentence': startEdit,
    'cancel-edit': () => setMode(state.editFrom),
    'reject-all': rejectAll,
    'skip-feedback': () => finishFeedback(),
    reject: control => rejectOne(Number(control.dataset.index)),
    'undo-rejection': control => undoRejection(Number(control.dataset.index)),
    'rejection-reason': control => {
      const index = Number(control.dataset.index);
      state.feedback = state.feedback === index ? null : index;
      updateReasonRegion(state.feedback === null ? `reason-${index}` : 'feedback-title');
    },
    'speak-final': () => {
      if (state.audio?.origin === 'final' && state.audio.active) stopAudio(true);
      else if (currentCandidate()) {
        playPhrase('final', currentCandidate());
      }
    },
    'preview-voice': () => {
      if (state.audio?.origin === 'preview' && state.audio.active) stopAudio(true);
      else playPhrase('preview', { text: quickPhrase('water', settings.language), language: settings.language });
    },
    'clarify-answer': control => {
      state.words = state.result.answers[Number(control.dataset.index)];
      compose();
    },
    quick: control => {
      const need = control.dataset.need;
      if (urgentActive()) {
        if (need === 'urgentHelp') stopAudio(true, true);
        return;
      }
      if (state.voice) {
        cancelVoice();
        setMode('idle', '');
      }
      playPhrase('quick', { need, text: quickPhrase(need, settings.language), language: settings.language });
    },
    'log-out': () => {
      resetDemo();
      backend.logout().catch(() => {});
    },
    'confirm-profile': () => clearConfirmation('profile', true),
    'cancel-clear-profile': () => clearConfirmation('profile', false),
    'clear-profile': async control => {
      control.disabled = true;
      try {
        await backend.savedDetails(true);
        if (!control.isConnected || state.route !== 'settings') return;
        hasSavedDetails = false;
        $('profile-confirmation').hidden = true;
        updateDataControls();
        $('profile-title').focus();
        settingsNotice('profileCleared', 'settings-data-status');
      } catch {
        if (control.isConnected && state.route === 'settings') settingsNotice('serverUnavailable', 'settings-data-status');
      } finally {
        control.disabled = false;
      }
    },
    'confirm-clear-feedback': () => clearConfirmation('feedback', true),
    'cancel-clear-feedback': () => clearConfirmation('feedback', false),
    'clear-feedback': async control => {
      control.disabled = true;
      try {
        await backend.feedback(true);
        if (!control.isConnected || state.route !== 'settings') return;
        remembered = 0;
        transient.length = 0;
        for (const rejection of state.rejections) {
          if (rejection) rejection.remembered = rejection.maybeSaved = false;
        }
        $('feedback-confirmation').hidden = true;
        updateDataControls();
        $('profile-title').focus();
        settingsNotice('feedbackCleared', 'settings-data-status');
      } catch {
        if (control.isConnected && state.route === 'settings') settingsNotice('serverUnavailable', 'settings-data-status');
      } finally {
        control.disabled = false;
      }
    }
  };

  function showPhoneButton(contact) {
    const link = $('phone-call');
    link.hidden = !contact;
    if (!contact) return;
    link.href = 'tel:' + contact.phone.replace(/[^0-9+]/g, '');
    $('phone-call-label').textContent = `${t('phoneCall')} ${contact.name}`;
    $('phone-call-number').textContent = contact.phone;
  }

  async function refreshCaregiver() {
    try {
      const contact = await backend.caregiver();
      showPhoneButton(contact);
      const hasContact = Boolean(contact);
      const edit = $('caregiver-edit');
      const remove = $('caregiver-remove');
      if (edit) edit.hidden = !hasContact;
      if (remove) remove.hidden = !hasContact;
      if (state.route === 'settings' && $('caregiver-form') && contact) {
        $('caregiver-name').value = contact.name;
        $('caregiver-phone').value = contact.phone;
      }
    } catch {
      // Without the Java server the chime still works; the phone button stays hidden.
    }
  }

  async function removeCaregiver(confirming = false) {
    const status = $('caregiver-status');
    const remove = $('caregiver-remove');
    if (!confirming) {
      // First click: ask inside the page (no browser dialog).
      remove.textContent = t('caregiverRemoveYes');
      remove.dataset.confirming = 'true';
      status.textContent = t('caregiverRemoveConfirm');
      status.hidden = false;
      return;
    }
    remove.disabled = true;
    try {
      await backend.removeCaregiver();
      showPhoneButton(null);
      $('caregiver-name').value = '';
      $('caregiver-phone').value = '';
      $('caregiver-edit').hidden = true;
      remove.hidden = true;
      status.textContent = t('caregiverCleared');
    } catch (error) {
      status.textContent = error.serverMessage || t('serverUnavailable');
    } finally {
      status.hidden = false;
      remove.disabled = false;
      remove.textContent = t('caregiverRemove');
      delete remove.dataset.confirming;
    }
  }

  async function saveCaregiver(form) {
    const status = $('caregiver-status');
    const submit = form.querySelector('[type="submit"]');
    submit.disabled = true;
    try {
      const contact = await backend.saveCaregiver(form.elements.name.value.trim(), form.elements.phone.value.trim());
      showPhoneButton(contact);
      $('caregiver-edit').hidden = !contact;
      $('caregiver-remove').hidden = !contact;
      status.textContent = t('caregiverSaved');
    } catch (error) {
      status.textContent = error.serverMessage || t('serverUnavailable');
    } finally {
      status.hidden = false;
      submit.disabled = false;
    }
  }

  async function loadSettings() {
    refreshCaregiver();
    const panel = $('profile-title');
    try {
      const [details, history] = await Promise.all([backend.savedDetails(), backend.feedback()]);
      if (!panel.isConnected || state.route !== 'settings') return;
      hasSavedDetails = details.hasSavedDetails;
      remembered = history.count;
      updateDataControls();
    } catch {
      if (panel.isConnected && state.route === 'settings') settingsNotice('serverUnavailable', 'settings-data-status');
    }
  }

  function stopTalkGuide() {
    state.talkGuide = false;
    $('talk')?.parentElement.setAttribute('data-guide', 'false');
  }

  $('communication').addEventListener('pointerdown', event => {
    if (event.target.closest('#talk')) stopTalkGuide();
  });
  $('communication').addEventListener('keydown', event => {
    if (event.target.id === 'talk' && ['Enter', ' '].includes(event.key)) stopTalkGuide();
  });
  $('communication').addEventListener('animationend', event => {
    if (event.animationName === 'talk-invitation') stopTalkGuide();
  });
  $('main').addEventListener('click', event => {
    const action = event.target.closest('[data-action]');
    if (action) actions[action.dataset.action](action);
  });
  $('main').addEventListener('change', event => {
    const control = event.target;
    if (control.name === 'onlineSpeech') {
      updateSpeechConsent(control.checked);
      reportConsentSave(localData.saveSpeechConsent(control.checked));
    } else if (control.name === 'aiAssistance') {
      updateAiConsent(control.checked);
      reportConsentSave(localData.saveAiConsent(control.checked));
    } else if (Object.hasOwn(settings, control.name)) {
      changeSetting(control);
    }
  });
  $('main').addEventListener('input', event => {
    if (event.target.id !== 'words') return;
    event.target.removeAttribute('aria-invalid');
    $('words-error').hidden = true;
    const correction = $('communication').querySelector('[data-action="use-transcript-correction"]');
    if (correction) correction.disabled = event.target.value !== state.transcript.raw;
  });
  $('main').addEventListener('submit', event => {
    event.preventDefault();
    const form = event.target;
    if (form.id === 'compose-form') {
      if (state.mode === 'editing') confirmEdit();
      else generate();
    } else if (form.id === 'spoken-words-form') {
      generate();
    } else if (form.id === 'feedback-form') {
      finishFeedback(form);
    } else if (form.id === 'caregiver-form') {
      saveCaregiver(form);
    }
  });
  $('call').addEventListener('click', call);
  // The settings panels are re-rendered with innerHTML, so listen on the
  // document instead of the (disposable) buttons.
  document.addEventListener('click', event => {
    const target = event.target.closest('#caregiver-edit, #caregiver-remove');
    if (!target) return;
    if (target.id === 'caregiver-edit') {
      $('caregiver-name').focus();
      $('caregiver-status').hidden = true;
    } else {
      removeCaregiver(target.dataset.confirming === 'true');
    }
  });
  document.querySelector('.brand').addEventListener('click', event => {
    if (state.route !== 'home') return;
    event.preventDefault();
    window.scrollTo(0, 0);
    ($('work-title') || $('home-title')).focus({ preventScroll: true });
  });
  $('quick-stop').addEventListener('click', () => {
    stopAudio(true);
    $('quick-grid').querySelector('[aria-pressed="true"]')?.focus();
  });
  document.querySelector('.skip').addEventListener('click', event => {
    event.preventDefault();
    $('main').focus();
  });
  window.addEventListener('hashchange', () => route());
  window.addEventListener('online', () => {
    if (demoPaused) backend.logout().catch(() => {});
    else if (aiConsent !== null && ['home', 'settings'].includes(state.route)) backend.consent(aiConsent).catch(() => {});
  });
  window.addEventListener('storage', event => {
    if (event.storageArea !== localStorage) return;
    if (event.key === localData.demoPausedStorageKey && localData.demoPaused() && !demoPaused) {
      resetDemo();
      return;
    }
    if (event.key === localData.speechConsentStorageKey || event.key === null) updateSpeechConsent(localData.speechConsent());
    if (event.key === localData.aiConsentStorageKey || event.key === null) {
      const decision = localData.aiConsent();
      updateAiConsent(decision);
      if (decision === null && ['home', 'settings'].includes(state.route)) backend.consent(false).catch(() => {});
    }
  });
  window.addEventListener('resize', placeQuickOutput);
  reducedMotion.addEventListener('change', event => {
    if (event.matches) stopTalkGuide();
  });
  window.addEventListener('pagehide', () => {
    stopTalkGuide();
    cancelVoice();
    cancelSearch();
    stopAudio(false, true);
    stopCall();
  });
  for (const node of document.querySelectorAll('[data-icon]')) node.innerHTML = icon(node.dataset.icon);
  applyPreferences();
  renderQuickNeeds();
  updateCall();
  route(true);
  if (demoPaused && navigator.onLine) backend.logout().catch(() => {});
})();
