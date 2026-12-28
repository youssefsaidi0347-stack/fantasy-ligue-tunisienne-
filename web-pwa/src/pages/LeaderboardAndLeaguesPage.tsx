import { useState } from 'react';
import { Copy, Crown, Plus, Trophy, Users } from 'lucide-react';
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
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <div
            className="icon-medallion"
            style={{ background: 'linear-gradient(135deg, rgba(240,194,75,0.3), rgba(199,149,34,0.22))', border: '1px solid rgba(240,194,75,0.5)' }}
          >
            <Trophy size={22} color="var(--gold)" />
          </div>
          <div>
            <h1 className="font-display" style={{ fontSize: '1.6rem', fontWeight: 900, lineHeight: 1 }}>
              CLASSEMENT <span style={{ color: 'var(--gold)' }}>FANTASY</span>
            </h1>
            <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
              Mis à jour en direct selon vos points vérifiés (+6 but / +4 passe)
            </div>
          </div>
        </div>

        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            background: 'linear-gradient(100deg, rgba(240,194,75,0.22) 0%, rgba(20,38,68,0.95) 65%)',
            boxShadow: 'var(--shadow-md), 0 0 28px rgba(240,194,75,0.16)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            padding: 18,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
            <div
              className="font-display"
              style={{
                width: 48,
                height: 48,
                borderRadius: 14,
                background: 'linear-gradient(135deg,#fff1ba,#f0c24b,#c79522)',
                color: '#0b162a',
                fontWeight: 900,
                fontSize: '1.5rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                boxShadow: 'var(--shadow-gold)',
              }}
            >
              #1
            </div>
            <div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontWeight: 900, fontSize: '1.05rem' }}>
                <Crown size={16} color="var(--gold)" /> {team.teamName}
              </div>
              <div style={{ fontSize: '0.76rem', color: 'var(--text-muted)', marginTop: 2 }}>
                {team.managerName} • Ligue Tunisienne
              </div>
            </div>
          </div>
          <div style={{ textAlign: 'right' }}>
            <div className="font-display" style={{ fontSize: '1.9rem', fontWeight: 900, color: 'var(--gold)', lineHeight: 1 }}>
              {userTotalPoints}
            </div>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)', textTransform: 'uppercase' }}>Points</div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
        <div
          className="icon-medallion"
          style={{ background: 'linear-gradient(135deg, rgba(245,170,60,0.28), rgba(180,104,22,0.2))', border: '1px solid rgba(245,170,60,0.5)' }}
        >
          <Users size={22} color="var(--warning)" />
        </div>
        <div>
          <h1 className="font-display" style={{ fontSize: '1.6rem', fontWeight: 900, lineHeight: 1 }}>
            LIGUES <span style={{ color: 'var(--gold)' }}>PRIVÉES</span>
          </h1>
          <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
            Créez une ligue et invitez vos amis avec un code
          </div>
        </div>
      </div>

      <div className="grid-cards">
        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
          <strong className="font-display" style={{ fontSize: '1rem', color: 'var(--gold)', letterSpacing: '0.03em' }}>
            CRÉER UNE LIGUE
          </strong>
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
              aria-label="Créer"
            >
              <Plus size={18} />
            </button>
          </div>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
          <strong className="font-display" style={{ fontSize: '1rem', color: 'var(--gold)', letterSpacing: '0.03em' }}>
            REJOINDRE VIA UN CODE
          </strong>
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
      </div>

      <div className="grid-cards">
        {leagues.map((l) => (
          <div key={l.id} className="card" style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <div style={{ fontWeight: 900, fontSize: '0.98rem' }}>{l.name}</div>
                <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)' }}>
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
                style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.82rem', padding: '9px 12px' }}
              >
                <span>
                  #{idx + 1} <strong>{m.teamName}</strong>
                </span>
                <span className="font-display" style={{ color: 'var(--gold)', fontWeight: 900, fontSize: '1rem' }}>
                  {m.isCurrentUser ? userTotalPoints : m.totalPoints} pts
                </span>
              </div>
            ))}
          </div>
        ))}
      </div>
    </div>
  );
}
