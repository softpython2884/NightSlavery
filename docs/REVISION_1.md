# SlaveMC — Plan de révision v1.1 (retours playtest 2026-06-10)

Plan de correction issu du 1er test en jeu. **Rien n'est encore codé** : ce doc liste causes racines, correctifs et chantiers, par priorité. On exécutera après validation + réponses aux questions (bas du doc).

---

## 0. Causes racines trouvées (diagnostic)

| Symptôme | Cause | Correctif |
|---|---|---|
| Tout s'affiche en ID (menus, messages, noms d'items) | **`fr_fr.json` invalide** : virgule manquante avant `slavemc.message.cannot_act` → MC rejette tout le fichier | Réparer + **valider le JSON au build** (étape gradle/script qui parse les .json) |
| IDs même si JSON réparé (client anglais) | Pas de `en_us.json` | Ajouter `en_us.json` (mêmes textes FR) — chargé quel que soit la langue |
| Coup d'épée tue un joueur K.O. | `ServerPlayer` **override** `hurtServer` → le mixin sur `LivingEntity.hurtServer` ne s'applique pas aux joueurs ; l'interception « létal → K.O. » n'a jamais marché | Re-cibler le mixin sur **`ServerPlayer.hurtServer`** (HEAD, cancellable) + protéger les joueurs déjà K.O. |
| Matraque inopérante sur villageois (reste FREE) | Le K.O. + le pipeline de capture sont **joueur-only** ; les villageois n'ont pas de chemin de capture | Nouveau chemin villageois : chaînes de prisonnier → boulet (voir §6) |

> **Garde-fou anti-régression** : ajouter au `run_server_check.ps1` (ou une tâche gradle) une **validation JSON** de tous les `lang/*.json`, `recipe/*.json`, modèles — pour ne plus jamais livrer un JSON cassé.

---

## 1. Correctifs rapides (« patch propreté »)

1. **Langue** : réparer `fr_fr.json` (virgule) + créer `en_us.json` (copie FR) + valider au build. Repasser tous les textes en clés de traduction propres. → tout en français.
2. **Nom affiché** : onglet créatif et nom du mod = **« NightSlave »** (clé `itemGroup.slavemc` + `fabric.mod.json name`). L'id technique reste `slavemc` (on ne touche pas).
3. **K.O. létal** : mixin sur `ServerPlayer.hurtServer` ; un joueur K.O. ne peut plus mourir d'un coup (plancher la vie) ; gamerule `slavemc:ko_on_lethal` étendue : si **OFF**, pas de K.O. par coup mortel → la voie devient prisonnier→esclave.
4. **Chaînes ≠ fouille** : tenir des chaînes (esclave/prisonnier) ne doit PAS ouvrir l'inventaire du K.O. (exclure explicitement nos items de capture du clic-droit-fouille).
5. **Boulet** : lenteur **I** par défaut (pas II) ; le II vient de l'amélioration (voir §1.7).
6. **Armes vs épée** : aujourd'hui `armes=false` bloque l'attaque, `épéeBloquée=true` confisque l'arme → **redondant**. On **fusionne** en un seul réglage **« Armes autorisées »** : si non → l'arme est confisquée (renvoyée à l'inventaire) ET l'attaque est bloquée. On supprime le flag `swordBlock`.
7. **Boulet amélioré (lenteur II)** : depuis le menu de gestion, dépenser **2 lingots de fer** → fers améliorés = lenteur II (réponse à ta question : **oui, bonne idée**, car lenteur I est trop douce).
8. **Évasion** : sessions de **8 s** (au lieu de 20), il en faut ~4 ; pendant le limage : **Lenteur I + Faiblesse + Fatigue de minage** + particules + son (son surtout si usage rapide → incite à espacer).
9. **Objectifs souples** : « bois » = tag `#minecraft:logs`, etc. ; matcher par **tag** quand c'est pertinent (plus de « wood vs oak_log »). Idéalement piloté par menu (§5).
10. **Prisonnier (joueur)** : ajouter **Lenteur**, le rendre **leashable** à la chaîne en fer, lui mettre une **tenue cotte de mailles** (sans casque ni bottes) + ranger son armure dans son inventaire, et le passer en **gamemode Aventure** (restauré en Survie à la libération/asservissement). (Réponse : **oui** pour l'Aventure — on mémorise le gamemode précédent ; joueurs only.)

---

## 2. Refonte de la capture & des cages (gros chantier)

Nouveau déroulé voulu (façon « prise de force » Kenshi) :

1. **Assommer** la cible (matraque / coup mortel si `ko_on_lethal`).
2. **Menotter** le K.O. avec des chaînes (prisonnier ou esclave) → l'empêche de se libérer une fois porté.
3. **Porter** le joueur K.O. : **Ctrl + clic droit** sur lui → il est porté (sur l'épaule/au-dessus).
   - **Pas menotté** : il peut **spammer Saut** pour se libérer et être lâché.
   - **Menotté** : il ne peut pas se libérer.
4. **Amener à une cage libre** (2 blocs de haut) → le joueur est déposé **dans** la cage.
5. **Dans la cage** :
   - au bout de **30 s** → devient **esclave** ;
   - un joueur peut **clic droit sur la cage** pour libérer le prisonnier dedans ;
   - le prisonnier avec une **lime** peut tenter de **casser la cage** → donne une **« cage cassée »** (réparable avec des chaînes de fer vanilla).
6. **Verrou à code (option)** : à la pose, la cage reçoit un « code » qu'on peut copier sur une **clé de cage** ; seuls les porteurs de la bonne clé l'ouvrent ; sinon il faut forcer à la lime.

**Implémentation** : Cage = bloc **2 de haut** (propriété `half` haut/bas, modèle barreaux en `cutout` = transparent), `CageBlockEntity` (occupant, code, timer). « Porter » = état serveur (le porté est monté en passager / suit en `startRiding` ou suivi forcé au-dessus du porteur) + input client Ctrl+clic droit. « Cage cassée » = bloc séparé.
**Risques** : porter un joueur proprement (passager vs suivi), collisions cage 2-tall, désync. → on prototypera la cage + le port en premier.

---

## 3. Menottes joueur (état « menotté »)

Quand un joueur est menotté (chaînes appliquées) :
- **hotbar verrouillée** (ne peut pas changer de slot) ;
- **chaînes affichées en main secondaire** (inamovibles) ; ce qui était en main secondaire est **droppé** ;
- une **lime dans l'inventaire** + **accroupi + saut** → tente le limage (particules + sons, son surtout en usage rapide → espacement forcé).
- (le port et l'auto-évasion par spam-saut, voir §2.)

---

## 4. Restraint, ancre & UX

1. **Ancre hors-rayon** : au lieu de **téléporter**, **bloquer/repousser** le joueur à la frontière (comme une laisse molle) — pas de TP brutal.
2. **Laisse visible** : afficher une **chaîne/laisse grise** entre le maître et les captifs enchaînés (rendu client d'une ligne, façon lead vanilla).
3. **Config par menus plutôt que commandes** : ancre/zone/distance via **GUI** (sceptre, ou bloc dédié). Garder les commandes en secours admin.
4. **Groupes d'esclaves** : pouvoir gérer plusieurs captifs — sélection `*` (tous) ou groupes nommés `#Groupe1` ; assigner des esclaves à un groupe ; appliquer une config à tout le groupe. (Ampleur moyenne → à cadrer, peut-être 2e temps.)

---

## 5. Ouvrier — assignation par menu

- **Menu de tâche** avec choix de la **ressource** (petits modals) : couper **bois** ; miner **pierre / fer / cuivre / or / diamant / charbon / redstone / …** ; cultiver **blé / patate / carotte / betterave** ; etc. — au lieu du simple cycle CHOP/MINE/FARM.
- Implémentation : la `TaskConfig.targetBlocks` existe déjà ; le menu remplit cette liste via des boutons préréglés (tags : `#minecraft:logs`, set de minerais, set de cultures). 
- Objectifs (maître→esclave) : même logique de menu + tags (réutilise §1.9).

---

## 6. Villageois — refonte de la conversion & du rendu (gros chantier)

1. **Conversion par les chaînes (plus de debug)** :
   - **Prisonnier** : chaînes de prisonnier sur le villageois → prisonnier (il **perd son métier**, Lenteur, etc.).
   - **Esclave** : sur un villageois **déjà prisonnier**, appliquer un **boulet (craftable)** → devient **esclave** (ouvrier).
   - **Garde** : villageois **sans métier** « payé » en émeraudes (clic droit avec émeraudes).
   - **DÉCIDÉ** : la **matraque assomme aussi les villageois** (étendre le K.O. aux villageois), puis chaînes de prisonnier → boulet. Même flux que les joueurs.
2. **Leashable** : villageois attachables à la **chaîne en fer** comme les joueurs.
3. **Équipement visible** → **DÉCIDÉ : option (a)** — garder le model villageois et rendre **toute l'armure** (casque/plastron/jambières/bottes) + tenues de rôle visibles. Le model joueur + skin est abandonné. (Mixin sur le renderer/layer du villageois pour dessiner les pièces d'armure portées.)
4. **Tenues** : donner armure/tenue selon rôle (garde = stuff ; prisonnier/esclave = cotte de mailles sans casque/bottes ; ranger l'éventuel équipement d'origine).

---

## 7. Textures

- **Items** : OK / fonctionnels (style « daté »). Amélioration cosmétique = basse priorité. Je peux regénérer en plus fin, ou fournir des **prompts IA-image** pour les « hero » (sceptre, boulet, avis).
- **Blocs** : à refaire — **Magnétite** (médiocre), surtout **Cage** : doit être **2 de haut**, **barreaux transparents** (rendu `cutout`), pas de texture opaque/transparente cassée. (Lié au chantier §2.)
- **GUI** : si on fait des menus à conteneur, prévoir un fond propre (ou dessiné).

---

## 8. Ordre d'exécution proposé

1. **Patch propreté (§1)** — lang FR partout + NightSlave + K.O. létal + boulet + armes + évasion + prison Aventure + chaînes≠fouille. *(rapide, rend le mod cohérent tout de suite)*
2. **Cage & capture/port (§2) + menottes (§3)** — le cœur du nouveau gameplay.
3. **Villageois par chaînes + leash + tenues (§6.1-6.2-6.4)**.
4. **Menus** : tâches ouvrier (§5), ancre/zone par GUI + repousse-frontière + laisse visible (§4), objectifs souples.
5. **Gros optionnels** : rendu villageois en skin (§6.3b), groupes (§4.4), verrou à code des cages (§2.6), textures blocs (§7).

---

## 9. Décisions (tranchées 2026-06-10)
- **Rendu des villageois** → **armure complète sur le model villageois** (option a). On rend toute l'armure + tenues de rôle visibles ; PAS de model joueur + skin (la liste de 15 skins = abandonnée / éventuel v2 lointain). Effort moyen.
- **Cage/capture** → **version complète** : porter (Ctrl+clic droit) + menottes anti-évasion + cage **2 blocs** + 30 s → esclave + clic droit cage = libérer + **verrou à code** (clé de cage qui doit matcher) + **cassage à la lime → cage cassée réparable** (chaînes de fer vanilla).
- **Conversion villageois** → **matraque puis chaînes** : la matraque assomme aussi les villageois, puis chaînes de prisonnier → (boulet) → esclave. Cohérent avec les joueurs.
- **Ordre** → **patch propreté d'abord** (§1), puis cage/capture+menottes (§2-3), puis villageois (§6), puis menus (§4-5), puis optionnels (§7, groupes, etc.).
