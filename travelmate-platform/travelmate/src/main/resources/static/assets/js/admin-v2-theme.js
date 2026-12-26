(() => {
  'use strict';

  const THEME_KEY = 'tm_admin_theme';
  const SIDEBAR_KEY = 'tm_admin_sidebar_collapsed';
  const root = document.documentElement;
  const reducedQuery = window.matchMedia('(prefers-reduced-motion: reduce)');

  function readStorage(key, fallback) {
    try {
      const value = localStorage.getItem(key);
      return value !== null ? value : fallback;
    } catch {
      return fallback;
    }
  }

  function writeStorage(key, value) {
    try {
      localStorage.setItem(key, value);
    } catch {
      // Ignore storage quota / private mode restrictions
    }
  }

  function applyTheme(theme) {
    const resolved = theme === 'dark' ? 'dark' : 'light';
    root.dataset.theme = resolved;
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) {
      meta.content = resolved === 'dark' ? '#0B1420' : '#F1F5F9';
    }
    return resolved;
  }

  let currentTheme = applyTheme(readStorage(THEME_KEY, 'light'));
  if (readStorage(SIDEBAR_KEY, 'false') === 'true') {
    root.classList.add('tm-sidebar-collapsed');
  }

  function syncThemeButtons() {
    const isDark = currentTheme === 'dark';
    document.querySelectorAll('[data-tm-theme-toggle]').forEach(btn => {
      btn.setAttribute('aria-pressed', String(isDark));
      btn.title = isDark ? 'Chuyển sang giao diện sáng' : 'Chuyển sang giao diện tối';
    });
  }

  function toggleTheme() {
    currentTheme = currentTheme === 'dark' ? 'light' : 'dark';
    writeStorage(THEME_KEY, currentTheme);

    const reduce = reducedQuery.matches;
    if (!reduce && typeof document.startViewTransition === 'function' && !document.hidden) {
      root.setAttribute('data-theme-transition', '');
      const transition = document.startViewTransition(() => {
        applyTheme(currentTheme);
        syncThemeButtons();
      });
      transition.ready.catch(() => {});
      transition.finished.finally(() => {
        root.removeAttribute('data-theme-transition');
      });
      return;
    }

    applyTheme(currentTheme);
    syncThemeButtons();
  }

  document.addEventListener('DOMContentLoaded', () => {
    syncThemeButtons();
    document.querySelectorAll('[data-tm-theme-toggle]').forEach(btn => {
      btn.addEventListener('click', toggleTheme);
    });
  });

  window.TravelMateTheme = {
    get: () => currentTheme,
    toggle: toggleTheme,
    sidebarKey: SIDEBAR_KEY,
    readStorage,
    writeStorage
  };
})();
