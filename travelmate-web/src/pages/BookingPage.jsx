import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { apiFetch, formatDateInput, formatVnd, resolveAssetUrl } from '../api/client';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';

export default function BookingPage() {
  const [searchParams] = useSearchParams();
  const { user } = useAuth();
  const navigate = useNavigate();

  const roomId = Number(searchParams.get('roomId') || 0);
  const roomName = searchParams.get('roomName') || 'Phòng lưu trú';
  const accommodationName = searchParams.get('accommodationName') || 'TravelMate';
  const accommodationAddress = searchParams.get('accommodationAddress') || '';
  const accommodationCity = searchParams.get('accommodationCity') || '';
  const accommodationThumbnail = searchParams.get('accommodationThumbnail') || '';
  const pricePerNight = Number(searchParams.get('pricePerNight') || 0);

  const initialChildren = Math.max(0, Number(searchParams.get('children') || 0));
  const initialChildAges = (() => {
    const parsed = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (parsed.length < initialChildren) parsed.push(6);
    return parsed.slice(0, initialChildren);
  })();

  const [form, setForm] = useState({
    checkIn: searchParams.get('checkIn') || formatDateInput(1),
    checkOut: searchParams.get('checkOut') || formatDateInput(2),
    adults: Math.max(1, Number(searchParams.get('adults') || 2)),
    children: initialChildren,
    roomQuantity: Math.max(1, Number(searchParams.get('rooms') || 1)),
    extraBedCount: 0,
    paymentOption: 'DEPOSIT_30',
    customerName: user?.fullName || '',
    customerPhone: user?.phone || '',
    customerEmail: user?.email || '',
    voucherCode: '',
  });
  const [childrenAges, setChildrenAges] = useState(initialChildAges);
  const [quote, setQuote] = useState(null);
  const [quoteLoading, setQuoteLoading] = useState(false);
  const [quoteRefreshTick, setQuoteRefreshTick] = useState(0);
  const [voucherResult, setVoucherResult] = useState(null);
  const [voucherLoading, setVoucherLoading] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const nights = quote?.nights || (() => {
    if (!form.checkIn || !form.checkOut) return 1;
    const diff = (new Date(form.checkOut) - new Date(form.checkIn)) / (1000 * 60 * 60 * 24);
    return Math.max(1, Math.round(diff));
  })();
  const fallbackBaseTotal = pricePerNight * nights * Number(form.roomQuantity || 1);
  const roomBaseSubtotal = quote?.roomBaseSubtotal ?? fallbackBaseTotal;
  const extraAdultFeeSubtotal = Number(quote?.extraAdultFeeSubtotal || 0);
  const childSurchargeSubtotal = Number(quote?.childSurchargeSubtotal || 0);
  const extraBedFeeSubtotal = Number(quote?.extraBedFeeSubtotal || 0);
  const baseTotal = quote?.totalBeforeDiscount ?? fallbackBaseTotal;
  const discountAmount = quote?.discountAmount ?? (voucherResult?.valid ? voucherResult.discountAmount : 0);
  const finalTotal = quote?.totalAmount ?? Math.max(0, baseTotal - discountAmount);
  const depositAmount = quote?.depositAmount ?? Math.min(finalTotal, Math.floor(baseTotal * 0.3));
  const payNow = quote?.paidAmount ?? (form.paymentOption === 'DEPOSIT_30' ? depositAmount : finalTotal);
  const depositAllowed = quote?.depositAllowed !== false;

  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleChildrenChange = (e) => {
    const cnt = Math.max(0, Math.min(10, Number(e.target.value || 0)));
    setForm((prev) => ({ ...prev, children: cnt }));
    setChildrenAges((prev) => {
      const next = prev.slice(0, cnt);
      while (next.length < cnt) next.push(6);
      return next;
    });
  };

  useEffect(() => {
    if (!roomId || !form.checkIn || !form.checkOut) return;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      setQuoteLoading(true);
      apiFetch('/api/v1/bookings/quote', {
        method: 'POST',
        signal: controller.signal,
        body: JSON.stringify({
          roomId,
          checkIn: form.checkIn,
          checkOut: form.checkOut,
          adults: Math.max(1, Number(form.adults || 1)),
          children: Math.max(0, Number(form.children || 0)),
          childrenAges: childrenAges.slice(0, Math.max(0, Number(form.children || 0))),
          roomQuantity: Math.max(1, Number(form.roomQuantity || 1)),
          extraBedCount: Math.max(0, Number(form.extraBedCount || 0)),
          paymentOption: form.paymentOption,
          voucherCode: voucherResult?.valid ? form.voucherCode.trim().toUpperCase() : null,
          requireExplicitAges: Number(form.children || 0) > 0,
        }),
      })
        .then((q) => {
          setQuote(q);
          if (q && q.depositAllowed === false && form.paymentOption === 'DEPOSIT_30') {
            setForm((prev) => ({ ...prev, paymentOption: 'FULL_PAYMENT' }));
          }
        })
        .catch(() => {})
        .finally(() => setQuoteLoading(false));
    }, 180);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [roomId, form.checkIn, form.checkOut, form.adults, form.children, form.roomQuantity, form.extraBedCount, form.paymentOption, voucherResult?.valid, form.voucherCode, childrenAges, quoteRefreshTick]);

  const handleCheckVoucher = async () => {
    const code = form.voucherCode.trim().toUpperCase();
    if (!code) {
      setVoucherResult(null);
      return;
    }
    setVoucherLoading(true);
    try {
      const res = await apiFetch(
        `/api/voucher/check?code=${encodeURIComponent(code)}&roomId=${roomId}&totalAmount=${baseTotal}`
      );
      setVoucherResult(res);
    } catch (err) {
      setVoucherResult({ valid: false, errorMsg: err.message });
    } finally {
      setVoucherLoading(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const res = await apiFetch('/api/v1/bookings', {
        method: 'POST',
        body: JSON.stringify({
          ...form,
          roomId,
          adults: Math.max(1, Number(form.adults)),
          children: Math.max(0, Number(form.children)),
          childrenAges: childrenAges.slice(0, Math.max(0, Number(form.children))),
          roomQuantity: Math.max(1, Number(form.roomQuantity)),
          extraBedCount: Math.max(0, Number(form.extraBedCount || 0)),
          voucherCode: voucherResult?.valid ? form.voucherCode.trim().toUpperCase() : null,
          expectedTotalAmount: quote?.totalAmount ?? null,
          quoteSignature: quote?.quoteSignature ?? null,
          requireExplicitAges: Number(form.children || 0) > 0,
        }),
      });
      if (res.vnpayUrl) {
        window.location.href = res.vnpayUrl;
        return;
      }
      navigate('/my-bookings');
    } catch (err) {
      setError(err.message);
      setQuoteRefreshTick((v) => v + 1);
    } finally {
      setSubmitting(false);
    }
  };

  if (!user) {
    return (
      <div>
        <Header staticHeader={true} activeMenu="hotels" />
        <div className="container" style={{ padding: '60px 20px' }}>
          <div className="bk-card" style={{ textAlign: 'center', maxWidth: 520, margin: '0 auto' }}>
            <h2>Vui lòng đăng nhập để đặt phòng</h2>
            <p style={{ color: '#64748b', margin: '10px 0 20px' }}>
              Bạn cần đăng nhập tài khoản khách hàng TravelMate để tiếp tục đặt phòng và thanh toán.
            </p>
            <Link to="/login" className="btn-choose-big">Đăng nhập ngay</Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div style={{ background: '#f1f5f9', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="hotels" />

      <div className="bk-main" style={{ maxWidth: 1120, margin: '36px auto', padding: '0 20px 80px' }}>
        <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0, 1.4fr) minmax(320px, 0.9fr)', gap: 24, alignItems: 'start' }}>
          <form onSubmit={handleSubmit} style={{ display: 'grid', gap: 20 }}>
            <div style={{ background: '#fff', borderRadius: 16, padding: 24, border: '1px solid #e2e8f0' }}>
              <h2 style={{ margin: '0 0 18px', fontSize: '1.15rem', fontWeight: 800 }}>
                <i className="fa-solid fa-user-check" style={{ color: '#2563eb', marginRight: 8 }} />
                Thông tin liên hệ &amp; lưu trú
              </h2>

              {error && <div className="mb-alert mb-alert-error">{error}</div>}

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14, marginBottom: 14 }}>
                <div>
                  <label className="pf-label">Ngày nhận phòng</label>
                  <input className="pf-input" type="date" required value={form.checkIn} onChange={update('checkIn')} />
                </div>
                <div>
                  <label className="pf-label">Ngày trả phòng</label>
                  <input className="pf-input" type="date" required value={form.checkOut} onChange={update('checkOut')} />
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 14, marginBottom: 14 }}>
                <div>
                  <label className="pf-label">Người lớn</label>
                  <input className="pf-input" type="number" min={1} max={20} required value={form.adults} onChange={update('adults')} />
                </div>
                <div>
                  <label className="pf-label">Trẻ em (0–17 tuổi)</label>
                  <input className="pf-input" type="number" min={0} max={10} required value={form.children} onChange={handleChildrenChange} />
                </div>
                <div>
                  <label className="pf-label">Số phòng</label>
                  <input className="pf-input" type="number" min={1} max={20} required value={form.roomQuantity} onChange={update('roomQuantity')} />
                </div>
              </div>

              {(Number(form.children) > 0 || quote?.childPolicy?.extraBedAvailable) && (
                <div style={{ background: '#F8FAFC', border: '1px solid #E2E8F0', borderRadius: 12, padding: 14, marginBottom: 14 }}>
                  <div style={{ fontWeight: 700, fontSize: '0.88rem', color: '#0F3D75', marginBottom: 10 }}>
                    Tuổi trẻ em &amp; Giường phụ
                  </div>
                  {Number(form.children) > 0 && (
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(120px, 1fr))', gap: 8, marginBottom: 10 }}>
                      {Array.from({ length: Number(form.children) }, (_, idx) => (
                        <div key={idx}>
                          <label className="pf-label" style={{ fontSize: '0.75rem' }}>Trẻ {idx + 1}</label>
                          <select
                            className="pf-input"
                            value={childrenAges[idx] ?? 6}
                            onChange={(e) => {
                              const v = Number(e.target.value);
                              setChildrenAges((prev) => {
                                const next = [...prev];
                                next[idx] = v;
                                return next;
                              });
                            }}
                          >
                            {Array.from({ length: 18 }, (_, age) => (
                              <option key={age} value={age}>{age === 0 ? '< 1 tuổi' : `${age} tuổi`}</option>
                            ))}
                          </select>
                        </div>
                      ))}
                    </div>
                  )}
                  {quote?.childPolicy?.extraBedAvailable && (
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
                      <div style={{ fontSize: '0.82rem', color: '#475569' }}>
                        Giường phụ ({formatVnd(quote.childPolicy.extraBedFee)} / giường / đêm)
                      </div>
                      <input
                        className="pf-input"
                        type="number"
                        min={0}
                        max={5}
                        value={form.extraBedCount}
                        onChange={(e) => setForm({ ...form, extraBedCount: Math.max(0, Math.min(5, Number(e.target.value || 0))) })}
                        style={{ width: 88, textAlign: 'center' }}
                      />
                    </div>
                  )}
                </div>
              )}

              {quote?.pricingPolicySummary && (
                <div style={{ background: '#EAF4FF', color: '#0F3D75', borderRadius: 10, padding: '10px 12px', fontSize: '0.82rem', fontWeight: 600, marginBottom: 14 }}>
                  {quote.pricingPolicySummary}
                </div>
              )}
              {quote && quote.bookable === false && quote.rejectionReason && (
                <div className="mb-alert mb-alert-error" style={{ marginBottom: 14 }}>
                  {quote.rejectionReason}
                </div>
              )}

              <div style={{ marginBottom: 14 }}>
                <label className="pf-label">Họ và tên khách nhận phòng *</label>
                <input className="pf-input" required value={form.customerName} onChange={update('customerName')} />
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14 }}>
                <div>
                  <label className="pf-label">Số điện thoại *</label>
                  <input className="pf-input" required value={form.customerPhone} onChange={update('customerPhone')} />
                </div>
                <div>
                  <label className="pf-label">Email nhận xác nhận *</label>
                  <input className="pf-input" type="email" required value={form.customerEmail} onChange={update('customerEmail')} />
                </div>
              </div>
            </div>

            <div style={{ background: '#fff', borderRadius: 16, padding: 24, border: '1px solid #e2e8f0' }}>
              <h2 style={{ margin: '0 0 14px', fontSize: '1.15rem', fontWeight: 800 }}>
                <i className="fa-solid fa-ticket" style={{ color: '#f59e0b', marginRight: 8 }} />
                Mã giảm giá TravelMate
              </h2>
              <div style={{ display: 'flex', gap: 10 }}>
                <input
                  className="pf-input"
                  placeholder="Nhập mã (VD: SUMMER10, WELCOME50)"
                  value={form.voucherCode}
                  onChange={update('voucherCode')}
                />
                <button
                  type="button"
                  onClick={handleCheckVoucher}
                  disabled={voucherLoading}
                  className="pf-btn-primary"
                  style={{ whiteSpace: 'nowrap' }}
                >
                  {voucherLoading ? 'Đang kiểm...' : 'Áp dụng'}
                </button>
              </div>
              {voucherResult && (
                <div
                  className={`mb-alert ${voucherResult.valid ? 'mb-alert-success' : 'mb-alert-error'}`}
                  style={{ marginTop: 12, marginBottom: 0 }}
                >
                  {voucherResult.valid ? voucherResult.discountDesc : voucherResult.errorMsg}
                </div>
              )}
            </div>

            <div style={{ background: '#fff', borderRadius: 16, padding: 24, border: '1px solid #e2e8f0' }}>
              <h2 style={{ margin: '0 0 14px', fontSize: '1.15rem', fontWeight: 800 }}>
                <i className="fa-solid fa-credit-card" style={{ color: '#2563eb', marginRight: 8 }} />
                Hình thức thanh toán
              </h2>

              <div style={{ display: 'grid', gap: 12 }}>
                <label
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    padding: 16,
                    borderRadius: 12,
                    border: form.paymentOption === 'DEPOSIT_30' ? '2px solid #2563eb' : '1.5px solid #e2e8f0',
                    background: !depositAllowed ? '#f8fafc' : (form.paymentOption === 'DEPOSIT_30' ? '#eff6ff' : '#fff'),
                    opacity: depositAllowed ? 1 : 0.6,
                    cursor: depositAllowed ? 'pointer' : 'not-allowed',
                  }}
                >
                  <div>
                    <input
                      type="radio"
                      name="paymentOption"
                      disabled={!depositAllowed}
                      checked={form.paymentOption === 'DEPOSIT_30'}
                      onChange={() => depositAllowed && setForm({ ...form, paymentOption: 'DEPOSIT_30' })}
                      style={{ marginRight: 10 }}
                    />
                    <strong>Đặt cọc 30% giữ phòng</strong>
                    <div style={{ fontSize: '0.82rem', color: '#64748b', marginLeft: 22 }}>
                      {depositAllowed
                        ? '70% còn lại thanh toán trực tiếp tại cơ sở khi nhận phòng'
                        : (quote?.depositRejectedReason || 'Đặt sát ngày nhận phòng cần thanh toán 100%')}
                    </div>
                  </div>
                  <strong style={{ color: '#2563eb' }}>{formatVnd(depositAmount)}</strong>
                </label>

                <label
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    padding: 16,
                    borderRadius: 12,
                    border: form.paymentOption === 'FULL_PAYMENT' ? '2px solid #2563eb' : '1.5px solid #e2e8f0',
                    background: form.paymentOption === 'FULL_PAYMENT' ? '#eff6ff' : '#fff',
                    cursor: 'pointer',
                  }}
                >
                  <div>
                    <input
                      type="radio"
                      name="paymentOption"
                      checked={form.paymentOption === 'FULL_PAYMENT'}
                      onChange={() => setForm({ ...form, paymentOption: 'FULL_PAYMENT' })}
                      style={{ marginRight: 10 }}
                    />
                    <strong>Thanh toán toàn bộ 100%</strong>
                    <div style={{ fontSize: '0.82rem', color: '#64748b', marginLeft: 22 }}>
                      Thanh toán trọn gói qua cổng VNPAY
                    </div>
                  </div>
                  <strong style={{ color: '#2563eb' }}>{formatVnd(finalTotal)}</strong>
                </label>
              </div>
            </div>

            <button
              type="submit"
              className="btn-choose-big"
              disabled={submitting || quoteLoading || quote?.bookable === false}
              style={{ width: '100%', padding: '16px' }}
            >
              {submitting ? 'Đang tạo đơn đặt phòng...' : `Xác nhận & Thanh toán ${formatVnd(payNow)}`}
            </button>
          </form>

          <aside style={{ background: '#fff', borderRadius: 16, padding: 22, border: '1px solid #e2e8f0', position: 'sticky', top: 96 }}>
            <img
              src={resolveAssetUrl(accommodationThumbnail)}
              alt={accommodationName}
              style={{ width: '100%', height: 180, objectFit: 'cover', borderRadius: 12, marginBottom: 14 }}
            />
            <h3 style={{ margin: '0 0 4px', fontSize: '1.1rem' }}>{accommodationName}</h3>
            <p style={{ margin: '0 0 10px', fontSize: '0.84rem', color: '#64748b' }}>
              <i className="fa-solid fa-location-dot" /> {accommodationAddress ? `${accommodationAddress}, ` : ''}{accommodationCity}
            </p>
            <div style={{ padding: '12px 0', borderTop: '1px solid #f1f5f9', borderBottom: '1px solid #f1f5f9', marginBottom: 14 }}>
              <div style={{ fontWeight: 700, marginBottom: 4 }}>{roomName}</div>
              <div style={{ fontSize: '0.85rem', color: '#475569' }}>
                {nights} đêm × {form.roomQuantity} phòng ({form.checkIn} → {form.checkOut})
              </div>
              {quote && (
                <div style={{ fontSize: '0.8rem', color: '#0F3D75', marginTop: 4, fontWeight: 600 }}>
                  Phân loại: {quote.effectiveAdults} NL · {quote.chargedChildrenCount} TE tính phí · {quote.freeChildrenCount} TE miễn phí
                </div>
              )}
            </div>
            <div style={{ display: 'grid', gap: 8, fontSize: '0.9rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                <span>Giá phòng gốc</span>
                <span>{formatVnd(roomBaseSubtotal)}</span>
              </div>
              {extraAdultFeeSubtotal > 0 && (
                <div style={{ display: 'flex', justifyContent: 'space-between', color: '#0F3D75' }}>
                  <span>Phụ thu thêm người lớn</span>
                  <span>+{formatVnd(extraAdultFeeSubtotal)}</span>
                </div>
              )}
              {childSurchargeSubtotal > 0 && (
                <div style={{ display: 'flex', justifyContent: 'space-between', color: '#0F3D75' }}>
                  <span>Phụ thu trẻ em</span>
                  <span>+{formatVnd(childSurchargeSubtotal)}</span>
                </div>
              )}
              {extraBedFeeSubtotal > 0 && (
                <div style={{ display: 'flex', justifyContent: 'space-between', color: '#0F3D75' }}>
                  <span>Phụ thu giường phụ</span>
                  <span>+{formatVnd(extraBedFeeSubtotal)}</span>
                </div>
              )}
              {discountAmount > 0 && (
                <div style={{ display: 'flex', justifyContent: 'space-between', color: '#16a34a' }}>
                  <span>Giảm giá voucher</span>
                  <span>-{formatVnd(discountAmount)}</span>
                </div>
              )}
              <div style={{ display: 'flex', justifyContent: 'space-between', fontWeight: 700 }}>
                <span>Tổng đơn</span>
                <span>{formatVnd(finalTotal)}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', paddingTop: 10, borderTop: '1px solid #f1f5f9', fontSize: '1.1rem', fontWeight: 800, color: '#f97316' }}>
                <span>Thanh toán ngay</span>
                <span>{formatVnd(payNow)}</span>
              </div>
            </div>
          </aside>
        </div>
      </div>

      <Footer />
    </div>
  );
}
