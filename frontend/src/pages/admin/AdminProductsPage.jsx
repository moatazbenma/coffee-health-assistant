import { useCallback, useEffect, useState } from 'react';
import { api } from '../../api.js';
import Loading from '../../components/Loading.jsx';
import ErrorMessage from '../../components/ErrorMessage.jsx';
import Empty from '../../components/Empty.jsx';
import { ProductFacts } from '../MenuPage.jsx';
import { CATEGORY_LABELS, formatIdr } from '../../format.js';

const CATEGORIES = Object.keys(CATEGORY_LABELS);
const FLAVORS = [
  ['sweetness', 'Sweetness'],
  ['bitterness', 'Bitterness'],
  ['acidity', 'Acidity'],
  ['milkiness', 'Milkiness'],
];

const EMPTY_FORM = {
  name: '',
  description: '',
  category: 'ESPRESSO',
  priceIdr: '',
  caffeineMg: '',
  sugarG: '',
  containsLactose: false,
  sweetness: 3,
  bitterness: 3,
  acidity: 3,
  milkiness: 3,
  available: true,
};

function toForm(p) {
  return {
    name: p.name ?? '',
    description: p.description ?? '',
    category: p.category ?? 'ESPRESSO',
    priceIdr: p.priceIdr == null ? '' : String(p.priceIdr),
    caffeineMg: p.caffeineMg == null ? '' : String(p.caffeineMg),
    sugarG: p.sugarG == null ? '' : String(p.sugarG),
    containsLactose: !!p.containsLactose,
    sweetness: p.sweetness ?? 3,
    bitterness: p.bitterness ?? 3,
    acidity: p.acidity ?? 3,
    milkiness: p.milkiness ?? 3,
    available: p.available ?? true,
  };
}

function toBody(f) {
  return {
    name: f.name.trim(),
    description: f.description.trim(),
    category: f.category,
    priceIdr: Number(f.priceIdr),
    caffeineMg: Number(f.caffeineMg),
    sugarG: Number(f.sugarG),
    containsLactose: f.containsLactose,
    sweetness: Number(f.sweetness),
    bitterness: Number(f.bitterness),
    acidity: Number(f.acidity),
    milkiness: Number(f.milkiness),
    available: f.available,
  };
}

// One form for "add" and "edit". Client-side ranges match the contract; the server validates again.
function ProductForm({ initial, onSave, onCancel, title }) {
  const [form, setForm] = useState(() => (initial ? toForm(initial) : EMPTY_FORM));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});

  function set(field, value) {
    setForm((f) => ({ ...f, [field]: value }));
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setFieldErrors({});
    try {
      await onSave(toBody(form));
    } catch (err) {
      setFieldErrors(err.fieldErrors || {});
      setError(err);
      setSaving(false);
    }
  }

  const fe = (name) => fieldErrors[name] && <span className="field-error">{fieldErrors[name]}</span>;
  const numberField = (name, label, min, max) => (
    <label>
      {label}
      <input
        type="number"
        inputMode="numeric"
        min={min}
        max={max}
        step={1}
        required
        value={form[name]}
        onChange={(e) => set(name, e.target.value)}
      />
      {fe(name)}
    </label>
  );

  return (
    <form onSubmit={handleSubmit} className="form card">
      <h2>{title}</h2>
      <label>
        Name
        <input value={form.name} onChange={(e) => set('name', e.target.value)} required minLength={1} maxLength={80} />
        {fe('name')}
      </label>
      <label>
        Description
        <textarea
          rows={2}
          value={form.description}
          onChange={(e) => set('description', e.target.value)}
          maxLength={300}
        />
        {fe('description')}
      </label>
      <label>
        Category
        <select value={form.category} onChange={(e) => set('category', e.target.value)} required>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>
              {CATEGORY_LABELS[c]}
            </option>
          ))}
        </select>
        {fe('category')}
      </label>
      <div className="form-grid">
        {numberField('priceIdr', 'Price (IDR)', 1, 10000000)}
        {numberField('caffeineMg', 'Caffeine (mg)', 0, 1000)}
        {numberField('sugarG', 'Sugar (g)', 0, 200)}
      </div>
      <div className="form-grid">
        {FLAVORS.map(([key, label]) => (
          <label key={key}>
            {label} (1-5)
            <select value={form[key]} onChange={(e) => set(key, Number(e.target.value))}>
              {[1, 2, 3, 4, 5].map((n) => (
                <option key={n} value={n}>
                  {n}
                </option>
              ))}
            </select>
            {fe(key)}
          </label>
        ))}
      </div>
      <label className="check">
        <input
          type="checkbox"
          checked={form.containsLactose}
          onChange={(e) => set('containsLactose', e.target.checked)}
        />
        Contains lactose
      </label>
      {fe('containsLactose')}
      <label className="check">
        <input type="checkbox" checked={form.available} onChange={(e) => set('available', e.target.checked)} />
        Available
      </label>
      {fe('available')}
      <ErrorMessage error={error} />
      <div className="actions">
        <button type="submit" className="btn btn-primary" disabled={saving}>
          {saving ? 'Saving...' : 'Save'}
        </button>
        <button type="button" className="btn" onClick={onCancel} disabled={saving}>
          Cancel
        </button>
      </div>
    </form>
  );
}

export default function AdminProductsPage() {
  const [products, setProducts] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [editing, setEditing] = useState(null); // null | 'new' | product
  const [busyId, setBusyId] = useState(null);
  const [rowErrors, setRowErrors] = useState({});
  const [notice, setNotice] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await api('/admin/products');
      setProducts(Array.isArray(list) ? list : []);
    } catch (err) {
      setError(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function replace(p) {
    setProducts((list) => (list || []).map((x) => (x.id === p.id ? p : x)));
  }

  async function save(body) {
    if (editing === 'new') {
      const created = await api('/admin/products', { method: 'POST', body });
      setProducts((list) => [...(list || []), created]);
      setNotice(created.name + ' added.');
    } else {
      const updated = await api('/admin/products/' + editing.id, { method: 'PUT', body });
      replace(updated);
      setNotice(updated.name + ' saved.');
    }
    setEditing(null);
  }

  async function rowAction(p, fn) {
    setBusyId(p.id);
    setNotice(null);
    setRowErrors((e) => ({ ...e, [p.id]: null }));
    try {
      await fn();
    } catch (err) {
      setRowErrors((e) => ({ ...e, [p.id]: err }));
    } finally {
      setBusyId(null);
    }
  }

  function toggle(p) {
    rowAction(p, async () => {
      const updated = await api('/admin/products/' + p.id + '/availability', {
        method: 'PATCH',
        body: { available: !p.available },
      });
      replace(updated);
    });
  }

  function remove(p) {
    if (!window.confirm('Delete ' + p.name + '? This cannot be undone.')) return;
    rowAction(p, async () => {
      try {
        await api('/admin/products/' + p.id, { method: 'DELETE' });
      } catch (err) {
        if (err.code === 'PRODUCT_HAS_ORDERS') {
          throw { message: 'This product has orders; make it unavailable instead' };
        }
        throw err;
      }
      setProducts((list) => (list || []).filter((x) => x.id !== p.id));
      setNotice(p.name + ' deleted.');
    });
  }

  const sorted = products ? [...products].sort((a, b) => a.name.localeCompare(b.name)) : [];

  return (
    <div>
      <div className="row">
        <h1>Products</h1>
        {editing === null && products !== null && (
          <button type="button" className="btn btn-primary" onClick={() => setEditing('new')}>
            Add product
          </button>
        )}
      </div>

      {notice && (
        <div className="alert alert-success" role="status">
          {notice}
        </div>
      )}

      {editing !== null && (
        <ProductForm
          key={editing === 'new' ? 'new' : editing.id}
          title={editing === 'new' ? 'Add product' : 'Edit ' + editing.name}
          initial={editing === 'new' ? null : editing}
          onSave={save}
          onCancel={() => setEditing(null)}
        />
      )}

      {loading && !products ? (
        <Loading text="Loading products..." />
      ) : error ? (
        <ErrorMessage error={error} onRetry={load} />
      ) : sorted.length === 0 ? (
        <div className="card">
          <Empty text="No products yet. Add the first one." />
        </div>
      ) : (
        <ul className="grid list-plain">
          {sorted.map((p) => (
            <li key={p.id} className={'card product-card' + (p.available ? '' : ' unavailable')}>
              <div className="row">
                <h2 className="product-name">{p.name}</h2>
                <strong className="price">{formatIdr(p.priceIdr)}</strong>
              </div>
              <span className={'badge ' + (p.available ? 'badge-green' : 'badge-grey')}>
                {p.available ? 'Available' : 'Unavailable'}
              </span>
              {p.description && <p>{p.description}</p>}
              <ProductFacts product={p} />
              <ErrorMessage error={rowErrors[p.id]} />
              <div className="actions">
                <button
                  type="button"
                  className="btn btn-small"
                  onClick={() => {
                    setNotice(null);
                    setEditing(p);
                    window.scrollTo({ top: 0, behavior: 'smooth' });
                  }}
                  disabled={busyId === p.id}
                >
                  Edit
                </button>
                <button type="button" className="btn btn-small" onClick={() => toggle(p)} disabled={busyId === p.id}>
                  {p.available ? 'Make unavailable' : 'Make available'}
                </button>
                <button
                  type="button"
                  className="btn btn-small btn-danger"
                  onClick={() => remove(p)}
                  disabled={busyId === p.id}
                >
                  Delete
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
