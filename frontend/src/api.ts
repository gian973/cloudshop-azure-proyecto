interface Token { headerName: string; token: string }
let csrfToken: Token | null = null
export class ApiError extends Error {
  constructor(public status: number, message: string, public fieldErrors: Record<string, string> = {}) { super(message) }
}
export async function csrf(refresh = false): Promise<Token> {
  if (!csrfToken || refresh) {
    const response = await fetch('/api/csrf', { credentials: 'same-origin', cache: 'no-store' })
    if (!response.ok) throw new ApiError(response.status, 'No pudimos verificar tu sesión. Recarga la página.')
    csrfToken = await response.json() as Token
  }
  return csrfToken
}
export async function api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') { const token = await csrf(); headers[token.headerName] = token.token }
  const response = await fetch(`/api${path}`, { method, headers, credentials: 'same-origin',
    cache: 'no-store', body: body === undefined ? undefined : JSON.stringify(body) })
  if (!response.ok) {
    const error = await response.json().catch(() => ({})) as { message?: string; fieldErrors?: Record<string, string> }
    throw new ApiError(response.status, error.message || (response.status === 401 ? 'Inicia sesión para continuar.' : 'No pudimos completar la acción. Inténtalo nuevamente.'), error.fieldErrors)
  }
  return response.status === 204 ? undefined as T : response.json() as Promise<T>
}
export async function login(email: string, password: string) {
  const token = await csrf(true)
  const response = await fetch('/login', { method: 'POST', credentials: 'same-origin',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', [token.headerName]: token.token },
    body: new URLSearchParams({ email, password }) })
  if (!response.ok || new URL(response.url).pathname === '/login') throw new Error('Correo o contraseña incorrectos.')
  await csrf(true)
}
export async function logout() {
  const token = await csrf()
  const response = await fetch('/logout', { method: 'POST', headers: { [token.headerName]: token.token } })
  if (!response.ok) throw new Error('No pudimos cerrar la sesión.')
  csrfToken = null
}
export const money = (value: number) => `S/ ${new Intl.NumberFormat('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(value)}`
export const productImage = (product: { imageUrl: string | null; sku?: string }) => product.imageUrl ||
  (product.sku?.includes('TEC') ? '/shop/images/keyboard.svg' : '/shop/images/headphones.svg')
