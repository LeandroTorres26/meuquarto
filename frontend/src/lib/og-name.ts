/** Tamanho da fonte do título da imagem: cabem cerca de 14 caracteres no tamanho máximo, textos longos descem de degrau. */
export function nameFontSize(name: string): number {
  const length = [...name.trim()].length;
  if (length <= 14) return 176;
  if (length <= 20) return 128;
  if (length <= 25) return 96;
  return 80;
}
