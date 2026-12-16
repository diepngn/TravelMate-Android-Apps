import { Link } from 'react-router-dom';

export default function Footer() {
  return (
    <footer className="footer">
      <div className="container footer-grid">
        <div className="footer-brand">
          <Link to="/" className="logo" aria-label="TravelMate">
            <div className="logo-icon bg-sky"><i className="fa-solid fa-building" /></div>
            <span className="logo-text text-white">TRAVEL<span className="logo-yellow">MATE</span></span>
          </Link>
          <p className="footer-desc">
            TravelMate giúp bạn tìm được nơi nghỉ dưỡng phù hợp, giá minh bạch và trải nghiệm đặt phòng an tâm.
          </p>
        </div>

        <div className="footer-links">
          <h4>Khám phá</h4>
          <ul>
            <li><Link to="/accommodations?type=HOTEL&keyword=Đà Lạt">Khách sạn Đà Lạt</Link></li>
            <li><Link to="/accommodations?type=VILLA&keyword=Đà Lạt">Villa Đà Lạt</Link></li>
            <li><Link to="/accommodations?type=HOMESTAY&keyword=Đà Lạt">Homestay Đà Lạt</Link></li>
            <li><Link to="/accommodations?type=RESORT&keyword=Đà Lạt">Resort Đà Lạt</Link></li>
            <li><Link to="/travel">Cẩm nang du lịch</Link></li>
          </ul>
        </div>

        <div className="footer-links">
          <h4>Hỗ trợ</h4>
          <ul>
            <li><Link to="/vouchers">Kho voucher</Link></li>
            <li><Link to="/my-bookings">Đặt phòng của tôi</Link></li>
            <li><Link to="/contact">Liên hệ hỗ trợ</Link></li>
            <li><Link to="/news">Tin tức</Link></li>
          </ul>
        </div>

        <div className="footer-contact">
          <h4>Liên hệ</h4>
          <p><i className="fa-solid fa-phone" /> +84 123 456 789</p>
          <p><i className="fa-solid fa-envelope" /> travelmatek23@gmail.com</p>
          <div className="social-links">
            <a href="https://facebook.com/" target="_blank" rel="noopener noreferrer" aria-label="Facebook">
              <i className="fab fa-facebook-f" />
            </a>
            <a href="https://instagram.com/" target="_blank" rel="noopener noreferrer" aria-label="Instagram">
              <i className="fab fa-instagram" />
            </a>
            <a href="https://twitter.com/" target="_blank" rel="noopener noreferrer" aria-label="Twitter">
              <i className="fab fa-twitter" />
            </a>
            <a href="https://youtube.com/" target="_blank" rel="noopener noreferrer" aria-label="YouTube">
              <i className="fab fa-youtube" />
            </a>
          </div>
        </div>
      </div>
    </footer>
  );
}
