import { Component, computed, input, output } from '@angular/core';
import { Level, Player, sipsLabel } from '../data/room.model';

@Component({
  selector: 'app-podium',
  templateUrl: './podium.html',
  styleUrl: './podium.scss',
})
export class Podium {
  readonly players = input.required<Player[]>();
  readonly level = input.required<Level>();
  readonly isHost = input.required<boolean>();
  readonly busy = input.required<boolean>();
  readonly restart = output<void>();

  protected readonly ranking = computed(() => {
    const players = this.players();
    return [...players]
      .sort((a, b) => b.wins - a.wins || a.name.localeCompare(b.name, 'fr'))
      .map((player) => ({
        ...player,
        rank: 1 + players.filter((other) => other.wins > player.wins).length,
        detail:
          this.level() === 'SOBER'
            ? sipsLabel(player.sipsTaken, 'SOBER')
            : `${sipsLabel(player.sipsGiven, this.level())} ${player.sipsGiven > 1 ? 'distribuées' : 'distribuée'}`,
      }));
  });

  /** Sans alcool : la honte accumulée se paie à la fin. */
  protected readonly shamed = computed(() => {
    const most = Math.max(0, ...this.players().map((player) => player.sipsTaken));
    return this.level() === 'SOBER' && most > 0
      ? this.players()
          .filter((player) => player.sipsTaken === most)
          .map((player) => player.name)
          .join(' et ')
      : '';
  });

  protected readonly title = computed(() => {
    const champions = this.ranking().filter((player) => player.rank === 1 && player.wins > 0);
    if (champions.length === 0) {
      return 'Partie terminée';
    }
    const names = champions.map((player) => player.name).join(' et ');
    return champions.length === 1 ? `${names}, la légende` : `${names}, les légendes`;
  });
}
