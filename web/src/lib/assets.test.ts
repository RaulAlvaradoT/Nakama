import { describe, expect, it } from "vitest";
import {
  AVATAR_KEYS,
  DEFAULT_PROFILE_COLOR,
  PROFILE_COLORS,
  SAGA_COVER_FILES,
  avatarLabel,
  avatarUrl,
  sagaCoverUrl,
} from "./assets";

describe("portadas públicas de sagas", () => {
  it("mapea los 11 slugs a su archivo público", () => {
    expect(Object.keys(SAGA_COVER_FILES)).toHaveLength(11);
    expect(SAGA_COVER_FILES).toEqual({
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
    });
  });

  it("genera las URLs normal y large y devuelve null para slug desconocido", () => {
    expect(sagaCoverUrl("east-blue", false)).toBe("/covers/public_saga_east_blue.webp");
    expect(sagaCoverUrl("east-blue", true)).toBe("/covers/public_saga_east_blue_large.webp");
    expect(sagaCoverUrl("four-emperors", false)).toBe("/covers/public_saga_four_emperors.webp");
    expect(sagaCoverUrl("no-existe", false)).toBeNull();
  });
});

describe("avatares y colores de perfil", () => {
  it("incluye inicial y los 20 avatares", () => {
    expect(AVATAR_KEYS).toHaveLength(21);
    expect(AVATAR_KEYS[0]).toBe("initial");
    expect(AVATAR_KEYS).toContain("luffy");
    expect(AVATAR_KEYS).toContain("sunny");
  });

  it("resuelve avatares e inicial", () => {
    expect(avatarUrl("initial")).toBeNull();
    expect(avatarUrl("luffy")).toBe("/avatars/avatar_luffy.webp");
    expect(avatarUrl("corazon")).toBe("/avatars/avatar_corazon.webp");
    expect(avatarUrl("desconocido")).toBeNull();
    expect(avatarLabel("corazon")).toBe("Corazón");
    expect(avatarLabel("jimbe")).toBe("Jimbe");
    expect(avatarLabel("luffy")).toBe("Luffy");
    expect(avatarLabel("initial")).toBe("Inicial");
  });

  it("expone la paleta de colores y el color por defecto", () => {
    expect(PROFILE_COLORS).toEqual(["#E11D2E", "#F6C453", "#6EE7F9", "#8B5CF6", "#10B981", "#F97316"]);
    expect(DEFAULT_PROFILE_COLOR).toBe("#E11D2E");
  });
});
