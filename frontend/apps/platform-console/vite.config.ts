import react from '@vitejs/plugin-react';
import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';

const root = fileURLToPath(new URL('.', import.meta.url));

export default defineConfig(async () => {
  const { sites } = await import('@openai/sites-vite-plugin');
  return {
    root,
    plugins: [react(), sites()],
    server: {
      port: 3100,
      proxy: {
        '/api': { target: 'http://localhost:8080', changeOrigin: true },
      },
    },
    build: {
      outDir: '../../dist/platform-console',
      emptyOutDir: true,
      sourcemap: true,
    },
  };
});
