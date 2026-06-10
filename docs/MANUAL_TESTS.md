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

*(les sections suivantes seront ajoutées au fil des phases)*
