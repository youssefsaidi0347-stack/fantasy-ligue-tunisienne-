import { useState } from 'react';
import { Edit3, ShieldAlert, X } from 'lucide-react';
import type { Club, Coach, CoachOverride } from '../types';
import { MAX_COACH_PRICE_TND, MIN_COACH_PRICE_TND, validateCoachOverride } from '../data/coachesData';
import { formatTndShort } from '../utils/format';
import { ClubLogo } from './ClubLogo';

interface AdminCoachesModalProps {
  coaches: Coach[];
  clubs: Club[];
  onSaveOverride: (override: CoachOverride) => void;
  onClose: () => void;
}

export function AdminCoachesModal({
  coaches,
  clubs,
  onSaveOverride,
  onClose,
}: AdminCoachesModalProps) {
  const [editing, setEditing] = useState<Coach | null>(null);
  const [name, setName] = useState('');
  const [clubCode, setClubCode] = useState('');
  const [priceMillions, setPriceMillions] = useState('');
  const [wins, setWins] = useState('');
  const [draws, setDraws] = useState('');
  const [losses, setLosses] = useState('');
  const [statusNote, setStatusNote] = useState('');
  const [error, setError] = useState<string | null>(null);

  const startEdit = (coach: Coach) => {
    setEditing(coach);
    setName(coach.name);
    setClubCode(coach.clubCode);
    setPriceMillions((coach.priceTnd / 1_000_000).toFixed(1));
    setWins(String(coach.wins));
    setDraws(String(coach.draws));
    setLosses(String(coach.losses));
    setStatusNote(coach.statusNote);
    setError(null);
  };

  const handleSave = () => {
    if (!editing) return;
    const parsedPrice = Math.round(Number(priceMillions.replace(',', '.')) * 1_000_000);
    const err = validateCoachOverride(name, parsedPrice);
    if (err) {
      setError(err);
      return;
    }
    const w = Math.max(0, Math.floor(Number(wins) || 0));
    const d = Math.max(0, Math.floor(Number(draws) || 0));
    const l = Math.max(0, Math.floor(Number(losses) || 0));

    onSaveOverride({
      coachId: editing.id,
      name: name.trim(),
      clubCode,
      priceTnd: parsedPrice,
      wins: w,
      draws: d,
      losses: l,
      statusNote: statusNote.trim(),
      updatedAt: Date.now(),
    });
    setEditing(null);
    setError(null);
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet"
        onClick={(e) => e.stopPropagation()}
        style={{ maxHeight: '88vh', overflowY: 'auto' }}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <h2 className="font-display" style={{ fontSize: '1.35rem', fontWeight: 900, lineHeight: 1, display: 'flex', alignItems: 'center', gap: 7 }}>
              <ShieldAlert size={19} color="var(--gold)" />
              ADMIN <span style={{ color: 'var(--gold)' }}>ENTRAÎNEURS</span>
            </h2>
            <p style={{ fontSize: '0.72rem', color: 'var(--text-muted)', marginTop: 3 }}>
              Réservé à youssefsaidi0347@gmail.com • Stockage local (aucun changement Firestore)
            </p>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        <div
          style={{
            fontSize: '0.72rem',
            color: 'var(--gold-soft)',
            background: 'rgba(242,201,76,0.1)',
            border: '1px solid rgba(242,201,76,0.35)',
            borderRadius: 10,
            padding: '8px 10px',
          }}
        >
          Les prix ({formatTndShort(MIN_COACH_PRICE_TND)} – {formatTndShort(MAX_COACH_PRICE_TND)}) sont des valeurs de jeu Fantasy modifiables, non officielles.
        </div>

        {editing ? (
          <div className="card-elevated" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ fontWeight: 800, color: 'var(--gold)', fontSize: '0.9rem' }}>
              Modifier : {editing.name} ({editing.clubCode})
            </div>

            <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
              Nom de l’entraîneur
              <input className="input" value={name} onChange={(e) => setName(e.target.value)} maxLength={80} />
            </label>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
              <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
                Club
                <select className="input" value={clubCode} onChange={(e) => setClubCode(e.target.value)}>
                  {clubs.map((c) => (
                    <option key={c.code} value={c.code}>
                      {c.code} — {c.name}
                    </option>
                  ))}
                </select>
              </label>
              <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
                Prix de jeu (M TND)
                <input
                  className="input"
                  inputMode="decimal"
                  value={priceMillions}
                  onChange={(e) => setPriceMillions(e.target.value)}
                />
              </label>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
              <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
                Victoires
                <input className="input" inputMode="numeric" value={wins} onChange={(e) => setWins(e.target.value)} />
              </label>
              <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
                Nuls
                <input className="input" inputMode="numeric" value={draws} onChange={(e) => setDraws(e.target.value)} />
              </label>
              <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
                Défaites
                <input className="input" inputMode="numeric" value={losses} onChange={(e) => setLosses(e.target.value)} />
              </label>
            </div>

            <label style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'grid', gap: 4 }}>
              Note de statut
              <input className="input" value={statusNote} onChange={(e) => setStatusNote(e.target.value)} maxLength={160} />
            </label>

            {error && (
              <div style={{ fontSize: '0.75rem', color: '#FF9AA0', fontWeight: 700 }}>{error}</div>
            )}

            <div style={{ display: 'flex', gap: 8 }}>
              <button className="btn btn-gold" style={{ flex: 1 }} onClick={handleSave}>
                Enregistrer en local
              </button>
              <button className="btn btn-ghost" onClick={() => setEditing(null)}>
                Annuler
              </button>
            </div>
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {coaches.map((c) => (
              <div
                key={c.id}
                className="card-elevated"
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 10,
                  padding: '9px 11px',
                }}
              >
                <ClubLogo clubCode={c.clubCode} color={c.clubColor} size={34} alt={c.clubName} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ fontWeight: 800, fontSize: '0.88rem' }}>{c.name}</div>
                  <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)' }}>
                    {c.clubCode} • {c.wins}V/{c.draws}N/{c.losses}D • {formatTndShort(c.priceTnd)}
                  </div>
                </div>
                <button
                  className="btn btn-ghost"
                  style={{ minHeight: 36, padding: '6px 10px', fontSize: '0.74rem' }}
                  onClick={() => startEdit(c)}
                >
                  <Edit3 size={14} /> Modifier
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
