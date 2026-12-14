import { expect, test } from "@playwright/test";
import { abrir, fijarModo } from "./ayudas";

test.beforeEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

test.afterEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

test.describe("estados del catalogo", () => {
  test("mientras carga se ve el esqueleto y despues las tarjetas", async ({
    page,
    request,
  }) => {
    await fijarModo(request, "lento", 2000);

    // "commit" vuelve apenas llegan las cabeceras, sin esperar a la API lenta.
    await page.goto("/", { waitUntil: "commit" });

    const cargando = page.locator('main[aria-busy="true"]');
    await expect(cargando).toBeVisible();
    await expect(page.getByRole("status")).toContainText(/Cargando veh.culos/);
    await expect(cargando.locator("li")).toHaveCount(6);
    await expect(page.getByRole("article")).toHaveCount(0);

    // Cuando responde la API, el esqueleto se reemplaza por el catalogo.
    await expect(page.getByRole("article")).toHaveCount(12, { timeout: 15_000 });
    await expect(page.locator('main[aria-busy="true"]')).toHaveCount(0);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("AUTOS DISPONIBLES");
  });

  test("si la API falla se muestra el error y 'Reintentar' lo recupera", async ({
    page,
    request,
  }) => {
    await fijarModo(request, "error");
    await abrir(page);

    await expect(
      page.getByRole("heading", { level: 1, name: /No pudimos cargar el cat.logo/ }),
    ).toBeVisible();
    await expect(page.getByRole("article")).toHaveCount(0);

    // El backend "se arregla" y el usuario reintenta sin recargar la pagina.
    await fijarModo(request, "normal");
    await page.getByRole("button", { name: "Reintentar" }).click();

    await expect(page.getByRole("article")).toHaveCount(12);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("AUTOS DISPONIBLES");
  });

  test("sin vehiculos se muestra el mensaje y no hay paginacion", async ({
    page,
    request,
  }) => {
    await fijarModo(request, "vacio");
    await abrir(page);

    await expect(page.getByRole("heading", { level: 1 })).toHaveText("AUTOS DISPONIBLES");
    await expect(page.getByText(/Todav.a no hay veh.culos disponibles/)).toBeVisible();
    await expect(page.getByRole("article")).toHaveCount(0);
    await expect(page.getByRole("navigation", { name: /Paginaci.n/ })).toHaveCount(0);
    await expect(page.getByText(/Financiaci.n y transferencia/)).toHaveCount(0);
  });
});