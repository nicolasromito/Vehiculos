import type { VehicleImage, VehicleSummary } from "@/lib/types";
import {
  etiquetaCombustible,
  etiquetaTransmision,
  formatearKm,
  formatearPrecio,
} from "@/lib/format";
import VehicleGallery from "./VehicleGallery";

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
    <li>
      <article className="flex h-full flex-col overflow-hidden rounded-xl border border-neutral-200 bg-white text-neutral-900 shadow-sm dark:border-neutral-800 dark:bg-neutral-900 dark:text-neutral-100">
        <VehicleGallery
          imagenes={imagenes}
          nombre={vehiculo.name}
          prioritaria={prioritaria}
        />

        <div className="flex flex-1 flex-col gap-2 p-4">
          <h2 className="line-clamp-2 min-h-[2.75rem] text-base font-semibold leading-snug">
            {vehiculo.name}
          </h2>
          <p className="text-xl font-bold">
            {formatearPrecio(vehiculo.price, vehiculo.currency)}
          </p>
          <p className="text-sm text-neutral-600 dark:text-neutral-400">
            {vehiculo.year} · {formatearKm(vehiculo.mileage)}
          </p>
          <p className="text-sm text-neutral-600 dark:text-neutral-400">
            {etiquetaCombustible(vehiculo.fuelType)} ·{" "}
            {etiquetaTransmision(vehiculo.transmission)}
          </p>

          <a
            href={vehiculo.publicationUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="mt-auto block rounded-lg bg-blue-700 px-4 py-2.5 text-center text-sm font-semibold text-white hover:bg-blue-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
          >
            Ir a la publicación
          </a>
        </div>
      </article>
    </li>
  );
}