// Servidor que imita la parte PUBLICA de la API del backend con datos fijos.
// Solo sirve para las pruebas de Playwright: no es el backend real.
import http from "node:http";

const PUERTO = Number.parseInt(process.env.PUERTO_API_FALSA ?? "4010", 10);
const ORIGEN = `http://127.0.0.1:${PUERTO}`;
const MODOS = ["normal", "vacio", "error", "lento", "detalle-falla"];

// Los tests lo cambian con POST /__control.
const modo = { tipo: "normal", demoraMs: 0 };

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

function responder(res, estado, cuerpo, tipo = "application/json; charset=utf-8") {
  const texto = typeof cuerpo === "string" ? cuerpo : JSON.stringify(cuerpo);
  res.writeHead(estado, { "Content-Type": tipo, "Cache-Control": "no-store" });
  res.end(texto);
}

async function leerJson(req) {
  const partes = [];
  for await (const parte of req) partes.push(parte);
  const texto = Buffer.concat(partes).toString("utf8");
  return texto ? JSON.parse(texto) : {};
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

    const imagen = url.pathname.match(/^\/img\/([\w-]+)\/(?:large|medium|thumb)\.svg$/);
    if (imagen) return responder(res, 200, imagenSvg(imagen[1]), "image/svg+xml");

    if (url.pathname === "/api/public/vehicles") return await listar(url, res);

    const ficha = url.pathname.match(/^\/api\/public\/vehicles\/(\d+)$/);
    if (ficha) return detalle(Number(ficha[1]), res);

    return responder(res, 404, { error: "No encontrado" });
  } catch (error) {
    console.error(error);
    return responder(res, 500, { error: "Error del servidor falso" });
  }
});

servidor.listen(PUERTO, "127.0.0.1", () => {
  console.log(`API falsa escuchando en ${ORIGEN}`);
});