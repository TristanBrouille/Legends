import { Component, computed, input } from '@angular/core';
import { ActiveChallenge, WHOLE_GAME } from '../data/room.model';

/** Rappel des défis en cours : sans lui, tout le monde les oublie au bout d'une manche. */
@Component({
  selector: 'app-challenges',
  templateUrl: './challenges.html',
  styleUrl: './challenges.scss',
})
export class Challenges {
  readonly challenges = input.required<ActiveChallenge[]>();
  readonly myId = input.required<string>();

  protected readonly rows = computed(() =>
    this.challenges()
      .map((challenge) => ({
        ...challenge,
        mine: challenge.playerId === this.myId(),
        left: this.left(challenge.roundsLeft),
      }))
      .sort((a, b) => Number(b.mine) - Number(a.mine)),
  );

  private left(rounds: number): string {
    if (rounds === WHOLE_GAME) {
      return 'toute la partie';
    }
    return rounds === 1 ? 'dernière manche' : `encore ${rounds} manches`;
  }
}
