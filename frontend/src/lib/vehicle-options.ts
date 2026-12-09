import { etiquetaCombustible, etiquetaTransmision } from "./format";

// Mismos valores que los enums del backend (FuelType, Transmission, CurrencyCode).
const VALORES_COMBUSTIBLE = [
  "NAFTA",
  "DIESEL",
  "GNC",
  "HIBRIDO",
  "ELECTRICO",
  "OTRO",
] as const;

const VALORES_TRANSMISION = ["MANUAL", "AUTOMATICA", "OTRA"] as const;

export type Opcion = { valor: string; etiqueta: string };

export const OPCIONES_COMBUSTIBLE: Opcion[] = VALORES_COMBUSTIBLE.map((v) => ({
  valor: v,
  etiqueta: etiquetaCombustible(v),
}));

export const OPCIONES_TRANSMISION: Opcion[] = VALORES_TRANSMISION.map((v) => ({
  valor: v,
  etiqueta: etiquetaTransmision(v),
}));

export const OPCIONES_MONEDA: Opcion[] = [
  { valor: "ARS", etiqueta: "ARS (pesos)" },
  { valor: "USD", etiqueta: "USD (dólares)" },
];