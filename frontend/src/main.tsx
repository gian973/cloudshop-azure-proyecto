import React, { useEffect, useState } from 'react'
import ReactDOM from 'react-dom/client'
import { ChevronUp, Check, ShieldCheck } from 'lucide-react'
import '@fontsource-variable/inter'
import './styles.css'
import { api } from './api'
import type { Category } from './types'
import { ShopProvider, useShop } from './store'
import { Brand, Header } from './components/Header'
import { Catalog, Favorites, Hero } from './components/Catalog'
import { ProductDetail } from './components/ProductDetail'
import { CartDrawer } from './components/CartDrawer'
import { Auth } from './components/Auth'
import { Checkout, OrderConfirmation } from './components/Checkout'

class ErrorBoundary extends React.Component<{ children: React.ReactNode }, { failed: boolean }> {
  state = { failed: false }
  static getDerivedStateFromError() { return { failed: true } }
  render() { return this.state.failed ? <main className="container empty"><h1>Hagamos otro intento</h1><p>No pudimos mostrar la tienda. Tus pedidos siguen guardados.</p><button className="button primary" onClick={() => location.reload()}>Recargar tienda</button></main> : this.props.children }
}
function App() {
  const shop = useShop()
  const [hash, setHash] = useState(location.hash)
  const [search, setSearch] = useState(new URLSearchParams(location.search).get('q') || '')
  const [categories, setCategories] = useState<Category[]>([])
  const [category, setCategory] = useState('')
  useEffect(() => { const change = () => setHash(location.hash); window.addEventListener('hashchange', change); return () => window.removeEventListener('hashchange', change) }, [])
  useEffect(() => { void api<Category[]>('/categories').then(setCategories).catch(() => shop.notify('No pudimos cargar las categorías. Puedes seguir buscando productos.')) }, [shop.notify])
  const productId = /^#product\/(\d+)/.exec(hash)?.[1]
  const orderId = /^#order\/(\d+)/.exec(hash)?.[1]
  const checkout = hash === '#checkout'
  const favorites = hash === '#favorites'
  const newest = hash === '#new'
  const home = !productId && !orderId && !checkout && !favorites
  useEffect(() => {
    if (hash === '#catalog' || hash === '#new') requestAnimationFrame(() => document.getElementById('catalog')?.scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' }))
    else if (!hash.endsWith('/reviews')) window.scrollTo({ top: 0, behavior: 'instant' })
    document.title = checkout ? 'Confirma tu pedido · CloudShop' : favorites ? 'Tus favoritos · CloudShop' : 'CloudShop — Tecnología que va contigo'
  }, [hash, checkout, favorites])
  return <><Header search={search} onSearch={setSearch} categories={categories} onCategory={setCategory} /><main id="main" tabIndex={-1}>
    {home && <>{!search && !hash && !category && <Hero categories={categories} onCategory={setCategory} />}<Catalog search={search} onSearch={setSearch} categories={categories} category={category} setCategory={setCategory} newest={newest} /></>}
    {productId && <ProductDetail id={Number(productId)} reviewFocus={hash.endsWith('/reviews')} />}
    {checkout && <Checkout />}{favorites && <Favorites />}{orderId && <OrderConfirmation id={Number(orderId)} />}
  </main><footer className="site-footer"><div className="container"><div className="footer-top"><div><Brand /><p>Tu próxima conexión empieza aquí.<br />Tecnología para tu día a día.</p></div><div><h2>Explora CloudShop</h2><a href="#catalog">Todos los productos</a><a href="#new">Novedades</a><a href="#favorites">Tus favoritos</a></div><div><h2>Tu cuenta</h2><button className="text-button" onClick={() => shop.user ? location.assign('/account') : shop.setAuthOpen(true)}>Mi cuenta</button><a href="/orders">Mis pedidos</a><a href="/addresses">Mis direcciones</a><a href="/notifications">Notificaciones</a></div><div className="footer-trust"><ShieldCheck size={24} /><h2>Una compra de demostración</h2><p>Precios en soles y stock visible.<br />Pago simulado, sin cobros reales.<br />Imágenes ilustrativas.</p><span>Perú · PEN · S/</span></div></div><div className="footer-bottom"><p>© {new Date().getFullYear()} CloudShop · Tienda de demostración · Pago simulado.</p><button className="text-button" onClick={() => window.scrollTo({ top: 0, behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'instant' : 'smooth' })}>Volver arriba <ChevronUp size={16} /></button></div></div></footer>
    {shop.cartOpen && <CartDrawer />}{shop.authOpen && <Auth />}
    <div className={`toast ${shop.toast ? 'visible' : ''}`} role="status" aria-live="polite">{shop.toast && <><Check size={18} /><span>{shop.toast}</span></>}</div>
  </>
}
ReactDOM.createRoot(document.getElementById('root')!).render(<React.StrictMode><ErrorBoundary><ShopProvider><App /></ShopProvider></ErrorBoundary></React.StrictMode>)
