import { createContext, useContext, useEffect, useState } from 'react';
import { apiFetch } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('travelmate_token'));
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('travelmate_user');
    return raw ? JSON.parse(raw) : null;
  });
  const [loading, setLoading] = useState(Boolean(token));

  useEffect(() => {
    if (!token) {
      setLoading(false);
      return;
    }
    apiFetch('/api/v1/auth/me')
      .then((me) => {
        setUser(me);
        localStorage.setItem('travelmate_user', JSON.stringify(me));
      })
      .catch(() => {
        localStorage.removeItem('travelmate_token');
        localStorage.removeItem('travelmate_user');
        setToken(null);
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, [token]);

  const saveSession = (authData) => {
    localStorage.setItem('travelmate_token', authData.token);
    localStorage.setItem('travelmate_user', JSON.stringify(authData.user));
    setToken(authData.token);
    setUser(authData.user);
  };

  const login = async (email, password) => {
    const data = await apiFetch('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
    saveSession(data);
    return data.user;
  };

  const register = async (form) => {
    const data = await apiFetch('/api/v1/auth/register', {
      method: 'POST',
      body: JSON.stringify(form),
    });
    saveSession(data);
    return data.user;
  };

  const logout = () => {
    localStorage.removeItem('travelmate_token');
    localStorage.removeItem('travelmate_user');
    setToken(null);
    setUser(null);
  };

  const updateLocalUser = (nextUser) => {
    setUser(nextUser);
    localStorage.setItem('travelmate_user', JSON.stringify(nextUser));
  };

  return (
    <AuthContext.Provider value={{ token, user, loading, login, register, logout, updateLocalUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
