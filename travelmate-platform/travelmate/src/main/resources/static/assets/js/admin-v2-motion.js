(() => {
  'use strict';

  const mediaQuery = window.matchMedia('(prefers-reduced-motion: reduce)');
  const activeAnimations = new Set();
  const EASE = 'cubic-bezier(0.2, 0.8, 0.2, 1)';

  function isReduced() {
    return mediaQuery.matches || document.documentElement.dataset.motion === 'reduced';
  }

  function play(el, keyframes, options) {
    if (!el || typeof el.animate !== 'function') return null;
    const anim = el.animate(keyframes, { fill: 'both', easing: EASE, ...options });
    activeAnimations.add(anim);
    const cleanup = () => activeAnimations.delete(anim);
    anim.finished.then(() => {
      cleanup();
      try { anim.cancel(); } catch { /* noop */ }
    }, cleanup);
    return anim;
  }

  function rollCounter(el, delay = 0) {
    if (!el || isReduced() || document.hidden || typeof el.animate !== 'function') return;
    if (el.dataset.tmAnimated === 'true') return;
    const original = (el.textContent || '').trim();
    if (!/\d/.test(original) || el.children.length > 0) return;

    el.dataset.tmAnimated = 'true';
    const reels = [];
    const fragment = document.createDocumentFragment();

    for (const ch of original) {
      if (!/\d/.test(ch)) {
        fragment.append(document.createTextNode(ch));
        continue;
      }
      const cell = document.createElement('span');
      cell.className = 'tm-counter-digit';
      const reel = document.createElement('span');
      reel.className = 'tm-counter-reel';
      reel.textContent = ch;
      cell.append(reel);
      fragment.append(cell);
      reels.push(reel);
    }

    if (!reels.length) return;
    el.replaceChildren(fragment);

    const jobs = reels.map((reel, idx) => {
      const steps = Number(reel.textContent) || 6;
      const trail = document.createElement('span');
      trail.className = 'tm-counter-trail';
      trail.setAttribute('aria-hidden', 'true');
      for (let i = 0; i < steps; i++) {
        const stepEl = document.createElement('span');
        stepEl.dataset.digit = String(i);
        trail.append(stepEl);
      }
      reel.append(trail);
      const stagger = Math.min(idx, 7) * 16;
      const anim = play(reel, [
        { transform: `translate3d(0, ${100 * steps}%, 0)` },
        { transform: 'translate3d(0, 0%, 0)' }
      ], {
        duration: Math.max(450, 580 - stagger),
        delay: delay + stagger,
        easing: 'cubic-bezier(0.22, 0.72, 0.28, 1)'
      });
      return anim ? anim.finished : Promise.resolve();
    });

    Promise.allSettled(jobs).then(() => {
      el.textContent = original;
    });
  }

  function animateCounters(scope = document) {
    if (isReduced()) return;
    const nodes = scope.querySelectorAll('[data-tm-counter]');
    nodes.forEach((node, idx) => {
      rollCounter(node, Math.min(idx, 5) * 45);
    });
  }

  function animateChartSvg(svg) {
    if (!svg || isReduced() || typeof svg.animate !== 'function') return;
    svg.querySelectorAll('.tm-chart-line').forEach((path, idx) => {
      try {
        const len = path.getTotalLength();
        if (len > 0) {
          play(path, [
            { strokeDasharray: `${len} ${len}`, strokeDashoffset: len },
            { strokeDasharray: `${len} ${len}`, strokeDashoffset: 0 }
          ], { duration: 640, delay: idx * 80 });
        }
      } catch {
        // Ignore if path has no geometry yet
      }
    });

    svg.querySelectorAll('.tm-chart-area').forEach(area => {
      play(area, [{ opacity: 0 }, { opacity: 1 }], { duration: 520, delay: 120 });
    });

    svg.querySelectorAll('.tm-chart-bar').forEach((bar, idx) => {
      bar.style.transformOrigin = 'bottom center';
      play(bar, [
        { transform: 'scaleY(0)', opacity: 0.35 },
        { transform: 'scaleY(1)', opacity: 1 }
      ], { duration: 540, delay: Math.min(idx, 12) * 22 });
    });
  }

  function bindRipples() {
    document.addEventListener('pointerdown', event => {
      if (isReduced() || event.button !== 0) return;
      const btn = event.target.closest('.tm-btn');
      if (!btn || btn.disabled || btn.getAttribute('aria-disabled') === 'true') return;
      const rect = btn.getBoundingClientRect();
      const size = Math.max(rect.width, rect.height) * 1.75;
      if (!size) return;

      const drop = document.createElement('span');
      drop.className = 'tm-ripple';
      drop.setAttribute('aria-hidden', 'true');
      drop.style.width = `${size}px`;
      drop.style.height = `${size}px`;
      drop.style.left = `${event.clientX - rect.left - size / 2}px`;
      drop.style.top = `${event.clientY - rect.top - size / 2}px`;
      btn.append(drop);

      const anim = play(drop, [
        { transform: 'scale(0.08)', opacity: 0.55 },
        { transform: 'scale(1)', opacity: 0 }
      ], { duration: 420 });
      if (anim) {
        anim.finished.finally(() => drop.remove()).catch(() => drop.remove());
      } else {
        drop.remove();
      }
    }, { passive: true });
  }

  function stopAll() {
    for (const anim of [...activeAnimations]) {
      try { anim.cancel(); } catch { /* noop */ }
    }
    activeAnimations.clear();
  }

  document.addEventListener('DOMContentLoaded', () => {
    bindRipples();
    animateCounters(document);
  });

  mediaQuery.addEventListener('change', () => {
    if (isReduced()) stopAll();
  });

  document.addEventListener('visibilitychange', () => {
    if (document.hidden) stopAll();
  });

  window.TravelMateMotion = {
    isReduced,
    play,
    animateCounters,
    animateChartSvg,
    stopAll
  };
})();
