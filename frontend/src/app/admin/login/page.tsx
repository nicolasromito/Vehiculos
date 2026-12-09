"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { AdminApiError, iniciarSesion } from "@/lib/admin-api";

export default function LoginPage() {
  const router = useRouter();
  const [usuario, setUsuario] = useState("");
  const [clave, setClave] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [enviando, setEnviando] = useState(false);

  async function alEnviar(e: React.SyntheticEvent<HTMLFormElement>) {
    e.preventDefault();
    if (enviando) return;
    setEnviando(true);
    setError(null);
    try {
      await iniciarSesion(usuario, clave);
      router.replace("/admin");
    } catch (err) {
      if (err instanceof AdminApiError && err.status === 429) {
        const espera = err.retryAfter
          ? ` Probá de nuevo en ${err.retryAfter} segundos.`
          : " Probá de nuevo en un rato.";
        setError(`Demasiados intentos.${espera}`);
      } else if (err instanceof AdminApiError) {
        setError(err.message);
      } else {
        setError("Ocurrió un error inesperado");
      }
      setClave("");
      setEnviando(false);
    }
  }

  const campo =
    "mt-1 w-full rounded-lg border border-neutral-300 bg-white px-3 py-2 text-neutral-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-600 dark:border-neutral-700 dark:bg-neutral-900 dark:text-neutral-100";

  return (
    <main className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center px-4 py-16">
      <h1 className="mb-6 text-2xl font-bold">Panel de administración</h1>

      <form onSubmit={alEnviar} className="space-y-4">
        <div>
          <label htmlFor="usuario" className="text-sm font-medium">
            Usuario
          </label>
          <input
            id="usuario"
            name="usuario"
            type="text"
            autoComplete="username"
            required
            value={usuario}
            onChange={(e) => setUsuario(e.target.value)}
            className={campo}
          />
        </div>

        <div>
          <label htmlFor="clave" className="text-sm font-medium">
            Contraseña
          </label>
          <input
            id="clave"
            name="clave"
            type="password"
            autoComplete="current-password"
            required
            value={clave}
            onChange={(e) => setClave(e.target.value)}
            className={campo}
          />
        </div>

        {error && (
          <p role="alert" className="text-sm font-medium text-red-600 dark:text-red-400">
            {error}
          </p>
        )}

        <button
          type="submit"
          disabled={enviando}
          className="w-full rounded-lg bg-blue-700 px-4 py-2.5 font-semibold text-white hover:bg-blue-800 disabled:opacity-60 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
        >
          {enviando ? "Ingresando…" : "Ingresar"}
        </button>
      </form>
    </main>
  );
}