import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Dev server: the browser talks only to Vite (5173); /api is proxied to the
// backend on host port 8081 (see docs/DECISIONS.md #2), so no CORS is needed.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: false,
      },
    },
  },
});
