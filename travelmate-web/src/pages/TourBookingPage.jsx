import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiFetch, resolveAssetUrl } from '../api/client';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';

function fmtVnd(v) {
  return `${Math.round(Number(v || 0)).toLocaleString('vi-VN')} đ`;
}

export default function TourBookingPage() {
  const { user } = useAuth();
  const [searchParams] = useSearchParams();
  const tourId = Number(searchParams.get('tourId') || 0);
  const initialDepId = Number(searchParams.get('departureId') || 0) || null;
  const linkedBookingId = Number(searchParams.get('linkedBookingId') || 0) || null;

  const [tour, setTour] = useState(null);
  const [departureId, setDepartureId] = useState(initialDepId);
  const [adults, setAdults] = useState(Math.max(1, Number(searchParams.get('adults') || 2)));
  const initialChildrenCount = Math.max(0, Number(searchParams.get('children') || 0));
  const [children, setChildren] = useState(initialChildrenCount);
  const [childAges, setChildAges] = useState(() => {
    const parsed = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (parsed.length < initialChildrenCount) parsed.push(6);
    return parsed.slice(0, initialChildrenCount);
  });
  const [stayOptions, setStayOptions] = useState(null);
  const [selectedStays, setSelectedStays] = useState({});
  const [customerName, setCustomerName] = useState(user?.fullName || '');
  const [customerPhone, setCustomerPhone] = useState(user?.phone || '');
  const [customerEmail, setCustomerEmail] = useState(user?.email || '');
  const [voucherCode, setVoucherCode] = useState('');
  const [vouchers, setVouchers] = useState([]);
  const [paymentOption, setPaymentOption] = useState('FULL_PAYMENT');
  const [quote, setQuote] = useState(null);
  const [quoteRefreshTick, setQuoteRefreshTick] = useState(0);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChildrenChange = (nextVal) => {
    const cnt = Math.max(0, Math.min(20, Number(nextVal || 0)));
    setChildren(cnt);
    setChildAges((prev) => {
      const next = prev.slice(0, cnt);
      while (next.length < cnt) next.push(6);
      return next;
    });
  };

  useEffect(() => {
    if (!tourId) return;
    apiFetch(`/api/v1/tours/${tourId}`)
      .then((d) => {
        setTour(d);
        const open = (d.departures || []).filter((x) => x.bookable);
        const chosen = open.find((x) => x.id === initialDepId) || open[0];
        if (chosen) setDepartureId(chosen.id);
      })
      .catch((err) => setError(err.message));
  }, [tourId, initialDepId]);

  useEffect(() => {
    if (!tourId || !departureId) return;
    apiFetch(`/api/v1/tours/${tourId}/linked-accommodations?departureId=${departureId}`)
      .then((opts) => {
        setStayOptions(opts);
        const defaults = {};
        const total = adults + children;
        (opts.segments || []).forEach((segWrap) => {
          const seg = segWrap.segment;
          for (const acc of segWrap.accommodations || []) {
            const room = (acc.availableRooms || []).find((r) => r.availableForBooking && r.availableQuantity > 0);
            if (room) {
              const cap = Math.max(1, room.childPolicy?.maxOccupancy || room.capacity || 2);
              defaults[seg.id] = {
                segmentId: seg.id,
                accommodationId: acc.accommodationId,
                roomId: room.roomId,
                roomQuantity: Math.min(room.availableQuantity, Math.max(1, Math.ceil(total / cap))),
                extraBedCount: 0,
              };
              break;
            }
          }
        });
        setSelectedStays(defaults);
      })
      .catch(() => {});
  }, [tourId, departureId, adults, children]);

  useEffect(() => {
    if (!user || !tourId || !departureId) return;
    const staySelections = Object.values(selectedStays);
    apiFetch('/api/v1/trip-orders/quote', {
      method: 'POST',
      body: JSON.stringify({
        tourId,
        departureId,
        adults,
        children,
        childrenAges: childAges.slice(0, children),
        paymentOption,
        linkedExistingBookingId: linkedBookingId,
        staySelections,
        voucherCode: voucherCode || null,
        requireExplicitAges: children > 0,
      }),
    })
      .then((q) => {
        setQuote(q);
        setError('');
      })
      .catch((err) => setQuote({ bookable: false, availabilityMessage: err.message }));
  }, [user, tourId, departureId, adults, children, childAges, paymentOption, linkedBookingId, selectedStays, voucherCode, quoteRefreshTick]);

  useEffect(() => {
    if (!user || !quote) return;
    const orderType = Object.keys(selectedStays).length > 0 ? 'COMBO_TOUR_STAY' : 'TOUR_ONLY';
    apiFetch(`/api/v1/trip-orders/vouchers?amount=${quote.totalBeforeDiscount || 0}&orderType=${orderType}`)
      .then((v) => setVouchers(Array.isArray(v) ? v : []))
      .catch(() => {});
  }, [user, quote?.totalBeforeDiscount, selectedStays]);

  if (!user) {
    return (
      <div style={{ background: '#F5F7FA', minHeight: '100vh' }}>
        <Header staticHeader={true} activeMenu="tours" />
        <main className="tm-wrap" style={{ padding: '48px 20px', textAlign: 'center' }}>
          <div className="tour-panel">
            <h2>Vui lòng đăng nhập để đặt Tour</h2>
            <Link to="/login" className="tm-btn tm-btn--primary">Đăng nhập ngay</Link>
          </div>
        </main>
        <Footer />
      </div>
    );
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (submitting || !tour || !departureId) return;
    setSubmitting(true);
    setError('');
    try {
      const created = await apiFetch('/api/v1/trip-orders', {
        method: 'POST',
        body: JSON.stringify({
          tourId,
          departureId,
          adults,
          children,
          childrenAges: childAges.slice(0, children),
          paymentOption,
          customerName,
          customerPhone,
          customerEmail,
          linkedExistingBookingId: linkedBookingId,
          staySelections: Object.values(selectedStays),
          passengers: [],
          voucherCode: voucherCode || null,
          expectedTotalAmount: quote?.totalAmount ?? null,
          quoteSignature: quote?.quoteSignature ?? null,
          requireExplicitAges: children > 0,
          idempotencyKey: crypto?.randomUUID ? crypto.randomUUID() : `spa-${Date.now()}`,
        }),
      });
      if (created?.vnpayUrl) {
        window.location.href = created.vnpayUrl;
      } else if (created?.id) {
        window.location.href = `/trip-orders/${created.id}`;
      }
    } catch (err) {
      setError(err.message);
      setQuoteRefreshTick((v) => v + 1);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div style={{ background: '#F5F7FA', minHeight: '100vh', color: '#142438' }}>
      <Header staticHeader={true} activeMenu="tours" />
      <main className="tm-wrap" style={{ padding: '28px 20px 64px' }}>
        <h1>Đặt Tour: {tour?.name || '...'}</h1>
        {error && <div style={{ padding: 12, background: '#FEF2F2', color: '#DC2626', borderRadius: 10, marginBottom: 14 }}>{error}</div>}

        <form onSubmit={handleSubmit} className="tour-detail-layout">
          <div>
            <section className="tour-panel">
              <h2 className="tour-panel__title">Lịch khởi hành &amp; Hành khách</h2>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginBottom: 14 }}>
                {(tour?.departures || []).filter((d) => d.bookable).map((d) => (
                  <div
                    key={d.id}
                    className={`dep-option-card${d.id === departureId ? ' is-selected' : ''}`}
                    onClick={() => setDepartureId(d.id)}
                  >
                    <strong>{d.departureDate} ({d.departureCode})</strong> — Còn {d.remainingSlots} suất — {fmtVnd(d.adultPrice)}
                  </div>
                ))}
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
                <div>
                  <label>Người lớn</label>
                  <input type="number" min="1" value={adults} onChange={(e) => setAdults(Math.max(1, Number(e.target.value)))}
                    style={{ width: '100%', height: 42, borderRadius: 10, border: '1px solid #E2E8F0', padding: '0 10px' }} />
                </div>
                <div>
                  <label>Trẻ em (0–17 tuổi)</label>
                  <input type="number" min="0" max="20" value={children} onChange={(e) => handleChildrenChange(e.target.value)}
                    style={{ width: '100%', height: 42, borderRadius: 10, border: '1px solid #E2E8F0', padding: '0 10px' }} />
                </div>
              </div>
              {children > 0 && (
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(120px, 1fr))', gap: 8, marginTop: 12 }}>
                  {Array.from({ length: children }, (_, idx) => (
                    <label key={idx} style={{ display: 'flex', flexDirection: 'column', gap: 3, fontSize: '0.78rem', fontWeight: 600 }}>
                      <span>Tuổi trẻ {idx + 1}</span>
                      <select
                        value={childAges[idx] ?? 6}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setChildAges((prev) => {
                            const next = [...prev];
                            next[idx] = v;
                            return next;
                          });
                        }}
                        style={{ height: 38, borderRadius: 8, border: '1px solid #CBD5E1', padding: '0 8px', background: '#fff' }}
                      >
                        {Array.from({ length: 18 }, (_, age) => (
                          <option key={age} value={age}>{age === 0 ? '< 1 tuổi' : `${age} tuổi`}</option>
                        ))}
                      </select>
                    </label>
                  ))}
                </div>
              )}
              {quote?.tourChildPolicy?.policySummary && (
                <div style={{ marginTop: 12, background: '#EAF4FF', color: '#0F3D75', padding: '9px 12px', borderRadius: 10, fontSize: '0.82rem', fontWeight: 600 }}>
                  {quote.tourChildPolicy.policySummary}
                </div>
              )}
            </section>

            {stayOptions?.segments?.length > 0 && (
              <section className="tour-panel">
                <h2 className="tour-panel__title">Chọn phòng lưu trú theo chặng</h2>
                {stayOptions.segments.map((segWrap) => {
                  const seg = segWrap.segment;
                  const chosen = selectedStays[seg.id];
                  return (
                    <div key={seg.id} style={{ marginBottom: 16 }}>
                      <strong>{seg.title} ({seg.nights} đêm)</strong>
                      {(segWrap.accommodations || []).map((acc) => (
                        <div key={acc.accommodationId} className={`stay-hotel-card${chosen?.accommodationId === acc.accommodationId ? ' is-selected' : ''}`}>
                          <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
                            <img src={resolveAssetUrl(acc.thumbnailUrl)} alt={acc.accommodationName} style={{ width: 56, height: 44, objectFit: 'cover', borderRadius: 8 }} />
                            <strong>{acc.accommodationName}</strong>
                          </div>
                          {(acc.availableRooms || []).map((r) => {
                            const ok = r.availableForBooking && r.availableQuantity > 0;
                            const isPick = chosen?.accommodationId === acc.accommodationId && chosen?.roomId === r.roomId;
                            const cap = Math.max(1, r.childPolicy?.maxOccupancy || r.capacity || 2);
                            const defaultQty = Math.min(r.availableQuantity || 1, Math.max(1, Math.ceil((adults + children) / cap)));
                            return (
                              <div key={r.roomId}>
                                <div
                                  className={`stay-room-row${isPick ? ' is-selected' : ''}${!ok ? ' is-disabled' : ''}`}
                                  onClick={() => ok && setSelectedStays((prev) => ({
                                    ...prev,
                                    [seg.id]: {
                                      segmentId: seg.id,
                                      accommodationId: acc.accommodationId,
                                      roomId: r.roomId,
                                      roomQuantity: defaultQty,
                                      extraBedCount: isPick ? (chosen?.extraBedCount || 0) : 0,
                                    },
                                  }))}
                                >
                                  <div>
                                    <div>{r.roomName} (Còn {r.availableQuantity})</div>
                                    {r.childPolicy?.policySummary && (
                                      <div style={{ fontSize: '0.74rem', color: '#0F3D75', marginTop: 2 }}>{r.childPolicy.policySummary}</div>
                                    )}
                                  </div>
                                  <strong className="tm-vnd">{seg.stayIncludedInTourPrice ? '0 đ (Gồm Tour)' : fmtVnd(r.effectiveNightlyPrice || r.pricePerNight)}</strong>
                                </div>
                                {isPick && (
                                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: 12, padding: '8px 12px', background: '#F8FAFC', borderRadius: 8, marginTop: 4, fontSize: '0.82rem' }}>
                                    <label style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                      <span>Số phòng:</span>
                                      <input
                                        type="number"
                                        min={1}
                                        max={r.availableQuantity}
                                        value={chosen.roomQuantity}
                                        onChange={(e) => {
                                          const qty = Math.max(1, Math.min(r.availableQuantity, Number(e.target.value || 1)));
                                          setSelectedStays((prev) => ({ ...prev, [seg.id]: { ...chosen, roomQuantity: qty } }));
                                        }}
                                        style={{ width: 58, height: 30, textAlign: 'center', border: '1px solid #CBD5E1', borderRadius: 6 }}
                                      />
                                    </label>
                                    {r.childPolicy?.extraBedAvailable && (
                                      <label style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                        <span>Giường phụ ({fmtVnd(r.childPolicy.extraBedFee)}/đêm):</span>
                                        <input
                                          type="number"
                                          min={0}
                                          max={5}
                                          value={chosen.extraBedCount || 0}
                                          onChange={(e) => {
                                            const eb = Math.max(0, Math.min(5, Number(e.target.value || 0)));
                                            setSelectedStays((prev) => ({ ...prev, [seg.id]: { ...chosen, extraBedCount: eb } }));
                                          }}
                                          style={{ width: 58, height: 30, textAlign: 'center', border: '1px solid #CBD5E1', borderRadius: 6 }}
                                        />
                                      </label>
                                    )}
                                  </div>
                                )}
                              </div>
                            );
                          })}
                        </div>
                      ))}
                    </div>
                  );
                })}
              </section>
            )}

            <section className="tour-panel">
              <h2 className="tour-panel__title">Liên hệ &amp; Thanh toán</h2>
              <div style={{ display: 'grid', gap: 10, marginBottom: 12 }}>
                <input required value={customerName} onChange={(e) => setCustomerName(e.target.value)} placeholder="Họ tên" style={{ height: 42, border: '1px solid #E2E8F0', borderRadius: 10, padding: '0 12px' }} />
                <input required value={customerPhone} onChange={(e) => setCustomerPhone(e.target.value)} placeholder="Số điện thoại" style={{ height: 42, border: '1px solid #E2E8F0', borderRadius: 10, padding: '0 12px' }} />
                <input required type="email" value={customerEmail} onChange={(e) => setCustomerEmail(e.target.value)} placeholder="Email" style={{ height: 42, border: '1px solid #E2E8F0', borderRadius: 10, padding: '0 12px' }} />
              </div>
              <select value={voucherCode} onChange={(e) => setVoucherCode(e.target.value)} style={{ width: '100%', height: 42, border: '1px solid #E2E8F0', borderRadius: 10, marginBottom: 12 }}>
                <option value="">-- Không áp dụng voucher --</option>
                {vouchers.map((v) => (
                  <option key={v.code} value={v.code} disabled={!v.eligible}>
                    {v.code} — Giảm {fmtVnd(v.estimatedDiscount)}
                  </option>
                ))}
              </select>
              <div style={{ display: 'flex', gap: 12 }}>
                <label><input type="radio" checked={paymentOption === 'FULL_PAYMENT'} onChange={() => setPaymentOption('FULL_PAYMENT')} /> Thanh toán 100%</label>
                <label><input type="radio" checked={paymentOption === 'DEPOSIT_30'} onChange={() => setPaymentOption('DEPOSIT_30')} /> Đặt cọc 30%</label>
              </div>
            </section>
          </div>

          <aside className="tour-sticky-sidebar">
            <div className="tour-panel">
              <h3 className="tour-panel__title">Báo giá chi tiết</h3>
              {quote && (
                <div style={{ display: 'grid', gap: 6, marginBottom: 10, paddingBottom: 10, borderBottom: '1px solid #E2E8F0', fontSize: '0.84rem' }}>
                  <div className="price-row-split">
                    <span>Vé người lớn ({quote.effectiveAdults})</span>
                    <strong>{fmtVnd(quote.adultSubtotal)}</strong>
                  </div>
                  {quote.effectiveChildren > 0 && (
                    <div className="price-row-split">
                      <span>Vé trẻ em ({quote.effectiveChildren})</span>
                      <strong>{fmtVnd(quote.childSubtotal)}</strong>
                    </div>
                  )}
                  {quote.effectiveInfants > 0 && (
                    <div className="price-row-split">
                      <span>Vé trẻ nhỏ ({quote.effectiveInfants})</span>
                      <strong>{Number(quote.infantSubtotal || 0) === 0 ? 'Miễn phí' : fmtVnd(quote.infantSubtotal)}</strong>
                    </div>
                  )}
                </div>
              )}
              <div className="price-row-split"><span>Tổng vé Tour</span><strong>{fmtVnd(quote?.tourSubtotal)}</strong></div>
              <div className="price-row-split"><span>Lưu trú &amp; phụ thu phòng</span><strong>{fmtVnd(quote?.accommodationSubtotal)}</strong></div>
              {Number(quote?.discountAmount || 0) > 0 && (
                <div className="price-row-split" style={{ color: '#168447' }}><span>Giảm giá voucher</span><strong>-{fmtVnd(quote.discountAmount)}</strong></div>
              )}
              {quote?.lineItems?.length > 0 && (
                <div style={{ marginTop: 8, paddingTop: 8, borderTop: '1px dashed #CBD5E1', display: 'grid', gap: 4, fontSize: '0.78rem', color: '#475569' }}>
                  {quote.lineItems.map((li, i) => (
                    <div key={i} className="price-row-split">
                      <span>{li.label}</span>
                      <span>{fmtVnd(li.amount)}</span>
                    </div>
                  ))}
                </div>
              )}
              <div className="price-row-split" style={{ marginTop: 8, paddingTop: 8, borderTop: '1px solid #E2E8F0' }}>
                <span>Tổng cộng</span><strong>{fmtVnd(quote?.totalAmount)}</strong>
              </div>
              <div className="price-row-split"><span>Trả hôm nay</span><strong style={{ color: '#C76508' }}>{fmtVnd(quote?.paidAmount)}</strong></div>
              {Number(quote?.remainingAmount || 0) > 0 && (
                <div className="price-row-split"><span>Còn lại tại cơ sở</span><strong>{fmtVnd(quote.remainingAmount)}</strong></div>
              )}
              {quote && !quote.bookable && <div style={{ color: '#DC2626', fontSize: '0.84rem', marginTop: 8 }}>{quote.availabilityMessage}</div>}
              <button type="submit" className="tm-btn tm-btn--primary" style={{ width: '100%', marginTop: 14 }} disabled={submitting || !quote?.bookable}>
                {submitting ? 'Đang tạo đơn...' : 'Xác nhận & Thanh toán VNPAY'}
              </button>
            </div>
          </aside>
        </form>
      </main>
      <Footer />
    </div>
  );
}
