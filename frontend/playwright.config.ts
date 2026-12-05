import { defineConfig, devices } from '@playwright/test';

// End-to-end tests drive the REAL app: React (Vite, port 5173) -> Spring Boot (8080) -> PostgreSQL.
// Start PostgreSQL first (docker compose up -d postgres). The backend and frontend are started
// automatically if they are not already running.
export default defineConfig({
  testDir: './e2e',
  timeout: 60_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list']],
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'off',
    screenshot: 'only-on-failure',
  },
  projects: [
    { name: 'desktop', use: { ...devices['Desktop Chrome'], viewport: { width: 1280, height: 800 } } },
    { name: 'mobile', use: { ...devices['Pixel 7'] } },
  ],
  webServer: [
    {
      command: process.platform === 'win32' ? '..\\backend\\mvnw.cmd -q spring-boot:run' : '../backend/mvnw -q -f ../backend/pom.xml spring-boot:run',
      url: 'http://localhost:8080/actuator/health',
      reuseExistingServer: true,
      timeout: 180_000,
    },
    {
      command: 'npm run dev',
      url: 'http://localhost:5173',
      reuseExistingServer: true,
      timeout: 60_000,
    },
  ],
});
