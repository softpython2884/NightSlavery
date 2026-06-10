# SlaveMC — Tests manuels à faire par l'utilisateur

Tout ce qui exige un client graphique, du multijoueur réel ou un jugement visuel. L'agent coche ses vérifs automatiques (build + serveur headless) dans [`PROGRESS.md`](PROGRESS.md) ; **toi**, tu valides ici. Note ce qui cloche, l'agent corrigera.

Format : `[ ]` à tester · `[x]` validé · `[!]` bug constaté (décris-le en dessous).

## P1 — Items de base
- [ ] Lancer le client (`gradlew runClient`), mode créatif : l'onglet **SlaveMC** existe (icône sceptre).
- [ ] La **Clé de l'esclave**, le **Sceptre d'esclavagiste** et la **Matraque** y sont, noms FR corrects, textures lisibles (clé cuivre / sceptre à gemme rouge / matraque bois).

## P2 — État captif (solo suffisant)
- [ ] `/slave info` (sur soi) affiche l'état FREE par défaut.
- [ ] OP : `/slave debug enslave <toi-même>` puis `/slave info` → ENSLAVED + propriétaire ; `/slave list` te liste ; quitter/recharger le monde → l'état persiste ; `/slave debug free` → FREE.
- [ ] `/gamerule slavemc:cage_capture_seconds` répond 45 et est modifiable.

## P3 — K.O. (2 joueurs requis, ou un 2e compte)
- [ ] Frapper un joueur ≤3 cœurs avec la **Matraque** → il tombe allongé (pose nage), overlay rouge « VOUS ÊTES À TERRE » + compte à rebours chez lui.
- [ ] Une fois le délai passé, **[Saut]** le relève ; sinon relevage auto à ~15 s.
- [ ] Coup létal (épée) sur un joueur → il tombe K.O. au lieu de mourir (gamerule `slavemc:ko_on_lethal`).
- [ ] **Fouille** : clic droit MAIN VIDE sur le joueur à terre → coffre 9×4 avec son inventaire ; on peut prendre/poser ; le menu se ferme si la cible se relève ou si tu t'éloignes ; `gamerule slavemc:allow_ko_looting false` la désactive.
- [ ] Un joueur K.O. ne peut ni bouger, ni frapper, ni utiliser d'items.

## P4 — Capture complète (2 joueurs)
- [ ] Joueur B à ≤3 cœurs → matraque → K.O. → clic droit avec **Chaînes d'esclave** → message « enchaîné ».
- [ ] Pousser B contre des blocs de **Cage** : compte à rebours 45 s en barre d'action (des deux côtés) ; s'il s'éloigne, ça repart de zéro ; Fatigue de minage 2 min en cage.
- [ ] À 0 : **bruit d'enclume**, B reçoit plastron+jambières cuivre (maudits, incassables) + **Fers d'esclave** aux pieds, SON armure d'origine revient dans son inventaire, A reçoit la **Clé de l'esclave : B**.
- [ ] B a Lenteur permanente (boulet) ; il peut casser/poser des blocs (esclave non enchaîné) mais PAS attaquer avec une arme.
- [ ] Test rapide solo : `/slave debug enslave <toi>` fait tout d'un coup.

## P5 — Verrou (en tant qu'esclave)
- [ ] Impossible de retirer plastron/jambières/fers dans l'inventaire (clic, shift-clic).
- [ ] Si un admin les supprime (`/clear`), ils **reviennent** en ~0,5 s.
- [ ] `slave flag <toi> epee true` → toute arme prise en main est confisquée (retour inventaire).
- [ ] Clé : A clic droit B avec la clé → B libéré (armure forcée disparaît). B vole la clé et clic droit dans le vide → **auto-libération**.

## P6 — Laisse & ancre (2-3 joueurs)
- [ ] A : **Chaîne en fer** clic droit sur son esclave B → B est traîné si A s'éloigne (>4 blocs), téléporté si très loin ; `/chaine` fait pareil.
- [ ] Avec 2 esclaves enchaînés : **file indienne** (le 2e suit le 1er).
- [ ] Poser une **Magnétite**, `/slave anchor set B <x y z>` puis `/slave anchor radius B 10` : si B sort du rayon → téléporté au bloc avec le message « La magnétite vous rappelle… ».

*(les sections suivantes seront ajoutées au fil des phases)*
