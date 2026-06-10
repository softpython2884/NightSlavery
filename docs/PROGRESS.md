# SlaveMC — Suivi d'avancement du build

Fichier de reprise pour la session de build autonome. **Cocher au fur et à mesure**, mettre à jour la note de chaque phase, et **commit après chaque phase**. En cas d'interruption, reprendre à la première case non cochée.

Légende : `[ ]` à faire · `[~]` en cours · `[x]` fait & vérifié (`build` vert + commit).

> Modèle d'exécution choisi : **Claude Fable 5**. Détails du protocole : [`ROADMAP.md`](ROADMAP.md) § Protocole d'exécution autonome. Le *quoi* : [`GAME_DESIGN.md`](GAME_DESIGN.md). Le *comment* + noms canoniques : [`ARCHITECTURE.md`](ARCHITECTURE.md). Détail exhaustif : [`design/`](design/).

---

## Prérequis (P0)
- [x] JDK ≥21 disponible — **JDK 22 trouvé** (`C:\Program Files\Java\jdk-22`), utilisé comme JAVA_HOME ; cible de compil `release 21`
- [x] `git init` + premier commit (c135ef7, 57 fichiers)
- [x] Scaffold Fabric 1.21.11 au namespace `fr.night.slavemc` — réconcilié avec fabric-example-mod branche 1.21 : plugin **net.fabricmc.fabric-loom-remap** 1.16-SNAPSHOT, wrapper **Gradle 9.4.1**, loader 0.19.3, fabric-api 0.141.4+1.21.11
- [x] `docs/ASSETS.md` créé + générateur `scripts/gen_textures.ps1` opérationnel (3 premières textures générées)
- [x] `docs/MANUAL_TESTS.md` créé
- Note exécution Gradle (config OBLIGATOIRE sur cette machine, sinon « Unable to establish loopback connection ») :
  `TMP=TEMP=C:\Tmp` + `GRADLE_OPTS=-Djava.io.tmpdir=C:\Tmp` + `JAVA_HOME=C:\Program Files\Java\jdk-22` + exécution hors sandbox. Loom résolu = **1.16.3** (plugin `net.fabricmc.fabric-loom-remap`).

## Bloc A — Fondations + joueur
- [x] **P1** Scaffold compile & se lance + items clé/sceptre(+matraque) + creative tab + lang FR — build vert, boot serveur OK (visuel créatif → MANUAL_TESTS)
- [x] **P2** Registries-socle + `state/` (CaptiveData+codecs) + `SlaveRegistryState` + gamerules + `/slave info|list|debug` — gamerule namespacée lue au runtime (`slavemc:cage_capture_seconds`=45)
- [x] **P3** Système K.O. (matraque + interception létale, à terre, relevage, fouille ChestMenu) — mixins OK runtime ; tests 2 joueurs → MANUAL_TESTS
- [x] **P4** Capture : chaînes → cage 45 s (proximité 3×3×3, reset si sortie, fatigue 2 min) → asservissement (cuivre VANILLA verrouillé + fers custom + enclume + clé liée + auto-libération)
- [x] **P5** Verrou équipement (Binding Curse + SlotMayPickupMixin + re-pose tick) + armes interdites (component WEAPON) + confiscation si épée bloquée
- [x] **P6** Suivi forcé vélocité+TP, file indienne stateless (tri par distance), ancre magnétite (TP retour), `/chaine`, `/slave anchor|maxdist|flag|free`
- [x] **P7** Sceptre : panneau de gestion (toggles, distance, ancre, emprisonner/asservir/libérer) + tableau de bord + fouille inventaire esclave — écrans client purs + actions C2S validées serveur
- [x] **P8** Prison joueur (chaînes de prisonnier sur K.O., clé au geôlier) + bouton Quitter désactivé si prisonnier (mixin défensif) + punition à la reco (Faim+Fatigue+Lenteur, persistante)
- [x] **P9** Évasion (lime 20 s animation BRUSH, ×2 la nuit, libération à 100 + proprio notifié) + objectifs break/kill + liberté (affranchissement auto) + `/slave objective`

**➡ BLOC A TERMINÉ le 2026-06-10 (~12h00).** 8 commits, ~90 fichiers, 10 textures générées, 4 mixins actifs sans erreur, serveur headless vert à chaque phase. Reprise : **P10** (socle villageois — lire ENTITY_ECONOMY_DESIGN §0-3 + ARCHITECTURE §5 avant de coder le VillagerMixin).

## Bloc B — Villageois + économie
- [x] **P10** Socle entités : attachment `VILLAGER_JOB` (nullable, sans init), enums + `VillagerJobData`+codec, `JobAccess`, `JobTuning`, **`VillagerMixin`** (annule `customServerAiStep` si managé → cerveau suspendu, nos Goals prendront le relais), `/slave debug villager worker|guard|prisoner`. Build vert, mixin OK runtime. (commit 062dbe6)
- [x] **P11** Garde : équipement (clic droit) + rondes/maintien + panneau (mode/waypoints) — commit 1e5e74a
- [x] **P12** Garde combat melee + ciblage (immobile / riposte+protège proprio / mobs, jamais alliés) — 1e5e74a
- [x] **P13** Garde à distance (arc + arbalète, tir autonome) — 1e5e74a
- [x] **P14** Prisonnier villageois : pacing confiné + génération patates / avis à niveaux + panneau — commit 6563695
- [x] **P15** Économie : bloc marché + revente d'avis (→ émeraudes) + vente de captif villageois — commit beaa5e7
- [ ] **P16** Ouvrier socle : ancre/rayon + énergie + repas (ravitaillement) + dépôt + laisse-retour
- [ ] **P17** Ouvrier CULTIVER (récolte + replante)
- [ ] **P18** Ouvrier COUPER (suivi de tronc + replant)
- [ ] **P19** Ouvrier MINER + gardes-fous lave + perf scan

## Bloc C — Finition
- [ ] **P20** Polish : recettes (datagen), textures finalisées, lang FR complet, HUD, dashboard, équilibrage, sons

---

## Reprise P16 (ouvrier — le plus gros morceau)
Socle prêt : `VillagerJobData` a déjà tous les champs ouvrier (taskType, taskConfig, energy, status, deposit/supplyChests). `ContainerHelper.insert/hasSpace` existe. `VillagerMixin.slavemc$installGoals` = l'endroit où brancher les goals ouvrier (gated `data.isWorker()`). Plan : P16 = `WorkerControlScreen` (ancre/rayon/tâche/coffres) + `EatFromSupplyGoal` + `DepositGoal` + `ReturnToAnchorGoal` + énergie ; P17 FARM, P18 CHOP, P19 MINE via un `MiningController` (cassage de bloc par l'entité : path adjacent → progress par dureté → `Block.getDrops` + insertion inventaire interne). Réf `docs/design/ENTITY_ECONOMY_DESIGN.md` §2.0-2.7. Inventaire interne ouvrier : stocker dans `VillagerJobData` (liste d'ItemStacks, ajouter au codec) plutôt que via les hooks save (ValueInput/ValueOutput en 1.21.11).

## Journal (1 ligne par phase terminée)
<!-- ex: P1 — OK, scaffold compile, runClient lance, items visibles. commit abc1234 -->
- 2026-06-10 ~00h30 — **Code P1+P2+P3 entièrement écrit** (scaffold Gradle/Fabric, items clé/sceptre/matraque + assets + lang FR, package state/ complet avec codecs, attachment CAPTIVE, SlaveRegistryState, 12 gamerules, /slave info|list|debug, système K.O. complet serveur+client, mixin interception létale, InteractionBlockers, payloads réseau). **PAS ENCORE COMPILÉ ni commité** : l'exécution shell/réseau est bloquée — le classifieur de permissions tourne sur claude-fable-5 (lancé le 09/06) qui est saturé/indisponible. À la reprise : git init+commit, gen_textures.ps1, téléchargement JDK 21 + example-mod (réconcilier build.gradle/loom), premier gradlew build, corriger les erreurs de compile (chercher les commentaires VERIFY(1.21.11) dans le code), puis dérouler.
