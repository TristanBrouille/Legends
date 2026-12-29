import { Service } from '@angular/core';

/** Mémorise le pseudo et les jetons de salon, pour revenir en jeu après un rechargement. */
@Service()
export class PlayerStorage {
  get name(): string {
    return this.read('legends.name') ?? '';
  }

  set name(value: string) {
    this.write('legends.name', value);
  }

  token(code: string): string | null {
    return this.read(`legends.room.${code}`);
  }

  saveToken(code: string, token: string): void {
    this.write(`legends.room.${code}`, token);
  }

  forgetToken(code: string): void {
    try {
      localStorage.removeItem(`legends.room.${code}`);
    } catch {
      // Stockage indisponible (navigation privée) : rien à oublier.
    }
  }

  private read(key: string): string | null {
    try {
      return localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  private write(key: string, value: string): void {
    try {
      localStorage.setItem(key, value);
    } catch {
      // Stockage indisponible : on joue quand même, sans reprise après rechargement.
    }
  }
}
