import { useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';
import AuthImage from '../components/AuthImage';

export default function ProfilePage() {
  const { user, updateLocalUser } = useAuth();
  const [fullName, setFullName] = useState(user?.fullName || '');
  const [phone, setPhone] = useState(user?.phone || '');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  if (!user) {
    return (
      <div>
        <Header staticHeader={true} />
        <div className="pf-main">
          <div className="pf-card" style={{ textAlign: 'center' }}>
            <h2>Vui lòng đăng nhập</h2>
            <Link to="/login" className="pf-btn-primary" style={{ marginTop: 14 }}>Đăng nhập</Link>
          </div>
        </div>
      </div>
    );
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaving(true);
    setError('');
    setMessage('');
    try {
      const updated = await apiFetch('/api/v1/profile', {
        method: 'PUT',
        body: JSON.stringify({ fullName, phone }),
      });
      updateLocalUser(updated);
      setMessage('Cập nhật hồ sơ thành công!');
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const handleAvatarUpload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const formData = new FormData();
    formData.append('avatarFile', file);
    setError('');
    setMessage('');
    try {
      const updated = await apiFetch('/api/v1/profile/avatar', {
        method: 'POST',
        body: formData,
      });
      updateLocalUser(updated);
      setMessage('Cập nhật ảnh đại diện thành công!');
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div style={{ background: '#f1f5f9', minHeight: '100vh' }}>
      <Header staticHeader={true} />

      <main className="pf-main">
        <div className="pf-header">
          <h1>Hồ sơ của tôi</h1>
          <p>Quản lý thông tin tài khoản và ảnh đại diện TravelMate</p>
        </div>

        {message && (
          <div className="pf-alert-success">
            <i className="fa-solid fa-circle-check" /> {message}
          </div>
        )}
        {error && <div className="mb-alert mb-alert-error">{error}</div>}

        <div className="pf-card">
          <div className="pf-avatar" style={{ overflow: 'hidden' }}>
            {user.avatarUrl ? (
              <AuthImage
                src={user.avatarUrl}
                alt={user.fullName}
                style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                fallback={<span>{user.fullName?.charAt(0).toUpperCase() || 'U'}</span>}
              />
            ) : (
              <span>{user.fullName?.charAt(0).toUpperCase() || 'U'}</span>
            )}
          </div>

          <div className="pf-name-display">
            <h2>{user.fullName}</h2>
            <span>{user.email}</span>
            <div style={{ marginTop: 10 }}>
              <label
                style={{
                  display: 'inline-block',
                  padding: '6px 14px',
                  borderRadius: 999,
                  background: '#eff6ff',
                  color: '#2563eb',
                  fontSize: '0.78rem',
                  fontWeight: 700,
                  cursor: 'pointer',
                }}
              >
                <i className="fa-solid fa-camera" style={{ marginRight: 6 }} />
                Đổi ảnh đại diện
                <input type="file" accept="image/*" hidden onChange={handleAvatarUpload} />
              </label>
            </div>
          </div>

          <div className="pf-divider" />

          <form onSubmit={handleSubmit}>
            <div className="pf-form-group">
              <label className="pf-label"><i className="fa-solid fa-envelope" /> Email</label>
              <input className="pf-input" value={user.email} readOnly />
            </div>

            <div className="pf-form-group">
              <label className="pf-label"><i className="fa-solid fa-user" /> Họ và tên</label>
              <input className="pf-input" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
            </div>

            <div className="pf-form-group">
              <label className="pf-label"><i className="fa-solid fa-phone" /> Số điện thoại</label>
              <input className="pf-input" value={phone} onChange={(e) => setPhone(e.target.value)} />
            </div>

            <div className="pf-submit-row">
              <Link to="/" className="pf-btn-ghost">Về trang chủ</Link>
              <button type="submit" className="pf-btn-primary" disabled={saving}>
                <i className="fa-solid fa-floppy-disk" /> {saving ? 'Đang lưu...' : 'Lưu thay đổi'}
              </button>
            </div>
          </form>
        </div>
      </main>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
