/**
 * Script que roda durante o parse do HTML, antes da primeira pintura. O React não executa scripts
 * renderizados no navegador, então ele vira texto puro; suppressHydrationWarning aceita a diferença.
 */
export function InlineScript({ html }: { html: string }) {
  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      dangerouslySetInnerHTML={{ __html: html }}
    />
  );
}
