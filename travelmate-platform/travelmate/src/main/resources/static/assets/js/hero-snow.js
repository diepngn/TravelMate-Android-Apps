(function () {
  'use strict';

  function initHeroSnow() {
    var canvas = document.getElementById('heroSnowCanvas');
    if (!canvas) return;
    var hero = canvas.closest('.hero-section');
    if (!hero) return;

    var ctx = canvas.getContext('2d');
    if (!ctx) return;

    var motionQuery = window.matchMedia
      ? window.matchMedia('(prefers-reduced-motion: reduce)')
      : null;

    var width = 0;
    var height = 0;
    var dpr = 1;
    var flakes = [];
    var trail = [];
    var rafId = 0;
    var lastTime = 0;
    var isHeroVisible = true;
    var isPageVisible = !document.hidden;
    var pointer = {
      active: false,
      x: -9999,
      y: -9999,
      vx: 0,
      vy: 0,
      lastTrailX: -9999,
      lastTrailY: -9999,
      strength: 0
    };

    var sprite = createSnowflakeSprite();

    function createSnowflakeSprite() {
      var size = 24;
      var off = document.createElement('canvas');
      off.width = size;
      off.height = size;
      var octx = off.getContext('2d');
      var half = size / 2;
      var grad = octx.createRadialGradient(half, half, 0.4, half, half, half);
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

    function createFlake(randomY) {
      var depth = 0.3 + Math.random() * 0.7;
      return {
        x: Math.random() * (width || 1200),
        y: randomY ? Math.random() * (height || 620) : -10 - Math.random() * 35,
        depth: depth,
        radius: 1.4 + depth * 2.5,
        speedY: 16 + depth * 22,
        windX: 3 + depth * 5,
        swayAmp: 7 + depth * 11,
        swayFreq: 0.45 + Math.random() * 0.65,
        phase: Math.random() * Math.PI * 2,
        baseAlpha: 0.42 + depth * 0.48,
        offsetVx: 0,
        offsetVy: 0
      };
    }

    function syncSize() {
      var rect = hero.getBoundingClientRect();
      var nextW = Math.max(1, Math.round(rect.width));
      var nextH = Math.max(1, Math.round(rect.height));
      var nextDpr = Math.min(window.devicePixelRatio || 1, 2);

      if (nextW === width && nextH === height && nextDpr === dpr) return;

      width = nextW;
      height = nextH;
      dpr = nextDpr;
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

      var targetCount = Math.min(130, Math.max(48, Math.round((width * height) / 8800)));
      while (flakes.length < targetCount) {
        flakes.push(createFlake(true));
      }
      if (flakes.length > targetCount) {
        flakes.length = targetCount;
      }
    }

    function smoothstep(edge0, edge1, x) {
      var t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
      return t * t * (3 - 2 * t);
    }

    function clearCanvas() {
      ctx.clearRect(0, 0, width, height);
    }

    function updateAndDraw(now) {
      if (!isHeroVisible || !isPageVisible || (motionQuery && motionQuery.matches)) {
        rafId = 0;
        return;
      }

      if (!lastTime) lastTime = now;
      var dt = Math.min((now - lastTime) / 1000, 0.05);
      lastTime = now;
      var elapsed = now / 1000;

      // Decay pointer clearing smoothly when pointer leaves
      if (pointer.active) {
        pointer.strength = Math.min(1, pointer.strength + dt * 7);
      } else {
        pointer.strength = Math.max(0, pointer.strength - dt * 1.4);
      }
      pointer.vx *= Math.pow(0.08, dt);
      pointer.vy *= Math.pow(0.08, dt);

      // Update swept cursor wake trail
      for (var i = trail.length - 1; i >= 0; i--) {
        trail[i].life -= dt * 0.95;
        if (trail[i].life <= 0) {
          trail.splice(i, 1);
        }
      }

      clearCanvas();

      var baseClearRadius = width < 640 ? 86 : 128;
      var clearRadius = baseClearRadius * (0.45 + 0.55 * pointer.strength);

      for (var j = 0; j < flakes.length; j++) {
        var f = flakes[j];

        var swayX = Math.sin(elapsed * f.swayFreq + f.phase) * f.swayAmp;
        f.x += (f.windX + swayX + f.offsetVx) * dt;
        f.y += (f.speedY + f.offsetVy) * dt;

        // Exponential damping for wind push displacement
        var damp = Math.pow(0.14, dt);
        f.offsetVx *= damp;
        f.offsetVy *= damp;

        // Interactive cursor & swept wake clearing
        var minNormDist = 99;

        if (pointer.strength > 0.02) {
          var dx = f.x - pointer.x;
          var dy = f.y - pointer.y;
          var distSq = dx * dx + dy * dy;
          var interactR = clearRadius * 1.25;

          if (distSq < interactR * interactR) {
            var dist = Math.sqrt(distSq) || 0.001;
            var norm = dist / Math.max(1, clearRadius);
            if (norm < minNormDist) minNormDist = norm;

            // Gently part snow around the moving cursor
            var pushFactor = (1 - dist / interactR);
            var speedBias = Math.min(1.8, 0.75 + Math.hypot(pointer.vx, pointer.vy) / 550);
            var impulse = 190 * pushFactor * speedBias * pointer.strength;
            f.offsetVx += ((dx / dist) * impulse + pointer.vx * 0.14 * pushFactor) * dt;
            f.offsetVy += ((dy / dist) * impulse + pointer.vy * 0.14 * pushFactor) * dt;
          }
        }

        for (var k = 0; k < trail.length; k++) {
          var node = trail[k];
          var nodeR = baseClearRadius * 0.78 * node.life;
          if (nodeR < 10) continue;
          var tdx = f.x - node.x;
          var tdy = f.y - node.y;
          var tDistSq = tdx * tdx + tdy * tdy;
          if (tDistSq < nodeR * nodeR * 1.35) {
            var tNorm = Math.sqrt(tDistSq) / nodeR;
            if (tNorm < minNormDist) minNormDist = tNorm;
          }
        }

        // Wrap around top/edges cleanly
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

        // Alpha drops completely inside the cleared window, smoothly feathering at the rim
        var visibility = minNormDist < 1.15 ? smoothstep(0.56, 1.15, minNormDist) : 1;
        var alpha = f.baseAlpha * visibility;
        if (alpha <= 0.015) continue;

        var drawSize = f.radius * 3.1;
        ctx.globalAlpha = alpha;
        ctx.drawImage(sprite, f.x - drawSize * 0.5, f.y - drawSize * 0.5, drawSize, drawSize);
      }

      ctx.globalAlpha = 1;
      rafId = window.requestAnimationFrame(updateAndDraw);
    }

    function startLoop() {
      if (motionQuery && motionQuery.matches) {
        clearCanvas();
        return;
      }
      if (!rafId && isHeroVisible && isPageVisible) {
        lastTime = 0;
        rafId = window.requestAnimationFrame(updateAndDraw);
      }
    }

    function stopLoop() {
      if (rafId) {
        window.cancelAnimationFrame(rafId);
        rafId = 0;
      }
    }

    function handlePointerMove(e) {
      if (!isHeroVisible) return;
      var rect = hero.getBoundingClientRect();
      var relX = e.clientX - rect.left;
      var relY = e.clientY - rect.top;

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

      var moveDist = Math.hypot(relX - pointer.lastTrailX, relY - pointer.lastTrailY);
      if (moveDist >= 16) {
        trail.push({ x: relX, y: relY, life: 1 });
        if (trail.length > 20) trail.shift();
        pointer.lastTrailX = relX;
        pointer.lastTrailY = relY;
      }
    }

    function handlePointerLeave() {
      pointer.active = false;
    }

    window.addEventListener('pointermove', handlePointerMove, { passive: true });
    document.addEventListener('mouseleave', handlePointerLeave, { passive: true });
    window.addEventListener('blur', handlePointerLeave, { passive: true });

    document.addEventListener('visibilitychange', function () {
      isPageVisible = !document.hidden;
      if (isPageVisible) {
        startLoop();
      } else {
        stopLoop();
      }
    });

    if ('IntersectionObserver' in window) {
      var io = new IntersectionObserver(function (entries) {
        isHeroVisible = entries.some(function (entry) { return entry.isIntersecting; });
        if (isHeroVisible) {
          startLoop();
        } else {
          pointer.active = false;
          stopLoop();
        }
      }, { threshold: 0.02 });
      io.observe(hero);
    }

    if ('ResizeObserver' in window) {
      var ro = new ResizeObserver(function () {
        syncSize();
      });
      ro.observe(hero);
    } else {
      window.addEventListener('resize', syncSize, { passive: true });
    }

    if (motionQuery) {
      var onMotionChange = function () {
        if (motionQuery.matches) {
          stopLoop();
          clearCanvas();
        } else {
          startLoop();
        }
      };
      if (typeof motionQuery.addEventListener === 'function') {
        motionQuery.addEventListener('change', onMotionChange);
      }
    }

    syncSize();
    startLoop();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initHeroSnow);
  } else {
    initHeroSnow();
  }
})();
