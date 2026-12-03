export const dynamic = "force-dynamic";

type Estado = "UP" | "DOWN" | "SIN_CONEXION";

async function obtenerEstadoBackend(): Promise<Estado> {
  const base = process.env.API_INTERNAL_URL ?? "http://127.0.0.1:8080";
  try {
    const res = await fetch(`${base}/api/actuator/health`, { cache: "no-store" });
    const data = await res.json();
    return data.status === "UP" ? "UP" : "DOWN";
  } catch {
    return "SIN_CONEXION";
  }
}

export default async function Home() {
  const estado = await obtenerEstadoBackend();
  const color = estado === "UP" ? "text-green-600" : "text-red-600";

  return (
    <main className="mx-auto flex min-h-screen max-w-3xl flex-col items-center justify-center gap-4 p-8">
      <h1 className="text-3xl font-bold">Plataforma de vehículos</h1>
      <p className="text-gray-600">Módulo 1: base del proyecto</p>
      <p>
        Estado del backend:{" "}
        <span className={`font-semibold ${color}`}>{estado}</span>
      </p>
    </main>
  );
}