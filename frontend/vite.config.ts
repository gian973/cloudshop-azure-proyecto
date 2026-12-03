import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  base: '/shop/',
  plugins: [react(), tailwindcss()],
  server: { proxy: { '/api': 'http://127.0.0.1:8080', '/login': 'http://127.0.0.1:8080', '/logout': 'http://127.0.0.1:8080' } },
  build: {
    rollupOptions: { output: {
      entryFileNames: 'assets/store.js',
      assetFileNames: asset => asset.names.some(name => name.endsWith('.css')) ? 'assets/store.css' : 'assets/[name]-[hash][extname]',
    } },
  },
})
