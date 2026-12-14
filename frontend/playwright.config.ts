import { defineConfig, devices } from "@playwright/test";

const PUERTO_API = 4010;
const PUERTO_WEB = 3100;
const API = `http://127.0.0.1:${PUERTO_API}`;
const WEB = `http://127.0.0.1:${PUERTO_WEB}`;

export default defineConfig({
  testDir: "./e2e",
  // Los tests cambian el modo del servidor falso, asi que corren de a uno.
  fullyParallel: false,
  workers: 1,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [["github"], ["html", { open: "never" }]] : "list",
  use: {
    baseURL: WEB,
    trace: "on-first-retry",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: [
    {
      name: "API falsa",
      command: "node e2e/servidor-falso.mjs",
      url: `${API}/__salud`,
      reuseExistingServer: !process.env.CI,
      env: { PUERTO_API_FALSA: String(PUERTO_API) },
    },
    {
      name: "Frontend",
      // next.config.ts fija rewrites y CSP al compilar: el build ya necesita las variables.
      command: `npm run build && npm run start -- --port ${PUERTO_WEB}`,
      url: WEB,
      timeout: 240_000,
      reuseExistingServer: !process.env.CI,
      env: {
        API_INTERNAL_URL: API,
        IMG_HOST: API,
        NEXT_TELEMETRY_DISABLED: "1",
      },
    },
  ],
});