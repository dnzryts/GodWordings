import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// base './' so the site works from any address (GitHub Pages sub-folder, Firebase Hosting, a custom domain).
export default defineConfig({
  base: './',
  plugins: [react()],
  build: { chunkSizeWarningLimit: 1200 },
});
