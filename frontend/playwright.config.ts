import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './tests',
  outputDir: '../target/playwright-results',
  timeout: 60000,
  expect: { timeout: 10000 },
  workers: 1,
  reporter: [['list'], ['html', { outputFolder: '../target/playwright-report', open: 'never' }]],
  use: { baseURL: process.env.SHOP_BASE_URL || 'http://127.0.0.1:8080', browserName: 'chromium', channel: process.env.PLAYWRIGHT_CHANNEL, trace: 'retain-on-failure' },
  projects: [375, 768, 1366].map(width => ({ name: `${width}px`, use: { viewport: { width, height: width === 375 ? 812 : 768 }, reducedMotion: 'reduce' as const } })),
})
