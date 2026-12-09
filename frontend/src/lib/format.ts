const PRECIO_ARS = new Intl.NumberFormat("es-AR", {
  style: "currency",
  currency: "ARS",
  maximumFractionDigits: 0,
});

const PRECIO_USD = new Intl.NumberFormat("es-AR", {
  style: "currency",
  currency: "USD",
  maximumFractionDigits: 0,
});

const NUMERO = new Intl.NumberFormat("es-AR");

export function formatearPrecio(precio: number, moneda: "ARS" | "USD"): string {
  return (moneda === "USD" ? PRECIO_USD : PRECIO_ARS).format(precio);
}

export function formatearKm(km: number): string {
  return `${NUMERO.format(km)} km`;
}

const COMBUSTIBLES: Record<string, string> = {
  NAFTA: "Nafta",
  DIESEL: "Diésel",
  GNC: "GNC",
  HIBRIDO: "Híbrido",
  ELECTRICO: "Eléctrico",
  OTRO: "Otro",
};

const TRANSMISIONES: Record<string, string> = {
  MANUAL: "Manual",
  AUTOMATICA: "Automática",
  OTRA: "Otra",
};

// Para valores que todavía no conocemos (hay más tipos de combustible):
// "HIBRIDO" -> "Hibrido". No rompe nada, solo se ve sin tilde.
function capitalizar(valor: string): string {
  return valor.charAt(0).toUpperCase() + valor.slice(1).toLowerCase();
}

export function etiquetaCombustible(valor: string): string {
  return COMBUSTIBLES[valor] ?? capitalizar(valor);
}

export function etiquetaTransmision(valor: string): string {
  return TRANSMISIONES[valor] ?? capitalizar(valor);
}