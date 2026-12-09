"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import VehicleForm from "@/components/admin/VehicleForm";
import { AdminApiError, escribirJson, obtenerJson } from "@/lib/admin-api";
import type { AdminVehicle, VehicleInput } from "@/lib/types";
import PhotoManager from "@/components/admin/PhotoManager";
type Estado =
  | { tipo: "cargando" }
  | { tipo: "listo"; vehiculo: AdminVehicle }
  | { tipo: "no-encontrado" }
  | { tipo: "error" };

export default function EditarVehiculo() {
  const router = useRouter();
  const { id } = useParams<{ id: string }>();
  const idValido = /^\d{1,18}$/.test(id);
  const [cargado, setCargado] = useState<Estado>({ tipo: "cargando" });

  useEffect(() => {
    if (!idValido) return;
    let activo = true;
    obtenerJson<AdminVehicle>(`/api/admin/vehicles/${id}`)
      .then((vehiculo) => {
        if (activo) setCargado({ tipo: "listo", vehiculo });
      })
      .catch((err) => {
        if (!activo) return;
        if (err instanceof AdminApiError && err.status === 401) {
          router.replace("/admin/login");
        } else if (err instanceof AdminApiError && err.status === 404) {
          setCargado({ tipo: "no-encontrado" });
        } else {
          setCargado({ tipo: "error" });
        }
      });
    return () => {
      activo = false;
    };
  }, [id, idValido, router]);

  async function guardar(datos: VehicleInput) {
    await escribirJson(`/api/admin/vehicles/${id}`, "PUT", datos);
    router.push("/admin");
  }

  const estado: Estado = idValido ? cargado : { tipo: "no-encontrado" };

  return (
    <main className="mx-auto w-full max-w-2xl px-4 py-8 sm:px-6">
      <Link
        href="/admin"
        className="text-sm font-medium text-blue-700 hover:underline dark:text-blue-400"
      >
        ← Volver al listado
      </Link>

      {estado.tipo === "cargando" && (
        <p className="mt-6 text-neutral-600 dark:text-neutral-400">Cargando…</p>
      )}

      {estado.tipo === "no-encontrado" && (
        <p role="alert" className="mt-6">
          No se encontró el vehículo.
        </p>
      )}

      {estado.tipo === "error" && (
        <p role="alert" className="mt-6 text-red-600 dark:text-red-400">
          No se pudo cargar el vehículo. Probá recargar la página.
        </p>
      )}

      {estado.tipo === "listo" && (
        <>
          <h1 className="mb-6 mt-4 text-2xl font-bold">Editar vehículo</h1>
          <VehicleForm
            textoBoton="Guardar cambios"
            enviar={guardar}
            inicial={{
              name: estado.vehiculo.name,
              year: String(estado.vehiculo.year),
              mileage: String(estado.vehiculo.mileage),
              fuelType: estado.vehiculo.fuelType,
              transmission: estado.vehiculo.transmission,
              price: String(estado.vehiculo.price),
              currency: estado.vehiculo.currency,
              publicationUrl: estado.vehiculo.publicationUrl,
            }}
          />
          <PhotoManager
            vehiculoId={estado.vehiculo.id}
            inicial={estado.vehiculo.images}
          />
        </>
      )}
    </main>
  );
}