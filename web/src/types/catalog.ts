import { z } from "zod";

export const sourceSchema = z.object({
  id: z.number().default(0),
  provider: z.string().default("pixeldrain"),
  fileId: z.string().nullable().optional(),
  quality: z.string().default(""),
  version: z.string().default("sub"),
  versionLabel: z.string().default("Sub ES"),
  audioLang: z.string().nullable().optional(),
  subtitleLang: z.string().nullable().optional(),
  url: z.string().url(),
  priority: z.number().default(0),
});

export const episodeSchema = z.object({
  episodeKey: z.string().min(1),
  number: z.number(),
  title: z.string(),
  description: z.string().default(""),
  durationSeconds: z.number().default(0),
  animeEpisodes: z.string().default(""),
  available: z.boolean().default(false),
  sources: z.array(sourceSchema).default([]),
});

export const arcSchema = z.object({
  slug: z.string().min(1),
  title: z.string(),
  description: z.string().default(""),
  status: z.string().default("available"),
  order: z.number().default(0),
  episodeCount: z.number().default(0),
  sourceCount: z.number().default(0),
  episodes: z.array(episodeSchema).default([]),
});

export const sagaSchema = z.object({
  slug: z.string().min(1),
  title: z.string(),
  description: z.string().default(""),
  order: z.number().default(0),
  arcCount: z.number().default(0),
  episodeCount: z.number().default(0),
  arcs: z.array(arcSchema).default([]),
});

export const catalogSchema = z.object({
  version: z.string(),
  generatedAt: z.string().nullable().optional(),
  sagas: z.array(sagaSchema),
});

export type Source = z.infer<typeof sourceSchema>;
export type Episode = z.infer<typeof episodeSchema>;
export type Arc = z.infer<typeof arcSchema>;
export type Saga = z.infer<typeof sagaSchema>;
export type Catalog = z.infer<typeof catalogSchema>;
export type EpisodeRef = { saga: Saga; arc: Arc; episode: Episode };
export type ArcRef = { saga: Saga; arc: Arc };
