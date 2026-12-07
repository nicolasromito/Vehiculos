import type { VehicleImage } from "./types";

// Lado MAYOR de cada variante, según el backend (nunca se agranda).
const LADO_MAYOR = { thumb: 400, medium: 900, large: 1600 } as const;

export type Variante = keyof typeof LADO_MAYOR;

function escala(imagen: VehicleImage, variante: Variante): number {
  const mayor = Math.max(imagen.width, imagen.height);
  return Math.min(1, LADO_MAYOR[variante] / mayor);
}

export function anchoDe(imagen: VehicleImage, variante: Variante): number {
  return Math.round(imagen.width * escala(imagen, variante));
}

export function altoDe(imagen: VehicleImage, variante: Variante): number {
  return Math.round(imagen.height * escala(imagen, variante));
}

// Arma el atributo srcset: "url1 300w, url2 675w"
export function srcSet(imagen: VehicleImage, variantes: Variante[]): string {
  return variantes
    .map((v) => `${imagen.urls[v]} ${anchoDe(imagen, v)}w`)
    .join(", ");
}