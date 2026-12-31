export const SAGA_COVER_FILES: Record<string, string> = {
  "east-blue": "east_blue",
  arabasta: "arabasta",
  skypiea: "skypiea",
  "water-seven": "water_seven",
  "thriller-bark": "thriller_bark",
  "summit-war": "summit_war",
  "fishman-island": "fishman_island",
  dressrosa: "dressrosa",
  "four-emperors": "four_emperors",
  "final-saga": "final_saga",
  especiales: "especiales",
};

export function sagaCoverUrl(slug: string, large: boolean): string | null {
  const file = SAGA_COVER_FILES[slug];
  if (!file) return null;
  return `/covers/public_saga_${file}${large ? "_large" : ""}.webp`;
}

export const AVATAR_KEYS: string[] = [
  "initial",
  "luffy",
  "zoro",
  "nami",
  "usopp",
  "sanji",
  "chopper",
  "robin",
  "franky",
  "brook",
  "jimbe",
  "ace",
  "law",
  "shanks",
  "yamato",
  "buggy",
  "doflamingo",
  "corazon",
  "roger",
  "merry",
  "sunny",
];

export function avatarLabel(key: string): string {
  if (key === "initial") return "Inicial";
  if (key === "jimbe") return "Jimbe";
  if (key === "doflamingo") return "Doflamingo";
  if (key === "usopp") return "Usopp";
  if (key === "corazon") return "Corazón";
  if (!key) return "";
  return key.charAt(0).toUpperCase() + key.slice(1);
}

export function avatarUrl(key: string): string | null {
  if (!AVATAR_KEYS.includes(key) || key === "initial") return null;
  return `/avatars/avatar_${key}.webp`;
}

export const PROFILE_COLORS = [
  "#E11D2E",
  "#F6C453",
  "#6EE7F9",
  "#8B5CF6",
  "#10B981",
  "#F97316",
];

export const DEFAULT_PROFILE_COLOR = "#E11D2E";
