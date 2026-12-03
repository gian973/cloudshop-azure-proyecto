import { createContext, useContext, useEffect, useState, useCallback } from 'react'
import type { ReactNode } from 'react'
import { api, ApiError } from './api'
import type { Cart, Product, ShopConfig, User } from './types'

interface ShopState {
  user: User | null; cart: Cart; favorites: Product[]; config: ShopConfig;
  authOpen: boolean; setAuthOpen: (value: boolean) => void;
  cartOpen: boolean; setCartOpen: (value: boolean) => void;
  busy: boolean; toast: string; notify: (message: string) => void;
  refresh: () => Promise<void>; add: (product: Product, quantity?: number) => Promise<void>;
  updateItem: (id: number, quantity: number) => Promise<void>; removeItem: (id: number) => Promise<void>;
  favorite: (product: Product) => Promise<void>; requireUser: () => boolean;
}
const ShopContext = createContext<ShopState | null>(null)
export function ShopProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [cart, setCart] = useState<Cart>({ items: [], total: 0 })
  const [favorites, setFavorites] = useState<Product[]>([])
  const [config, setConfig] = useState<ShopConfig>({ currency: 'PEN', demoPaymentEnabled: false })
  const [authOpen, setAuthOpen] = useState(false)
  const [cartOpen, setCartOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [toast, setToast] = useState('')
  const notify = useCallback((message: string) => setToast(message), [])
  useEffect(() => { if (toast) { const timer = setTimeout(() => setToast(''), 4500); return () => clearTimeout(timer) } }, [toast])
  const refresh = useCallback(async () => {
    try {
      const account = await api<User>('/me')
      setUser(account)
      const [nextCart, nextFavorites] = await Promise.all([api<Cart>('/cart'), api<Product[]>('/wishlist')])
      setCart(nextCart); setFavorites(nextFavorites)
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) { setUser(null); setCart({ items: [], total: 0 }); setFavorites([]) }
      else throw error
    }
  }, [])
  useEffect(() => {
    void refresh().catch(() => notify('No pudimos recuperar tu cuenta. Recarga para intentarlo otra vez.'))
    void api<ShopConfig>('/shop-config').then(setConfig).catch(() => notify('La configuración de la tienda no está disponible.'))
  }, [refresh, notify])
  function requireUser() { if (user) return true; setCartOpen(false); setAuthOpen(true); return false }
  async function action(run: () => Promise<void>) {
    if (!requireUser() || busy) return
    setBusy(true)
    try { await run(); await refresh() }
    catch (error) { notify(error instanceof Error ? error.message : 'Ocurrió un error.'); if (error instanceof ApiError && error.status === 401) { await refresh(); setCartOpen(false); setAuthOpen(true) } }
    finally { setBusy(false) }
  }
  const value: ShopState = { user, cart, favorites, config, authOpen, setAuthOpen, cartOpen, setCartOpen, busy, toast, notify, refresh, requireUser,
    add: (product, quantity = 1) => action(async () => { await api('/cart/items', 'POST', { productId: product.id, quantity }); setCartOpen(true); notify(`${product.name} añadido al carrito`) }),
    updateItem: (id, quantity) => action(async () => { await api(`/cart/items/${id}`, 'PUT', { quantity }) }),
    removeItem: id => action(async () => { await api(`/cart/items/${id}`, 'DELETE'); notify('Producto eliminado del carrito') }),
    favorite: product => action(async () => { const exists = favorites.some(item => item.id === product.id); await api(exists ? `/wishlist/${product.id}` : '/wishlist', exists ? 'DELETE' : 'POST', exists ? undefined : { productId: product.id }); notify(exists ? 'Producto eliminado de favoritos' : 'Guardado en tus favoritos') }),
  }
  return <ShopContext.Provider value={value}>{children}</ShopContext.Provider>
}
export function useShop() { const value = useContext(ShopContext); if (!value) throw new Error('ShopProvider requerido'); return value }
