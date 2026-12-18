import { defineConfig } from '@playwright/test';

export default defineConfig({
  testDir: '.',
  workers: 1,
  timeout: 180_000,
  use: {
    baseURL: 'http://localhost:5173',
    channel: 'chrome',
    actionTimeout: 8000,
    viewport: { width: 1440, height: 1000 },
  },
});
