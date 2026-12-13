import Link from "next/link";
import { redirect } from "next/navigation";
import VehicleCard from "@/components/VehicleCard";
import SiteHeader from "@/components/SiteHeader";
import { listarVehiculos, obtenerVehiculo } from "@/lib/api";
import { Oswald , Space_Mono} from "next/font/google";

const tituloFont = Oswald({
  subsets: ["latin"],
  weight: ["600", "700"],
});

const kickerFont = Space_Mono({
  subsets: ["latin"],
  weight: ["400", "700"],
});
const POR_PAGINA = 12;
const PAGINA_MAXIMA = 100000;

type Props = {
  searchParams: Promise<{ pagina?: string | string[] }>;
};

function leerPagina(crudo: string | string[] | undefined): number {
  const valor = Array.isArray(crudo) ? crudo[0] : crudo;
  const numero = Number.parseInt(valor ?? "1", 10);
  if (!Number.isFinite(numero) || numero < 1) return 1;
  return Math.min(numero, PAGINA_MAXIMA);
}

export default async function Home({ searchParams }: Props) {
  const { pagina: crudo } = await searchParams;
  const pagina = leerPagina(crudo);

  const datos = await listarVehiculos(pagina - 1, POR_PAGINA);

  // Si piden una página que no existe, vamos a la última.
  if (datos.totalPages > 0 && pagina > datos.totalPages) {
    redirect(`/?pagina=${datos.totalPages}`);
  }

  // Todas las fotos de cada vehículo de la página, pedidas en paralelo.
  // Si el detalle de alguno falla, esa tarjeta usa solo su portada.
  const detalles = await Promise.all(
    datos.content.map((v) => obtenerVehiculo(v.id).catch(() => null)),
  );

   return (
    <>
      <SiteHeader />
      <main className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6">
      <header className="mb-10 text-center">
        {/* <p className={`${kickerFont.className} mb-3 text-xs uppercase tracking-[0.22em] text-amber-400`}>
          SELECCIÓN EXCLUSIVA — VEHÍCULOS VERIFICADOS
        </p> */}

        <h1
          className={`${tituloFont.className} text-4xl font-bold uppercase tracking-[0.04em] text-[#f2efe9] sm:text-5xl md:text-6xl`}
        >
          AUTOS DISPONIBLES
        </h1>

        {datos.totalElements > 0 && (
          <p className="mx-auto mt-3 max-w-2xl text-sm text-neutral-400 sm:text-base">
            Autos y motos con historial verificado. Financiación y transferencia en el día.
          </p>
        )}
      </header>

      {datos.content.length === 0 ? (
        <p className="py-16 text-center text-neutral-600 dark:text-neutral-400">
          Todavía no hay vehículos disponibles.
        </p>
      ) : (
        <ul className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
          {datos.content.map((v, i) => (
            <VehicleCard
              key={v.id}
              vehiculo={v}
              imagenes={detalles[i]?.images ?? (v.cover ? [v.cover] : [])}
              prioritaria={i < 3}
            />
          ))}
        </ul>
      )}

      {datos.totalPages > 1 && (
        <Paginacion actual={pagina} total={datos.totalPages} />
      )}
    </main>
    </>
  );
}

function Paginacion({ actual, total }: { actual: number; total: number }) {
  const base =
    "rounded-lg border border-neutral-300 px-4 py-2 text-sm font-medium dark:border-neutral-700";
  const activo = `${base} hover:bg-neutral-100 dark:hover:bg-neutral-800`;
  const inactivo = `${base} cursor-not-allowed opacity-40`;

  return (
    <nav
      aria-label="Paginación"
      className="mt-10 flex items-center justify-center gap-4"
    >
      {actual > 1 ? (
        <Link href={`/?pagina=${actual - 1}`} className={activo}>
          ← Anterior
        </Link>
      ) : (
        <span aria-disabled="true" className={inactivo}>
          ← Anterior
        </span>
      )}

      <span className="text-sm text-neutral-600 dark:text-neutral-400">
        Página {actual} de {total}
      </span>

      {actual < total ? (
        <Link href={`/?pagina=${actual + 1}`} className={activo}>
          Siguiente →
        </Link>
      ) : (
        <span aria-disabled="true" className={inactivo}>
          Siguiente →
        </span>
      )}
    </nav>
  );
}