import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    setupFiles: './src/pruebas/configuracion.js',
    // El CSS no aporta nada a las pruebas y jsdom no lo interpreta igual.
    css: false,
  },
})
