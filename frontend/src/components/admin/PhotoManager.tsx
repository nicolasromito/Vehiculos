"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import {
  AdminApiError,
  escribirJson,
  obtenerJson,
  subirArchivo,
} from "@/lib/admin-api";
import type { AdminImage, AdminVehicle } from "@/lib/types";

const MAX_BYTES = 10 * 1024 * 1024;
const MAX_FOTOS = 40;
const TIPOS = ["image/jpeg", "image/png"];

type Item = {
  clave: number;
  archivo: File;
  vista: string;
  estado: "pendiente" | "subiendo" | "error";
  error?: string;
};

function formatearMb(bytes: number): string {
  return `${(bytes / (1024 * 1024)).toLocaleString("es-AR", {
    maximumFractionDigits: 1,
  })} MB`;
}

const botonChico =
  "rounded-md border border-neutral-300 px-2 py-1 text-xs font-medium hover:bg-neutral-100 disabled:cursor-not-allowed disabled:opacity-40 dark:border-neutral-700 dark:hover:bg-neutral-800";

type Props = {
  vehiculoId: number;
  inicial: AdminImage[];
};

export default function PhotoManager({ vehiculoId, inicial }: Props) {
  const router = useRouter();
  const [imagenes, setImagenes] = useState<AdminImage[]>(inicial);
  const [cola, setCola] = useState<Item[]>([]);
  const [avisos, setAvisos] = useState<string[]>([]);
  const [subiendo, setSubiendo] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const [confirmando, setConfirmando] = useState<number | null>(null);
  const [errorFotos, setErrorFotos] = useState<string | null>(null);
  const [urls] = useState(() => new Set<string>());
  const contador = useRef(0);

  // Libera las vistas previas al salir de la pantalla.
  useEffect(() => {
    return () => {
      urls.forEach((u) => URL.revokeObjectURL(u));
    };
  }, [urls]);

  function liberar(vista: string) {
    URL.revokeObjectURL(vista);
    urls.delete(vista);
  }

  // ---------- Carga de fotos nuevas ----------

  function alElegir(e: React.ChangeEvent<HTMLInputElement>) {
    const elegidos = Array.from(e.target.files ?? []);
    e.target.value = ""; // permite volver a elegir el mismo archivo

    const rechazos: string[] = [];
    const nuevos: Item[] = [];

    for (const archivo of elegidos) {
      if (imagenes.length + cola.length + nuevos.length >= MAX_FOTOS) {
        rechazos.push(`${archivo.name}: máximo ${MAX_FOTOS} fotos por vehículo`);
        continue;
      }
      if (!TIPOS.includes(archivo.type)) {
        rechazos.push(`${archivo.name}: solo se aceptan fotos JPEG o PNG`);
        continue;
      }
      if (archivo.size === 0) {
        rechazos.push(`${archivo.name}: el archivo está vacío`);
        continue;
      }
      if (archivo.size > MAX_BYTES) {
        rechazos.push(
          `${archivo.name}: pesa ${formatearMb(archivo.size)} y el máximo es 10 MB`,
        );
        continue;
      }
      const vista = URL.createObjectURL(archivo);
      urls.add(vista);
      contador.current += 1;
      nuevos.push({
        clave: contador.current,
        archivo,
        vista,
        estado: "pendiente",
      });
    }

    setAvisos(rechazos);
    setCola((prev) => [...prev, ...nuevos]);
  }

  function quitar(clave: number) {
    setCola((prev) => {
      const item = prev.find((i) => i.clave === clave);
      if (item) liberar(item.vista);
      return prev.filter((i) => i.clave !== clave);
    });
  }

  function marcar(clave: number, cambios: Partial<Item>) {
    setCola((prev) =>
      prev.map((i) => (i.clave === clave ? { ...i, ...cambios } : i)),
    );
  }

  async function subirTodas() {
    if (subiendo || ocupado) return;
    const pendientes = cola.filter((i) => i.estado !== "subiendo");
    if (pendientes.length === 0) return;

    setSubiendo(true);
    setAvisos([]);

    for (const item of pendientes) {
      marcar(item.clave, { estado: "subiendo", error: undefined });
      try {
        const foto = await subirArchivo<AdminImage>(
          `/api/admin/vehicles/${vehiculoId}/images`,
          item.archivo,
        );
        setImagenes((prev) => [...prev, foto]);
        quitar(item.clave);
      } catch (err) {
        if (err instanceof AdminApiError && err.status === 401) {
          router.replace("/admin/login");
          return;
        }
        const mensaje =
          err instanceof AdminApiError
            ? err.message
            : "No se pudo subir la foto";
        marcar(item.clave, { estado: "error", error: mensaje });
        if (err instanceof AdminApiError && err.status === 0) break; // sin conexión
      }
    }
    setSubiendo(false);
  }

  // ---------- Gestión de las fotos existentes ----------

  async function recargarFotos(): Promise<boolean> {
    try {
      const v = await obtenerJson<AdminVehicle>(
        `/api/admin/vehicles/${vehiculoId}`,
      );
      setImagenes(v.images);
      return true;
    } catch {
      return false;
    }
  }

  // Una sola operación a la vez; maneja el error y la sesión vencida.
  async function ejecutar(accion: () => Promise<void>, mensajeError: string) {
    if (ocupado || subiendo) return;
    setOcupado(true);
    setErrorFotos(null);
    try {
      await accion();
    } catch (err) {
      if (err instanceof AdminApiError && err.status === 401) {
        router.replace("/admin/login");
        return;
      }
      setErrorFotos(err instanceof AdminApiError ? err.message : mensajeError);
    } finally {
      setOcupado(false);
    }
  }

  function hacerPrincipal(id: number) {
    void ejecutar(async () => {
      await escribirJson(
        `/api/admin/vehicles/${vehiculoId}/images/${id}/primary`,
        "PATCH",
      );
      setImagenes((prev) => prev.map((i) => ({ ...i, primary: i.id === id })));
    }, "No se pudo cambiar la foto principal");
  }

  function mover(indice: number, desplazamiento: -1 | 1) {
    const destino = indice + desplazamiento;
    if (destino < 0 || destino >= imagenes.length) return;
    const nuevo = [...imagenes];
    [nuevo[indice], nuevo[destino]] = [nuevo[destino], nuevo[indice]];

    void ejecutar(async () => {
      const respuesta = await escribirJson<AdminImage[]>(
        `/api/admin/vehicles/${vehiculoId}/images/order`,
        "PUT",
        { imageIds: nuevo.map((i) => i.id) },
      );
      setImagenes(Array.isArray(respuesta) ? respuesta : nuevo);
    }, "No se pudo cambiar el orden");
  }

  function eliminar(id: number) {
    void ejecutar(async () => {
      try {
        await escribirJson(
          `/api/admin/vehicles/${vehiculoId}/images/${id}`,
          "DELETE",
        );
      } catch (err) {
        // 404: ya no existe (por ejemplo, la borraron desde otra pestaña).
        if (!(err instanceof AdminApiError && err.status === 404)) throw err;
      }
      setConfirmando(null);
      // Si era la principal, el backend promueve otra: la leemos en vez de adivinar.
      const ok = await recargarFotos();
      if (!ok) setImagenes((prev) => prev.filter((i) => i.id !== id));
    }, "No se pudo eliminar la foto");
  }

  const pendientes = cola.filter((i) => i.estado !== "subiendo").length;
  const bloqueado = ocupado || subiendo;

  return (
    <section className="mt-10 border-t border-neutral-200 pt-6 dark:border-neutral-800">
      <h2 className="text-lg font-bold">Fotos</h2>
      <p className="mt-1 text-sm text-neutral-600 dark:text-neutral-400">
        {imagenes.length} de {MAX_FOTOS} fotos · JPEG o PNG, hasta 10 MB cada una
      </p>

      {errorFotos && (
        <p role="alert" className="mt-3 text-sm font-medium text-red-600 dark:text-red-400">
          {errorFotos}
        </p>
      )}

      {imagenes.length === 0 ? (
        <p className="mt-4 text-sm text-neutral-600 dark:text-neutral-400">
          Este vehículo todavía no tiene fotos.
        </p>
      ) : (
        <ul className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3" aria-busy={ocupado}>
          {imagenes.map((img, i) => (
            <li
              key={img.id}
              className="flex flex-col overflow-hidden rounded-lg border border-neutral-200 dark:border-neutral-800"
            >
              <div className="relative bg-neutral-200 dark:bg-neutral-800">
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={img.urls.thumb}
                  alt={`Foto ${i + 1}`}
                  loading="lazy"
                  decoding="async"
                  className="aspect-[4/3] w-full object-cover"
                />
                <span className="absolute bottom-2 left-2 rounded-full bg-black/60 px-2 py-0.5 text-xs font-medium text-white">
                  {i + 1}
                </span>
                {img.primary && (
                  <span className="absolute left-2 top-2 rounded-full bg-blue-700 px-2 py-0.5 text-xs font-medium text-white">
                    Principal
                  </span>
                )}
              </div>

              {confirmando === img.id ? (
                <div className="space-y-2 p-2">
                  <p className="text-xs font-medium">¿Eliminar esta foto?</p>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => eliminar(img.id)}
                      disabled={bloqueado}
                      className="rounded-md bg-red-700 px-2 py-1 text-xs font-semibold text-white hover:bg-red-800 disabled:opacity-50"
                    >
                      Sí, eliminar
                    </button>
                    <button
                      type="button"
                      onClick={() => setConfirmando(null)}
                      disabled={bloqueado}
                      className={botonChico}
                    >
                      Cancelar
                    </button>
                  </div>
                </div>
              ) : (
                <div className="flex flex-wrap items-center gap-1.5 p-2">
                  <button
                    type="button"
                    onClick={() => mover(i, -1)}
                    disabled={bloqueado || i === 0}
                    aria-label={`Mover la foto ${i + 1} antes`}
                    className={botonChico}
                  >
                    ←
                  </button>
                  <button
                    type="button"
                    onClick={() => mover(i, 1)}
                    disabled={bloqueado || i === imagenes.length - 1}
                    aria-label={`Mover la foto ${i + 1} después`}
                    className={botonChico}
                  >
                    →
                  </button>
                  {!img.primary && (
                    <button
                      type="button"
                      onClick={() => hacerPrincipal(img.id)}
                      disabled={bloqueado}
                      aria-label={`Hacer principal la foto ${i + 1}`}
                      className={botonChico}
                    >
                      Principal
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => setConfirmando(img.id)}
                    disabled={bloqueado}
                    aria-label={`Eliminar la foto ${i + 1}`}
                    className={`${botonChico} ml-auto text-red-700 dark:text-red-400`}
                  >
                    Eliminar
                  </button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}

      <div className="mt-6">
        <label
          htmlFor="fotos"
          className="inline-block cursor-pointer rounded-lg border border-neutral-300 px-4 py-2 text-sm font-medium hover:bg-neutral-100 dark:border-neutral-700 dark:hover:bg-neutral-800"
        >
          Elegir fotos
        </label>
        <input
          id="fotos"
          type="file"
          multiple
          accept="image/jpeg,image/png"
          onChange={alElegir}
          disabled={bloqueado}
          className="sr-only"
        />
      </div>

      {avisos.length > 0 && (
        <ul role="alert" className="mt-3 space-y-1 text-sm text-red-600 dark:text-red-400">
          {avisos.map((a, i) => (
            <li key={i}>{a}</li>
          ))}
        </ul>
      )}

      {cola.length > 0 && (
        <div className="mt-4 space-y-3">
          <ul className="space-y-2">
            {cola.map((item) => (
              <li
                key={item.clave}
                className="flex items-center gap-3 rounded-lg border border-neutral-200 p-2 dark:border-neutral-800"
              >
                {/* eslint-disable-next-line @next/next/no-img-element */}
                <img
                  src={item.vista}
                  alt=""
                  className="h-14 w-16 shrink-0 rounded object-cover"
                />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium">
                    {item.archivo.name}
                  </p>
                  <p className="text-xs text-neutral-600 dark:text-neutral-400">
                    {formatearMb(item.archivo.size)} ·{" "}
                    {item.estado === "subiendo"
                      ? "Subiendo…"
                      : item.estado === "error"
                        ? "No se pudo subir"
                        : "Lista para subir"}
                  </p>
                  {item.error && (
                    <p role="alert" className="text-xs text-red-600 dark:text-red-400">
                      {item.error}
                    </p>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => quitar(item.clave)}
                  disabled={item.estado === "subiendo"}
                  aria-label={`Quitar ${item.archivo.name}`}
                  className="rounded-lg border border-neutral-300 px-2.5 py-1 text-xs font-medium hover:bg-neutral-100 disabled:opacity-40 dark:border-neutral-700 dark:hover:bg-neutral-800"
                >
                  Quitar
                </button>
              </li>
            ))}
          </ul>

          <button
            type="button"
            onClick={subirTodas}
            disabled={bloqueado || pendientes === 0}
            className="rounded-lg bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 disabled:opacity-60 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
          >
            {subiendo
              ? "Subiendo…"
              : `Subir ${pendientes} ${pendientes === 1 ? "foto" : "fotos"}`}
          </button>
        </div>
      )}
    </section>
  );
}