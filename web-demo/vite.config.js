import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  // './' makes the built site work from any folder or domain (Vercel, Netlify, GitHub Pages...).
  base: './',
  // During `npm run dev`, requests to /api/... go to the local copy of the server functions
  // (`npm run dev:api`). Online, Vercel serves them itself.
  server: { proxy: { '/api': 'http://127.0.0.1:3001' } },
});
