import { Component, input, output } from '@angular/core';
import { Answer } from '../data/room.model';

@Component({
  selector: 'app-voting',
  templateUrl: './voting.html',
  styleUrl: './voting.scss',
})
export class Voting {
  readonly answers = input.required<Answer[]>();
  readonly myVote = input.required<string | null>();
  readonly busy = input.required<boolean>();
  readonly vote = output<string>();
}
