"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import VehicleForm from "@/components/admin/VehicleForm";
import { escribirJson } from "@/lib/admin-api";
import type { AdminVehicle, VehicleInput } from "@/lib/types";

export default function NuevoVehiculo() {
  const router = useRouter();

  async function crear(datos: VehicleInput) {
    const creado = await escribirJson<AdminVehicle>(
      "/api/admin/vehicles",
      "POST",
      datos,
    );
    // Si el backend no devolvió el id, volvemos al listado como antes.
    router.push(
      creado && Number.isFinite(creado.id)
        ? `/admin/vehiculos/${creado.id}/fotos`
        : "/admin",
    );
  }

  return (
    <main className="mx-auto w-full max-w-2xl px-4 py-8 sm:px-6">
      <Link
        href="/admin"
        className="text-sm font-medium text-blue-700 hover:underline dark:text-blue-400"
      >
        ← Volver al listado
      </Link>
      <h1 className="mb-6 mt-4 text-2xl font-bold">Nuevo vehículo</h1>
      <VehicleForm textoBoton="Crear vehículo" enviar={crear} />
    </main>
  );
}