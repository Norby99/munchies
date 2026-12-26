import { fileURLToPath, URL } from 'node:url'

import tailwindcss from '@tailwindcss/vite'
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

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
      '/users': 'http://localhost:8086',
      '/restaurants': 'http://localhost:8086',
      '/restaurant': 'http://localhost:8086',
      '/orders': 'http://localhost:8086',
      '/reservations': 'http://localhost:8086',
      '/payments': 'http://localhost:8086',
      '/schedule': 'http://localhost:8086',
      '/suggestion': 'http://localhost:8086',
      // Live notifications (WebSocket, see src/api/live.ts).
      '/notifications': { target: 'http://localhost:8086', ws: true },
    },
  },
})
