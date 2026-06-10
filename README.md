# SlaveMC

Mod Fabric pour **Minecraft 1.21.11** — système d'**esclaves / prisonniers / gardes** pour une survie privée, fortement inspiré du système d'esclavage de **Kenshi**.

> **Contexte** : mod de mécaniques RP pour un serveur survie privé entre potes. Permet de capturer des joueurs et des villageois, de les asservir (travail forcé), de les emprisonner, ou d'embaucher des villageois comme gardes ; le tout autour de chaînes, d'un boulet, d'une clé d'esclave et d'un sceptre de gestion.

## État du projet

🟡 **Phase de planification — aucun code écrit pour l'instant.**
Ces documents constituent le plan complet, conçu pour être exécuté **en une seule longue session de code autonome**. Quand tu lances la session de build, commence par lire [`docs/ROADMAP.md`](docs/ROADMAP.md).

## Stack cible

| | |
|---|---|
| Minecraft | **1.21.11** (déc. 2025, dernière version « classique » avant 26.1) |
| Java | **21** (⚠️ non installé — voir prérequis) |
| Fabric Loader | 0.18.x |
| Fabric API | ~0.140.x+1.21.11 |
| Fabric Loom | 1.14 |
| Gradle | 8.14 ou 9.x (via wrapper) |
| Mappings | **Mojang officielles** (`loom.officialMojangMappings()`) |
| Langue (en jeu) | **Français uniquement** |
| Distribution | CurseForge |

ℹ️ **JDK 21 requis** (la machine n'a que 8 et 17) — **l'agent l'installe lui-même** au démarrage du build (téléchargements autorisés par l'utilisateur). Rien à préparer côté utilisateur. Voir [`docs/ROADMAP.md`](docs/ROADMAP.md) § Prérequis.

## Comment lire ce plan

Lire dans cet ordre :

1. **[`docs/GAME_DESIGN.md`](docs/GAME_DESIGN.md)** — *le QUOI* : toutes les mécaniques de jeu, objets, blocs, états, valeurs par défaut, côté joueur.
2. **[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)** — *le COMMENT* : stack & fichiers de build, arborescence des packages, modèle de données, réseau, mixins, contrat de nommage canonique.
3. **[`docs/ROADMAP.md`](docs/ROADMAP.md)** — *l'ORDRE* : la séquence de jalons (milestones) à construire, la vérification de chacun, et le **protocole d'exécution autonome**.
4. **[`docs/PROGRESS.md`](docs/PROGRESS.md)** — *le SUIVI* : cases à cocher des 20 phases, à tenir à jour pendant le build (reprise après interruption).

Références détaillées (conception technique exhaustive, en anglais — la source de vérité pour le code) :

- **[`docs/design/CORE_PLAYER_DESIGN.md`](docs/design/CORE_PLAYER_DESIGN.md)** — cœur + infrastructure + tout le côté joueur (KO, capture, restraint, sceptre, prison, évasion, objectifs).
- **[`docs/design/ENTITY_ECONOMY_DESIGN.md`](docs/design/ENTITY_ECONOMY_DESIGN.md)** — IA des villageois (ouvrier/prisonnier/garde) + économie (marché, primes).

## Résumé des fonctionnalités

- **2 objets transversaux** : 🔑 Clé de l'esclave (1 par captif, libère / auto-libération) · 🪄 Sceptre d'esclave (menu de gestion individuel / de groupe + tableau de bord).
- **2 états** : **Esclave** (travaille) vs **Prisonnier** (neutralisé), applicables aux **joueurs** et aux **villageois**.
- **Joueur** : capture via K.O. → fouille → chaînes → cage 45 s → armure cuivre verrouillée + boulet (lenteur) ; suivre de force / file indienne ; évasion à la lime ; objectifs & regain de liberté ; prison totale + gestion du bouton « Quitter ».
- **Villageois** : ouvrier (couper/miner/cultiver + dépôt en coffre + ravitaillement/énergie), prisonnier (génère patates ou avis de recherche), garde (rondes + combat melee/arc/arbalète).
- **Économie** : marchand d'esclaves (vente/transfert contre émeraudes) + avis de recherche revendables.
- **Bloc d'ancrage = Magnétite** (centre de zone + laisse-retour), **Cage** (capture & détention).
