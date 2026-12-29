import rawData from '../data/leagueData.json';
import type { Player } from '../types';

export const LOCKED_PRICE_ERROR_MESSAGE =
  'Player prices are fixed and managed by the administrator.';

const priceEntries: ReadonlyArray<readonly [string, number]> = (rawData.players as Player[]).map(
  (p) => [p.id, p.priceTnd] as const
);

/**
 * Immutable catalog of official predefined player prices.
 * Prevents regular users (or tampered localStorage values) from altering prices.
 */
export const OFFICIAL_PRICE_MAP: ReadonlyMap<string, number> = new Map(priceEntries);

export function getOfficialPlayerPrice(playerId: string, fallback = 0): number {
  return OFFICIAL_PRICE_MAP.get(playerId) ?? fallback;
}

export function enforceOfficialPrices(players: Player[]): Player[] {
  return players.map((p) => {
    const officialPrice = OFFICIAL_PRICE_MAP.get(p.id);
    if (officialPrice === undefined || p.priceTnd === officialPrice) {
      return p;
    }
    return { ...p, priceTnd: officialPrice };
  });
}
