import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { useAuth } from '../context/AuthContext';
import AuthImage from './AuthImage';

export default function Header({ staticHeader = true, activeMenu = 'home' }) {
  const { user, token, logout } = useAuth();
  const navigate = useNavigate();
  const [scrolled, setScrolled] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [notifications, setNotifications] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 50);
    window.addEventListener('scroll', onScroll);
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    if (!token) {
      setNotifications([]);
      setUnreadCount(0);
      return;
    }
    apiFetch('/api/notifications/count')
      .then((res) => setUnreadCount(res?.count ?? 0))
      .catch(() => {});
  }, [token]);

  const toggleNotifs = async () => {
    const next = !notifOpen;
    setNotifOpen(next);
    setUserMenuOpen(false);
    if (next && token) {
      try {
        const list = await apiFetch('/api/notifications');
        if (Array.isArray(list)) setNotifications(list);
      } catch {
        // ignore
      }
    }
  };

  const markAllRead = async () => {
    try {
      await apiFetch('/api/notifications/read-all', { method: 'POST' });
      setUnreadCount(0);
      setNotifications((prev) => prev.map((n) => ({ ...n, read: true, isRead: true })));
    } catch {
      // ignore
    }
  };

  const handleLogout = () => {
    setUserMenuOpen(false);
    setSidebarOpen(false);
    logout();
    navigate('/');
  };

  const displayName = user?.fullName || user?.email || 'U';
  const avatarInitial = displayName.charAt(0).toUpperCase();

  return (
    <>
      <div
        className={`sidebar-overlay${sidebarOpen ? ' active' : ''}`}
        onClick={() => setSidebarOpen(false)}
      />

      <aside className={`sidebar-menu${sidebarOpen ? ' active' : ''}`} role="dialog" aria-label="Menu điều hướng">
        <div className="sidebar-header">
          <div className="sidebar-logo">
            <div className="s-logo-icon"><i className="fa-solid fa-building" /></div>
            <span className="s-logo-text">TRAVEL<span>MATE</span></span>
          </div>
          <button className="sidebar-close-btn" type="button" onClick={() => setSidebarOpen(false)}>
            <i className="fa-solid fa-xmark" />
          </button>
        </div>

        <nav className="sidebar-nav">
          <div className="sidebar-nav-label">Chức năng</div>
          <Link to="/accommodations" className={activeMenu === 'hotels' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-bed" /></span>
            <span>Đặt phòng</span>
          </Link>
          <Link to="/tours" className={activeMenu === 'tours' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-compass" /></span>
            <span>Tour du lịch</span>
          </Link>
          <Link to="/travel" className={activeMenu === 'travel' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-map-location-dot" /></span>
            <span>Gợi ý du lịch</span>
          </Link>
          <Link to="/news" className={activeMenu === 'news' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-newspaper" /></span>
            <span>Tin tức</span>
          </Link>
          <Link to="/contact" className={activeMenu === 'contact' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-headset" /></span>
            <span>Liên hệ</span>
          </Link>
          <Link to="/vouchers" className={activeMenu === 'voucher' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-ticket" /></span>
            <span>Kho voucher</span>
          </Link>
          <Link to="/my-bookings" className={activeMenu === 'bookings' ? 'active-sidebar' : ''} onClick={() => setSidebarOpen(false)}>
            <span className="s-icon"><i className="fa-solid fa-suitcase-rolling" /></span>
            <span>Đơn đặt của tôi</span>
          </Link>
        </nav>

        <div className="sidebar-divider" />

        <div className="sidebar-auth">
          {!user ? (
            <>
              <Link to="/login" className="btn-login-side" onClick={() => setSidebarOpen(false)}>
                <i className="fa-solid fa-right-to-bracket" /> <span>Đăng nhập</span>
              </Link>
              <Link to="/register" className="btn-register-side" onClick={() => setSidebarOpen(false)}>
                <i className="fa-solid fa-user-plus" /> <span>Đăng ký</span>
              </Link>
            </>
          ) : (
            <button type="button" className="btn-logout-side" onClick={handleLogout} style={{ width: '100%' }}>
              <i className="fa-solid fa-right-from-bracket" /> <span>Đăng xuất</span>
            </button>
          )}
        </div>
      </aside>

      <header id="header" className={`${staticHeader ? 'header header-static' : 'header'}${!staticHeader && scrolled ? ' scrolled' : ''}`}>
        <div className="container navbar">
          <div className="logo-wrapper">
            <Link to="/" className="logo" aria-label="TravelMate">
              <div className="logo-icon"><i className="fa-solid fa-building" /></div>
              <span className="logo-text">
                <span className="logo-blue">TRAVEL</span><span className="logo-yellow">MATE</span>
              </span>
            </Link>
            <button
              className="hamburger-btn"
              type="button"
              aria-label="Mở menu"
              onClick={() => setSidebarOpen(true)}
            >
              <span className="bar" />
              <span className="bar" />
              <span className="bar" />
            </button>
          </div>

          <nav className="menu" aria-label="Điều hướng chính">
            <ul className="menu-list">
              <li>
                <Link to="/" className={activeMenu === 'home' ? 'active-menu' : ''}>TRANG CHỦ</Link>
              </li>
              <li>
                <Link to="/accommodations" className={activeMenu === 'hotels' ? 'active-menu' : ''}>ĐẶT PHÒNG</Link>
              </li>
              <li>
                <Link to="/tours" className={activeMenu === 'tours' ? 'active-menu' : ''}>TOUR DU LỊCH</Link>
              </li>
              <li>
                <Link to="/travel" className={activeMenu === 'travel' ? 'active-menu' : ''}>GỢI Ý DU LỊCH</Link>
              </li>
              <li>
                <Link to="/my-bookings" className={`my-booking${activeMenu === 'bookings' ? ' active-menu' : ''}`}>
                  <i className="fa-solid fa-suitcase-rolling" /> <span>ĐƠN ĐẶT</span>
                </Link>
              </li>
            </ul>
          </nav>

          <div className="header-actions">
            {!user ? (
              <Link to="/login" className="login-btn">ĐĂNG NHẬP</Link>
            ) : (
              <>
                <div className="notif-wrap">
                  <button className="notif-btn" type="button" aria-label="Thông báo" onClick={toggleNotifs}>
                    <i className="fa-solid fa-bell" />
                    {unreadCount > 0 && <span className="notif-badge">{unreadCount}</span>}
                  </button>
                  {notifOpen && (
                    <div className="notif-dropdown" style={{ display: 'block' }}>
                      <div className="notif-head">
                        <span className="notif-head-title">Thông báo</span>
                        <button type="button" className="notif-read-all" onClick={markAllRead}>
                          Đọc hết
                        </button>
                      </div>
                      <div className="notif-list">
                        {notifications.length === 0 ? (
                          <p className="notif-empty">Không có thông báo</p>
                        ) : (
                          notifications.map((n) => (
                            <div
                              key={n.id}
                              className={`notif-item${n.read || n.isRead ? '' : ' unread'}`}
                              onClick={() => {
                                setNotifOpen(false);
                                if (n.targetUrl) navigate(n.targetUrl);
                              }}
                            >
                              <div className="notif-item-icon notif-icon-confirm">
                                <i className="fa-solid fa-bell" />
                              </div>
                              <div className="notif-item-body">
                                <div className="notif-item-title">{n.title}</div>
                                <div className="notif-item-msg">{n.message}</div>
                              </div>
                            </div>
                          ))
                        )}
                      </div>
                    </div>
                  )}
                </div>

                <div className={`header-user${userMenuOpen ? ' open' : ''}`}>
                  <button
                    className="header-user-btn"
                    type="button"
                    onClick={() => {
                      setUserMenuOpen(!userMenuOpen);
                      setNotifOpen(false);
                    }}
                  >
                    <div className={`header-avatar${user.avatarUrl ? ' has-photo' : ''}`}>
                      <span className="header-avatar-fallback">{avatarInitial}</span>
                      {user.avatarUrl && (
                        <AuthImage src={user.avatarUrl} alt={displayName} />
                      )}
                    </div>
                    <span className="header-user-name">{displayName}</span>
                    <i className="fa-solid fa-chevron-down header-chevron" />
                  </button>

                  {userMenuOpen && (
                    <div className="header-user-dropdown show" style={{ display: 'block' }}>
                      <Link to="/profile" className="dropdown-item" onClick={() => setUserMenuOpen(false)}>
                        <i className="fa-solid fa-user-gear" /> <span>Hồ sơ của tôi</span>
                      </Link>
                      <Link to="/my-bookings" className="dropdown-item" onClick={() => setUserMenuOpen(false)}>
                        <i className="fa-solid fa-suitcase-rolling" /> <span>Đặt phòng của tôi</span>
                      </Link>
                      <Link to="/vouchers" className="dropdown-item" onClick={() => setUserMenuOpen(false)}>
                        <i className="fa-solid fa-ticket" /> <span>Kho voucher</span>
                      </Link>
                      <button type="button" className="dropdown-item logout-item" onClick={handleLogout} style={{ width: '100%', textAlign: 'left', background: 'none' }}>
                        <i className="fa-solid fa-right-from-bracket" /> <span>Đăng xuất</span>
                      </button>
                    </div>
                  )}
                </div>
              </>
            )}
          </div>
        </div>
      </header>
    </>
  );
}
