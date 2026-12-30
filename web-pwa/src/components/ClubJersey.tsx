import { useState } from 'react';

interface ClubJerseyProps {
  clubCode: string;
  color: string;
  alt?: string;
  variant?: 'pitch' | 'pitch-dense' | 'bench';
}

const KNOWN_JERSEYS = new Set([
  'est', 'ca', 'ess', 'ob', 'cab', 'st', 'css', 'jso',
  'usmo', 'usbg', 'esz', 'esm', 'asm', 'cshl', 'eshs', 'psse',
]);

export function ClubJersey({ clubCode, color, alt, variant = 'pitch' }: ClubJerseyProps) {
  const [failed, setFailed] = useState(false);
  const code = clubCode.trim().toLowerCase();
  const hasAsset = KNOWN_JERSEYS.has(code) && !failed;
  const src = `${import.meta.env.BASE_URL}jerseys/ic_jersey_${code}.png`;

  const wrapClass =
    variant === 'pitch-dense'
      ? 'club-jersey-wrap club-jersey-dense'
      : variant === 'bench'
        ? 'club-jersey-wrap club-jersey-bench'
        : 'club-jersey-wrap';

  return (
    <div className={wrapClass}>
      {hasAsset ? (
        <img
          src={src}
          alt={alt ? `Maillot ${alt}` : `Maillot ${clubCode}`}
          className="club-jersey-img"
          loading="eager"
          decoding="async"
          onError={() => setFailed(true)}
        />
      ) : (
        <svg
          viewBox="0 0 64 76"
          className="club-jersey-img"
          role="img"
          aria-label={alt ? `Maillot ${alt}` : `Maillot ${clubCode}`}
        >
          <path
            d="M22 6 Q32 13 42 6 L51 11 L61 28 L51 35 L47 26 L49 70 L15 70 L17 26 L13 35 L3 28 L13 11 Z"
            fill={color || '#294978'}
            stroke="rgba(255,255,255,0.6)"
            strokeWidth="1.5"
            strokeLinejoin="round"
          />
          <path d="M22 6 Q32 13 42 6" fill="none" stroke="rgba(0,0,0,0.35)" strokeWidth="2.5" />
        </svg>
      )}
    </div>
  );
}
