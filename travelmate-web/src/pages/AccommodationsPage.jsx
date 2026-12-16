import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiFetch, formatDateInput, formatVnd, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

const PROPERTY_TABS = [
  { type: 'HOTEL', label: 'Khách sạn', icon: 'fa-solid fa-hotel' },
  { type: 'VILLA', label: 'Villa', icon: 'fa-solid fa-mountain' },
  { type: 'HOMESTAY', label: 'Homestay', icon: 'fa-solid fa-house-chimney' },
  { type: 'RESORT', label: 'Resort', icon: 'fa-solid fa-umbrella-beach' },
];

export default function AccommodationsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [type, setType] = useState(searchParams.get('type') || 'HOTEL');
  const [keyword, setKeyword] = useState(searchParams.get('keyword') ?? 'Đà Lạt');
  const [checkIn, setCheckIn] = useState(searchParams.get('checkIn') || formatDateInput(1));
  const [checkOut, setCheckOut] = useState(searchParams.get('checkOut') || formatDateInput(2));
  const [adults, setAdults] = useState(Math.max(1, Number(searchParams.get('adults') || 2)));
  const [children, setChildren] = useState(Math.max(0, Number(searchParams.get('children') || 0)));
  const [rooms, setRooms] = useState(Math.max(1, Number(searchParams.get('rooms') || 1)));
  const [childAges, setChildAges] = useState(() => {
    const cnt = Math.max(0, Number(searchParams.get('children') || 0));
    const parsed = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (parsed.length < cnt) parsed.push(6);
    return parsed.slice(0, cnt);
  });
  const [sortBy, setSortBy] = useState('default');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const t = searchParams.get('type') || 'HOTEL';
    const kw = searchParams.get('keyword') ?? 'Đà Lạt';
    const a = Math.max(1, Number(searchParams.get('adults') || 2));
    const c = Math.max(0, Number(searchParams.get('children') || 0));
    const r = Math.max(1, Number(searchParams.get('rooms') || 1));
    const ages = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (ages.length < c) ages.push(6);
    setType(t);
    setKeyword(kw);
    setAdults(a);
    setChildren(c);
    setRooms(r);
    setChildAges(ages.slice(0, c));
    setLoading(true);
    setError('');
    const q = new URLSearchParams();
    if (t) q.set('type', t);
    if (kw) q.set('keyword', kw);
    q.set('adults', String(a));
    q.set('children', String(c));
    q.set('rooms', String(r));
    apiFetch(`/api/v1/accommodations?${q.toString()}`)
      .then(setItems)
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [searchParams]);

  const applySearch = (nextType = type, nextKw = keyword) => {
    const next = new URLSearchParams({
      type: nextType,
      keyword: nextKw,
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(children),
      rooms: String(rooms),
    });
    childAges.slice(0, children).forEach((age) => next.append('childrenAges', String(age)));
    setSearchParams(next);
  };

  const buildDetailUrl = (hotelId) => {
    const p = new URLSearchParams({
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(children),
      rooms: String(rooms),
    });
    childAges.slice(0, children).forEach((age) => p.append('childrenAges', String(age)));
    return `/accommodations/${hotelId}?${p.toString()}`;
  };

  const sortedItems = [...items].sort((a, b) => {
    if (sortBy === 'priceAsc') return (a.minPrice || 0) - (b.minPrice || 0);
    if (sortBy === 'priceDesc') return (b.minPrice || 0) - (a.minPrice || 0);
    if (sortBy === 'rating') return (b.rating || 0) - (a.rating || 0);
    return 0;
  });

  const typeLabel = (t) => ({
    VILLA: 'Villa',
    HOMESTAY: 'Homestay',
    RESORT: 'Resort',
    HOTEL: 'Khách sạn',
  }[t] || 'Khách sạn');

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="hotels" />

      <div className="search-nav">
        <div className="container">
          <div className="snav-tabs">
            {PROPERTY_TABS.map((tab) => (
              <button
                key={tab.type}
                type="button"
                className={`snav-tab${type === tab.type ? ' active' : ''}`}
                onClick={() => applySearch(tab.type, keyword)}
              >
                <i className={tab.icon} /> {tab.label}
              </button>
            ))}
          </div>

          <form
            className="mini-search-bar"
            onSubmit={(e) => {
              e.preventDefault();
              applySearch(type, keyword);
            }}
          >
            <div className="mini-search-container">
              <div className="msb-field" style={{ flex: 2 }}>
                <i className="fa-solid fa-location-dot" />
                <input
                  type="text"
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                  placeholder="Điểm đến, tên khách sạn..."
                />
              </div>
              <div className="msb-divider" />
              <div className="msb-field">
                <i className="fa-regular fa-calendar-check" />
                <input type="date" value={checkIn} onChange={(e) => setCheckIn(e.target.value)} />
              </div>
              <div className="msb-divider" />
              <div className="msb-field">
                <i className="fa-regular fa-calendar-xmark" />
                <input type="date" value={checkOut} onChange={(e) => setCheckOut(e.target.value)} />
              </div>
              <div className="msb-divider" />
              <div className="msb-field" style={{ gap: 6, minWidth: 210 }}>
                <i className="fa-solid fa-user-group" />
                <input type="number" min={1} max={20} value={adults} title="Người lớn" aria-label="Người lớn"
                  onChange={(e) => setAdults(Math.max(1, Number(e.target.value)))} style={{ width: 42, textAlign: 'center' }} />
                <span style={{ fontSize: '0.75rem', color: '#64748b' }}>NL</span>
                <input type="number" min={0} max={10} value={children} title="Trẻ em" aria-label="Trẻ em"
                  onChange={(e) => {
                    const cnt = Math.max(0, Math.min(10, Number(e.target.value)));
                    setChildren(cnt);
                    setChildAges((prev) => {
                      const next = prev.slice(0, cnt);
                      while (next.length < cnt) next.push(6);
                      return next;
                    });
                  }} style={{ width: 42, textAlign: 'center' }} />
                <span style={{ fontSize: '0.75rem', color: '#64748b' }}>TE</span>
                <input type="number" min={1} max={20} value={rooms} title="Số phòng" aria-label="Số phòng"
                  onChange={(e) => setRooms(Math.max(1, Number(e.target.value)))} style={{ width: 42, textAlign: 'center' }} />
                <span style={{ fontSize: '0.75rem', color: '#64748b' }}>P</span>
              </div>
              <button type="submit" className="msb-submit">
                <i className="fa-solid fa-magnifying-glass" /> Tìm kiếm
              </button>
            </div>
            {children > 0 && (
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, marginTop: 10, paddingTop: 10, borderTop: '1px solid #e2e8f0' }}>
                {Array.from({ length: children }, (_, idx) => (
                  <label key={idx} style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: '0.78rem', fontWeight: 600, color: '#142438', background: '#fff', padding: '4px 10px', borderRadius: 8, border: '1px solid #cbd5e1' }}>
                    <span>Trẻ {idx + 1}:</span>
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
                      style={{ border: 'none', background: 'transparent', fontWeight: 700, fontSize: '0.78rem', color: '#0f3d75' }}
                    >
                      {Array.from({ length: 18 }, (_, age) => (
                        <option key={age} value={age}>{age === 0 ? '< 1 tuổi' : `${age} tuổi`}</option>
                      ))}
                    </select>
                  </label>
                ))}
              </div>
            )}
          </form>
        </div>
      </div>

      <main className="container" style={{ paddingTop: 28, paddingBottom: 80 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12, marginBottom: 20 }}>
          <div>
            <h1 style={{ fontSize: '1.35rem', fontWeight: 800, color: '#0f172a', margin: 0 }}>
              {typeLabel(type)} {keyword ? `tại ${keyword}` : ''}
            </h1>
            <p style={{ margin: '4px 0 0', fontSize: '0.85rem', color: '#64748b' }}>
              Tìm thấy <strong>{sortedItems.length}</strong> nơi lưu trú phù hợp
            </p>
          </div>
          <select
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            style={{
              padding: '9px 14px',
              borderRadius: 10,
              border: '1px solid #e2e8f0',
              background: '#fff',
              fontSize: '0.85rem',
              fontWeight: 600,
            }}
          >
            <option value="default">Sắp xếp: Mặc định</option>
            <option value="priceAsc">Giá thấp đến cao</option>
            <option value="priceDesc">Giá cao đến thấp</option>
            <option value="rating">Đánh giá cao nhất</option>
          </select>
        </div>

        {error && <div className="mb-alert mb-alert-error">{error}</div>}

        {loading ? (
          <div style={{ padding: 48, textAlign: 'center', color: '#64748b' }}>Đang tìm kiếm nơi lưu trú...</div>
        ) : sortedItems.length === 0 ? (
          <div style={{ textAlign: 'center', padding: '60px 20px', background: '#fff', borderRadius: 16 }}>
            <i className="fa-solid fa-hotel" style={{ fontSize: '3rem', color: '#cbd5e1', marginBottom: 14, display: 'block' }} />
            <h3>Không tìm thấy {typeLabel(type).toLowerCase()} nào</h3>
            <p style={{ color: '#94a3b8' }}>Hãy thử từ khóa khác hoặc chuyển sang tab Khách sạn / Resort / Villa / Homestay.</p>
          </div>
        ) : (
          sortedItems.map((hotel) => {
            const imgs = hotel.cardImages?.length > 0 ? hotel.cardImages : [hotel.thumbnailUrl];
            const mainImg = resolveAssetUrl(imgs[0] || hotel.thumbnailUrl);
            const sideImgs = imgs.slice(1, 3);
            return (
              <div className="hotel-card-list" key={hotel.id}>
                <div className="hcl-images">
                  <Link
                    to={buildDetailUrl(hotel.id)}
                    className="main-img"
                  >
                    <img src={mainImg} alt={hotel.name} />
                  </Link>
                  {sideImgs.map((src, i) => (
                    <img
                      key={i}
                      src={resolveAssetUrl(src)}
                      alt={hotel.name}
                      style={{ gridColumn: 2, gridRow: i + 1 }}
                    />
                  ))}
                </div>

                <div className="hcl-content">
                  <div className="hcl-info">
                    <div className="hcl-name">{hotel.name}</div>
                    <div className="hcl-meta">
                      <span className="hcl-type">
                        <i className="fa-solid fa-hotel" /> {typeLabel(hotel.propertyType)}
                      </span>
                    </div>
                    <div className="hcl-location">
                      <i className="fa-solid fa-location-dot" />{' '}
                      {hotel.address ? `${hotel.address}, ` : ''}{hotel.city}
                    </div>
                    <div className="hcl-amenities">
                      <span className="hcl-amenity"><i className="fa-solid fa-wifi" /> WiFi miễn phí</span>
                      <span className="hcl-amenity"><i className="fa-solid fa-check-circle" /> Xác nhận tức thì</span>
                    </div>
                  </div>

                  <div className="hcl-price-box">
                    <div className="hcl-rating-box">
                      <div className="rating-score">{hotel.rating ?? '—'}</div>
                      <div className="rating-label">
                        {hotel.rating >= 9 ? 'Xuất sắc' : hotel.rating >= 8 ? 'Rất tốt' : 'Tốt'}
                      </div>
                      <div className="rating-count">{hotel.reviewCount || 0} đánh giá</div>
                    </div>
                    <div>
                      <div className="hcl-price-current">
                        {hotel.minPrice ? formatVnd(hotel.minPrice) : 'Liên hệ giá'}
                      </div>
                      <div className="hcl-price-note">/ đêm · Bao gồm thuế</div>
                      <Link
                        to={buildDetailUrl(hotel.id)}
                        className="hcl-btn"
                        style={{ marginTop: 10, display: 'inline-flex', alignItems: 'center', gap: 6 }}
                      >
                        Xem phòng <i className="fa-solid fa-arrow-right" />
                      </Link>
                    </div>
                  </div>
                </div>
              </div>
            );
          })
        )}
      </main>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
