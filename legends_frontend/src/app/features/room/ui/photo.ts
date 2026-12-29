import { Component, computed, input, linkedSignal } from '@angular/core';
import { RoundImage } from '../data/room.model';

@Component({
  selector: 'app-photo',
  templateUrl: './photo.html',
  styleUrl: './photo.scss',
})
export class Photo {
  readonly image = input.required<RoundImage>();
  readonly compact = input(false);
  /** Chaque mise à jour du salon recrée l'objet image : seule l'URL dit si la photo a changé. */
  private readonly url = computed(() => this.image().url);
  protected readonly state = linkedSignal<string, 'loading' | 'ready' | 'failed'>({
    source: this.url,
    computation: () => 'loading',
  });
}
