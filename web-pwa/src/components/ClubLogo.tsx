import { useState } from 'react';

interface ClubLogoProps {
  clubCode: string;
  color: string;
  size?: number;
  alt?: string;
}

export function ClubLogo({ clubCode, color, size = 38, alt }: ClubLogoProps) {
  const [failed, setFailed] = useState(false);
  const src = `${import.meta.env.BASE_URL}logos/ic_club_${clubCode.toLowerCase()}.png`;

  return (
    <div
      className="club-crest"
      style={{
        width: size,
        height: size,
        border: `2px solid ${color}`,
        boxShadow: `0 4px 12px rgba(0,0,0,0.42), 0 0 0 2px rgba(255,255,255,0.08), inset 0 1px 2px rgba(255,255,255,0.85)`,
      }}
    >
      {!failed ? (
        <img
          src={src}
          alt={alt || `Logo ${clubCode}`}
          width={size - 6}
          height={size - 6}
          style={{ objectFit: 'contain', width: '80%', height: '80%' }}
          loading="lazy"
          onError={() => setFailed(true)}
        />
      ) : (
        <span
          className="font-display"
          style={{
            fontSize: Math.max(10, Math.round(size * 0.34)),
            fontWeight: 900,
            color: '#0D1A30',
          }}
        >
          {clubCode}
        </span>
      )}
    </div>
  );
}
