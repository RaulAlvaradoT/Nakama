import { z } from "zod";
import { STORAGE_KEY, emptyWebState, type WebState } from "./state";

const profileSchema = z.object({
  id: z.string().min(1),
  displayName: z.string().min(1).max(24),
  avatarKey: z.string().min(1),
  color: z.string().regex(/^#[0-9A-Fa-f]{6}$/),
});

const progressItemSchema = z.object({
  positionMs: z.number(),
  durationMs: z.number(),
  watched: z.boolean(),
  updatedAt: z.number(),
});

export const webStateSchema = z.object({
  profiles: z.array(profileSchema),
  activeProfileId: z.string().nullable(),
  progress: z.record(z.string(), z.record(z.string(), progressItemSchema)),
});

export function loadWebState(storage: Storage | null): WebState {
  if (!storage) return emptyWebState();
  try {
    const raw = storage.getItem(STORAGE_KEY);
    if (!raw) return emptyWebState();
    const parsed: unknown = JSON.parse(raw);
    const result = webStateSchema.safeParse(parsed);
    if (!result.success) return emptyWebState();
    return result.data;
  } catch {
    return emptyWebState();
  }
}

export function saveWebState(storage: Storage | null, state: WebState): boolean {
  if (!storage) return false;
  try {
    storage.setItem(STORAGE_KEY, JSON.stringify(state));
    return true;
  } catch {
    return false;
  }
}

export function getBrowserStorage(): Storage | null {
  try {
    if (typeof window === "undefined") return null;
    return window.localStorage;
  } catch {
    return null;
  }
}
