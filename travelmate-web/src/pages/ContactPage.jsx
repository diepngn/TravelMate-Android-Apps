import { useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { useAuth } from '../context/AuthContext';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

export default function ContactPage() {
  const { user } = useAuth();
  const [contact, setContact] = useState({
    name: user?.fullName || '',
    email: user?.email || '',
    phone: user?.phone || '',
    category: 'Hỗ trợ đặt phòng',
    subject: '',
    priority: 'Trung bình',
    message: '',
  });
  const [report, setReport] = useState({
    hotelName: '',
    location: '',
    issueType: 'Chất lượng phòng không đúng mô tả',
    detail: '',
  });
  const [contactMsg, setContactMsg] = useState('');
  const [reportMsg, setReportMsg] = useState('');
  const [error, setError] = useState('');

  const handleContact = async (e) => {
    e.preventDefault();
    setError('');
    setContactMsg('');
    try {
      await apiFetch('/api/v1/contact', {
        method: 'POST',
        body: JSON.stringify(contact),
      });
      setContactMsg('Gửi yêu cầu thành công! TravelMate sẽ phản hồi sớm nhất.');
      setContact({ ...contact, subject: '', message: '' });
    } catch (err) {
      setError(err.message);
    }
  };

  const handleReport = async (e) => {
    e.preventDefault();
    setError('');
    setReportMsg('');
    try {
      await apiFetch('/api/v1/contact/report', {
        method: 'POST',
        body: JSON.stringify(report),
      });
      setReportMsg('Đã ghi nhận báo cáo cơ sở lưu trú.');
      setReport({ hotelName: '', location: '', issueType: 'Chất lượng phòng không đúng mô tả', detail: '' });
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="contact" />

      <section className="contact-hero">
        <div className="contact-hero-bg" style={{ backgroundImage: "url('/assets/images/site/contact/support-hero.jpg')" }} />
        <div className="contact-hero-overlay" />
        <div className="container contact-hero-inner">
          <div className="contact-hero-text">
            <h1>HỖ TRỢ <span className="text-gradient">TRAVELMATE</span></h1>
          </div>
          {!user && (
            <div className="contact-login-card">
              <div className="login-card-left">
                <h3>Đăng nhập vào tài khoản TravelMate của bạn</h3>
                <p>Xem yêu cầu của bạn, quản lý đặt phòng và nhận hỗ trợ nhanh hơn.</p>
              </div>
              <Link to="/login" className="login-card-btn">ĐĂNG NHẬP</Link>
            </div>
          )}
        </div>
      </section>

      <section className="contact-features-section">
        <div className="container">
          <div className="contact-features-grid">
            <Link to="/my-bookings" className="contact-feature-card">
              <div className="feature-card-icon icon-blue"><i className="fa-solid fa-bed" /></div>
              <h4>Phòng của tôi</h4>
              <p>Xem và quản lý các đặt phòng hiện tại của bạn</p>
            </Link>
            <a href="#supportForm" className="contact-feature-card">
              <div className="feature-card-icon icon-amber"><i className="fa-solid fa-paper-plane" /></div>
              <h4>Gửi yêu cầu hỗ trợ</h4>
              <p>Liên hệ đội ngũ hỗ trợ để giải quyết vấn đề</p>
            </a>
            <a href="#reportSection" className="contact-feature-card">
              <div className="feature-card-icon icon-red"><i className="fa-solid fa-flag" /></div>
              <h4>Báo cáo khách sạn</h4>
              <p>Báo cáo vấn đề về chất lượng cơ sở lưu trú</p>
            </a>
            <Link to="/vouchers" className="contact-feature-card">
              <div className="feature-card-icon icon-emerald"><i className="fa-solid fa-ticket" /></div>
              <h4>Kho voucher</h4>
              <p>Xem ưu đãi đang áp dụng trên TravelMate</p>
            </Link>
          </div>
        </div>
      </section>

      <section className="contact-form-section" id="supportForm">
        <div className="container">
          {error && <div className="mb-alert mb-alert-error">{error}</div>}
          <div className="contact-form-layout">
            <div className="contact-form-card">
              <div className="form-card-header">
                <div className="form-header-icon"><i className="fa-solid fa-paper-plane" /></div>
                <div>
                  <h2>Gửi yêu cầu hỗ trợ</h2>
                  <p>TravelMate sẽ phản hồi trong thời gian sớm nhất</p>
                </div>
              </div>

              {contactMsg && <div className="mb-alert mb-alert-success">{contactMsg}</div>}

              <form className="contact-form" onSubmit={handleContact}>
                <div className="form-row">
                  <div className="form-group">
                    <label>Họ và tên *</label>
                    <input required value={contact.name} onChange={(e) => setContact({ ...contact, name: e.target.value })} />
                  </div>
                  <div className="form-group">
                    <label>Email *</label>
                    <input type="email" required value={contact.email} onChange={(e) => setContact({ ...contact, email: e.target.value })} />
                  </div>
                </div>
                <div className="form-row">
                  <div className="form-group">
                    <label>Số điện thoại</label>
                    <input value={contact.phone} onChange={(e) => setContact({ ...contact, phone: e.target.value })} />
                  </div>
                  <div className="form-group">
                    <label>Danh mục</label>
                    <select value={contact.category} onChange={(e) => setContact({ ...contact, category: e.target.value })}>
                      <option value="Hỗ trợ đặt phòng">Hỗ trợ đặt phòng</option>
                      <option value="Thanh toán VNPAY">Thanh toán VNPAY</option>
                      <option value="Voucher & Khuyến mãi">Voucher &amp; Khuyến mãi</option>
                      <option value="Khác">Khác</option>
                    </select>
                  </div>
                </div>
                <div className="form-group">
                  <label>Tiêu đề *</label>
                  <input required value={contact.subject} onChange={(e) => setContact({ ...contact, subject: e.target.value })} />
                </div>
                <div className="form-group">
                  <label>Nội dung *</label>
                  <textarea rows={4} required value={contact.message} onChange={(e) => setContact({ ...contact, message: e.target.value })} />
                </div>
                <button type="submit" className="pf-btn-primary">Gửi yêu cầu</button>
              </form>
            </div>

            <div className="contact-form-card" id="reportSection">
              <div className="form-card-header">
                <div className="form-header-icon" style={{ background: '#fee2e2', color: '#dc2626' }}>
                  <i className="fa-solid fa-flag" />
                </div>
                <div>
                  <h2>Báo cáo cơ sở lưu trú</h2>
                  <p>Phản ánh sự cố thực tế tại khách sạn / homestay</p>
                </div>
              </div>

              {reportMsg && <div className="mb-alert mb-alert-success">{reportMsg}</div>}

              <form className="contact-form" onSubmit={handleReport}>
                <div className="form-group">
                  <label>Tên khách sạn / nơi lưu trú *</label>
                  <input required value={report.hotelName} onChange={(e) => setReport({ ...report, hotelName: e.target.value })} />
                </div>
                <div className="form-group">
                  <label>Địa điểm *</label>
                  <input required value={report.location} onChange={(e) => setReport({ ...report, location: e.target.value })} />
                </div>
                <div className="form-group">
                  <label>Loại vấn đề</label>
                  <select value={report.issueType} onChange={(e) => setReport({ ...report, issueType: e.target.value })}>
                    <option value="Chất lượng phòng không đúng mô tả">Chất lượng phòng không đúng mô tả</option>
                    <option value="Thái độ phục vụ">Thái độ phục vụ</option>
                    <option value="Không giữ phòng dù đã thanh toán">Không giữ phòng dù đã thanh toán</option>
                    <option value="Khác">Khác</option>
                  </select>
                </div>
                <div className="form-group">
                  <label>Chi tiết *</label>
                  <textarea rows={4} required value={report.detail} onChange={(e) => setReport({ ...report, detail: e.target.value })} />
                </div>
                <button type="submit" className="pf-btn-primary" style={{ background: '#dc2626' }}>Gửi báo cáo</button>
              </form>
            </div>
          </div>
        </div>
      </section>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
