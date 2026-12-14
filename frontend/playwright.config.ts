import { defineConfig, devices } from '@playwright/test';
export default defineConfig({
  testDir: './tests', timeout: 90000, expect: {timeout: 15000},
  fullyParallel: false, workers: 1, retries: 0,
  reporter: [['list'], ['html', {open: 'never'}]],
  use: {baseURL: process.env.E2E_WEB_URL || 'http://localhost:3000', trace: 'off', screenshot: 'off', video: 'off'},
  projects: [{name:'chromium',use:{...devices['Desktop Chrome']}}],
});
