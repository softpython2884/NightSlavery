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

## P7 — Sceptre (2 joueurs, A possède B)
- [ ] Clic droit sur B avec le **Sceptre** → panneau « Gestion : B » : état, distance, usure des fers.
- [ ] Chaque toggle (Boulet/Armes/Épée/Enchaîné) répond et l'écran se rafraîchit ; -50/+50 change la distance max.
- [ ] « Ancre ici » en étant debout SUR une magnétite → ancre posée ; sinon message d'erreur.
- [ ] « Fouiller l'inventaire » → coffre 9×4 avec l'inventaire de B.
- [ ] « LIBÉRER » → B libre, armure forcée retirée.
- [ ] Maj+clic droit dans le vide → **tableau de bord** listant tous tes captifs (● en ligne / ○ hors ligne).

## P8 — Prison & déconnexion (2 joueurs)
- [ ] **Chaînes de prisonnier** sur un joueur K.O. → emprisonné direct (pas d'armure cuivre), clé reçue.
- [ ] Le prisonnier ne peut RIEN faire (ni bloc, ni item, ni attaque).
- [ ] Écran pause du prisonnier : le bouton « Se déconnecter » est grisé « Vous êtes emprisonné… ».
- [ ] S'il se déconnecte quand même (alt+F4) : à la reconnexion → Faim + Fatigue + Lenteur ~90 s + message.

## P9 — Évasion & objectifs (en tant qu'esclave)
- [ ] **Lime d'évasion** maintenue clic droit : animation de brossage 20 s → « Fers limés : X/100 » ; plus rapide la nuit.
- [ ] À 100 : son de chaîne brisée, libéré, le propriétaire reçoit « …s'est ÉCHAPPÉ ! ».
- [ ] OP : `/slave objective add <esclave> break minecraft:oak_log 10` → l'esclave casse 10 bûches → messages de progression → « Objectif accompli » → à 100 de liberté : **AFFRANCHI**.
- [ ] `/slave info <esclave>` montre le détail des objectifs.

## Bloc B — Villageois (`/slave debug villager worker|guard|prisoner` convertit le plus proche)
- [ ] **Garde** : convertir en `guard` ; clic droit avec armure/épée/arc → équipé ; sceptre → panneau (mode, waypoints) ; ajouter 2 waypoints → patrouille ; zombie proche en mode « mobs » → l'attaque ; arc → tire des flèches ; ne frappe jamais le proprio.
- [ ] **Prisonnier** : convertir en `prisoner` ; il tourne en rond ; sceptre → panneau (mode patates/avis + coffre de sortie) ; poser un coffre, le définir, attendre → patates ou avis de recherche apparaissent ; l'avis monte de niveau avec le temps.
- [ ] **Ouvrier** : convertir en `worker` ; sceptre → panneau ; se mettre sur une magnétite → « Ancre ici » ; régler le rayon ; choisir CULTIVER près d'un champ de blé mûr → récolte + replante ; COUPER près d'arbres → abat les troncs ; MINER près de minerais exposés → les casse ; définir coffre de dépôt → y range sa récolte ; énergie baisse → va manger au coffre de ravitaillement (mettre du pain dedans) ; sort de la zone → revient à l'ancre.

## P15 — Marché
- [ ] Crafter/poser le **Marché d'esclaves** ; clic droit → menu ; mettre des avis de recherche → « Revendre » → émeraudes selon niveau ; mettre une clé d'un villageois captif proche → « Vendre » → émeraudes + le villageois disparaît.

## P20 — Recettes
- [ ] Vérifier dans le livre de recettes / table de craft que tous les objets se craftent (clé, sceptre, matraque, chaînes ×3, fers, lime, cage, magnétite, marché).
