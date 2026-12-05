// Sign-up tab logic for the login page.
// Adds a Sign up tab next to Sign in. A signed-up user's email, preferred
// voice and preferred language are saved on this device, and the setup page
// (permission choices) appears on their first visit. The tab switching,
// password-match check and preference saving live here.
(() => {
  const key = 'signup-account';
  const form = document.getElementById('signup-form');
  const tabs = { signIn: document.getElementById('tab-sign-in'), signUp: document.getElementById('tab-sign-up') };
  const panes = { signIn: document.getElementById('sign-in-pane'), signUp: document.getElementById('sign-up-pane') };
  const confirmNote = document.getElementById('signup-confirm-note');
  const nameNoteId = 'signup-name-note';

  const copy = window.MyWordsCopy;
  const services = window.MyWordsServices;
  if (!form || !copy || !services) return;
  const t = copy.translate;

  const readAccount = () => {
    try {
      const raw = localStorage.getItem('mywords-v1:' + key);
      return raw ? JSON.parse(raw) : null;
    } catch { return null; }
  };
  const currentLanguage = () => {
    try {
      const raw = localStorage.getItem('mywords-v1:preferences');
      return raw ? (JSON.parse(raw).language || 'en') : 'en';
    } catch { return 'en'; }
  };

  function selectTab(name) {
    for (const id of ['signIn', 'signUp']) {
      const active = id === name;
      tabs[id].setAttribute('aria-selected', String(active));
      panes[id].hidden = !active;
    }
  }

  function relabel() {
    const language = currentLanguage();
    for (const node of document.querySelectorAll('#welcome [data-copy]')) {
      node.textContent = t(node.dataset.copy, language);
    }
    for (const node of document.querySelectorAll('#welcome [data-placeholder]')) {
      node.placeholder = t(node.dataset.placeholder, language);
    }
    document.documentElement.lang = copy.locales[language];
  }

  function applyPlaceholders() {
    const language = currentLanguage();
    for (const node of document.querySelectorAll('#welcome [data-placeholder]')) {
      node.placeholder = t(node.dataset.placeholder, language);
    }
  }

  // Show the translated Email / Password words inside the log in boxes,
  // and keep them in step whenever the app language changes (applyPreferences
  // updates <html lang> after every switch).
  document.addEventListener('DOMContentLoaded', () => {
    applyPlaceholders();
    new MutationObserver(applyPlaceholders)
      .observe(document.documentElement, { attributes: true, attributeFilter: ['lang'] });
  });

  function showNameNote(text) {
    let note = document.getElementById(nameNoteId);
    if (!note) {
      note = document.createElement('p');
      note.id = nameNoteId;
      note.className = 'form-hint signup-error';
      note.setAttribute('role', 'status');
      form.prepend(note);
    }
    note.hidden = false;
    note.textContent = text;
  }

  tabs.signIn.addEventListener('click', () => { selectTab('signIn'); tabs.signIn.focus(); });
  tabs.signUp.addEventListener('click', () => { selectTab('signUp'); tabs.signUp.focus(); });

  form.addEventListener('submit', event => {
    event.preventDefault();
    confirmNote.hidden = true;
    const existing = document.getElementById(nameNoteId);
    if (existing) existing.hidden = true;

    const language = form.elements.language.value;
    const email = form.elements.email.value.trim();
    const password = form.elements.password.value;
    const confirm = form.elements.confirm.value;
    const voice = form.elements.voice.value;

    if (!language) { selectTab('signUp'); return showNameNote(t('appLanguageLabel', 'en')); }
    if (!email || !email.includes('@')) return showNameNote(t('emailInvalid', currentLanguage()));
    if (!password || !confirm) return showNameNote(t('passwordMissing', currentLanguage()));
    if (password.length < 6) return showNameNote(t('passwordShort', currentLanguage()));
    if (password !== confirm) {
      // The mismatch message shows under the second password field.
      confirmNote.hidden = false;
      form.elements.confirm.focus();
      return;
    }

    services.localData.write(key, { email, voice, language });
    services.localData.write('preferences', {
      speechVoice: voice, language, suggestionLanguage: language === 'en' ? 'match' : language
    });
    // Reload so app.js picks up the saved voice/language, then continue
    // automatically: with consent still unset, route() opens the setup page
    // for this new user's permission choices.
    services.localData.write('signup-continue', true);
    location.reload();
  });

  // Always start a page change at the top. The app calls scrollTo(0,0) inside
  // route(), but the browser's own hash navigation runs first, when the target
  // section is still hidden, so the old scroll position survives. Scrolling
  // again on the next frame, after the new page is visible, fixes it.
  if ('scrollRestoration' in history) history.scrollRestoration = 'manual';
  window.addEventListener('hashchange', () => {
    window.requestAnimationFrame(() => window.scrollTo(0, 0));
  });

  // After the reload following a sign-up, continue into the app.
  document.addEventListener('DOMContentLoaded', () => {
    const account = readAccount();
    if (account?.email) form.elements.email.value = account.email;
    try {
      if (localStorage.getItem('mywords-v1:signup-continue') === 'true') {
        localStorage.removeItem('mywords-v1:signup-continue');
        document.getElementById('try-demo').click();
      }
    } catch {}
  });
})();
