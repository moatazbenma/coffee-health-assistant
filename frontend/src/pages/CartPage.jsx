import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { MAX_QTY, useCart } from '../cart/CartContext.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Empty from '../components/Empty.jsx';
import { formatIdr } from '../format.js';

export default function CartPage() {
  const { items, setQuantity, remove, clear, displayTotal } = useCart();
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function checkout() {
    setBusy(true);
    setError(null);
    try {
      // Only ids and quantities: the server loads prices from the database.
      const body = { items: items.map((i) => ({ productId: i.productId, quantity: i.quantity })) };
      const order = await api('/orders', { method: 'POST', body });
      clear();
      if (order && order.payment && order.payment.id != null) {
        navigate('/payment/' + order.payment.id);
      } else {
        navigate('/orders');
      }
    } catch (err) {
      if (err.code === 'PRODUCT_UNAVAILABLE') {
        setError({
          message:
            (err.message ? err.message + ' ' : '') +
            'One or more drinks in your cart are no longer available. Please remove them and try again.',
        });
      } else {
        setError(err);
      }
      setBusy(false);
    }
  }

  if (items.length === 0) {
    return (
      <div className="card">
        <h1>Cart</h1>
        <Empty text="Your cart is empty.">
          <Link to="/menu" className="btn btn-primary">
            Browse the menu
          </Link>
        </Empty>
      </div>
    );
  }

  return (
    <div className="card">
      <h1>Cart</h1>
      <ul className="list">
        {items.map((i) => (
          <li key={i.productId} className="cart-line">
            <div className="row">
              <strong>{i.name}</strong>
              <span>{formatIdr(i.priceIdr * i.quantity)}</span>
            </div>
            <div className="row">
              <span className="muted">{formatIdr(i.priceIdr)} each</span>
              <div className="qty" aria-label={'Quantity of ' + i.name}>
                <button
                  type="button"
                  className="btn btn-small"
                  aria-label="Decrease quantity"
                  onClick={() => setQuantity(i.productId, i.quantity - 1)}
                  disabled={busy || i.quantity <= 1}
                >
                  -
                </button>
                <span className="qty-value">{i.quantity}</span>
                <button
                  type="button"
                  className="btn btn-small"
                  aria-label="Increase quantity"
                  onClick={() => setQuantity(i.productId, i.quantity + 1)}
                  disabled={busy || i.quantity >= MAX_QTY}
                >
                  +
                </button>
                <button
                  type="button"
                  className="btn btn-small btn-danger"
                  onClick={() => remove(i.productId)}
                  disabled={busy}
                >
                  Remove
                </button>
              </div>
            </div>
          </li>
        ))}
      </ul>

      <div className="total row">
        <span>
          Estimated total <span className="muted">(estimated — final total is calculated by the server)</span>
        </span>
        <strong>{formatIdr(displayTotal)}</strong>
      </div>

      <ErrorMessage error={error} />

      <div className="actions">
        <button type="button" className="btn btn-primary" onClick={checkout} disabled={busy}>
          {busy ? 'Placing order...' : 'Checkout'}
        </button>
        <Link to="/menu" className="btn">
          Add more drinks
        </Link>
      </div>
    </div>
  );
}
