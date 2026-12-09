"use client";

import { startTransition } from "react";
import { useRouter } from "next/navigation";

export default function Error({ reset }: { reset: () => void }) {
  const router = useRouter();

  function reintentar() {
    // refresh() vuelve a ejecutar la página en el servidor (y sus pedidos
    // al backend); reset() después quita el cartel de error.
    startTransition(() => {
      router.refresh();
      reset();
    });
  }

  return (
    <main className="mx-auto flex w-full max-w-xl flex-col items-center gap-4 px-4 py-24 text-center">
      <h1 className="text-2xl font-bold">No pudimos cargar el catálogo</h1>
      <p className="text-neutral-600 dark:text-neutral-400">
        Hubo un problema al conectar con el servidor. Probá de nuevo en unos
        instantes.
      </p>
      <button
        type="button"
        onClick={reintentar}
        className="rounded-lg bg-blue-700 px-5 py-2.5 font-semibold text-white hover:bg-blue-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
      >
        Reintentar
      </button>
    </main>
  );
}