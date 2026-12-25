import { useCallback, useEffect, useState } from 'react';
import { api } from '../../api.js';
import Loading from '../../components/Loading.jsx';
import ErrorMessage from '../../components/ErrorMessage.jsx';
import Empty from '../../components/Empty.jsx';
import StatusBadge from '../../components/StatusBadge.jsx';
import BarChart from '../../components/BarChart.jsx';
import { formatIdr, formatShortDay } from '../../format.js';

const PAYMENT_STATUSES = ['PENDING', 'PAID', 'FAILED', 'EXPIRED'];

// Totals only: this page never shows customer details or health data.
export default function AdminAnalyticsPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await api('/admin/analytics'));
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (loading && !data) {
    return (
      <div>
        <h1>Analytics</h1>
        <Loading text="Loading analytics..." />
      </div>
    );
  }

  if (!data) {
    return (
      <div>
        <h1>Analytics</h1>
        <ErrorMessage error={error || { message: 'No analytics data.' }} onRetry={load} />
      </div>
    );
  }

  const salesPerDay = Array.isArray(data.salesPerDay) ? data.salesPerDay : [];
  const topProducts = Array.isArray(data.topProducts) ? data.topProducts : [];
  const recCounts = Array.isArray(data.recommendationCounts) ? data.recommendationCounts : [];
  const byStatus = data.paymentsByStatus || {};

  return (
    <div>
      <div className="row">
        <h1>Analytics</h1>
        <button type="button" className="btn btn-small" onClick={load} disabled={loading}>
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </div>

      {error && <ErrorMessage error={error} onRetry={load} />}

      <div className="tiles tiles-wide">
        <div className="tile">
          <p className="tile-label">Total paid sales</p>
          <p className="tile-value">{formatIdr(data.totalPaidSalesIdr)}</p>
        </div>
        <div className="tile">
          <p className="tile-label">Paid orders</p>
          <p className="tile-value">{data.paidOrderCount ?? 0}</p>
        </div>
      </div>

      <section className="card" aria-labelledby="sales-title">
        <h2 id="sales-title" style={{ marginTop: 0 }}>
          Sales per day (last 7 days)
        </h2>
        {salesPerDay.length === 0 ? (
          <Empty text="No sales data." />
        ) : (
          <BarChart
            label="Paid sales per day, last 7 days"
            data={salesPerDay.map((d) => ({ key: d.date, label: formatShortDay(d.date), value: d.totalIdr }))}
            formatValue={formatIdr}
          />
        )}
        <p className="muted small">By payment time (Asia/Jakarta), paid orders only.</p>
      </section>

      <section className="card" aria-labelledby="top-title">
        <h2 id="top-title" style={{ marginTop: 0 }}>
          Top 5 products
        </h2>
        {topProducts.length === 0 ? (
          <Empty text="No paid orders yet." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Product</th>
                  <th scope="col">Quantity</th>
                  <th scope="col">Revenue</th>
                </tr>
              </thead>
              <tbody>
                {topProducts.slice(0, 5).map((p) => (
                  <tr key={p.productId}>
                    <td>{p.productName}</td>
                    <td>{p.quantity}</td>
                    <td className="price">{formatIdr(p.revenueIdr)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="card" aria-labelledby="payments-title">
        <h2 id="payments-title" style={{ marginTop: 0 }}>
          Payments per status
        </h2>
        <div className="tiles">
          {PAYMENT_STATUSES.map((s) => (
            <div key={s} className="tile">
              <p className="tile-label">
                <StatusBadge status={s} />
              </p>
              <p className="tile-value">{byStatus[s] ?? 0}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="card" aria-labelledby="recs-title">
        <h2 id="recs-title" style={{ marginTop: 0 }}>
          Recommendations per product
        </h2>
        {recCounts.length === 0 ? (
          <Empty text="No recommendations yet" />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Product</th>
                  <th scope="col">Times recommended</th>
                </tr>
              </thead>
              <tbody>
                {recCounts.map((r) => (
                  <tr key={r.productId}>
                    <td>{r.productName}</td>
                    <td>{r.count}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
