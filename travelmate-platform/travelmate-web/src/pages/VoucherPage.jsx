import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch, formatVnd } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

const COVER_IMAGES = [
  '/assets/images/travel-posts/da-lat-guide.jpg',
  '/assets/images/accommodations/catalog/resort-exterior.jpg',
  '/assets/images/travel-posts/phu-quoc-guide.jpg',
  '/assets/images/travel-posts/nha-trang-guide.jpg',
];

export default function VoucherPage() {
  const [vouchers, setVouchers] = useState([]);
  const [copied, setCopied] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    apiFetch('/api/v1/vouchers')
      .then(setVouchers)
      .finally(() => setLoading(false));
  }, []);

  const copyCode = (code) => {
    navigator.clipboard?.writeText(code);
    setCopied(code);
    setTimeout(() => setCopied(''), 1800);
  };

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="voucher" />

      <section className="travel-hero">
        <div className="travel-hero-bg" style={{ backgroundImage: "url('/assets/images/site/vouchers/voucher-hero.jpg')" }} />
        <div className="travel-hero-overlay" />
        <div className="container travel-hero-content">
          <h1 className="travel-title-left">KHÁM PHÁ ƯU ĐÃI &amp;</h1>
          <h1 className="travel-title-right"><span className="text-gradient">KHO VOUCHER</span></h1>
          <p className="travel-hero-desc">
            Theo dõi các chương trình khuyến mãi hấp dẫn và lên kế hoạch tiết kiệm cho chuyến đi tiếp theo của bạn.
          </p>
        </div>
        <div className="travel-hero-bottom" />
      </section>

      <section className="campaign-section">
        <div className="container">
          <div className="campaign-header">
            <h2><i className="fa-solid fa-bullhorn text-sky" /> Chiến Dịch Ưu Đãi Đặc Biệt</h2>
            <span style={{ fontSize: 13, color: '#64748b' }}>{vouchers.length} ưu đãi đang hoạt động</span>
          </div>

          {loading ? (
            <p>Đang tải kho voucher...</p>
          ) : vouchers.length === 0 ? (
            <div className="campaign-empty">
              <i className="fa-solid fa-ticket" />
              <p>Hiện chưa có voucher nào đang mở.</p>
            </div>
          ) : (
            <div className="campaign-grid">
              {vouchers.map((v, idx) => (
                <div className="campaign-card" key={v.id}>
                  <div
                    className="campaign-card-img"
                    style={{ backgroundImage: `url('${COVER_IMAGES[idx % COVER_IMAGES.length]}')` }}
                  >
                    <span className="campaign-card-badge">
                      Giảm {v.discountType === 'PERCENT' ? `${v.discountValue}%` : `${Number(v.discountValue).toLocaleString('vi-VN')}đ`}
                    </span>
                  </div>

                  <div className="campaign-card-body">
                    <div className="campaign-card-title">{v.name || 'Ưu Đãi TravelMate'}</div>
                    <div className="campaign-card-details">
                      <div className="campaign-card-details-col">
                        Thời gian
                        <strong>{v.startDate || 'Hôm nay'} – {v.endDate || 'Không hết hạn'}</strong>
                      </div>
                      <div className="campaign-card-details-col">
                        Đơn tối thiểu
                        <strong>{v.minOrderAmount ? formatVnd(v.minOrderAmount) : '0đ'}</strong>
                      </div>
                    </div>
                    <p style={{ fontSize: '0.84rem', color: '#64748b', margin: '10px 0' }}>{v.description}</p>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 'auto', paddingTop: 12 }}>
                      <button type="button" className="voucher-code-chip" onClick={() => copyCode(v.code)}>
                        {copied === v.code ? 'ĐÃ COPY!' : v.code}
                      </button>
                      <Link to="/accommodations" style={{ fontSize: '0.84rem', fontWeight: 700, color: '#2563eb' }}>
                        Đặt phòng ngay →
                      </Link>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </section>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
