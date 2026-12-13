import { Oswald, Plus_Jakarta_Sans } from "next/font/google";
import type { VehicleImage, VehicleSummary } from "@/lib/types";
import {
  etiquetaCombustible,
  etiquetaTransmision,
  formatearKm,
  formatearPrecio,
} from "@/lib/format";
import VehicleGallery from "./VehicleGallery";

const oswald = Oswald({
  subsets: ["latin"],
  weight: ["600", "700"],
});

const jakarta = Plus_Jakarta_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
});

type Props = {
  vehiculo: VehicleSummary;
  imagenes: VehicleImage[];
  prioritaria?: boolean;
};

export default function VehicleCard({
  vehiculo,
  imagenes,
  prioritaria = false,
}: Props) {
  return (
    <li className="h-full">
      <article className="card-glow-wrapper group relative h-full rounded-2xl border border-white/10 bg-[#141311] transition-all duration-300 hover:-translate-y-1 hover:border-[#c9a96e]/40">
        {/* Capas de luz giratoria en el borde */}
        <div className="card-spin card-spin-blur" aria-hidden="true" />
        <div className="card-spin card-spin-intense" aria-hidden="true" />

        {/* Contenido interior de la tarjeta con padding */}
        <div
          className={`${jakarta.className} card-glow-inner relative z-10 flex h-full flex-col bg-[#141311] p-4 text-[#f4f0e8] sm:p-3`}
        >
          {/* Contenedor de la foto */}
          <div className="aspect-[16/10] w-full overflow-hidden rounded-xl border border-white/[0.06] bg-[#0d0c0a] [&>div]:h-full [&>div]:w-full [&_img]:h-full [&_img]:w-full [&_img]:object-cover">
            <VehicleGallery
              imagenes={imagenes}
              nombre={vehiculo.name}
              prioritaria={prioritaria}
            />
          </div>

          {/* Info principal y fila inferior */}
          <div className="flex flex-1 flex-col pt-4">
            <h2
              className={`${oswald.className} line-clamp-2 text-[1.2rem] font-bold uppercase leading-snug tracking-[0.03em] text-[#f4f0e8]`}
            >
              {vehiculo.name}
            </h2>

            <p className="mt-1.5 text-xs tabular-nums text-neutral-400">
              {vehiculo.year} | {formatearKm(vehiculo.mileage)}
            </p>

            {/* Fila inferior */}
            <div className="mt-auto flex flex-wrap items-center justify-between gap-3 pt-2">
              <span
                className={`${oswald.className} text-xl font-bold tracking-[0.01em] tabular-nums text-[#c9a96e]`}
              >
                {formatearPrecio(vehiculo.price, vehiculo.currency)}
              </span>
              <div className="flex w-full flex-wrap items-center justify-between gap-3">
                {/* Todo lo demás a la izquierda */}
                <div className="flex flex-wrap items-center gap-2.5">
                  <div className="flex items-center gap-1.5">
                    <span className="rounded-full border border-[#c9a96e]/25 bg-[#c9a96e]/10 px-2.5 py-0.5 text-[11px] font-medium text-[#d4b882]">
                      {etiquetaCombustible(vehiculo.fuelType)}
                    </span>
                    <span className="rounded-full border border-[#c9a96e]/25 bg-[#c9a96e]/10 px-2.5 py-0.5 text-[11px] font-medium text-[#d4b882]">
                      {etiquetaTransmision(vehiculo.transmission)}
                    </span>
                  </div>
                </div>

                {/* Enlace sin recuadro ni subrayado */}
                <a
                  href={vehiculo.publicationUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex shrink-0 items-center gap-1 text-xs font-medium text-[#c9a96e] no-underline transition-colors duration-200 hover:text-[#fefbe3] hover:no-underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c9a96e]"
                >
                  Ir a la publicación →
                </a>
              </div>
            </div>
          </div>
        </div>
      </article>
    </li>
  );
}