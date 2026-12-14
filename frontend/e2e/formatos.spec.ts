import { expect, test } from "@playwright/test";
import { abrir, fijarModo, tarjetaDe } from "./ayudas";

test.beforeEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

test.describe("formatos de las tarjetas", () => {
  test("precio en pesos, anio y kilometraje con separador de miles", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, "Fiat Cronos 1.3 Drive");

    // \s tambien reconoce el espacio no separable que mete Intl entre simbolo y numero.
    await expect(tarjeta).toContainText(/\$\s18\.500\.000/);
    await expect(tarjeta).toContainText("2022 | 45.000 km");
    await expect(tarjeta.getByText("Nafta", { exact: true })).toBeVisible();
    await expect(tarjeta.getByText("Manual", { exact: true })).toBeVisible();
  });

  test("precio en dolares y combustible con tilde", async ({ page }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, "Toyota Hilux 4x4 DX");

    await expect(tarjeta).toContainText(/US\$\s38\.500/);
    await expect(tarjeta).not.toContainText(/\$\s38\.500\.000/);
    await expect(tarjeta).toContainText("2020 | 98.000 km");
    await expect(tarjeta.getByText(/^Di.sel$/)).toBeVisible();
  });

  test("kilometraje de seis cifras, GNC y transmision automatica con tilde", async ({
    page,
  }) => {
    await abrir(page);
    const tarjeta = tarjetaDe(page, "Vehiculo de prueba 10");

    await expect(tarjeta).toContainText("100.000 km");
    await expect(tarjeta).toContainText(/\$\s6\.000\.000/);
    await expect(tarjeta.getByText("GNC", { exact: true })).toBeVisible();
    await expect(tarjeta.getByText(/^Autom.tica$/)).toBeVisible();
  });
});