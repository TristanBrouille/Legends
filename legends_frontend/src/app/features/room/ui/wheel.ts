import { Component, computed, effect, input, output, signal } from '@angular/core';
import { ChallengeKind, Room, WheelTurn, WHOLE_GAME } from '../data/room.model';

const KINDS: { kind: ChallengeKind; label: string }[] = [
  { kind: 'TAKE', label: 'À prendre' },
  { kind: 'LUCK', label: 'Chance' },
  { kind: 'GIVE', label: 'À donner' },
  { kind: 'BAD_LUCK', label: 'Malchance' },
];
const SLICES = 12;
const SLICE_ANGLE = 360 / SLICES;
const FULL_TURNS = 5;
/** Même durée que la transition de wheel.scss. */
const SPIN_MS = 3800;

@Component({
  selector: 'app-wheel',
  templateUrl: './wheel.html',
  styleUrl: './wheel.scss',
})
export class Wheel {
  readonly turn = input.required<WheelTurn>();
  readonly room = input.required<Room>();
  readonly isHost = input.required<boolean>();
  readonly busy = input.required<boolean>();
  readonly spin = output<void>();
  readonly give = output<string>();
  readonly next = output<void>();
  readonly finish = output<void>();

  protected readonly slices = Array.from({ length: SLICES }, (_, index) => ({
    ...KINDS[index % KINDS.length],
    index,
    path: slicePath(),
    transform: `rotate(${index * SLICE_ANGLE})`,
  }));

  /** Vrai quand la roue s'est arrêtée : la carte peut se dévoiler. */
  protected readonly landed = signal(false);
  private sawItIdle = false;

  private readonly kind = computed(() => this.turn().challenge?.kind ?? null);

  /** Dépend seulement de l'état du salon : la roue s'arrête au même endroit sur tous les téléphones. */
  protected readonly rotation = computed(() => {
    const kind = this.kind();
    if (!kind) {
      return 'rotate(0deg)';
    }
    const slice = KINDS.findIndex((k) => k.kind === kind) + KINDS.length * (this.room().round % 3);
    return `rotate(${FULL_TURNS * 360 - (slice + 0.5) * SLICE_ANGLE}deg)`;
  });

  protected readonly duration = computed(() => {
    const rounds = this.turn().challenge?.rounds ?? 0;
    if (rounds === 0) {
      return 'Tout de suite';
    }
    if (rounds === WHOLE_GAME) {
      return "Jusqu'à la fin de la partie";
    }
    return rounds > 1 ? `Pendant ${rounds} manches` : 'Pendant une manche';
  });

  protected readonly mine = computed(() => this.turn().spinnerId === this.room().myId);

  protected readonly title = computed(() => {
    const { spinnerName, targetName } = this.turn();
    if (!this.landed()) {
      return this.mine() ? 'La roue est à toi' : `La roue est à ${spinnerName}`;
    }
    switch (this.kind()) {
      case 'TAKE':
        return `Défi pour ${spinnerName}`;
      case 'GIVE':
        return targetName ? `Défi pour ${targetName}` : `${spinnerName} donne un défi`;
      case 'LUCK':
        return `Chance pour ${spinnerName}`;
      default:
        return `Malchance pour ${spinnerName}`;
    }
  });

  protected readonly targets = computed(() =>
    this.mine() && this.landed() && this.kind() === 'GIVE' && !this.turn().targetName
      ? this.room().players.filter((player) => player.id !== this.room().myId)
      : [],
  );

  protected readonly isLast = computed(() => this.room().round >= this.room().settings.rounds);

  constructor() {
    effect((onCleanup) => {
      if (!this.kind()) {
        this.sawItIdle = true;
        this.landed.set(false);
        return;
      }
      const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
      if (!this.sawItIdle || still) {
        this.landed.set(true);
        return;
      }
      const timer = setTimeout(() => this.landed.set(true), SPIN_MS);
      onCleanup(() => clearTimeout(timer));
    });
  }
}

function slicePath(): string {
  const angle = (SLICE_ANGLE * Math.PI) / 180;
  const x = (100 * Math.sin(angle)).toFixed(2);
  const y = (-100 * Math.cos(angle)).toFixed(2);
  return `M0 0V-100A100 100 0 0 1 ${x} ${y}Z`;
}
