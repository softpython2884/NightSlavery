# SlaveMC — Design de jeu (le QUOI)

Spécification fonctionnelle de toutes les mécaniques. Source de vérité « gameplay ». Le détail technique d'implémentation est dans [`ARCHITECTURE.md`](ARCHITECTURE.md) et les docs `design/`.

---

## 1. Concepts de base

### Les 2 états (valables pour joueurs ET villageois)
- **Libre** (`FREE`) — pas captif.
- **Esclave** (`ENSLAVED`) — appartient à un propriétaire, **travaille**, porte le boulet, peut recevoir des objectifs.
- **Prisonnier** (`IMPRISONED`) — appartient à un propriétaire, **neutralisé** (ne peut rien faire), ne travaille pas ; sert à la détention / punition / primes.

### Les cibles
- **Joueur** — §2.
- **Villageois** — §3, avec 3 rôles : **ouvrier** (esclave), **prisonnier**, **garde** (embauché).

### Les 2 objets transversaux
- 🔑 **Clé de l'esclave** (`slave_key`) — **une par captif**, donnée au propriétaire au moment de la capture. Liée à un captif précis (UUID stocké dans un *data component*). Sert à **libérer** le captif. ⚠️ **Auto-libération activée** : si un captif récupère **sa** clé (volée, ramassée, droppée à sa mort), il peut se libérer tout seul → le propriétaire doit **garder la clé en lieu sûr** (tension volontaire, façon Kenshi). Empilable à 1.
- 🪄 **Sceptre d'esclave** (`slave_scepter`) — clic droit sur un captif (joueur ou villageois) → **menu de gestion individuel** ; shift + clic droit → **tableau de bord** listant tous tes captifs (joueurs + villageois) avec état, distance, progression. Gère aussi un **groupe** de captifs.

---

## 2. Côté JOUEUR

### 2.1 Capture (pipeline confirmé)
1. **Mise K.O.** — affaiblir/assommer la cible :
   - **Matraque** (`matraque`) : annule les dégâts létaux et déclenche l'état K.O. (capture intentionnelle).
   - **Interception létale** (gamerule `koOnLethal`, défaut ON) : tout coup qui *tuerait* le joueur le met K.O. au lieu de le tuer (la vie ne descend jamais à 0).
2. **K.O. (à terre)** — le joueur est à terre ~8 s (allongé, immobile, ne peut pas agir), puis peut se relever (touche), ou récupération auto au bout d'un plafond (~15 s).
   - **Fouille** : pendant le K.O., **un autre joueur peut ouvrir et fouiller l'inventaire** du joueur à terre (gamerule `allowKoLooting`, défaut ON, désactivable).
3. **Enchaînement** — clic des **chaînes d'esclave** (`slave_chains`) sur le joueur à terre → applique lenteur, items désactivés, marque « capture en cours ».
4. **Mise en cage** — il faut une **Cage** (`cage`) : le joueur enchaîné doit rester **dans la cage 45 s** (gamerule `cageCaptureSeconds`). Dans la cage : **Fatigue de minage 2 min**. S'il sort de la cage, le compteur de 45 s **se réinitialise**.
5. **Asservissement** (à la fin des 45 s) :
   - **Son d'enclume** (`ANVIL_LAND`).
   - L'**armure d'origine** du joueur est déplacée dans son inventaire (débordement au sol).
   - **Armure cuivre verrouillée** : plastron cuivre + jambières cuivre (**pas de casque**) + **fers aux pieds** (slot bottes = le **« boulet »**, donne **Lenteur permanente**). Chaque pièce : **Malédiction du lien éternel** (Binding Curse) + **incassable** (Unbreakable) + **auto-restauration** si retirée/détruite + marqueur interne.
   - **Épée bloquée** (optionnel, réglable par esclave).
   - Le **propriétaire reçoit la Clé de l'esclave** liée à ce captif.

### 2.2 Comportement de l'esclave joueur
- **Lenteur permanente** tant que le boulet (fers) est porté et `bouletOn`.
- **Items désactivés** s'il est activement enchaîné ; un esclave « au travail » (non enchaîné) peut utiliser des outils (pour accomplir des objectifs comme « couper du bois »), mais **armes interdites** si `weaponsAllowed = false`.
- Le **propriétaire peut fouiller l'inventaire** de l'esclave (GUI dédiée).
- **Suivre de force** : avec une **chaîne en fer / laisse** (`iron_chain`), l'esclave suit le propriétaire (traction par vélocité, téléportation si au-delà de la distance max). Plusieurs captifs forment une **file indienne** (chacun suit celui de devant). Commande **`/chaine`** pour attraper celui de devant.
- **Menu propriétaire** (via sceptre) : définir/changer l'**ancre magnétite**, régler la **distance max**, **boulet** on/off, **armes** on/off, **épée** on/off, **enchaîner à soi**, **emprisonner**, **libérer**, **ouvrir l'inventaire**, **ajouter/retirer un objectif**, téléporter à soi.

### 2.3 Évasion (la « lime »)
- **Lime d'évasion** (`escape_file`) — objet que l'esclave **utilise sur ses fers** (slot bottes, à la place des bottes cuivre).
- Chaque **activation dure 20 s** avec **animation** (item en cours d'utilisation) ; à la fin, augmente `escapeProgress` (et le component `ESCAPE_DAMAGE` 0→100 affiché en tooltip des fers).
- **Plus rapide la nuit** (gamerule `escapeNightMultiplier`).
- À **100 %** : les fers **se brisent** → l'esclave est **libéré** (état FREE, armure/malédictions retirées, propriétaire **notifié** « ton esclave s'est échappé ! »).
- L'utilisation est interrompue si l'esclave bouge trop / prend des dégâts / déséquipe.

### 2.4 Objectifs & regain de liberté
- Le propriétaire **assigne des objectifs** à un esclave humain (ex. « casser 400 bûches »), suivi en **direct par esclave** (compteur incrémenté via les events casse-bloc / ramassage / kill), visible dans le **tableau de bord**.
- Compléter des objectifs fait avancer une **piste de liberté** → **auto-affranchissement** au bout (ou marquage « affranchi »).

### 2.5 Prisonnier joueur
- **Aucune action possible** : item, bloc, interaction, attaque, minage — tout est **bloqué** (events annulés côté serveur).
- **Bouton « Quitter le serveur »** — double approche :
  - **Tentative de blocage client** : mixin qui cache/désactive le bouton « Sauvegarder et quitter » / « Déconnexion » tant que le joueur est prisonnier (déterrent, contournable en alt+F4).
  - **Punition à la reconnexion** (mécanisme fiable, gamerule `quitPunishment`) : à la reconnexion d'un prisonnier déconnecté, application de **Faim + Fatigue de minage + Lenteur** pendant `quitPenaltySeconds` (défaut 90), et ré-affirmation de l'état (ré-équipement, repositionnement).

---

## 3. Côté VILLAGEOIS

> Un villageois capturé **n'est pas remplacé** : il garde sa position, son métier, ses échanges et son UUID (voir décision d'architecture). On lui attache simplement un état + un « job ».

### 3.1 Ouvrier (esclave)
**Menu de contrôle** (sceptre) :
- Définir l'**ancre magnétite** (centre de zone) + **rayon** de travail.
- Choisir une **tâche** :
  - **COUPER** (`CHOP`) — abat les bûches de la zone (suit le tronc vers le haut, replantage optionnel).
  - **MINER** (`MINE`) — casse les blocs cibles configurés (preset « minerais » ou liste de blocs) dans la zone ; évite la lave ; pas d'auto-creusage vertical en v1.
  - **CULTIVER** (`FARM`) — récolte les cultures mûres et **replante** depuis les graines récoltées.
- Définir des **coffres de dépôt** (où l'ouvrier range sa récolte).
- Définir des **coffres de ravitaillement** (où l'ouvrier va **manger**).

**Énergie & ravitaillement** :
- L'ouvrier a une **énergie** (0–100) qui **baisse en travaillant**.
- Quand l'énergie est basse (≤ ~20 %), il **va au coffre de ravitaillement manger** de la nourriture → recharge l'énergie.
- **Sans nourriture / énergie à 0**, il **arrête de travailler** (statut `STARVING`) jusqu'à être réapprovisionné. Il ne meurt pas, il ralentit/s'arrête seulement.

**Dépôt** : inventaire interne (27 slots) ; quand plein (~80 %), il va **déposer** dans un coffre de dépôt (gère double coffres / tonneaux / hoppers). Reste dans la zone (laisse-retour vers l'ancre).

### 3.2 Prisonnier (villageois)
- **Tourne en rond** dans sa cellule (mouvement confiné autour de la cage/ancre).
- **Génère de la valeur au fil du temps**, selon un mode réglable :
  - **PATATES** : produit périodiquement des patates dans un coffre de sortie.
  - **AVIS DE RECHERCHE** (`wanted_poster`) : produit périodiquement un avis dont le **niveau (tier 1→5) augmente** avec la durée d'emprisonnement. Couleur/nom selon le tier. **Revendable contre émeraudes** au marché.
- Mode + coffre de sortie configurables via le menu prisonnier (sceptre).

### 3.3 Garde (embauché)
- **Équipement** (menu ou clic droit) : armure + arme (**épée / arc / arbalète**) + bouclier (**décoratif** ; accorde une légère **Résistance** tant qu'il est tenu, pas de blocage actif).
- **Positions / waypoints** : 1 position = **tenir le poste** ; ≥2 = **rondes** (boucle ou aller-retour).
- **Modes de comportement** :
  - **IMMOBILE** : ne bouge pas, n'attaque qu'au contact / à portée.
  - **RIPOSTE** : attaque qui frappe le garde **ou son propriétaire** (jamais le proprio lui-même).
  - **ATTAQUER LES MOBS** : chasse les monstres hostiles dans la zone.
- Combat **melee** (épée/hache), **arc** et **arbalète** (le villageois sait viser et tirer). Ne cible jamais son propriétaire ni les autres gardes du même propriétaire ; ne poursuit pas hors de la zone.

---

## 4. Économie & blocs

### 4.1 Marchand d'esclaves (`slave_market`, bloc)
- GUI pour **vendre / transférer** la propriété d'un captif (joueur ou villageois) contre **émeraudes** (insérer la Clé de l'esclave). Le transfert met à jour le registre + le propriétaire + **réémet une clé valide** pour l'acheteur (l'ancienne clé devient morte).
- **Revente des avis de recherche** → émeraudes selon le tier.
- v1 : transfert direct (vendeur présent). v2 (option) : annonces persistantes.

### 4.2 Bloc d'ancrage = Magnétite (`magnetite`)
- Bloc **craftable** posé dans le monde. Définit un **centre de zone** + un **rayon réglable** (défaut 300).
- Réutilisé partout : **laisse-retour** des captifs (téléportation s'ils dépassent le rayon) et **centre de zone de travail** des villageois ouvriers.

### 4.3 Cage (`cage`)
- Bloc de **capture** (les 45 s) et de **détention** (peut héberger esclaves et prisonniers).

---

## 5. Réglages serveur (gamerules) & valeurs par défaut

| Gamerule | Défaut | Rôle |
|---|---|---|
| `slavemcEnablePlayerSlavery` | true | Autorise l'asservissement entre joueurs |
| `slavemcSelfLiberation` | true | Un captif peut se libérer avec **sa propre** clé liée |
| `slavemcAllowKoLooting` | true | Fouille de l'inventaire d'un joueur K.O. |
| `slavemcKoOnLethal` | true | Coup létal → K.O. au lieu de mort |
| `slavemcCageCaptureSeconds` | 45 | Temps en cage pour asservir |
| `slavemcKoSelfRecoverSeconds` | 8 | Délai avant de pouvoir se relever |
| `slavemcDefaultMaxDistance` | 300 | Distance max esclave ↔ ancre |
| `slavemcAnchorRadiusDefault` | 300 | Rayon par défaut de la magnétite |
| `slavemcQuitPunishment` | true | Punir la déconnexion d'un prisonnier |
| `slavemcQuitPenaltySeconds` | 90 | Durée des malus à la reconnexion |
| `slavemcEscapePerUse` | 8 | Progression d'évasion par session de 20 s (jour) |
| `slavemcEscapeNightMultiplier` | 2 | Multiplicateur d'évasion la nuit |

**Réglages d'entités (tuning, voir `JobTuning`/`EconomyTuning`)** : énergie max 100 ; énergie/bloc 1 ; seuil de repas 20 % ; seuil de dépôt 80 % ; rayon de travail max 32 ; intervalle patates ~5 min ; intervalle avis ~10 min ; montée de tier ~15 min ; tiers d'avis 1–5 → valeur émeraude croissante.

---

## 6. Permissions (rappel des choix)
- **Tout le monde** peut asservir, **mais** il faut une **Cage** et y maintenir la cible **45 s** (pas d'asservissement instantané).
- Fouille du joueur K.O. activée par défaut (désactivable par gamerule).
- Commandes admin (`/slave …`) réservées aux OP pour les raccourcis (enslave/free instantanés, debug).
