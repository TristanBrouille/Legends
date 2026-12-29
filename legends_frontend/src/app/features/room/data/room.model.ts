export type Phase = 'LOBBY' | 'WRITING' | 'VOTING' | 'RESULTS' | 'WHEEL' | 'FINISHED';

export type Level = 'SOBER' | 'CHILL' | 'HARD';

export interface GameSettings {
  level: Level;
  rounds: number;
  writingSeconds: number;
  votingSeconds: number;
}

export interface Player {
  id: string;
  name: string;
  connected: boolean;
  done: boolean;
  wins: number;
  sipsGiven: number;
  sipsTaken: number;
}

export interface Answer {
  id: string;
  text: string;
  mine: boolean;
  authorName: string | null;
  votes: number | null;
  winner: boolean;
}

export interface Gift {
  playerName: string;
  sips: number;
}

export interface Award {
  winnerId: string;
  winnerName: string;
  sips: number;
  maxPerPlayer: number;
  gifts: Gift[];
}

export type ChallengeKind = 'TAKE' | 'GIVE' | 'LUCK' | 'BAD_LUCK';

export interface WheelTurn {
  spinnerId: string;
  spinnerName: string;
  challenge: { kind: ChallengeKind; rounds: number; text: string } | null;
  targetName: string | null;
}

/** Valeur envoyée par le serveur pour un défi valable toute la partie. */
export const WHOLE_GAME = 999;

export interface ActiveChallenge {
  playerId: string;
  playerName: string;
  kind: ChallengeKind;
  text: string;
  roundsLeft: number;
}

export interface RoundImage {
  url: string;
  credit: string;
  creditUrl: string;
}

export interface Room {
  version: number;
  code: string;
  phase: Phase;
  round: number;
  remainingMs: number | null;
  settings: GameSettings;
  myId: string;
  hostId: string;
  players: Player[];
  image: RoundImage | null;
  myAnswer: string | null;
  myVote: string | null;
  answers: Answer[];
  awards: Award[];
  flops: Gift[];
  wheel: WheelTurn | null;
  activeChallenges: ActiveChallenge[];
}

export interface PlayerSession {
  code: string;
  playerId: string;
  token: string;
}

export function sipsLabel(count: number, level: Level): string {
  const s = count > 1 ? 's' : '';
  return level === 'SOBER' ? `${count} point${s} de honte` : `${count} gorgée${s}`;
}
