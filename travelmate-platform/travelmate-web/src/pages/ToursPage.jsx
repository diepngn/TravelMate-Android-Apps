import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiFetch, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

function fmtVnd(v) {
  return `${Math.round(Number(v || 0)).toLocaleString('vi-VN')} đ`;
}

export default function ToursPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [tours, setTours] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);

  const keyword = searchParams.get('keyword') || '';
  const destination = searchParams.get('destination') || '';
  const departureLocation = searchParams.get('departureLocation') || '';
  const tourType = searchParams.get('tourType') || '';
  const categoryCode = searchParams.get('categoryCode') || '';
  const departureDate = searchParams.get('departureDate') || '';
  const guests = searchParams.get('guests') || '';
  const maxPrice = searchParams.get('maxPrice') || '';
  const sortBy = searchParams.get('sortBy') || 'FEATURED';
  const adultsParam = searchParams.get('adults');
  const childrenParam = searchParams.get('children');
  const childAgesParams = searchParams.getAll('childrenAges');

  const buildTourDetailUrl = (tourId) => {
    const q = new URLSearchParams();
    if (adultsParam) q.set('adults', adultsParam);
    if (childrenParam) q.set('children', childrenParam);
    childAgesParams.forEach((a) => q.append('childrenAges', a));
    const qs = q.toString();
    return qs ? `/tours/${tourId}?${qs}` : `/tours/${tourId}`;
  };

  const [kwInput, setKwInput] = useState(keyword || destination);

  useEffect(() => {
    apiFetch('/api/v1/tours/categories').then(setCategories).catch(() => {});
  }, []);

  useEffect(() => {
    const qs = new URLSearchParams();
    if (keyword) qs.set('keyword', keyword);
    if (destination) qs.set('destination', destination);
    if (departureLocation) qs.set('departureLocation', departureLocation);
    if (tourType) qs.set('tourType', tourType);
    if (categoryCode) qs.set('categoryCode', categoryCode);
    if (departureDate) qs.set('departureDate', departureDate);
    if (guests) qs.set('guests', guests);
    if (maxPrice) qs.set('maxPrice', maxPrice);
    if (sortBy) qs.set('sortBy', sortBy);

    setLoading(true);
    apiFetch(`/api/v1/tours?${qs.toString()}`)
      .then((list) => setTours(Array.isArray(list) ? list : []))
      .catch(() => setTours([]))
      .finally(() => setLoading(false));
  }, [keyword, destination, departureLocation, tourType, categoryCode, departureDate, guests, maxPrice, sortBy]);

  const updateParam = (patch) => {
    const next = new URLSearchParams(searchParams);
    Object.entries(patch).forEach(([k, v]) => {
      if (v) next.set(k, v);
      else next.delete(k);
    });
    setSearchParams(next);
  };

  return (
    <div style={{ background: '#F5F7FA', minHeight: '100vh', color: '#142438' }}>
      <Header staticHeader={true} activeMenu="tours" />

      <section className="tour-catalog-hero tour-catalog-hero--photo">
        <div
          className="tour-hero-bg"
          style={{ backgroundImage: 'url(/media/banners/demo/tours-hero-bay.jpg)' }}
        />
        <div className="tour-hero-overlay" />
        <div className="tour-hero-bottom" />
        <div className="tm-wrap tour-catalog-hero__inner">
          <div className="tm-breadcrumb">
            <Link to="/">Trang chủ</Link>
            <span>/</span>
            <span>Tour du lịch</span>
          </div>
          <h1>Tour du lịch &amp; Combo trải nghiệm</h1>
          <p>Lịch khởi hành thực tế và đồng bộ lưu trú trực tiếp từ TravelMate.</p>
        </div>
      </section>

      <main className="tm-wrap" style={{ paddingBottom: 56 }}>
        <form
          className="tour-filter-shell"
          onSubmit={(e) => {
            e.preventDefault();
            updateParam({ keyword: kwInput.trim(), destination: '' });
          }}
        >
          <div className="tour-filter-grid">
            <div className="tour-filter-field">
              <label>Từ khóa hoặc điểm đến</label>
              <input
                type="text"
                value={kwInput}
                onChange={(e) => setKwInput(e.target.value)}
                placeholder="Đà Lạt, Nha Trang, Phú Quốc..."
              />
            </div>
            <div className="tour-filter-field">
              <label>Loại hình Tour</label>
              <select value={tourType} onChange={(e) => updateParam({ tourType: e.target.value })}>
                <option value="">Tất cả loại hình</option>
                <option value="DAY_TOUR">Tour trong ngày</option>
                <option value="MULTI_DAY_STAY">Tour nhiều ngày</option>
                <option value="COMBO_TOUR_STAY">Combo Tour &amp; Lưu trú</option>
              </select>
            </div>
            <div className="tour-filter-field">
              <label>Ngày khởi hành từ</label>
              <input type="date" value={departureDate} onChange={(e) => updateParam({ departureDate: e.target.value })} />
            </div>
            <div className="tour-filter-field">
              <label>Số khách tối thiểu</label>
              <input
                type="number"
                min="1"
                value={guests}
                onChange={(e) => updateParam({ guests: e.target.value })}
                placeholder="VD: 2"
              />
            </div>
            <div className="tour-filter-field">
              <label>Sắp xếp</label>
              <select value={sortBy} onChange={(e) => updateParam({ sortBy: e.target.value })}>
                <option value="FEATURED">Nổi bật nhất</option>
                <option value="NEXT_DEPARTURE_ASC">Khởi hành sớm nhất</option>
                <option value="PRICE_ASC">Giá tăng dần</option>
                <option value="PRICE_DESC">Giá giảm dần</option>
              </select>
            </div>
            <button type="submit" className="tm-btn tm-btn--primary">Tìm Tour</button>
          </div>

          {categories.length > 0 && (
            <div className="tour-chips-row">
              <button
                type="button"
                className={`tour-chip${!categoryCode ? ' is-active' : ''}`}
                onClick={() => updateParam({ categoryCode: '' })}
              >
                Tất cả danh mục
              </button>
              {categories.filter((c) => c.tourCount > 0).map((c) => (
                <button
                  key={c.id}
                  type="button"
                  className={`tour-chip${categoryCode === c.code ? ' is-active' : ''}`}
                  onClick={() => updateParam({ categoryCode: categoryCode === c.code ? '' : c.code })}
                >
                  {c.name}
                </button>
              ))}
            </div>
          )}
        </form>

        {loading ? (
          <div style={{ padding: 48, textAlign: 'center', color: '#64748B' }}>Đang tải danh sách Tour...</div>
        ) : tours.length === 0 ? (
          <div className="tour-panel" style={{ textAlign: 'center', padding: 36 }}>
            <h3>Không tìm thấy Tour phù hợp</h3>
            <button type="button" className="tm-btn tm-btn--primary" onClick={() => { setKwInput(''); setSearchParams({}); }}>
              Xem toàn bộ Tour
            </button>
          </div>
        ) : (
          <div className="tour-grid">
            {tours.map((t) => (
              <article className="tour-card" key={t.id}>
                <Link className="tour-card__media" to={buildTourDetailUrl(t.id)}>
                  <img src={resolveAssetUrl(t.thumbnailUrl)} alt={t.name} />
                  <div className="tour-card__top-badges">
                    <span className="tm-badge tm-badge--dark">{t.tourTypeLabel}</span>
                    {t.availableDeparturesCount > 0 ? (
                      <span className="tm-badge tm-badge--success">Còn {t.totalRemainingSlots} suất</span>
                    ) : (
                      <span className="tm-badge tm-badge--danger">Hết chỗ</span>
                    )}
                  </div>
                </Link>
                <div className="tour-card__body">
                  <h2 className="tour-card__title">
                    <Link to={buildTourDetailUrl(t.id)}>{t.name}</Link>
                  </h2>
                  <div className="tour-card__facts">
                    <div className="tour-card__fact">
                      <i className="fa-solid fa-location-dot" />
                      <span>Khởi hành: {t.departureLocation || 'Đang cập nhật'}</span>
                    </div>
                    <div className="tour-card__fact">
                      <i className="fa-regular fa-clock" />
                      <span>Thời lượng: {t.durationLabel}</span>
                    </div>
                  </div>
                  <div className="tour-card__footer">
                    <div>
                      <div className="tour-card__price-label">Giá người lớn từ</div>
                      <div className="tour-card__price-val tm-vnd">{fmtVnd(t.startingAdultPrice)}</div>
                    </div>
                    <Link to={buildTourDetailUrl(t.id)} className="tm-btn tm-btn--primary tm-btn--sm">
                      Xem chi tiết
                    </Link>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </main>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
