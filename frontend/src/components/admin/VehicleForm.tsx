"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { AdminApiError } from "@/lib/admin-api";
import type { VehicleInput } from "@/lib/types";
import {
  OPCIONES_COMBUSTIBLE,
  OPCIONES_MONEDA,
  OPCIONES_TRANSMISION,
} from "@/lib/vehicle-options";

type Valores = {
  name: string;
  year: string;
  mileage: string;
  fuelType: string;
  transmission: string;
  price: string;
  currency: string;
  publicationUrl: string;
};

type Errores = Partial<Record<keyof Valores, string>>;

type Props = {
  inicial?: Partial<Valores>;
  textoBoton: string;
  enviar: (datos: VehicleInput) => Promise<void>;
};

const VACIO: Valores = {
  name: "",
  year: "",
  mileage: "",
  fuelType: "NAFTA",
  transmission: "MANUAL",
  price: "",
  currency: "ARS",
  publicationUrl: "",
};

function esUrlHttp(texto: string): boolean {
  try {
    const url = new URL(texto);
    return url.protocol === "http:" || url.protocol === "https:";
  } catch {
    return false;
  }
}

// Mismas reglas que VehicleRequest en el backend. El backend sigue siendo
// la autoridad: esto solo avisa antes de enviar.
function validar(v: Valores): Errores {
  const e: Errores = {};

  const nombre = v.name.trim();
  if (!nombre) e.name = "Ingresá el nombre del vehículo";
  else if (nombre.length > 120) e.name = "Máximo 120 caracteres";

  const anioMaximo = new Date().getFullYear() + 1;
  const anio = v.year.trim();
  if (!/^\d{4}$/.test(anio) || Number(anio) < 1900 || Number(anio) > anioMaximo) {
    e.year = `Ingresá un año entre 1900 y ${anioMaximo}`;
  }

  const km = v.mileage.trim();
  if (!/^\d{1,7}$/.test(km) || Number(km) > 2_000_000) {
    e.mileage = "Ingresá un kilometraje entre 0 y 2000000";
  }

  if (!/^\d{1,12}([.,]\d{1,2})?$/.test(v.price.trim())) {
    e.price =
      "Ingresá un precio válido, sin puntos de miles (ej.: 9500000 o 38500,50)";
  }

  if (!esUrlHttp(v.publicationUrl.trim())) {
    e.publicationUrl = "Ingresá una dirección que empiece con http:// o https://";
  }

  return e;
}

const claseControl =
  "mt-1 w-full rounded-lg border bg-white px-3 py-2 text-neutral-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-600 dark:bg-neutral-900 dark:text-neutral-100";

export default function VehicleForm({ inicial, textoBoton, enviar }: Props) {
  const router = useRouter();
  const [valores, setValores] = useState<Valores>({ ...VACIO, ...inicial });
  const [errores, setErrores] = useState<Errores>({});
  const [errorGeneral, setErrorGeneral] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  function cambiar(campo: keyof Valores, valor: string) {
    setValores((prev) => ({ ...prev, [campo]: valor }));
  }

  function propsControl(campo: keyof Valores) {
    const hayError = Boolean(errores[campo]);
    return {
      id: campo,
      name: campo,
      value: valores[campo],
      onChange: (
        e: React.ChangeEvent<
          HTMLInputElement | HTMLSelectElement
        >,
      ) => cambiar(campo, e.target.value),
      "aria-invalid": hayError,
      "aria-describedby": hayError ? `${campo}-error` : undefined,
      className: `${claseControl} ${
        hayError
          ? "border-red-500"
          : "border-neutral-300 dark:border-neutral-700"
      }`,
    };
  }

  async function alEnviar(e: React.SyntheticEvent<HTMLFormElement>) {
    e.preventDefault();
    if (enviando) return;

    const problemas = validar(valores);
    setErrores(problemas);
    setErrorGeneral(null);
    if (Object.keys(problemas).length > 0) return;

    setEnviando(true);
    try {
      await enviar({
        name: valores.name.trim(),
        year: Number(valores.year.trim()),
        mileage: Number(valores.mileage.trim()),
        fuelType: valores.fuelType,
        transmission: valores.transmission,
        price: Number(valores.price.trim().replace(",", ".")),
        currency: valores.currency as "ARS" | "USD",
        publicationUrl: valores.publicationUrl.trim(),
      });
      // Si todo salió bien, quien llamó a enviar() se encarga de navegar.
    } catch (err) {
      if (err instanceof AdminApiError && err.status === 401) {
        router.replace("/admin/login");
        return;
      }
      if (err instanceof AdminApiError) {
        setErrorGeneral(err.message);
        if (err.fields) setErrores(err.fields as Errores);
      } else {
        setErrorGeneral("Ocurrió un error inesperado");
      }
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={alEnviar} noValidate className="space-y-5">
      <Campo id="name" etiqueta="Nombre" error={errores.name}>
        <input type="text" maxLength={120} {...propsControl("name")} />
      </Campo>

      <div className="grid gap-5 sm:grid-cols-2">
        <Campo id="year" etiqueta="Año" error={errores.year}>
          <input type="text" inputMode="numeric" {...propsControl("year")} />
        </Campo>
        <Campo id="mileage" etiqueta="Kilometraje" error={errores.mileage}>
          <input type="text" inputMode="numeric" {...propsControl("mileage")} />
        </Campo>
      </div>

      <div className="grid gap-5 sm:grid-cols-2">
        <Campo id="fuelType" etiqueta="Combustible" error={errores.fuelType}>
          <select {...propsControl("fuelType")}>
            {OPCIONES_COMBUSTIBLE.map((o) => (
              <option key={o.valor} value={o.valor}>
                {o.etiqueta}
              </option>
            ))}
          </select>
        </Campo>
        <Campo
          id="transmission"
          etiqueta="Transmisión"
          error={errores.transmission}
        >
          <select {...propsControl("transmission")}>
            {OPCIONES_TRANSMISION.map((o) => (
              <option key={o.valor} value={o.valor}>
                {o.etiqueta}
              </option>
            ))}
          </select>
        </Campo>
      </div>

      <div className="grid gap-5 sm:grid-cols-2">
        <Campo id="price" etiqueta="Precio" error={errores.price}>
          <input type="text" inputMode="decimal" {...propsControl("price")} />
        </Campo>
        <Campo id="currency" etiqueta="Moneda" error={errores.currency}>
          <select {...propsControl("currency")}>
            {OPCIONES_MONEDA.map((o) => (
              <option key={o.valor} value={o.valor}>
                {o.etiqueta}
              </option>
            ))}
          </select>
        </Campo>
      </div>

      <Campo
        id="publicationUrl"
        etiqueta="Enlace a la publicación"
        error={errores.publicationUrl}
      >
        <input
          type="url"
          inputMode="url"
          placeholder="https://..."
          {...propsControl("publicationUrl")}
        />
      </Campo>

      {errorGeneral && (
        <p role="alert" className="text-sm font-medium text-red-600 dark:text-red-400">
          {errorGeneral}
        </p>
      )}

      <button
        type="submit"
        disabled={enviando}
        className="w-full rounded-lg bg-blue-700 px-4 py-2.5 font-semibold text-white hover:bg-blue-800 disabled:opacity-60 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 sm:w-auto"
      >
        {enviando ? "Guardando…" : textoBoton}
      </button>
    </form>
  );
}

function Campo({
  id,
  etiqueta,
  error,
  children,
}: {
  id: string;
  etiqueta: string;
  error?: string;
  children: React.ReactNode;
}) {
  return (
    <div>
      <label htmlFor={id} className="text-sm font-medium">
        {etiqueta}
      </label>
      {children}
      {error && (
        <p id={`${id}-error`} className="mt-1 text-sm text-red-600 dark:text-red-400">
          {error}
        </p>
      )}
    </div>
  );
}