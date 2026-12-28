import { useState } from 'react';

interface ClubLogoProps {
  clubCode: string;
  color: string;
  size?: number;
  alt?: string;
}

export function ClubLogo({ clubCode, color, size = 38, alt }: ClubLogoProps) {
  const [failed, setFailed] = useState(false);
  const src = `/logos/ic_club_${clubCode.toLowerCase()}.png`;

  return (
    <div
      style={{
        width: size,
        height: size,
        borderRadius: '50%',
        background: '#ffffff',
        border: `2px solid ${color}`,
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        overflow: 'hidden',
        flexShrink: 0,
      }}
    >
      {!failed ? (
        <img
          src={src}
          alt={alt || `Logo ${clubCode}`}
          width={size - 6}
          height={size - 6}
          style={{ objectFit: 'contain', width: '82%', height: '82%' }}
          onError={() => setFailed(true)}
        />
      ) : (
        <span
          style={{
            fontSize: Math.max(9, Math.round(size * 0.28)),
            fontWeight: 900,
            color: '#172B4D',
          }}
        >
          {clubCode}
        </span>
      )}
    </div>
  );
}
