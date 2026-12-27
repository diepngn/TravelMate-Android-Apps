/**
 * TravelMate Customer Web — 3-Step Tour & Combo Booking Wizard
 * Calls authoritative Spring Boot APIs:
 *   GET  /api/v1/tours/{tourId}/linked-accommodations?departureId=
 *   GET  /api/v1/trip-orders/vouchers?amount=&orderType=
 *   POST /api/v1/trip-orders/quote
 *   POST /api/v1/trip-orders
 */
(function () {
    const cfg = window.TOUR_BOOKING_CONFIG || {};
    if (!cfg.tourId) return;

    const state = {
        tourId: Number(cfg.tourId),
        tourType: cfg.tourType || 'DAY_TOUR',
        departureId: cfg.selectedDepartureId ? Number(cfg.selectedDepartureId) : null,
        departureMeta: null,
        adults: Math.max(1, Number(cfg.adults || 2)),
        children: Math.max(0, Number(cfg.children || 0)),
        childrenAges: Array.isArray(cfg.childrenAges) ? cfg.childrenAges.map(Number) : [],
        linkedExistingBookingId: cfg.linkedBookingId ? Number(cfg.linkedBookingId) : null,
        stayOptions: cfg.initialStayOptions || null,
        selectedStays: {}, // segmentId -> { segmentId, accommodationId, roomId, roomQuantity, extraBedCount }
        vouchers: [],
        voucherCode: '',
        paymentOption: 'FULL_PAYMENT',
        quote: null,
        step: 1,
        idempotencyKey: generateUuid(),
        submitting: false
    };

    function generateUuid() {
        if (window.crypto && typeof window.crypto.randomUUID === 'function') {
            return window.crypto.randomUUID();
        }
        return 'web-' + Date.now() + '-' + Math.random().toString(16).slice(2, 10);
    }

    function tTb(key, fallback, vars) {
        return (typeof window.tmT === 'function') ? window.tmT(key, fallback, vars) : fallback;
    }

    function fmtVnd(val) {
        if (typeof window.tmFmtMoney === 'function') {
            return window.tmFmtMoney(val);
        }
        return Math.round(Number(val || 0)).toLocaleString('vi-VN') + ' đ';
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function syncSelectedDepartureMeta() {
        const cards = document.querySelectorAll('.tb-dep-card');
        cards.forEach(c => {
            const id = Number(c.dataset.depId);
            c.classList.toggle('is-selected', id === state.departureId);
            if (id === state.departureId) {
                state.departureMeta = {
                    id,
                    code: c.dataset.depCode || '',
                    date: c.dataset.depDate || '',
                    remaining: Number(c.dataset.remaining || 0),
                    adultPrice: Number(c.dataset.adultPrice || 0),
                    childPrice: Number(c.dataset.childPrice || 0)
                };
            }
        });
    }

    function hasRequiredStays() {
        const segs = (state.stayOptions && state.stayOptions.segments) || [];
        return segs.some(s => s.segment && s.segment.requiredStay);
    }

    function buildStaySelectionsArray() {
        const out = [];
        const segs = (state.stayOptions && state.stayOptions.segments) || [];
        segs.forEach(segWrap => {
            const seg = segWrap.segment;
            if (!seg) return;
            const chosen = state.selectedStays[String(seg.id)];
            if (chosen && chosen.accommodationId && chosen.roomId) {
                out.push({
                    segmentId: Number(seg.id),
                    accommodationId: Number(chosen.accommodationId),
                    roomId: Number(chosen.roomId),
                    roomQuantity: Math.max(1, Number(chosen.roomQuantity || 1)),
                    extraBedCount: Math.max(0, Number(chosen.extraBedCount || 0))
                });
            }
        });
        return out;
    }

    function showError(msg) {
        const box = document.getElementById('tbErrorBanner');
        if (!box) return;
        if (!msg) {
            box.style.display = 'none';
            box.textContent = '';
            return;
        }
        box.textContent = msg;
        box.style.display = 'block';
        box.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }

    function setStep(nextStep) {
        const totalSegments = (state.stayOptions && state.stayOptions.segments) ? state.stayOptions.segments.length : 0;
        if (nextStep === 2 && totalSegments === 0 && !state.linkedExistingBookingId) {
            nextStep = state.step === 3 ? 1 : 3;
        }
        state.step = nextStep;
        document.querySelectorAll('.tb-step-section').forEach(el => {
            el.style.display = Number(el.dataset.step) === state.step ? '' : 'none';
        });
        document.querySelectorAll('.tour-step-pill').forEach(pill => {
            const s = Number(pill.dataset.step);
            pill.classList.remove('is-active', 'is-done');
            if (s === state.step) pill.classList.add('is-active');
            else if (s < state.step) pill.classList.add('is-done');
        });
        if (state.step === 3) {
            renderPassengerInputs();
            refreshVouchers();
        }
        refreshQuote();
    }

    window.goToStep = function (stepNum) {
        showError('');
        if (stepNum > 1 && !validateStep1()) return;
        if (stepNum > 2 && !validateStep2()) return;
        setStep(stepNum);
    };

    function validateStep1() {
        syncSelectedDepartureMeta();
        if (!state.departureId) {
            showError(tTb('tbSelectDep', 'Vui lòng chọn ngày khởi hành.'));
            return false;
        }
        const total = state.adults + state.children;
        if (state.departureMeta && total > state.departureMeta.remaining) {
            showError(tTb('tbDepSlotsLeft', 'Lịch khởi hành ' + state.departureMeta.code + ' chỉ còn ' + state.departureMeta.remaining + ' suất.', {
                code: state.departureMeta.code,
                slots: state.departureMeta.remaining
            }));
            return false;
        }
        return true;
    }

    function validateStep2() {
        const segs = (state.stayOptions && state.stayOptions.segments) || [];
        for (let i = 0; i < segs.length; i++) {
            const segWrap = segs[i];
            const seg = segWrap.segment;
            if (!seg) continue;
            const chosen = state.selectedStays[String(seg.id)];
            if (seg.requiredStay && (!chosen || !chosen.roomId)) {
                showError(tTb('tbPickSegStay', 'Vui lòng chọn khách sạn và phòng cho chặng: ' + seg.title, { seg: seg.title }));
                return false;
            }
            if (chosen && chosen.roomId) {
                const capOk = checkChosenCapacity(segWrap, chosen);
                if (!capOk.ok) {
                    showError(capOk.message);
                    return false;
                }
            }
        }
        return true;
    }

    function checkChosenCapacity(segWrap, chosen) {
        const totalGuests = state.adults + state.children;
        const acc = (segWrap.accommodations || []).find(a => Number(a.accommodationId) === Number(chosen.accommodationId));
        if (!acc) return { ok: false, message: tTb('tbStayUnavailable', 'Cơ sở lưu trú đã chọn không còn khả dụng.') };
        const room = (acc.availableRooms || []).find(r => Number(r.roomId) === Number(chosen.roomId));
        if (!room || !room.availableForBooking) {
            return { ok: false, message: tTb('tbRoomPaused', 'Loại phòng đã chọn tại ' + acc.accommodationName + ' hiện ngừng bán.', { hotel: acc.accommodationName }) };
        }
        const avail = Number(room.availableQuantity || 0);
        if (avail < chosen.roomQuantity) {
            return { ok: false, message: tTb('tbRoomLimited', 'Phòng "' + room.roomName + '" chỉ còn ' + avail + ' phòng trống trong ngày này.', { room: room.roomName, avail: avail }) };
        }
        const maxOcc = Number((room.childPolicy && room.childPolicy.maxOccupancy) || room.capacity || 2);
        if (chosen.roomQuantity * maxOcc < totalGuests) {
            return {
                ok: false,
                message: tTb('tbNeedMoreRooms', 'Cần thêm phòng "' + room.roomName + '" (tối đa ' + maxOcc + ' khách/phòng) để đủ sức chứa ' + totalGuests + ' khách.', {
                    room: room.roomName,
                    cap: maxOcc,
                    total: totalGuests
                })
            };
        }
        return { ok: true };
    }

    window.selectBookingDeparture = function (el) {
        if (el.dataset.bookable !== 'true') return;
        state.departureId = Number(el.dataset.depId);
        state.idempotencyKey = generateUuid();
        syncSelectedDepartureMeta();
        loadStayOptions(true);
    };

    function syncChildAgesUI() {
        const box = document.getElementById('tbChildAgesBox');
        if (box) box.style.display = 'none';
        state.childrenAges = [];
    }

    window.adjustBookingGuests = function (type, delta) {
        if (type === 'adults') {
            state.adults = Math.max(1, Math.min(30, state.adults + delta));
            const el = document.getElementById('tbAdultsVal');
            if (el) el.textContent = String(state.adults);
        } else {
            state.children = Math.max(0, Math.min(20, state.children + delta));
            const el = document.getElementById('tbChildrenVal');
            if (el) el.textContent = String(state.children);
        }
        syncChildAgesUI();
        state.idempotencyKey = generateUuid();
        if (state.step === 2) renderStaySegments();
        if (state.step === 3) renderPassengerInputs();
        refreshQuote();
    };

    async function loadStayOptions(resetSelection) {
        if (!state.departureId) return;
        const container = document.getElementById('tbStaySegmentsContainer');
        if (container) {
            container.innerHTML = '<div style="padding:18px; color:#64748B;">' + escapeHtml(tTb('tbCheckingInventory', 'Đang kiểm tra tồn kho phòng theo ngày khởi hành...')) + '</div>';
        }
        try {
            const resp = await fetch('/api/v1/tours/' + state.tourId + '/linked-accommodations?departureId=' + state.departureId, {
                headers: { 'Accept': 'application/json' }
            });
            const json = await resp.json();
            if (resp.ok && json && json.data) {
                state.stayOptions = json.data;
                if (resetSelection) state.selectedStays = {};
                autoSelectDefaultStays();
                renderStaySegments();
                refreshQuote();
            }
        } catch (err) {
            if (container) {
                container.innerHTML = '<div style="color:#DC2626; font-weight:600;">' + escapeHtml(tTb('tbLoadError', 'Không thể tải danh sách phòng liên kết. Vui lòng thử lại.')) + '</div>';
            }
        }
    }

    function autoSelectDefaultStays() {
        const segs = (state.stayOptions && state.stayOptions.segments) || [];
        const totalGuests = state.adults + state.children;
        segs.forEach(segWrap => {
            const seg = segWrap.segment;
            if (!seg) return;
            const key = String(seg.id);
            if (state.selectedStays[key]) return;
            const accs = segWrap.accommodations || [];
            for (const acc of accs) {
                const rooms = acc.availableRooms || [];
                const pick = rooms.find(r => r.availableForBooking && r.availableQuantity > 0 && r.defaultForTour)
                    || rooms.find(r => r.availableForBooking && r.availableQuantity > 0);
                if (pick) {
                    const cap = Math.max(1, Number((pick.childPolicy && pick.childPolicy.maxOccupancy) || pick.capacity || 2));
                    const needQty = Math.min(Number(pick.availableQuantity || 1), Math.max(1, Math.ceil(totalGuests / cap)));
                    state.selectedStays[key] = {
                        segmentId: Number(seg.id),
                        accommodationId: Number(acc.accommodationId),
                        roomId: Number(pick.roomId),
                        roomQuantity: needQty,
                        extraBedCount: 0
                    };
                    break;
                }
            }
        });
    }

    function renderStaySegments() {
        const container = document.getElementById('tbStaySegmentsContainer');
        if (!container) return;
        const segs = (state.stayOptions && state.stayOptions.segments) || [];
        if (!segs.length) {
            container.innerHTML = '<div class="tour-panel"><div style="color:#0F3D75; font-weight:700;">' + escapeHtml(tTb('tbDayTourNoStay', 'Tour trong ngày không yêu cầu đặt thêm chặng lưu trú riêng.')) + '</div></div>';
            return;
        }

        const totalGuests = state.adults + state.children;
        const lblSegPrefix = tTb('tbSegmentPrefix', 'Chặng');
        const lblCheckIn = tTb('tbCheckIn', 'Nhận phòng');
        const lblCheckOut = tTb('tbCheckOut', 'Trả phòng');
        let html = '';
        segs.forEach((segWrap, idx) => {
            const seg = segWrap.segment || {};
            const chosen = state.selectedStays[String(seg.id)] || {};
            const isIncluded = Boolean(seg.stayIncludedInTourPrice);
            const nightsLbl = Number(seg.nights) === 1 ? tTb('tbNight', 'đêm') : tTb('tbNights', 'đêm');
            html += `
                <div class="tour-panel" data-seg-id="${escapeHtml(seg.id)}">
                    <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:12px; flex-wrap:wrap; margin-bottom:14px;">
                        <div>
                            <div style="font-size:0.78rem; color:#086BB8; font-weight:700; text-transform:uppercase;">${escapeHtml(lblSegPrefix)} ${idx + 1}</div>
                            <h3 style="margin:2px 0 4px; font-size:1.05rem;">${escapeHtml(seg.title)} (${escapeHtml(seg.destinationCity)})</h3>
                            <div style="font-size:0.84rem; color:#64748B;">
                                ${escapeHtml(lblCheckIn)}: <strong>${escapeHtml(seg.resolvedCheckIn || '—')}</strong> — ${escapeHtml(lblCheckOut)}: <strong>${escapeHtml(seg.resolvedCheckOut || '—')}</strong> (${escapeHtml(seg.nights)} ${escapeHtml(nightsLbl)})
                            </div>
                        </div>
                        <span class="tm-badge ${isIncluded ? 'tm-badge--success' : 'tm-badge--primary'}">
                            ${escapeHtml(isIncluded ? tTb('tbIncludedInTour', 'Đã gồm trong giá Tour (0 đ phụ thu)') : tTb('tbNightlyCombo', 'Tính theo đêm & ưu đãi Combo'))}
                        </span>
                    </div>`;

            const accs = segWrap.accommodations || [];
            if (!accs.length) {
                html += `<div style="padding:12px; background:#FEF2F2; border-radius:10px; color:#DC2626; font-size:0.88rem;">${escapeHtml(tTb('tbNoLinkedHotels', 'Chặng này chưa có khách sạn đối tác liên kết khả dụng.'))}</div>`;
            } else {
                accs.forEach(acc => {
                    const isAccSelected = Number(chosen.accommodationId) === Number(acc.accommodationId);
                    const discountPct = Number(acc.comboDiscountPercent || 0);
                    html += `
                        <div class="stay-hotel-card ${isAccSelected ? 'is-selected' : ''}">
                            <div style="display:flex; gap:12px; align-items:center; flex-wrap:wrap;">
                                <img src="${escapeHtml(acc.thumbnailUrl || '/media/accommodations/demo/resort.jpg')}" alt="${escapeHtml(acc.accommodationName)}"
                                     style="width:72px; height:56px; border-radius:10px; object-fit:cover; flex-shrink:0;"
                                     onerror="this.onerror=null;this.src='/media/accommodations/demo/resort.jpg'" />
                                <div style="flex:1; min-width:180px;">
                                    <div style="display:flex; gap:8px; align-items:center; flex-wrap:wrap;">
                                        <strong style="font-size:0.96rem;">${escapeHtml(acc.accommodationName)}</strong>
                                        ${acc.packageRoleLabel ? `<span class="tm-badge tm-badge--muted">${escapeHtml(acc.packageRoleLabel)}</span>` : ''}
                                        ${(!isIncluded && discountPct > 0) ? `<span class="tm-badge tm-badge--success">Combo -${discountPct}%</span>` : ''}
                                    </div>
                                    <div style="font-size:0.82rem; color:#64748B; margin-top:3px;">${escapeHtml(acc.address || acc.city || '')}</div>
                                </div>
                            </div>
                            <div style="margin-top:10px;">`;

                    (acc.availableRooms || []).forEach(room => {
                        const avail = Number(room.availableQuantity || 0);
                        const enabled = Boolean(room.availableForBooking) && avail > 0;
                        const isRoomSelected = isAccSelected && Number(chosen.roomId) === Number(room.roomId);
                        const qty = isRoomSelected ? Math.max(1, Math.min(avail, Number(chosen.roomQuantity || 1))) : 1;
                        const cap = Math.max(1, Number((room.childPolicy && room.childPolicy.maxOccupancy) || room.capacity || 2));
                        const roomPolicyText = room.childPolicy && room.childPolicy.policySummary ? room.childPolicy.policySummary : '';
                        const extraBedAvail = Boolean(room.childPolicy && room.childPolicy.extraBedAvailable);
                        const extraBedFeeVal = Number((room.childPolicy && room.childPolicy.extraBedFee) || 0);
                        const ebQty = isRoomSelected ? Math.max(0, Number(chosen.extraBedCount || 0)) : 0;
                        const priceText = isIncluded
                            ? `0 <span style="font-size:0.75rem; color:#168447;">${escapeHtml(tTb('tbIncludedShort', '(Gồm trong Tour)'))}</span>`
                            : `${fmtVnd(room.effectiveNightlyPrice || room.pricePerNight)} / ${escapeHtml(tTb('tbNight', 'đêm'))}`;

                        html += `
                            <div class="stay-room-row ${isRoomSelected ? 'is-selected' : ''} ${!enabled ? 'is-disabled' : ''}"
                                 ${enabled ? `onclick="window.pickSegmentRoom(${seg.id}, ${acc.accommodationId}, ${room.roomId}, ${qty}, ${avail}, ${cap})"` : ''}>
                                <div style="flex:1; min-width:180px;">
                                    <div style="font-weight:700; font-size:0.88rem; color:#142438;">
                                        <input type="radio" name="seg_room_${seg.id}" ${isRoomSelected ? 'checked' : ''} ${!enabled ? 'disabled' : ''} style="margin-right:6px;" />
                                        ${escapeHtml(room.roomName)}
                                    </div>
                                    <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">
                                        ${escapeHtml(tTb('tbMaxGuestsPerRoom', 'Tối đa ' + cap + ' khách/phòng', { cap: cap }))} · ${enabled ? `<span style="color:#168447; font-weight:700;">${escapeHtml(tTb('tbRoomsLeft', 'Còn ' + avail + ' phòng trống', { avail: avail }))}</span>` : `<span style="color:#DC2626; font-weight:700;">${escapeHtml(tTb('tbSoldOut', 'Hết phòng'))}</span>`}
                                    </div>
                                    ${roomPolicyText ? `<div style="font-size:0.75rem;color:#0F3D75;background:#EAF4FF;padding:4px 8px;border-radius:6px;margin-top:5px;">${escapeHtml(roomPolicyText)}</div>` : ''}
                                    ${(isRoomSelected && extraBedAvail) ? `
                                        <div style="margin-top:6px;display:flex;align-items:center;gap:8px;font-size:0.78rem;color:#142438;" onclick="event.stopPropagation()">
                                            <span>${escapeHtml(tTb('tbExtraBed', 'Giường phụ (' + fmtVnd(extraBedFeeVal) + '/đêm):', { fee: fmtVnd(extraBedFeeVal) }))}</span>
                                            <button type="button" class="tm-btn tm-btn--outline tm-btn--sm" onclick="window.changeExtraBedQty(${seg.id}, -1, ${qty * 2})">-</button>
                                            <strong>${ebQty}</strong>
                                            <button type="button" class="tm-btn tm-btn--outline tm-btn--sm" onclick="window.changeExtraBedQty(${seg.id}, 1, ${qty * 2})">+</button>
                                        </div>
                                    ` : ''}
                                </div>
                                <div style="text-align:right; display:flex; align-items:center; gap:10px;" onclick="event.stopPropagation()">
                                    ${isRoomSelected ? `
                                        <div style="display:inline-flex; align-items:center; gap:6px;">
                                            <button type="button" class="tm-btn tm-btn--outline tm-btn--sm" onclick="window.changeRoomQty(${seg.id}, -1, ${avail})">-</button>
                                            <strong style="min-width:22px; text-align:center;">${qty}</strong>
                                            <button type="button" class="tm-btn tm-btn--outline tm-btn--sm" onclick="window.changeRoomQty(${seg.id}, 1, ${avail})">+</button>
                                        </div>
                                    ` : ''}
                                    <div style="font-weight:800; color:#C76508;" class="tm-vnd">${priceText}</div>
                                </div>
                            </div>`;
                    });

                    html += `</div></div>`;
                });
            }

            if (chosen.roomId) {
                const capRes = checkChosenCapacity(segWrap, chosen);
                if (!capRes.ok) {
                    html += `<div style="margin-top:8px; padding:10px 12px; background:#FEF9C3; border-radius:10px; color:#A16207; font-size:0.84rem; font-weight:700;">${escapeHtml(capRes.message)}${escapeHtml(tTb('tbTotalGroupSuffix', ' (Tổng đoàn: ' + totalGuests + ' khách)', { total: totalGuests }))}</div>`;
                }
            }

            html += `</div>`;
        });
        container.innerHTML = html;
    }

    window.pickSegmentRoom = function (segmentId, accommodationId, roomId, currentQty, maxAvail, roomCap) {
        const minNeed = Math.max(1, Math.ceil((state.adults + state.children) / Math.max(1, roomCap)));
        const nextQty = Math.min(maxAvail, Math.max(currentQty, minNeed));
        state.selectedStays[String(segmentId)] = {
            segmentId: Number(segmentId),
            accommodationId: Number(accommodationId),
            roomId: Number(roomId),
            roomQuantity: nextQty,
            extraBedCount: 0
        };
        state.idempotencyKey = generateUuid();
        renderStaySegments();
        refreshQuote();
    };

    window.changeRoomQty = function (segmentId, delta, maxAvail) {
        const chosen = state.selectedStays[String(segmentId)];
        if (!chosen) return;
        chosen.roomQuantity = Math.max(1, Math.min(maxAvail, Number(chosen.roomQuantity || 1) + delta));
        state.idempotencyKey = generateUuid();
        renderStaySegments();
        refreshQuote();
    };

    window.changeExtraBedQty = function (segmentId, delta, maxBeds) {
        const chosen = state.selectedStays[String(segmentId)];
        if (!chosen) return;
        chosen.extraBedCount = Math.max(0, Math.min(maxBeds || 10, Number(chosen.extraBedCount || 0) + delta));
        state.idempotencyKey = generateUuid();
        renderStaySegments();
        refreshQuote();
    };

    function renderPassengerInputs() {
        const host = document.getElementById('tbPassengersContainer');
        if (!host) return;
        const contactName = (document.getElementById('tbCustomerName')?.value || '').trim();
        let html = '';
        for (let i = 0; i < state.adults; i++) {
            const preName = i === 0 ? contactName : '';
            html += `
                <div style="display:grid; grid-template-columns: 1.5fr 1fr; gap:10px; margin-bottom:8px;">
                    <input type="text" class="tb-pax-name" data-pax-type="ADULT" value="${escapeHtml(preName)}"
                           placeholder="${escapeHtml(tTb('tbAdultNamePh', 'Họ tên Người lớn ' + (i + 1), { n: i + 1 }))}" required
                           style="height:44px; border:1px solid #E2E8F0; border-radius:10px; padding:0 12px;" />
                    <input type="text" class="tb-pax-phone" placeholder="${escapeHtml(tTb('tbPaxPhonePh', 'SĐT / CCCD (tùy chọn)'))}"
                           style="height:44px; border:1px solid #E2E8F0; border-radius:10px; padding:0 12px;" />
                </div>`;
        }
        for (let j = 0; j < state.children; j++) {
            html += `
                <div style="display:grid; grid-template-columns: 1.5fr 1fr; gap:10px; margin-bottom:8px;">
                    <input type="text" class="tb-pax-name" data-pax-type="CHILD"
                           placeholder="${escapeHtml(tTb('tbChildNamePh', 'Họ tên Trẻ em ' + (j + 1) + ' (dưới 16 tuổi)', { n: j + 1 }))}" required
                           style="height:44px; border:1px solid #E2E8F0; border-radius:10px; padding:0 12px;" />
                    <input type="text" class="tb-pax-phone" placeholder="${escapeHtml(tTb('tbChildNotePh', 'Ghi chú trẻ em (nếu có)'))}"
                           style="height:44px; border:1px solid #E2E8F0; border-radius:10px; padding:0 12px;" />
                </div>`;
        }
        host.innerHTML = html;
    }

    async function refreshVouchers() {
        const selectEl = document.getElementById('tbVoucherSelect');
        if (!selectEl) return;
        const orderType = (buildStaySelectionsArray().length > 0) ? 'COMBO_TOUR_STAY' : 'TOUR_ONLY';
        const amount = state.quote ? Number(state.quote.totalBeforeDiscount || 0) : 0;
        try {
            const resp = await fetch('/api/v1/trip-orders/vouchers?amount=' + encodeURIComponent(amount) + '&orderType=' + encodeURIComponent(orderType));
            const json = await resp.json();
            if (resp.ok && json && Array.isArray(json.data)) {
                state.vouchers = json.data;
                let opts = '<option value="">' + escapeHtml(tTb('tbNoVoucherOpt', '-- Không áp dụng mã giảm giá --')) + '</option>';
                json.data.forEach(v => {
                    const label = v.eligible
                        ? `${v.code} — ${tTb('tbVoucherSave', 'Giảm')} ${fmtVnd(v.estimatedDiscount)} (${v.name})`
                        : `${v.code} — ${tTb('tbVoucherNotEligible', 'Chưa đủ điều kiện')} (${v.reason || ''})`;
                    opts += `<option value="${escapeHtml(v.code)}" ${!v.eligible ? 'disabled' : ''} ${state.voucherCode === v.code ? 'selected' : ''}>${escapeHtml(label)}</option>`;
                });
                selectEl.innerHTML = opts;
            }
        } catch (ignored) {}
    }

    window.onVoucherSelectChange = function (code) {
        state.voucherCode = code || '';
        state.idempotencyKey = generateUuid();
        refreshQuote();
    };

    window.onPaymentOptionChange = function (opt) {
        state.paymentOption = opt || 'FULL_PAYMENT';
        state.idempotencyKey = generateUuid();
        refreshQuote();
    };

    async function refreshQuote() {
        if (!state.departureId) return;
        const body = {
            tourId: state.tourId,
            departureId: state.departureId,
            adults: state.adults,
            children: state.children,
            childrenAges: [],
            paymentOption: state.paymentOption,
            linkedExistingBookingId: state.linkedExistingBookingId,
            staySelections: buildStaySelectionsArray(),
            voucherCode: state.voucherCode || null
        };

        try {
            const resp = await fetch('/api/v1/trip-orders/quote', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
                body: JSON.stringify(body)
            });
            const json = await resp.json();
            if (resp.ok && json && json.data) {
                state.quote = json.data;
                renderSummary(json.data, null);
            } else {
                const msg = (json && json.message) || tTb('tbQuoteEmpty', 'Chưa thể báo giá đơn hàng với lựa chọn hiện tại.');
                renderSummary(null, msg);
            }
        } catch (err) {
            renderSummary(null, tTb('tbQuoteNetError', 'Lỗi kết nối máy chủ khi tính báo giá.'));
        }
    }

    function renderSummary(quote, errMsg) {
        const elTourSub = document.getElementById('sumTourSubtotal');
        const elStaySub = document.getElementById('sumStaySubtotal');
        const elDiscount = document.getElementById('sumDiscount');
        const elTotal = document.getElementById('sumTotalAmount');
        const elPaidToday = document.getElementById('sumPaidToday');
        const elRemain = document.getElementById('sumRemainAmount');
        const elRemainRow = document.getElementById('sumRemainRow');
        const elStatus = document.getElementById('sumQuoteStatus');
        const btnSubmit = document.getElementById('btnConfirmCreateTripOrder');

        if (!quote) {
            if (elStatus) {
                elStatus.textContent = errMsg || tTb('tbCompletePrevSteps', 'Vui lòng hoàn tất lựa chọn ở các bước trước.');
                elStatus.style.display = errMsg ? 'block' : 'none';
            }
            if (btnSubmit) btnSubmit.disabled = true;
            return;
        }

        if (elTourSub) elTourSub.textContent = fmtVnd(quote.tourSubtotal);
        if (elStaySub) elStaySub.textContent = fmtVnd(quote.accommodationSubtotal);
        if (elDiscount) elDiscount.textContent = '-' + fmtVnd(quote.discountAmount || 0);
        if (elTotal) elTotal.textContent = fmtVnd(quote.totalAmount);
        if (elPaidToday) elPaidToday.textContent = fmtVnd(quote.paidAmount);

        const bdBox = document.getElementById('sumPricingBreakdownBox');
        if (bdBox) {
            const lines = Array.isArray(quote.lineItems) ? quote.lineItems : [];
            bdBox.innerHTML = lines.map(li => `
                <div style="display:flex;justify-content:space-between;gap:8px;">
                    <span>${escapeHtml(li.label)}</span>
                    <strong class="tm-vnd" style="color:${li.free ? '#168447' : '#142438'};">${li.free ? escapeHtml(tTb('free', 'Miễn phí')) : fmtVnd(li.amount)}</strong>
                </div>
            `).join('');
        }

        if (elRemainRow && elRemain) {
            const rem = Number(quote.remainingAmount || 0);
            elRemainRow.style.display = rem > 0 ? 'flex' : 'none';
            elRemain.textContent = fmtVnd(rem);
        }

        if (elStatus) {
            if (!quote.bookable) {
                elStatus.textContent = quote.availabilityMessage || tTb('tbNotEligibleOrder', 'Chưa đủ điều kiện đặt chỗ.');
                elStatus.style.display = 'block';
            } else {
                elStatus.style.display = 'none';
            }
        }
        if (btnSubmit) btnSubmit.disabled = !quote.bookable || state.submitting;
    }

    window.submitTripOrderBooking = async function () {
        if (state.submitting) return;
        showError('');

        if (!validateStep1() || !validateStep2()) return;

        const name = (document.getElementById('tbCustomerName')?.value || '').trim();
        const phone = (document.getElementById('tbCustomerPhone')?.value || '').trim();
        const email = (document.getElementById('tbCustomerEmail')?.value || '').trim();
        const note = (document.getElementById('tbNote')?.value || '').trim();

        if (!name || !phone || !email) {
            showError(tTb('tbContactRequired', 'Vui lòng điền đầy đủ họ tên, số điện thoại và email liên hệ.'));
            return;
        }

        const depDateStr = (state.departureMeta && state.departureMeta.date) || '';
        const refYear = depDateStr ? Number(depDateStr.slice(0, 4)) : new Date().getFullYear();
        const passengers = [];
        document.querySelectorAll('.tb-pax-name').forEach((input, idx) => {
            const pName = input.value.trim();
            const phones = document.querySelectorAll('.tb-pax-phone');
            const pPhone = phones[idx] ? phones[idx].value.trim() : '';
            const ageAttr = input.dataset.paxAge;
            let dob = null;
            let pType = input.dataset.paxType || 'ADULT';
            if (ageAttr !== undefined && ageAttr !== '') {
                const ageNum = Number(ageAttr);
                const birthYear = refYear - ageNum;
                const monthDay = depDateStr && depDateStr.length === 10 ? depDateStr.slice(4) : '-01-01';
                dob = String(birthYear) + monthDay;
                if (state.quote && state.quote.tourChildPolicy) {
                    const tp = state.quote.tourChildPolicy;
                    const adultMin = (tp.adultMinAge && tp.adultMinAge > 0) ? tp.adultMinAge : 16;
                    pType = ageNum >= adultMin ? 'ADULT' : 'CHILD';
                }
            }
            if (pName) {
                passengers.push({
                    fullName: pName,
                    passengerType: pType,
                    dateOfBirth: dob,
                    phone: pPhone || null
                });
            }
        });

        const payload = {
            tourId: state.tourId,
            departureId: state.departureId,
            adults: state.adults,
            children: state.children,
            childrenAges: [],
            paymentOption: state.paymentOption,
            customerName: name,
            customerPhone: phone,
            customerEmail: email,
            linkedExistingBookingId: state.linkedExistingBookingId,
            staySelections: buildStaySelectionsArray(),
            passengers,
            voucherCode: state.voucherCode || null,
            note: note || null,
            idempotencyKey: state.idempotencyKey,
            expectedRemainingSlots: state.departureMeta ? state.departureMeta.remaining : null,
            expectedAdultPrice: state.departureMeta ? state.departureMeta.adultPrice : null,
            expectedChildPrice: state.departureMeta ? state.departureMeta.childPrice : null,
            expectedTotalAmount: state.quote ? state.quote.totalAmount : null,
            quoteSignature: state.quote ? state.quote.quoteSignature : null
        };

        state.submitting = true;
        const btnSubmit = document.getElementById('btnConfirmCreateTripOrder');
        if (btnSubmit) {
            btnSubmit.disabled = true;
            btnSubmit.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> ' + escapeHtml(tTb('tbSubmittingOrder', 'Đang giữ chỗ & tạo đơn...'));
        }

        try {
            const resp = await fetch('/api/v1/trip-orders', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
                body: JSON.stringify(payload)
            });
            const json = await resp.json();
            if (resp.ok && json && json.data) {
                const order = json.data;
                if (order.id) {
                    window.location.href = '/payment/vnpay/create/trip-order/' + order.id;
                    return;
                }
            }
            const errMsg = (json && json.message) || tTb('tbSubmitFailed', 'Không thể hoàn tất đặt chỗ. Vui lòng kiểm tra lại tồn kho hoặc suất Tour.');
            showError(errMsg);
            state.idempotencyKey = generateUuid();
            loadStayOptions(false);
        } catch (err) {
            showError(tTb('tbSubmitNetError', 'Lỗi kết nối khi tạo đơn đặt Tour. Vui lòng thử lại.'));
            state.idempotencyKey = generateUuid();
        } finally {
            state.submitting = false;
            if (btnSubmit) {
                btnSubmit.disabled = false;
                btnSubmit.innerHTML = '<i class="fa-solid fa-credit-card"></i> ' + escapeHtml(tTb('tbConfirmVnpayBtn', 'Xác nhận & Thanh toán VNPAY'));
            }
        }
    };

    // Init
    syncChildAgesUI();
    syncSelectedDepartureMeta();
    autoSelectDefaultStays();
    renderStaySegments();
    setStep(1);
})();
