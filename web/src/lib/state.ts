export interface ProgressItem {
  positionMs: number;
  durationMs: number;
  watched: boolean;
  updatedAt: number;
}

export interface Profile {
  id: string;
  displayName: string;
  avatarKey: string;
  color: string;
}

export interface ProfileInput {
  displayName: string;
  avatarKey: string;
  color: string;
}

export interface WebState {
  profiles: Profile[];
  activeProfileId: string | null;
  progress: Record<string, Record<string, ProgressItem>>;
}

export const STORAGE_KEY = "nakama.web.v1";

const HEX_COLOR = /^#[0-9A-Fa-f]{6}$/;
const DEFAULT_COLOR = "#E11D2E";

export function emptyWebState(): WebState {
  return { profiles: [], activeProfileId: null, progress: {} };
}

function normalizeName(name: string): string {
  const trimmed = name.trim();
  if (trimmed.length < 1 || trimmed.length > 24) {
    throw new Error("Nombre de perfil inválido");
  }
  return trimmed;
}

function normalizeColor(color: string | undefined): string {
  if (!color) return DEFAULT_COLOR;
  if (!HEX_COLOR.test(color)) throw new Error("Color de perfil inválido");
  return color;
}

function normalizeAvatar(avatarKey: string | undefined): string {
  return avatarKey ? avatarKey : "initial";
}

export function activeProfile(state: WebState): Profile | null {
  return state.profiles.find((profile) => profile.id === state.activeProfileId) ?? null;
}

export function createProfile(
  state: WebState,
  input: ProfileInput,
  id: string = crypto.randomUUID(),
): WebState {
  const profile: Profile = {
    id,
    displayName: normalizeName(input.displayName),
    avatarKey: normalizeAvatar(input.avatarKey),
    color: normalizeColor(input.color),
  };
  return {
    ...state,
    profiles: [...state.profiles, profile],
    activeProfileId: profile.id,
  };
}

export function updateProfile(
  state: WebState,
  id: string,
  input: ProfileInput,
): WebState {
  if (!state.profiles.some((profile) => profile.id === id)) return state;
  const changes = {
    displayName: normalizeName(input.displayName),
    avatarKey: normalizeAvatar(input.avatarKey),
    color: normalizeColor(input.color),
  };
  return {
    ...state,
    profiles: state.profiles.map((profile) =>
      profile.id === id ? { ...profile, ...changes } : profile,
    ),
  };
}

export function deleteProfile(state: WebState, id: string): WebState {
  if (!state.profiles.some((profile) => profile.id === id)) return state;
  const profiles = state.profiles.filter((profile) => profile.id !== id);
  const progress = { ...state.progress };
  delete progress[id];
  const activeProfileId =
    state.activeProfileId === id ? (profiles[0]?.id ?? null) : state.activeProfileId;
  return { profiles, activeProfileId, progress };
}

export function selectProfile(state: WebState, id: string): WebState {
  if (!state.profiles.some((profile) => profile.id === id)) return state;
  return { ...state, activeProfileId: id };
}

export function recordProgress(
  state: WebState,
  episodeKey: string,
  positionMs: number,
  durationMs: number,
  watched: boolean,
  now: number = Date.now(),
): WebState {
  const id = state.activeProfileId;
  if (!id || !state.profiles.some((profile) => profile.id === id)) return state;
  const profileProgress = state.progress[id] ?? {};
  const previous = profileProgress[episodeKey];
  const item: ProgressItem = {
    positionMs: Math.max(0, Math.round(positionMs)),
    durationMs: Math.max(0, Math.round(durationMs)),
    watched: Boolean(watched || previous?.watched),
    updatedAt: now,
  };
  return {
    ...state,
    progress: {
      ...state.progress,
      [id]: { ...profileProgress, [episodeKey]: item },
    },
  };
}

export function clearProfileProgress(state: WebState): WebState {
  const id = state.activeProfileId;
  if (!id || !state.progress[id]) return state;
  const progress = { ...state.progress };
  delete progress[id];
  return { ...state, progress };
}
