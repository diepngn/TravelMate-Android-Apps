import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { apiFetch, resolveAssetUrl } from '../api/client';
import Header from '../components/Header';
import Footer from '../components/Footer';
import ChatbotWidget from '../components/ChatbotWidget';

export default function NewsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [keyword, setKeyword] = useState(searchParams.get('keyword') || '');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const kw = searchParams.get('keyword') || '';
    setKeyword(kw);
    setLoading(true);
    apiFetch(`/api/v1/news?keyword=${encodeURIComponent(kw)}`)
      .then(setData)
      .finally(() => setLoading(false));
  }, [searchParams]);

  return (
    <div style={{ background: '#f8fafc', minHeight: '100vh' }}>
      <Header staticHeader={true} activeMenu="news" />

      <section className="news-hero">
        <div className="news-hero-bg" style={{ backgroundImage: "url('/media/destinations/demo/miennam-tiengiang.jpg')" }} />
        <div className="news-hero-overlay" />
        <div className="container news-hero-content">
          <h1 className="hero-title-left">TIN TỨC &amp;</h1>
          <h1 className="hero-title-right"><span className="text-gradient">CẬP NHẬT DU LỊCH</span></h1>
          <p>Cẩm nang điểm đến, lịch trình và trải nghiệm được lấy từ dữ liệu bài viết TravelMate.</p>
        </div>
        <div className="news-hero-bottom" />
      </section>

      <section className="news-filter-section">
        <div className="container">
          <div className="news-filter-bar">
            <form
              className="filter-left"
              onSubmit={(e) => {
                e.preventDefault();
                setSearchParams(keyword.trim() ? { keyword: keyword.trim() } : {});
              }}
            >
              <div className="filter-input-wrap">
                <i className="fa-solid fa-location-dot" />
                <input
                  type="text"
                  placeholder="Lọc tin tức theo địa điểm du lịch..."
                  value={keyword}
                  onChange={(e) => setKeyword(e.target.value)}
                />
              </div>
            </form>

            <div className="filter-tags">
              <button
                type="button"
                className={`filter-tag${!data?.filtered ? ' active' : ''}`}
                onClick={() => setSearchParams({})}
              >
                <i className="fa-solid fa-fire" /> Tất cả
              </button>
              {(data?.locations || []).map((loc) => (
                <button
                  key={loc}
                  type="button"
                  className={`filter-tag${data?.filtered && data?.filterLabel === loc ? ' active' : ''}`}
                  onClick={() => setSearchParams({ keyword: loc })}
                >
                  <i className="fa-solid fa-hashtag" /> {loc}
                </button>
              ))}
            </div>
          </div>
        </div>
      </section>

      <section className="news-main-section">
        <div className="container">
          {loading ? (
            <p>Đang tải tin tức...</p>
          ) : (
            <>
              {data?.featuredPost && (
                <div className="news-layout">
                  <div className="news-featured">
                    <a href={data.featuredPost.sourceUrl} target="_blank" rel="noopener noreferrer" className="featured-card">
                      <div className="featured-img-wrap">
                        <img
                          src={resolveAssetUrl(data.featuredPost.thumbnailUrl || '/media/accommodations/demo/resort.jpg')}
                          alt={data.featuredPost.title}
                        />
                        <div className="featured-img-overlay" />
                        <span className="featured-badge"><i className="fa-solid fa-bolt" /> Nổi bật</span>
                        <span className="featured-location">
                          <i className="fa-solid fa-location-dot" /> {data.featuredPost.destinationName}
                        </span>
                      </div>
                      <div className="featured-body">
                        <h2>{data.featuredPost.title}</h2>
                        <p className="featured-excerpt">{data.featuredPost.summary}</p>
                        <div className="featured-meta">
                          <span className="meta-source">
                            <i className="fa-solid fa-link" /> {data.featuredPost.sourceName || 'Vietnam.travel'}
                          </span>
                        </div>
                      </div>
                    </a>
                  </div>

                  <div className="news-sidebar-list">
                    {(data.sidebarPosts || []).map((post) => (
                      <a key={post.id} href={post.sourceUrl} target="_blank" rel="noopener noreferrer" className="news-side-item">
                        <img
                          src={resolveAssetUrl(post.thumbnailUrl || '/media/accommodations/demo/resort.jpg')}
                          alt={post.title}
                          style={{ width: 92, height: 72, objectFit: 'cover', borderRadius: 10, flexShrink: 0 }}
                        />
                        <div>
                          <div style={{ fontWeight: 700, fontSize: '0.88rem', color: '#0f172a', marginBottom: 4 }}>{post.title}</div>
                          <div style={{ fontSize: '0.75rem', color: '#64748b' }}>
                            <i className="fa-solid fa-location-dot" /> {post.destinationName}
                          </div>
                        </div>
                      </a>
                    ))}
                  </div>
                </div>
              )}

              {data?.gridPosts?.length > 0 && (
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(280px, 1fr))', gap: 20, marginTop: 28 }}>
                  {data.gridPosts.map((post) => (
                    <a
                      key={post.id}
                      href={post.sourceUrl}
                      target="_blank"
                      rel="noopener noreferrer"
                      style={{ background: '#fff', borderRadius: 16, overflow: 'hidden', border: '1px solid #e2e8f0', display: 'block' }}
                    >
                      <img
                        src={resolveAssetUrl(post.thumbnailUrl || '/media/accommodations/demo/resort.jpg')}
                        alt={post.title}
                        style={{ width: '100%', height: 175, objectFit: 'cover' }}
                      />
                      <div style={{ padding: 16 }}>
                        <span className="badge" style={{ marginBottom: 6 }}>{post.destinationName}</span>
                        <h3 style={{ margin: '4px 0 8px', fontSize: '0.98rem', color: '#0f172a' }}>{post.title}</h3>
                        <p style={{ margin: 0, fontSize: '0.83rem', color: '#64748b' }}>{post.summary}</p>
                      </div>
                    </a>
                  ))}
                </div>
              )}
            </>
          )}
        </div>
      </section>

      <Footer />
      <ChatbotWidget />
    </div>
  );
}
