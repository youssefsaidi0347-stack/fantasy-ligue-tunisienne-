import { useMemo, useState } from 'react';
import { Edit3, Lock, Search, ShieldAlert, X } from 'lucide-react';
import type { Player } from '../types';
import { formatTndShort } from '../utils/format';
import {
  deriveShortName,
  parseMillionsToTnd,
  savePlayerOverrideAsAdmin,
  validatePlayerOverride,
  type PlayerOverride,
} from '../services/playerOverridesService';

interface AdminPlayersModalProps {
  players: Player[];
  onSaved: (override: PlayerOverride) => void;
  onClose: () => void;
}

interface PendingChange {
  player: Player;
  newName: string;
  newShortName: string;
  newPriceTnd: number;
}

export function AdminPlayersModal({ players, onSaved, onClose }: AdminPlayersModalProps) {
  const [search, setSearch] = useState('');
  const [selectedClub, setSelectedClub] = useState<string>('ALL');
  const [editing, setEditing] = useState<Player | null>(null);
  const [editName, setEditName] = useState('');
  const [editShortName, setEditShortName] = useState('');
  const [editPriceMillions, setEditPriceMillions] = useState('');
  const [editError, setEditError] = useState<string | null>(null);
  const [pending, setPending] = useState<PendingChange | null>(null);
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(null);

  const clubCodes = useMemo(
    () => Array.from(new Set(players.map((p) => p.clubCode))).sort(),
    [players]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return players
      .filter((p) => {
        if (selectedClub !== 'ALL' && p.clubCode !== selectedClub) return false;
        if (!q) return true;
        return (
          p.name.toLowerCase().includes(q) ||
          p.shortName.toLowerCase().includes(q) ||
          p.club.toLowerCase().includes(q) ||
          p.clubCode.toLowerCase().includes(q) ||
          p.id.toLowerCase().includes(q)
        );
      })
      .sort((a, b) => a.clubCode.localeCompare(b.clubCode) || a.name.localeCompare(b.name));
  }, [players, search, selectedClub]);

  const startEdit = (player: Player) => {
    setEditing(player);
    setEditName(player.name);
    setEditShortName(player.shortName);
    setEditPriceMillions((player.priceTnd / 1_000_000).toFixed(1));
    setEditError(null);
    setFeedback(null);
  };

  const handleReview = () => {
    if (!editing) return;
    const parsedPrice = parseMillionsToTnd(editPriceMillions);
    const cleanName = editName.trim();
    const cleanShort = editShortName.trim() || deriveShortName(cleanName);
    if (parsedPrice === null) {
      setEditError('Saisissez un prix valide en millions (ex. 5.5).');
      return;
    }
    const err = validatePlayerOverride(editing.id, cleanName, cleanShort, parsedPrice);
    if (err) {
      setEditError(err);
      return;
    }
    setPending({
      player: editing,
      newName: cleanName,
      newShortName: cleanShort,
      newPriceTnd: parsedPrice,
    });
  };

  const handleConfirmSave = async () => {
    if (!pending) return;
    setSaving(true);
    setFeedback(null);
    try {
      const saved = await savePlayerOverrideAsAdmin(
        pending.player.id,
        pending.newName,
        pending.newShortName,
        pending.newPriceTnd
      );
      setFeedback({
        ok: true,
        text: `Enregistré dans Firestore : ${saved.name} (${formatTndShort(saved.priceTnd)}).`,
      });
      onSaved(saved);
      setEditing(null);
      setPending(null);
    } catch (err) {
      setFeedback({
        ok: false,
        text: err instanceof Error ? err.message : 'Échec de l’enregistrement Firestore.',
      });
      setPending(null);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet"
        onClick={(e) => e.stopPropagation()}
        style={{ maxWidth: 620, maxHeight: '90vh', overflowY: 'auto' }}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <ShieldAlert size={22} color="var(--gold)" />
            <div>
              <h2 className="font-display" style={{ fontSize: '1.35rem', fontWeight: 900, lineHeight: 1 }}>
                ADMIN • <span style={{ color: 'var(--gold)' }}>JOUEURS</span>
              </h2>
              <p style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 2 }}>
                Nom &amp; prix uniquement • {players.length} joueurs conservés
              </p>
            </div>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 8,
            padding: '8px 12px',
            borderRadius: 12,
            background: 'rgba(30,64,175,0.22)',
            border: '1px solid rgba(240,194,75,0.35)',
            fontSize: '0.74rem',
            color: 'rgba(255,255,255,0.9)',
          }}
        >
          <Lock size={14} color="var(--gold-soft)" style={{ flexShrink: 0 }} />
          <span>
            Sécurisé Firestore : ID, club, poste, points, budgets et classements restent verrouillés.
            Aucune suppression ni ajout possible.
          </span>
        </div>

        {feedback && (
          <div
            style={{
              padding: '9px 12px',
              borderRadius: 10,
              fontSize: '0.78rem',
              background: feedback.ok ? 'rgba(52,199,123,0.14)' : 'rgba(239,68,68,0.14)',
              border: `1px solid ${feedback.ok ? 'rgba(52,199,123,0.5)' : 'rgba(239,68,68,0.5)'}`,
              color: feedback.ok ? 'var(--success)' : '#f87171',
            }}
          >
            {feedback.text}
          </div>
        )}

        {editing && (
          <div
            style={{
              padding: 14,
              borderRadius: 14,
              background: 'rgba(255,255,255,0.04)',
              border: '1px solid rgba(240,194,75,0.5)',
              display: 'grid',
              gap: 10,
            }}
          >
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <div style={{ fontSize: '0.72rem', fontWeight: 800, color: 'var(--gold)' }}>
                  MODIFIER LE JOUEUR
                </div>
                <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                  {editing.id} • {editing.clubCode} • {editing.position} • Pts :{' '}
                  {editing.fantasyPoints ?? '—'}
                </div>
              </div>
              <button className="btn btn-ghost" style={{ minHeight: 36 }} onClick={() => setEditing(null)}>
                Annuler
              </button>
            </div>

            <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
              Nom et prénom complets
              <input
                className="input-field"
                value={editName}
                onChange={(e) => {
                  setEditName(e.target.value);
                  setEditShortName(deriveShortName(e.target.value));
                  setEditError(null);
                }}
                maxLength={80}
              />
            </label>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 140px', gap: 10 }}>
              <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
                Nom maillot
                <input
                  className="input-field"
                  value={editShortName}
                  onChange={(e) => {
                    setEditShortName(e.target.value);
                    setEditError(null);
                  }}
                  maxLength={40}
                />
              </label>
              <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
                Prix (M TND)
                <input
                  className="input-field"
                  type="number"
                  step="0.5"
                  min="2"
                  max="12"
                  value={editPriceMillions}
                  onChange={(e) => {
                    setEditPriceMillions(e.target.value);
                    setEditError(null);
                  }}
                />
              </label>
            </div>

            {editError && <div style={{ fontSize: '0.76rem', color: '#f87171' }}>{editError}</div>}

            <button className="btn btn-gold" onClick={handleReview} disabled={saving}>
              VÉRIFIER ET ENREGISTRER
            </button>
          </div>
        )}

        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <div style={{ position: 'relative', flex: '1 1 220px' }}>
            <Search
              size={16}
              color="var(--text-muted)"
              style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }}
            />
            <input
              className="input-field"
              style={{ paddingLeft: 36, width: '100%' }}
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Rechercher par nom, prénom ou club…"
            />
          </div>
          <select
            className="input-field"
            value={selectedClub}
            onChange={(e) => setSelectedClub(e.target.value)}
            aria-label="Filtrer par club"
            style={{ minWidth: 120 }}
          >
            <option value="ALL">Tous ({players.length})</option>
            {clubCodes.map((code) => (
              <option key={code} value={code}>
                {code}
              </option>
            ))}
          </select>
        </div>

        <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
          {filtered.length} joueur(s) affiché(s)
        </div>

        <div style={{ display: 'grid', gap: 6, maxHeight: 320, overflowY: 'auto', paddingRight: 2 }}>
          {filtered.map((p) => (
            <button
              key={p.id}
              type="button"
              onClick={() => startEdit(p)}
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 10,
                padding: '10px 12px',
                borderRadius: 10,
                textAlign: 'left',
                cursor: 'pointer',
                background: editing?.id === p.id ? 'rgba(240,194,75,0.12)' : 'rgba(255,255,255,0.03)',
                border: `1px solid ${editing?.id === p.id ? 'var(--gold)' : 'rgba(255,255,255,0.08)'}`,
                color: '#fff',
              }}
            >
              <div style={{ minWidth: 0, flex: 1 }}>
                <div style={{ fontWeight: 700, fontSize: '0.86rem', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {p.name}
                </div>
                <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                  {p.clubCode} • {p.position} • {p.id}
                </div>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexShrink: 0 }}>
                <strong style={{ color: 'var(--gold-soft)', fontSize: '0.84rem' }}>
                  {formatTndShort(p.priceTnd)}
                </strong>
                <Edit3 size={15} color="var(--gold)" />
              </div>
            </button>
          ))}
        </div>
      </div>

      {pending && (
        <div
          className="modal-backdrop"
          style={{ zIndex: 1200 }}
          onClick={() => !saving && setPending(null)}
        >
          <div
            className="modal-sheet"
            onClick={(e) => e.stopPropagation()}
            style={{ maxWidth: 420 }}
          >
            <h3 className="font-display" style={{ fontSize: '1.2rem', fontWeight: 900 }}>
              Confirmer la modification ?
            </h3>
            <div style={{ display: 'grid', gap: 6, fontSize: '0.84rem' }}>
              <div style={{ color: 'var(--gold-soft)', fontSize: '0.76rem' }}>
                ID conservé : {pending.player.id}
              </div>
              <div>
                <strong>Nom :</strong> {pending.player.name} → {pending.newName}
              </div>
              <div>
                <strong>Maillot :</strong> {pending.player.shortName} → {pending.newShortName}
              </div>
              <div>
                <strong>Prix :</strong> {formatTndShort(pending.player.priceTnd)} →{' '}
                {formatTndShort(pending.newPriceTnd)}
              </div>
              <p style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 4 }}>
                Club ({pending.player.clubCode}), poste ({pending.player.position}), points, équipes
                et budgets restent inchangés.
              </p>
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
              <button className="btn btn-ghost" onClick={() => setPending(null)} disabled={saving}>
                ANNULER
              </button>
              <button className="btn btn-gold" onClick={() => void handleConfirmSave()} disabled={saving}>
                {saving ? 'Enregistrement…' : 'CONFIRMER'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
