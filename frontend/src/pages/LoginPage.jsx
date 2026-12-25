import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth, homeFor } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';

const CUSTOMER_PATHS = ['/menu', '/cart', '/payment/', '/orders', '/recommendations', '/caffeine', '/profile'];

// Where to go after login: the page the user wanted (if their role may open it), else their home.
function targetFor(me, from) {
  if (typeof from !== 'string' || !from.startsWith('/') || from.startsWith('//')) return homeFor(me);
  const allowed =
    me.role === 'ADMIN'
      ? from.startsWith('/admin/')
      : CUSTOMER_PATHS.some((p) => from === p || from.startsWith(p.endsWith('/') ? p : p + '/'));
  return allowed ? from : homeFor(me);
}

export default function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = location.state?.from;
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  if (user) return <Navigate to={targetFor(user, from)} replace />;

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const me = await login(email, password);
      navigate(targetFor(me, from), { replace: true });
    } catch (err) {
      setError(err.code === 'BAD_CREDENTIALS' ? { message: 'Wrong email or password.' } : err);
      setBusy(false);
    }
  }

  return (
    <div className="card narrow">
      <h1>Login</h1>
      <ErrorMessage error={error} />
      <form onSubmit={handleSubmit} className="form">
        <label>
          Email
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="email" />
        </label>
        <label>
          Password
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            autoComplete="current-password"
          />
        </label>
        <button type="submit" className="btn btn-primary" disabled={busy}>
          {busy ? 'Logging in...' : 'Login'}
        </button>
      </form>
      <p>
        No account yet? <Link to="/register">Register</Link>
      </p>
    </div>
  );
}
