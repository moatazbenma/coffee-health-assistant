import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Empty from '../components/Empty.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { formatDateTime, formatIdr } from '../format.js';

export function OrderItems({ items }) {
  if (!items || items.length === 0) return <p className="muted">No items.</p>;
  return (
    <ul className="order-items">
      {items.map((it, idx) => (
        <li key={it.productId + '-' + idx} className="row">
          <span>
            {it.quantity} × {it.productName} <span className="muted">@ {formatIdr(it.unitPriceIdr)}</span>
          </span>
          <span>{formatIdr(it.lineTotalIdr ?? it.unitPriceIdr * it.quantity)}</span>
        </li>
      ))}
    </ul>
  );
}

function byNewest(a, b) {
  return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime() || b.id - a.id;
}

export default function OrdersPage() {
  const [orders, setOrders] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await api('/orders');
      setOrders(Array.isArray(list) ? [...list].sort(byNewest) : []);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div>
      <h1>My Orders</h1>
      {loading ? (
        <Loading text="Loading your orders..." />
      ) : error ? (
        <ErrorMessage error={error} onRetry={load} />
      ) : orders.length === 0 ? (
        <div className="card">
          <Empty text="No orders yet">
            <Link to="/menu" className="btn btn-primary">
              Browse the menu
            </Link>
          </Empty>
        </div>
      ) : (
        <ul className="list">
          {orders.map((o) => (
            <li key={o.id} className="card">
              <div className="row">
                <strong>Order #{o.id}</strong>
                <span className="muted">{formatDateTime(o.createdAt)}</span>
              </div>
              <div className="badges">
                <StatusBadge status={o.status} prefix="Order" />
                {o.payment && <StatusBadge status={o.payment.status} prefix="Payment" />}
              </div>
              <OrderItems items={o.items} />
              <div className="row total">
                <span>Total</span>
                <strong>{formatIdr(o.totalIdr)}</strong>
              </div>
              {o.payment && o.payment.status === 'PENDING' && (
                <Link to={'/payment/' + o.payment.id} className="btn btn-primary">
                  Pay now
                </Link>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
