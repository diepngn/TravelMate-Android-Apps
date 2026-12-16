import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { apiFetch, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

function fmtVnd(v) {
  return `${Math.round(Number(v || 0)).toLocaleString('vi-VN')} đ`;
}

export default function TourDetailPage() {
  const { tourId } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const initialChildren = Math.max(0, Number(searchParams.get('children') || 0));
  const [tour, setTour] = useState(null);
  const [reviews, setReviews] = useState([]);
  const [stayPreview, setStayPreview] = useState(null);
  const [selectedDepId, setSelectedDepId] = useState(null);
  const [adults, setAdults] = useState(Math.max(1, Number(searchParams.get('adults') || 2)));
  const [children, setChildren] = useState(initialChildren);
  const [childAges, setChildAges] = useState(() => {
    const parsed = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (parsed.length < initialChildren) parsed.push(6);
    return parsed.slice(0, initialChildren);
  });
  const [previewQuote, setPreviewQuote] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    apiFetch(`/api/v1/tours/${tourId}`)
      .then((d) => {
        setTour(d);
        const firstOpen = (d.departures || []).find((dep) => dep.bookable) || d.departures?.[0];
        if (firstOpen) setSelectedDepId(firstOpen.id);
      })
      .catch((err) => setError(err.message));

    apiFetch(`/api/v1/tours/${tourId}/reviews`).then((r) => setReviews(Array.isArray(r) ? r : [])).catch(() => {});
  }, [tourId]);

  useEffect(() => {
    if (!selectedDepId) return;
    apiFetch(`/api/v1/tours/${tourId}/linked-accommodations?departureId=${selectedDepId}`)
      .then(setStayPreview)
      .catch(() => {});
  }, [tourId, selectedDepId]);

  useEffect(() => {
    if (!tourId || !selectedDepId) return;
    const timer = setTimeout(() => {
      apiFetch('/api/v1/trip-orders/quote', {
        method: 'POST',
        body: JSON.stringify({
          tourId: Number(tourId),
          departureId: selectedDepId,
          adults,
          children,
          childrenAges: childAges.slice(0, children),
          paymentOption: 'FULL_PAYMENT',
          staySelections: [],
          requireExplicitAges: children > 0,
        }),
      })
        .then(setPreviewQuote)
        .catch(() => setPreviewQuote(null));
    }, 180);
    return () => clearTimeout(timer);
  }, [tourId, selectedDepId, adults, children, childAges]);

  if (error) {
    return (
      <div style={{ background: '#F5F7FA', minHeight: '100vh' }}>
        <Header staticHeader={true} activeMenu="tours" />
        <main className="tm-wrap" style={{ padding: '48px 20px' }}>
          <div className="tour-panel" style={{ textAlign: 'center', padding: 36 }}>
            <h2>Tour không khả dụng</h2>
            <p style={{ color: '#64748B' }}>{error}</p>
            <Link to="/tours" className="tm-btn tm-btn--primary">Về danh sách Tour</Link>
          </div>
        </main>
        <Footer />
      </div>
    );
  }

  if (!tour) {
    return (
      <div style={{ background: '#F5F7FA', minHeight: '100vh' }}>
        <Header staticHeader={true} activeMenu="tours" />
        <div style={{ padding: 64, textAlign: 'center', color: '#64748B' }}>Đang tải chi tiết Tour...</div>
      </div>
    );
  }

  const selectedDep = (tour.departures || []).find((d) => d.id === selectedDepId) || null;
  const estTotal = previewQuote?.tourSubtotal ?? (selectedDep
    ? adults * Number(selectedDep.adultPrice || 0) + children * Number(selectedDep.childPrice || 0)
    : adults * Number(tour.startingAdultPrice || 0));
  const tourPolicy = tour.childPolicy || previewQuote?.tourChildPolicy;

  const proceedBooking = () => {
    const p = new URLSearchParams({
      tourId: String(tour.id),
      departureId: String(selectedDep.id),
      adults: String(adults),
      children: String(children),
    });
    childAges.slice(0, children).forEach((age) => p.append('childrenAges', String(age)));
    navigate(`/tour-booking?${p.toString()}`);
  };

  return (
    <div style={{ background: '#F5F7FA', minHeight: '100vh', color: '#142438' }}>
      <Header staticHeader={true} activeMenu="tours" />

      <main className="tm-wrap" style={{ paddingTop: 20 }}>
        <div className="tm-breadcrumb" style={{ color: '#64748B' }}>
          <Link to="/" style={{ color: '#086BB8' }}>Trang chủ</Link>
          <span>/</span>
          <Link to="/tours" style={{ color: '#086BB8' }}>Tour du lịch</Link>
          <span>/</span>
          <span>{tour.tourCode}</span>
        </div>

        <div className="tour-detail-layout">
          <div>
            <section className="tour-panel">
              <img
                src={resolveAssetUrl(tour.thumbnailUrl)}
                alt={tour.name}
                style={{ width: '100%', aspectRatio: '16/9', objectFit: 'cover', borderRadius: 12, marginBottom: 14 }}
              />
              <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 8 }}>
                <span className="tm-badge tm-badge--primary">{tour.tourTypeLabel}</span>
                {tour.categoryName && <span className="tm-badge tm-badge--muted">{tour.categoryName}</span>}
              </div>
              <h1 style={{ margin: '0 0 8px', fontSize: '1.5rem' }}>{tour.name}</h1>
              <p style={{ color: '#475569' }}>{tour.description || tour.shortDescription}</p>
            </section>

            {tour.itineraryDays?.length > 0 && (
              <section className="tour-panel">
                <h2 className="tour-panel__title">Lịch trình chi tiết</h2>
                {tour.itineraryDays.map((d, idx) => (
                  <details key={d.id || idx} className="tour-itinerary-item" open={idx === 0}>
                    <summary>Ngày {d.dayNumber}: {d.title}</summary>
                    <div className="tour-itinerary-body">{d.description || d.attractions}</div>
                  </details>
                ))}
              </section>
            )}

            {stayPreview?.segments?.length > 0 && (
              <section className="tour-panel">
                <h2 className="tour-panel__title">Chặng lưu trú liên kết</h2>
                {stayPreview.segments.map((segWrap) => (
                  <div key={segWrap.segment.id} style={{ padding: 12, border: '1px solid #E2E8F0', borderRadius: 12, marginBottom: 10 }}>
                    <strong>{segWrap.segment.title} ({segWrap.segment.nights} đêm)</strong>
                    <div style={{ fontSize: '0.84rem', color: '#64748B', marginTop: 4 }}>
                      {segWrap.accommodations.map((a) => a.accommodationName).join(' — ')}
                    </div>
                  </div>
                ))}
              </section>
            )}

            <section className="tour-panel">
              <h2 className="tour-panel__title">Đánh giá ({reviews.length})</h2>
              {reviews.length === 0 ? (
                <p style={{ color: '#64748B' }}>Chưa có đánh giá nào.</p>
              ) : reviews.map((r) => (
                <div key={r.id} style={{ padding: 12, border: '1px solid #E2E8F0', borderRadius: 10, marginBottom: 8 }}>
                  <strong>{r.authorName}</strong> — <span style={{ color: '#C76508', fontWeight: 700 }}>{r.rating} ★</span>
                  <p style={{ margin: '4px 0 0', fontSize: '0.88rem' }}>{r.comment}</p>
                </div>
              ))}
            </section>
          </div>

          <aside className="tour-sticky-sidebar">
            <div className="tour-panel">
              <h2 className="tour-panel__title">Lịch khởi hành</h2>
              {(tour.departures || []).map((dep) => (
                <div
                  key={dep.id}
                  className={`dep-option-card${dep.id === selectedDepId ? ' is-selected' : ''}${!dep.bookable ? ' is-disabled' : ''}`}
                  onClick={() => dep.bookable && setSelectedDepId(dep.id)}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <strong>{dep.departureDate}</strong>
                    <span className={`tm-badge ${dep.bookable ? 'tm-badge--success' : 'tm-badge--danger'}`}>
                      {dep.bookable ? `Còn ${dep.remainingSlots} suất` : dep.statusLabel}
                    </span>
                  </div>
                  <div style={{ fontSize: '0.82rem', color: '#64748B' }}>{dep.departureCode}</div>
                </div>
              ))}

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, margin: '12px 0' }}>
                <div>
                  <label style={{ fontSize: '0.78rem', fontWeight: 700 }}>Người lớn</label>
                  <input type="number" min="1" value={adults} onChange={(e) => setAdults(Math.max(1, Number(e.target.value)))}
                    style={{ width: '100%', height: 42, border: '1px solid #E2E8F0', borderRadius: 10, padding: '0 10px' }} />
                </div>
                <div>
                  <label style={{ fontSize: '0.78rem', fontWeight: 700 }}>Trẻ em (0–17 tuổi)</label>
                  <input
                    type="number"
                    min="0"
                    max="20"
                    value={children}
                    onChange={(e) => {
                      const cnt = Math.max(0, Math.min(20, Number(e.target.value || 0)));
                      setChildren(cnt);
                      setChildAges((prev) => {
                        const next = prev.slice(0, cnt);
                        while (next.length < cnt) next.push(6);
                        return next;
                      });
                    }}
                    style={{ width: '100%', height: 42, border: '1px solid #E2E8F0', borderRadius: 10, padding: '0 10px' }}
                  />
                </div>
              </div>

              {children > 0 && (
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8, marginBottom: 12 }}>
                  {Array.from({ length: children }, (_, idx) => (
                    <label key={idx} style={{ display: 'flex', flexDirection: 'column', gap: 3, fontSize: '0.75rem', fontWeight: 600, color: '#475569' }}>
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
                        style={{ height: 36, border: '1px solid #CBD5E1', borderRadius: 8, padding: '0 8px', background: '#fff' }}
                      >
                        {Array.from({ length: 18 }, (_, age) => (
                          <option key={age} value={age}>{age === 0 ? '< 1 tuổi' : `${age} tuổi`}</option>
                        ))}
                      </select>
                    </label>
                  ))}
                </div>
              )}

              {tourPolicy?.policySummary && (
                <div style={{ background: '#EAF4FF', color: '#0F3D75', borderRadius: 10, padding: '8px 10px', fontSize: '0.78rem', fontWeight: 600, marginBottom: 12 }}>
                  {tourPolicy.policySummary}
                </div>
              )}

              {previewQuote && (
                <div style={{ display: 'grid', gap: 4, fontSize: '0.8rem', color: '#475569', marginBottom: 10 }}>
                  <div className="price-row-split">
                    <span>Người lớn ({previewQuote.effectiveAdults})</span>
                    <strong>{fmtVnd(previewQuote.adultSubtotal)}</strong>
                  </div>
                  {previewQuote.effectiveChildren > 0 && (
                    <div className="price-row-split">
                      <span>Trẻ em ({previewQuote.effectiveChildren})</span>
                      <strong>{fmtVnd(previewQuote.childSubtotal)}</strong>
                    </div>
                  )}
                  {previewQuote.effectiveInfants > 0 && (
                    <div className="price-row-split">
                      <span>Trẻ nhỏ ({previewQuote.effectiveInfants})</span>
                      <strong>{Number(previewQuote.infantSubtotal || 0) === 0 ? 'Miễn phí' : fmtVnd(previewQuote.infantSubtotal)}</strong>
                    </div>
                  )}
                </div>
              )}

              <div className="price-row-split">
                <span>Tạm tính vé Tour</span>
                <strong className="tm-vnd" style={{ color: '#C76508', fontSize: '1.2rem' }}>{fmtVnd(estTotal)}</strong>
              </div>

              <button
                type="button"
                className="tm-btn tm-btn--primary"
                style={{ width: '100%', marginTop: 12 }}
                disabled={!selectedDep || !selectedDep.bookable}
                onClick={proceedBooking}
              >
                Đặt Tour ngay
              </button>
            </div>
          </aside>
        </div>
      </main>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
