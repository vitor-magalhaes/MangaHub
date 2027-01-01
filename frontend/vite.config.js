
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],

  server: {
    proxy: {
      // Imagens e outros recursos do Suwayomi
      '/api/v1': {
        target: 'http://127.0.0.1:4567',
        changeOrigin: true,
      },

      // API do nosso backend Spring Boot
      '/api/suwayomi': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
});
