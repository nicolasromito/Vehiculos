"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import AdminVehicleList from "@/components/admin/AdminVehicleList";
import Link from "next/link";
import {
  AdminApiError,
  cerrarSesion,
  obtenerSesion,
  type Sesion,
} from "@/lib/admin-api";

export default function AdminHome() {
  const router = useRouter();
  const [sesion, setSesion] = useState<Sesion | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let activo = true;
    obtenerSesion()
      .then((s) => {
        if (activo) setSesion(s);
      })
      .catch((err) => {
        if (!activo) return;
        if (err instanceof AdminApiError && err.status === 401) {
          router.replace("/admin/login");
        } else {
          setError("No se pudo verificar la sesión");
        }
      });
    return () => {
      activo = false;
    };
  }, [router]);

  async function salir() {
    try {
      await cerrarSesion();
    } finally {
      router.replace("/admin/login");
    }
  }

  if (error) {
    return (
      <main className="mx-auto w-full max-w-3xl px-4 py-16 text-center">
        <p role="alert">{error}</p>
      </main>
    );
  }

  if (!sesion) {
    return (
      <main className="mx-auto w-full max-w-3xl px-4 py-16 text-center">
        <p className="text-neutral-600 dark:text-neutral-400">Cargando…</p>
      </main>
    );
  }

  return (
    <main className="mx-auto w-full max-w-5xl px-4 py-8 sm:px-6">
      <header className="flex items-center justify-between gap-4">
        <h1 className="text-2xl font-bold">Panel de administración</h1>
        <div className="flex items-center gap-3 text-sm">
          <span className="text-neutral-600 dark:text-neutral-400">
            {sesion.username}
          </span>
          <button
            type="button"
            onClick={salir}
            className="rounded-lg border border-neutral-300 px-3 py-1.5 font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            Cerrar sesión
          </button>
        </div>
      </header>
      <div className="mt-6 flex justify-end">
        <Link
          href="/admin/vehiculos/nuevo"
          className="rounded-lg bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
        >
          Nuevo vehículo
        </Link>
      </div>
      <AdminVehicleList />
    </main>
  );
}