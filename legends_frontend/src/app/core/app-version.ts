const BUILD = /main-[\w-]+\.js/;

/**
 * Recharge la page si le serveur propose une version plus récente du jeu.
 * Appelé après une coupure, donc notamment après un redémarrage du serveur.
 */
export async function reloadIfOutdated(): Promise<boolean> {
  const current = BUILD.exec(document.documentElement.innerHTML)?.[0];
  if (!current) {
    return false; // Serveur de développement : Vite recharge la page lui-même.
  }
  try {
    const response = await fetch('/index.html', { cache: 'no-store' });
    const latest = response.ok ? BUILD.exec(await response.text())?.[0] : undefined;
    if (latest && latest !== current) {
      location.reload();
      return true;
    }
  } catch {
    // Serveur injoignable : on réessaiera à la prochaine tentative de connexion.
  }
  return false;
}
