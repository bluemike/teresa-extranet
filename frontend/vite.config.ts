import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const backend = 'http://localhost:8080'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: { '/api': backend, '/oauth2': backend, '/login/oauth2': backend },
  },
  build: { outDir: 'dist', sourcemap: false },
})
