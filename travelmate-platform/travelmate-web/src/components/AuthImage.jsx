import { useEffect, useState } from 'react';
import { resolveAssetUrl } from '../api/client';

function isProtectedMediaPath(path) {
  if (!path || typeof path !== 'string') return false;
  return path.startsWith('/media/private/') || path.startsWith('/uploads/avatars/');
}

export default function AuthImage({ src, alt = '', className, style, fallback = null }) {
  const isProtected = isProtectedMediaPath(src);
  const [publicErrorSrc, setPublicErrorSrc] = useState(null);
  const [protectedState, setProtectedState] = useState({ src: '', url: null, failed: false });

  useEffect(() => {
    if (!src || !isProtected) return;

    const token = localStorage.getItem('travelmate_token');
    if (!token) return;

    const controller = new AbortController();
    let objectUrl = null;

    fetch(resolveAssetUrl(src), {
      headers: { Authorization: `Bearer ${token}` },
      signal: controller.signal,
    })
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.blob();
      })
      .then((blob) => {
        objectUrl = URL.createObjectURL(blob);
        setProtectedState({ src, url: objectUrl, failed: false });
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setProtectedState({ src, url: null, failed: true });
        }
      });

    return () => {
      controller.abort();
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [src, isProtected]);

  if (!src) {
    return fallback;
  }

  if (isProtected) {
    const activeUrl = protectedState.src === src ? protectedState.url : null;
    const failed = protectedState.src === src && protectedState.failed;
    if (failed || !activeUrl) {
      return fallback;
    }
    return (
      <img
        src={activeUrl}
        alt={alt}
        className={className}
        style={style}
        onError={() => setProtectedState({ src, url: null, failed: true })}
      />
    );
  }

  if (publicErrorSrc === src) {
    return fallback;
  }

  return (
    <img
      src={resolveAssetUrl(src)}
      alt={alt}
      className={className}
      style={style}
      onError={() => setPublicErrorSrc(src)}
    />
  );
}
