import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import Loading from '../components/Loading.jsx';
import ErrorMessage from '../components/ErrorMessage.jsx';

const FLAVORS = [
  ['sweetness', 'Sweetness'],
  ['bitterness', 'Bitterness'],
  ['acidity', 'Acidity'],
  ['milkiness', 'Milkiness'],
];

// Turns a ProfileDto into form state (numbers as strings for inputs).
function toForm(p) {
  return {
    name: p.name ?? '',
    age: p.age == null ? '' : String(p.age),
    caffeineSensitivity: p.caffeineSensitivity ?? 'MEDIUM',
    pregnant: !!p.pregnant,
    lactoseIntolerant: !!p.lactoseIntolerant,
    limitsSugar: !!p.limitsSugar,
    dailyCaffeineLimitMg: p.dailyCaffeineLimitMg == null ? '' : String(p.dailyCaffeineLimitMg),
    sweetness: p.sweetness ?? 3,
    bitterness: p.bitterness ?? 3,
    acidity: p.acidity ?? 3,
    milkiness: p.milkiness ?? 3,
  };
}

// Turns form state into the PUT /api/profile body.
function toBody(f) {
  return {
    name: f.name.trim(),
    age: f.age === '' ? null : Number(f.age),
    caffeineSensitivity: f.caffeineSensitivity,
    pregnant: f.pregnant,
    lactoseIntolerant: f.lactoseIntolerant,
    limitsSugar: f.limitsSugar,
    dailyCaffeineLimitMg: f.dailyCaffeineLimitMg === '' ? null : Number(f.dailyCaffeineLimitMg),
    sweetness: Number(f.sweetness),
    bitterness: Number(f.bitterness),
    acidity: Number(f.acidity),
    milkiness: Number(f.milkiness),
  };
}

export default function ProfilePage() {
  const [form, setForm] = useState(null);
  const [complete, setComplete] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState(null);
  const [fieldErrors, setFieldErrors] = useState({});
  const [saved, setSaved] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const p = await api('/profile');
      setForm(toForm(p));
      setComplete(!!p.complete);
    } catch (err) {
      setLoadError(err);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  function set(field, value) {
    setForm((f) => ({ ...f, [field]: value }));
    setSaved(false);
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setSaving(true);
    setSaveError(null);
    setFieldErrors({});
    setSaved(false);
    try {
      const p = await api('/profile', { method: 'PUT', body: toBody(form) });
      setForm(toForm(p));
      setComplete(!!p.complete);
      setSaved(true);
    } catch (err) {
      setFieldErrors(err.fieldErrors || {});
      setSaveError(err);
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <Loading text="Loading your profile..." />;
  if (loadError) return <ErrorMessage error={loadError} onRetry={load} />;

  const fe = (name) => fieldErrors[name] && <span className="field-error">{fieldErrors[name]}</span>;

  return (
    <div className="card">
      <h1>My Profile</h1>
      {!complete && (
        <div className="alert alert-info">Please enter your age and save to get recommendations.</div>
      )}
      <p className="muted">Your health data is private. Admins cannot see it.</p>

      <form onSubmit={handleSubmit} className="form">
        <fieldset>
          <legend>Personal</legend>
          <label>
            Name
            <input value={form.name} onChange={(e) => set('name', e.target.value)} required maxLength={80} />
            {fe('name')}
          </label>
          <label>
            Age
            <input
              type="number"
              inputMode="numeric"
              min={1}
              max={120}
              value={form.age}
              onChange={(e) => set('age', e.target.value)}
              required
            />
            {fe('age')}
          </label>
        </fieldset>

        <fieldset>
          <legend>Health</legend>
          <label>
            Caffeine sensitivity
            <select value={form.caffeineSensitivity} onChange={(e) => set('caffeineSensitivity', e.target.value)}>
              <option value="LOW">Low</option>
              <option value="MEDIUM">Medium</option>
              <option value="HIGH">High</option>
            </select>
            {fe('caffeineSensitivity')}
          </label>
          <label className="check">
            <input type="checkbox" checked={form.pregnant} onChange={(e) => set('pregnant', e.target.checked)} />
            Pregnant
          </label>
          {fe('pregnant')}
          <label className="check">
            <input
              type="checkbox"
              checked={form.lactoseIntolerant}
              onChange={(e) => set('lactoseIntolerant', e.target.checked)}
            />
            Lactose intolerant
          </label>
          {fe('lactoseIntolerant')}
          <label className="check">
            <input type="checkbox" checked={form.limitsSugar} onChange={(e) => set('limitsSugar', e.target.checked)} />
            I limit sugar
          </label>
          {fe('limitsSugar')}
          <label>
            Personal daily caffeine limit in mg (optional)
            <input
              type="number"
              inputMode="numeric"
              min={0}
              max={1000}
              placeholder="Leave empty to use the default"
              value={form.dailyCaffeineLimitMg}
              onChange={(e) => set('dailyCaffeineLimitMg', e.target.value)}
            />
            {fe('dailyCaffeineLimitMg')}
          </label>
        </fieldset>

        <fieldset>
          <legend>Flavor (1 = low, 5 = high)</legend>
          {FLAVORS.map(([key, label]) => (
            <label key={key}>
              <span className="slider-label">
                {label}: <strong>{form[key]}</strong>
              </span>
              <input
                type="range"
                min={1}
                max={5}
                step={1}
                value={form[key]}
                onChange={(e) => set(key, Number(e.target.value))}
              />
              {fe(key)}
            </label>
          ))}
        </fieldset>

        <ErrorMessage error={saveError} />
        {saved && (
          <div className="alert alert-success" role="status">
            Profile saved.
          </div>
        )}
        <button type="submit" className="btn btn-primary" disabled={saving}>
          {saving ? 'Saving...' : 'Save profile'}
        </button>
      </form>
    </div>
  );
}
