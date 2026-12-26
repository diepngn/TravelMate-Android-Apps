import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function LoginPage() {
  const { login, logout } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('user@travelmate.vn');
  const [password, setPassword] = useState('user123');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const loggedUser = await login(email, password);
      if (loggedUser?.role === 'PARTNER') {
        logout();
        setError('Tài khoản Partner không dùng giao diện khách hàng. Vui lòng dùng app TravelMate Partner hoặc cổng Partner (http://localhost:8080/partner/dashboard).');
        return;
      }
      navigate('/');
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page-root">
      <div className="pg">
        <div className="lp-img">
          <img src="/media/destinations/demo/mienbac-mb_hn.jpg" alt="TravelMate resort" />
          <div className="lp-copy">
            <div className="badge">✦ nền tảng booking #1 Việt Nam</div>
            <h2>Chào mừng trở lại<br />với <em>TravelMate</em></h2>
            <p>Hàng nghìn khách sạn, villa và địa điểm du lịch đang chờ bạn khám phá.</p>
            <div className="lp-feat">
              <div className="lp-feat-item">
                <div className="lp-feat-icon">⭐</div>
                <span>Hơn 500 khách sạn và homestay uy tín</span>
              </div>
              <div className="lp-feat-item">
                <div className="lp-feat-icon">💳</div>
                <span>Đặt phòng nhanh - thanh toán an toàn</span>
              </div>
              <div className="lp-feat-item">
                <div className="lp-feat-icon">📞</div>
                <span>Hỗ trợ khách hàng 24/7</span>
              </div>
            </div>
          </div>
        </div>

        <div className="lp-form">
          <Link to="/" className="ff-logo">
            <i className="fa-solid fa-building" />
            <span className="lb">TRAVEL</span><span className="ly">MATE</span>
          </Link>

          <h1 className="ff-title">Đăng nhập</h1>
          <p className="ff-sub">
            Chưa có tài khoản? <Link to="/register">Đăng ký ngay →</Link>
          </p>

          <form onSubmit={handleSubmit}>
            {error && (
              <div style={{ background: '#fef2f2', color: '#dc2626', padding: '10px 14px', borderRadius: 8, fontSize: '0.84rem', marginBottom: 12, border: '1px solid #fecaca' }}>
                <i className="fa-solid fa-circle-exclamation" style={{ marginRight: 6 }} />
                {error}
              </div>
            )}

            <div className="ff-field">
              <label className="ff-label">Email <span className="req">*</span></label>
              <div className="ff-wrap">
                <input
                  type="email"
                  className="ff-input"
                  placeholder="example@email.com"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                />
                <i className="fa-regular fa-envelope" />
              </div>
            </div>

            <div className="ff-field">
              <label className="ff-label">Mật khẩu <span className="req">*</span></label>
              <div className="ff-wrap">
                <input
                  type="password"
                  className="ff-input"
                  placeholder="Nhập mật khẩu của bạn"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <i className="fa-solid fa-lock" />
              </div>
            </div>

            <div className="ff-util">
              <label className="ff-check">
                <input type="checkbox" defaultChecked /> <span>Ghi nhớ đăng nhập</span>
              </label>
              <Link to="/forgot-password" className="ff-forget">Quên mật khẩu?</Link>
            </div>

            <button type="submit" className="btn-cta" disabled={submitting}>
              {submitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
            </button>
          </form>

          <p className="ff-note" style={{ marginTop: 18 }}>
            Tài khoản demo: <strong>user@travelmate.vn</strong> / <strong>user123</strong>
          </p>
        </div>
      </div>
    </div>
  );
}
