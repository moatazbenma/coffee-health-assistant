import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { useCart } from '../cart/CartContext.jsx';
import ErrorMessage from './ErrorMessage.jsx';

export default function Layout() {
  const { user, logout, startError, reload } = useAuth();
  const { count: cartCount } = useCart();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);

  let links;
  if (!user) {
    links = [
      ['/menu', 'Menu'],
      ['/login', 'Login'],
      ['/register', 'Register'],
    ];
  } else if (user.role === 'ADMIN') {
    links = [
      ['/admin/products', 'Products'],
      ['/admin/orders', 'Orders'],
      ['/admin/analytics', 'Analytics'],
    ];
  } else {
    links = [
      ['/menu', 'Menu'],
      ['/cart', cartCount > 0 ? `Cart (${cartCount})` : 'Cart'],
      ['/orders', 'My Orders'],
      ['/recommendations', 'Recommendations'],
      ['/caffeine', 'My Caffeine'],
      ['/profile', 'Profile'],
    ];
  }

  async function handleLogout() {
    setOpen(false);
    await logout().catch(() => {});
    navigate('/login');
  }

  return (
    <>
      <header className="header">
        <div className="header-inner">
          <NavLink to="/" className="brand" onClick={() => setOpen(false)}>
            Coffee Health Assistant
          </NavLink>
          <button
            type="button"
            className="menu-button"
            aria-expanded={open}
            aria-controls="main-nav"
            aria-label={open ? 'Close navigation' : 'Open navigation'}
            onClick={() => setOpen((o) => !o)}
          >
            {open ? '\u2715 Close' : '\u2630 Navigation'}
          </button>
          <nav id="main-nav" className={open ? 'nav nav-open' : 'nav'}>
            {links.map(([to, label]) => (
              <NavLink key={to} to={to} onClick={() => setOpen(false)}>
                {label}
              </NavLink>
            ))}
            {user && (
              <button type="button" className="nav-logout" onClick={handleLogout}>
                Logout
              </button>
            )}
          </nav>
        </div>
      </header>
      <main className="container">
        {startError && (
          <ErrorMessage error={startError} onRetry={reload} />
        )}
        <Outlet />
      </main>
    </>
  );
}
