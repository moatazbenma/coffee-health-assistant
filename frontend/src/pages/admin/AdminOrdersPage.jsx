import { useCallback, useEffect, useState } from 'react';
import { api } from '../../api.js';
import Loading from '../../components/Loading.jsx';
import ErrorMessage from '../../components/ErrorMessage.jsx';
import Empty from '../../components/Empty.jsx';
import StatusBadge from '../../components/StatusBadge.jsx';
import { OrderItems } from '../OrdersPage.jsx';
import { formatDateTime, formatIdr } from '../../format.js';

// Next statuses the UI offers. The backend enforces the real rules (409 INVALID_STATUS_CHANGE).
function nextStatuses(order) {
  const paid = order.payment && order.payment.status === 'PAID';
  if (order.status === 'CREATED') {
    return [
      { status: 'PREPARING', label: 'Start preparing', disabled: !paid, hint: paid ? null : 'Waiting for payment' },
      { status: 'CANCELLED', label: 'Cancel', danger: true },
    ];
  }
  if (order.status === 'PREPARING') {
    return [
      { status: 'COMPLETED', label: 'Mark completed' },
      { status: 'CANCELLED', label: 'Cancel', danger: true },
    ];
  }
  return [];
}

function byNewest(a, b) {
  return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime() || b.id - a.id;
}

export default function AdminOrdersPage() {
  const [orders, setOrders] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const [rowErrors, setRowErrors] = useState({});

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await api('/admin/orders');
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

  async function changeStatus(order, status) {
    if (status === 'CANCELLED' && !window.confirm('Cancel order #' + order.id + '?')) return;
    setBusyId(order.id);
    setRowErrors((e) => ({ ...e, [order.id]: null }));
    try {
      const updated = await api('/admin/orders/' + order.id + '/status', { method: 'PATCH', body: { status } });
      setOrders((list) => list.map((o) => (o.id === order.id ? updated : o)));
    } catch (err) {
      const error =
        err.code === 'INVALID_STATUS_CHANGE'
          ? { message: err.message || 'This status change is not allowed.' }
          : err;
      setRowErrors((e) => ({ ...e, [order.id]: error }));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div>
      <div className="row">
        <h1>Orders</h1>
        <button type="button" className="btn btn-small" onClick={load} disabled={loading}>
          Refresh
        </button>
      </div>
      {loading && !orders ? (
        <Loading text="Loading orders..." />
      ) : error ? (
        <ErrorMessage error={error} onRetry={load} />
      ) : orders.length === 0 ? (
        <div className="card">
          <Empty text="No orders yet." />
        </div>
      ) : (
        <ul className="list">
          {orders.map((o) => {
            const options = nextStatuses(o);
            return (
              <li key={o.id} className="card">
                <div className="row">
                  <strong>
                    Order #{o.id} · {o.customerName}
                  </strong>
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
                <ErrorMessage error={rowErrors[o.id]} />
                {options.length > 0 ? (
                  <div className="actions">
                    {options.map((opt) => (
                      <button
                        key={opt.status}
                        type="button"
                        className={'btn btn-small' + (opt.danger ? ' btn-danger' : ' btn-primary')}
                        onClick={() => changeStatus(o, opt.status)}
                        disabled={busyId === o.id || opt.disabled}
                        title={opt.hint || undefined}
                      >
                        {opt.label}
                      </button>
                    ))}
                    {options.some((opt) => opt.hint) && (
                      <span className="muted small">Cannot prepare: payment is not PAID.</span>
                    )}
                  </div>
                ) : (
                  <p className="muted small">No further status changes.</p>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
