import { cp, mkdir } from 'node:fs/promises'
const destination = new URL('../../src/main/resources/static/shop/', import.meta.url)
await mkdir(destination, { recursive: true })
await cp(new URL('../dist/', import.meta.url), destination, { recursive: true })
console.log('Storefront compiled into Spring Boot resources.')
