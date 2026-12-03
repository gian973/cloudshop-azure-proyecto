import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { ChevronRight, Heart, ShoppingBag, ZoomIn, ShieldCheck, MapPin, Package, Check, Star } from 'lucide-react'
import { api, money, productImage } from '../api'
import type { Page, Product, Review } from '../types'
import { useShop } from '../store'
import { Empty, Modal, Quantity, Stars } from './ui'
import { ProductCard } from './Catalog'

export function ProductDetail({ id, reviewFocus }: { id: number; reviewFocus: boolean }) {
  const shop = useShop()
  const [product, setProduct] = useState<Product | null>(null)
  const [reviews, setReviews] = useState<Page<Review> | null>(null)
  const [related, setRelated] = useState<Product[]>([])
  const [quantity, setQuantity] = useState(1)
  const [zoom, setZoom] = useState(false)
  const [error, setError] = useState('')
  const [reviewError, setReviewError] = useState('')
  const [rating, setRating] = useState(5)
  const [reviewBusy, setReviewBusy] = useState(false)
  const [reviewSent, setReviewSent] = useState(false)
  const [reviewPage, setReviewPage] = useState(0)
  useEffect(() => {
    let active = true
    setProduct(null); setError(''); setQuantity(1); setReviewPage(0); setReviewSent(false)
    void api<Product>(`/products/${id}`).then(data => {
      if (!active) return
      setProduct(data)
      void api<Page<Product>>(`/products?categoryId=${data.categoryId}`).then(result => { if (active) setRelated(result.content.filter(item => item.id !== id).slice(0, 3)) }).catch(() => setRelated([]))
    }).catch(error => { if (active) setError(error instanceof Error ? error.message : 'No encontramos este producto.') })
    return () => { active = false }
  }, [id])
  useEffect(() => {
    let active = true
    void api<Page<Review>>(`/products/${id}/reviews?page=${reviewPage}`).then(data => { if (active) setReviews(data) }).catch(() => { if (active) setReviewError('No pudimos cargar las opiniones. Recarga para intentarlo de nuevo.') })
    return () => { active = false }
  }, [id, reviewPage])
  useEffect(() => { if (reviewFocus && product) requestAnimationFrame(() => document.getElementById('product-reviews')?.scrollIntoView({ behavior: 'smooth' })) }, [reviewFocus, product])
  async function review(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setReviewError(''); setReviewBusy(true)
    const data = new FormData(event.currentTarget)
    try { await api('/reviews', 'POST', { productId: id, rating, comment: data.get('comment') }); setReviewSent(true); shop.notify('Gracias. Tu opinión se publicará después de la revisión.') }
    catch (error) { setReviewError(error instanceof Error ? error.message : 'No pudimos guardar tu opinión.') }
    finally { setReviewBusy(false) }
  }
  if (error) return <div className="container"><Empty title="Este producto no está disponible" description={error}><a className="button primary" href="#catalog">Volver al catálogo</a></Empty></div>
  if (!product) return <div className="container detail-skeleton" aria-busy="true" aria-label="Cargando producto"><div className="skeleton" /><div><div className="skeleton skeleton-line" /><div className="skeleton skeleton-line" /></div></div>
  const saved = shop.favorites.some(item => item.id === id)
  return <div className="container product-page"><nav className="breadcrumbs" aria-label="Ruta de navegación"><a href="#catalog">Inicio</a><ChevronRight size={13} /><a href="#catalog">{product.categoryName}</a><ChevronRight size={13} /><span>{product.name}</span></nav>
    <div className="product-detail"><div className="gallery"><button className="gallery-main" onClick={() => setZoom(true)} aria-label={`Ampliar imagen de ${product.name}`}><img src={productImage(product)} alt={product.name} width="640" height="640" fetchPriority="high" /><span className="zoom-label"><ZoomIn size={18} /> Ampliar</span></button><div className="gallery-bottom"><button className="thumbnail" onClick={() => setZoom(true)} aria-label="Ver imagen del producto"><img src={productImage(product)} alt="Vista del producto" width="64" height="64" /></button><span className="muted">{product.sku.startsWith('DEMO-') ? 'Imagen ilustrativa del producto de demostración' : 'Pulsa la imagen para verla con más detalle'}</span></div></div>
      <section className="buy-box"><p className="eyebrow">{product.categoryName} · CLOUDSHOP</p><h1>{product.name}</h1><a className="detail-review-link" href={`#product/${id}/reviews`}><Star size={16} /> {reviews?.totalElements ? `${reviews.totalElements} opiniones` : 'Sé el primero en opinar'}</a><p className="detail-price">{money(product.price)}</p><p className={`availability ${product.stock > 0 ? '' : 'unavailable'}`}><span />{product.stock > 0 ? `${product.stock} unidades disponibles` : 'Temporalmente agotado'}</p><p className="detail-intro">{product.description}</p>
        <div className="purchase-controls"><label>Cantidad<Quantity value={quantity} max={product.stock} onChange={setQuantity} disabled={!product.stock} /></label><button className={`icon-button detail-favorite ${saved ? 'is-saved' : ''}`} aria-label={saved ? 'Quitar de favoritos' : 'Guardar en favoritos'} aria-pressed={saved} disabled={shop.busy} onClick={() => void shop.favorite(product)}><Heart size={23} fill={saved ? 'currentColor' : 'none'} /></button></div>
        <button className="button primary w-full add-main" disabled={shop.busy || product.stock === 0} onClick={() => void shop.add(product, quantity)}><ShoppingBag size={20} />{product.stock ? 'Agregar al carrito' : 'Producto agotado'}{product.stock > 0 && <span>{money(product.price * quantity)}</span>}</button>
        <div className="buy-trust"><p><ShieldCheck size={19} /><span><strong>Una compra clara</strong>Precios y disponibilidad antes de confirmar.</span></p><p><MapPin size={19} /><span><strong>Tus direcciones guardadas</strong>Selecciona una dirección al crear el pedido.</span></p><p><Package size={19} /><span><strong>Todo en un lugar</strong>Sigue tus pedidos desde tu cuenta.</span></p></div>
        <p className="demo-notice">Tienda de demostración · Pago simulado. No se realizan cobros reales. Imagen ilustrativa.</p>
        <details open><summary>Descripción del producto</summary><p>{product.description}</p></details><details><summary>Detalles de tu elección</summary><table className="specifications"><caption className="sr-only">Datos disponibles de {product.name}</caption><tbody><tr><th scope="row">Categoría</th><td>{product.categoryName}</td></tr><tr><th scope="row">Referencia</th><td>{product.sku}</td></tr><tr><th scope="row">Disponibilidad</th><td>{product.stock} unidades</td></tr></tbody></table></details>
      </section></div>
    <section className="reviews-section" id="product-reviews"><div className="section-heading"><div><p className="eyebrow">EXPERIENCIAS DE LA COMUNIDAD</p><h2>Opiniones sobre este producto</h2></div><span className="muted">{reviews?.totalElements ?? 0} opiniones publicadas</span></div>
      <div className="reviews-layout"><div>{reviews?.content.length ? <>{reviews.content.map(item => <article className="review" key={item.id}><div className="review-header"><span className="review-avatar">{item.userName.slice(0, 1)}</span><div><strong>{item.userName}</strong><Stars rating={item.rating} /></div>{item.verifiedPurchase && <span className="verified"><Check size={13} />Compra verificada</span>}</div><p>{item.comment}</p><small className="muted">{new Date(item.createdAt).toLocaleDateString('es-PE')}</small></article>)}{reviews.totalPages > 1 && <div className="pagination"><button className="button secondary" disabled={!reviewPage} onClick={() => setReviewPage(reviewPage - 1)}>Anterior</button><span>{reviewPage + 1} / {reviews.totalPages}</span><button className="button secondary" disabled={reviewPage + 1 >= reviews.totalPages} onClick={() => setReviewPage(reviewPage + 1)}>Siguiente</button></div>}</> : <div className="no-reviews"><Star size={28} /><h3>Cada experiencia cuenta</h3><p>Aún no hay opiniones publicadas sobre este producto.</p></div>}</div>
        <div className="review-form"><h3>¿Ya lo probaste?</h3><p className="muted">Comparte tu experiencia después de comprarlo.</p>{reviewSent ? <p className="success-message"><Check size={18} /> Opinión enviada para revisión.</p> : shop.user ? <form className="form-stack" onSubmit={review}><label>Tu valoración<select value={rating} onChange={event => setRating(Number(event.target.value))}>{[5,4,3,2,1].map(n => <option key={n} value={n}>{n} {n === 1 ? 'estrella' : 'estrellas'}</option>)}</select></label><label>Tu experiencia<textarea name="comment" required minLength={3} maxLength={2000} rows={3} placeholder="¿Qué te pareció?" /></label><button className="button secondary" disabled={reviewBusy}>{reviewBusy ? 'Enviando…' : 'Enviar opinión'}</button></form> : <button className="button secondary" onClick={() => shop.setAuthOpen(true)}>Ingresar para opinar</button>}{reviewError && <p className="error-message" role="alert">{reviewError}</p>}</div></div>
    </section>
    {related.length > 0 && <section className="related"><div className="section-heading"><div><p className="eyebrow">SIGUE EXPLORANDO</p><h2>También podría ir contigo</h2></div></div><div className="product-grid">{related.map(item => <ProductCard key={item.id} product={item} />)}</div></section>}
    <div className="mobile-buy-bar"><span><small>Tu próxima elección</small><strong>{money(product.price * quantity)}</strong></span><button className="button primary" disabled={shop.busy || !product.stock} onClick={() => void shop.add(product, quantity)}><ShoppingBag size={18} />{product.stock ? 'Agregar al carrito' : 'Agotado'}</button></div>
    {zoom && <Modal title={product.name} onClose={() => setZoom(false)} wide><img className="zoom-image" src={productImage(product)} alt={product.name} width="1000" height="1000" /></Modal>}
  </div>
}
