import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useCart } from '../cart/CartContext.jsx';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';
import Empty from '../components/Empty.jsx';
import { categoryLabel, DECAF_MAX_MG, formatIdr } from '../format.js';

export function ProductFacts({ product }) {
  const p = product;
  return (
    <>
      <div className="badges">
        <span className="badge">{categoryLabel(p.category)}</span>
        {p.caffeineMg <= DECAF_MAX_MG && <span className="badge badge-green">Decaf</span>}
        {p.containsLactose ? (
          <span className="badge badge-amber">Contains lactose</span>
        ) : (
          <span className="badge badge-green">Lactose-free</span>
        )}
      </div>
      <dl className="facts">
        <div>
          <dt>Caffeine</dt>
          <dd>{p.caffeineMg} mg</dd>
        </div>
        <div>
          <dt>Sugar</dt>
          <dd>{p.sugarG} g</dd>
        </div>
      </dl>
      <p className="flavors muted">
        Sweetness {p.sweetness}/5 · Bitterness {p.bitterness}/5 · Acidity {p.acidity}/5 · Milkiness {p.milkiness}/5
      </p>
    </>
  );
}

export default function MenuPage() {
  const { user } = useAuth();
  const { add, items, isFull } = useCart();
  const [categories, setCategories] = useState([]);
  const [category, setCategory] = useState('');
  const [products, setProducts] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [added, setAdded] = useState(null);

  useEffect(() => {
    api('/products/categories')
      .then((c) => setCategories(Array.isArray(c) ? c : []))
      .catch(() => setCategories([])); // filter just stays hidden; product error is shown below
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const query = category ? '?category=' + encodeURIComponent(category) : '';
      setProducts(await api('/products' + query));
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, [category]);

  useEffect(() => {
    load();
  }, [load]);

  const isCustomer = user && user.role === 'CUSTOMER';

  function handleAdd(p) {
    add(p, 1);
    setAdded(p.name);
  }

  return (
    <div>
      <h1>Menu</h1>

      {categories.length > 0 && (
        <div className="filters" role="group" aria-label="Filter by category">
          <button
            type="button"
            className={'btn btn-small' + (category === '' ? ' btn-primary' : '')}
            aria-pressed={category === ''}
            onClick={() => setCategory('')}
          >
            All
          </button>
          {categories.map((c) => (
            <button
              key={c}
              type="button"
              className={'btn btn-small' + (category === c ? ' btn-primary' : '')}
              aria-pressed={category === c}
              onClick={() => setCategory(c)}
            >
              {categoryLabel(c)}
            </button>
          ))}
        </div>
      )}

      {added && isCustomer && (
        <div className="alert alert-success" role="status">
          <span>{added} added to your cart.</span>
          <Link to="/cart" className="btn btn-small">
            Go to cart
          </Link>
        </div>
      )}

      {loading ? (
        <Loading text="Loading the menu..." />
      ) : error ? (
        <ErrorMessage error={error} onRetry={load} />
      ) : !products || products.length === 0 ? (
        <Empty text={category ? 'No drinks in this category right now.' : 'No drinks available right now.'} />
      ) : (
        <ul className="grid list-plain">
          {products.map((p) => {
            const inCart = items.some((i) => i.productId === p.id);
            return (
              <li key={p.id} className="card product-card">
                <div className="row">
                  <h2 className="product-name">{p.name}</h2>
                  <strong className="price">{formatIdr(p.priceIdr)}</strong>
                </div>
                {p.description && <p>{p.description}</p>}
                <ProductFacts product={p} />
                {isCustomer && (
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => handleAdd(p)}
                    disabled={isFull && !inCart}
                    title={isFull && !inCart ? 'Your cart can hold at most 20 different drinks' : undefined}
                  >
                    Add to cart
                  </button>
                )}
                {!user && (
                  <Link to="/login" state={{ from: '/menu' }} className="btn">
                    Log in to order
                  </Link>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
