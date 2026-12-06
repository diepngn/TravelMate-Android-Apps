import { Link, useNavigate } from 'react-router-dom';
import { Compass, LogOut, User } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/');
  };

  return (
    <header className="navbar">
      <div className="container navbar-inner">
        <Link to="/" className="brand">
          <Compass size={22} />
          TravelMate
        </Link>
        <nav className="nav-links">
          <Link to="/" className="nav-link">Trang chủ</Link>
          <Link to="/accommodations" className="nav-link">Lưu trú</Link>
          {user ? (
            <>
              <Link to="/my-bookings" className="nav-link">Đơn của tôi</Link>
              <Link to="/profile" className="nav-link" style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                <User size={16} />
                {user.fullName}
              </Link>
              <button type="button" className="btn btn-outline" onClick={handleLogout}>
                <LogOut size={16} />
                Đăng xuất
              </button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn btn-outline">Đăng nhập</Link>
              <Link to="/register" className="btn btn-primary">Đăng ký</Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
