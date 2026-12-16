import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { apiFetch, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

export default function TravelPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [destination, setDestination] = useState(searchParams.get('destination') || '');
  const [data, setData] = useState(null);
  const [selectedPost, setSelectedPost] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const dest = searchParams.get('destination') || '';
    setDestination(dest);
    setLoading(true);
    apiFetch(`/api/v1/travel?destination=${encodeURIComponent(dest)}`)
      .then(setData)
      .finally(() => setLoading(false));
  }, [searchParams]);

  const handleFilter = (e) => {
    e.preventDefault();
    setSearchParams(destination.trim() ? { destination: destination.trim() } : {});
  };

  const renderSection = (title, icon, posts) => (
    <section style={{ marginBottom: 40 }}>
      <h2 style={{ fontSize: '1.3rem', fontWeight: 800, color: '#0f172a', marginBottom: 16 }}>
        <i className={icon} style={{ color: '#0284c7', marginRight: 8 }} /> {title}
      </h2>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: 20 }}>
        {posts.map((post) => (
          <div
            key={post.id}
            className="tp-post-card"
            onClick={() => setSelectedPost(post)}
            style={{ background: '#fff', borderRadius: 16, overflow: 'hidden', border: '1px solid #e2e8f0' }}
          >
            <img
              src={resolveAssetUrl(post.thumbnailUrl || '/assets/images/travel-posts/da-lat-guide.jpg')}
              alt={post.title}
              style={{ width: '100%', height: 180, objectFit: 'cover' }}
            />
            <div style={{ padding: 16 }}>
              <span className={`pdm-cat ${post.category}`}>{post.categoryDisplay || post.category}</span>
              <h3 style={{ margin: '0 0 8px', fontSize: '1rem', fontWeight: 700, color: '#0f172a' }}>{post.title}</h3>
              <p style={{ margin: '0 0 10px', fontSize: '0.84rem', color: '#64748b' }}>{post.summary}</p>
              <div className="tp-source-line">
                <i className="fa-solid fa-location-dot" />
                <span>{post.destinationName || 'Việt Nam'}</span>
              </div>
            </div>
          </div>
        ))}
      </div>
    </section>
  );

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="travel" />

      <section className="travel-hero">
        <div className="travel-hero-bg" style={{ backgroundImage: "url('/assets/images/travel-posts/sa-pa-guide.jpg')" }} />
        <div className="travel-hero-overlay" />
        <div className="container travel-hero-content">
          <h1 className="travel-title-left">KHÁM PHÁ ĐIỂM ĐẾN &amp;</h1>
          <h1 className="travel-title-right"><span className="text-gradient">CẨM NANG DU LỊCH</span></h1>
          <p className="travel-hero-desc">
            Tổng hợp kinh nghiệm, điểm tham quan và hành trang cần thiết cho mỗi chuyến đi trên khắp Việt Nam.
          </p>
        </div>
        <div className="travel-hero-bottom" />
      </section>

      <main className="container" style={{ paddingTop: 28, paddingBottom: 80 }}>
        <form onSubmit={handleFilter} style={{ display: 'flex', gap: 10, marginBottom: 28, maxWidth: 560 }}>
          <input
            className="pf-input"
            placeholder="Lọc theo điểm đến (Đà Lạt, Sa Pa, Nha Trang...)"
            value={destination}
            onChange={(e) => setDestination(e.target.value)}
          />
          <button type="submit" className="pf-btn-primary">Lọc</button>
          {destination && (
            <button type="button" className="pf-btn-ghost" onClick={() => setSearchParams({})}>
              Xóa
            </button>
          )}
        </form>

        {loading ? (
          <p>Đang tải cẩm nang du lịch...</p>
        ) : (
          <>
            {data?.destinationMode && (
              <div className="tp-destination-panel">
                <div className="tp-destination-head">
                  <div>
                    <h2 className="tp-destination-title">Gợi ý tại {data.destinationLabel}</h2>
                    <p className="tp-destination-desc">Khám phá bài viết nổi bật và đặt phòng nhanh tại điểm đến này.</p>
                  </div>
                  <Link
                    to={`/accommodations?type=HOTEL&keyword=${encodeURIComponent(data.destination)}`}
                    className="tp-back-hotels"
                  >
                    <i className="fa-solid fa-hotel" /> Tìm nơi lưu trú tại {data.destinationLabel}
                  </Link>
                </div>
                {data.destinationPosts?.length > 0
                  ? renderSection(`Bài viết tại ${data.destinationLabel}`, 'fa-solid fa-compass', data.destinationPosts)
                  : <div className="tp-empty-state">Chưa có bài viết riêng cho điểm đến này.</div>}
              </div>
            )}

            {data?.guidePosts?.length > 0 && renderSection('Cẩm nang du lịch', 'fa-solid fa-book-open', data.guidePosts)}
            {data?.attractionPosts?.length > 0 && renderSection('Địa điểm tham quan', 'fa-solid fa-camera', data.attractionPosts)}
            {data?.essentialPosts?.length > 0 && renderSection('Thông tin cần thiết', 'fa-solid fa-suitcase', data.essentialPosts)}
          </>
        )}
      </main>

      {selectedPost && (
        <div className="pdm-overlay show" style={{ display: 'flex' }} onClick={() => setSelectedPost(null)}>
          <div className="pdm-box" onClick={(e) => e.stopPropagation()}>
            <button type="button" className="pdm-x" onClick={() => setSelectedPost(null)}>
              <i className="fa-solid fa-xmark" />
            </button>
            <img
              className="pdm-hero"
              src={resolveAssetUrl(selectedPost.thumbnailUrl || '/assets/images/travel-posts/da-lat-guide.jpg')}
              alt={selectedPost.title}
            />
            <div className="pdm-body">
              <span className={`pdm-cat ${selectedPost.category}`}>{selectedPost.categoryDisplay || selectedPost.category}</span>
              <h2 className="pdm-title">{selectedPost.title}</h2>
              <div className="pdm-meta">
                <span><i className="fa-solid fa-location-dot" /> {selectedPost.destinationName}</span>
                <span><i className="fa-solid fa-link" /> {selectedPost.sourceName || 'TravelMate'}</span>
              </div>
              {selectedPost.summary && <div className="pdm-summary">{selectedPost.summary}</div>}
              {selectedPost.content && <div className="pdm-content">{selectedPost.content}</div>}
              <div className="pdm-actions">
                {selectedPost.sourceUrl && (
                  <a href={selectedPost.sourceUrl} target="_blank" rel="noopener noreferrer" className="pdm-read-btn">
                    Đọc nguồn tham khảo <i className="fa-solid fa-arrow-up-right-from-square" />
                  </a>
                )}
                {selectedPost.destinationName && (
                  <Link
                    to={`/accommodations?type=HOTEL&keyword=${encodeURIComponent(selectedPost.destinationName)}`}
                    className="pdm-hotels-btn"
                  >
                    Đặt phòng tại {selectedPost.destinationName}
                  </Link>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
