import { useEffect, useRef } from 'react'
import type { ReactNode } from 'react'
import { Minus, Plus, Star, X, PackageSearch, ShieldCheck, Heart, LockKeyhole } from 'lucide-react'

export function Modal({ title, children, onClose, drawer = false, wide = false }: { title: string; children: ReactNode; onClose: () => void; drawer?: boolean; wide?: boolean }) {
  const dialog = useRef<HTMLDialogElement>(null)
  const close = useRef(onClose)
  close.current = onClose
  useEffect(() => {
    const previous = document.activeElement as HTMLElement | null
    const element = dialog.current!
    const oldOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    element.showModal()
    return () => { element.close(); document.body.style.overflow = oldOverflow; previous?.focus() }
  }, [])
  return <dialog ref={dialog} className={`modal ${drawer ? 'drawer' : ''} ${wide ? 'modal-wide' : ''}`} aria-label={title}
    onCancel={event => { event.preventDefault(); close.current() }} onClick={event => { if (event.target === event.currentTarget) close.current() }}>
    <div className="modal-content"><div className="modal-heading"><h2>{title}</h2><button className="icon-button" aria-label="Cerrar" onClick={onClose}><X size={22} /></button></div>{children}</div>
  </dialog>
}
export function Quantity({ value, max, onChange, disabled = false }: { value: number; max: number; onChange: (n: number) => void; disabled?: boolean }) {
  return <div className="quantity"><button aria-label="Reducir cantidad" disabled={disabled || value <= 1} onClick={() => onChange(value - 1)}><Minus size={16} /></button>
    <output aria-label="Cantidad" className="tabular-nums">{value}</output><button aria-label="Aumentar cantidad" disabled={disabled || value >= max} onClick={() => onChange(value + 1)}><Plus size={16} /></button></div>
}
export function Stars({ rating, count }: { rating: number; count?: number }) {
  return <span className="rating" aria-label={`${rating.toFixed(1)} de 5${count === undefined ? '' : `, ${count} reseñas`}`}>
    {Array.from({ length: 5 }, (_, n) => <Star key={n} size={14} fill={n < Math.round(rating) ? 'currentColor' : 'none'} />)}
    {count !== undefined && <span className="muted">({count})</span>}</span>
}
export function Empty({ title, description, children }: { title: string; description: string; children?: ReactNode }) {
  return <div className="empty"><PackageSearch size={42} strokeWidth={1.3} /><h2>{title}</h2><p>{description}</p>{children}</div>
}
export function TrustStrip() {
  return <div className="trust-strip"><div><ShieldCheck /><span><strong>Precios claros, en soles</strong><small>Consulta el stock antes de elegir</small></span></div>
    <div><Heart /><span><strong>Guarda tus favoritos</strong><small>Vuelve a lo que más te gusta</small></span></div>
    <div><LockKeyhole /><span><strong>Tus pedidos, a la mano</strong><small>Consulta su estado desde tu cuenta</small></span></div></div>
}
export function Skeletons() { return <div className="product-grid" aria-label="Cargando productos" aria-busy="true">{Array.from({ length: 6 }, (_, n) => <div className="skeleton-card" key={n}><div className="skeleton skeleton-image" /><div className="skeleton skeleton-line" /><div className="skeleton skeleton-line short" /></div>)}</div> }
