import { Component, computed, effect, input, linkedSignal, output, signal } from '@angular/core';

@Component({
  selector: 'app-writing',
  templateUrl: './writing.html',
  styleUrl: './writing.scss',
})
export class Writing {
  readonly sent = input.required<string | null>();
  readonly remaining = input.required<number | null>();
  readonly busy = input.required<boolean>();
  readonly answer = output<string>();

  protected readonly maxLength = 160;
  protected readonly draft = signal('');
  protected readonly editing = linkedSignal(() => this.sent() === null);
  protected readonly empty = computed(() => this.draft().trim().length === 0);
  private autoSent = false;

  constructor() {
    // Au dernier moment, on envoie le brouillon plutôt que de le perdre.
    effect(() => {
      if (this.remaining() === 0 && !this.autoSent && this.editing() && !this.empty()) {
        this.autoSent = true;
        this.answer.emit(this.draft().trim());
      }
    });
  }

  protected submit(event: Event): void {
    event.preventDefault();
    const text = this.draft().trim();
    if (text === this.sent()) {
      this.editing.set(false);
    } else {
      this.answer.emit(text);
    }
  }
}
