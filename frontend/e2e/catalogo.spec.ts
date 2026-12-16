import { expect, test } from "@playwright/test";
import { abrir, fijarModo, tarjetaDe } from "./ayudas";

const CRONOS = "Fiat Cronos 1.3 Drive"; // 6 fotos
const HILUX = "Toyota Hilux 4x4 DX"; // 1 foto
const KANGOO = "Renault Kangoo Express"; // sin fotos

test.beforeEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

test.afterEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

test.describe("catalogo", () => {
  test("muestra el titulo y las 12 tarjetas de la primera pagina", async ({ page }) => {
    await abrir(page);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("AUTOS DISPONIBLES");
    await expect(page.getByRole("article")).toHaveCount(12);
    await expect(page.locator("article h2").first()).toHaveText(CRONOS);
  });

  test("cada tarjeta muestra sus datos y un enlace externo seguro", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    await expect(tarjeta).toContainText("2022");

    const enlace = tarjeta.getByRole("link", { name: /Ir a la publicaci.n/ });
    await expect(enlace).toHaveAttribute("href", "https://ejemplo.com/publicacion/14");
    await expect(enlace).toHaveAttribute("target", "_blank");
    await expect(enlace).toHaveAttribute("rel", /noopener/);
    await expect(enlace).toHaveAttribute("rel", /noreferrer/);
  });

  test("el enlace abre la publicacion en otra pestana sin dar acceso a la pagina", async ({
    page,
    context,
  }) => {
    // La publicacion es externa: se simula para no depender de internet.
    await context.route("https://ejemplo.com/**", (ruta) =>
      ruta.fulfill({ contentType: "text/html", body: "<h1>Publicacion de prueba</h1>" }),
    );
    await abrir(page);

    const enlace = tarjetaDe(page, CRONOS).getByRole("link", { name: /Ir a la publicaci.n/ });
    const [nueva] = await Promise.all([context.waitForEvent("page"), enlace.click()]);
    await nueva.waitForLoadState();

    await expect(nueva).toHaveURL("https://ejemplo.com/publicacion/14");
    expect(await nueva.evaluate(() => window.opener)).toBeNull();
    await expect(page).toHaveURL(/127\.0\.0\.1:3100\/$/);
  });

  test("la paginacion lleva a la pagina 2 y vuelve", async ({ page }) => {
    await abrir(page);
    await expect(page.getByText(/gina 1 de 2/)).toBeVisible();
    await expect(page.getByText(/Anterior/)).toHaveAttribute("aria-disabled", "true");

    await page.getByRole("link", { name: /Siguiente/ }).click();
    await expect(page).toHaveURL(/pagina=2/);
    await expect(page.locator("article h2")).toHaveText([
      "Vehiculo de prueba 2",
      "Vehiculo de prueba 1",
    ]);
    await expect(page.getByText(/Siguiente/)).toHaveAttribute("aria-disabled", "true");

    await page.getByRole("link", { name: /Anterior/ }).click();
    await expect(page).toHaveURL(/pagina=1/);
    await expect(page.getByRole("article")).toHaveCount(12);
  });

  test("una pagina inexistente lleva a la ultima y un valor raro a la primera", async ({
    page,
  }) => {
    await abrir(page, "/?pagina=99");
    await expect(page).toHaveURL(/pagina=2/);
    await expect(page.getByRole("article")).toHaveCount(2);

    await abrir(page, "/?pagina=abc");
    await expect(page.getByRole("article")).toHaveCount(12);

    await abrir(page, "/?pagina=-5");
    await expect(page.getByRole("article")).toHaveCount(12);
  });

  test("si falla el detalle de un vehiculo, la tarjeta usa solo su portada", async ({
    page,
    request,
  }) => {
    await fijarModo(request, "detalle-falla");
    await abrir(page);

    const tarjeta = tarjetaDe(page, CRONOS);
    await expect(tarjeta).toBeVisible();
    await expect(tarjeta.locator("img")).toHaveCount(1);
    await expect(tarjeta.getByRole("button", { name: "Foto siguiente" })).toHaveCount(0);
  });
});

test.describe("galeria de fotos", () => {
  test("las flechas cambian de foto y el contador acompana", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    await tarjeta.hover();

    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();
    await expect(tarjeta.getByRole("img", { name: `${CRONOS}, foto 1 de 6` })).toBeVisible();

    await tarjeta.getByRole("button", { name: "Foto siguiente" }).click();
    await expect(tarjeta.getByText("2 de 6", { exact: true })).toBeVisible();
    await expect(tarjeta.getByRole("img", { name: `${CRONOS}, foto 2 de 6` })).toBeVisible();

    await tarjeta.getByRole("button", { name: "Foto anterior" }).click();
    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();
  });

  test("la navegacion es circular", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    await tarjeta.hover();

    await tarjeta.getByRole("button", { name: "Foto anterior" }).click();
    await expect(tarjeta.getByText("6 de 6", { exact: true })).toBeVisible();

    await tarjeta.getByRole("button", { name: "Foto siguiente" }).click();
    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();
  });

  test("con una sola foto no hay flechas ni contador", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, HILUX);
    await expect(tarjeta.getByRole("img", { name: HILUX, exact: true })).toBeVisible();
    await expect(tarjeta.getByRole("button", { name: /Foto/ })).toHaveCount(0);
    await expect(tarjeta.getByText(/ de \d/)).toHaveCount(0);
  });

  test("sin fotos se muestra 'Sin foto'", async ({ page }) => {
    await abrir(page);
    await expect(tarjetaDe(page, KANGOO)).toContainText("Sin foto");
  });
});

test.describe("seguridad del navegador", () => {
  test("las fotos cargan y la CSP no bloquea nada", async ({ page }) => {
    const violaciones: string[] = [];
    page.on("console", (mensaje) => {
      if (/Content Security Policy/i.test(mensaje.text())) violaciones.push(mensaje.text());
    });

    await abrir(page);
    const primera = page.locator("article img").first();
    await expect
      .poll(() => primera.evaluate((el) => (el as HTMLImageElement).naturalWidth))
      .toBeGreaterThan(0);
    expect(violaciones).toEqual([]);
  });

  test("la pagina envia las cabeceras de seguridad", async ({ request }) => {
    const cabeceras = (await request.get("/")).headers();
    const csp = cabeceras["content-security-policy"];

    expect(csp).toContain("frame-ancestors 'none'");
    expect(csp).toContain("object-src 'none'");
    expect(csp).not.toContain("unsafe-eval"); // produccion no lo necesita
    expect(cabeceras["x-content-type-options"]).toBe("nosniff");
    expect(cabeceras["x-powered-by"]).toBeUndefined();
    expect(cabeceras["referrer-policy"]).toBe("strict-origin-when-cross-origin");
  });
});