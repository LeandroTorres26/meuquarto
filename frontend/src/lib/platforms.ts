export const PLATFORM_IDS = [
  "LETTERBOXD",
  "ANILIST",
  "MYANIMELIST",
  "LASTFM",
  "STEAM",
  "GOODREADS",
  "BACKLOGGD",
  "TRAKT",
  "STORYGRAPH",
] as const;

export type PlatformId = (typeof PLATFORM_IDS)[number];

export const PLATFORM_NAMES: Record<PlatformId, string> = {
  LETTERBOXD: "Letterboxd",
  ANILIST: "AniList",
  MYANIMELIST: "MyAnimeList",
  LASTFM: "Last.fm",
  STEAM: "Steam",
  GOODREADS: "Goodreads",
  BACKLOGGD: "Backloggd",
  TRAKT: "Trakt",
  STORYGRAPH: "StoryGraph",
};

export type PublicPlatformLink = { platform: string; url: string };

export const isPlatformId = (value: string): value is PlatformId =>
  (PLATFORM_IDS as readonly string[]).includes(value);

export const markClass = (platform: PlatformId): string => `mq-mark--${platform.toLowerCase()}`;

// só links https absolutos são renderizados: o servidor monta, esta é a segunda trava
export const isHttpsUrl = (value: string): boolean => {
  try {
    return new URL(value).protocol === "https:";
  } catch {
    return false;
  }
};

export type ShownPlatformLink = { platform: PlatformId; name: string; url: string };

export function shownPlatformLinks(
  links: readonly PublicPlatformLink[] | null | undefined,
): ShownPlatformLink[] {
  const shown: ShownPlatformLink[] = [];
  for (const link of links ?? []) {
    if (isPlatformId(link.platform) && isHttpsUrl(link.url)) {
      shown.push({ platform: link.platform, name: PLATFORM_NAMES[link.platform], url: link.url });
    }
  }
  return shown;
}
