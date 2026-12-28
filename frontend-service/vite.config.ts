import { fileURLToPath, URL } from 'node:url'

import tailwindcss from '@tailwindcss/vite'
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// Gateway of the local compose stack. Its certificate is signed by a CA created on this machine (see
// config/tls), which Node.js does not know: the check is skipped, only here and only for localhost.
const gateway = { target: 'https://localhost:8086', changeOrigin: true, secure: false }

export default defineConfig({
  // Tailwind CSS v4 (required by shadcn-vue): the plugin scans the sources for used classes.
  plugins: [vue(), tailwindcss()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/users': gateway,
      '/restaurants': gateway,
      '/restaurant': gateway,
      '/orders': gateway,
      '/reservations': gateway,
      '/payments': gateway,
      '/schedule': gateway,
      '/suggestion': gateway,
      // Live notifications (WebSocket, see src/api/live.ts).
      '/notifications': { ...gateway, ws: true },
    },
  },
})
