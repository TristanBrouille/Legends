# Legends, le jeu de soirée

Une image s'affiche sur tous les téléphones, chacun écrit la légende la plus marrante, tout le monde vote
anonymement. Le gagnant distribue des gorgées.

- `legends` : serveur Spring Boot 4.2 (règles, salons, temps réel). Il sert aussi le site.
- `legends_frontend` : interface Angular 22.

## Jouer à la maison (même Wi-Fi)

1. La première fois après un `git clone`, compiler le site (Node 22 ou plus) :

   ```powershell
   cd legends_frontend
   npm install
   npm run build
   cd ..
   ```

2. Lancer le serveur, dans PowerShell (JDK 21 ou plus, le 27 convient) :

   ```powershell
   cd legends
   .\mvnw.cmd spring-boot:run
   ```

3. Trouver l'adresse IP du PC avec `ipconfig` (ligne « Adresse IPv4 », par exemple 192.168.1.20).
4. Ouvrir `http://192.168.1.20:8080` **sur le PC ou un téléphone**, créer un salon, et faire scanner le QR code.

Il faut créer le salon avec l'adresse IP, pas avec `localhost` : le QR code reprend l'adresse de la page.
Si les téléphones n'accèdent pas au site, autoriser Java dans le pare-feu Windows pour les réseaux privés.

## Mettre en ligne (Render, gratuit)

Le `Dockerfile` construit le site et le serveur en une seule image. Sur https://dashboard.render.com : New > Web Service,
choisir ce dépôt, Language « Docker », région Frankfurt, Instance Type « Free ». Chaque `git push` redéploie le jeu.

La machine gratuite s'endort après 15 minutes sans visite : ouvrir le site une ou deux minutes avant de jouer. Éviter de
pousser du code pendant une partie, les salons sont en mémoire.

## Images

Les images sont les modèles de mèmes vierges les plus populaires d'Imgflip, sans clé ni inscription. Le PC a besoin
d'Internet. Si Imgflip ne répond pas, des photos au hasard de Lorem Picsum prennent le relais.

Pour bannir un modèle, ajouter son nom (affiché sous l'image) à la liste `EXCLUDED` de `OnlineImageBank.java`.

## Règles

- 3 à 16 joueurs. On ne vote pas pour soi.
- Pas de chrono : la manche avance quand tout le monde a répondu ou voté, ou quand l'hôte appuie sur « Passer à la suite ».
- **Bide** : aucun vote reçu, ou pas de légende envoyée. 1 gorgée (2 en Costaud).
- **Victoire** : le gagnant distribue. Son palier monte à chaque victoire (Tranquille 1 à 4, Costaud 2 à 6), puis il est
  multiplié par la taille du groupe : ×1 jusqu'à 4 joueurs, ×2 jusqu'à 8, ×3 jusqu'à 12, ×4 jusqu'à 16.
- Égalité : on divise par le nombre de gagnants, arrondi à l'entier supérieur.
- Un gagnant ne peut pas donner plus de 3 gorgées à la même personne (5 en Costaud), sauf si c'est impossible autrement.
- **Sans alcool** : mêmes règles avec des points de honte. Qui en a le plus à la fin fait un gage.

Tous ces chiffres sont dans `Level.java` et `SipRule.java`, le déroulement d'une partie dans `Room.java`.

## Roue des défis

Après chaque vote, une personne tirée au hasard lance la roue : défi à prendre, défi à donner, chance ou malchance.
Tout le monde y passe avant un deuxième tour, et une carte ne revient pas avant que toutes soient sorties.
Les défis qui durent restent affichés sur tous les téléphones avec le nombre de manches restantes.

Les 120 cartes sont dans `legends/src/main/resources/defis.txt` (mode d'emploi en haut du fichier). Relancer le serveur
après une modification.

## Développer

Le site compilé va dans `legends/src/main/resources/static`, qui n'est pas versionné. Après une modification du front :

```powershell
cd legends_frontend
npm install
npm run build     # recompile le site dans le serveur
npm start         # ou : développement sur http://localhost:4200, serveur Spring lancé à côté
```

Tests des règles : `.\mvnw.cmd test` dans `legends`.

## Limites actuelles

Les salons sont en mémoire : ils disparaissent si le serveur redémarre, et une seule instance doit tourner.
