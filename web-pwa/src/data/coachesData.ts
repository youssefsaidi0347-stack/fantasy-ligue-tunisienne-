import type { Club, Coach, CoachOverride, CoachStatus, Fixture } from '../types';

export const COACHES_VERIFIED_DATE = '01/01/2027';
export const MIN_COACH_PRICE_TND = 1_500_000;
export const MAX_COACH_PRICE_TND = 10_000_000;

interface SeedCoachMeta {
  id: string;
  clubCode: string;
  name: string;
  priceTnd: number;
  status: CoachStatus;
  statusNote: string;
  sources: string[];
}

/**
 * Liste des 16 entraîneurs vérifiés au 01/01/2027 (sources FR + AR).
 * Les prix de jeu (priceTnd) sont des valeurs d'équilibrage Fantasy indicatives,
 * non officielles, modifiables à tout moment par l'administrateur.
 */
export const SEED_COACHES_META: SeedCoachMeta[] = [
  {
    id: 'coach_est',
    clubCode: 'EST',
    name: 'Pablo Franco',
    priceTnd: 6_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé début oct. 2026 (remplace L. Reghecampf)',
    sources: ['wikipedia.org', 'gnet.tn'],
  },
  {
    id: 'coach_ca',
    clubCode: 'CA',
    name: 'Maher Kanzari',
    priceTnd: 5_500_000,
    status: 'VERIFIED',
    statusNote: 'Nommé en juil. 2026 (remplace F. Benzarti)',
    sources: ['lapresse.tn', 'mosaiquefm.net', 'africanmanager.com'],
  },
  {
    id: 'coach_st',
    clubCode: 'ST',
    name: 'Tozé Marreco',
    priceTnd: 5_500_000,
    status: 'VERIFIED',
    statusNote: 'Nommé en juin 2026, confirmé en déc. 2026',
    sources: ['tap.info.tn', 'wikipedia.org'],
  },
  {
    id: 'coach_css',
    clubCode: 'CSS',
    name: 'Mohamed Kouki',
    priceTnd: 5_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé en oct. 2026 (remplace N. Kouki)',
    sources: ['lapresse.tn', 'wikipedia.org', 'ysscores.com'],
  },
  {
    id: 'coach_usmo',
    clubCode: 'USMo',
    name: 'Romain Folz',
    priceTnd: 5_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé fin juin 2026',
    sources: ['tap.info.tn', 'gnet.tn', 'wikipedia.org'],
  },
  {
    id: 'coach_usbg',
    clubCode: 'USBG',
    name: 'Sofiene Hidoussi',
    priceTnd: 4_500_000,
    status: 'VERIFIED',
    statusNote: 'En poste saison 2026–2027',
    sources: ['wikipedia.org', 'letemps.news'],
  },
  {
    id: 'coach_cab',
    clubCode: 'CAB',
    name: 'Mohamed Azaiez',
    priceTnd: 4_000_000,
    status: 'VERIFIED',
    statusNote: 'En poste saison 2026–2027',
    sources: ['lalertefoot.com', 'besoccer.com'],
  },
  {
    id: 'coach_ess',
    clubCode: 'ESS',
    name: 'Lassaâd Dridi',
    priceTnd: 4_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé le 23 nov. 2026 (remplace C. Bracconi)',
    sources: ['etoiledusahel.com', 'africanmanager.com', 'tap.info.tn'],
  },
  {
    id: 'coach_psse',
    clubCode: 'PSSE',
    name: 'Yousri Ben Kahla',
    priceTnd: 3_500_000,
    status: 'DEPARTURE_UNCONFIRMED',
    statusNote: 'Intention de départ évoquée le 20 déc. 2026 — départ non confirmé officiellement',
    sources: ['assarih.com', 'jawharafm.net', 'kawarji.com'],
  },
  {
    id: 'coach_jso',
    clubCode: 'JSO',
    name: 'Amine Béji',
    priceTnd: 3_500_000,
    status: 'VERIFIED',
    statusNote: 'Prolongé pour la saison 2026–2027',
    sources: ['tap.info.tn', 'kawarji.com'],
  },
  {
    id: 'coach_asm',
    clubCode: 'ASM',
    name: 'Chokri Khatoui',
    priceTnd: 3_500_000,
    status: 'VERIFIED',
    statusNote: 'Nommé les 13–14 déc. 2026 (remplace I. Ben Younes)',
    sources: ['mosaiquefm.net', 'tap.info.tn', 'assarih.com'],
  },
  {
    id: 'coach_esz',
    clubCode: 'ESZ',
    name: 'Mohamed Ali Maâlej',
    priceTnd: 3_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé le 30 oct. 2026 (remplace C. Khatoui)',
    sources: ['mosaiquefm.net', '365scores.com'],
  },
  {
    id: 'coach_esm',
    clubCode: 'ESM',
    name: 'Amine Gara',
    priceTnd: 3_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé en juil. 2026',
    sources: ['kawarji.com', 'scorehubio.com', 'roznema.tn'],
  },
  {
    id: 'coach_cshl',
    clubCode: 'CSHL',
    name: 'Khaled Mouelhi',
    priceTnd: 3_000_000,
    status: 'VERIFIED',
    statusNote: 'Nommé le 20 nov. 2026 (remplace C. Dhaouadi)',
    sources: ['mosaiquefm.net', 'lapresse.tn', 'kawarji.com', 'alchourouk.com'],
  },
  {
    id: 'coach_eshs',
    clubCode: 'ESHS',
    name: 'Chiheb Ellili',
    priceTnd: 2_500_000,
    status: 'VERIFIED',
    statusNote: 'Nommé les 3–4 nov. 2026 (remplace F. Chouchane)',
    sources: ['mosaiquefm.net', 'diwanfm.net', 'assabahnews.tn', 'alchourouk.com'],
  },
  {
    id: 'coach_ob',
    clubCode: 'OB',
    name: 'Tarek Jarraya',
    priceTnd: 2_500_000,
    status: 'VERIFIED',
    statusNote: 'Nommé le 13 nov. 2026 (remplace N. Bayaoui)',
    sources: ['tap.info.tn', 'alchourouk.com', '365scores.com'],
  },
];

function computeClubRecords(fixtures: Fixture[]): Map<string, { wins: number; draws: number; losses: number }> {
  const map = new Map<string, { wins: number; draws: number; losses: number }>();
  const ensure = (code: string) => {
    let rec = map.get(code);
    if (!rec) {
      rec = { wins: 0, draws: 0, losses: 0 };
      map.set(code, rec);
    }
    return rec;
  };
  for (const fx of fixtures) {
    if (fx.homeScore === null || fx.awayScore === null) continue;
    const h = ensure(fx.homeCode);
    const a = ensure(fx.awayCode);
    if (fx.homeScore > fx.awayScore) {
      h.wins += 1;
      a.losses += 1;
    } else if (fx.homeScore < fx.awayScore) {
      a.wins += 1;
      h.losses += 1;
    } else {
      h.draws += 1;
      a.draws += 1;
    }
  }
  return map;
}

export function buildCoachesCatalog(
  clubs: Club[],
  fixtures: Fixture[],
  overrides: Record<string, CoachOverride> = {}
): Coach[] {
  const clubsByCode = new Map(clubs.map((c) => [c.code, c]));
  const records = computeClubRecords(fixtures);

  return SEED_COACHES_META.map((seed) => {
    const ov = overrides[seed.id];
    const effectiveClubCode = ov?.clubCode && clubsByCode.has(ov.clubCode) ? ov.clubCode : seed.clubCode;
    const club = clubsByCode.get(effectiveClubCode);
    const rec = records.get(effectiveClubCode) ?? { wins: 0, draws: 0, losses: 0 };
    const wins = typeof ov?.wins === 'number' && ov.wins >= 0 ? ov.wins : rec.wins;
    const draws = typeof ov?.draws === 'number' && ov.draws >= 0 ? ov.draws : rec.draws;
    const losses = typeof ov?.losses === 'number' && ov.losses >= 0 ? ov.losses : rec.losses;
    const played = wins + draws + losses;
    const leaguePoints = wins * 3 + draws;
    const winRate = played > 0 ? Math.round((wins / played) * 100) : 0;

    return {
      id: seed.id,
      clubCode: effectiveClubCode,
      clubName: club?.name ?? effectiveClubCode,
      clubColor: club?.primaryColor ?? '#123A73',
      name: ov?.name?.trim() || seed.name,
      priceTnd:
        typeof ov?.priceTnd === 'number' && ov.priceTnd >= MIN_COACH_PRICE_TND && ov.priceTnd <= MAX_COACH_PRICE_TND
          ? ov.priceTnd
          : seed.priceTnd,
      wins,
      draws,
      losses,
      leaguePoints,
      played,
      winRate,
      fantasyPoints: null, // Calculé uniquement depuis des événements réels confirmés
      status: ov ? 'VERIFIED' : seed.status,
      statusNote: ov?.statusNote?.trim() || seed.statusNote,
      verifiedAt: COACHES_VERIFIED_DATE,
      sources: seed.sources,
      updatedAt: ov?.updatedAt,
    };
  }).sort((a, b) => b.priceTnd - a.priceTnd || b.leaguePoints - a.leaguePoints || a.name.localeCompare(b.name, 'fr'));
}

export function validateCoachOverride(name: string, priceTnd: number): string | null {
  const clean = name.trim();
  if (clean.length < 3) return "Le nom de l'entraîneur doit contenir au moins 3 caractères.";
  if (clean.length > 80) return "Le nom de l'entraîneur est trop long (max 80 caractères).";
  if (!Number.isFinite(priceTnd) || priceTnd < MIN_COACH_PRICE_TND || priceTnd > MAX_COACH_PRICE_TND) {
    return 'Le prix de jeu doit être compris entre 1,5 M et 10,0 M TND.';
  }
  return null;
}
