// Cliente de la API para código que corre en el NAVEGADOR (panel admin).
// Usa rutas relativas /api/*, que Next reenvía al backend.

export type Sesion = { username: string; role: string };

export class AdminApiError extends Error {
  status: number;
  fields?: Record<string, string>;
  retryAfter?: number;

  constructor(
    status: number,
    message: string,
    fields?: Record<string, string>,
    retryAfter?: number,
  ) {
    super(message);
    this.name = "AdminApiError";
    this.status = status;
    this.fields = fields;
    this.retryAfter = retryAfter;
  }
}

async function leerError(res: Response): Promise<AdminApiError> {
  let mensaje = "Ocurrió un error inesperado";
  let fields: Record<string, string> | undefined;
  try {
    const data = await res.json();
    if (typeof data?.error === "string") mensaje = data.error;
    if (data?.fields && typeof data.fields === "object") fields = data.fields;
  } catch {
    // La respuesta no era JSON: nos quedamos con el mensaje genérico.
  }
  const espera = Number.parseInt(res.headers.get("Retry-After") ?? "", 10);
  return new AdminApiError(
    res.status,
    mensaje,
    fields,
    Number.isFinite(espera) ? espera : undefined,
  );
}

async function solicitar(ruta: string, init?: RequestInit): Promise<Response> {
  try {
    return await fetch(ruta, { ...init, cache: "no-store" });
  } catch {
    throw new AdminApiError(0, "No se pudo conectar con el servidor");
  }
}

type Csrf = { headerName: string; token: string };

async function pedirCsrf(): Promise<Csrf> {
  const res = await solicitar("/api/auth/csrf");
  if (!res.ok) throw await leerError(res);
  return (await res.json()) as Csrf;
}

// POST/PUT/PATCH/DELETE con cuerpo JSON opcional. Devuelve el JSON de la
// respuesta, o null si no trae cuerpo (204, logout, etc.).
export async function escribirJson<T = unknown>(
  ruta: string,
  metodo: "POST" | "PUT" | "PATCH" | "DELETE",
  cuerpo?: unknown,
): Promise<T | null> {
  const csrf = await pedirCsrf();
  const headers: Record<string, string> = { [csrf.headerName]: csrf.token };
  if (cuerpo !== undefined) headers["Content-Type"] = "application/json";

  const res = await solicitar(ruta, {
    method: metodo,
    headers,
    body: cuerpo !== undefined ? JSON.stringify(cuerpo) : undefined,
  });
  if (!res.ok) throw await leerError(res);

  const texto = await res.text();
  return texto ? (JSON.parse(texto) as T) : null;
}

export async function iniciarSesion(
  username: string,
  password: string,
): Promise<Sesion> {
  const sesion = await escribirJson<Sesion>("/api/auth/login", "POST", {
    username,
    password,
  });
  if (!sesion) throw new AdminApiError(500, "Respuesta inesperada del servidor");
  return sesion;
}

export async function obtenerSesion(): Promise<Sesion> {
  const res = await solicitar("/api/auth/me");
  if (!res.ok) throw await leerError(res);
  return (await res.json()) as Sesion;
}

export async function cerrarSesion(): Promise<void> {
  await escribirJson("/api/auth/logout", "POST");
}

export async function obtenerJson<T>(ruta: string): Promise<T> {
  const res = await solicitar(ruta);
  if (!res.ok) throw await leerError(res);
  return (await res.json()) as T;
}

// Sube UN archivo como multipart (parte "file"). No fijamos Content-Type:
// el navegador agrega el boundary correcto.
export async function subirArchivo<T>(
  ruta: string,
  archivo: File,
): Promise<T> {
  const csrf = await pedirCsrf();
  const datos = new FormData();
  datos.append("file", archivo);

  const res = await solicitar(ruta, {
    method: "POST",
    headers: { [csrf.headerName]: csrf.token },
    body: datos,
  });
  if (!res.ok) throw await leerError(res);
  return (await res.json()) as T;
}