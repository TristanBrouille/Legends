import { Component, computed, input, output, signal } from '@angular/core';
import { Room, sipsLabel } from '../data/room.model';

@Component({
  selector: 'app-results',
  templateUrl: './results.html',
  styleUrl: './results.scss',
})
export class Results {
  readonly room = input.required<Room>();
  readonly isHost = input.required<boolean>();
  readonly busy = input.required<boolean>();
  readonly distribute = output<Record<string, number>>();
  readonly next = output<void>();
  readonly finish = output<void>();

  private readonly given = signal<Record<string, number>>({});

  private readonly level = computed(() => this.room().settings.level);
  protected readonly sober = computed(() => this.level() === 'SOBER');

  protected readonly flops = computed(() => {
    const flops = this.room().flops;
    return flops.length
      ? {
          names: flops.map((flop) => flop.playerName).join(', '),
          each: sipsLabel(flops[0].sips, this.level()) + (flops.length > 1 ? ' chacun' : ''),
        }
      : null;
  });

  protected readonly title = computed(() => {
    const names = this.room().awards.map((award) => award.winnerName);
    if (names.length === 0) {
      return 'Personne ne gagne';
    }
    return names.length === 1 ? `${names[0]} gagne` : `Égalité : ${names.join(', ')}`;
  });

  protected readonly ranking = computed(() =>
    [...this.room().answers].sort((a, b) => (b.votes ?? 0) - (a.votes ?? 0)),
  );

  protected readonly awards = computed(() =>
    this.room().awards.map((award) => ({
      id: award.winnerId,
      name: award.winnerName,
      label: sipsLabel(award.sips, this.level()),
      gifts: award.gifts.map((gift) => `${gift.playerName} (${gift.sips})`).join(', '),
    })),
  );

  /** Gorgées qu'il me reste à attribuer, ou null si je n'ai rien à distribuer. */
  protected readonly toGive = computed(() => {
    const room = this.room();
    const mine = room.awards.find((award) => award.winnerId === room.myId);
    if (!mine || mine.gifts.length > 0) {
      return null;
    }
    const used = Object.values(this.given()).reduce((sum, sips) => sum + sips, 0);
    return {
      total: mine.sips,
      totalLabel: sipsLabel(mine.sips, this.level()),
      left: mine.sips - used,
      max: mine.maxPerPlayer,
    };
  });

  protected readonly targets = computed(() => {
    const room = this.room();
    return room.players
      .filter((player) => player.id !== room.myId)
      .map((player) => ({ id: player.id, name: player.name, sips: this.given()[player.id] ?? 0 }));
  });

  protected readonly isLast = computed(() => this.room().round >= this.room().settings.rounds);

  protected add(playerId: string, change: number): void {
    this.given.update((given) => ({ ...given, [playerId]: (given[playerId] ?? 0) + change }));
  }

  protected send(): void {
    const present = new Set(this.room().players.map((player) => player.id));
    const gifts = Object.entries(this.given()).filter(([id, sips]) => sips > 0 && present.has(id));
    this.distribute.emit(Object.fromEntries(gifts));
  }

  protected reset(): void {
    this.given.set({});
  }
}
