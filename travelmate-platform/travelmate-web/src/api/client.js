export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

export function resolveAssetUrl(path) {
  if (!path) return '/media/accommodations/demo/resort.jpg';
  if (path.startsWith('http://') || path.startsWith('https://')) return path;
  const clean = path.startsWith('/') ? path : `/${path}`;
  return `${API_BASE_URL}${clean}`;
}

export async function apiFetch(path, options = {}) {
  const token = localStorage.getItem('travelmate_token');
  const isFormData = options.body instanceof FormData;
  const headers = {
    ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
    ...(options.headers || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers,
  });

  const payload = await response.json().catch(() => null);

  if (!response.ok) {
    const message = payload?.message || `Lỗi kết nối máy chủ (${response.status})`;
    throw new Error(message);
  }

  if (payload && typeof payload.success === 'boolean') {
    if (!payload.success) {
      throw new Error(payload.message || 'Thao tác thất bại.');
    }
    return payload.data;
  }

  return payload;
}

export function formatVnd(amount) {
  if (amount == null || Number.isNaN(Number(amount))) return '0 VND';
  return `${Number(amount).toLocaleString('vi-VN')} VND`;
}

export function formatDateInput(offsetDays = 0) {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}
