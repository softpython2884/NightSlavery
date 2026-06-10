# SlaveMC — Manifeste des assets

Textures **générées par code** via [`scripts/gen_textures.ps1`](../scripts/gen_textures.ps1) (pixel-art data-driven : palette + grille ASCII). Relancer le script après tout ajout/modif de grille. Statuts : ✅ générée · 🟡 placeholder à raffiner · ⬜ à faire · 🤖 candidate IA-image (prompt fourni).

## Items

| Fichier | Taille | Description | Statut |
|---|---|---|---|
| `textures/item/slave_key.png` | 16×16 | Clé en cuivre, anneau + tige + dents | ✅ générée (raffiner en P20) |
| `textures/item/slave_scepter.png` | 16×16 | Sceptre diagonal fer sombre, collerette or, gemme rouge | ✅ générée (raffiner en P20) |
| `textures/item/matraque.png` | 16×16 | Matraque bois/cuir sombre, diagonale | ✅ générée (raffiner en P20) |
| `textures/item/slave_chains.png` | 16×16 | Chaînes cuivre/fer enroulées + menotte | ⬜ P4 |
| `textures/item/prisoner_chains.png` | 16×16 | Variante grise/fer des chaînes | ⬜ P8 |
| `textures/item/iron_chain.png` | 16×16 | Longe/chaîne en fer avec poignée | ⬜ P6 |
| `textures/item/escape_file.png` | 16×16 | Lime d'évasion (manche bois, lame striée) | ⬜ P9 |
| `textures/item/copper_chestplate.png` | 16×16 | Plastron cuivre patiné (base : recolor plastron fer vanilla) | ⬜ P4 |
| `textures/item/copper_leggings.png` | 16×16 | Jambières cuivre patiné | ⬜ P4 |
| `textures/item/foot_shackles.png` | 16×16 | Fers/boulet — anneaux + chaîne + boule | ⬜ P4 |
| `textures/item/wanted_poster.png` | 16×16 | Avis de recherche (parchemin + visage + « ? ») | ⬜ P14 |

## Armure portée (equipment layers)

| Fichier | Taille | Description | Statut |
|---|---|---|---|
| `textures/entity/equipment/humanoid/copper_slave.png` | 64×32 | Layer 1 armure cuivre esclave (recolor des layers fer vanilla extraits du jar MC) | ⬜ P4 |
| `textures/entity/equipment/humanoid_leggings/copper_slave.png` | 64×32 | Layer 2 (jambières) | ⬜ P4 |

## Blocs

| Fichier | Taille | Description | Statut |
|---|---|---|---|
| `textures/block/cage.png` (+faces) | 16×16 | Barreaux fer sombre sur fond sombre | ⬜ P4 |
| `textures/block/magnetite.png` | 16×16 | Pierre sombre veinée bleu-violet magnétique | ⬜ P6 |
| `textures/block/slave_market_*.png` | 16×16 | Étal de marché (bois + tissu) | ⬜ P15 |

## GUI

| Fichier | Description | Statut |
|---|---|---|
| `textures/gui/scepter_panel.png` | Fond du panneau de gestion (réutiliser style vanilla 176×166 si possible) | ⬜ P7 |

## Méthode « base vanilla »
Pour les recolors (armure cuivre, barreaux…) : extraire la texture vanilla du jar MC (cache Gradle `.gradle/loom-cache` ou `%USERPROFILE%\.gradle\caches\fabric-loom`) puis appliquer un mapping de teinte dans le script (fonction à ajouter : `Convert-Tint`). Documenter chaque base utilisée ici.

## Sons
v1 : 100 % vanilla (`ANVIL_LAND`, `CHAIN_*`, `ITEM_BREAK`, `GENERIC_EAT`, `VILLAGER_*`). Aucun `sounds.json` custom prévu avant la v2.
