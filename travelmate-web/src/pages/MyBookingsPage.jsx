import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch, formatVnd } from '../api/client';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

const STATUS_TABS = [
  { key: 'ALL', label: 'Tất cả' },
  { key: 'PENDING_PAYMENT', label: 'Chờ thanh toán' },
  { key: 'CONFIRMED', label: 'Đã xác nhận' },
  { key: 'CHECKED_IN', label: 'Đang lưu trú' },
  { key: 'COMPLETED', label: 'Hoàn thành' },
  { key: 'CANCELLED', label: 'Đã hủy' },
];

export default function MyBookingsPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [bookings, setBookings] = useState([]);
  const [tripOrders, setTripOrders] = useState([]);
  const [orderTypeTab, setOrderTypeTab] = useState('stays');
  const [activeTab, setActiveTab] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // Review modal state
  const [reviewBooking, setReviewBooking] = useState(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);

  const loadBookings = () => {
    if (!user) {
      setLoading(false);
      return;
    }
    setLoading(true);
    Promise.all([
      apiFetch('/api/v1/bookings?includeTripStays=false'),
      apiFetch('/api/v1/trip-orders').catch(() => []),
    ])
      .then(([stayList, tripList]) => {
        setBookings(Array.isArray(stayList) ? stayList : []);
        setTripOrders(Array.isArray(tripList) ? tripList : []);
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    loadBookings();
  }, [user]);

  const handleCancel = async (id) => {
    setError('');
    setSuccess('');
    try {
      await apiFetch(`/api/v1/bookings/${id}/cancel`, { method: 'POST' });
      setSuccess('Đã hủy đơn đặt phòng thành công.');
      loadBookings();
    } catch (err) {
      setError(err.message);
    }
  };

  const handlePayNow = async (id) => {
    setError('');
    try {
      const data = await apiFetch(`/api/v1/payments/vnpay-url/${id}`);
      if (data?.paymentUrl) {
        window.location.href = data.paymentUrl;
      }
    } catch (err) {
      setError(err.message);
    }
  };

  const handleRebook = async (id) => {
    setError('');
    try {
      const draft = await apiFetch(`/api/v1/bookings/${id}/rebook`, { method: 'POST' });
      const params = new URLSearchParams({
        roomId: String(draft.roomId),
        checkIn: draft.checkIn,
        checkOut: draft.checkOut,
        adults: String(draft.adults),
        children: String(draft.children),
        rooms: String(draft.rooms),
      });
      if (Array.isArray(draft.childrenAges)) {
        draft.childrenAges.forEach((age) => params.append('childrenAges', String(age)));
      }
      navigate(`/booking?${params.toString()}`);
    } catch (err) {
      setError(err.message);
    }
  };

  const submitReview = async (e) => {
    e.preventDefault();
    if (!reviewBooking) return;
    setSubmittingReview(true);
    setError('');
    try {
      await apiFetch(`/api/v1/bookings/${reviewBooking.id}/review`, {
        method: 'POST',
        body: JSON.stringify({ rating, comment }),
      });
      setSuccess('Cảm ơn bạn đã gửi đánh giá!');
      setReviewBooking(null);
      setComment('');
      loadBookings();
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmittingReview(false);
    }
  };

  const filtered = activeTab === 'ALL'
    ? bookings
    : bookings.filter((b) => b.bookingStatus === activeTab);

  const statusBadgeClass = (s) => ({
    PENDING_PAYMENT: 'status-pending',
    PENDING_ADMIN_APPROVAL: 'status-pending',
    CONFIRMED: 'status-confirmed',
    CHECKED_IN: 'status-checkedin',
    NO_SHOW: 'status-noshow',
    CANCELLED: 'status-cancelled',
    COMPLETED: 'status-completed',
  }[s] || 'status-pending');

  if (!user) {
    return (
      <div style={{ background: '#f1f5f9', minHeight: '100vh' }}>
        <Header staticHeader={true} activeMenu="bookings" />
        <div className="mb-main">
          <div className="mb-empty">
            <i className="fa-solid fa-suitcase-rolling" />
            <h3>Vui lòng đăng nhập</h3>
            <p>Đăng nhập để xem lịch sử đặt phòng và thanh toán của bạn.</p>
            <Link to="/login">Đăng nhập ngay</Link>
          </div>
        </div>
        <Footer />
      </div>
    );
  }

  return (
    <div style={{ background: '#f1f5f9', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="bookings" />

      <main className="mb-main">
        <div className="mb-header">
          <h1>Đơn đặt của tôi</h1>
          <p>Quản lý lịch sử đặt phòng, Tour du lịch, thanh toán VNPAY và đánh giá.</p>
        </div>

        <div className="mb-type-switcher">
          <button type="button" className={`mb-type-btn${orderTypeTab === 'stays' ? ' is-active' : ''}`} onClick={() => setOrderTypeTab('stays')}>
            <span>Lưu trú</span> <span className="mb-type-count">{bookings.length}</span>
          </button>
          <button type="button" className={`mb-type-btn${orderTypeTab === 'tours' ? ' is-active' : ''}`} onClick={() => setOrderTypeTab('tours')}>
            <span>Tour &amp; Combo</span> <span className="mb-type-count">{tripOrders.length}</span>
          </button>
        </div>

        {success && <div className="mb-alert mb-alert-success">{success}</div>}
        {error && <div className="mb-alert mb-alert-error">{error}</div>}

        {orderTypeTab === 'tours' ? (
          tripOrders.length === 0 ? (
            <div className="mb-empty">
              <h3>Chưa có đơn Tour &amp; Combo nào</h3>
              <Link to="/tours">Khám phá Tour du lịch</Link>
            </div>
          ) : (
            tripOrders.map((to) => (
              <div className="mb-card" key={to.id}>
                <div>
                  <div className="mb-code">{to.tripCode}</div>
                  <div className="mb-hotel">{to.primaryTourName}</div>
                  <div className="mb-room">{to.primaryTourDurationLabel}</div>
                  <div className="mb-detail-grid">
                    <div className="mb-detail-item">
                      <i className="fa-solid fa-user-group" />
                      <span>
                        {to.adults || 0} người lớn
                        {to.children > 0 ? `, ${to.children} trẻ em` : ''}
                        {to.infants > 0 ? `, ${to.infants} trẻ nhỏ` : ''}
                      </span>
                    </div>
                  </div>
                </div>
                <div className="mb-right">
                  <div className="mb-badge-row">
                    <span className="mb-status status-confirmed">{to.orderStatus}</span>
                  </div>
                  <div className="mb-amount">{formatVnd(to.totalAmount)}</div>
                  <div className="mb-action-row">
                    <Link to={`/trip-orders/${to.id}`} className="mb-rebook-btn">Chi tiết</Link>
                  </div>
                </div>
              </div>
            ))
          )
        ) : (
        <>

        <div className="mb-filter-tabs">
          {STATUS_TABS.map((t) => {
            const count = t.key === 'ALL'
              ? bookings.length
              : bookings.filter((b) => b.bookingStatus === t.key).length;
            return (
              <button
                key={t.key}
                type="button"
                className={`mb-tab${activeTab === t.key ? ' active' : ''}`}
                onClick={() => setActiveTab(t.key)}
              >
                {t.label} <span className="tab-count">{count}</span>
              </button>
            );
          })}
        </div>

        {loading ? (
          <div style={{ padding: 48, textAlign: 'center', color: '#64748b' }}>Đang tải danh sách đặt chỗ...</div>
        ) : filtered.length === 0 ? (
          <div className="mb-empty">
            <i className="fa-solid fa-suitcase-rolling" />
            <h3>Chưa có đơn đặt phòng nào</h3>
            <p>Hãy khám phá hàng trăm khách sạn, resort và homestay tuyệt đẹp trên TravelMate.</p>
            <Link to="/accommodations">Tìm nơi lưu trú ngay</Link>
          </div>
        ) : (
          filtered.map((b) => (
            <div className="mb-card" key={b.id}>
              <div>
                <div className="mb-code">{b.bookingCode}</div>
                <div className="mb-hotel">{b.accommodationNameSnapshot || b.accommodationName}</div>
                <div className="mb-room">{b.roomNameSnapshot || b.roomName}</div>
                <div className="mb-detail-grid">
                  <div className="mb-detail-item">
                    <i className="fa-regular fa-calendar" />
                    <span>{b.checkIn} → {b.checkOut}</span>
                  </div>
                  <div className="mb-detail-item">
                    <i className="fa-solid fa-door-open" />
                    <span>
                      {b.roomQuantity} phòng
                      {b.requestedExtraBeds > 0 ? ` (${b.requestedExtraBeds} giường phụ)` : ''}
                    </span>
                  </div>
                  <div className="mb-detail-item">
                    <i className="fa-solid fa-user-group" />
                    <span>
                      {b.adults} người lớn
                      {b.children > 0 ? `, ${b.children} trẻ em` : ''}
                      {b.infants > 0 ? `, ${b.infants} trẻ nhỏ` : ''}
                    </span>
                  </div>
                </div>
                {b.pricingPolicySummarySnapshot && (
                  <div style={{ marginTop: 6, fontSize: '0.76rem', color: '#0F3D75' }}>
                    {b.pricingPolicySummarySnapshot}
                  </div>
                )}
              </div>

              <div className="mb-right">
                <div className="mb-badge-row">
                  <span className={`mb-status ${statusBadgeClass(b.bookingStatus)}`}>{b.bookingStatus}</span>
                  <span className={`mb-payment-badge${b.paymentOption === 'DEPOSIT_30' ? ' mb-payment-badge-deposit' : ''}`}>
                    {b.paymentOption === 'DEPOSIT_30' ? 'Cọc 30%' : 'Thanh toán 100%'}
                  </span>
                </div>

                <div className="mb-amount-row">
                  <div className="mb-amount">{formatVnd(b.totalAmount)}</div>
                  <div className="mb-amount-sub">Đã trả online: {formatVnd(b.paidAmount)}</div>
                  {Number(b.remainingAmount) > 0 && (
                    <div className="mb-remaining">Còn lại tại cơ sở: {formatVnd(b.remainingAmount)}</div>
                  )}
                </div>

                <div className="mb-action-row">
                  {b.bookingStatus === 'PENDING_PAYMENT' && (
                    <button type="button" className="mb-pay-btn" onClick={() => handlePayNow(b.id)}>
                      <i className="fa-solid fa-credit-card" /> Thanh toán VNPAY
                    </button>
                  )}
                  {(b.bookingStatus === 'PENDING_PAYMENT' || b.bookingStatus === 'CONFIRMED') && (
                    <button type="button" className="mb-cancel-btn" onClick={() => handleCancel(b.id)}>
                      <i className="fa-solid fa-xmark" /> Hủy đơn
                    </button>
                  )}
                  {b.bookingStatus === 'COMPLETED' && !b.reviewed && (
                    <button type="button" className="mb-review-btn" onClick={() => setReviewBooking(b)}>
                      <i className="fa-solid fa-star" /> Đánh giá
                    </button>
                  )}
                  {b.reviewed && (
                    <span className="mb-reviewed-badge"><i className="fa-solid fa-check" /> Đã đánh giá</span>
                  )}
                  {(b.bookingStatus === 'CANCELLED' || b.bookingStatus === 'NO_SHOW') && (
                    <button type="button" className="mb-rebook-btn" onClick={() => handleRebook(b.id)}>
                      <i className="fa-solid fa-rotate-right" /> Đặt lại
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))
        )}
        </>
        )}
      </main>

      {reviewBooking && (
        <div
          className="pdm-overlay show"
          style={{ display: 'flex' }}
          onClick={() => setReviewBooking(null)}
        >
          <div className="pdm-box" style={{ maxWidth: 480, padding: 28 }} onClick={(e) => e.stopPropagation()}>
            <h3 style={{ margin: '0 0 8px' }}>Đánh giá {reviewBooking.accommodationName}</h3>
            <p style={{ margin: '0 0 16px', fontSize: '0.85rem', color: '#64748b' }}>
              Mã đơn: {reviewBooking.bookingCode}
            </p>
            <form onSubmit={submitReview}>
              <div style={{ display: 'flex', gap: 8, marginBottom: 16 }}>
                {[1, 2, 3, 4, 5].map((star) => (
                  <button
                    key={star}
                    type="button"
                    onClick={() => setRating(star)}
                    style={{
                      fontSize: '1.5rem',
                      background: 'none',
                      color: star <= rating ? '#f59e0b' : '#cbd5e1',
                    }}
                  >
                    <i className="fa-solid fa-star" />
                  </button>
                ))}
              </div>
              <textarea
                className="pf-input"
                rows={4}
                required
                placeholder="Chia sẻ trải nghiệm của bạn tại nơi lưu trú..."
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                style={{ marginBottom: 16 }}
              />
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
                <button type="button" className="pf-btn-ghost" onClick={() => setReviewBooking(null)}>Đóng</button>
                <button type="submit" className="pf-btn-primary" disabled={submittingReview}>
                  {submittingReview ? 'Đang gửi...' : 'Gửi đánh giá'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
