import { Component, computed, effect, inject, input, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { PlayerStorage } from '../../core/player-storage';
import { keepScreenOn } from '../../core/wake-lock';
import { RoomStore } from './data/room-store';
import { Challenges } from './ui/challenges';
import { Lobby } from './ui/lobby';
import { Photo } from './ui/photo';
import { Podium } from './ui/podium';
import { Results } from './ui/results';
import { Voting } from './ui/voting';
import { Wheel } from './ui/wheel';
import { Writing } from './ui/writing';

@Component({
  selector: 'app-room',
  imports: [Challenges, Lobby, Photo, Podium, Results, Voting, Wheel, Writing],
  providers: [RoomStore],
  templateUrl: './room.html',
  styleUrl: './room.scss',
})
export class RoomPage implements OnInit {
  protected readonly store = inject(RoomStore);
  private readonly router = inject(Router);

  readonly code = input.required<string>();
  protected readonly name = signal(inject(PlayerStorage).name);
  protected readonly confirmLeave = signal(false);

  protected readonly inRound = computed(
    () => this.showPhoto() || this.store.room()?.phase === 'WHEEL',
  );

  protected readonly showPhoto = computed(() => {
    const phase = this.store.room()?.phase;
    return phase === 'WRITING' || phase === 'VOTING' || phase === 'RESULTS';
  });

  protected readonly doneCount = computed(
    () => this.store.room()?.players.filter((player) => player.done).length ?? 0,
  );

  protected readonly waitingFor = computed(
    () =>
      this.store
        .room()
        ?.players.filter((player) => !player.done)
        .map((player) => player.name)
        .join(', ') ?? '',
  );

  protected readonly waiting = computed(() => {
    const phase = this.store.room()?.phase;
    return phase === 'WRITING' || phase === 'VOTING';
  });

  constructor() {
    keepScreenOn();
    effect((onCleanup) => {
      if (this.confirmLeave()) {
        const timer = setTimeout(() => this.confirmLeave.set(false), 3000);
        onCleanup(() => clearTimeout(timer));
      }
    });
  }

  ngOnInit(): void {
    this.store.open(this.code());
  }

  protected join(event: Event): void {
    event.preventDefault();
    void this.store.join(this.name().trim());
  }

  /** Deux appuis pour quitter : un seul partirait trop vite en soirée. */
  protected async leave(): Promise<void> {
    if (!this.confirmLeave()) {
      this.confirmLeave.set(true);
      return;
    }
    await this.store.leave();
    await this.router.navigate(['/']);
  }

  protected goHome(): void {
    void this.router.navigate(['/']);
  }
}
