import type { NextConfig } from "next";

const esDesarrollo = process.env.NODE_ENV !== "production";

// Dominio de las fotos (Supabase Storage). Se puede cambiar con IMG_HOST.
const imgHost =
  process.env.IMG_HOST ?? "https://yqenlzqhnsnpdzguzrue.supabase.co";

const csp = [
  "default-src 'self'",
  `script-src 'self' 'unsafe-inline'${esDesarrollo ? " 'unsafe-eval'" : ""}`,
  "style-src 'self' 'unsafe-inline'",
  `img-src 'self' data: blob: ${imgHost}`,
  "font-src 'self'",
  `connect-src 'self'${esDesarrollo ? " ws: wss:" : ""}`,
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join("; ");

const nextConfig: NextConfig = {
  poweredByHeader: false,
  // Solo la imagen Docker lo activa (NEXT_OUTPUT=standalone); el resto compila normal.
  output: process.env.NEXT_OUTPUT === "standalone" ? "standalone" : undefined,
  experimental: {
    // Tope del cuerpo que Next copia en memoria cuando hay proxy.ts.
    // Foto de 10 MB + multipart: dejamos margen.
    proxyClientMaxBodySize: "12mb",
  },
  async rewrites() {
    const api = process.env.API_INTERNAL_URL ?? "http://127.0.0.1:8080";
    return [{ source: "/api/:path*", destination: `${api}/api/:path*` }];
  },
  async headers() {
    return [
      {
        // Todo menos /api/*, que ya trae las cabeceras del backend.
        source: "/((?!api/).*)",
        headers: [
          { key: "Content-Security-Policy", value: csp },
          { key: "X-Content-Type-Options", value: "nosniff" },
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" },
        ],
      },
    ];
  },
};

export default nextConfig;