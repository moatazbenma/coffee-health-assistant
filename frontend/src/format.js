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
