import { useEffect, useRef, useState } from 'react'
import { Search, ShoppingBag, Heart, UserRound, Menu, X, ChevronDown, LogOut, Package, LayoutDashboard, FlaskConical } from 'lucide-react'
import { api, logout, money, productImage } from '../api'
import type { Category, Page, Product } from '../types'
import { useShop } from '../store'

export function Brand() { return <a href="/shop/" className="brand" aria-label="CloudShop, inicio"><span className="brand-symbol">c<span /></span>cloudshop<span className="brand-period">.</span></a> }
export function Header({ search, onSearch, categories, onCategory }: { search: string; onSearch: (value: string) => void; categories: Category[]; onCategory: (id: string) => void }) {
  const shop = useShop()
  const [input, setInput] = useState(search)
  const [focused, setFocused] = useState(false)
  const [suggestions, setSuggestions] = useState<Product[]>([])
  const [menu, setMenu] = useState(false)
  const [account, setAccount] = useState(false)
  const [recent, setRecent] = useState<string[]>(() => { try { return JSON.parse(localStorage.getItem('cloudshop-searches') || '[]') as string[] } catch { return [] } })
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => setInput(search), [search])
  useEffect(() => {
    const controller = new AbortController()
    const timer = setTimeout(() => {
      if (input.trim()) void api<Page<Product>>(`/products?q=${encodeURIComponent(input)}`).then(result => { if (!controller.signal.aborted) setSuggestions(result.content.slice(0, 4)) }).catch(() => setSuggestions([]))
      else setSuggestions([])
    }, 200)
    return () => { clearTimeout(timer); controller.abort() }
  }, [input])
  useEffect(() => {
    function outside(event: PointerEvent) { if (!box.current?.contains(event.target as Node)) setFocused(false) }
    document.addEventListener('pointerdown', outside); return () => document.removeEventListener('pointerdown', outside)
  }, [])
  function submit(value = input) {
    const next = value.trim(); onSearch(next); setFocused(false); setMenu(false); location.hash = '#catalog'
    if (next) { const values = [next, ...recent.filter(item => item !== next)].slice(0, 4); setRecent(values); try { localStorage.setItem('cloudshop-searches', JSON.stringify(values)) } catch { /* Search remains available without local storage. */ } }
  }
  const count = shop.cart.items.reduce((total, item) => total + item.quantity, 0)
  return <><a className="skip-link" href="#main" onClick={event => { event.preventDefault(); document.getElementById('main')?.focus(); document.getElementById('main')?.scrollIntoView() }}>Saltar al contenido</a>
    <header className="site-header"><div className="announcement"><FlaskConical size={14} /><span>Tienda de demostración · Pago simulado</span></div><div className="header-main container"><button className="icon-button mobile-menu" aria-label={menu ? 'Cerrar categorías' : 'Abrir categorías'} aria-expanded={menu} aria-controls="category-menu" onClick={() => setMenu(!menu)}>{menu ? <X /> : <Menu />}</button><Brand /><button className="categories-button" aria-expanded={menu} aria-controls="category-menu" onClick={() => setMenu(!menu)}><Menu size={18} /> Categorías <ChevronDown size={14} /></button>
      <div className="search-wrap" ref={box} onKeyDown={event => { if (event.key === 'Escape') setFocused(false) }}>
        <form role="search" onSubmit={event => { event.preventDefault(); submit() }}><input aria-label="Buscar productos" placeholder="Busca tu próxima conexión" value={input} onChange={event => { setInput(event.target.value); setFocused(true) }} onFocus={() => setFocused(true)} aria-expanded={focused} aria-controls="search-suggestions" autoComplete="off" />{input && <button type="button" className="clear-search" aria-label="Limpiar búsqueda" onClick={() => { setInput(''); submit('') }}><X size={17} /></button>}<button className="search-submit" aria-label="Buscar" type="submit"><Search size={22} /></button></form>
        {focused && <div className="search-suggestions" id="search-suggestions"><p className="eyebrow">{input.trim() ? 'Productos' : 'Explora a tu ritmo'}</p>
          {input.trim() ? suggestions.length ? suggestions.map(product => <a key={product.id} href={`#product/${product.id}`} onClick={() => setFocused(false)}><img src={productImage(product)} alt="" width="44" height="44" /><span>{product.name}</span><strong>{money(product.price)}</strong></a>) : <p className="muted">No encontramos coincidencias. Prueba otra búsqueda.</p>
            : <>{recent.length > 0 && <div className="recent-searches">{recent.map(value => <button key={value} onClick={() => { setInput(value); submit(value) }}>{value}</button>)}</div>}<button className="text-button" onClick={() => submit('')}>Ver todo el catálogo</button></>}
          {input.trim() && <button className="text-button" onClick={() => submit()}>Ver resultados para “{input}”</button>}</div>}
      </div>
      <div className="header-actions"><a href="#favorites" className="icon-button favorites-link" aria-label="Mis favoritos"><Heart size={22} /></a>
        <div className="account-wrap"><button className="account-button" onClick={() => shop.user ? setAccount(!account) : shop.setAuthOpen(true)} aria-expanded={account} aria-label={shop.user ? 'Menú de mi cuenta' : 'Iniciar sesión'}><UserRound size={22} /><span><small>{shop.user ? 'Hola,' : 'Bienvenido'}</small><strong>{shop.user ? shop.user.fullName.split(' ')[0] : 'Mi cuenta'}</strong></span></button>
          {account && shop.user && <div className="account-menu" onKeyDown={event => { if (event.key === 'Escape') setAccount(false) }}><a href="/orders"><Package size={18} />Mis pedidos</a><a href="/account"><UserRound size={18} />Mi perfil</a>{shop.user.role === 'ADMIN' && <a href="/admin"><LayoutDashboard size={18} />Administración</a>}<button onClick={() => { void logout().then(shop.refresh).then(() => { setAccount(false); shop.notify('Sesión cerrada') }).catch(error => shop.notify(String(error))) }}><LogOut size={18} />Cerrar sesión</button></div>}</div>
        <button className="cart-button" onClick={() => shop.setCartOpen(true)} aria-label={`Abrir carrito, ${count} productos`}><ShoppingBag size={22} /><span className="cart-count">{count}</span></button>
      </div></div>
      <div className="category-bar"><nav className="category-nav container" aria-label="Navegación principal"><a href="#catalog" onClick={() => { onCategory(''); submit('') }}>Todo el catálogo</a>{categories.map(category => <a key={category.id} href="#catalog" onClick={() => { onSearch(''); onCategory(String(category.id)); setMenu(false) }}>{category.name}</a>)}<a href="#new" onClick={() => { onSearch(''); onCategory(''); setMenu(false) }}>Novedades</a><span className="nav-caption">Tecnología para tu día a día · Precios en S/</span></nav></div>
      {menu && <div className="category-menu" id="category-menu" onKeyDown={event => { if (event.key === 'Escape') setMenu(false) }}><div className="container"><button onClick={() => { onCategory(''); submit('') }}>Todos los productos</button>{categories.map(category => <button key={category.id} onClick={() => { onSearch(''); onCategory(String(category.id)); setMenu(false); location.hash = '#catalog' }}>{category.name}</button>)}<button onClick={() => { setMenu(false); shop.setAuthOpen(true) }}>Mi cuenta</button></div></div>}
    </header></>
}
