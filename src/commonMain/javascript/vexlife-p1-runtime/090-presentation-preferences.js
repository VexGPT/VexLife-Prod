//! Owner: Thought visibility + theme presentation preferences
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const THOUGHT_VISIBILITY_KEY = 'vexlife-prod.presentation.thoughts-visible';

  const loadThoughtVisibility = () => {
    try {
      const stored = localStorage.getItem(THOUGHT_VISIBILITY_KEY);
      if (stored === 'false') state.thoughtsVisible = false;
      else if (stored === 'true') state.thoughtsVisible = true;
    } catch {}
  };

  const saveThoughtVisibility = () => {
    try {
      localStorage.setItem(THOUGHT_VISIBILITY_KEY, String(state.thoughtsVisible));
    } catch {}
  };

  const currentTheme = () =>
    document.documentElement.dataset.theme ||
    (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');

  const applyTheme = () => {
    try {
      state.theme = localStorage.getItem('vexlife-prod.presentation.theme');
    } catch {
      state.theme = null;
    }
    if (state.theme === 'light' || state.theme === 'dark') {
      document.documentElement.dataset.theme = state.theme;
    } else {
      delete document.documentElement.dataset.theme;
    }
  };

  const toggleTheme = () => {
    state.theme = currentTheme() === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = state.theme;
    try {
      localStorage.setItem('vexlife-prod.presentation.theme', state.theme);
    } catch {}
  };

