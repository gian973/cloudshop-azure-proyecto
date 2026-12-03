import { useEffect, useState } from 'react'
import { Heart, SlidersHorizontal, X, Headphones, ChevronDown, Pause, Play } from 'lucide-react'
import { api, money, productImage } from '../api'
import type { Category, Page, Product } from '../types'
import { useShop } from '../store'
import { Empty, Modal, Skeletons, TrustStrip } from './ui'

export function ProductCard({ product }: { product: Product }) {
  const shop = useShop()
  const saved = shop.favorites.some(item => item.id === product.id)
  return <article className="product-card"><div className="product-visual"><a href={`#product/${product.id}`} aria-label={`Ver ${product.name}`}><img src={productImage(product)} alt={product.imageUrl ? product.name : `${product.name} (imagen ilustrativa)`} width="640" height="640" loading="lazy" /></a>
    {product.stock === 0 && <span className="stock-badge sold-out">Agotado</span>}
    {product.stock > 0 && product.stock <= 5 && <span className="stock-badge">Últimas {product.stock} unidades</span>}
    <button className={`favorite-button ${saved ? 'is-saved' : ''}`} aria-label={`${saved ? 'Quitar' : 'Guardar'} ${product.name} ${saved ? 'de' : 'en'} favoritos`} aria-pressed={saved} disabled={shop.busy} onClick={() => void shop.favorite(product)}><Heart size={19} fill={saved ? 'currentColor' : 'none'} /></button></div>
    <div className="product-info"><p className="eyebrow">{product.categoryName}</p><h3><a href={`#product/${product.id}`}>{product.name}</a></h3>
      <strong className="price">{money(product.price)}</strong><p className={`product-stock ${product.stock === 0 ? 'unavailable' : ''}`}>{product.stock === 0 ? 'Agotado' : product.stock <= 5 ? `Últimas unidades · ${product.stock} disponibles` : `${product.stock} disponibles`}</p><button className="button primary" disabled={shop.busy || product.stock === 0} onClick={() => void shop.add(product)} aria-label={`Agregar ${product.name} al carrito`}>{product.stock === 0 ? 'Agotado' : 'Agregar al carrito'}</button>
    </div></article>
}
const categoryArt = (name: string) => /audio|tecnolog/i.test(name) ? 'headphones' : /escritorio/i.test(name) ? 'keyboard' : 'mouse'
export function Hero({ categories, onCategory }: { categories: Category[]; onCategory: (id: string) => void }) {
  const [slide, setSlide] = useState(0)
  const [paused, setPaused] = useState(() => matchMedia('(prefers-reduced-motion: reduce)').matches)
  const [products, setProducts] = useState<Product[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [retry, setRetry] = useState(0)
  useEffect(() => { let active = true; setLoading(true); setError(false); void api<Page<Product>>('/products').then(data => { if (active) setProducts(data.content) }).catch(() => { if (active) setError(true) }).finally(() => { if (active) setLoading(false) }); return () => { active = false } }, [retry])
  useEffect(() => { const motion = matchMedia('(prefers-reduced-motion: reduce)'); const change = () => { if (motion.matches) setPaused(true) }; motion.addEventListener('change', change); return () => motion.removeEventListener('change', change) }, [])
  useEffect(() => { if (paused) return; const timer = setInterval(() => setSlide(value => (value + 1) % 3), 6500); return () => clearInterval(timer) }, [paused])
  const slides = [
    { title: 'Dale play a tu mundo.', label: 'TU MÚSICA. TU MOMENTO.', text: 'Encuentra tu próxima conexión entre los productos de audio.', category: 'audio', art: 'headphones', style: 'audio', cta: 'Explorar audio' },
    { title: 'Tu espacio. Tus ideas.', label: 'ESPACIO PARA TUS IDEAS', text: 'Conoce los esenciales para acompañar tu día de trabajo.', category: 'escritorio', art: 'keyboard', style: 'desk', cta: 'Ver escritorio' },
    { title: 'Conecta a tu ritmo.', label: 'CONECTA CON TU DÍA', text: 'Explora accesorios y encuentra lo que encaja contigo.', category: 'accesorios', art: 'mouse', style: 'accessory', cta: 'Ver accesorios' },
  ]
  const current = slides[slide]
  const featured = products.find(product => product.categoryName.toLocaleLowerCase('es').includes(current.category))
  const select = (slug: string) => { onCategory(String(categories.find(item => item.slug === slug)?.id || '')); location.hash = '#catalog' }
  return <><section className="hero container" aria-label="Explora CloudShop"><div className="hero-carousel" role="region" aria-roledescription="carrusel" aria-label="Categorías destacadas" onMouseEnter={() => setPaused(true)} onFocusCapture={() => setPaused(true)}><div className={`hero-slide ${current.style}`} role="group" aria-roledescription="diapositiva" aria-label={`${slide + 1} de 3`}><div className="hero-copy"><p className="eyebrow">{current.label}</p><h1>{current.title}</h1><p>{current.text}</p>{featured && <div className="hero-feature"><span>{featured.name}</span><strong className="hero-price">{money(featured.price)}</strong></div>}<button className="button dark" onClick={() => select(current.category)}>{current.cta}</button></div><div className="hero-art"><img src={`/shop/images/${current.art}.svg`} alt={`Imagen ilustrativa de ${current.category}`} width="640" height="640" fetchPriority="high" /></div></div><div className="carousel-controls"><button aria-label={paused ? 'Reproducir carrusel' : 'Pausar carrusel'} onClick={() => setPaused(!paused)}>{paused ? <Play size={16} /> : <Pause size={16} />}</button>{slides.map((item, index) => <button key={item.art} aria-label={`Mostrar banner ${index + 1}: ${item.title}`} aria-pressed={slide === index} onClick={() => { setSlide(index); setPaused(true) }}><span className="carousel-dot" /></button>)}</div><span className="hero-image-note">Imágenes ilustrativas</span></div></section>
    <div className="container"><TrustStrip /></div><section className="category-showcase container" aria-label="Compra por categoría"><div className="section-heading"><h2>Encuentra tu categoría</h2><a className="text-button" href="#catalog" onClick={() => onCategory('')}>Ver todo</a></div><div className="category-circles">{categories.map(item => <button className="category-circle" key={item.id} onClick={() => select(item.slug)}><span><img src={`/shop/images/${categoryArt(item.name)}.svg`} alt="" width="80" height="80" /></span>{item.name}</button>)}</div></section>
    <section className="selection container"><div className="section-heading"><div><p className="eyebrow">ELIGE TU PRÓXIMA CONEXIÓN</p><h2>Selección del catálogo</h2></div><a className="text-button" href="#catalog">Ver catálogo</a></div>{loading ? <Skeletons /> : error ? <Empty title="No pudimos cargar la selección" description="Intenta nuevamente o explora el catálogo."><button className="button secondary" onClick={() => setRetry(retry + 1)}>Reintentar</button></Empty> : products.length ? <div className="product-rail" aria-label="Selección de productos">{products.map(product => <ProductCard key={product.id} product={product} />)}</div> : <Empty title="Pronto habrá productos" description="El catálogo de demostración está vacío." />}</section>
    <section className="category-banners container" aria-label="Más categorías"><a className="category-banner" href="#catalog" onClick={() => onCategory(String(categories.find(item => item.slug === 'audio')?.id || ''))}><div><p className="eyebrow">QUE SUENE A TI</p><h2>Tu música va contigo.</h2><span className="banner-link">Explorar audio</span></div><img src="/shop/images/earbuds.svg" alt="" width="300" height="240" /></a><a className="category-banner" href="#catalog" onClick={() => onCategory(String(categories.find(item => item.slug === 'escritorio')?.id || ''))}><div><p className="eyebrow">DALE OTRO AIRE A TU ESPACIO</p><h2>Haz lugar para tus ideas.</h2><span className="banner-link">Explorar escritorio</span></div><img src="/shop/images/stand.svg" alt="" width="300" height="240" /></a></section></>
}
export function Catalog({ search, onSearch, categories, category, setCategory, newest = false }: { search: string; onSearch: (q: string) => void; categories: Category[]; category: string; setCategory: (id: string) => void; newest?: boolean }) {
  const [sort, setSort] = useState(newest ? 'newest' : 'relevance')
  const [min, setMin] = useState('')
  const [max, setMax] = useState('')
  const [inStock, setInStock] = useState(false)
  const [page, setPage] = useState(0)
  const [mobileFilters, setMobileFilters] = useState(false)
  const [result, setResult] = useState<Page<Product> | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  useEffect(() => { setPage(0) }, [category, search, min, max, inStock, sort])
  useEffect(() => { setSort(newest ? 'newest' : 'relevance') }, [newest])
  useEffect(() => {
    let active = true
    setLoading(true); setError('')
    const timer = setTimeout(() => {
      const params = new URLSearchParams({ q: search, sort, inStock: String(inStock), page: String(page) })
      if (category) params.set('categoryId', category)
      if (min) params.set('minPrice', min)
      if (max) params.set('maxPrice', max)
      void api<Page<Product>>(`/products?${params}`).then(data => { if (active) setResult(data) }).catch(error => { if (active) setError(error instanceof Error ? error.message : 'No pudimos cargar los productos.') }).finally(() => { if (active) setLoading(false) })
    }, 180)
    return () => { active = false; clearTimeout(timer) }
  }, [category, search, min, max, inStock, sort, page, retry])
  function clear() { setCategory(''); setMin(''); setMax(''); setInStock(false); onSearch(''); setPage(0) }
  const filtered = Boolean(category || min || max || inStock || search)
  const filters = <><div className="filter-heading"><h3>Filtrar por</h3>{filtered && <button className="text-button" onClick={clear}>Limpiar</button>}</div>
    <fieldset><legend>Categorías</legend><label className="radio-label"><input type="radio" name={mobileFilters ? 'mobile-category' : 'category'} checked={!category} onChange={() => setCategory('')} />Todos los productos</label>{categories.map(item => <label className="radio-label" key={item.id}><input type="radio" name={mobileFilters ? 'mobile-category' : 'category'} checked={category === String(item.id)} onChange={() => setCategory(String(item.id))} />{item.name}</label>)}</fieldset>
    <fieldset><legend>Precio en soles</legend><div className="price-inputs"><label>Desde<input aria-label="Precio mínimo" type="number" min="0" step="0.01" value={min} placeholder="S/ 0" onChange={event => setMin(event.target.value)} /></label><label>Hasta<input aria-label="Precio máximo" type="number" min="0" step="0.01" value={max} placeholder="S/" onChange={event => setMax(event.target.value)} /></label></div></fieldset>
    <fieldset><legend>Disponibilidad</legend><label className="check-label"><input type="checkbox" checked={inStock} onChange={event => setInStock(event.target.checked)} />Solo productos con stock</label></fieldset>
    <div className="filter-note"><Headphones size={25} /><strong>Elige a tu ritmo</strong><p>Compara, guarda tus favoritos y vuelve cuando quieras.</p></div></>
  return <section className="catalog container" id="catalog"><div className="section-heading"><div><p className="eyebrow">TECNOLOGÍA PARA TU DÍA A DÍA</p><h2>{search ? `Resultados para “${search}”` : newest ? 'Novedades' : 'Catálogo'}</h2></div></div>
    <div className="catalog-layout"><aside className="filters desktop-filters">{!mobileFilters && filters}</aside><div className="catalog-results"><div className="results-toolbar"><span className="result-count" aria-live="polite">{loading ? 'Buscando tu próxima elección…' : `${result?.totalElements ?? 0} productos`}</span><button className="filter-toggle" onClick={() => setMobileFilters(true)}><SlidersHorizontal size={17} />Filtros{filtered && <span className="filter-indicator" />}</button><label className="sort-select"><span>Ordenar por:</span><select aria-label="Ordenar productos" value={sort} onChange={event => setSort(event.target.value)}><option value="relevance">Relevancia</option><option value="price-asc">Menor precio</option><option value="price-desc">Mayor precio</option><option value="newest">Novedades</option></select><ChevronDown size={15} /></label></div>
      {filtered && <div className="active-filters">{search && <button onClick={() => onSearch('')}>{search}<X size={14} /></button>}{category && <button onClick={() => setCategory('')}>{categories.find(item => String(item.id) === category)?.name}<X size={14} /></button>}{inStock && <button onClick={() => setInStock(false)}>Con stock<X size={14} /></button>}</div>}
      {loading ? <Skeletons /> : error ? <Empty title="Hagamos otro intento" description={error}><button className="button primary" onClick={() => setRetry(retry + 1)}>Volver a cargar</button></Empty> : !result?.content.length ? <Empty title="Tu próxima elección aún te espera" description="No encontramos productos con estos filtros. Prueba otra categoría o amplía el rango de precio."><button className="button secondary" onClick={clear}>Ver todos los productos</button></Empty> : <><div className="product-grid">{result.content.map(product => <ProductCard key={product.id} product={product} />)}</div>{result.totalPages > 1 && <nav className="pagination" aria-label="Páginas de productos"><button className="button secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Anterior</button><span>{page + 1} de {result.totalPages}</span><button className="button secondary" disabled={page + 1 >= result.totalPages} onClick={() => setPage(page + 1)}>Siguiente</button></nav>}</>}
    </div></div>
    {mobileFilters && <Modal title="Encuentra lo que buscas" drawer onClose={() => setMobileFilters(false)}><div className="filters">{filters}</div><button className="button primary w-full" onClick={() => setMobileFilters(false)}>{loading ? 'Actualizando…' : `Ver ${result?.totalElements ?? 0} productos`}</button></Modal>}
  </section>
}
export function Editorial() { return <section className="editorial container"><div className="editorial-art"><img src="/shop/images/workspace.svg" alt="Ilustración de un escritorio con teclado, monitor y accesorios" width="840" height="600" loading="lazy" /></div><div className="editorial-copy"><p className="eyebrow">UN ESPACIO MÁS TUYO</p><h2>Pequeños cambios.<br />Grandes ideas.</h2><p>Haz espacio para lo que te inspira. Encuentra los esenciales que acompañan tu forma de crear.</p><a className="button dark" href="#new">Explorar las novedades</a></div></section> }
export function Favorites() {
  const shop = useShop()
  return <section className="container favorites-page"><p className="eyebrow">GUÁRDALO PARA DESPUÉS</p><h1>Tus favoritos</h1><p className="muted mb-8">Buenas elecciones que merecen una segunda mirada.</p>{!shop.user ? <Empty title="Tus favoritos, siempre a mano" description="Inicia sesión para guardar los productos que más te gustan."><button className="button primary" onClick={() => shop.setAuthOpen(true)}>Iniciar sesión</button></Empty> : !shop.favorites.length ? <Empty title="Tu lista empieza con un corazón" description="Pulsa el corazón de cualquier producto para guardarlo aquí."><a className="button primary" href="#catalog">Explorar productos</a></Empty> : <div className="product-grid">{shop.favorites.map(product => <ProductCard key={product.id} product={product} />)}</div>}</section>
}
