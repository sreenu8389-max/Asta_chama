import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Use VITE_BASE_PATH="/astachamma/" for 123pdfworld.com/astachamma,
// or "./" when packaging inside the Electron Windows .exe wrapper.
export default defineConfig({
  base: process.env.VITE_BASE_PATH || './',
  plugins: [react()],
  build: {
    outDir: 'dist',
    emptyOutDir: true
  },
  server: {
    port: 5173
  }
});
