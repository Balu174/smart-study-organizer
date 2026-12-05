export const AVATAR_PRESETS = ['nova', 'orbit', 'leaf', 'spark', 'wave', 'prism', 'compass', 'owl'] as const;
export type AvatarPreset = (typeof AVATAR_PRESETS)[number];

/** One of the 8 original companion avatars (simple SVGs in /public/avatars). */
export function CompanionAvatar({ preset, size = 40, name }: { preset: string; size?: number; name?: string }) {
  const safe = (AVATAR_PRESETS as readonly string[]).includes(preset) ? preset : 'nova';
  return (
    <span className="avatar" style={{ width: size, height: size, display: 'inline-block' }}>
      <img src={`/avatars/${safe}.svg`} alt={name ? `${name}'s avatar` : ''} width={size} height={size} />
    </span>
  );
}

export function UserInitials({ name, size = 36 }: { name: string; size?: number }) {
  const initials = name.split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0]!.toUpperCase()).join('') || '?';
  return (
    <span className="avatar avatar-initials" style={{ width: size, height: size, fontSize: size * 0.4 }} aria-hidden="true">
      {initials}
    </span>
  );
}
