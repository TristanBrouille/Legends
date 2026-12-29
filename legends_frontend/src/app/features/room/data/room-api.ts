import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GameSettings, PlayerSession, Room } from './room.model';

@Service()
export class RoomApi {
  private readonly http = inject(HttpClient);

  create(name: string): Promise<PlayerSession> {
    return firstValueFrom(this.http.post<PlayerSession>('/api/rooms', { name }));
  }

  join(code: string, name: string): Promise<PlayerSession> {
    return firstValueFrom(this.http.post<PlayerSession>(`${this.url(code)}/players`, { name }));
  }

  view(code: string, token: string): Promise<Room> {
    return firstValueFrom(this.http.get<Room>(this.url(code), this.auth(token)));
  }

  events(code: string, token: string): EventSource {
    return new EventSource(`${this.url(code)}/events?token=${encodeURIComponent(token)}`);
  }

  post(
    code: string,
    token: string,
    stage: string,
    action: string,
    body: unknown = null,
  ): Promise<void> {
    return firstValueFrom(
      this.http.post<void>(`${this.url(code)}/${action}`, body, {
        headers: { 'X-Player-Token': token, 'X-Stage': stage },
      }),
    );
  }

  saveSettings(code: string, token: string, settings: GameSettings): Promise<void> {
    return firstValueFrom(
      this.http.put<void>(`${this.url(code)}/settings`, settings, this.auth(token)),
    );
  }

  leave(code: string, token: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${this.url(code)}/me`, this.auth(token)));
  }

  kick(code: string, token: string, playerId: string): Promise<void> {
    return firstValueFrom(
      this.http.delete<void>(`${this.url(code)}/players/${playerId}`, this.auth(token)),
    );
  }

  private url(code: string): string {
    return `/api/rooms/${encodeURIComponent(code)}`;
  }

  private auth(token: string) {
    return { headers: { 'X-Player-Token': token } };
  }
}
