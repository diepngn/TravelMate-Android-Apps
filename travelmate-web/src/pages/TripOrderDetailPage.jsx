import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { apiFetch } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';

function fmtVnd(v) {
  return `${Math.round(Number(v || 0)).toLocaleString('vi-VN')} đ`;
}

export default function TripOrderDetailPage() {
  const { id } = useParams();
  const [order, setOrder] = useState(null);
  const [error, setError] = useState('');
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');

  const loadOrder = () => {
    apiFetch(`/api/v1/trip-orders/${id}`)
      .then(setOrder)
      .catch((err) => setError(err.message));
  };

  useEffect(() => {
    loadOrder();
  }, [id]);

  const handlePay = async () => {
    try {
      const payload = await apiFetch(`/api/v1/trip-orders/${id}/vnpay-url`);
      if (payload?.paymentUrl) window.location.href = payload.paymentUrl;
    } catch (err) {
      setError(err.message);
    }
  };

  const handleCancel = async () => {
    if (!window.confirm('Xác nhận hủy đơn du lịch này?')) return;
    try {
      const updated = await apiFetch(`/api/v1/trip-orders/${id}/cancel`, { method: 'POST' });
      setOrder(updated);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleReview = async (e) => {
    e.preventDefault();
    try {
      await apiFetch(`/api/v1/trip-orders/${id}/review`, {
        method: 'POST',
        body: JSON.stringify({ rating, comment }),
      });
      loadOrder();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div style={{ background: '#F5F7FA', minHeight: '100vh', color: '#142438' }}>
      <Header staticHeader={true} activeMenu="bookings" />
      <main className="tm-wrap" style={{ padding: '28px 20px 64px' }}>
        <div style={{ marginBottom: 14 }}>
          <Link to="/my-bookings?tab=tours" style={{ color: '#086BB8', fontWeight: 700, textDecoration: 'none' }}>← Đơn đặt của tôi</Link>
        </div>
        {error && <div style={{ padding: 12, background: '#FEF2F2', color: '#DC2626', borderRadius: 10, marginBottom: 14 }}>{error}</div>}
        {!order ? (
          <div style={{ padding: 40, textAlign: 'center' }}>Đang tải chi tiết đơn...</div>
        ) : (
          <div className="tour-detail-layout">
            <div>
              <section className="tour-panel">
                <h1>{order.tourBookings?.[0]?.tourName || order.tripCode}</h1>
                <p>Mã đơn: <strong>{order.tripCode}</strong> — Trạng thái: <strong>{order.orderStatus}</strong></p>
                {order.tourBookings?.[0] && (
                  <div style={{ display: 'grid', gap: 6, marginBottom: 12, padding: 12, background: '#F8FAFC', borderRadius: 10, fontSize: '0.86rem' }}>
                    <div>
                      Hành khách: <strong>{order.tourBookings[0].adults || 0} người lớn</strong>
                      {order.tourBookings[0].children > 0 ? `, ${order.tourBookings[0].children} trẻ em` : ''}
                      {order.tourBookings[0].infants > 0 ? `, ${order.tourBookings[0].infants} trẻ nhỏ` : ''}
                    </div>
                    {order.tourBookings[0].pricingPolicySummary && (
                      <div style={{ color: '#0F3D75', fontWeight: 600 }}>{order.tourBookings[0].pricingPolicySummary}</div>
                    )}
                    <div style={{ display: 'flex', flexWrap: 'wrap', gap: 14, color: '#475569' }}>
                      <span>Người lớn: <strong>{fmtVnd(order.tourBookings[0].adultSubtotal)}</strong></span>
                      {order.tourBookings[0].children > 0 && (
                        <span>Trẻ em: <strong>{fmtVnd(order.tourBookings[0].childSubtotal)}</strong></span>
                      )}
                      {order.tourBookings[0].infants > 0 && (
                        <span>Trẻ nhỏ: <strong>{Number(order.tourBookings[0].infantSubtotal || 0) === 0 ? 'Miễn phí' : fmtVnd(order.tourBookings[0].infantSubtotal)}</strong></span>
                      )}
                    </div>
                  </div>
                )}
                <div style={{ display: 'flex', gap: 10 }}>
                  {order.orderStatus === 'PENDING_PAYMENT' && (
                    <button type="button" className="tm-btn tm-btn--primary" onClick={handlePay}>Thanh toán VNPAY</button>
                  )}
                  {order.canCancel && (
                    <button type="button" className="tm-btn tm-btn--danger-outline" onClick={handleCancel}>Hủy đơn</button>
                  )}
                </div>
              </section>

              {order.roomBookings?.length > 0 && (
                <section className="tour-panel">
                  <h2 className="tour-panel__title">Chặng lưu trú</h2>
                  {order.roomBookings.map((rb) => (
                    <div key={rb.bookingId} style={{ padding: 12, border: '1px solid #E2E8F0', borderRadius: 10, marginBottom: 8 }}>
                      <strong>{rb.accommodationName} — {rb.roomName}</strong>
                      <div style={{ fontSize: '0.84rem', color: '#64748B', marginTop: 4 }}>
                        {rb.checkIn} → {rb.checkOut} · {rb.roomQuantity} phòng
                        {rb.extraBedCountSnapshot > 0 ? ` · ${rb.extraBedCountSnapshot} giường phụ` : ''}
                      </div>
                      {(Number(rb.extraAdultFeeSnapshot || 0) > 0 || Number(rb.childSurchargeSnapshot || 0) > 0 || Number(rb.extraBedFeeSnapshot || 0) > 0) && (
                        <div style={{ fontSize: '0.8rem', color: '#0F3D75', marginTop: 4 }}>
                          Phụ thu: người lớn {fmtVnd(rb.extraAdultFeeSnapshot)} · trẻ em {fmtVnd(rb.childSurchargeSnapshot)} · giường phụ {fmtVnd(rb.extraBedFeeSnapshot)}
                        </div>
                      )}
                      {rb.pricingPolicySummary && (
                        <div style={{ fontSize: '0.78rem', color: '#475569', marginTop: 4 }}>{rb.pricingPolicySummary}</div>
                      )}
                    </div>
                  ))}
                </section>
              )}

              {order.canReview && (
                <section className="tour-panel">
                  <h2 className="tour-panel__title">Đánh giá Tour</h2>
                  <form onSubmit={handleReview} style={{ display: 'grid', gap: 10 }}>
                    <select value={rating} onChange={(e) => setRating(Number(e.target.value))}>
                      {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} ★</option>)}
                    </select>
                    <textarea value={comment} onChange={(e) => setComment(e.target.value)} required placeholder="Nhận xét của bạn..." />
                    <button type="submit" className="tm-btn tm-btn--primary">Gửi đánh giá</button>
                  </form>
                </section>
              )}
            </div>

            <aside className="tour-sticky-sidebar">
              <div className="tour-panel">
                <h3 className="tour-panel__title">Tài chính</h3>
                <div className="price-row-split"><span>Tổng đơn</span><strong>{fmtVnd(order.totalAmount)}</strong></div>
                <div className="price-row-split"><span>Đã thanh toán</span><strong>{fmtVnd(order.paidAmount)}</strong></div>
              </div>
            </aside>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
