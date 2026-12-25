import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import QRCode from 'qrcode';
import { api } from '../api.js';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import { formatDateTime, formatIdr } from '../format.js';

const POLL_MS = 2000;

function formatCountdown(ms) {
  if (ms <= 0) return '0:00';
  const total = Math.floor(ms / 1000);
  const m = Math.floor(total / 60);
  const s = total % 60;
  return m + ':' + String(s).padStart(2, '0');
}

// Shows the payment exactly as the backend returns it. This page never sets the status itself:
// it only asks the backend to simulate the provider, then polls GET /api/payments/{id}.
export default function PaymentPage() {
  const { paymentId } = useParams();
  const [payment, setPayment] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [qr, setQr] = useState(null);
  const [now, setNow] = useState(() => Date.now());
  const alive = useRef(true);

  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  // Every GET gets a number. A simulate call bumps the number, so a poll that started before
  // (or during) the simulate call cannot overwrite the newer status when it comes back late.
  const requestSeq = useRef(0);
  const simulating = useRef(false);

  const load = useCallback(async () => {
    if (simulating.current) return; // the simulate call will load the fresh status itself
    const seq = ++requestSeq.current;
    const isCurrent = () => alive.current && seq === requestSeq.current && !simulating.current;
    try {
      const p = await api('/payments/' + encodeURIComponent(paymentId));
      if (!isCurrent()) return;
      setPayment(p);
      setLoadError(null);
    } catch (err) {
      if (isCurrent()) setLoadError(err);
    } finally {
      if (alive.current) setLoading(false);
    }
  }, [paymentId]);

  // First load (and reload when the id in the URL changes).
  useEffect(() => {
    setLoading(true);
    setPayment(null);
    load();
  }, [load]);

  const status = payment ? payment.status : null;

  // Poll every 2 s while PENDING. Stops on PAID/FAILED/EXPIRED and on unmount.
  useEffect(() => {
    if (status !== 'PENDING') return undefined;
    const timer = setInterval(load, POLL_MS);
    return () => clearInterval(timer);
  }, [status, load]);

  // Countdown clock while PENDING.
  useEffect(() => {
    if (status !== 'PENDING') return undefined;
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [status]);

  // QR image from the fake payload.
  const qrPayload = payment ? payment.qrPayload : null;
  useEffect(() => {
    if (!qrPayload) {
      setQr(null);
      return undefined;
    }
    let cancelled = false;
    QRCode.toDataURL(qrPayload, { width: 240, margin: 2 })
      .then((url) => {
        if (!cancelled) setQr(url);
      })
      .catch(() => {
        if (!cancelled) setQr(null);
      });
    return () => {
      cancelled = true;
    };
  }, [qrPayload]);

  async function simulate(outcome) {
    setBusy(true);
    setActionError(null);
    simulating.current = true;
    requestSeq.current += 1; // ignore any poll that is still in flight
    let result = null;
    let failure = null;
    try {
      result = await api('/payments/' + encodeURIComponent(paymentId) + '/simulate', {
        method: 'POST',
        body: { outcome },
      });
    } catch (err) {
      failure = err;
    } finally {
      requestSeq.current += 1; // also ignore polls that started during the call
      simulating.current = false;
    }
    if (!alive.current) return;
    if (failure) {
      if (failure.code === 'PAYMENT_NOT_PENDING') {
        setActionError({ message: 'This payment is no longer pending.' });
      } else {
        setActionError(failure);
      }
      await load(); // show the real status from the backend
    } else if (result && result.status) {
      setPayment(result);
    } else {
      await load();
    }
    if (alive.current) setBusy(false);
  }

  const banner = (
    <div className="sim-banner" role="note">
      Simulated QRIS - no real payment
    </div>
  );

  if (loading) {
    return (
      <div>
        {banner}
        <Loading text="Loading payment..." />
      </div>
    );
  }

  if (!payment) {
    const notFound = loadError && loadError.status === 404;
    return (
      <div>
        {banner}
        <div className="card">
          <h1>Payment</h1>
          {notFound ? (
            <p>This payment does not exist or is not yours.</p>
          ) : (
            <ErrorMessage error={loadError} onRetry={load} />
          )}
          <Link to="/orders">Go to My Orders</Link>
        </div>
      </div>
    );
  }

  const expiresMs = payment.expiresAt ? new Date(payment.expiresAt).getTime() - now : 0;

  return (
    <div>
      {banner}
      <div className="card narrow payment-card">
        <div className="row">
          <h1>Payment</h1>
          <StatusBadge status={payment.status} />
        </div>

        {loadError && <ErrorMessage error={loadError} onRetry={load} />}

        <dl className="facts">
          <div>
            <dt>Reference</dt>
            <dd className="mono">{payment.reference}</dd>
          </div>
          <div>
            <dt>Amount</dt>
            <dd>
              <strong>{formatIdr(payment.amountIdr)}</strong>
            </dd>
          </div>
          <div>
            <dt>Order</dt>
            <dd>#{payment.orderId}</dd>
          </div>
        </dl>

        {payment.status === 'PENDING' && (
          <>
            <div className="qr">
              {qr ? (
                <img src={qr} alt={'Simulated QRIS code for ' + payment.reference} width={240} height={240} />
              ) : (
                <Loading text="Drawing QR code..." />
              )}
              <p className="muted small">This QR code is fake and cannot be paid with a real app.</p>
            </div>
            <p>
              Expires in <strong>{formatCountdown(expiresMs)}</strong>
              <span className="muted"> (at {formatDateTime(payment.expiresAt)})</span>
            </p>
            {expiresMs <= 0 && <p className="muted">Waiting for the server to confirm the expiry...</p>}

            <ErrorMessage error={actionError} />
            <div className="actions">
              <button type="button" className="btn btn-primary" onClick={() => simulate('PAID')} disabled={busy}>
                {busy ? 'Please wait...' : 'Simulate payment'}
              </button>
              <button type="button" className="btn btn-danger" onClick={() => simulate('FAILED')} disabled={busy}>
                Simulate failed payment
              </button>
            </div>
            <p className="muted small">Checking the payment status every 2 seconds...</p>
          </>
        )}

        {payment.status === 'PAID' && (
          <>
            <div className="alert alert-success" role="status">
              Payment received{payment.paidAt ? ' at ' + formatDateTime(payment.paidAt) : ''}. Thank you!
            </div>
            <ErrorMessage error={actionError} />
            <div className="actions">
              <Link to="/orders" className="btn btn-primary">
                My Orders
              </Link>
              <Link to="/caffeine" className="btn">
                My Caffeine
              </Link>
            </div>
          </>
        )}

        {(payment.status === 'FAILED' || payment.status === 'EXPIRED') && (
          <>
            <div className="alert alert-error" role="alert">
              {payment.status === 'FAILED'
                ? 'The payment failed. Your order was not paid.'
                : 'The payment expired (15 minutes). Your order was not paid.'}
            </div>
            <ErrorMessage error={actionError} />
            <div className="actions">
              <Link to="/menu" className="btn btn-primary">
                Back to the menu
              </Link>
              <Link to="/cart" className="btn">
                Go to cart
              </Link>
              <Link to="/orders" className="btn">
                My Orders
              </Link>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
