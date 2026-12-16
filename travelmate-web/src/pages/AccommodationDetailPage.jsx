import { useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { apiFetch, formatDateInput, formatVnd, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

export default function AccommodationDetailPage() {
  const { id } = useParams();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const [checkIn, setCheckIn] = useState(searchParams.get('checkIn') || formatDateInput(1));
  const [checkOut, setCheckOut] = useState(searchParams.get('checkOut') || formatDateInput(2));
  const [adults, setAdults] = useState(Math.max(1, Number(searchParams.get('adults') || 2)));
  const [children, setChildren] = useState(Math.max(0, Number(searchParams.get('children') || 0)));
  const [roomsRequested, setRoomsRequested] = useState(Math.max(1, Number(searchParams.get('rooms') || 1)));
  const [childAges, setChildAges] = useState(() => {
    const cnt = Math.max(0, Number(searchParams.get('children') || 0));
    const parsed = searchParams.getAll('childrenAges').map(Number).filter((n) => Number.isFinite(n) && n >= 0 && n <= 17);
    while (parsed.length < cnt) parsed.push(6);
    return parsed.slice(0, cnt);
  });
  const [detail, setDetail] = useState(null);
  const [recommendedTours, setRecommendedTours] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Lightbox Gallery Modal
  const [galleryIndex, setGalleryIndex] = useState(-1);

  // Room Detail 3-Image Modal
  const [selectedRoom, setSelectedRoom] = useState(null);
  const [roomPhotoIdx, setRoomPhotoIdx] = useState(0);

  const loadDetail = (ci, co) => {
    setLoading(true);
    setError('');
    apiFetch(`/api/v1/accommodations/${id}?checkIn=${ci}&checkOut=${co}`)
      .then(setDetail)
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
    apiFetch(`/api/v1/accommodations/${id}/recommended-tours?checkIn=${ci}&checkOut=${co}`)
      .then((list) => setRecommendedTours(Array.isArray(list) ? list : []))
      .catch(() => {});
  };

  useEffect(() => {
    loadDetail(checkIn, checkOut);
  }, [id]);

  if (loading) {
    return (
      <div>
        <Header staticHeader={true} activeMenu="hotels" />
        <div className="container" style={{ padding: '60px 20px', textAlign: 'center' }}>Đang tải chi tiết nơi lưu trú...</div>
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div>
        <Header staticHeader={true} activeMenu="hotels" />
        <div className="container" style={{ padding: '40px 20px' }}>
          <div className="mb-alert mb-alert-error">{error || 'Không tìm thấy nơi lưu trú'}</div>
        </div>
      </div>
    );
  }

  const { accommodation: hotel, galleryImages = [], rooms = [], reviews = [], travelSuggestions = [] } = detail;
  const isVilla = hotel.propertyType === 'VILLA';
  const typeLabel = {
    HOTEL: 'Khách sạn',
    VILLA: 'Villa',
    HOMESTAY: 'Homestay',
    RESORT: 'Resort',
  }[hotel.propertyType] || 'Lưu trú';

  const handleBookRoom = (room) => {
    const params = new URLSearchParams({
      roomId: String(room.id),
      roomName: room.roomName,
      accommodationId: String(hotel.id),
      accommodationName: hotel.name,
      accommodationCity: hotel.city || '',
      accommodationAddress: hotel.address || '',
      accommodationThumbnail: room.images?.[0]?.imageUrl || room.imageUrl || hotel.thumbnailUrl || '',
      pricePerNight: String(room.pricePerNight),
      checkIn,
      checkOut,
      adults: String(adults),
      children: String(children),
      rooms: String(roomsRequested),
    });
    childAges.slice(0, children).forEach((age) => params.append('childrenAges', String(age)));
    navigate(`/booking?${params.toString()}`);
  };

  const openRoomModal = (room) => {
    setSelectedRoom(room);
    setRoomPhotoIdx(0);
  };

  const roomPhotos = selectedRoom
    ? (selectedRoom.images?.length > 0
        ? selectedRoom.images.slice(0, 3).map((i) => i.imageUrl)
        : [selectedRoom.imageUrl || '/assets/images/homestay-o-da-lat.jpg'])
    : [];

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="hotels" />

      <div className="hd-tabs-nav">
        <div className="container hd-tabs-container">
          <a href="#overview" className="hd-tab active">Tổng quan</a>
          <a href="#rooms" className="hd-tab">{isVilla ? 'Căn villa' : 'Phòng'}</a>
          <a href="#reviews" className="hd-tab">Đánh giá ({reviews.length})</a>
          {travelSuggestions.length > 0 && <a href="#suggestions" className="hd-tab">Gợi ý du lịch</a>}
        </div>
      </div>

      <main className="hd-main">
        {/* 5-Photo Hero Gallery */}
        <div className="hd-gallery-wrap" id="overview">
          <div className="gallery-grid">
            <div className="gallery-main" onClick={() => setGalleryIndex(0)}>
              <img
                src={resolveAssetUrl(galleryImages[0]?.src || hotel.thumbnailUrl)}
                alt={hotel.name}
              />
              <div className="gallery-main-overlay">
                <i className="fa-solid fa-expand" />
              </div>
            </div>
            <div className="gallery-thumbs">
              {galleryImages.slice(1, 5).map((img, idx) => (
                <div
                  key={idx}
                  className={`gallery-thumb${idx === 3 ? ' gallery-thumb-last' : ''}`}
                  onClick={() => setGalleryIndex(idx + 1)}
                >
                  <img src={resolveAssetUrl(img.src)} alt={img.alt || hotel.name} />
                  {idx < 3 ? (
                    <div className="gallery-thumb-overlay"><i className="fa-solid fa-expand" /></div>
                  ) : (
                    <div className="gallery-see-all">
                      <i className="fa-solid fa-images" />
                      <span>Xem tất cả hình ảnh</span>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>

        {/* Info & Price Header */}
        <div className="hd-info">
          <div>
            <h1 className="hd-title">{hotel.name}</h1>
            <div className="hd-meta">
              <span className="hd-type">{typeLabel}</span>
              <span className="hd-stars">
                {reviews.length > 0 ? `${reviews.length} đánh giá` : 'Chưa có đánh giá'}
              </span>
            </div>
            <div style={{ marginTop: 12, fontSize: '0.875rem', color: '#475569' }}>
              <i className="fa-solid fa-location-dot" style={{ color: '#64748b', marginRight: 6 }} />
              {hotel.address ? `${hotel.address}, ` : ''}{hotel.city}
            </div>
            {hotel.description && (
              <p style={{ marginTop: 12, fontSize: '0.9rem', color: '#475569', maxWidth: 680 }}>
                {hotel.description}
              </p>
            )}
          </div>

          <div className="hd-price-box">
            <div className="hp-label">Giá chỉ từ</div>
            <div className="hp-price">
              {rooms.length > 0 ? formatVnd(rooms[0].pricePerNight) : formatVnd(hotel.minPrice)}
            </div>
            <button
              type="button"
              className="btn-choose-big"
              onClick={() => document.getElementById('rooms')?.scrollIntoView({ behavior: 'smooth' })}
            >
              {isVilla ? 'Chọn căn' : 'Chọn phòng'}
            </button>
          </div>
        </div>

        {/* Rooms & Date Availability */}
        <div className="hd-card" id="rooms">
          <h2 className="section-title">
            {isVilla ? `Căn villa tại ${hotel.name}` : `Phòng tại ${hotel.name}`}
          </h2>

          <div style={{ background: 'linear-gradient(135deg,#eff6ff,#f0fdf4)', border: '1px solid #bfdbfe', borderRadius: 14, padding: '20px 24px', marginBottom: 20 }}>
            <div style={{ fontSize: '0.875rem', fontWeight: 700, color: '#1e40af', marginBottom: 12 }}>
              <i className="fa-regular fa-calendar-days" style={{ marginRight: 6 }} />
              Chọn ngày để xem tình trạng phòng chính xác
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                loadDetail(checkIn, checkOut);
              }}
              style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'flex-end' }}
            >
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <label style={{ fontSize: '0.75rem', color: '#64748b', fontWeight: 600 }}>Ngày nhận phòng</label>
                <input
                  type="date"
                  value={checkIn}
                  min={formatDateInput(0)}
                  onChange={(e) => setCheckIn(e.target.value)}
                  style={{ padding: '9px 14px', border: '1.5px solid #cbd5e1', borderRadius: 9, fontSize: '0.875rem', fontWeight: 600 }}
                />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <label style={{ fontSize: '0.75rem', color: '#64748b', fontWeight: 600 }}>Ngày trả phòng</label>
                <input
                  type="date"
                  value={checkOut}
                  min={checkIn}
                  onChange={(e) => setCheckOut(e.target.value)}
                  style={{ padding: '9px 14px', border: '1.5px solid #cbd5e1', borderRadius: 9, fontSize: '0.875rem', fontWeight: 600 }}
                />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <label style={{ fontSize: '0.75rem', color: '#64748b', fontWeight: 600 }}>Người lớn</label>
                <input
                  type="number"
                  min={1}
                  max={20}
                  value={adults}
                  onChange={(e) => setAdults(Math.max(1, Number(e.target.value)))}
                  style={{ width: 80, padding: '9px 10px', border: '1.5px solid #cbd5e1', borderRadius: 9, fontSize: '0.875rem', fontWeight: 600 }}
                />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <label style={{ fontSize: '0.75rem', color: '#64748b', fontWeight: 600 }}>Trẻ em</label>
                <input
                  type="number"
                  min={0}
                  max={10}
                  value={children}
                  onChange={(e) => {
                    const cnt = Math.max(0, Math.min(10, Number(e.target.value)));
                    setChildren(cnt);
                    setChildAges((prev) => {
                      const next = prev.slice(0, cnt);
                      while (next.length < cnt) next.push(6);
                      return next;
                    });
                  }}
                  style={{ width: 76, padding: '9px 10px', border: '1.5px solid #cbd5e1', borderRadius: 9, fontSize: '0.875rem', fontWeight: 600 }}
                />
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <label style={{ fontSize: '0.75rem', color: '#64748b', fontWeight: 600 }}>Số phòng</label>
                <input
                  type="number"
                  min={1}
                  max={20}
                  value={roomsRequested}
                  onChange={(e) => setRoomsRequested(Math.max(1, Number(e.target.value)))}
                  style={{ width: 76, padding: '9px 10px', border: '1.5px solid #cbd5e1', borderRadius: 9, fontSize: '0.875rem', fontWeight: 600 }}
                />
              </div>
              <button
                type="submit"
                style={{ padding: '10px 22px', background: '#2563eb', color: '#fff', borderRadius: 9, fontWeight: 700, fontSize: '0.875rem' }}
              >
                <i className="fa-solid fa-magnifying-glass" /> Kiểm tra phòng
              </button>
              {children > 0 && (
                <div style={{ flexBasis: '100%', display: 'flex', flexWrap: 'wrap', gap: 8, paddingTop: 6 }}>
                  {Array.from({ length: children }, (_, idx) => (
                    <label key={idx} style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: '0.78rem', fontWeight: 600, background: '#fff', border: '1px solid #cbd5e1', borderRadius: 8, padding: '4px 10px', color: '#142438' }}>
                      <span>Trẻ {idx + 1}:</span>
                      <select
                        value={childAges[idx] ?? 6}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setChildAges((prev) => {
                            const next = [...prev];
                            next[idx] = v;
                            return next;
                          });
                        }}
                        style={{ border: 'none', background: 'transparent', fontWeight: 700, color: '#0f3d75' }}
                      >
                        {Array.from({ length: 18 }, (_, age) => (
                          <option key={age} value={age}>{age === 0 ? '< 1 tuổi' : `${age} tuổi`}</option>
                        ))}
                      </select>
                    </label>
                  ))}
                </div>
              )}
            </form>
          </div>

          {rooms.map((room) => {
            const avail = room.availableInRange ?? room.availableQuantity ?? 0;
            const isFull = avail <= 0;
            const primaryPhoto = room.images?.[0]?.imageUrl || room.imageUrl;
            return (
              <div
                key={room.id}
                id={`room-${room.id}`}
                className="room-type"
                style={isFull ? { opacity: 0.72, borderColor: '#fca5a5' } : undefined}
              >
                <div className="rt-header" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                  <span>{room.roomName}</span>
                  <span
                    style={{
                      padding: '4px 12px',
                      borderRadius: 20,
                      fontSize: '0.75rem',
                      fontWeight: 700,
                      background: isFull ? '#fee2e2' : '#dcfce7',
                      color: isFull ? '#b91c1c' : '#15803d',
                    }}
                  >
                    {isFull ? '🔴 HẾT PHÒNG' : `🟢 CÒN TRỐNG — còn ${avail} phòng`}
                  </span>
                </div>

                <div className="rt-body">
                  <div className="rt-img-col">
                    <img
                      src={resolveAssetUrl(primaryPhoto || '/assets/images/homestay-o-da-lat.jpg')}
                      alt={room.roomName}
                    />
                    <button type="button" className="room-detail-trigger" onClick={() => openRoomModal(room)}>
                      <i className="fa-solid fa-image" /> {isVilla ? 'Xem chi tiết căn' : 'Xem chi tiết phòng'}
                    </button>
                  </div>

                  <div className="rt-table-col">
                    <table className="rt-table">
                      <thead>
                        <tr>
                          <th>Lựa chọn phòng</th>
                          <th className="text-center">Khách</th>
                          <th className="text-right">Giá / đêm</th>
                          <th className="text-center">Còn trống</th>
                          <th />
                        </tr>
                      </thead>
                      <tbody>
                        <tr>
                          <td>
                            <div className="rt-opt-title">{room.roomName}</div>
                            {room.bedType && (
                              <div className="rt-bed">
                                <i className="fa-solid fa-bed" /> {room.bedType}
                              </div>
                            )}
                            <div style={{ fontSize: '0.8125rem', color: '#475569', marginTop: 8 }}>
                              {room.description || 'Phòng tiêu chuẩn đầy đủ tiện nghi'}
                            </div>
                            {room.childPolicy?.policySummary && (
                              <div style={{ marginTop: 8, padding: '8px 10px', background: '#EAF4FF', borderRadius: 8, fontSize: '0.78rem', color: '#0F3D75', fontWeight: 600 }}>
                                {room.childPolicy.policySummary}
                              </div>
                            )}
                            {room.childPolicy?.policyNeedsSetup && (
                              <div style={{ marginTop: 6, fontSize: '0.76rem', color: '#C76508', fontWeight: 600 }}>
                                Lưu ý: cơ sở chưa cấu hình miễn phí trẻ em riêng cho hạng phòng này.
                              </div>
                            )}
                            {room.amenities?.length > 0 && (
                              <div style={{ marginTop: 12, display: 'flex', flexWrap: 'wrap', gap: 5 }}>
                                {room.amenities.map((a) => (
                                  <span
                                    key={a.id}
                                    style={{
                                      display: 'inline-flex',
                                      alignItems: 'center',
                                      gap: 4,
                                      padding: '3px 10px',
                                      borderRadius: 12,
                                      fontSize: '0.75rem',
                                      fontWeight: 600,
                                      background: '#f0f9ff',
                                      color: '#0369a1',
                                      border: '1px solid #bae6fd',
                                    }}
                                  >
                                    {a.icon} {a.name}
                                  </span>
                                ))}
                              </div>
                            )}
                          </td>
                          <td className="text-center">{room.capacity} khách</td>
                          <td className="text-right" style={{ fontWeight: 800, color: '#f97316', fontSize: '1.05rem' }}>
                            {formatVnd(room.pricePerNight)}
                          </td>
                          <td className="text-center">{avail}</td>
                          <td className="text-right">
                            <button
                              type="button"
                              className="btn-choose-big"
                              style={{ padding: '10px 18px', fontSize: '0.82rem' }}
                              disabled={isFull || !room.availableForBooking}
                              onClick={() => handleBookRoom(room)}
                            >
                              Đặt ngay
                            </button>
                          </td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            );
          })}
        </div>

        {recommendedTours.length > 0 && (
          <div className="hd-card" id="recommended-tours">
            <h2 className="section-title">Tour &amp; Combo gợi ý tại khu vực</h2>
            <div className="tour-grid">
              {recommendedTours.map((rt) => (
                <article className="tour-card" key={rt.tourId}>
                  <a className="tour-card__media" href={`/tours/${rt.tourId}`}>
                    <img src={resolveAssetUrl(rt.thumbnailUrl)} alt={rt.name} />
                  </a>
                  <div className="tour-card__body">
                    <h3 className="tour-card__title"><a href={`/tours/${rt.tourId}`}>{rt.name}</a></h3>
                    <div className="tour-card__footer">
                      <div className="tour-card__price-val tm-vnd">{Math.round(Number(rt.startingAdultPrice || 0)).toLocaleString('vi-VN')} đ</div>
                      <a href={`/tours/${rt.tourId}`} className="tm-btn tm-btn--primary tm-btn--sm">Xem Tour</a>
                    </div>
                  </div>
                </article>
              ))}
            </div>
          </div>
        )}

        {/* Reviews */}
        <div className="hd-card" id="reviews">
          <h2 className="section-title">Đánh giá từ khách hàng ({reviews.length})</h2>
          {reviews.length === 0 ? (
            <p style={{ color: '#64748b' }}>Chưa có đánh giá nào.</p>
          ) : (
            <div style={{ display: 'grid', gap: 14 }}>
              {reviews.map((rev) => (
                <div key={rev.id} style={{ padding: 16, borderRadius: 12, border: '1px solid #e2e8f0', background: '#fff' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6 }}>
                    <strong>{rev.authorName}</strong>
                    <span style={{ color: '#f59e0b', fontWeight: 700 }}>
                      <i className="fa-solid fa-star" /> {rev.rating}/5
                    </span>
                  </div>
                  <p style={{ margin: 0, color: '#475569', fontSize: '0.9rem' }}>{rev.comment}</p>
                </div>
              ))}
            </div>
          )}
        </div>
      </main>

      {/* Lightbox Modal */}
      {galleryIndex >= 0 && galleryImages.length > 0 && (
        <div
          className="gallery-modal open"
          style={{ display: 'flex' }}
          onClick={() => setGalleryIndex(-1)}
        >
          <div className="gallery-modal-inner" onClick={(e) => e.stopPropagation()}>
            <div className="gallery-modal-header">
              <span className="gallery-modal-title">{hotel.name} ({galleryIndex + 1}/{galleryImages.length})</span>
              <button className="gallery-modal-close" type="button" onClick={() => setGalleryIndex(-1)}>
                <i className="fa-solid fa-xmark" />
              </button>
            </div>
            <div className="gallery-modal-stage">
              <button
                className="gallery-nav gallery-nav-prev"
                type="button"
                onClick={() => setGalleryIndex((galleryIndex - 1 + galleryImages.length) % galleryImages.length)}
              >
                <i className="fa-solid fa-chevron-left" />
              </button>
              <div className="gallery-modal-img-wrap">
                <img src={resolveAssetUrl(galleryImages[galleryIndex]?.src)} alt={hotel.name} />
              </div>
              <button
                className="gallery-nav gallery-nav-next"
                type="button"
                onClick={() => setGalleryIndex((galleryIndex + 1) % galleryImages.length)}
              >
                <i className="fa-solid fa-chevron-right" />
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Room Detail 3-Photo Modal */}
      {selectedRoom && (
        <div
          className="gallery-modal open"
          style={{ display: 'flex' }}
          onClick={() => setSelectedRoom(null)}
        >
          <div
            style={{ background: '#fff', borderRadius: 20, width: 'min(760px, 94vw)', overflow: 'hidden', padding: 24 }}
            onClick={(e) => e.stopPropagation()}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
              <h3 style={{ margin: 0 }}>{selectedRoom.roomName}</h3>
              <button type="button" onClick={() => setSelectedRoom(null)} style={{ background: '#f1f5f9', borderRadius: 999, width: 34, height: 34 }}>
                <i className="fa-solid fa-xmark" />
              </button>
            </div>
            <img
              src={resolveAssetUrl(roomPhotos[roomPhotoIdx])}
              alt={selectedRoom.roomName}
              style={{ width: '100%', height: 320, objectFit: 'cover', borderRadius: 12 }}
            />
            {roomPhotos.length > 1 && (
              <div style={{ display: 'flex', gap: 10, marginTop: 12 }}>
                {roomPhotos.map((src, idx) => (
                  <img
                    key={idx}
                    src={resolveAssetUrl(src)}
                    alt=""
                    onClick={() => setRoomPhotoIdx(idx)}
                    style={{
                      width: 96,
                      height: 64,
                      objectFit: 'cover',
                      borderRadius: 8,
                      cursor: 'pointer',
                      border: idx === roomPhotoIdx ? '2.5px solid #2563eb' : '2px solid transparent',
                    }}
                  />
                ))}
              </div>
            )}
            <p style={{ marginTop: 14, color: '#475569' }}>{selectedRoom.description}</p>
          </div>
        </div>
      )}

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
