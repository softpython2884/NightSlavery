# SlaveMC — Suivi d'avancement du build

Fichier de reprise pour la session de build autonome. **Cocher au fur et à mesure**, mettre à jour la note de chaque phase, et **commit après chaque phase**. En cas d'interruption, reprendre à la première case non cochée.

Légende : `[ ]` à faire · `[~]` en cours · `[x]` fait & vérifié (`build` vert + commit).

> Modèle d'exécution choisi : **Claude Fable 5**. Détails du protocole : [`ROADMAP.md`](ROADMAP.md) § Protocole d'exécution autonome. Le *quoi* : [`GAME_DESIGN.md`](GAME_DESIGN.md). Le *comment* + noms canoniques : [`ARCHITECTURE.md`](ARCHITECTURE.md). Détail exhaustif : [`design/`](design/).

---

## Prérequis (P0)
- [ ] JDK 21 disponible (installé par l'agent, ou toolchain Gradle auto-provision)
- [ ] `git init` + premier commit du plan
- [ ] Scaffold Fabric 1.21.11 généré (template officiel) au namespace `fr.night.slavemc`
- [ ] `docs/ASSETS.md` créé (manifeste des textures, alimenté au fil de l'eau)
- [ ] `docs/MANUAL_TESTS.md` créé (liste des tests visuels/GUI à faire faire à l'utilisateur)

## Bloc A — Fondations + joueur
- [ ] **P1** Scaffold compile & se lance + items clé/sceptre + creative tab + lang FR
- [ ] **P2** Registries-socle + `state/` (CaptiveData+codecs) + `SlaveRegistryState` + gamerules + `/slave info`
- [ ] **P3** Système K.O. (matraque + interception létale, à terre, relevage, fouille)
- [ ] **P4** Capture : chaînes → cage 45 s → asservissement (armure cuivre+fers, enclume, clé liée)
- [ ] **P5** Verrou équipement + enforcement restraint (inamovible, armes bloquées, auto-restore)
- [ ] **P6** Suivre de force + file indienne + laisse-retour ancre + `/chaine`
- [ ] **P7** Sceptre (menu individuel + tableau de bord) + fouille inventaire esclave + `/slave` étendu
- [ ] **P8** Prison joueur (tout bloqué) + bouton quitter (mixin client + punition reco)
- [ ] **P9** Évasion (lime 20 s, +rapide la nuit) + objectifs + piste de liberté + auto-libération clé

## Bloc B — Villageois + économie
- [ ] **P10** Socle entités (attachment `VILLAGER_JOB`, enums, `JobAccess`, Goals vides, `VillagerMixin`)
- [ ] **P11** Garde : équipement + tenir poste / rondes (sans combat)
- [ ] **P12** Garde combat melee + ciblage (immobile / riposte+protège proprio / mobs)
- [ ] **P13** Garde à distance (arc + arbalète)
- [ ] **P14** Prisonnier villageois : pacing + génération (patates / avis à tiers) + item avis
- [ ] **P15** Économie : marché + revente d'avis + transfert de propriété (clé réémise)
- [ ] **P16** Ouvrier socle : ancre/rayon + énergie + repas (ravitaillement) + dépôt + laisse-retour
- [ ] **P17** Ouvrier CULTIVER (récolte + replante)
- [ ] **P18** Ouvrier COUPER (suivi de tronc + replant)
- [ ] **P19** Ouvrier MINER + gardes-fous lave + perf scan

## Bloc C — Finition
- [ ] **P20** Polish : recettes (datagen), textures finalisées, lang FR complet, HUD, dashboard, équilibrage, sons

---

## Journal (1 ligne par phase terminée)
<!-- ex: P1 — OK, scaffold compile, runClient lance, items visibles. commit abc1234 -->
- 2026-06-10 ~00h30 — **Code P1+P2+P3 entièrement écrit** (scaffold Gradle/Fabric, items clé/sceptre/matraque + assets + lang FR, package state/ complet avec codecs, attachment CAPTIVE, SlaveRegistryState, 12 gamerules, /slave info|list|debug, système K.O. complet serveur+client, mixin interception létale, InteractionBlockers, payloads réseau). **PAS ENCORE COMPILÉ ni commité** : l'exécution shell/réseau est bloquée — le classifieur de permissions tourne sur claude-fable-5 (lancé le 09/06) qui est saturé/indisponible. À la reprise : git init+commit, gen_textures.ps1, téléchargement JDK 21 + example-mod (réconcilier build.gradle/loom), premier gradlew build, corriger les erreurs de compile (chercher les commentaires VERIFY(1.21.11) dans le code), puis dérouler.
