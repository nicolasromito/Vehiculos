import { expect, type APIRequestContext, type Page } from "@playwright/test";

export const API_FALSA = "http://127.0.0.1:4010";

// Mismas credenciales que en servidor-falso.mjs.
export const ADMIN_USUARIO = "admin";
export const ADMIN_CLAVE = "clave-de-prueba";

export type ModoApi =
  | "normal"
  | "vacio"
  | "error"
  | "lento"
  | "detalle-falla"
  | "login-limitado";

/** Cambia como responde el servidor falso (los tests corren de a uno, no se pisan). */
export async function fijarModo(request: APIRequestContext, tipo: ModoApi, demoraMs = 0) {
  const respuesta = await request.post(`${API_FALSA}/__control`, {
    data: { tipo, demoraMs },
  });
  expect(respuesta.ok()).toBeTruthy();
}

/** Restaura los datos admin originales, borra las sesiones y vuelve al modo normal. */
export async function reiniciarAdmin(request: APIRequestContext) {
  const respuesta = await request.post(`${API_FALSA}/__reiniciar`);
  expect(respuesta.ok()).toBeTruthy();
}

/** Abre una ruta y espera a que la pagina termine de cargar y de hidratarse. */
export async function abrir(page: Page, ruta = "/") {
  await page.goto(ruta);
  await page.waitForLoadState("networkidle");
}

/** La tarjeta (article) de un vehiculo, buscada por su nombre. */
export function tarjetaDe(page: Page, nombre: string) {
  return page.getByRole("article").filter({ hasText: nombre });
}