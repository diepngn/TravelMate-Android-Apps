import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    password: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      await register(form);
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
          <img src="/media/destinations/demo/mienbac-mb_hn.jpg" alt="TravelMate" />
          <div className="lp-copy">
            <div className="badge">✦ tham gia ngay hôm nay</div>
            <h2>Bắt đầu hành trình<br />cùng <em>TravelMate</em></h2>
            <p>Tạo tài khoản miễn phí để nhận ưu đãi voucher và quản lý đặt phòng tiện lợi.</p>
          </div>
        </div>

        <div className="lp-form" style={{ overflowY: 'auto' }}>
          <Link to="/" className="ff-logo">
            <i className="fa-solid fa-building" />
            <span className="lb">TRAVEL</span><span className="ly">MATE</span>
          </Link>

          <h1 className="ff-title">Đăng ký tài khoản</h1>
          <p className="ff-sub">
            Đã có tài khoản? <Link to="/login">Đăng nhập →</Link>
          </p>

          <form onSubmit={handleSubmit}>
            {error && (
              <div style={{ background: '#fef2f2', color: '#dc2626', padding: '10px 14px', borderRadius: 8, fontSize: '0.84rem', marginBottom: 12, border: '1px solid #fecaca' }}>
                {error}
              </div>
            )}

            <div className="ff-row">
              <div className="ff-field">
                <label className="ff-label">Họ <span className="req">*</span></label>
                <div className="ff-wrap">
                  <input className="ff-input" required value={form.firstName} onChange={update('firstName')} />
                  <i className="fa-regular fa-user" />
                </div>
              </div>
              <div className="ff-field">
                <label className="ff-label">Tên <span className="req">*</span></label>
                <div className="ff-wrap">
                  <input className="ff-input" required value={form.lastName} onChange={update('lastName')} />
                  <i className="fa-regular fa-user" />
                </div>
              </div>
            </div>

            <div className="ff-field">
              <label className="ff-label">Email <span className="req">*</span></label>
              <div className="ff-wrap">
                <input type="email" className="ff-input" required value={form.email} onChange={update('email')} />
                <i className="fa-regular fa-envelope" />
              </div>
            </div>

            <div className="ff-field">
              <label className="ff-label">Số điện thoại</label>
              <div className="ff-wrap">
                <input className="ff-input" value={form.phone} onChange={update('phone')} />
                <i className="fa-solid fa-phone" />
              </div>
            </div>

            <div className="ff-field">
              <label className="ff-label">Mật khẩu (tối thiểu 6 ký tự) <span className="req">*</span></label>
              <div className="ff-wrap">
                <input type="password" minLength={6} className="ff-input" required value={form.password} onChange={update('password')} />
                <i className="fa-solid fa-lock" />
              </div>
            </div>

            <button type="submit" className="btn-cta" disabled={submitting} style={{ marginTop: 10 }}>
              {submitting ? 'Đang tạo tài khoản...' : 'Tạo tài khoản'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
