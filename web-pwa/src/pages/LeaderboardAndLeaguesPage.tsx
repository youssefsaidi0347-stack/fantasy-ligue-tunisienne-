import { useState } from 'react';
import { Copy, Plus, Trophy, Users } from 'lucide-react';
import type { PrivateLeague, UserTeam } from '../types';

interface LeaderboardPageProps {
  mode: 'leaderboard' | 'friends';
  team: UserTeam;
  userTotalPoints: number;
  leagues: PrivateLeague[];
  onCreateLeague: (name: string) => void;
  onJoinLeague: (code: string) => void;
  onToast: (msg: string) => void;
}

export function LeaderboardAndLeaguesPage({
  mode,
  team,
  userTotalPoints,
  leagues,
  onCreateLeague,
  onJoinLeague,
  onToast,
}: LeaderboardPageProps) {
  const [leagueName, setLeagueName] = useState('');
  const [inviteCode, setInviteCode] = useState('');

  if (mode === 'leaderboard') {
    return (
      <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Trophy size={24} color="var(--gold)" />
          <div>
            <h1 style={{ fontSize: '1.15rem', fontWeight: 900 }}>CLASSEMENT FANTASY</h1>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
              Mis à jour en direct selon vos points vérifiés (+6 but / +4 passe)
            </div>
          </div>
        </div>

        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <span style={{ fontSize: '1.2rem', fontWeight: 900, color: 'var(--gold)' }}>#1</span>
            <div>
              <div style={{ fontWeight: 800 }}>{team.teamName}</div>
              <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                {team.managerName} • Ligue Tunisienne
              </div>
            </div>
          </div>
          <div style={{ textAlign: 'right' }}>
            <div style={{ fontSize: '1.2rem', fontWeight: 900, color: 'var(--gold)' }}>
              {userTotalPoints} pts
            </div>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Total réel</div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        <Users size={24} color="var(--gold)" />
        <div>
          <h1 style={{ fontSize: '1.15rem', fontWeight: 900 }}>LIGUES PRIVÉES</h1>
          <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Créez une ligue locale et invitez vos amis avec un code
          </div>
        </div>
      </div>

      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        <strong style={{ fontSize: '0.84rem', color: 'var(--gold)' }}>Créer une ligue</strong>
        <div style={{ display: 'flex', gap: 8 }}>
          <input
            className="input"
            placeholder="Nom de la ligue…"
            value={leagueName}
            onChange={(e) => setLeagueName(e.target.value)}
          />
          <button
            className="btn btn-gold"
            onClick={() => {
              if (!leagueName.trim()) return;
              onCreateLeague(leagueName.trim());
              setLeagueName('');
            }}
          >
            <Plus size={18} />
          </button>
        </div>
      </div>

      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        <strong style={{ fontSize: '0.84rem', color: 'var(--gold)' }}>Rejoindre via un code</strong>
        <div style={{ display: 'flex', gap: 8 }}>
          <input
            className="input"
            placeholder="Ex : TN-4821"
            value={inviteCode}
            onChange={(e) => setInviteCode(e.target.value.toUpperCase())}
          />
          <button
            className="btn btn-royal"
            onClick={() => {
              if (!inviteCode.trim()) return;
              onJoinLeague(inviteCode.trim());
              setInviteCode('');
            }}
          >
            OK
          </button>
        </div>
      </div>

      {leagues.map((l) => (
        <div key={l.id} className="card" style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <div style={{ fontWeight: 900 }}>{l.name}</div>
              <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                Code : <strong style={{ color: 'var(--gold)' }}>{l.inviteCode}</strong>
              </div>
            </div>
            <button
              className="icon-btn"
              onClick={() => {
                navigator.clipboard?.writeText(l.inviteCode);
                onToast(`Code copié : ${l.inviteCode}`);
              }}
              aria-label="Copier le code"
            >
              <Copy size={16} />
            </button>
          </div>
          {l.members.map((m, idx) => (
            <div
              key={idx}
              className="card-elevated"
              style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.8rem' }}
            >
              <span>
                #{idx + 1} <strong>{m.teamName}</strong>
              </span>
              <span style={{ color: 'var(--gold)', fontWeight: 800 }}>
                {m.isCurrentUser ? userTotalPoints : m.totalPoints} pts
              </span>
            </div>
          ))}
        </div>
      ))}
    </div>
  );
}
