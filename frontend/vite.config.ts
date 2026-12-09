import path from 'node:path'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { VitePWA } from 'vite-plugin-pwa'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'autoUpdate',
      // Yalnızca derleme çıktısı statik dosyalar cache'lenir — API yanıtları asla
      // service worker cache'ine girmez (bkz. proje dokümanı FR-08 / NFR).
      workbox: {
        globPatterns: ['**/*.{js,css,html,svg,png,ico,woff2}'],
        navigateFallbackDenylist: [/^\/api\//],
        // Yeni sürüm yayınlandığında eski service worker/cache beklemeden devralınsın ve eski
        // precache girdileri temizlensin (eski bundle'ın beyaz ekran üretmesini önler).
        skipWaiting: true,
        clientsClaim: true,
        cleanupOutdatedCaches: true,
      },
      manifest: {
        name: 'CareerPilot AI',
        short_name: 'CareerPilot',
        description: 'AI-assisted personal career management platform',
        theme_color: '#34483E',
        background_color: '#F6F4ED',
        display: 'standalone',
        icons: [],
      },
    }),
  ],
  resolve: {
    alias: {
      '@': path.resolve(import.meta.dirname, './src'),
    },
  },
  server: {
    port: 5173,
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/setupTests.ts',
  },
})
