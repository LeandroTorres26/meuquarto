import { SHARE_IMAGE_SIZE, TAGLINE, shareImage } from "@/lib/og-image";

export const alt = "meuquarto: seu gosto num quarto só";
export const size = SHARE_IMAGE_SIZE;
export const contentType = "image/png";

export default function Image() {
  return shareImage(TAGLINE);
}
