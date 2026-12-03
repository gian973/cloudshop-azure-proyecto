import { test, expect } from '@playwright/test'
import { mkdir } from 'node:fs/promises'
import { resolve } from 'node:path'

test('administración: resumen, navegación, búsqueda, calendario y formularios', async ({ page }, info) => {
  test.skip(!process.env.SHOP_ADMIN_EMAIL || !process.env.SHOP_ADMIN_PASSWORD, 'Configura SHOP_ADMIN_EMAIL y SHOP_ADMIN_PASSWORD para revisar el panel.')
  const errors: string[] = []
  page.on('pageerror', error => errors.push(error.message))
  const output = resolve('../target/admin-visual-review')
  await mkdir(output, { recursive: true })
  async function capture(name: string) {
    await page.evaluate(() => document.fonts.ready)
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: 'instant' }))
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBeTruthy()
    await page.screenshot({ path: resolve(output, `${info.project.name}-${name}.png`), fullPage: true, animations: 'disabled' })
  }
  await page.goto('/admin')
  await expect(page).toHaveURL(/\/login/)
  await page.getByLabel('Correo electrónico').fill(process.env.SHOP_ADMIN_EMAIL!)
  await page.getByLabel('Contraseña', { exact: true }).fill(process.env.SHOP_ADMIN_PASSWORD!)
  await page.locator('main form button').click()
  await expect(page).not.toHaveURL(/\/login/)
  await page.goto('/admin')
  await expect(page.getByRole('heading', { name: 'Resumen de la tienda.' })).toBeVisible()
  await expect(page.locator('.chart-column')).toHaveCount(7)
  await expect(page.locator('.admin-environment')).toHaveText('Tienda de demostración · Pago simulado')
  const products = await (await page.request.get('/api/admin/products')).json()
  const orders = await (await page.request.get('/api/admin/orders')).json()
  await expect(page.locator('.metric strong').nth(0)).toHaveText(String(products.totalElements))
  await expect(page.locator('.metric strong').nth(1)).toHaveText(String(orders.totalElements))
  await capture('resumen')
  if (page.viewportSize()!.width < 1024) {
    await page.getByRole('button', { name: 'Abrir menú', exact: true }).click()
    await expect(page.getByRole('dialog', { name: 'Panel de administración' })).toBeVisible()
    await expect(page.getByRole('button', { name: 'Cerrar menú', exact: true })).toBeFocused()
    await page.keyboard.press('Tab')
    expect(await page.locator('.admin-sidebar').evaluate(element => element.contains(document.activeElement))).toBeTruthy()
    await page.screenshot({ path: resolve(output, `${info.project.name}-menu.png`), animations: 'disabled' })
    await page.keyboard.press('Escape')
    await expect(page.getByRole('button', { name: 'Abrir menú', exact: true })).toBeFocused()
  } else {
    await expect(page.locator('.sidebar-links [aria-current=page]')).toHaveText('Resumen')
  }
  const month = await page.locator('.calendar-title').textContent()
  await page.getByRole('button', { name: 'Mes anterior' }).click()
  await expect(page.locator('.calendar-title')).not.toHaveText(month!)
  await page.getByRole('button', { name: 'Mes siguiente' }).click()
  await expect(page.locator('.calendar-title')).toHaveText(month!)
  const todayLink = page.locator('.calendar-today')
  const date = new URL((await todayLink.getAttribute('href'))!, 'http://localhost').searchParams.get('date')
  await todayLink.click()
  await expect(page.getByLabel('Fecha de creación')).toHaveValue(date!)
  await capture('pedidos-fecha')
  await page.getByRole('link', { name: 'Ver todos', exact: true }).last().click()
  await expect(page).toHaveURL(/\/admin\/orders$/)
  const product = products.content[0]
  if (product) {
    const input = page.getByLabel('Buscar productos por nombre o SKU')
    await input.fill(product.sku)
    await input.press('Enter')
    await expect(page.locator('.table-wrap tbody tr')).toHaveCount(1)
    await expect(page.locator('.table-wrap')).toContainText(product.name)
    await capture('productos-busqueda')
  }
  await page.getByLabel('Buscar productos por nombre o SKU').fill('sin-resultados-admin-visual-qa')
  await page.getByLabel('Buscar productos por nombre o SKU').press('Enter')
  await expect(page.locator('.table-wrap')).toContainText('No hay productos.')
  await page.getByRole('link', { name: 'Limpiar búsqueda' }).click()
  for (const [route, name] of [['products','productos'],['products/new','nuevo-producto'],['categories','categorias'],['categories/new','nueva-categoria'],['orders','pedidos'],['shipments','envios'],['shipments/new','nuevo-envio'],['coupons','cupones'],['coupons/new','nuevo-cupon'],['users','usuarios'],['reviews','resenas'],['payments','pagos'],['notifications','notificaciones'],['audit','auditoria']]) {
    const response = await page.goto(`/admin/${route}`)
    expect(response!.status()).toBe(200)
    await expect(page.locator('.admin-main h1')).toBeVisible()
    await capture(name)
  }
  expect(errors).toEqual([])
})
