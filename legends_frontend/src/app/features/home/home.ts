import { Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { PlayerStorage } from '../../core/player-storage';
import { problemMessage } from '../../core/problem';
import { RoomApi } from '../room/data/room-api';

@Component({
  selector: 'app-home',
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly api = inject(RoomApi);
  private readonly router = inject(Router);
  private readonly storage = inject(PlayerStorage);

  protected readonly name = signal(this.storage.name);
  protected readonly code = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly hasName = computed(() => this.name().trim().length > 0);
  protected readonly canJoin = computed(() => this.hasName() && this.code().length === 4);

  protected setCode(input: HTMLInputElement): void {
    this.code.set(input.value.toUpperCase().replace(/[^A-Z]/g, ''));
    input.value = this.code();
  }

  protected create(event: Event): Promise<void> {
    event.preventDefault();
    return this.enter(() => this.api.create(this.name()));
  }

  protected join(event: Event): Promise<void> {
    event.preventDefault();
    if (this.storage.token(this.code())) {
      return this.router.navigate(['/s', this.code()]).then(() => undefined);
    }
    return this.enter(() => this.api.join(this.code(), this.name()));
  }

  private async enter(request: () => ReturnType<RoomApi['create']>): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      const session = await request();
      this.storage.name = this.name().trim();
      this.storage.saveToken(session.code, session.token);
      await this.router.navigate(['/s', session.code]);
    } catch (error) {
      this.error.set(problemMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}
