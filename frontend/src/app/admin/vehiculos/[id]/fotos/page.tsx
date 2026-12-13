"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import PhotoManager from "@/components/admin/PhotoManager";
import { AdminApiError, obtenerJson } from "@/lib/admin-api";
import type { AdminVehicle } from "@/lib/types";

type Estado =
  | { tipo: "cargando" }
  | { tipo: "listo"; vehiculo: AdminVehicle }
  | { tipo: "no-encontrado" }
  | { tipo: "error" };

export default function FotosVehiculo() {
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
          <h1 className="mb-2 mt-4 break-words text-2xl font-bold">
            Fotos de {estado.vehiculo.name}
          </h1>
          <p className="text-sm text-neutral-600 dark:text-neutral-400">
            El vehículo se guardó como no disponible. Cuando tenga fotos,
            publicalo desde el listado.
          </p>

          <PhotoManager
            vehiculoId={estado.vehiculo.id}
            inicial={estado.vehiculo.images}
          />

          <div className="mt-8 flex flex-wrap items-center gap-4">
            <Link
              href="/admin"
              className="rounded-lg bg-blue-700 px-4 py-2.5 font-semibold text-white hover:bg-blue-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
            >
              Terminar
            </Link>
            <p className="text-xs text-neutral-600 dark:text-neutral-400">
              Antes de terminar, subí las fotos que hayas elegido: las que
              queden sin subir se pierden.
            </p>
          </div>
        </>
      )}
    </main>
  );
}