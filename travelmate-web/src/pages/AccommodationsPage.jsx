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
  const [sortBy, setSortBy] = useState('default');
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const t = searchParams.get('type') || 'HOTEL';
    const kw = searchParams.get('keyword') ?? 'Đà Lạt';
    setType(t);
    setKeyword(kw);
    setLoading(true);
    setError('');
    const q = new URLSearchParams();
    if (t) q.set('type', t);
    if (kw) q.set('keyword', kw);
    apiFetch(`/api/v1/accommodations?${q.toString()}`)
      .then(setItems)
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [searchParams]);

  const applySearch = (nextType = type, nextKw = keyword) => {
    setSearchParams({ type: nextType, keyword: nextKw, checkIn, checkOut });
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
              <button type="submit" className="msb-submit">
                <i className="fa-solid fa-magnifying-glass" /> Tìm kiếm
              </button>
            </div>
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
                    to={`/accommodations/${hotel.id}?checkIn=${checkIn}&checkOut=${checkOut}`}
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
                        to={`/accommodations/${hotel.id}?checkIn=${checkIn}&checkOut=${checkOut}`}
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
