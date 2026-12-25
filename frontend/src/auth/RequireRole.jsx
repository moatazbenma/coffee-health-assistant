import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth, homeFor } from './AuthContext.jsx';
import Loading from '../components/Loading.jsx';

// Route guard for the UI only. The backend checks roles on every request.
export default function RequireRole({ role, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <Loading />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (user.role !== role) {
    return (
      <div className="card">
        <h1>Not allowed</h1>
        <p>This page is only for {role === 'ADMIN' ? 'admins' : 'customers'}.</p>
        <Link to={homeFor(user)}>Go to your home page</Link>
      </div>
    );
  }
  return children;
}
