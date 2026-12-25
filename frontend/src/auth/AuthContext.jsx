import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { api, ApiError, ensureCsrf } from '../api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [startError, setStartError] = useState(null);

  const loadMe = useCallback(async () => {
    setLoading(true);
    setStartError(null);
    try {
      await ensureCsrf();
      setUser(await api('/auth/me'));
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) {
        setUser(null);
      } else {
        setUser(null);
        setStartError(err);
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadMe();
  }, [loadMe]);

  const login = useCallback(async (email, password) => {
    await ensureCsrf();
    const me = await api('/auth/login', { method: 'POST', body: { email, password } });
    await ensureCsrf(); // token changes after login
    setUser(me);
    return me;
  }, []);

  const register = useCallback(async (name, email, password) => {
    await ensureCsrf();
    const me = await api('/auth/register', { method: 'POST', body: { name, email, password } });
    await ensureCsrf(); // registration logs in, token changes
    setUser(me);
    return me;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api('/auth/logout', { method: 'POST' });
    } finally {
      setUser(null);
      try {
        await ensureCsrf();
      } catch {
        // ignore: next unsafe request will fetch a token again via login/register
      }
    }
  }, []);

  const value = { user, loading, startError, reload: loadMe, login, register, logout };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

// Home page for a role after login.
export function homeFor(user) {
  return user && user.role === 'ADMIN' ? '/admin/products' : '/menu';
}
