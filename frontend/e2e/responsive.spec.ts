import { expect, test, type Page } from "@playwright/test";
import { abrir, fijarModo } from "./ayudas";

const ANCHOS = [
  { nombre: "movil", ancho: 360, alto: 800, columnas: 1 },
  { nombre: "tableta", ancho: 768, alto: 1024, columnas: 2 },
  { nombre: "escritorio", ancho: 1280, alto: 800, columnas: 3 },
];

test.beforeEach(async ({ request }) => {
  await fijarModo(request, "normal");
});

/** Cuantas tarjetas hay en la primera fila (las que comparten la misma posicion vertical). */
async function columnasVisibles(page: Page): Promise<number> {
  const posiciones = await page
    .getByRole("article")
    .evaluateAll((tarjetas) => tarjetas.map((t) => Math.round(t.getBoundingClientRect().top)));
  return posiciones.filter((y) => y === posiciones[0]).length;
}

test.describe("diseno adaptable", () => {
  for (const { nombre, ancho, alto, columnas } of ANCHOS) {
    test(`${nombre} (${ancho}px): ${columnas} columna(s) y sin scroll horizontal`, async ({
      page,
    }) => {
      await page.setViewportSize({ width: ancho, height: alto });
      await abrir(page);

      await expect(page.getByRole("article")).toHaveCount(12);
      expect(await columnasVisibles(page)).toBe(columnas);

      const desborde = await page.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
      );
      expect(desborde).toBeLessThanOrEqual(0);
    });
  }
});