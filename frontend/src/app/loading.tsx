export default function Loading() {
  return (
    <main
      className="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6"
      aria-busy="true"
    >
      <span className="sr-only" role="status">
        Cargando vehículos…
      </span>
      <div className="mb-6 h-9 w-64 animate-pulse rounded bg-neutral-200 dark:bg-neutral-800" />
      <ul className="grid grid-cols-1 gap-6 sm:grid-cols-2 lg:grid-cols-3">
        {Array.from({ length: 6 }, (_, i) => (
          <li
            key={i}
            className="overflow-hidden rounded-xl border border-neutral-200 dark:border-neutral-800"
          >
            <div className="aspect-[4/3] animate-pulse bg-neutral-200 dark:bg-neutral-800" />
            <div className="space-y-3 p-4">
              <div className="h-5 w-3/4 animate-pulse rounded bg-neutral-200 dark:bg-neutral-800" />
              <div className="h-6 w-1/2 animate-pulse rounded bg-neutral-200 dark:bg-neutral-800" />
              <div className="h-4 w-2/3 animate-pulse rounded bg-neutral-200 dark:bg-neutral-800" />
              <div className="h-10 animate-pulse rounded-lg bg-neutral-200 dark:bg-neutral-800" />
            </div>
          </li>
        ))}
      </ul>
    </main>
  );
}