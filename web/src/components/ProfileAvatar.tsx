import { PROFILE_COLORS, avatarUrl } from "../lib/assets";
import type { Profile } from "../lib/state";

interface ProfileAvatarProps {
  profile: Pick<Profile, "displayName" | "avatarKey" | "color">;
  size?: "sm" | "md" | "lg";
  className?: string;
}

export default function ProfileAvatar({
  profile,
  size = "md",
  className = "",
}: ProfileAvatarProps) {
  const url = avatarUrl(profile.avatarKey);
  const initial = profile.displayName.trim().charAt(0).toUpperCase() || "?";
  const paletteIndex = Math.max(0, PROFILE_COLORS.indexOf(profile.color));
  const classes = [
    "profile-avatar",
    `profile-avatar--${size}`,
    `avatar-color-${paletteIndex}`,
    className,
  ]
    .filter(Boolean)
    .join(" ");
  const pixels = size === "lg" ? 96 : size === "md" ? 64 : 36;

  if (url) {
    return (
      <img
        className={`${classes} profile-avatar--image`}
        src={url}
        alt=""
        width={pixels}
        height={pixels}
        loading="lazy"
        decoding="async"
      />
    );
  }
  return (
    <span className={classes} aria-hidden="true">
      {initial}
    </span>
  );
}
