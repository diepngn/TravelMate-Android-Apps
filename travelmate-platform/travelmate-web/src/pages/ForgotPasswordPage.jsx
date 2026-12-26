import { useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/client';

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    setMessage('');
    try {
      await apiFetch('/api/v1/auth/forgot-password', {
        method: 'POST',
        body: JSON.stringify({ email }),
      });
      setMessage('Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi.');
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page-root">
      <div className="pg">
        <div className="lp-img">
          <img src="/media/destinations/demo/mienbac-mb_hn.jpg" alt="TravelMate" />
          <div className="lp-copy">
            <div className="badge">✦ khôi phục tài khoản</div>
            <h2>Quên mật khẩu?<br /><em>TravelMate</em> hỗ trợ bạn</h2>
            <p>Nhập email đã đăng ký để nhận hướng dẫn đặt lại mật khẩu mới.</p>
          </div>
        </div>

        <div className="lp-form">
          <Link to="/" className="ff-logo">
            <i className="fa-solid fa-building" />
            <span className="lb">TRAVEL</span><span className="ly">MATE</span>
          </Link>

          <h1 className="ff-title">Quên mật khẩu</h1>
          <p className="ff-sub">
            Nhớ mật khẩu rồi? <Link to="/login">Quay lại đăng nhập →</Link>
          </p>

          {message && (
            <div style={{ background: '#f0fdf4', color: '#16a34a', padding: '10px 14px', borderRadius: 8, fontSize: '0.84rem', marginBottom: 12, border: '1px solid #bbf7d0' }}>
              {message}
            </div>
          )}
          {error && (
            <div style={{ background: '#fef2f2', color: '#dc2626', padding: '10px 14px', borderRadius: 8, fontSize: '0.84rem', marginBottom: 12, border: '1px solid #fecaca' }}>
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div className="ff-field">
              <label className="ff-label">Email đã đăng ký <span className="req">*</span></label>
              <div className="ff-wrap">
                <input type="email" className="ff-input" required value={email} onChange={(e) => setEmail(e.target.value)} />
                <i className="fa-regular fa-envelope" />
              </div>
            </div>
            <button type="submit" className="btn-cta" disabled={loading}>
              {loading ? 'Đang gửi...' : 'Gửi yêu cầu đặt lại mật khẩu'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
