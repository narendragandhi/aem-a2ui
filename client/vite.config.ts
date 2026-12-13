import { defineConfig } from 'vite';

export default defineConfig(({ mode }) => ({
  // SockJS references the Node global in its browser dependency graph.
  define: {
    global: 'globalThis',
  },
  server: {
    port: 5173,
    open: false,  // Disable auto-open to avoid xdg-open errors in Docker/container environments
  },
  build: mode === 'app' ? { outDir: 'dist-app' } : {
    lib: {
      entry: 'src/aem-assistant.ts',
      formats: ['es'],
    },
    rollupOptions: {
      external: /^lit/,
    },
  },
}));
