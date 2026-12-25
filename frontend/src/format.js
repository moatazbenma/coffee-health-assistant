// Small display helpers. Money is IDR as a whole number; times are ISO-8601 strings.

const idr = new Intl.NumberFormat('id-ID');

// 32000 -> "Rp 32.000"
export function formatIdr(amount) {
  if (amount == null || Number.isNaN(Number(amount))) return '-';
  return 'Rp ' + idr.format(Number(amount));
}

// ISO instant -> local date and time, e.g. "25/12/2026, 10.00"
export function formatDateTime(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '-';
  return d.toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' });
}

export const CATEGORY_LABELS = {
  ESPRESSO: 'Espresso',
  MILK_COFFEE: 'Milk coffee',
  COLD_COFFEE: 'Cold coffee',
  TEA: 'Tea',
  NON_COFFEE: 'Non-coffee',
};

export function categoryLabel(c) {
  return CATEGORY_LABELS[c] || c;
}

// Caffeine at or below this is shown as "Decaf".
export const DECAF_MAX_MG = 5;

// Plain Asia/Jakarta calendar date "2026-12-25" -> "Fri 25" (no time zone shift).
export function formatShortDay(isoDate) {
  if (!isoDate || typeof isoDate !== 'string') return '-';
  const [y, m, d] = isoDate.split('-').map(Number);
  if (!y || !m || !d) return isoDate;
  const date = new Date(y, m - 1, d);
  const weekday = date.toLocaleDateString('en-GB', { weekday: 'short' });
  return weekday + ' ' + d;
}

// 0.87 -> "87%"
export function formatPercent(score) {
  if (score == null || Number.isNaN(Number(score))) return '-';
  return Math.round(Number(score) * 100) + '%';
}
