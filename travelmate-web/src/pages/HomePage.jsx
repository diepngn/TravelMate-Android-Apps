import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch, formatDateInput, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

const TAB_CONFIG = [
  { key: 'hotel', type: 'HOTEL', icon: 'fa-solid fa-hotel', label: 'Khách sạn', placeholder: 'Ví dụ: Khách sạn Mường Thanh', btnLabel: 'TÌM KHÁCH SẠN' },
  { key: 'villa', type: 'VILLA', icon: 'fa-solid fa-mountain', label: 'Villa', placeholder: 'Ví dụ: Villa ven biển Nha Trang', btnLabel: 'TÌM VILLA' },
  { key: 'homestay', type: 'HOMESTAY', icon: 'fa-solid fa-house-chimney', label: 'Homestay', placeholder: 'Ví dụ: Homestay cổ Hội An', btnLabel: 'TÌM HOMESTAY' },
  { key: 'resort', type: 'RESORT', icon: 'fa-solid fa-umbrella-beach', label: 'Resort', placeholder: 'Ví dụ: Resort cao cấp Phú Quốc', btnLabel: 'TÌM RESORT' },
  { key: 'travel', type: 'TRAVEL', icon: 'fa-solid fa-map-location-dot', label: 'Gợi ý du lịch', placeholder: 'Ví dụ: Đà Lạt, Nha Trang, Hội An...', btnLabel: 'XEM GỢI Ý' },
];

export default function HomePage() {
  const navigate = useNavigate();
  const [data, setData] = useState(null);
  const [activeTab, setActiveTab] = useState(TAB_CONFIG[0]);
  const [keyword, setKeyword] = useState('');
  const [checkIn, setCheckIn] = useState(formatDateInput(0));
  const [checkOut, setCheckOut] = useState(formatDateInput(1));
  const [adults, setAdults] = useState(2);
  const [children, setChildren] = useState(0);
  const [rooms, setRooms] = useState(1);
  const [guestPopupOpen, setGuestPopupOpen] = useState(false);
  const [activeRegion, setActiveRegion] = useState('north');
  const [copiedCode, setCopiedCode] = useState('');

  useEffect(() => {
    apiFetch('/api/v1/home').then(setData).catch(() => {});
  }, []);

  const handleSearch = (e) => {
    e.preventDefault();
    const effectiveKeyword = keyword.trim() || 'Đà Lạt';
    if (activeTab.key === 'travel') {
      navigate(`/travel?destination=${encodeURIComponent(effectiveKeyword)}`);
      return;
    }
    const params = new URLSearchParams({
      type: activeTab.type,
      keyword: effectiveKeyword,
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(children),
      rooms: String(rooms),
    });
    navigate(`/accommodations?${params.toString()}`);
  };

  const copyCode = (code) => {
    navigator.clipboard?.writeText(code);
    setCopiedCode(code);
    setTimeout(() => setCopiedCode(''), 1800);
  };

  const formatVoucherVal = (v) => {
    if (!v) return '';
    return v.discountType === 'PERCENT'
      ? `${Number(v.discountValue)}%`
      : `${Number(v.discountValue).toLocaleString('vi-VN')}đ`;
  };

  const heroVoucher = data?.heroVoucher;
  const publicVouchers = (data?.vouchers || []).slice(0, 3);
  const regionList = activeRegion === 'north'
    ? (data?.northDestinations || [])
    : activeRegion === 'central'
      ? (data?.centralDestinations || [])
      : (data?.southDestinations || []);

  const slides = [
    '/assets/images/MienBac/NB.jpg',
    '/assets/images/MienBac/Sapa.jpg',
    '/assets/images/MienBac/CBang.jpg',
    '/assets/images/resort.jpg',
    '/assets/images/homestay-o-da-lat.jpg',
    '/assets/images/homestay-sapa.jpg',
  ];

  return (
    <div>
      <Header staticHeader={false} activeMenu="home" />

      <section className="hero-section">
        <div className="hero-slider">
          <div className="slide-track">
            {[...slides, ...slides].map((src, i) => (
              <div key={i} className="slide" style={{ backgroundImage: `url('${src}')` }} />
            ))}
          </div>
        </div>
        <div className="hero-overlay" />
        <div className="container relative-z">
          <div className="hero-content">
            <h1>
              KHỞI ĐẦU MỌI HÀNH TRÌNH <br />
              <span className="text-gradient">KHÁM PHÁ VÀ TẬN HƯỞNG KỲ NGHỈ TRỌN VẸN</span>
            </h1>
          </div>
        </div>
        <div className="hero-bottom-fade" />
      </section>

      <section className="search-section">
        <div className="container">
          <div className="search-card">
            <div className="search-tabs">
              {TAB_CONFIG.map((tab) => (
                <button
                  key={tab.key}
                  type="button"
                  className={`tab${activeTab.key === tab.key ? ' active' : ''}`}
                  onClick={() => setActiveTab(tab)}
                >
                  <i className={tab.icon} /> {tab.label}
                </button>
              ))}
            </div>

            <form className="search-form" onSubmit={handleSearch}>
              <div className="field">
                <label>Thành phố, điểm đến</label>
                <div className="input-wrap">
                  <i className="fa-solid fa-location-dot" />
                  <input
                    type="text"
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    placeholder={activeTab.placeholder}
                  />
                </div>
              </div>

              <div className="field">
                <label>Ngày nhận - Trả phòng</label>
                <div className="input-wrap home-date-inline">
                  <div className="home-date-item">
                    <i className="fa-regular fa-calendar-check" />
                    <label className="home-date-copy">
                      <span>Nhận phòng</span>
                      <input
                        type="date"
                        value={checkIn}
                        min={formatDateInput(0)}
                        onChange={(e) => {
                          setCheckIn(e.target.value);
                          if (e.target.value >= checkOut) {
                            const next = new Date(e.target.value);
                            next.setDate(next.getDate() + 1);
                            setCheckOut(next.toISOString().split('T')[0]);
                          }
                        }}
                      />
                    </label>
                  </div>
                  <div className="home-date-item">
                    <i className="fa-regular fa-calendar-xmark" />
                    <label className="home-date-copy">
                      <span>Trả phòng</span>
                      <input
                        type="date"
                        value={checkOut}
                        min={checkIn}
                        onChange={(e) => setCheckOut(e.target.value)}
                      />
                    </label>
                  </div>
                </div>
              </div>

              <div className="field">
                <label>Khách &amp; Phòng</label>
                <div
                  className="input-wrap guest-input"
                  tabIndex={0}
                  onClick={() => setGuestPopupOpen((v) => !v)}
                >
                  <i className="fa-solid fa-user" />
                  <div className="fake-input">
                    {adults + children} Khách, {rooms} Phòng
                  </div>

                  {guestPopupOpen && (
                    <div
                      className="popup-box guest-popup show"
                      style={{ display: 'block' }}
                      onClick={(e) => e.stopPropagation()}
                    >
                      <div className="guest-row">
                        <div className="guest-info">
                          <p className="g-title">Người lớn</p>
                          <p className="g-desc">Từ 18 tuổi</p>
                        </div>
                        <div className="guest-controls">
                          <button type="button" className="guest-btn" onClick={() => setAdults((v) => Math.max(1, v - 1))}>-</button>
                          <span className="guest-count">{adults}</span>
                          <button type="button" className="guest-btn" onClick={() => setAdults((v) => v + 1)}>+</button>
                        </div>
                      </div>
                      <div className="guest-row">
                        <div className="guest-info">
                          <p className="g-title">Trẻ em</p>
                          <p className="g-desc">Từ 0-17 tuổi</p>
                        </div>
                        <div className="guest-controls">
                          <button type="button" className="guest-btn" onClick={() => setChildren((v) => Math.max(0, v - 1))}>-</button>
                          <span className="guest-count">{children}</span>
                          <button type="button" className="guest-btn" onClick={() => setChildren((v) => v + 1)}>+</button>
                        </div>
                      </div>
                      <div className="guest-row border-top">
                        <div className="guest-info">
                          <p className="g-title">Số phòng</p>
                        </div>
                        <div className="guest-controls">
                          <button type="button" className="guest-btn" onClick={() => setRooms((v) => Math.max(1, v - 1))}>-</button>
                          <span className="guest-count">{rooms}</span>
                          <button type="button" className="guest-btn" onClick={() => setRooms((v) => Math.min(20, v + 1))}>+</button>
                        </div>
                      </div>
                      <button type="button" className="btn-apply" onClick={() => setGuestPopupOpen(false)}>Xong</button>
                    </div>
                  )}
                </div>
              </div>

              <button type="submit" className="search-btn">
                <i className="fa-solid fa-magnifying-glass" />
                <span className="btn-text">{activeTab.btnLabel}</span>
              </button>
            </form>

            <div style={{ marginTop: 10, fontSize: '0.78rem', color: '#e2e8f0', textAlign: 'left' }}>
              <i className="fa-solid fa-circle-info" /> Nếu chưa nhập điểm đến, TravelMate mặc định gợi ý <strong>Đà Lạt</strong>.
            </div>
          </div>
        </div>
      </section>

      {heroVoucher && (
        <section className="promo-section">
          <div className="container">
            <div className="promo-card">
              <div className="promo-left">
                <img src="/assets/images/resort.jpg" alt="Ưu đãi TravelMate" className="promo-img" />
                <div className="promo-img-overlay" />
                <div className="promo-badge"><i className="fa-solid fa-tag" /> Voucher nổi bật từ TravelMate</div>
                <div className="promo-title">
                  <p>{heroVoucher.name}</p>
                  <h2>Nhập mã <span>{heroVoucher.code}</span></h2>
                </div>
              </div>
              <div className="promo-right">
                <div className="promo-ticket">
                  <div className="ticket-label">DEAL CÓ HẠN</div>
                  <div className="ticket-value">
                    <span className="ticket-percent">{formatVoucherVal(heroVoucher)}</span>
                    <span className="ticket-text">GIẢM</span>
                  </div>
                  <div className="ticket-note">{heroVoucher.description}</div>
                </div>
                <Link to="/vouchers" className="promo-btn">Nhận deal ngay</Link>
              </div>
            </div>
          </div>
        </section>
      )}

      {publicVouchers.length > 0 && (
        <section className="voucher-section">
          <div className="container">
            <div className="section-header voucher-header">
              <div className="header-icon bg-amber-light text-amber"><i className="fa-solid fa-gift" /></div>
              <div>
                <h2>Phiếu giảm giá đang áp dụng</h2>
                <p>Mã ưu đãi nổi bật dành cho khách đặt phòng trên TravelMate.</p>
              </div>
            </div>

            <div className="voucher-grid">
              {publicVouchers.map((v, idx) => {
                const bgClass = idx % 3 === 0 ? 'bg-sky' : idx % 3 === 1 ? 'bg-amber' : 'bg-emerald';
                return (
                  <div className="voucher-card" key={v.id}>
                    <div className={`v-circle opacity-10 ${bgClass}`} />
                    <div className="v-meta">
                      <div className={`v-icon ${bgClass}`}>
                        <i className="fa-solid fa-ticket" />
                      </div>
                      <div className="v-info">
                        <h3>Giảm {formatVoucherVal(v)}</h3>
                        <p>{v.name}</p>
                      </div>
                    </div>
                    <div className="v-note">{v.description}</div>
                    <div className="v-divider" />
                    <div className="v-action">
                      <span className="v-code">{v.code}</span>
                      <button type="button" className="copy-btn" onClick={() => copyCode(v.code)}>
                        {copiedCode === v.code ? 'Đã copy!' : 'Copy'}
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </section>
      )}

      <section className="destinations-section">
        <div className="container">
          <div className="section-header dest-header center">
            <div className="header-icon bg-sky-light text-sky mx-auto mb-4"><i className="fa-solid fa-map" /></div>
            <h2>ĐIỂM ĐẾN YÊU THÍCH</h2>
            <p>Chọn một điểm đến để tìm nơi lưu trú phù hợp và xem gợi ý du lịch liên quan.</p>
          </div>

          <div className="destinations-tabs">
            <button type="button" className={`dest-tab${activeRegion === 'north' ? ' active' : ''}`} onClick={() => setActiveRegion('north')}>Miền Bắc</button>
            <button type="button" className={`dest-tab${activeRegion === 'central' ? ' active' : ''}`} onClick={() => setActiveRegion('central')}>Miền Trung</button>
            <button type="button" className={`dest-tab${activeRegion === 'south' ? ' active' : ''}`} onClick={() => setActiveRegion('south')}>Miền Nam</button>
          </div>

          <div className="dest-panel active">
            {regionList.length === 0 ? (
              <div className="dest-empty">Đang tải điểm đến...</div>
            ) : (
              <div className={`dest-grid dest-grid-${activeRegion}`}>
                {regionList.map((d, idx) => {
                  let extraClass = '';
                  if (activeRegion === 'north') {
                    extraClass = idx === 0 ? ' span-2 row-2' : idx === 6 ? ' span-2' : '';
                  } else if (activeRegion === 'central') {
                    extraClass = idx === 1 ? ' row-2' : idx === 5 ? ' span-2' : '';
                  } else {
                    extraClass = idx === 2 ? ' span-2 row-2' : idx > 4 ? ' span-2' : '';
                  }
                  return (
                    <Link
                      key={d.id}
                      to={`/accommodations?type=HOTEL&keyword=${encodeURIComponent(d.name)}`}
                      className={`dest-item di-animate${extraClass}`}
                      title={d.shortDescription}
                    >
                      <img src={resolveAssetUrl(d.imageUrl || '/assets/images/resort.jpg')} alt={d.name} />
                      <div className="dest-overlay" />
                      <div className="dest-content">
                        <h3>{d.name}</h3>
                        <div className="dest-icon"><i className="fa-solid fa-arrow-right" /></div>
                      </div>
                    </Link>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      </section>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
