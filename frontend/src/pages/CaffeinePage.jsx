import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Empty from '../components/Empty.jsx';
import Disclaimer from '../components/Disclaimer.jsx';
import BarChart from '../components/BarChart.jsx';
import { formatShortDay } from '../format.js';

const LIMIT_SOURCE = {
  ADULT_DEFAULT: 'adult default',
  PREGNANT_OR_HIGH_SENSITIVITY: 'pregnancy or high sensitivity',
  UNDER_18: 'under 18',
  PERSONAL: 'your personal limit',
};

function WarningBox({ level }) {
  if (level === 'LIMIT_100') {
    return (
      <div className="alert alert-danger" role="alert">
        You have reached your daily caffeine limit.
      </div>
    );
  }
  if (level === 'WARNING_80') {
    return (
      <div className="alert alert-warning" role="alert">
        You have reached 80% of your daily caffeine limit.
      </div>
    );
  }
  return null;
}

export default function CaffeinePage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await api('/caffeine'));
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
        <h1>My Caffeine</h1>
        <Loading text="Loading your caffeine..." />
      </div>
    );
  }

  if (!data) {
    return (
      <div>
        <h1>My Caffeine</h1>
        <ErrorMessage error={error || { message: 'No caffeine data.' }} onRetry={load} />
      </div>
    );
  }

  const percent = Number(data.percentOfLimit) || 0;
  const barWidth = Math.max(0, Math.min(100, percent));
  const fillClass =
    data.warningLevel === 'LIMIT_100' ? ' over' : data.warningLevel === 'WARNING_80' ? ' warn' : '';
  const days = Array.isArray(data.last7Days) ? data.last7Days : [];
  const weekTotal = days.reduce((s, d) => s + (Number(d.totalMg) || 0), 0);

  return (
    <div>
      <div className="row">
        <h1>My Caffeine</h1>
        <button type="button" className="btn btn-small" onClick={load} disabled={loading}>
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </div>

      {error && <ErrorMessage error={error} onRetry={load} />}

      <section className="card" aria-labelledby="today-title">
        <h2 id="today-title" style={{ marginTop: 0 }}>
          Today
        </h2>
        <p className="big-number">
          {data.todayMg} <span className="unit">/ {data.dailyLimitMg} mg</span>
        </p>
        <div
          className="progress"
          role="progressbar"
          aria-label="Caffeine today compared with your daily limit"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={barWidth}
          aria-valuetext={percent + '% of your daily limit'}
        >
          <div className={'progress-fill' + fillClass} style={{ width: barWidth + '%' }} />
        </div>
        <p style={{ margin: '0.25rem 0' }}>
          <strong>{percent}%</strong> of your daily limit · <strong>{data.remainingMg} mg</strong> remaining
        </p>
        <p className="muted small" style={{ margin: '0.25rem 0' }}>
          Daily limit: {data.dailyLimitMg} mg ({LIMIT_SOURCE[data.limitSource] || data.limitSource}).{' '}
          <Link to="/profile">Change your profile</Link>
        </p>
        <WarningBox level={data.warningLevel} />
        <Disclaimer />
      </section>

      <section className="card" aria-labelledby="week-title">
        <h2 id="week-title" style={{ marginTop: 0 }}>
          Last 7 days
        </h2>
        {days.length === 0 ? (
          <Empty text="No caffeine data for the last 7 days." />
        ) : (
          <>
            <BarChart
              label="Caffeine per day, last 7 days"
              data={days.map((d) => ({ key: d.date, label: formatShortDay(d.date), value: d.totalMg }))}
              formatValue={(v) => v + ' mg'}
            />
            {weekTotal === 0 && <p className="muted small">No paid drinks with caffeine in the last 7 days.</p>}
          </>
        )}
        <p className="muted small">Counted from paid orders only, by payment time (Asia/Jakarta).</p>
        <Disclaimer />
      </section>
    </div>
  );
}
