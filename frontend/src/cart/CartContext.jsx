import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useAuth } from '../auth/AuthContext.jsx';

// The cart lives only in the browser (React state + localStorage so a refresh keeps it).
// name/priceIdr are a display copy for the UI only. Checkout sends only productId + quantity;
// the server calculates the real total from database prices.

const CartContext = createContext(null);
export const MAX_QTY = 20;
export const MAX_LINES = 20;

function storageKey(user) {
  return user ? 'cart:' + (user.id ?? user.email) : null;
}

function readStored(key) {
  if (!key) return [];
  try {
    const parsed = JSON.parse(localStorage.getItem(key) || '[]');
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((i) => i && Number.isInteger(i.productId) && Number.isInteger(i.quantity))
      .map((i) => ({ ...i, quantity: Math.min(MAX_QTY, Math.max(1, i.quantity)) }));
  } catch {
    return [];
  }
}

function clampQty(q) {
  return Math.min(MAX_QTY, Math.max(1, Math.round(Number(q) || 1)));
}

export function CartProvider({ children }) {
  const { user } = useAuth();
  const key = storageKey(user);
  const [state, setState] = useState(() => ({ key, items: readStored(key) }));

  // A different user (or logout) gets its own cart.
  let items = state.items;
  if (state.key !== key) {
    items = readStored(key);
    setState({ key, items });
  }

  useEffect(() => {
    if (!state.key) return;
    try {
      localStorage.setItem(state.key, JSON.stringify(state.items));
    } catch {
      // storage full or blocked: cart still works for this tab
    }
  }, [state]);

  const update = useCallback((fn) => setState((s) => ({ ...s, items: fn(s.items) })), []);

  const add = useCallback(
    (product, quantity = 1) =>
      update((list) => {
        const found = list.find((i) => i.productId === product.id);
        if (found) {
          return list.map((i) =>
            i.productId === product.id ? { ...i, quantity: clampQty(i.quantity + quantity) } : i,
          );
        }
        if (list.length >= MAX_LINES) return list;
        return [
          ...list,
          { productId: product.id, quantity: clampQty(quantity), name: product.name, priceIdr: product.priceIdr },
        ];
      }),
    [update],
  );

  const setQuantity = useCallback(
    (productId, quantity) =>
      update((list) => list.map((i) => (i.productId === productId ? { ...i, quantity: clampQty(quantity) } : i))),
    [update],
  );

  const remove = useCallback((productId) => update((list) => list.filter((i) => i.productId !== productId)), [update]);
  const clear = useCallback(() => update(() => []), [update]);

  const value = useMemo(() => {
    const count = items.reduce((sum, i) => sum + i.quantity, 0);
    const displayTotal = items.reduce((sum, i) => sum + i.quantity * (i.priceIdr || 0), 0);
    return { items, add, setQuantity, remove, clear, count, displayTotal, isFull: items.length >= MAX_LINES };
  }, [items, add, setQuantity, remove, clear]);

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart() {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error('useCart must be used inside CartProvider');
  return ctx;
}
