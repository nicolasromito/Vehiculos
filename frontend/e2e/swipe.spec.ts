import { expect, test, type Locator, type Page } from "@playwright/test";
import { abrir, fijarModo, tarjetaDe } from "./ayudas";

const CRONOS = "Fiat Cronos 1.3 Drive"; // 6 fotos
const HILUX = "Toyota Hilux 4x4 DX"; // 1 foto

test.use({ hasTouch: true, viewport: { width: 390, height: 844 } });

test.beforeEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

/**
 * Desliza el dedo sobre un elemento: dx/dy son el desplazamiento en pixeles
 * (dx negativo = hacia la izquierda). Usa toques reales del navegador (CDP).
 */
async function deslizar(page: Page, objetivo: Locator, dx: number, dy = 0) {
  await objetivo.scrollIntoViewIfNeeded();
  const caja = await objetivo.boundingBox();
  if (!caja) throw new Error("El elemento no tiene caja visible");

  // Parte del centro, corrido para que el gesto entre siempre dentro de la foto.
  const x0 = caja.x + caja.width / 2 - dx / 2;
  const y0 = caja.y + caja.height / 2 - dy / 2;

  const cdp = await page.context().newCDPSession(page);
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchStart",
    touchPoints: [{ x: x0, y: y0 }],
  });
  await cdp.send("Input.dispatchTouchEvent", {
    type: "touchMove",
    touchPoints: [{ x: x0 + dx, y: y0 + dy }],
  });
  await cdp.send("Input.dispatchTouchEvent", { type: "touchEnd", touchPoints: [] });
  await cdp.detach();
}

test.describe("gesto de deslizar en la galeria", () => {
  test("deslizar a la izquierda muestra la foto siguiente", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    const foto = tarjeta.getByRole("img", { name: `${CRONOS}, foto 1 de 6` });

    await deslizar(page, foto, -120);
    await expect(tarjeta.getByText("2 de 6", { exact: true })).toBeVisible();
    await expect(tarjeta.getByRole("img", { name: `${CRONOS}, foto 2 de 6` })).toBeVisible();
  });

  test("deslizar a la derecha vuelve atras y es circular", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    const foto = tarjeta.getByRole("img", { name: `${CRONOS}, foto 1 de 6` });

    // Desde la primera, hacia la derecha: da la vuelta a la ultima.
    await deslizar(page, foto, 120);
    await expect(tarjeta.getByText("6 de 6", { exact: true })).toBeVisible();

    // Y hacia la izquierda desde la ultima: vuelve a la primera.
    await deslizar(page, tarjeta.getByRole("img", { name: `${CRONOS}, foto 6 de 6` }), -120);
    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();
  });

  test("un gesto corto o mas vertical que horizontal no cambia la foto", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, CRONOS);
    const foto = tarjeta.getByRole("img", { name: `${CRONOS}, foto 1 de 6` });

    await deslizar(page, foto, -20); // menos de 40 px: es un toque, no un swipe
    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();

    await deslizar(page, foto, -60, 140); // mas vertical que horizontal: es un scroll
    await expect(tarjeta.getByText("1 de 6", { exact: true })).toBeVisible();
  });

  test("con una sola foto deslizar no rompe nada", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, HILUX);
    const foto = tarjeta.getByRole("img", { name: HILUX, exact: true });

    await deslizar(page, foto, -120);
    await expect(foto).toBeVisible();
    await expect(tarjeta.getByText(/ de \d/)).toHaveCount(0);
  });
});