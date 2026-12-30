-- ============================================================
-- Nakama API · esquema base
-- PostgreSQL
-- ============================================================

CREATE TABLE IF NOT EXISTS sagas (
  id          SERIAL PRIMARY KEY,
  slug        TEXT NOT NULL UNIQUE,
  title       TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  cover_key   TEXT,
  order_index INTEGER NOT NULL DEFAULT 0,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS arcs (
  id             SERIAL PRIMARY KEY,
  saga_id        INTEGER NOT NULL REFERENCES sagas(id) ON DELETE CASCADE,
  slug           TEXT NOT NULL UNIQUE,
  title          TEXT NOT NULL,
  site_title     TEXT,
  original_title TEXT,
  description    TEXT NOT NULL DEFAULT '',
  cover_key      TEXT,
  status         TEXT NOT NULL DEFAULT 'available',
  manga_chapters TEXT,
  anime_episodes TEXT,
  resolution     TEXT,
  order_index    INTEGER NOT NULL DEFAULT 0,
  episode_count  INTEGER NOT NULL DEFAULT 0,
  source_count   INTEGER NOT NULL DEFAULT 0,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS episodes (
  id               SERIAL PRIMARY KEY,
  arc_id           INTEGER NOT NULL REFERENCES arcs(id) ON DELETE CASCADE,
  episode_key      TEXT NOT NULL UNIQUE,
  number           INTEGER NOT NULL,
  title            TEXT NOT NULL,
  description      TEXT NOT NULL DEFAULT '',
  duration_seconds INTEGER NOT NULL DEFAULT 0,
  order_index      INTEGER NOT NULL DEFAULT 0,
  available        BOOLEAN NOT NULL DEFAULT FALSE,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(arc_id, number)
);

CREATE TABLE IF NOT EXISTS sources (
  id            SERIAL PRIMARY KEY,
  episode_id    INTEGER NOT NULL REFERENCES episodes(id) ON DELETE CASCADE,
  provider      TEXT NOT NULL DEFAULT 'pixeldrain',
  file_id       TEXT,
  url           TEXT NOT NULL,
  quality       TEXT NOT NULL,
  audio_lang    TEXT NOT NULL DEFAULT 'ja',
  subtitle_lang TEXT,
  version       TEXT NOT NULL DEFAULT 'sub',
  version_label TEXT NOT NULL DEFAULT 'Sub ES',
  priority      INTEGER NOT NULL DEFAULT 0,
  is_active     BOOLEAN NOT NULL DEFAULT TRUE,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(episode_id, version, quality)
);

CREATE TABLE IF NOT EXISTS profiles (
  id           SERIAL PRIMARY KEY,
  slug         TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL,
  avatar_key   TEXT NOT NULL DEFAULT 'initial',
  color        TEXT NOT NULL DEFAULT '#E11D2E',
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS progress (
  profile_id  INTEGER NOT NULL REFERENCES profiles(id) ON DELETE CASCADE,
  episode_key TEXT NOT NULL,
  position_ms BIGINT NOT NULL DEFAULT 0,
  duration_ms BIGINT NOT NULL DEFAULT 0,
  watched     BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (profile_id, episode_key)
);

CREATE TABLE IF NOT EXISTS settings (
  key        TEXT PRIMARY KEY,
  value      JSONB NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS devices (
  id           SERIAL PRIMARY KEY,
  token_hash   TEXT NOT NULL UNIQUE,
  label        TEXT NOT NULL DEFAULT 'Android',
  created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_arcs_saga_order ON arcs(saga_id, order_index);
CREATE INDEX IF NOT EXISTS idx_episodes_arc_order ON episodes(arc_id, order_index);
CREATE INDEX IF NOT EXISTS idx_sources_episode_priority ON sources(episode_id, priority);
CREATE INDEX IF NOT EXISTS idx_progress_profile_updated ON progress(profile_id, updated_at DESC);
