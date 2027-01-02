import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  globalSetup: './e2e/wait-for-stack.mjs',
  testDir: './e2e',
  testMatch: '**/*.spec.mjs',
  fullyParallel: false,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? 'github' : 'list',
  use: {
    baseURL: process.env.E2E_FRONTEND_URL ?? 'http://127.0.0.1:4200',
    ...devices['Desktop Chrome'],
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  timeout: 60_000,
});
