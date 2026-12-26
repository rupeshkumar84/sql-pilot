import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// In development, "/api" is proxied to the Spring Boot backend (no CORS problems).
export default defineConfig({
  plugins: [react()],
  // used by `vite preview` when sharing the app through a temporary Cloudflare link
  preview: { allowedHosts: ['.trycloudflare.com'] },
  server: {
    port: 5173,
    allowedHosts: ['.app.github.dev'], // GitHub Codespaces address
    proxy: { '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true } },
  },
});
