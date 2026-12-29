import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', loadComponent: () => import('./features/home/home').then((m) => m.Home) },
  { path: 's/:code', loadComponent: () => import('./features/room/room').then((m) => m.RoomPage) },
  { path: '**', redirectTo: '' },
];
