import Link from "next/link";

export default function NotFound() {
  return (
    <main className="mx-auto flex w-full max-w-xl flex-col items-center gap-4 px-4 py-24 text-center">
      <h1 className="text-2xl font-bold">Página no encontrada</h1>
      <p className="text-neutral-600 dark:text-neutral-400">
        La dirección que buscás no existe.
      </p>
      <Link
        href="/"
        className="rounded-lg bg-blue-700 px-5 py-2.5 font-semibold text-white hover:bg-blue-800 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"
      >
        Ir al catálogo
      </Link>
    </main>
  );
}