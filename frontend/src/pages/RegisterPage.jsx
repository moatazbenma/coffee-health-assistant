import { useRef, useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { useAuth, homeFor } from '../auth/AuthContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';

export default function RegisterPage() {
  const { user, register } = useAuth();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  // True while this page's own form is registering, so the redirect below can tell a brand-new
  // account (go fill the profile) from a user who was already logged in (go home).
  const justRegistered = useRef(false);

  if (user) {
    const target = justRegistered.current && user.role === 'CUSTOMER' ? '/profile' : homeFor(user);
    return <Navigate to={target} replace />;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    setFieldErrors({});
    justRegistered.current = true;
    try {
      // On success AuthContext sets `user`; the redirect at the top then sends new customers to /profile.
      await register(name, email, password);
    } catch (err) {
      justRegistered.current = false;
      if (err.code === 'EMAIL_TAKEN') {
        setFieldErrors({ email: 'This email is already registered.' });
        setError({ message: 'This email is already registered. Try logging in.' });
      } else {
        setFieldErrors(err.fieldErrors || {});
        setError(err);
      }
      setBusy(false);
    }
  }

  return (
    <div className="card narrow">
      <h1>Register</h1>
      <ErrorMessage error={error} />
      <form onSubmit={handleSubmit} className="form">
        <label>
          Name
          <input value={name} onChange={(e) => setName(e.target.value)} required maxLength={80} autoComplete="name" />
          {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
        </label>
        <label>
          Email
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            maxLength={120}
            autoComplete="email"
          />
          {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
        </label>
        <label>
          Password (8 to 72 characters)
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            minLength={8}
            maxLength={72}
            autoComplete="new-password"
          />
          {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
        </label>
        <button type="submit" className="btn btn-primary" disabled={busy}>
          {busy ? 'Creating account...' : 'Register'}
        </button>
      </form>
      <p>
        Already have an account? <Link to="/login">Login</Link>
      </p>
    </div>
  );
}
