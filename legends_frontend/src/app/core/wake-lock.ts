import { DestroyRef, inject } from '@angular/core';

/** Empêche l'écran de s'éteindre pendant la partie (HTTPS uniquement, sinon sans effet). */
export function keepScreenOn(): void {
  let lock: WakeLockSentinel | undefined;
  let destroyed = false;
  const request = async () => {
    if (document.visibilityState !== 'visible' || !('wakeLock' in navigator)) {
      return;
    }
    try {
      lock = await navigator.wakeLock.request('screen');
      if (destroyed) {
        await lock.release();
      }
    } catch {
      // Refusé par le téléphone (batterie faible) : l'écran s'éteindra normalement.
    }
  };
  const listener = () => void request();
  document.addEventListener('visibilitychange', listener);
  void request();
  inject(DestroyRef).onDestroy(() => {
    destroyed = true;
    document.removeEventListener('visibilitychange', listener);
    void lock?.release();
  });
}
