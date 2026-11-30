import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";
import { fetchSession } from "@/lib/session-core";

// Endereço da API lido a cada requisição, para uma imagem Docker servir qualquer ambiente.
const apiUrl = () => process.env.API_URL ?? "http://localhost:8080";

const AUTH_PAGES = new Set(["/entrar", "/cadastro"]);

export async function proxy(request: NextRequest) {
  const { pathname, search } = request.nextUrl;

  // Mesma origem: o navegador só fala com este host; o proxy repassa método, corpo, cookies e
  // cabeçalhos, e devolve a resposta com todos os Set-Cookie.
  if (pathname === "/api" || pathname.startsWith("/api/")) {
    return NextResponse.rewrite(new URL(pathname + search, apiUrl()));
  }

  // Redirects HTTP de verdade: redirect() dentro de Suspense viraria redirect no cliente com resposta 200.
  const session = await fetchSession(apiUrl(), request.headers.get("cookie"));
  if (AUTH_PAGES.has(pathname) && session) {
    return NextResponse.redirect(new URL("/painel", request.url));
  }
  if (pathname.startsWith("/painel") && !session) {
    return NextResponse.redirect(new URL("/entrar", request.url));
  }
  return NextResponse.next();
}

export const config = {
  matcher: ["/api/:path*", "/entrar", "/cadastro", "/painel/:path*"],
};
