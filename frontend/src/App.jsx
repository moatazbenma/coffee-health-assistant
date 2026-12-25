import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth, homeFor } from './auth/AuthContext.jsx';
import RequireRole from './auth/RequireRole.jsx';
import Layout from './components/Layout.jsx';
import Loading from './components/Loading.jsx';
import ErrorMessage from './components/ErrorMessage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import ProfilePage from './pages/ProfilePage.jsx';
import MenuPage from './pages/MenuPage.jsx';
import CartPage from './pages/CartPage.jsx';
import PaymentPage from './pages/PaymentPage.jsx';
import OrdersPage from './pages/OrdersPage.jsx';
import RecommendationsPage from './pages/RecommendationsPage.jsx';
import CaffeinePage from './pages/CaffeinePage.jsx';
import AdminProductsPage from './pages/admin/AdminProductsPage.jsx';
import AdminOrdersPage from './pages/admin/AdminOrdersPage.jsx';
import AdminAnalyticsPage from './pages/admin/AdminAnalyticsPage.jsx';

function Home() {
  const { user, loading } = useAuth();
  if (loading) return <Loading />;
  return <Navigate to={user ? homeFor(user) : '/menu'} replace />;
}

function NotFound() {
  return (
    <div className="card">
      <h1>Page not found</h1>
      <p>This page does not exist.</p>
    </div>
  );
}

const customer = (el) => <RequireRole role="CUSTOMER">{el}</RequireRole>;
const admin = (el) => <RequireRole role="ADMIN">{el}</RequireRole>;

export default function App() {
  const { startError, reload } = useAuth();
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route
          index
          element={startError ? <ErrorMessage error={startError} onRetry={reload} /> : <Home />}
        />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/menu" element={<MenuPage />} />

        <Route path="/profile" element={customer(<ProfilePage />)} />
        <Route path="/cart" element={customer(<CartPage />)} />
        <Route path="/payment/:paymentId" element={customer(<PaymentPage />)} />
        <Route path="/orders" element={customer(<OrdersPage />)} />
        <Route path="/recommendations" element={customer(<RecommendationsPage />)} />
        <Route path="/caffeine" element={customer(<CaffeinePage />)} />

        <Route path="/admin/products" element={admin(<AdminProductsPage />)} />
        <Route path="/admin/orders" element={admin(<AdminOrdersPage />)} />
        <Route path="/admin/analytics" element={admin(<AdminAnalyticsPage />)} />

        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
