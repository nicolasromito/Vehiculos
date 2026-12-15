// Servidor que imita la API del backend (parte publica y parte admin) con datos fijos.
// Solo sirve para las pruebas de Playwright: no es el backend real.
import http from "node:http";
import { randomUUID } from "node:crypto";

const PUERTO = Number.parseInt(process.env.PUERTO_API_FALSA ?? "4010", 10);
const ORIGEN = `http://127.0.0.1:${PUERTO}`;
const MODOS = ["normal", "vacio", "error", "lento", "detalle-falla", "login-limitado"];

// Credenciales de prueba (las mismas estan en e2e/ayudas.ts).
const USUARIO = "admin";
const CLAVE = "clave-de-prueba";
const SESION = { username: USUARIO, role: "ADMIN" };
const CABECERA_CSRF = "X-XSRF-TOKEN";

// Los tests lo cambian con POST /__control.
const modo = { tipo: "normal", demoraMs: 0 };

// Estado de la parte admin (se restaura con POST /__reiniciar).
const sesiones = new Set();
const tokensCsrf = new Set();
let siguienteIdFoto = 1;
let adminVehiculos = [];

function fotos(clave, cantidad) {
  return Array.from({ length: cantidad }, (_, i) => {
    const id = `${clave}-${i + 1}`;
    return {
      width: 1600,
      height: 1200,
      urls: {
        large: `${ORIGEN}/img/${id}/large.svg`,
        medium: `${ORIGEN}/img/${id}/medium.svg`,
        thumb: `${ORIGEN}/img/${id}/thumb.svg`,
      },
    };
  });
}

function vehiculo(id, name, year, mileage, fuelType, transmission, price, currency, cantidadFotos) {
  return {
    id,
    name,
    year,
    mileage,
    fuelType,
    transmission,
    price,
    currency,
    publicationUrl: `https://ejemplo.com/publicacion/${id}`,
    images: fotos(id, cantidadFotos),
  };
}

// 14 vehiculos, los mas nuevos primero: con 12 por pagina hay 2 paginas.
const VEHICULOS = [
  vehiculo(14, "Fiat Cronos 1.3 Drive", 2022, 45000, "NAFTA", "MANUAL", 18500000, "ARS", 6),
  vehiculo(13, "Toyota Hilux 4x4 DX", 2020, 98000, "DIESEL", "MANUAL", 38500, "USD", 1),
  vehiculo(12, "Renault Kangoo Express", 2018, 120000, "DIESEL", "MANUAL", 9500000, "ARS", 0),
];
for (let id = 11; id >= 1; id--) {
  VEHICULOS.push(
    vehiculo(
      id,
      `Vehiculo de prueba ${id}`,
      2015 + (id % 8),
      id * 10000,
      id % 2 ? "NAFTA" : "GNC",
      id % 2 ? "MANUAL" : "AUTOMATICA",
      5000000 + id * 100000,
      "ARS",
      2,
    ),
  );
}

// Version admin de los mismos vehiculos: con id de foto, orden, principal y
// disponibilidad. La Kangoo (id 12) arranca oculta.
function crearAdmin() {
  siguienteIdFoto = 1;
  return VEHICULOS.map(({ images, ...resto }) => ({
    ...resto,
    available: resto.id !== 12,
    createdAt: new Date(Date.UTC(2026, 0, 1) + resto.id * 86_400_000).toISOString(),
    updatedAt: new Date(Date.UTC(2026, 0, 1) + resto.id * 86_400_000).toISOString(),
    images: images.map((foto, i) => ({
      id: siguienteIdFoto++,
      displayOrder: i,
      primary: i === 0,
      ...foto,
    })),
  }));
}
adminVehiculos = crearAdmin();

function resumen({ images, ...resto }) {
  return { ...resto, cover: images[0] ?? null };
}

function esperar(ms) {
  return new Promise((resolver) => setTimeout(resolver, ms));
}

function entero(valor, defecto) {
  const numero = Number.parseInt(valor ?? "", 10);
  return Number.isFinite(numero) ? numero : defecto;
}

function responder(res, estado, cuerpo, tipo = "application/json; charset=utf-8", extra = {}) {
  const texto = typeof cuerpo === "string" ? cuerpo : JSON.stringify(cuerpo);
  res.writeHead(estado, { "Content-Type": tipo, "Cache-Control": "no-store", ...extra });
  res.end(texto);
}

function sinContenido(res, extra = {}) {
  res.writeHead(204, { "Cache-Control": "no-store", ...extra });
  res.end();
}

async function leerJson(req) {
  const partes = [];
  for await (const parte of req) partes.push(parte);
  const texto = Buffer.concat(partes).toString("utf8");
  return texto ? JSON.parse(texto) : {};
}

function cookiesDe(req) {
  const cookies = {};
  for (const par of (req.headers.cookie ?? "").split(";")) {
    const i = par.indexOf("=");
    if (i > 0) cookies[par.slice(0, i).trim()] = par.slice(i + 1).trim();
  }
  return cookies;
}

function haySesion(req) {
  return sesiones.has(cookiesDe(req).JSESSIONID);
}

function csrfValido(req) {
  return tokensCsrf.has(req.headers[CABECERA_CSRF.toLowerCase()]);
}

function imagenSvg(clave) {
  let tono = 0;
  for (const letra of clave) tono = (tono * 31 + letra.charCodeAt(0)) % 360;
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="1200" viewBox="0 0 1600 1200">` +
    `<rect width="1600" height="1200" fill="hsl(${tono}, 45%, 35%)"/>` +
    `<text x="800" y="620" font-size="140" text-anchor="middle" fill="white" font-family="sans-serif">foto ${clave}</text>` +
    `</svg>`
  );
}

async function listar(url, res) {
  if (modo.tipo === "error") return responder(res, 500, { error: "Fallo simulado" });
  if (modo.tipo === "lento") await esperar(modo.demoraMs);

  const size = Math.max(1, entero(url.searchParams.get("size"), 12));
  const page = Math.max(0, entero(url.searchParams.get("page"), 0));

  if (modo.tipo === "vacio") {
    return responder(res, 200, { content: [], page, size, totalElements: 0, totalPages: 0 });
  }

  const total = VEHICULOS.length;
  return responder(res, 200, {
    content: VEHICULOS.slice(page * size, page * size + size).map(resumen),
    page,
    size,
    totalElements: total,
    totalPages: Math.ceil(total / size),
  });
}

function detalle(id, res) {
  if (modo.tipo === "detalle-falla") return responder(res, 500, { error: "Fallo simulado" });
  const encontrado = VEHICULOS.find((v) => v.id === id);
  if (!encontrado) return responder(res, 404, { error: "No encontrado" });
  return responder(res, 200, encontrado);
}

// ---------- Autenticacion: /api/auth/* ----------

async function autenticacion(req, res, url) {
  const ruta = url.pathname;

  if (ruta === "/api/auth/csrf" && req.method === "GET") {
    const token = randomUUID();
    tokensCsrf.add(token);
    return responder(res, 200, { headerName: CABECERA_CSRF, token });
  }

  if (ruta === "/api/auth/me" && req.method === "GET") {
    if (!haySesion(req)) return responder(res, 401, { error: "No autenticado" });
    return responder(res, 200, SESION);
  }

  if (ruta === "/api/auth/login" && req.method === "POST") {
    if (!csrfValido(req)) return responder(res, 403, { error: "Acceso denegado" });
    if (modo.tipo === "login-limitado") {
      return responder(res, 429, { error: "Demasiados intentos" }, undefined, {
        "Retry-After": "30",
      });
    }
    const datos = await leerJson(req);
    if (datos.username !== USUARIO || datos.password !== CLAVE) {
      return responder(res, 401, { error: "Usuario o clave incorrectos" });
    }
    const id = randomUUID();
    sesiones.add(id);
    return responder(res, 200, SESION, undefined, {
      "Set-Cookie": `JSESSIONID=${id}; Path=/; HttpOnly; SameSite=Lax`,
    });
  }

  if (ruta === "/api/auth/logout" && req.method === "POST") {
    if (!csrfValido(req)) return responder(res, 403, { error: "Acceso denegado" });
    sesiones.delete(cookiesDe(req).JSESSIONID);
    return sinContenido(res, { "Set-Cookie": "JSESSIONID=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax" });
  }

  return responder(res, 404, { error: "No encontrado" });
}

// ---------- Administracion: /api/admin/* ----------

async function administracion(req, res, url) {
  const escritura = req.method !== "GET" && req.method !== "HEAD";

  // Como Spring: primero CSRF (403), despues la sesion (401).
  if (escritura && !csrfValido(req)) return responder(res, 403, { error: "Acceso denegado" });
  if (!haySesion(req)) return responder(res, 401, { error: "No autenticado" });

  if (url.pathname === "/api/admin/vehicles" && req.method === "GET") {
    if (modo.tipo === "error") return responder(res, 500, { error: "Fallo simulado" });

    const size = Math.max(1, entero(url.searchParams.get("size"), 12));
    const page = Math.max(0, entero(url.searchParams.get("page"), 0));
    const lista = modo.tipo === "vacio" ? [] : adminVehiculos;

    return responder(res, 200, {
      content: lista.slice(page * size, page * size + size),
      page,
      size,
      totalElements: lista.length,
      totalPages: Math.ceil(lista.length / size),
    });
  }

  const disponibilidad = url.pathname.match(/^\/api\/admin\/vehicles\/(\d+)\/availability$/);
  if (disponibilidad && req.method === "PATCH") {
    const encontrado = adminVehiculos.find((v) => v.id === Number(disponibilidad[1]));
    if (!encontrado) return responder(res, 404, { error: "No encontrado" });
    const datos = await leerJson(req);
    if (typeof datos.available !== "boolean") {
      return responder(res, 400, {
        error: "Datos invalidos",
        fields: { available: "Debe ser verdadero o falso" },
      });
    }
    encontrado.available = datos.available;
    encontrado.updatedAt = new Date().toISOString();
    return responder(res, 200, encontrado);
  }

  const ficha = url.pathname.match(/^\/api\/admin\/vehicles\/(\d+)$/);
  if (ficha && req.method === "DELETE") {
    const posicion = adminVehiculos.findIndex((v) => v.id === Number(ficha[1]));
    if (posicion === -1) return responder(res, 404, { error: "No encontrado" });
    adminVehiculos.splice(posicion, 1);
    return sinContenido(res);
  }

  return responder(res, 404, { error: "No encontrado" });
}

const servidor = http.createServer(async (req, res) => {
  try {
    const url = new URL(req.url ?? "/", ORIGEN);

    if (url.pathname === "/__salud") return responder(res, 200, "ok", "text/plain");

    if (url.pathname === "/__control" && req.method === "POST") {
      const datos = await leerJson(req);
      if (!MODOS.includes(datos.tipo)) return responder(res, 400, { error: "Modo invalido" });
      modo.tipo = datos.tipo;
      modo.demoraMs = entero(String(datos.demoraMs ?? 0), 0);
      return responder(res, 200, modo);
    }

    // Deja todo como al arrancar: datos admin originales, sin sesiones, modo normal.
    if (url.pathname === "/__reiniciar" && req.method === "POST") {
      adminVehiculos = crearAdmin();
      sesiones.clear();
      tokensCsrf.clear();
      modo.tipo = "normal";
      modo.demoraMs = 0;
      return responder(res, 200, { ok: true });
    }

    const imagen = url.pathname.match(/^\/img\/([\w-]+)\/(?:large|medium|thumb)\.svg$/);
    if (imagen) return responder(res, 200, imagenSvg(imagen[1]), "image/svg+xml");

    if (url.pathname === "/api/public/vehicles") return await listar(url, res);

    const publica = url.pathname.match(/^\/api\/public\/vehicles\/(\d+)$/);
    if (publica) return detalle(Number(publica[1]), res);

    if (url.pathname.startsWith("/api/auth/")) return await autenticacion(req, res, url);
    if (url.pathname.startsWith("/api/admin/")) return await administracion(req, res, url);

    return responder(res, 404, { error: "No encontrado" });
  } catch (error) {
    console.error(error);
    return responder(res, 500, { error: "Error del servidor falso" });
  }
});

servidor.listen(PUERTO, "127.0.0.1", () => {
  console.log(`API falsa escuchando en ${ORIGEN}`);
});