import { Component, computed, input, output, signal } from '@angular/core';
import { GameSettings, Level, Room } from '../data/room.model';
import { QrCode } from './qr-code';

const MIN_PLAYERS = 3;

type NumberSetting = Exclude<keyof GameSettings, 'level'>;

@Component({
  selector: 'app-lobby',
  imports: [QrCode],
  templateUrl: './lobby.html',
  styleUrl: './lobby.scss',
})
export class Lobby {
  readonly room = input.required<Room>();
  readonly isHost = input.required<boolean>();
  readonly busy = input.required<boolean>();
  readonly settingsChange = output<GameSettings>();
  readonly kick = output<string>();
  readonly start = output<void>();

  protected readonly link = computed(() => `${location.origin}/s/${this.room().code}`);
  protected readonly missing = computed(() =>
    Math.max(0, MIN_PLAYERS - this.room().players.length),
  );
  protected readonly copied = signal(false);

  protected readonly fields: {
    key: NumberSetting;
    label: string;
    options: number[];
    unit: string;
  }[] = [
    { key: 'rounds', label: 'Manches', options: [3, 5, 10, 15, 20], unit: '' },
    {
      key: 'writingSeconds',
      label: "Temps d'écriture",
      options: [30, 45, 60, 90, 120],
      unit: ' s',
    },
    { key: 'votingSeconds', label: 'Temps de vote', options: [20, 30, 45, 60, 90], unit: ' s' },
  ];

  protected readonly levels: { level: Level; name: string; summary: string }[] = [
    {
      level: 'SOBER',
      name: 'Sans alcool',
      summary: 'On distribue des points de honte. Qui en a le plus à la fin fait un gage.',
    },
    { level: 'CHILL', name: 'Tranquille', summary: 'Un bide coûte 1 gorgée.' },
    {
      level: 'HARD',
      name: 'Costaud',
      summary:
        'Un bide coûte 2 gorgées, les défis comptent double. Prévoyez de l’eau sur la table.',
    },
  ];

  protected chooseLevel(level: Level): void {
    this.settingsChange.emit({ ...this.room().settings, level });
  }

  protected change(key: NumberSetting, value: string): void {
    this.settingsChange.emit({ ...this.room().settings, [key]: Number(value) });
  }

  protected async share(): Promise<void> {
    try {
      if (navigator.share) {
        await navigator.share({ title: 'Legends', url: this.link() });
      } else {
        await navigator.clipboard.writeText(this.link());
        this.copied.set(true);
      }
    } catch {
      // Partage annulé ou indisponible sans HTTPS : le QR code et le code restent affichés.
    }
  }
}
