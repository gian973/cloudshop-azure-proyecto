import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Check, CheckCircle2, ChevronRight, MapPin, Plus, ShieldCheck, ShoppingBag, CreditCard } from 'lucide-react'
import { api, money, productImage } from '../api'
import type { Address, Order } from '../types'
import { useShop } from '../store'
import { Empty } from './ui'

export function Checkout() {
  const shop = useShop()
  const [addresses, setAddresses] = useState<Address[]>([])
  const [selected, setSelected] = useState<number | null>(null)
  const [newAddress, setNewAddress] = useState(false)
  const [token, setToken] = useState('')
  const [coupon, setCoupon] = useState('')
  const [busy, setBusy] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [retry, setRetry] = useState(0)
  useEffect(() => {
    if (!shop.user) return
    let active = true
    setLoading(true); setError('')
    void Promise.all([api<Address[]>('/addresses'), api<{ checkoutToken: string }>('/checkout/token')]).then(([saved, response]) => {
      if (!active) return
      setAddresses(saved); setSelected(saved.find(item => item.defaultAddress)?.id ?? saved[0]?.id ?? null); setNewAddress(saved.length === 0)
      let checkoutToken = response.checkoutToken
      try { checkoutToken = sessionStorage.getItem(`cloudshop-checkout-${shop.user!.id}`) || checkoutToken; sessionStorage.setItem(`cloudshop-checkout-${shop.user!.id}`, checkoutToken) } catch { /* In-memory token still prevents double submissions. */ }
      setToken(checkoutToken)
    }).catch(error => { if (active) setError(error instanceof Error ? error.message : 'No pudimos preparar tu compra.') }).finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [shop.user?.id, retry])
  async function saveAddress(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError('')
    const data = new FormData(event.currentTarget)
    try {
      const address = await api<Address>('/addresses', 'POST', { ...Object.fromEntries(data.entries()), makeDefault: data.get('makeDefault') === 'on' })
      setAddresses([...addresses, address]); setSelected(address.id); setNewAddress(false); shop.notify('Dirección guardada')
    } catch (error) { setError(error instanceof Error ? error.message : 'No pudimos guardar la dirección.') }
    finally { setBusy(false) }
  }
  async function placeOrder() {
    if (!selected || !token || busy) return
    setBusy(true); setError('')
    try {
      const order = await api<Order>('/orders', 'POST', { addressId: selected, checkoutToken: token, couponCode: coupon.trim() || null })
      try { sessionStorage.removeItem(`cloudshop-checkout-${shop.user!.id}`) } catch { /* Optional browser persistence. */ }
      await shop.refresh(); location.hash = `#order/${order.id}`
    } catch (error) { setError(error instanceof Error ? error.message : 'No pudimos crear el pedido. Puedes reintentar sin duplicarlo.') }
    finally { setBusy(false) }
  }
  if (!shop.user) return <div className="container"><Empty title="Tu compra, un paso más cerca" description="Inicia sesión para seleccionar tu dirección y revisar el pedido."><button className="button primary" onClick={() => shop.setAuthOpen(true)}>Iniciar sesión</button></Empty></div>
  if (!shop.cart.items.length) return <div className="container"><Empty title="Tu carrito está vacío" description="Elige un producto para continuar con tu compra."><a className="button primary" href="#catalog">Explorar productos</a></Empty></div>
  return <section className="container checkout-page"><nav className="breadcrumbs" aria-label="Ruta de compra"><a href="#catalog">Tienda</a><ChevronRight size={13} /><button className="text-button" onClick={() => shop.setCartOpen(true)}>Carrito</button><ChevronRight size={13} /><span>Confirmar pedido</span></nav><p className="eyebrow">FINALIZA TU COMPRA DE DEMOSTRACIÓN</p><h1>Confirma tu pedido</h1><p className="demo-notice">Tienda de demostración · Pago simulado, sin tarjeta ni cobros reales.</p><ol className="checkout-steps" aria-label="Pasos de compra"><li>1. Cuenta</li><li aria-current="step">2. Dirección y resumen</li><li>3. Pago simulado</li></ol><div className="checkout-layout"><div className="checkout-main"><section className="checkout-section"><h2><span className="step-number"><Check size={16} /></span> Tu cuenta</h2><div className="checkout-account"><strong>{shop.user.fullName}</strong><span>{shop.user.email}</span><span className="secure-note"><ShieldCheck size={15} />Sesión iniciada</span></div></section>
      <section className="checkout-section"><h2><MapPin size={21} /> Dirección de entrega</h2>{loading ? <div className="skeleton h-32" aria-label="Cargando direcciones" /> : <>{addresses.map(address => <label className={`address-option ${selected === address.id ? 'selected' : ''}`} key={address.id}><input type="radio" name="delivery-address" value={address.id} checked={selected === address.id} onChange={() => setSelected(address.id)} /><span><strong>{address.alias}{address.defaultAddress && <small> · Predeterminada</small>}</strong><span>{address.street}</span><span>{address.district}, {address.city}, {address.department}</span></span></label>)}
        {!newAddress && <button className="text-button add-address" onClick={() => setNewAddress(true)}><Plus size={17} /> Agregar otra dirección</button>}
        {newAddress && <form className="form-stack address-form" onSubmit={saveAddress}><div className="form-row"><label>Nombre de la dirección<input name="alias" placeholder="Casa, trabajo…" required maxLength={50} autoComplete="section-shipping nickname" /></label><label>Departamento<input name="department" placeholder="Lima" required maxLength={100} autoComplete="address-level1" /></label></div><label>Calle y número<input name="street" placeholder="Av. Principal 123, departamento 401" required maxLength={150} autoComplete="street-address" /></label><div className="form-row"><label>Ciudad<input name="city" placeholder="Lima" required maxLength={100} autoComplete="address-level2" list="cities" /><datalist id="cities"><option value="Lima" /><option value="Arequipa" /><option value="Cusco" /><option value="Trujillo" /></datalist></label><label>Distrito<input name="district" placeholder="Tu distrito" required maxLength={100} autoComplete="address-level3" /></label></div><div className="form-row"><label>Código postal (opcional)<input name="postalCode" maxLength={10} autoComplete="postal-code" /></label><label>Referencia (opcional)<input name="reference" maxLength={200} /></label></div><label className="check-label"><input name="makeDefault" type="checkbox" defaultChecked={!addresses.length} />Usar como dirección predeterminada</label><div className="flex gap-3"><button className="button dark" disabled={busy}>{busy ? 'Guardando…' : 'Guardar dirección'}</button>{addresses.length > 0 && <button className="button secondary" type="button" onClick={() => setNewAddress(false)}>Cancelar</button>}</div></form>}
      </>}</section><section className="checkout-section"><h2><CreditCard size={21} /> Confirmación y pago</h2><p>Primero crearemos tu pedido. No se realiza ningún cobro al confirmar.</p><div className="checkout-payment-note">{shop.config.demoPaymentEnabled ? 'Después podrás confirmar un pago de prueba. No necesitas tarjeta ni se descontará dinero.' : 'La tienda no tiene habilitada una pasarela de pago en línea. Consulta el estado del pedido desde tu cuenta.'}</div></section>
      {error && <div className="error-message" role="alert">{error}{!token && <button className="text-button" onClick={() => setRetry(retry + 1)}> Reintentar</button>}</div>}</div>
      <aside className="order-summary"><h2>Resumen de tu pedido</h2><div className="checkout-items">{shop.cart.items.map(item => <div key={item.id}><img src={productImage(item)} alt={item.productName} width="64" height="64" /><span><strong>{item.productName}</strong><small>Cantidad: {item.quantity}</small></span><strong>{money(item.subtotal)}</strong></div>)}</div><label className="coupon-label">¿Tienes un cupón?<input value={coupon} onChange={event => setCoupon(event.target.value)} placeholder="Ingresa tu código" maxLength={50} /></label><p className="small muted">Si es válido, el descuento se aplicará al crear el pedido y aparecerá en su detalle.</p><div className="summary-line"><span>Subtotal de productos</span><strong>{money(shop.cart.total)}</strong></div><div className="summary-line muted"><span>Tipo de compra</span><span>Demostración</span></div><div className="summary-total"><span>Total antes del cupón</span><strong>{money(shop.cart.total)}</strong></div><p className="small muted">El importe indicado corresponde a los productos. No se realizan cobros reales.</p><button className="button primary w-full" disabled={busy || loading || !selected || !token || newAddress} onClick={() => void placeOrder()}><ShoppingBag size={19} />{busy ? 'Confirmando…' : 'Crear mi pedido'}</button>{newAddress && <p className="small muted">Guarda tu dirección para continuar.</p>}<p className="secure-note"><ShieldCheck size={15} /> Una confirmación sin sorpresas.</p></aside></div></section>
}

export function OrderConfirmation({ id }: { id: number }) {
  const shop = useShop()
  const [order, setOrder] = useState<Order | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  useEffect(() => { let active = true; void api<Order>(`/orders/${id}`).then(data => { if (active) setOrder(data) }).catch(error => { if (active) setError(error instanceof Error ? error.message : 'No pudimos cargar el pedido.') }); return () => { active = false } }, [id])
  async function pay() {
    setBusy(true); setError('')
    try { await api(`/orders/${id}/demo-payment`, 'POST'); setOrder(await api<Order>(`/orders/${id}`)); shop.notify('Pago de prueba confirmado. No se ha cobrado dinero.') }
    catch (error) { setError(error instanceof Error ? error.message : 'No pudimos confirmar el pago.') }
    finally { setBusy(false) }
  }
  if (!order) return <div className="container"><Empty title={error ? 'No pudimos abrir el pedido' : 'Preparando tu confirmación'} description={error || 'Un momento, estamos consultando tu pedido.'}><a className="button secondary" href="/orders">Ver mis pedidos</a></Empty></div>
  return <section className="container confirmation"><CheckCircle2 size={56} className="confirmation-icon" /><p className="eyebrow">GRACIAS POR ELEGIR CLOUDSHOP</p><h1>{order.status === 'PAID' ? 'Tu pedido está confirmado.' : 'Tu pedido fue creado.'}</h1><p className="muted">Guarda esta referencia para consultar su estado.</p><div className="confirmation-card"><div className="summary-line"><span>Número de pedido</span><strong>{order.orderNumber}</strong></div><div className="summary-line"><span>Estado</span><span className="status-pill">{{ PENDING_PAYMENT: 'Pendiente de pago', PAID: 'Pagado', CANCELLED: 'Cancelado', SHIPPED: 'Enviado', DELIVERED: 'Entregado' }[order.status] || order.status}</span></div>{order.discountAmount > 0 && <div className="summary-line"><span>Descuento aplicado</span><strong>− {money(order.discountAmount)}</strong></div>}<div className="summary-total"><span>Total de productos</span><strong>{money(order.total)}</strong></div><p><MapPin size={18} />{order.deliveryAddress}</p></div>
    {order.status === 'PENDING_PAYMENT' && <p className="muted">Aún no se ha realizado ningún cobro.</p>}{shop.config.demoPaymentEnabled && order.status === 'PENDING_PAYMENT' && <><p className="demo-notice">El siguiente botón confirma un pago simulado. No solicita tarjeta ni cobra dinero.</p><button className="button primary" disabled={busy} onClick={() => void pay()}>{busy ? 'Confirmando…' : 'Confirmar pago de prueba'}</button></>}{error && <p role="alert" className="error-message">{error}</p>}<div className="confirmation-actions"><a className="button secondary" href="/orders">Mis pedidos</a><a className="text-button" href="#catalog">Seguir explorando</a></div></section>
}
