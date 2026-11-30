import type { Metadata } from "next";
import localFont from "next/font/local";
import "@/styles/meuquarto.tokens.css";
import "@/styles/components.css";
import "@/styles/site.css";
import "./globals.css";
import { InlineScript } from "@/components/InlineScript";
import { siteUrl } from "@/lib/public-profile";
import { DEFAULT_THEME, THEME_BOOT_SCRIPT } from "@/lib/theme";

// Fontes self-hosted pelo next/font (CSP font-src 'self'); o build nunca busca no Google Fonts.
const display = localFont({
  src: "../fonts/BigShouldersDisplay-latin-variable.woff2",
  weight: "700 900",
  variable: "--font-display-loaded",
  display: "swap",
});
const sans = localFont({
  src: "../fonts/Figtree-latin-variable.woff2",
  weight: "400 700",
  variable: "--font-sans-loaded",
  display: "swap",
});
const hand = localFont({
  src: "../fonts/Caveat-latin-variable.woff2",
  weight: "500 700",
  variable: "--font-hand-loaded",
  display: "swap",
});

export const metadata: Metadata = {
  // URLs absolutas para as imagens de compartilhamento.
  metadataBase: new URL(siteUrl()),
  twitter: { card: "summary_large_image" },
  title: "meuquarto",
  description: "Seus filmes, séries, animes, mangás, livros, games e música num endereço só.",
};

// O script do head troca o tema do usuário (cookie) antes da primeira pintura; por isso
// <html data-theme> difere do servidor de propósito.
export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="pt-BR"
      data-theme={DEFAULT_THEME}
      className={`${display.variable} ${sans.variable} ${hand.variable}`}
      suppressHydrationWarning
    >
      <head>
        <InlineScript html={THEME_BOOT_SCRIPT} />
      </head>
      <body>{children}</body>
    </html>
  );
}
