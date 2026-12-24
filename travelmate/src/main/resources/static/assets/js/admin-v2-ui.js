(() => {
  'use strict';

  const SEARCH_ITEMS = [
    { label: 'Tổng quan vận hành', group: 'Tổng quan', url: '/admin/dashboard', keywords: 'tong quan dashboard thong ke' },
    { label: 'Đặt phòng', group: 'Quản lý đặt phòng', url: '/admin/bookings', keywords: 'dat phong booking doi soat hoan tien' },
    { label: 'Tình trạng phòng', group: 'Quản lý đặt phòng', url: '/admin/availability', keywords: 'tinh trang phong trong lich check-in' },
    { label: 'Quản lý Tour', group: 'Quản lý Tour & Combo', url: '/admin/tours', keywords: 'tour combo lich trinh gia' },
    { label: 'Đơn Tour & Combo', group: 'Quản lý Tour & Combo', url: '/admin/trip-orders', keywords: 'don tour combo trip order du lich' },
    { label: 'Đánh giá Tour', group: 'Quản lý Tour & Combo', url: '/admin/tour-reviews', keywords: 'danh gia tour review' },
    { label: 'Cơ sở lưu trú', group: 'Quản lý nội dung', url: '/admin/accommodations', keywords: 'khach san villa homestay resort co so ar toa do' },
    { label: 'Duyệt phòng', group: 'Quản lý nội dung', url: '/admin/rooms', keywords: 'phong duyet phong room hinh anh' },
    { label: 'Đánh giá', group: 'Quản lý nội dung', url: '/admin/reviews', keywords: 'danh gia review luu tru' },
    { label: 'Bài viết du lịch', group: 'Quản lý nội dung', url: '/admin/travel-posts', keywords: 'cam nang bai viet travel post dia diem' },
    { label: 'Người dùng', group: 'Quản lý nội dung', url: '/admin/users', keywords: 'nguoi dung khach hang doi tac admin tai khoan' },
    { label: 'Doanh thu', group: 'Tài chính', url: '/admin/revenue', keywords: 'doanh thu hoa hong commission' },
    { label: 'Quyết toán', group: 'Tài chính', url: '/admin/settlements', keywords: 'quyet toan settlement' },
    { label: 'Yêu cầu rút tiền', group: 'Tài chính', url: '/admin/withdrawals', keywords: 'rut tien vi partner withdrawal' },
    { label: 'Voucher', group: 'Tài chính', url: '/admin/vouchers', keywords: 'voucher ma giam gia uu dai' },
    { label: 'Yêu cầu hỗ trợ', group: 'Hỗ trợ', url: '/admin/support', keywords: 'ho tro ticket phan hoi' },
    { label: 'Nhật ký thao tác', group: 'Hệ thống', url: '/admin/audit-log', keywords: 'nhat ky audit log lich su' },
    { label: 'Xem trang người dùng', group: 'Hệ thống', url: '/', keywords: 'trang chu user site public', external: true }
  ];

  /* ── Toast Stack ─────────────────────────────────────────────────────── */
  function toast(message, type = 'info', duration = 3800) {
    const stack = document.getElementById('tm-toast-stack');
    if (!stack || !message) return;

    const item = document.createElement('div');
    item.className = `tm-toast tm-toast--${type}`;
    item.setAttribute('role', 'status');

    const text = document.createElement('span');
    text.textContent = message;

    const closeBtn = document.createElement('button');
    closeBtn.type = 'button';
    closeBtn.className = 'tm-toast-close';
    closeBtn.setAttribute('aria-label', 'Đóng thông báo');
    closeBtn.innerHTML = '&times;';

    const dismiss = () => {
      if (!item.isConnected) return;
      item.style.opacity = '0';
      item.style.transform = 'translateY(6px)';
      item.style.transition = 'opacity 180ms ease, transform 180ms ease';
      setTimeout(() => item.remove(), 190);
    };

    closeBtn.addEventListener('click', dismiss);
    item.append(text, closeBtn);
    stack.append(item);

    if (duration > 0) {
      setTimeout(dismiss, duration);
    }
  }

  /* ── Sidebar Dock Collapse, Accordion Groups & Collapsed Flyouts ─────── */
  function initSidebar() {
    const root = document.documentElement;
    const sidebar = document.getElementById('tm-sidebar');
    const backdrop = document.getElementById('tm-sidebar-backdrop');
    const mobileBtn = document.getElementById('tm-mobile-menu-btn');
    const dockToggle = document.getElementById('tm-dock-toggle');
    const nav = document.getElementById('tm-nav');
    const indicator = document.getElementById('tm-nav-indicator');
    const groups = [...(nav?.querySelectorAll('.tm-nav-group') || [])];

    function setGroupOpen(group, open) {
      group.classList.toggle('is-open', open);
      const toggle = group.querySelector('.tm-nav-group-toggle');
      const subwrap = group.querySelector('.tm-nav-subwrap');
      if (toggle) toggle.setAttribute('aria-expanded', String(open));
      if (subwrap) subwrap.setAttribute('aria-hidden', String(!open));
    }

    function closeFlyouts(except = null) {
      groups.forEach(group => {
        if (group !== except) group.classList.remove('is-flyout');
      });
    }

    function positionNavIndicator() {
      if (!nav || !indicator) return;
      const activeTopLink = nav.querySelector(':scope > a.tm-nav-item.is-active');
      if (!activeTopLink) {
        indicator.classList.remove('is-ready');
        return;
      }
      indicator.style.height = `${activeTopLink.offsetHeight}px`;
      indicator.style.transform = `translate3d(0, ${activeTopLink.offsetTop}px, 0)`;
      indicator.classList.add('is-ready');
    }

    groups.forEach(group => {
      const toggle = group.querySelector('.tm-nav-group-toggle');
      const subwrap = group.querySelector('.tm-nav-subwrap');
      if (!toggle) return;

      toggle.addEventListener('click', e => {
        e.stopPropagation();
        const isCollapsedDesktop = root.classList.contains('tm-sidebar-collapsed') && window.innerWidth > 960;
        if (isCollapsedDesktop) {
          const willFlyout = !group.classList.contains('is-flyout');
          closeFlyouts(group);
          if (willFlyout && subwrap) {
            const rect = toggle.getBoundingClientRect();
            const topPx = Math.max(16, Math.min(rect.top, window.innerHeight - 280));
            subwrap.style.setProperty('--tm-flyout-top', `${topPx}px`);
            group.classList.add('is-flyout');
          } else {
            group.classList.remove('is-flyout');
          }
          return;
        }

        const willOpen = !group.classList.contains('is-open');
        groups.forEach(other => {
          if (other !== group) setGroupOpen(other, false);
        });
        setGroupOpen(group, willOpen);
      });
    });

    if (dockToggle) {
      dockToggle.addEventListener('click', () => {
        closeFlyouts();
        const collapsed = root.classList.toggle('tm-sidebar-collapsed');
        dockToggle.setAttribute('aria-expanded', String(!collapsed));
        if (window.TravelMateTheme) {
          window.TravelMateTheme.writeStorage(window.TravelMateTheme.sidebarKey, String(collapsed));
        }
        setTimeout(positionNavIndicator, 250);
      });
      dockToggle.setAttribute('aria-expanded', String(!root.classList.contains('tm-sidebar-collapsed')));
    }

    function setMobileOpen(open) {
      if (!sidebar || !backdrop) return;
      sidebar.classList.toggle('is-mobile-open', open);
      backdrop.classList.toggle('is-open', open);
      if (mobileBtn) mobileBtn.setAttribute('aria-expanded', String(open));
    }

    mobileBtn?.addEventListener('click', () => {
      setMobileOpen(!sidebar?.classList.contains('is-mobile-open'));
    });
    backdrop?.addEventListener('click', () => setMobileOpen(false));
    document.addEventListener('click', e => {
      if (!e.target.closest('.tm-nav-group')) closeFlyouts();
    });
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') {
        setMobileOpen(false);
        closeFlyouts();
      }
    });

    positionNavIndicator();
    window.addEventListener('resize', () => {
      if (window.innerWidth <= 960) closeFlyouts();
      positionNavIndicator();
    });
  }

  /* ── Submenu Active Pill ─────────────────────────────────────────────── */
  function initSubmenuPill() {
    document.querySelectorAll('.tm-submenu').forEach(menu => {
      const pill = menu.querySelector('.tm-submenu-pill');
      const active = menu.querySelector('.tm-submenu-link.is-active');
      if (!pill || !active) return;

      const place = () => {
        pill.style.width = `${active.offsetWidth}px`;
        pill.style.transform = `translate3d(${active.offsetLeft}px, 0, 0)`;
        pill.classList.add('is-ready');
      };
      place();
      window.addEventListener('resize', place);
    });
  }

  /* ── Header Popovers & Global Search ─────────────────────────────────── */
  function initHeaderPopovers() {
    const wraps = [...document.querySelectorAll('[data-tm-popover-wrap]')];
    const closeAll = except => {
      wraps.forEach(wrap => {
        if (wrap === except) return;
        const trigger = wrap.querySelector('[data-tm-popover-trigger]');
        const panel = wrap.querySelector('[data-tm-popover-panel]');
        if (trigger) trigger.setAttribute('aria-expanded', 'false');
        if (panel) panel.hidden = true;
      });
    };

    wraps.forEach(wrap => {
      const trigger = wrap.querySelector('[data-tm-popover-trigger]');
      const panel = wrap.querySelector('[data-tm-popover-panel]');
      if (!trigger || !panel) return;

      trigger.addEventListener('click', e => {
        e.stopPropagation();
        const willOpen = panel.hidden;
        closeAll(wrap);
        panel.hidden = !willOpen;
        trigger.setAttribute('aria-expanded', String(willOpen));
      });
    });

    document.addEventListener('click', e => {
      if (!e.target.closest('[data-tm-popover-wrap]')) closeAll(null);
    });
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') closeAll(null);
    });

    // Global Search
    const searchInput = document.getElementById('tm-global-search-input');
    const searchDropdown = document.getElementById('tm-global-search-results');
    if (!searchInput || !searchDropdown) return;

    let highlightedIndex = -1;
    let currentMatches = [];

    const normalize = str => (str || '').toLowerCase()
      .normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd');

    function renderResults(query) {
      const q = normalize(query.trim());
      currentMatches = q
        ? SEARCH_ITEMS.filter(item => normalize(item.label + ' ' + item.group + ' ' + item.keywords).includes(q)).slice(0, 8)
        : SEARCH_ITEMS.slice(0, 6);

      highlightedIndex = currentMatches.length ? 0 : -1;
      searchDropdown.innerHTML = '';

      if (!currentMatches.length) {
        const empty = document.createElement('div');
        empty.className = 'tm-search-option';
        empty.style.cursor = 'default';
        empty.textContent = 'Không tìm thấy chức năng phù hợp.';
        searchDropdown.append(empty);
      } else {
        currentMatches.forEach((item, idx) => {
          const a = document.createElement('a');
          a.className = 'tm-search-option' + (idx === 0 ? ' is-highlighted' : '');
          a.href = item.url;
          if (item.external) a.target = '_blank';
          a.innerHTML = `<span></span><small></small>`;
          a.querySelector('span').textContent = item.label;
          a.querySelector('small').textContent = item.group;
          searchDropdown.append(a);
        });
      }
      searchDropdown.hidden = false;
      searchInput.setAttribute('aria-expanded', 'true');
    }

    function closeSearch() {
      searchDropdown.hidden = true;
      searchInput.setAttribute('aria-expanded', 'false');
    }

    searchInput.addEventListener('focus', () => renderResults(searchInput.value));
    searchInput.addEventListener('input', () => renderResults(searchInput.value));
    searchInput.addEventListener('keydown', e => {
      const opts = [...searchDropdown.querySelectorAll('a.tm-search-option')];
      if (e.key === 'Escape') {
        closeSearch();
        searchInput.blur();
      } else if (e.key === 'ArrowDown' && opts.length) {
        e.preventDefault();
        highlightedIndex = (highlightedIndex + 1) % opts.length;
        opts.forEach((o, i) => o.classList.toggle('is-highlighted', i === highlightedIndex));
      } else if (e.key === 'ArrowUp' && opts.length) {
        e.preventDefault();
        highlightedIndex = (highlightedIndex - 1 + opts.length) % opts.length;
        opts.forEach((o, i) => o.classList.toggle('is-highlighted', i === highlightedIndex));
      } else if (e.key === 'Enter' && opts[highlightedIndex]) {
        e.preventDefault();
        opts[highlightedIndex].click();
      }
    });

    document.addEventListener('click', e => {
      if (!e.target.closest('#tm-global-search')) closeSearch();
    });
    document.addEventListener('keydown', e => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        searchInput.focus();
        searchInput.select();
      }
    });
  }

  /* ── Shared Modal & Drawer Helpers ───────────────────────────────────── */
  function initModalsAndDrawers() {
    const confirmDialog = document.getElementById('tm-confirm-dialog');
    const confirmTitle = document.getElementById('tm-confirm-title');
    const confirmBody = document.getElementById('tm-confirm-body');
    const confirmOk = document.getElementById('tm-confirm-ok');
    const confirmCancel = document.getElementById('tm-confirm-cancel');
    let confirmResolver = null;

    function resolveConfirm(val) {
      if (confirmDialog?.open) confirmDialog.close();
      if (confirmResolver) {
        const fn = confirmResolver;
        confirmResolver = null;
        fn(val);
      }
    }

    confirmOk?.addEventListener('click', () => resolveConfirm(true));
    confirmCancel?.addEventListener('click', () => resolveConfirm(false));
    confirmDialog?.addEventListener('cancel', () => resolveConfirm(false));
    confirmDialog?.addEventListener('click', e => {
      if (e.target === confirmDialog) resolveConfirm(false);
    });

    document.querySelectorAll('[data-tm-drawer-open]').forEach(btn => {
      btn.addEventListener('click', () => openDrawer(btn.dataset.tmDrawerOpen));
    });
    document.querySelectorAll('[data-tm-drawer-close]').forEach(btn => {
      btn.addEventListener('click', closeDrawers);
    });
    document.getElementById('tm-drawer-backdrop')?.addEventListener('click', closeDrawers);
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') closeDrawers();
    });

    function openDrawer(id) {
      const drawer = document.getElementById(id);
      const backdrop = document.getElementById('tm-drawer-backdrop');
      if (!drawer || !backdrop) return;
      backdrop.classList.add('is-open');
      drawer.classList.add('is-open');
      drawer.setAttribute('aria-hidden', 'false');
    }

    function closeDrawers() {
      document.getElementById('tm-drawer-backdrop')?.classList.remove('is-open');
      document.querySelectorAll('.tm-drawer.is-open').forEach(d => {
        d.classList.remove('is-open');
        d.setAttribute('aria-hidden', 'true');
      });
    }

    window.TravelMateAdmin = window.TravelMateAdmin || {};
    window.TravelMateAdmin.confirm = ({ title = 'Xác nhận thao tác', message = '', okLabel = 'Xác nhận', danger = false } = {}) => {
      if (!confirmDialog) return Promise.resolve(window.confirm(message || title));
      confirmTitle.textContent = title;
      confirmBody.textContent = message;
      confirmOk.textContent = okLabel;
      confirmOk.className = danger ? 'tm-btn tm-btn--danger' : 'tm-btn tm-btn--primary';
      confirmDialog.showModal();
      return new Promise(resolve => { confirmResolver = resolve; });
    };
    window.TravelMateAdmin.openDrawer = openDrawer;
    window.TravelMateAdmin.closeDrawers = closeDrawers;
    window.TravelMateAdmin.toast = toast;
  }

  /* ── Dashboard Interactive Chart (Real MySQL Time-Series) ────────────── */
  function initDashboardCharts() {
    const dataNode = document.getElementById('tm-dashboard-chart-data');
    const host = document.getElementById('tm-revenue-chart');
    if (!dataNode || !host) return;

    let chartPeriods = {};
    try {
      chartPeriods = JSON.parse(dataNode.textContent || '{}');
    } catch {
      return;
    }

    const periodButtons = [...document.querySelectorAll('[data-tm-period]')];
    const modeButtons = [...document.querySelectorAll('[data-tm-metric]')];
    const sumGrossEl = document.getElementById('tm-chart-sum-gross');
    const sumPlatformEl = document.getElementById('tm-chart-sum-platform');
    const sumOrdersEl = document.getElementById('tm-chart-sum-orders');
    const periodLabelEl = document.getElementById('tm-chart-period-label');

    let currentPeriod = '14d';
    let currentMetric = 'revenue'; // 'revenue' | 'orders'

    const fmtVnd = val => new Intl.NumberFormat('vi-VN').format(Math.round(Number(val || 0))) + 'đ';
    const fmtCompactVnd = val => {
      const n = Number(val || 0);
      if (n >= 1_000_000_000) return (n / 1_000_000_000).toFixed(1).replace('.0', '') + ' tỷ';
      if (n >= 1_000_000) return (n / 1_000_000).toFixed(1).replace('.0', '') + ' tr';
      if (n >= 1_000) return Math.round(n / 1_000) + 'k';
      return String(Math.round(n));
    };

    function renderChart() {
      const series = chartPeriods[currentPeriod];
      if (!series) return;

      if (sumGrossEl) sumGrossEl.textContent = fmtVnd(series.sumGross);
      if (sumPlatformEl) sumPlatformEl.textContent = fmtVnd(series.sumPlatform);
      if (sumOrdersEl) sumOrdersEl.textContent = `${series.sumOrders || 0} đơn`;
      if (periodLabelEl) periodLabelEl.textContent = series.label || '';

      host.innerHTML = '';

      if (!series.hasData || !series.labels || !series.labels.length) {
        host.innerHTML = `
          <div class="tm-empty-state" style="padding: 36px 16px;">
            <div class="tm-empty-icon">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/></svg>
            </div>
            <h4>Chưa phát sinh giao dịch trong kỳ này</h4>
            <p>Biểu đồ sẽ tự động hiển thị ngay khi có đơn đặt phòng hoặc Tour &amp; Combo được ghi nhận.</p>
          </div>`;
        return;
      }

      const labels = series.labels;
      const count = labels.length;
      const W = 760;
      const H = 240;
      const padL = 56;
      const padR = 16;
      const padT = 14;
      const padB = 30;
      const plotW = W - padL - padR;
      const plotH = H - padT - padB;

      const primaryVals = currentMetric === 'revenue'
        ? (series.grossRevenue || []).map(Number)
        : (series.totalOrders || []).map(Number);
      const secondaryVals = currentMetric === 'revenue'
        ? (series.platformRevenue || []).map(Number)
        : (series.tripOrders || []).map(Number);

      const maxRaw = Math.max(1, ...primaryVals, ...secondaryVals);
      const maxVal = currentMetric === 'revenue' ? maxRaw * 1.15 : Math.max(4, Math.ceil(maxRaw * 1.25));

      const svgNS = 'http://www.w3.org/2000/svg';
      const svg = document.createElementNS(svgNS, 'svg');
      svg.setAttribute('viewBox', `0 0 ${W} ${H}`);
      svg.setAttribute('class', 'tm-chart-svg');

      // Gradient fill
      const defs = document.createElementNS(svgNS, 'defs');
      const grad = document.createElementNS(svgNS, 'linearGradient');
      grad.setAttribute('id', 'tmChartAreaGrad');
      grad.setAttribute('x1', '0');
      grad.setAttribute('y1', '0');
      grad.setAttribute('x2', '0');
      grad.setAttribute('y2', '1');
      const s1 = document.createElementNS(svgNS, 'stop');
      s1.setAttribute('offset', '0%');
      s1.setAttribute('stop-color', 'var(--tm-primary)');
      s1.setAttribute('stop-opacity', '0.22');
      const s2 = document.createElementNS(svgNS, 'stop');
      s2.setAttribute('offset', '100%');
      s2.setAttribute('stop-color', 'var(--tm-primary)');
      s2.setAttribute('stop-opacity', '0.01');
      grad.append(s1, s2);
      defs.append(grad);
      svg.append(defs);

      // Horizontal gridlines + Y-axis labels
      const ticks = 4;
      for (let t = 0; t <= ticks; t++) {
        const ratio = t / ticks;
        const y = padT + plotH - ratio * plotH;
        const line = document.createElementNS(svgNS, 'line');
        line.setAttribute('x1', padL);
        line.setAttribute('x2', W - padR);
        line.setAttribute('y1', y.toFixed(1));
        line.setAttribute('y2', y.toFixed(1));
        line.setAttribute('stroke', 'var(--tm-line)');
        line.setAttribute('stroke-dasharray', t === 0 ? 'none' : '4 4');
        svg.append(line);

        const yLabel = document.createElementNS(svgNS, 'text');
        yLabel.setAttribute('x', padL - 8);
        yLabel.setAttribute('y', (y + 4).toFixed(1));
        yLabel.setAttribute('text-anchor', 'end');
        yLabel.setAttribute('font-size', '11');
        yLabel.setAttribute('fill', 'var(--tm-muted)');
        const valAtTick = maxVal * ratio;
        yLabel.textContent = currentMetric === 'revenue' ? fmtCompactVnd(valAtTick) : String(Math.round(valAtTick));
        svg.append(yLabel);
      }

      const xFor = i => padL + (count === 1 ? plotW / 2 : (i / (count - 1)) * plotW);
      const yFor = v => padT + plotH - (Math.max(0, v) / maxVal) * plotH;

      // X-axis labels
      const step = count > 18 ? 4 : (count > 10 ? 2 : 1);
      labels.forEach((lbl, i) => {
        if (i % step !== 0 && i !== count - 1) return;
        const txt = document.createElementNS(svgNS, 'text');
        txt.setAttribute('x', xFor(i).toFixed(1));
        txt.setAttribute('y', H - 8);
        txt.setAttribute('text-anchor', i === 0 ? 'start' : (i === count - 1 ? 'end' : 'middle'));
        txt.setAttribute('font-size', '11');
        txt.setAttribute('fill', 'var(--tm-muted)');
        txt.textContent = lbl;
        svg.append(txt);
      });

      if (currentMetric === 'revenue') {
        const pts1 = primaryVals.map((v, i) => `${xFor(i).toFixed(1)},${yFor(v).toFixed(1)}`);
        const pts2 = secondaryVals.map((v, i) => `${xFor(i).toFixed(1)},${yFor(v).toFixed(1)}`);

        const area = document.createElementNS(svgNS, 'path');
        area.setAttribute('class', 'tm-chart-area');
        area.setAttribute('fill', 'url(#tmChartAreaGrad)');
        area.setAttribute('d', `M${xFor(0).toFixed(1)},${(padT + plotH).toFixed(1)} L${pts1.join(' L')} L${xFor(count - 1).toFixed(1)},${(padT + plotH).toFixed(1)} Z`);
        svg.append(area);

        const line2 = document.createElementNS(svgNS, 'path');
        line2.setAttribute('class', 'tm-chart-line');
        line2.setAttribute('stroke', 'var(--tm-ocean)');
        line2.setAttribute('stroke-dasharray', '5 4');
        line2.setAttribute('d', `M${pts2.join(' L')}`);
        svg.append(line2);

        const line1 = document.createElementNS(svgNS, 'path');
        line1.setAttribute('class', 'tm-chart-line');
        line1.setAttribute('stroke', 'var(--tm-primary)');
        line1.setAttribute('d', `M${pts1.join(' L')}`);
        svg.append(line1);
      } else {
        const barSlot = plotW / count;
        const barW = Math.max(8, Math.min(28, barSlot * 0.56));
        primaryVals.forEach((v, i) => {
          const cx = xFor(i);
          const yTop = yFor(v);
          const h = Math.max(2, padT + plotH - yTop);
          const rect = document.createElementNS(svgNS, 'rect');
          rect.setAttribute('class', 'tm-chart-bar');
          rect.setAttribute('x', (cx - barW / 2).toFixed(1));
          rect.setAttribute('y', yTop.toFixed(1));
          rect.setAttribute('width', barW.toFixed(1));
          rect.setAttribute('height', h.toFixed(1));
          rect.setAttribute('rx', '4');
          rect.setAttribute('fill', 'var(--tm-primary)');
          svg.append(rect);

          const tripV = secondaryVals[i] || 0;
          if (tripV > 0) {
            const tripH = Math.max(2, padT + plotH - yFor(tripV));
            const tripRect = document.createElementNS(svgNS, 'rect');
            tripRect.setAttribute('class', 'tm-chart-bar');
            tripRect.setAttribute('x', (cx - barW / 2).toFixed(1));
            tripRect.setAttribute('y', (padT + plotH - tripH).toFixed(1));
            tripRect.setAttribute('width', barW.toFixed(1));
            tripRect.setAttribute('height', tripH.toFixed(1));
            tripRect.setAttribute('rx', '4');
            tripRect.setAttribute('fill', 'var(--tm-ocean)');
            svg.append(tripRect);
          }
        });
      }

      // Hover guide + interactive overlay
      const guide = document.createElementNS(svgNS, 'line');
      guide.setAttribute('y1', padT);
      guide.setAttribute('y2', padT + plotH);
      guide.setAttribute('stroke', 'var(--tm-primary)');
      guide.setAttribute('stroke-width', '1');
      guide.setAttribute('stroke-dasharray', '3 3');
      guide.style.opacity = '0';
      svg.append(guide);

      const dot = document.createElementNS(svgNS, 'circle');
      dot.setAttribute('r', '5');
      dot.setAttribute('fill', 'var(--tm-surface)');
      dot.setAttribute('stroke', 'var(--tm-primary)');
      dot.setAttribute('stroke-width', '2.5');
      dot.style.opacity = '0';
      svg.append(dot);

      const tooltip = document.createElement('div');
      tooltip.className = 'tm-chart-tooltip';
      host.append(svg, tooltip);

      svg.addEventListener('pointermove', e => {
        const rect = svg.getBoundingClientRect();
        const relX = ((e.clientX - rect.left) / rect.width) * W;
        const clamped = Math.max(padL, Math.min(W - padR, relX));
        const idx = count === 1 ? 0 : Math.round(((clamped - padL) / plotW) * (count - 1));
        const cx = xFor(idx);
        const cy = yFor(primaryVals[idx]);

        guide.setAttribute('x1', cx.toFixed(1));
        guide.setAttribute('x2', cx.toFixed(1));
        guide.style.opacity = '1';
        dot.setAttribute('cx', cx.toFixed(1));
        dot.setAttribute('cy', cy.toFixed(1));
        dot.style.opacity = '1';

        const gross = series.grossRevenue?.[idx] ?? 0;
        const plat = series.platformRevenue?.[idx] ?? 0;
        const stOrders = series.standaloneOrders?.[idx] ?? 0;
        const trOrders = series.tripOrders?.[idx] ?? 0;

        tooltip.innerHTML = currentMetric === 'revenue'
          ? `<strong>${labels[idx]}</strong>
             <div class="tm-chart-tooltip-row"><span>Thu trực tuyến</span><span>${fmtVnd(gross)}</span></div>
             <div class="tm-chart-tooltip-row"><span>Doanh thu nền tảng</span><span>${fmtVnd(plat)}</span></div>`
          : `<strong>${labels[idx]}</strong>
             <div class="tm-chart-tooltip-row"><span>Phòng lẻ</span><span>${stOrders} đơn</span></div>
             <div class="tm-chart-tooltip-row"><span>Tour &amp; Combo</span><span>${trOrders} đơn</span></div>`;

        tooltip.style.left = `${(cx / W) * 100}%`;
        tooltip.style.top = `${Math.max(24, (cy / H) * 100)}%`;
        tooltip.classList.add('is-visible');
      });

      svg.addEventListener('pointerleave', () => {
        guide.style.opacity = '0';
        dot.style.opacity = '0';
        tooltip.classList.remove('is-visible');
      });

      if (window.TravelMateMotion) {
        window.TravelMateMotion.animateChartSvg(svg);
      }
    }

    periodButtons.forEach(btn => {
      btn.addEventListener('click', () => {
        currentPeriod = btn.dataset.tmPeriod;
        periodButtons.forEach(b => b.classList.toggle('is-active', b === btn));
        renderChart();
      });
    });

    modeButtons.forEach(btn => {
      btn.addEventListener('click', () => {
        currentMetric = btn.dataset.tmMetric;
        modeButtons.forEach(b => b.classList.toggle('is-active', b === btn));
        renderChart();
      });
    });

    renderChart();
  }

  /* ── Flash Alert Auto-Toast Bridge & Legacy Page Interactive Helpers ── */
  function initFlashToasts() {
    document.querySelectorAll('[data-tm-flash]').forEach(el => {
      const type = el.dataset.tmFlash === 'error' ? 'error' : 'success';
      const msg = (el.textContent || '').trim();
      if (msg) toast(msg, type);
    });
  }

  function initLegacyBridges() {
    // [data-modal] & .modal-overlay legacy dialog triggers
    function closeLegacyModal(overlay) {
      if (!overlay) return;
      overlay.classList.remove('open', 'active');
      document.body.style.overflow = '';
    }

    document.querySelectorAll('[data-modal]').forEach(trigger => {
      trigger.addEventListener('click', () => {
        const modal = document.getElementById(trigger.dataset.modal);
        if (modal) {
          modal.classList.add('open', 'active');
          document.body.style.overflow = 'hidden';
        }
      });
    });

    document.querySelectorAll('.modal-overlay').forEach(overlay => {
      overlay.addEventListener('click', e => {
        if (e.target === overlay) closeLegacyModal(overlay);
      });
    });

    document.querySelectorAll('.modal__close, .modal-close-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        closeLegacyModal(btn.closest('.modal-overlay'));
      });
    });

    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') {
        document.querySelectorAll('.modal-overlay.open, .modal-overlay.active').forEach(closeLegacyModal);
      }
    });

    window.addEventListener('pagehide', () => { document.body.style.overflow = ''; });

    // Generic table search (#table-search)
    const tableSearch = document.getElementById('table-search');
    if (tableSearch) {
      tableSearch.addEventListener('input', () => {
        const query = tableSearch.value.toLowerCase().trim();
        const rows = document.querySelectorAll('.data-table tbody tr');
        rows.forEach(row => {
          row.style.display = row.textContent.toLowerCase().includes(query) ? '' : 'none';
        });
        const visible = [...rows].filter(r => r.style.display !== 'none').length;
        const countEl = document.querySelector('.table-result-count');
        if (countEl) countEl.textContent = `${visible} kết quả`;
      });
    }

    // Generic filter-tab[data-filter]
    document.querySelectorAll('.filter-tab[data-filter]').forEach(tab => {
      tab.addEventListener('click', () => {
        document.querySelectorAll('.filter-tab[data-filter]').forEach(t => t.classList.remove('active'));
        tab.classList.add('active');
        const filter = tab.dataset.filter;
        document.querySelectorAll('.data-table tbody tr[data-status]').forEach(row => {
          row.style.display = (filter === 'all' || row.dataset.status === filter) ? '' : 'none';
        });
      });
    });

    // Row actions dropdowns
    document.querySelectorAll('.row-actions-btn').forEach(btn => {
      const dropdown = btn.nextElementSibling;
      if (!dropdown) return;
      btn.addEventListener('click', e => {
        e.stopPropagation();
        document.querySelectorAll('.row-actions-dropdown.open').forEach(d => {
          if (d !== dropdown) d.classList.remove('open');
        });
        dropdown.classList.toggle('open');
      });
    });
    document.addEventListener('click', () => {
      document.querySelectorAll('.row-actions-dropdown.open').forEach(d => d.classList.remove('open'));
    });
  }

  document.addEventListener('DOMContentLoaded', () => {
    initSidebar();
    initSubmenuPill();
    initHeaderPopovers();
    initModalsAndDrawers();
    initDashboardCharts();
    initFlashToasts();
    initLegacyBridges();
  });

  window.showToast = (message, type = 'success') => toast(message, type);
})();
