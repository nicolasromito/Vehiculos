"use client";

import { useEffect, useRef, useState } from "react";
import type { VehicleImage } from "@/lib/types";
import { altoDe, anchoDe, srcSet, type Variante } from "@/lib/images";

const SIZES = "(min-width: 1024px) 384px, (min-width: 640px) 50vw, 100vw";
const VARIANTES: Variante[] = ["thumb", "medium"];
const UMBRAL_SWIPE = 40;

type Props = {
  imagenes: VehicleImage[];
  nombre: string;
  prioritaria?: boolean;
};

const botonFlecha =
  "absolute top-1/2 flex size-10 -translate-y-1/2 items-center justify-center rounded-full bg-black/50 text-white opacity-0 transition-opacity duration-200 hover:bg-black/70 group-hover:opacity-100 focus-visible:opacity-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white";
export default function VehicleGallery({
  imagenes,
  nombre,
  prioritaria = false,
}: Props) {
  const [indice, setIndice] = useState(0);
  const inicioToque = useRef<{ x: number; y: number } | null>(null);
  const total = imagenes.length;

  // Precarga la foto anterior y la siguiente para que el cambio sea instantáneo.
  useEffect(() => {
    if (total < 2) return;
    for (const desplazamiento of [1, -1]) {
      const vecina = imagenes[(indice + desplazamiento + total) % total];
      const pre = new window.Image();
      pre.sizes = SIZES;
      pre.srcset = srcSet(vecina, VARIANTES);
      pre.src = vecina.urls.medium;
    }
  }, [indice, imagenes, total]);

  if (total === 0) {
    return (
      <div className="flex aspect-[4/3] items-center justify-center bg-neutral-200 text-sm text-neutral-500 dark:bg-neutral-800">
        Sin foto
      </div>
    );
  }

  const imagen = imagenes[indice];

  function siguiente() {
    setIndice((i) => (i + 1) % total);
  }

  function anterior() {
    setIndice((i) => (i - 1 + total) % total);
  }

  function alEmpezarToque(e: React.TouchEvent) {
    const t = e.touches[0];
    inicioToque.current = { x: t.clientX, y: t.clientY };
  }

  function alTerminarToque(e: React.TouchEvent) {
    const inicio = inicioToque.current;
    inicioToque.current = null;
    if (!inicio || total < 2) return;
    const t = e.changedTouches[0];
    const dx = t.clientX - inicio.x;
    const dy = t.clientY - inicio.y;
    // Ignora toques cortos y gestos más verticales que horizontales (scroll).
    if (Math.abs(dx) < UMBRAL_SWIPE || Math.abs(dx) < Math.abs(dy)) return;
    if (dx < 0) {
      siguiente();
    } else {
      anterior();
    }
  }

  return (
    <div
      className="relative aspect-[4/3] touch-pan-y select-none overflow-hidden bg-neutral-200 dark:bg-neutral-800"
      onTouchStart={alEmpezarToque}
      onTouchEnd={alTerminarToque}
    >
      {/* <img> común a propósito: el backend ya entrega variantes WebP optimizadas. */}
      {/* eslint-disable-next-line @next/next/no-img-element */}
      <img
        src={imagen.urls.medium}
        srcSet={srcSet(imagen, VARIANTES)}
        sizes={SIZES}
        width={anchoDe(imagen, "medium")}
        height={altoDe(imagen, "medium")}
        alt={total > 1 ? `${nombre}, foto ${indice + 1} de ${total}` : nombre}
        loading={prioritaria && indice === 0 ? "eager" : "lazy"}
        decoding="async"
        draggable={false}
        className="h-full w-full object-cover"
      />

      {total > 1 && (
        <>
          <button
            type="button"
            onClick={anterior}
            aria-label="Foto anterior"
            className={`${botonFlecha} left-2`}
          >
            <svg
              viewBox="0 0 24 24"
              className="size-5"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M15 5l-7 7 7 7" />
            </svg>
          </button>
          <button
            type="button"
            onClick={siguiente}
            aria-label="Foto siguiente"
            className={`${botonFlecha} right-2`}
          >
            <svg
              viewBox="0 0 24 24"
              className="size-5"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M9 5l7 7-7 7" />
            </svg>
          </button>
          <p
            aria-live="polite"
            className="absolute bottom-2 right-2 rounded-full bg-black/60 px-2.5 py-1 text-xs font-medium text-white"
          >
            {indice + 1} de {total}
          </p>
        </>
      )}
    </div>
  );
}