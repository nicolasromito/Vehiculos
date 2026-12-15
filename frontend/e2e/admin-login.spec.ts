import { expect, test, type Page } from "@playwright/test";
import { abrir, ADMIN_CLAVE, ADMIN_USUARIO, fijarModo, reiniciarAdmin } from "./ayudas";

test.beforeEach(async ({ request }) => {
  await reiniciarAdmin(request);
});

test.afterEach(async ({ request }) => {
  await reiniciarAdmin(request);
});

async function completarLogin(page: Page, usuario: string, clave: string) {
  await page.getByLabel("Usuario").fill(usuario);
  await page.getByLabel(/Contrase.a/).fill(clave);
  await page.getByRole("button", { name: "Ingresar" }).click();
}

test.describe("acceso al panel", () => {
  test("sin cookie, /admin redirige al login y descarta la query", async ({ page }) => {
    await abrir(page, "/admin?x=1");
    await expect(page).toHaveURL(/127\.0\.0\.1:3100\/admin\/login$/);
    await expect(page.getByRole("button", { name: "Ingresar" })).toBeVisible();
  });

  test("con una cookie sin sesion valida en la API, el panel manda al login", async ({
    page,
    context,
  }) => {
    // La cookie existe (pasa el proxy) pero la API responde 401 en /api/auth/me.
    await context.addCookies([
      { name: "JSESSIONID", value: "invalida", url: "http://127.0.0.1:3100" },
    ]);
    await abrir(page, "/admin");
    await expect(page).toHaveURL(/\/admin\/login$/);
  });

  test("clave incorrecta: muestra el error, vacia la clave y deja reintentar", async ({
    page,
  }) => {
    await abrir(page, "/admin/login");
    await completarLogin(page, ADMIN_USUARIO, "clave-equivocada");

    await expect(
      page.getByRole("alert").filter({ hasText: "Usuario o clave incorrectos" }),
    ).toBeVisible();
    await expect(page.getByLabel(/Contrase.a/)).toHaveValue("");
    await expect(page.getByLabel("Usuario")).toHaveValue(ADMIN_USUARIO);
    await expect(page.getByRole("button", { name: "Ingresar" })).toBeEnabled();
    await expect(page).toHaveURL(/\/admin\/login$/);
  });

  test("demasiados intentos: el mensaje incluye la espera del Retry-After", async ({
    page,
    request,
  }) => {
    await fijarModo(request, "login-limitado");
    await abrir(page, "/admin/login");
    await completarLogin(page, ADMIN_USUARIO, ADMIN_CLAVE);

    await expect(
      page.getByRole("alert").filter({ hasText: /Demasiados intentos.*30 segundos/ }),
    ).toBeVisible();
    await expect(page).toHaveURL(/\/admin\/login$/);
  });

  test("login correcto: entra al panel y se ve el listado", async ({ page }) => {
    await abrir(page, "/admin/login");
    await completarLogin(page, ADMIN_USUARIO, ADMIN_CLAVE);

    await expect(page).toHaveURL(/127\.0\.0\.1:3100\/admin$/);
    await expect(
      page.getByRole("heading", { level: 1, name: /Panel de administraci.n/ }),
    ).toBeVisible();
    await expect(page.getByText(ADMIN_USUARIO, { exact: true })).toBeVisible();
    await expect(page.getByText(/14 veh.culos/)).toBeVisible();
    await expect(page.getByText(/gina 1 de 2/)).toBeVisible();
  });

  test("cerrar sesion vuelve al login y /admin deja de estar accesible", async ({ page }) => {
    await abrir(page, "/admin/login");
    await completarLogin(page, ADMIN_USUARIO, ADMIN_CLAVE);
    await expect(page.getByText(/14 veh.culos/)).toBeVisible();

    await page.getByRole("button", { name: /Cerrar sesi.n/ }).click();
    await expect(page).toHaveURL(/\/admin\/login$/);

    // La cookie se borro: el proxy vuelve a redirigir.
    await abrir(page, "/admin");
    await expect(page).toHaveURL(/\/admin\/login$/);
  });
});