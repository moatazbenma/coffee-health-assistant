import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { useCart } from '../cart/CartContext.jsx';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Empty from '../components/Empty.jsx';
import Disclaimer from '../components/Disclaimer.jsx';
import { categoryLabel, DECAF_MAX_MG, formatDateTime, formatIdr, formatPercent } from '../format.js';

// "Removed by your health rules: 4 with lactose, 1 over caffeine limit, 2 high sugar" (non-zero only).
function removedText(removed) {
  if (!removed) return null;
  const parts = [];
  if (removed.lactose > 0) parts.push(removed.lactose + ' with lactose');
  if (removed.caffeine > 0) parts.push(removed.caffeine + ' over caffeine limit');
  if (removed.sugar > 0) parts.push(removed.sugar + ' high sugar');
  return parts.length ? 'Removed by your health rules: ' + parts.join(', ') : null;
}

function RecommendationError({ error, onRetry }) {
  if (error.code === 'ML_UNAVAILABLE') {
    return (
      <div className="alert alert-warning" role="alert">
        <div>
          <strong>Recommendations are not available right now.</strong>
          <p className="small" style={{ margin: '0.25rem 0 0' }}>
            {error.message}
          </p>
          <p className="small" style={{ margin: '0.25rem 0 0' }}>
            You can still order from the <Link to="/menu">menu</Link> as usual.
          </p>
        </div>
        <button type="button" className="btn btn-small" onClick={onRetry}>
          Retry
        </button>
      </div>
    );
  }
  if (error.code === 'PROFILE_INCOMPLETE') {
    return (
      <div className="alert alert-info" role="alert">
        <span>{error.message || 'Please complete your profile first.'}</span>
        <Link to="/profile" className="btn btn-small">
          Fill in your profile
        </Link>
      </div>
    );
  }
  return <ErrorMessage error={error} onRetry={onRetry} />;
}

function RecommendationCard({ rec, rank, onAdd, disabled }) {
  return (
    <li className="card product-card">
      <p className="rec-rank">#{rank}</p>
      <div className="row">
        <h3 className="product-name">{rec.productName}</h3>
        <strong className="price">{formatIdr(rec.priceIdr)}</strong>
      </div>
      <p className="score">match {formatPercent(rec.score)}</p>
      <div className="badges">
        <span className="badge">{categoryLabel(rec.category)}</span>
        {rec.caffeineMg <= DECAF_MAX_MG && <span className="badge badge-green">Decaf</span>}
        {rec.containsLactose ? (
          <span className="badge badge-amber">Contains lactose</span>
        ) : (
          <span className="badge badge-green">Lactose-free</span>
        )}
      </div>
      <dl className="facts">
        <div>
          <dt>Caffeine</dt>
          <dd>{rec.caffeineMg} mg</dd>
        </div>
        <div>
          <dt>Sugar</dt>
          <dd>{rec.sugarG} g</dd>
        </div>
      </dl>
      {rec.reason && <p className="reason">{rec.reason}</p>}
      <button type="button" className="btn btn-primary" onClick={() => onAdd(rec)} disabled={disabled}>
        Add to cart
      </button>
    </li>
  );
}

export default function RecommendationsPage() {
  const { add, items, isFull } = useCart();
  const [result, setResult] = useState(null);
  const [generating, setGenerating] = useState(false);
  const [error, setError] = useState(null);
  const [added, setAdded] = useState(null);

  const [history, setHistory] = useState(null);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyError, setHistoryError] = useState(null);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const list = await api('/recommendations/history');
      setHistory(Array.isArray(list) ? list : []);
    } catch (err) {
      setHistoryError(err);
    } finally {
      setHistoryLoading(false);
    }
  }, []);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  async function generate() {
    setGenerating(true);
    setError(null);
    setAdded(null);
    try {
      const r = await api('/recommendations', { method: 'POST' });
      setResult(r);
      if (r && Array.isArray(r.recommendations) && r.recommendations.length > 0) loadHistory();
    } catch (err) {
      setResult(null);
      setError(err);
    } finally {
      setGenerating(false);
    }
  }

  function handleAdd(rec) {
    add({ id: rec.productId, name: rec.productName, priceIdr: rec.priceIdr }, 1);
    setAdded(rec.productName);
  }

  const recs = result && Array.isArray(result.recommendations) ? result.recommendations : [];
  const removed = result ? removedText(result.removedByRules) : null;

  return (
    <div>
      <h1>Recommendations</h1>
      <p className="muted">
        Drinks picked for your taste profile, after your health rules (lactose, caffeine left today, sugar).
      </p>

      <div className="actions" style={{ marginBottom: '1rem' }}>
        <button type="button" className="btn btn-primary" onClick={generate} disabled={generating}>
          {generating ? 'Getting recommendations...' : result ? 'Get new recommendations' : 'Get recommendations'}
        </button>
      </div>

      {generating && <Loading text="Asking the recommendation service..." />}

      {!generating && error && <RecommendationError error={error} onRetry={generate} />}

      {added && (
        <div className="alert alert-success" role="status">
          <span>{added} added to your cart.</span>
          <Link to="/cart" className="btn btn-small">
            Go to cart
          </Link>
        </div>
      )}

      {!generating && result && (
        <section aria-label="Your recommendations">
          {recs.length === 0 ? (
            <Empty text={result.message || 'No product passes your health rules right now.'} />
          ) : (
            <ul className="grid list-plain">
              {recs.slice(0, 3).map((rec, i) => {
                const inCart = items.some((it) => it.productId === rec.productId);
                return (
                  <RecommendationCard
                    key={rec.productId}
                    rec={rec}
                    rank={i + 1}
                    onAdd={handleAdd}
                    disabled={isFull && !inCart}
                  />
                );
              })}
            </ul>
          )}
          {removed && <p className="muted small">{removed}</p>}
          {result.generatedAt && <p className="muted small">Generated {formatDateTime(result.generatedAt)}</p>}
        </section>
      )}

      <Disclaimer />

      <section className="card" aria-labelledby="history-title">
        <h2 id="history-title">Recent recommendations</h2>
        {historyLoading && !history ? (
          <Loading text="Loading history..." />
        ) : historyError ? (
          <ErrorMessage error={historyError} onRetry={loadHistory} />
        ) : !history || history.length === 0 ? (
          <Empty text="No recommendations yet." />
        ) : (
          <ul className="history-list">
            {history.map((run, i) => (
              <li key={(run.createdAt || '') + i}>
                <span className="muted small">{formatDateTime(run.createdAt)}</span>
                <ol>
                  {(run.items || [])
                    .slice()
                    .sort((a, b) => (a.rank || 0) - (b.rank || 0))
                    .map((item) => (
                      <li key={item.rank + '-' + item.productId}>
                        {item.productName} <span className="muted small">(match {formatPercent(item.score)})</span>
                      </li>
                    ))}
                </ol>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  );
}
