(() => {
  const form = document.getElementById('setup-form');
  const start = document.getElementById('get-started');

  function panel({ choices, save, open }) {
    function sync() {
      start.disabled = !form.elements.ai.value || !form.elements.voice.value;
    }

    document.getElementById('prototype-sign-in').addEventListener('click', () => {
      document.getElementById('sign-in-status').hidden = false;
    });
    document.getElementById('try-demo').addEventListener('click', () => {
      const { ai, voice } = choices();
      open(ai === null || voice === null ? 'setup' : 'home');
    });
    document.getElementById('setup-back').addEventListener('click', () => open('welcome'));
    form.addEventListener('change', sync);
    form.addEventListener('submit', event => {
      event.preventDefault();
      if (start.disabled) return;
      save(form.elements.ai.value === 'allow', form.elements.voice.value === 'allow');
      open('home');
    });

    return () => {
      const { ai, voice } = choices();
      for (const input of form.querySelectorAll('input')) {
        const decision = input.name === 'ai' ? ai : voice;
        input.checked = decision !== null && (input.value === 'allow') === decision;
      }
      sync();
    };
  }

  window.MyWordsOnboarding = { panel };
})();
