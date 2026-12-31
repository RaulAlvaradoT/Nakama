import { sagaCoverUrl } from "../lib/assets";

interface CoverProps {
  sagaSlug: string;
  alt: string;
  className?: string;
  sizes?: string;
  priority?: boolean;
}

export default function Cover({
  sagaSlug,
  alt,
  className = "",
  sizes = "100vw",
  priority = false,
}: CoverProps) {
  const normal = sagaCoverUrl(sagaSlug, false);
  const large = sagaCoverUrl(sagaSlug, true);

  if (!normal) {
    return (
      <div
        className={`cover-fallback ${className}`.trim()}
        role="img"
        aria-label={alt}
      >
        <span>{alt}</span>
      </div>
    );
  }

  return (
    <img
      className={className || undefined}
      src={priority ? (large ?? normal) : normal}
      srcSet={large ? `${normal} 800w, ${large} 1600w` : undefined}
      sizes={sizes}
      width={1600}
      height={900}
      loading={priority ? "eager" : "lazy"}
      fetchPriority={priority ? "high" : undefined}
      decoding="async"
      alt={alt}
    />
  );
}
