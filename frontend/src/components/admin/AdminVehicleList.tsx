"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { AdminApiError, escribirJson, obtenerJson } from "@/lib/admin-api";
import { formatearKm, formatearPrecio } from "@/lib/format";
import type { AdminVehicle, Page } from "@/lib/types";
import Link from "next/link";
const POR_PAGINA = 12;

type Resultado = { clave: string; pagina?: Page<AdminVehicle>; error?: string };

export default function AdminVehicleList() {
  const router = useRouter();
  const [numero, setNumero] = useState(0);
  const [intento, setIntento] = useState(0);
  const [resultado, setResultado] = useState<Resultado | null>(null);
  const clave = `${numero}:${intento}`;

  useEffect(() => {
    let activo = true;
    obtenerJson<Page<AdminVehicle>>(
      `/api/admin/vehicles?page=${numero}&size=${POR_PAGINA}`,
    )
      .then((pagina) => {
        if (activo) setResultado({ clave, pagina });
      })
      .catch((err) => {
        if (!activo) return;
        if (err instanceof AdminApiError && err.status === 401) {
          router.replace("/admin/login");
          return;
        }
        setResultado({ clave, error: "No se pudo cargar el listado" });
      });
    return () => {
      activo = false;
    };
  }, [numero, intento, clave, router]);

  function actualizarVehiculo(actualizado: AdminVehicle) {
    setResultado((prev) => {
      if (!prev?.pagina) return prev;
      return {
        ...prev,
        pagina: {
          ...prev.pagina,
          content: prev.pagina.content.map((v) =>
            v.id === actualizado.id ? actualizado : v,
          ),
        },
      };
    });
  }

  function sesionVencida() {
    router.replace("/admin/login");
  }

  const cargando = resultado?.clave !== clave;
  const datos = resultado?.pagina;

    function alEliminar() {
    if (datos && datos.content.length === 1 && numero > 0) {
      setNumero((n) => n - 1);
    } else {
      setIntento((i) => i + 1);
    }
  }

  if (cargando && !datos) {
    return (
      <p className="mt-6 text-neutral-600 dark:text-neutral-400">
        Cargando vehículos…
      </p>
    );
  }

  if (!cargando && resultado?.error) {
    return (
      <div className="mt-6 space-y-3">
        <p role="alert" className="text-red-600 dark:text-red-400">
          {resultado.error}
        </p>
        <button
          type="button"
          onClick={() => setIntento((i) => i + 1)}
          className="rounded-lg border border-neutral-300 px-3 py-1.5 text-sm font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
        >
          Reintentar
        </button>
      </div>
    );
  }

  if (!datos) return null;

  if (datos.totalElements === 0) {
    return (
      <p className="mt-6 text-neutral-600 dark:text-neutral-400">
        Todavía no cargaste vehículos.
      </p>
    );
  }

  return (
    <section className="mt-6" aria-busy={cargando}>
      <p className="mb-3 text-sm text-neutral-600 dark:text-neutral-400">
        {datos.totalElements}{" "}
        {datos.totalElements === 1 ? "vehículo" : "vehículos"}
      </p>

      <ul
        className={`divide-y divide-neutral-200 rounded-xl border border-neutral-200 dark:divide-neutral-800 dark:border-neutral-800 ${cargando ? "opacity-60" : ""}`}
      >
        {datos.content.map((v) => (
          <FilaVehiculo
            key={v.id}
            vehiculo={v}
            alActualizar={actualizarVehiculo}
            alVencerSesion={sesionVencida}
            alEliminar={alEliminar}
          />
        ))}
      </ul>

      {datos.totalPages > 1 && (
        <nav
          aria-label="Paginación"
          className="mt-6 flex items-center justify-center gap-4"
        >
          <button
            type="button"
            disabled={numero === 0 || cargando}
            onClick={() => setNumero((n) => n - 1)}
            className="rounded-lg border border-neutral-300 px-4 py-2 text-sm font-medium hover:bg-neutral-100 disabled:cursor-not-allowed disabled:opacity-40 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            ← Anterior
          </button>
          <span className="text-sm text-neutral-600 dark:text-neutral-400">
            Página {numero + 1} de {datos.totalPages}
          </span>
          <button
            type="button"
            disabled={numero + 1 >= datos.totalPages || cargando}
            onClick={() => setNumero((n) => n + 1)}
            className="rounded-lg border border-neutral-300 px-4 py-2 text-sm font-medium hover:bg-neutral-100 disabled:cursor-not-allowed disabled:opacity-40 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            Siguiente →
          </button>
        </nav>
      )}
    </section>
  );
}

type PropsFila = {
  vehiculo: AdminVehicle;
  alActualizar: (v: AdminVehicle) => void;
  alVencerSesion: () => void;
  alEliminar: () => void;
};

function FilaVehiculo({
  vehiculo,
  alActualizar,
  alVencerSesion,
  alEliminar,
}: PropsFila) {
  const [guardando, setGuardando] = useState(false);
  const [confirmando, setConfirmando] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const foto = vehiculo.images.find((i) => i.primary) ?? vehiculo.images[0];

  async function eliminar() {
    if (guardando) return;
    setGuardando(true);
    setError(null);
    try {
      await escribirJson(`/api/admin/vehicles/${vehiculo.id}`, "DELETE");
      alEliminar();
    } catch (err) {
      if (err instanceof AdminApiError && err.status === 401) {
        alVencerSesion();
        return;
      }
      if (err instanceof AdminApiError && err.status === 404) {
        alEliminar();
        return;
      }
      setError(
        err instanceof AdminApiError
          ? err.message
          : "No se pudo eliminar el vehículo",
      );
      setConfirmando(false);
    } finally {
      setGuardando(false);
    }
  }

  async function cambiarDisponibilidad() {
    if (guardando) return;
    const nuevo = !vehiculo.available;
    setGuardando(true);
    setError(null);
    try {
      const respuesta = await escribirJson<AdminVehicle>(
        `/api/admin/vehicles/${vehiculo.id}/availability`,
        "PATCH",
        { available: nuevo },
      );
      alActualizar(respuesta ?? { ...vehiculo, available: nuevo });
    } catch (err) {
      if (err instanceof AdminApiError && err.status === 401) {
        alVencerSesion();
        return;
      }
      setError(
        err instanceof AdminApiError
          ? err.message
          : "No se pudo cambiar la disponibilidad",
      );
    } finally {
      setGuardando(false);
    }
  }

  return (
    <li className="p-3 sm:p-4">
      <div className="flex items-center gap-4">
        <div className="h-16 w-20 shrink-0 overflow-hidden rounded-lg bg-neutral-200 dark:bg-neutral-800">
          {foto ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img
              src={foto.urls.thumb}
              alt=""
              loading="lazy"
              decoding="async"
              className="h-full w-full object-cover"
            />
          ) : (
            <div className="flex h-full w-full items-center justify-center text-xs text-neutral-500">
              Sin foto
            </div>
          )}
        </div>

        <div className="min-w-0 flex-1">
          <p className="truncate font-semibold">{vehiculo.name}</p>
          <p className="text-sm text-neutral-600 dark:text-neutral-400">
            {formatearPrecio(vehiculo.price, vehiculo.currency)} ·{" "}
            {vehiculo.year} · {formatearKm(vehiculo.mileage)}
          </p>
          <p className="text-xs text-neutral-500">
            {vehiculo.images.length}{" "}
            {vehiculo.images.length === 1 ? "foto" : "fotos"}
          </p>
        </div>

        <div className="flex shrink-0 flex-col items-end gap-2">
          <span
            className={`rounded-full px-2.5 py-1 text-xs font-medium ${
              vehiculo.available
                ? "bg-green-100 text-green-800 dark:bg-green-900/40 dark:text-green-300"
                : "bg-neutral-200 text-neutral-700 dark:bg-neutral-800 dark:text-neutral-300"
            }`}
          >
            {vehiculo.available ? "Disponible" : "Oculto"}
          </span>
          <button
            type="button"
            onClick={cambiarDisponibilidad}
            disabled={guardando}
            aria-label={`${vehiculo.available ? "Ocultar" : "Publicar"} ${vehiculo.name}`}
            className="rounded-lg border border-neutral-300 px-3 py-1 text-xs font-medium hover:bg-neutral-100 disabled:cursor-not-allowed disabled:opacity-50 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            {guardando
              ? "Guardando…"
              : vehiculo.available
                ? "Ocultar"
                : "Publicar"}
          </button>
          <Link
            href={`/admin/vehiculos/${vehiculo.id}`}
            aria-label={`Editar ${vehiculo.name}`}
            className="rounded-lg border border-neutral-300 px-3 py-1 text-xs font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
          >
            Editar
          </Link>
          <button
            type="button"
            onClick={() => setConfirmando(true)}
            disabled={guardando || confirmando}
            aria-label={`Eliminar ${vehiculo.name}`}
            className="rounded-lg border border-neutral-300 px-3 py-1 text-xs font-medium text-red-700 hover:bg-neutral-100 disabled:cursor-not-allowed disabled:opacity-50 dark:border-neutral-700 dark:text-red-400 dark:hover:bg-neutral-800"
          >
            Eliminar
          </button>
        </div>
      </div>

      {confirmando && (
        <div className="mt-3 rounded-lg border border-red-300 bg-red-50 p-3 dark:border-red-900 dark:bg-red-950/40">
          <p className="text-sm">
            ¿Eliminar <strong>{vehiculo.name}</strong>? Se borran también sus{" "}
            {vehiculo.images.length}{" "}
            {vehiculo.images.length === 1 ? "foto" : "fotos"} y no se puede
            deshacer.
          </p>
          <div className="mt-3 flex gap-2">
            <button
              type="button"
              onClick={eliminar}
              disabled={guardando}
              className="rounded-lg bg-red-700 px-3 py-1.5 text-sm font-semibold text-white hover:bg-red-800 disabled:opacity-60"
            >
              {guardando ? "Eliminando…" : "Sí, eliminar"}
            </button>
            <button
              type="button"
              onClick={() => setConfirmando(false)}
              disabled={guardando}
              className="rounded-lg border border-neutral-300 px-3 py-1.5 text-sm font-medium hover:bg-neutral-100 disabled:opacity-60 dark:border-neutral-700 dark:hover:bg-neutral-800"
            >
              Cancelar
            </button>
          </div>
        </div>
      )}

      {error && (
        <p role="alert" className="mt-2 text-sm text-red-600 dark:text-red-400">
          {error}
        </p>
      )}
    </li>
  );
}