import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";

// Solo comodidad de uso: si no hay cookie de sesión, ni intentamos mostrar
// el panel. La seguridad real la impone el backend en cada /api/admin/**.
export function proxy(request: NextRequest) {
  if (request.nextUrl.pathname === "/admin/login") {
    return NextResponse.next();
  }

  if (!request.cookies.has("JSESSIONID")) {
    const destino = request.nextUrl.clone();
    destino.pathname = "/admin/login";
    destino.search = "";
    return NextResponse.redirect(destino);
  }

  return NextResponse.next();
}

// Solo /admin. No incluir /api: así los cuerpos de las fotos no se buferean.
export const config = {
  matcher: ["/admin/:path*"],
};