# SlaveMC — Roadmap & protocole d'exécution autonome (l'ORDRE)

Ce document est le **point d'entrée de la session de build**. Il donne la séquence de jalons et les règles de travail pour tout coder en autonomie, proprement, sans s'arrêter.

> Source de vérité du code : [`design/CORE_PLAYER_DESIGN.md`](design/CORE_PLAYER_DESIGN.md) et [`design/ENTITY_ECONOMY_DESIGN.md`](design/ENTITY_ECONOMY_DESIGN.md). Le *quoi* : [`GAME_DESIGN.md`](GAME_DESIGN.md). Le *comment* + noms canoniques : [`ARCHITECTURE.md`](ARCHITECTURE.md).

---

## Prérequis (l'agent les gère en P1 — l'utilisateur n'a rien à préparer)

1. **JDK 21** — la machine n'a que JDK 8 et 17. **L'agent installe lui-même** Microsoft OpenJDK 21 / Temurin 21 (téléchargement autorisé), **ou** configure le toolchain Gradle (`java.toolchain.languageVersion = 21`) + plugin `foojay-resolver-convention` pour auto-téléchargement. **Sans JDK 21, rien ne compile.**
2. **Gradle wrapper** 8.14 / 9.x (ne pas utiliser le `gradle` système 8.12).
3. **`git init`** recommandé (commit par phase).
4. **Scaffold** depuis le générateur officiel Fabric (https://fabricmc.net/develop/template/) ou `fabric-example-mod` branche `1.21`, puis appliquer les versions de [`ARCHITECTURE.md`](ARCHITECTURE.md) §1.
5. **Téléchargements autorisés** — l'agent peut télécharger librement ce qui manque : **JDK 21**, dépendances Gradle/Fabric, et jars de **mods externes de référence** si besoin (autorisé explicitement par l'utilisateur).

---

## Séquence des jalons

Chaque jalon **finit compilable** (`./gradlew build` vert) et a une vérification concrète. Réfs : `[C]` = `CORE_PLAYER_DESIGN`, `[E]` = `ENTITY_ECONOMY_DESIGN`.

### Bloc A — Fondations + joueur

| # | Objectif | Réf | Vérif |
|---|---|---|---|
| **P1** | Scaffold qui compile & se lance + 2 items (clé, sceptre) placeholder + creative tab + lang FR | [C] M1 | `build` OK ; `runClient` ; les 2 items existent et sont nommés |
| **P2** | Toutes les registries-socle (stubs) + package `state/` (CaptiveData+codecs) + `SlaveRegistryState` + gamerules + `/slave info` | [C] M2 | `runServer` ; `/slave info @s` imprime un CaptiveData par défaut (prouve attachment+codec) |
| **P3** | Système **K.O.** (matraque + interception létale, à terre, relevage, fouille) | [C] M3 | Frapper un joueur → à terre + HUD compte à rebours + relevage ; fouille si gamerule ON |
| **P4** | **Capture** : chaînes → cage 45 s → asservissement (armure cuivre+fers verrouillés, son enclume, clé liée) | [C] M4 | matraque→chaînes→cage→(45 s, baissable pour test)→armure+lenteur+clé ; `/slave info`=ENSLAVED |
| **P5** | **Verrou équipement** + enforcement restraint (armure inamovible, armes bloquées, auto-restore) | [C] M5 | impossible de retirer l'armure ; attaque arme bloquée ; suppression créative → restaurée |
| **P6** | **Suivre de force** + file indienne + laisse-retour ancre + `/chaine` | [C] M6 | captif suit ; >distance → TP ; magnétite posée → TP retour si hors rayon |
| **P7** | **Sceptre** : menu individuel + tableau de bord + fouille inventaire esclave + `/slave` étendu | [C] M7 | clic droit esclave → panneau ; toggles ; ouvrir inventaire ; dashboard liste les captifs |
| **P8** | **Prison** joueur (tout bloqué) + gestion bouton quitter (mixin client + punition reco) | [C] M8 | prisonnier ne peut rien ; bouton quitter caché ; reco → Faim+Fatigue+Lenteur |
| **P9** | **Évasion** (lime 20 s, plus rapide la nuit) + **objectifs** + piste de **liberté** | [C] M9 | lime → barre 20 s → fers cassés → libéré ; objectif « casser X bois » avance la liberté |

### Bloc B — Villageois + économie

| # | Objectif | Réf | Vérif |
|---|---|---|---|
| **P10** | **Socle entités** : attachment `VILLAGER_JOB`, enums, `VillagerJobData`+codec, `JobAccess`, Goals vides, `VillagerMixin` (install Goals, suspension Brain feature-flag) | [E] M0 | `build` OK ; villageois vanilla intact (flag off) ; `JOB` s'attache |
| **P11** | **Garde** : équipement + tenir poste / rondes (sans combat) | [E] M1 | sceptre → menu garde ; armure+épée rendues ; 2 waypoints → patrouille ; persiste au relog |
| **P12** | **Garde combat** melee + ciblage (immobile / riposte+protège proprio / mobs) | [E] M2 | zombie en zone → garde le tue ; frappe le proprio → garde riposte ; ne cible jamais le proprio |
| **P13** | **Garde à distance** (arc + arbalète) | [E] M3 | arc → tire des flèches ; arbalète → charge+tire ; dégâts OK |
| **P14** | **Prisonnier villageois** : pacing confiné + génération (patates / avis de recherche à tiers) + item avis | [E] M4 | patates apparaissent ; avis monte de tier avec le temps ; persiste |
| **P15** | **Économie** : bloc marché + revente d'avis + **transfert de propriété** (clé réémise) | [E] M5 | avis tier-3 → bonnes émeraudes ; vente captif → propriétaire change, ancienne clé morte |
| **P16** | **Ouvrier socle** : ancre+rayon, énergie, **repas** au coffre ravitaillement, **dépôt** au coffre, laisse-retour | [E] M6 | énergie baisse→va manger→remonte ; inventaire pré-rempli→dépose ; sans nourriture→`STARVING` |
| **P17** | **Ouvrier CULTIVER** (récolte+replante, dureté ~0) | [E] M7 | champ de blé en zone → récolte+replante+dépose ; ignore immature/hors-zone |
| **P18** | **Ouvrier COUPER** (suivi de tronc + replant) | [E] M8 | arbres en zone → abat bas-en-haut (fissures+sons) → ramasse → replante → suivant |
| **P19** | **Ouvrier MINER** + gardes-fous lave + perf scan | [E] M9 | minerais en zone → cassés (bons drops), évite la lave, reste en zone ; pas de chute de TPS |

### Bloc C — Finition

| # | Objectif | Réf | Vérif |
|---|---|---|---|
| **P20** | **Polish** : recettes (datagen), modèles/textures finalisés, lang FR complet, HUD, dashboard villageois, équilibrage, sons | [C] M10 + [E] M10 | craft de tous les items ; tout localisé FR ; partie complète capture→évasion / capture→travail→vente fluide |

---

## Protocole d'exécution autonome

### Règle d'or
**Après chaque jalon : `./gradlew build` DOIT passer.** Ne jamais avancer au jalon suivant tant que ça ne compile pas. Corriger d'abord.

### Vérification (adaptée à une session sans humain)
- **Automatisable sans humain** : `./gradlew build` (compile + mixins appliqués), et `./gradlew runServer` en mode headless (booter le serveur dédié, lancer quelques `/slave …` / `/summon`, puis `stop`) pour valider l'enregistrement (items/blocs/menus/payloads/attachments/gamerules) et la logique serveur. Lancer `runServer` en arrière-plan avec auto-`stop` pour éviter de bloquer.
- **À déléguer à l'utilisateur** (consigner dans `docs/MANUAL_TESTS.md` au fil de l'eau) : tout ce qui exige un **client graphique**, du **multijoueur réel** ou un **jugement visuel** — GUIs (sceptre, marché), HUD/overlays, ressenti du suivi de force, rendu de l'armure/des fers, blocage du bouton quitter, animations. Ne **pas** bloquer la progression parce qu'un playtest visuel est impossible en autonomie : coder selon la spec, valider la compilation + la logique, et lister le test manuel.
- Le premier `eula=true` du serveur dev est à accepter dans le dossier `run/`.

### Commits
`git init` puis **un commit par jalon** : `feat(Pn): <résumé>`. Terminer chaque message par la ligne de co-auteur habituelle.

### Mappings Mojang
Au moment de coder un mixin/une API, **vérifier la signature réelle** contre les sources décompilées (Loom les génère : `./gradlew genSources`). Deux méthodes à confirmer en priorité : `LivingEntity#hurt(...)` (peut être `hurt`/`hurtServer` selon le refactor 1.21.11) et `Villager#customServerAiStep()`. Si un nom diffère, **seul l'import/la cible du mixin change**, pas la conception.

### Assets (textures / modèles / sons) — gérés par l'agent
**Les textures sont générées par code** (script Python + Pillow), pas déléguées à un artiste. Méthode :
1. Après le setup Loom, **extraire les textures officielles 1.21.11 du jar Minecraft** (`~/.gradle/caches/.../minecraft-*.jar` ou via Loom) pour servir de **palette/référence** et de **base à recolorer/dériver** (armure cuivre, chaînes, fers, boulet, magnétite ≈ recolore de blocs existants).
2. Générer chaque PNG en **16×16** (jusqu'à 32×32 / 64×64 si utile — armures, blocs détaillés) par manipulation de pixels (l'idée « png → édition → png »).
3. Tenir un **manifeste `docs/ASSETS.md`** : un bloc par texture (nom de fichier, taille, description, source/base, statut).
4. **Fallback** : si une texture précise ressort trop moche en code, écrire à la place un **prompt prêt-à-l'emploi pour une IA-image** dans `ASSETS.md` (et le signaler), pour que l'utilisateur la régénère. Mais **privilégier la génération par code** (plus net en 16×16 que l'IA-image).

**Modèles** : JSON standard (`item/generated`, `block/cube_all`, armure via equipment/`ArmorMaterial`). **Animations** : `.mcmeta` + models, **gérées par l'agent**. **Sons** : réutiliser le vanilla en v1 (anvil, chaînes, etc.). Objectif : **l'utilisateur ne dessine rien**.

### Gestion des blocages — ne pas s'arrêter pour rien
- **Ne pas** s'arrêter à la première erreur : diagnostiquer (lire la stack, `genSources`, chercher l'API) et corriger.
- **Prendre les valeurs par défaut documentées** (GAME_DESIGN §5) plutôt que demander ; noter le choix.
- Ne s'arrêter/demander **que** si une vraie décision de design manque ET bloque. Points de décision potentiels (sinon défaut + note) : style/thème des textures (→ placeholder) ; recettes exactes (→ valeurs proposées [C] M10) ; auto-libération de l'esclave avec sa propre clé (→ off par défaut) ; bouclier garde actif (→ cosmétique v1).

### Definition of Done (par jalon)
`build` vert **+** vérif automatique OK (runServer sans crash, logique testée) **+** vérifs manuelles consignées dans `MANUAL_TESTS.md` **+** commit.

### Ordre & état d'avancement
Suivre l'ordre P1→P20 (infra+joueur, puis villageois/éco, puis polish). Tenir à jour une case à cocher d'avancement (ce fichier ou `docs/PROGRESS.md`) pour la reprise après interruption.
