import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: '/fantasy-ligue-tunisienne-/',
  plugins: [react()],
  server: {
    host: true,
    port: 5173,
  },
  build: {
    outDir: '../docs',
    emptyOutDir: true,
    sourcemap: false,
  },
});
