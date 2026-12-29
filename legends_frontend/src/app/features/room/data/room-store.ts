import { HttpErrorResponse } from '@angular/common/http';
import { computed, effect, inject, Injectable, OnDestroy, signal } from '@angular/core';
import { reloadIfOutdated } from '../../../core/app-version';
import { PlayerStorage } from '../../../core/player-storage';
import { problemMessage } from '../../../core/problem';
import { RoomApi } from './room-api';
import { GameSettings, Phase, Room } from './room.model';

const RETRY_MS = 1500;
const ERROR_MS = 5000;
/** Un hébergement gratuit endort le serveur après 15 minutes sans requête, et le salon serait perdu. */
const KEEP_ALIVE_MS = 5 * 60_000;

/** Étapes où chaque action a un sens. */
const PHASES = {
  next: ['LOBBY', 'WHEEL'],
  answer: ['WRITING'],
  image: ['WRITING'],
  vote: ['VOTING'],
  skip: ['WRITING', 'VOTING'],
  distribution: ['RESULTS'],
  wheel: ['RESULTS'],
  'wheel/spin': ['WHEEL'],
  'wheel/target': ['WHEEL'],
  finish: ['RESULTS', 'WHEEL'],
  restart: ['FINISHED'],
} satisfies Record<string, Phase[]>;

export type RoomAction = keyof typeof PHASES;

/** État du salon côté téléphone. Fourni par la page du salon : il vit et meurt avec elle. */
@Injectable()
export class RoomStore implements OnDestroy {
  private readonly api = inject(RoomApi);
  private readonly storage = inject(PlayerStorage);

  private code = '';
  private token: string | null = null;
  private source: EventSource | null = null;
  private retry: ReturnType<typeof setTimeout> | undefined;
  private readonly clock = setInterval(() => this.now.set(performance.now()), 250);
  private readonly keepAlive = setInterval(() => this.ping(), KEEP_ALIVE_MS);
  private readonly now = signal(performance.now());
  private readonly deadline = signal<number | null>(null);

  private readonly _room = signal<Room | null>(null);
  readonly room = this._room.asReadonly();
  /** Vrai quand il faut demander un pseudo avant d'entrer. */
  readonly needsName = signal(false);
  readonly online = signal(true);
  readonly busy = signal(false);
  readonly error = signal('');

  readonly isHost = computed(() => {
    const room = this.room();
    return !!room && room.myId === room.hostId;
  });

  readonly remainingSeconds = computed(() => {
    const deadline = this.deadline();
    return deadline === null ? null : Math.max(0, Math.ceil((deadline - this.now()) / 1000));
  });

  private readonly onVisible = () => {
    if (document.visibilityState === 'visible' && this.token) {
      this.listen();
    }
  };

  constructor() {
    document.addEventListener('visibilitychange', this.onVisible);
    effect((onCleanup) => {
      if (this.error()) {
        const timer = setTimeout(() => this.error.set(''), ERROR_MS);
        onCleanup(() => clearTimeout(timer));
      }
    });
  }

  open(code: string): void {
    this.code = code.toUpperCase();
    this.token = this.storage.token(this.code);
    if (this.token) {
      this.listen();
    } else {
      this.needsName.set(true);
    }
  }

  async join(name: string): Promise<void> {
    await this.run(async () => {
      const session = await this.api.join(this.code, name);
      this.storage.name = name;
      this.storage.saveToken(session.code, session.token);
      this.token = session.token;
      this.needsName.set(false);
      this.listen();
    });
  }

  act(action: RoomAction, body?: unknown): Promise<void> {
    const room = this.room();
    const phases: Phase[] = PHASES[action];
    if (!room || !phases.includes(room.phase)) {
      // La suite vient d'arriver, l'écran n'a pas encore été redessiné : l'appui ne compte plus.
      return Promise.resolve();
    }
    // Étape affichée au moment de l'appui : le serveur ignore l'action si la partie a déjà avancé.
    const stage = `${room.phase}-${room.round}`;
    return this.run((token) => this.api.post(this.code, token, stage, action, body));
  }

  saveSettings(settings: GameSettings): Promise<void> {
    return this.run((token) => this.api.saveSettings(this.code, token, settings));
  }

  kick(playerId: string): Promise<void> {
    return this.run((token) => this.api.kick(this.code, token, playerId));
  }

  async leave(): Promise<void> {
    const token = this.token;
    this.forget();
    if (token) {
      // Si l'appel échoue, le joueur apparaîtra simplement comme déconnecté.
      await this.api.leave(this.code, token).catch(() => undefined);
    }
  }

  ngOnDestroy(): void {
    clearInterval(this.clock);
    clearInterval(this.keepAlive);
    clearTimeout(this.retry);
    this.source?.close();
    document.removeEventListener('visibilitychange', this.onVisible);
  }

  private async run(call: (token: string) => Promise<void>): Promise<void> {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set('');
    try {
      await call(this.token ?? '');
    } catch (error) {
      this.error.set(problemMessage(error));
    } finally {
      this.busy.set(false);
    }
  }

  private listen(): void {
    clearTimeout(this.retry);
    this.source?.close();
    if (!this.token) {
      return;
    }
    const source = this.api.events(this.code, this.token);
    this.source = source;
    source.onmessage = (event: MessageEvent<string>) => {
      this.online.set(true);
      this.receive(JSON.parse(event.data) as Room);
    };
    source.onerror = () => {
      source.close();
      if (this.source === source) {
        this.online.set(false);
        this.retry = setTimeout(() => void this.checkThenListen(), RETRY_MS);
      }
    };
  }

  /** EventSource ne dit pas pourquoi il échoue : on vérifie d'abord que le salon existe encore. */
  private async checkThenListen(): Promise<void> {
    const token = this.token;
    if (!token || (await reloadIfOutdated())) {
      return;
    }
    try {
      await this.api.view(this.code, token);
    } catch (error) {
      if (error instanceof HttpErrorResponse && (error.status === 403 || error.status === 404)) {
        this.forget();
        this.online.set(true);
        this.needsName.set(true);
        this.error.set(problemMessage(error));
        return;
      }
    }
    if (this.token === token) {
      this.listen();
    }
  }

  private receive(room: Room): void {
    const current = this._room();
    if (current && room.version < current.version) {
      return;
    }
    if (current && (current.phase !== room.phase || current.round !== room.round)) {
      this.error.set('');
      scrollTo({ top: 0 });
    }
    this.deadline.set(room.remainingMs === null ? null : performance.now() + room.remainingMs);
    this._room.set(room);
  }

  private ping(): void {
    if (this.token && this.room()) {
      this.api.view(this.code, this.token).catch(() => undefined);
    }
  }

  private forget(): void {
    clearTimeout(this.retry);
    this.source?.close();
    this.source = null;
    this.token = null;
    this.storage.forgetToken(this.code);
    this._room.set(null);
  }
}
