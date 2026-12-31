import { useCallback, useEffect, useMemo, useRef, useState, type SyntheticEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { useApp } from "../app/useApp";
import SourcePicker from "../components/SourcePicker";
import BackButton from "../components/BackButton";
import { sagaCoverUrl } from "../lib/assets";
import {
  bestSource,
  findEpisode,
  isPlayable,
  nextAvailableEpisode,
  sortedSources,
  sourceLabel,
  streamUrl,
} from "../lib/catalog";
import type { Arc, Catalog, Episode, Saga } from "../types/catalog";
import NotFoundScreen from "./NotFoundScreen";

interface PlayerRouteProps {
  catalog: Catalog;
  saga: Saga;
  arc: Arc;
  episode: Episode;
}

export default function PlayerScreen() {
  const { episodeKey } = useParams();
  const { catalog, activeProfile } = useApp();
  if (!catalog || !activeProfile) return null;

  const found = episodeKey ? findEpisode(catalog, episodeKey) : null;
  if (!found) return <NotFoundScreen />;
  if (!isPlayable(found.episode)) {
    return (
      <PlayerUnavailable saga={found.saga} arc={found.arc} episode={found.episode} />
    );
  }
  return (
    <PlayerView
      key={found.episode.episodeKey}
      catalog={catalog}
      saga={found.saga}
      arc={found.arc}
      episode={found.episode}
    />
  );
}

function PlayerTop({
  saga,
  arc,
  episode,
  next,
  showNext,
}: {
  saga: Saga;
  arc: Arc;
  episode: Episode;
  next: ReturnType<typeof nextAvailableEpisode>;
  showNext: boolean;
}) {
  return (
    <div className="player-top">
      <BackButton to={`/arco/${arc.slug}`} label={`Volver a ${arc.title}`} />
      <div className="player-heading">
        <p className="eyebrow">
          {saga.title} · EPISODIO {String(episode.number).padStart(2, "0")}
        </p>
        <h1 id="player-title">{episode.title}</h1>
      </div>
      {showNext && next && (
        <Link
          className="btn btn-ghost player-next"
          to={`/ver/${next.episode.episodeKey}`}
        >
          Siguiente episodio
        </Link>
      )}
    </div>
  );
}

function PlayerUnavailable({ saga, arc, episode }: Omit<PlayerRouteProps, "catalog">) {
  return (
    <section className="player-page" aria-labelledby="player-title">
      <PlayerTop saga={saga} arc={arc} episode={episode} next={null} showNext={false} />
      <div className="player-unavailable">
        <h2>Próximamente</h2>
        <p className="muted">Este episodio aún no tiene una fuente disponible.</p>
        <Link className="btn btn-ghost" to={`/arco/${arc.slug}`}>
          Volver al arco
        </Link>
      </div>
    </section>
  );
}

function PlayerView({ catalog, saga, arc, episode }: PlayerRouteProps) {
  const { activeProfile, recordProgress, state } = useApp();
  const progress =
    activeProfile !== null
      ? state.progress[activeProfile.id]?.[episode.episodeKey]
      : undefined;

  const initialProgressRef = useRef(progress);
  const initialWatchedRef = useRef(progress?.watched === true);
  const sources = useMemo(() => sortedSources(episode), [episode]);
  const initialBest = useMemo(() => bestSource(episode), [episode]);
  const initialIndex = Math.max(
    0,
    sources.findIndex((source) => source === initialBest),
  );
  const [sourceIndex, setSourceIndex] = useState(initialIndex);
  const source = sources[sourceIndex] ?? sources[0];
  const next = useMemo(
    () => nextAvailableEpisode(catalog, episode.episodeKey),
    [catalog, episode.episodeKey],
  );

  const [finished, setFinished] = useState(false);
  const [fatalError, setFatalError] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const handleVideoRef = useCallback((node: HTMLVideoElement | null) => {
    if (node !== null) videoRef.current = node;
  }, []);
  const lastSavedSecondsRef = useRef(0);
  const endedRef = useRef(false);
  const pendingSeekRef = useRef<number | null>(null);
  const resumeAppliedRef = useRef(false);
  const metadataReadyRef = useRef(false);
  const noticeTimerRef = useRef<number | null>(null);

  const showNotice = useCallback((text: string) => {
    setNotice(text);
    if (noticeTimerRef.current !== null) {
      window.clearTimeout(noticeTimerRef.current);
    }
    noticeTimerRef.current = window.setTimeout(() => {
      setNotice(null);
      noticeTimerRef.current = null;
    }, 4000);
  }, []);

  const saveProgress = useCallback(
    (watchedOverride?: boolean) => {
      const video = videoRef.current;
      if (!video || !metadataReadyRef.current) return;
      const current = Number.isFinite(video.currentTime) ? video.currentTime : 0;
      const durationSeconds =
        Number.isFinite(video.duration) && video.duration > 0 ? video.duration : 0;
      const fallbackDurationMs = initialProgressRef.current?.durationMs ?? 0;
      const durationMs =
        durationSeconds > 0 ? Math.round(durationSeconds * 1000) : fallbackDurationMs;
      const watched =
        watchedOverride ?? (endedRef.current || initialWatchedRef.current);
      lastSavedSecondsRef.current = current;
      recordProgress(
        episode.episodeKey,
        Math.round(current * 1000),
        durationMs,
        watched,
      );
    },
    [episode.episodeKey, recordProgress],
  );

  useEffect(() => {
    const handlePageHide = () => saveProgress();
    const handleVisibility = () => {
      if (document.visibilityState === "hidden") saveProgress();
    };
    window.addEventListener("pagehide", handlePageHide);
    document.addEventListener("visibilitychange", handleVisibility);
    return () => {
      window.removeEventListener("pagehide", handlePageHide);
      document.removeEventListener("visibilitychange", handleVisibility);
      saveProgress();
    };
  }, [saveProgress]);

  useEffect(
    () => () => {
      if (noticeTimerRef.current !== null) {
        window.clearTimeout(noticeTimerRef.current);
        noticeTimerRef.current = null;
      }
    },
    [],
  );

  function handleLoadedMetadata(event: SyntheticEvent<HTMLVideoElement>) {
    const video = event.currentTarget;
    const durationSeconds =
      Number.isFinite(video.duration) && video.duration > 0 ? video.duration : 0;

    if (pendingSeekRef.current !== null) {
      if (durationSeconds <= 0) return;
      const requested = pendingSeekRef.current;
      pendingSeekRef.current = null;
      const target = Math.min(requested, durationSeconds * 0.95);
      video.currentTime = target;
      lastSavedSecondsRef.current = target;
      metadataReadyRef.current = true;
      resumeAppliedRef.current = true;
      return;
    }

    if (resumeAppliedRef.current) {
      if (durationSeconds > 0) metadataReadyRef.current = true;
      return;
    }

    const item = initialProgressRef.current;
    const shouldResume =
      item !== undefined && !item.watched && item.positionMs > 5000;

    if (!shouldResume) {
      resumeAppliedRef.current = true;
      metadataReadyRef.current = true;
      lastSavedSecondsRef.current = 0;
      return;
    }

    if (durationSeconds <= 0) return;

    const target = Math.min(item.positionMs / 1000, durationSeconds * 0.95);
    video.currentTime = target;
    lastSavedSecondsRef.current = target;
    resumeAppliedRef.current = true;
    metadataReadyRef.current = true;
  }

  function handleTimeUpdate(event: SyntheticEvent<HTMLVideoElement>) {
    const video = event.currentTarget;
    const current = Number.isFinite(video.currentTime) ? video.currentTime : 0;
    if (Math.abs(current - lastSavedSecondsRef.current) < 5) return;
    saveProgress();
  }

  function handleEnded() {
    endedRef.current = true;
    metadataReadyRef.current = true;
    saveProgress(true);
    setFinished(true);
  }

  function handleError() {
    const video = videoRef.current;
    const current =
      video !== null && Number.isFinite(video.currentTime) ? video.currentTime : 0;
    const canSaveCurrent = metadataReadyRef.current && current > 0;
    if (canSaveCurrent) {
      saveProgress();
      if (pendingSeekRef.current === null) pendingSeekRef.current = current;
    } else if (pendingSeekRef.current === null && lastSavedSecondsRef.current > 0) {
      pendingSeekRef.current = lastSavedSecondsRef.current;
    }
    metadataReadyRef.current = false;

    const nextIndex = sourceIndex + 1;
    if (nextIndex < sources.length) {
      setSourceIndex(nextIndex);
      setFatalError(false);
      showNotice(
        `Calidad no disponible. Probando ${sourceLabel(sources[nextIndex])}…`,
      );
      return;
    }
    if (noticeTimerRef.current !== null) {
      window.clearTimeout(noticeTimerRef.current);
      noticeTimerRef.current = null;
    }
    setNotice(null);
    setFatalError(true);
  }

  function handleSelectSource(index: number) {
    if (index === sourceIndex) return;
    const video = videoRef.current;
    if (metadataReadyRef.current && video !== null) {
      if (Number.isFinite(video.currentTime)) {
        saveProgress();
        pendingSeekRef.current = video.currentTime;
      }
      metadataReadyRef.current = false;
    }
    setSourceIndex(index);
    setFatalError(false);
    setNotice(null);
  }

  if (!source) return null;

  const poster = sagaCoverUrl(saga.slug, true) ?? undefined;
  const episodeLabel = `Episodio ${episode.number}: ${episode.title}`;

  return (
    <section className="player-page" aria-labelledby="player-title">
      <PlayerTop
        saga={saga}
        arc={arc}
        episode={episode}
        next={next}
        showNext={!finished}
      />

      <div className="player-controls-bar">
        <SourcePicker
          sources={sources}
          selectedIndex={sourceIndex}
          onSelect={handleSelectSource}
        />
      </div>

      {notice && (
        <p className="player-notice" role="status">
          {notice}
        </p>
      )}

      {fatalError && (
        <div className="player-fatal" role="alert">
          <p>No se pudo reproducir el episodio.</p>
          <Link className="btn btn-ghost" to={`/arco/${arc.slug}`}>
            Volver al arco
          </Link>
        </div>
      )}

      <div className="player-stage">
        <video
          ref={handleVideoRef}
          className="player-video"
          controls
          crossOrigin="anonymous"
          playsInline
          preload="metadata"
          poster={poster}
          src={streamUrl(source)}
          aria-label={episodeLabel}
          onLoadedMetadata={handleLoadedMetadata}
          onTimeUpdate={handleTimeUpdate}
          onPause={() => saveProgress()}
          onEnded={handleEnded}
          onError={handleError}
        />
        {finished && (
          <div className="player-finished" role="dialog" aria-label="Episodio terminado">
            <p className="eyebrow">FIN DEL EPISODIO</p>
            <h2>Episodio terminado</h2>
            <div className="player-finished-actions">
              {next && (
                <Link
                  className="btn btn-primary"
                  to={`/ver/${next.episode.episodeKey}`}
                >
                  Siguiente episodio
                </Link>
              )}
              <Link className="btn btn-ghost" to={`/arco/${arc.slug}`}>
                Volver al arco
              </Link>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
