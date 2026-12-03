import { useState } from 'react'
import type { FormEvent } from 'react'
import { Eye, EyeOff, LockKeyhole } from 'lucide-react'
import { api, ApiError, login } from '../api'
import { useShop } from '../store'
import { Modal } from './ui'

export function Auth() {
  const { setAuthOpen, refresh, notify } = useShop()
  const [register, setRegister] = useState(false)
  const [visible, setVisible] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError(''); setBusy(true)
    const data = new FormData(event.currentTarget)
    const email = String(data.get('email')).trim(), password = String(data.get('password'))
    try {
      if (register && !String(data.get('fullName')).trim()) throw new Error('Escribe tu nombre completo.')
      if (register && (password.length < 10 || !/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9]).+$/.test(password))) {
        throw new Error('La contraseña debe tener al menos 10 caracteres e incluir mayúscula, minúscula, número y símbolo.')
      }
      if (register) await api('/register', 'POST', { fullName: String(data.get('fullName')).trim(), email, password })
      await login(email, password); await refresh(); setAuthOpen(false); notify(register ? 'Tu cuenta está lista. Bienvenido a CloudShop.' : 'Qué bueno tenerte de vuelta.')
    } catch (error) {
      const labels: Record<string, string> = { fullName: 'Nombre completo', email: 'Correo electrónico', password: 'Contraseña' }
      setError(error instanceof ApiError && Object.keys(error.fieldErrors).length
        ? Object.entries(error.fieldErrors).map(([field, message]) => `${labels[field] || field}: ${message}`).join('. ')
        : error instanceof Error ? error.message : 'No pudimos iniciar sesión.')
    }
    finally { setBusy(false) }
  }
  return <Modal title={register ? 'Crea tu cuenta' : 'Ingresa a CloudShop'} onClose={() => setAuthOpen(false)}>
    <p className="muted mb-6">{register ? 'Crea tu cuenta para guardar favoritos y seguir tus pedidos.' : 'Ingresa para continuar con tu compra.'}</p>
    <form className="form-stack" onSubmit={submit}>
      {register && <label>Nombre completo<input name="fullName" autoComplete="name" required maxLength={100} /></label>}
      <label>Correo electrónico<input name="email" type="email" autoComplete="email" placeholder="tu@correo.com" required maxLength={150} /></label>
      <label>Contraseña<span className="password-input"><input name="password" type={visible ? 'text' : 'password'} autoComplete={register ? 'new-password' : 'current-password'} required minLength={register ? 10 : 1} maxLength={72} aria-describedby={register ? 'password-help' : undefined} /><button type="button" className="icon-button" aria-label={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'} onClick={() => setVisible(!visible)}>{visible ? <EyeOff size={19} /> : <Eye size={19} />}</button></span></label>
      {register && <small id="password-help" className="muted">Usa entre 10 y 72 caracteres, con mayúscula, minúscula, número y símbolo.</small>}
      {error && <p className="error-message" role="alert">{error}</p>}
      <button className="button primary w-full" disabled={busy}>{busy ? 'Un momento…' : register ? 'Crear mi cuenta' : 'Iniciar sesión'}</button>
    </form>
    <p className="auth-switch">{register ? '¿Ya tienes una cuenta?' : '¿Es tu primera visita?'} <button className="text-button" onClick={() => { setRegister(!register); setError('') }}>{register ? 'Inicia sesión' : 'Crea tu cuenta'}</button></p>
    <p className="secure-note"><LockKeyhole size={15} /> Tu contraseña se guarda cifrada.</p>
  </Modal>
}
