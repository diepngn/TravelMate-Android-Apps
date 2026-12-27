import { useEffect, useRef } from 'react';

function createSnowflakeSprite() {
  const size = 24;
  const off = document.createElement('canvas');
  off.width = size;
  off.height = size;
  const octx = off.getContext('2d');
  if (!octx) return off;

  const half = size / 2;
  const grad = octx.createRadialGradient(half, half, 0.4, half, half, half);
  grad.addColorStop(0, 'rgba(255, 255, 255, 0.98)');
  grad.addColorStop(0.42, 'rgba(240, 249, 255, 0.82)');
  grad.addColorStop(0.75, 'rgba(219, 234, 254, 0.3)');
  grad.addColorStop(1, 'rgba(255, 255, 255, 0)');
  octx.fillStyle = grad;
  octx.beginPath();
  octx.arc(half, half, half, 0, Math.PI * 2);
  octx.fill();
  return off;
}

function smoothstep(edge0, edge1, x) {
  const t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
  return t * t * (3 - 2 * t);
}

export default function HeroSnowCanvas() {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return undefined;
    const hero = canvas.closest('.hero-section');
    const ctx = canvas.getContext('2d');
    if (!hero || !ctx) return undefined;

    const motionQuery = window.matchMedia
      ? window.matchMedia('(prefers-reduced-motion: reduce)')
      : null;

    let width = 0;
    let height = 0;
    let dpr = 1;
    let rafId = 0;
    let lastTime = 0;
    let isHeroVisible = true;
    let isPageVisible = !document.hidden;
    const flakes = [];
    const trail = [];
    const sprite = createSnowflakeSprite();
    const pointer = {
      active: false,
      x: -9999,
      y: -9999,
      vx: 0,
      vy: 0,
      lastTrailX: -9999,
      lastTrailY: -9999,
      strength: 0,
    };

    const createFlake = (randomY) => {
      const depth = 0.3 + Math.random() * 0.7;
      return {
        x: Math.random() * (width || 1200),
        y: randomY ? Math.random() * (height || 620) : -10 - Math.random() * 35,
        depth,
        radius: 1.4 + depth * 2.5,
        speedY: 16 + depth * 22,
        windX: 3 + depth * 5,
        swayAmp: 7 + depth * 11,
        swayFreq: 0.45 + Math.random() * 0.65,
        phase: Math.random() * Math.PI * 2,
        baseAlpha: 0.42 + depth * 0.48,
        offsetVx: 0,
        offsetVy: 0,
      };
    };

    const syncSize = () => {
      const rect = hero.getBoundingClientRect();
      const nextW = Math.max(1, Math.round(rect.width));
      const nextH = Math.max(1, Math.round(rect.height));
      const nextDpr = Math.min(window.devicePixelRatio || 1, 2);
      if (nextW === width && nextH === height && nextDpr === dpr) return;

      width = nextW;
      height = nextH;
      dpr = nextDpr;
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      const targetCount = Math.min(130, Math.max(48, Math.round((width * height) / 8800)));
      while (flakes.length < targetCount) flakes.push(createFlake(true));
      if (flakes.length > targetCount) flakes.length = targetCount;
    };

    const clearCanvas = () => ctx.clearRect(0, 0, width, height);

    const stopLoop = () => {
      if (rafId) {
        window.cancelAnimationFrame(rafId);
        rafId = 0;
      }
    };

    const updateAndDraw = (now) => {
      if (!isHeroVisible || !isPageVisible || (motionQuery && motionQuery.matches)) {
        rafId = 0;
        return;
      }

      if (!lastTime) lastTime = now;
      const dt = Math.min((now - lastTime) / 1000, 0.05);
      lastTime = now;
      const elapsed = now / 1000;

      pointer.strength = pointer.active
        ? Math.min(1, pointer.strength + dt * 7)
        : Math.max(0, pointer.strength - dt * 1.4);
      pointer.vx *= Math.pow(0.08, dt);
      pointer.vy *= Math.pow(0.08, dt);

      for (let i = trail.length - 1; i >= 0; i -= 1) {
        trail[i].life -= dt * 0.95;
        if (trail[i].life <= 0) trail.splice(i, 1);
      }

      clearCanvas();

      const baseClearRadius = width < 640 ? 86 : 128;
      const clearRadius = baseClearRadius * (0.45 + 0.55 * pointer.strength);
      const damp = Math.pow(0.14, dt);

      for (let j = 0; j < flakes.length; j += 1) {
        const f = flakes[j];
        const swayX = Math.sin(elapsed * f.swayFreq + f.phase) * f.swayAmp;
        f.x += (f.windX + swayX + f.offsetVx) * dt;
        f.y += (f.speedY + f.offsetVy) * dt;
        f.offsetVx *= damp;
        f.offsetVy *= damp;

        let minNormDist = 99;
        if (pointer.strength > 0.02) {
          const dx = f.x - pointer.x;
          const dy = f.y - pointer.y;
          const distSq = dx * dx + dy * dy;
          const interactR = clearRadius * 1.25;
          if (distSq < interactR * interactR) {
            const dist = Math.sqrt(distSq) || 0.001;
            const norm = dist / Math.max(1, clearRadius);
            if (norm < minNormDist) minNormDist = norm;

            const pushFactor = 1 - dist / interactR;
            const speedBias = Math.min(1.8, 0.75 + Math.hypot(pointer.vx, pointer.vy) / 550);
            const impulse = 190 * pushFactor * speedBias * pointer.strength;
            f.offsetVx += ((dx / dist) * impulse + pointer.vx * 0.14 * pushFactor) * dt;
            f.offsetVy += ((dy / dist) * impulse + pointer.vy * 0.14 * pushFactor) * dt;
          }
        }

        for (let k = 0; k < trail.length; k += 1) {
          const node = trail[k];
          const nodeR = baseClearRadius * 0.78 * node.life;
          if (nodeR < 10) continue;
          const tdx = f.x - node.x;
          const tdy = f.y - node.y;
          const tDistSq = tdx * tdx + tdy * tdy;
          if (tDistSq < nodeR * nodeR * 1.35) {
            const tNorm = Math.sqrt(tDistSq) / nodeR;
            if (tNorm < minNormDist) minNormDist = tNorm;
          }
        }

        if (f.y > height + 14) {
          f.y = -10 - Math.random() * 18;
          f.x = Math.random() * width;
          f.offsetVx = 0;
          f.offsetVy = 0;
        } else if (f.x > width + 16) {
          f.x = -12;
        } else if (f.x < -16) {
          f.x = width + 12;
        }

        const visibility = minNormDist < 1.15 ? smoothstep(0.56, 1.15, minNormDist) : 1;
        const alpha = f.baseAlpha * visibility;
        if (alpha <= 0.015) continue;

        const drawSize = f.radius * 3.1;
        ctx.globalAlpha = alpha;
        ctx.drawImage(sprite, f.x - drawSize * 0.5, f.y - drawSize * 0.5, drawSize, drawSize);
      }

      ctx.globalAlpha = 1;
      rafId = window.requestAnimationFrame(updateAndDraw);
    };

    const startLoop = () => {
      if (motionQuery && motionQuery.matches) {
        clearCanvas();
        return;
      }
      if (!rafId && isHeroVisible && isPageVisible) {
        lastTime = 0;
        rafId = window.requestAnimationFrame(updateAndDraw);
      }
    };

    const handlePointerMove = (e) => {
      if (!isHeroVisible) return;
      const rect = hero.getBoundingClientRect();
      const relX = e.clientX - rect.left;
      const relY = e.clientY - rect.top;

      if (relX < -30 || relX > rect.width + 30 || relY < -30 || relY > rect.height + 30) {
        pointer.active = false;
        return;
      }

      if (pointer.active) {
        pointer.vx = Math.max(-750, Math.min(750, (relX - pointer.x) * 20));
        pointer.vy = Math.max(-750, Math.min(750, (relY - pointer.y) * 20));
      }

      pointer.x = relX;
      pointer.y = relY;
      pointer.active = true;

      if (Math.hypot(relX - pointer.lastTrailX, relY - pointer.lastTrailY) >= 16) {
        trail.push({ x: relX, y: relY, life: 1 });
        if (trail.length > 20) trail.shift();
        pointer.lastTrailX = relX;
        pointer.lastTrailY = relY;
      }
    };

    const handlePointerLeave = () => {
      pointer.active = false;
    };

    const handleVisibility = () => {
      isPageVisible = !document.hidden;
      if (isPageVisible) startLoop();
      else stopLoop();
    };

    window.addEventListener('pointermove', handlePointerMove, { passive: true });
    document.addEventListener('mouseleave', handlePointerLeave, { passive: true });
    window.addEventListener('blur', handlePointerLeave, { passive: true });
    document.addEventListener('visibilitychange', handleVisibility);

    let io = null;
    if ('IntersectionObserver' in window) {
      io = new IntersectionObserver((entries) => {
        isHeroVisible = entries.some((entry) => entry.isIntersecting);
        if (isHeroVisible) startLoop();
        else {
          pointer.active = false;
          stopLoop();
        }
      }, { threshold: 0.02 });
      io.observe(hero);
    }

    let ro = null;
    if ('ResizeObserver' in window) {
      ro = new ResizeObserver(syncSize);
      ro.observe(hero);
    } else {
      window.addEventListener('resize', syncSize, { passive: true });
    }

    const onMotionChange = () => {
      if (motionQuery && motionQuery.matches) {
        stopLoop();
        clearCanvas();
      } else {
        startLoop();
      }
    };
    motionQuery?.addEventListener?.('change', onMotionChange);

    syncSize();
    startLoop();

    return () => {
      stopLoop();
      window.removeEventListener('pointermove', handlePointerMove);
      document.removeEventListener('mouseleave', handlePointerLeave);
      window.removeEventListener('blur', handlePointerLeave);
      document.removeEventListener('visibilitychange', handleVisibility);
      io?.disconnect();
      if (ro) ro.disconnect();
      else window.removeEventListener('resize', syncSize);
      motionQuery?.removeEventListener?.('change', onMotionChange);
    };
  }, []);

  return <canvas ref={canvasRef} className="hero-snow-canvas" aria-hidden="true" />;
}
