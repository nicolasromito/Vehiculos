import type { Page, VehicleDetail, VehicleSummary } from "./types";

// Solo para usar desde código que corre en el servidor (Server Components).
const BASE = process.env.API_INTERNAL_URL ?? "http://127.0.0.1:8080";

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

async function pedir(ruta: string): Promise<Response> {
  try {
    return await fetch(`${BASE}${ruta}`, { cache: "no-store" });
  } catch {
    // status 0 = ni siquiera hubo respuesta (backend caído, red, etc.)
    throw new ApiError(0, "No se pudo conectar con el servidor");
  }
}

export async function listarVehiculos(
  page = 0,
  size = 12,
): Promise<Page<VehicleSummary>> {
  const res = await pedir(`/api/public/vehicles?page=${page}&size=${size}`);
  if (!res.ok) {
    throw new ApiError(res.status, "No se pudo cargar el catálogo");
  }
  return (await res.json()) as Page<VehicleSummary>;
}

// Devuelve null si el vehículo no existe o no está disponible (404).
export async function obtenerVehiculo(
  id: string | number,
): Promise<VehicleDetail | null> {
  const res = await pedir(
    `/api/public/vehicles/${encodeURIComponent(String(id))}`,
  );
  if (res.status === 404) return null;
  if (!res.ok) {
    throw new ApiError(res.status, "No se pudo cargar el vehículo");
  }
  return (await res.json()) as VehicleDetail;
}