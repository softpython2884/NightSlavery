# =====================================================================
# SlaveMC — Générateur de textures par code (pixel-art data-driven)
# Usage :  powershell -ExecutionPolicy Bypass -File scripts/gen_textures.ps1
# Chaque texture = une palette (lettre -> couleur hex) + une grille ASCII
# ('.' = transparent). Les grilles sont tolérantes (padding à 16).
# Manifeste : docs/ASSETS.md
# =====================================================================
param(
    [string]$ItemOut = "$PSScriptRoot\..\src\main\resources\assets\slavemc\textures\item",
    [string]$BlockOut = "$PSScriptRoot\..\src\main\resources\assets\slavemc\textures\block"
)

Add-Type -AssemblyName System.Drawing

function New-Texture {
    param([string]$Path, [hashtable]$Palette, [string[]]$Rows, [int]$Size = 16)

    $bmp = New-Object System.Drawing.Bitmap($Size, $Size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    for ($y = 0; $y -lt $Size; $y++) {
        $row = if ($y -lt $Rows.Count) { $Rows[$y].PadRight($Size, '.') } else { '.' * $Size }
        for ($x = 0; $x -lt $Size; $x++) {
            $ch = $row[$x]
            if ($ch -ne '.') {
                if (-not $Palette.ContainsKey([string]$ch)) { throw "Palette sans entrée '$ch' pour $Path (x=$x,y=$y)" }
                $col = [System.Drawing.ColorTranslator]::FromHtml($Palette[[string]$ch])
                $bmp.SetPixel($x, $y, $col)
            }
        }
    }
    $dir = Split-Path $Path -Parent
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Force $dir | Out-Null }
    $bmp.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Output "OK  $Path"
}

# --------------------------- PALETTES --------------------------------
# Cuivre (clé, futurs : armure cuivre, fers) — teintes inspirées du cuivre vanilla
$PAL_COPPER = @{
    'O' = '#2B1A12'  # contour brun très sombre
    'h' = '#F8B88F'  # highlight cuivre pâle
    'a' = '#E77C56'  # cuivre clair
    'b' = '#C15A36'  # cuivre moyen
    'c' = '#8F3D26'  # cuivre sombre
}
# Sceptre (fer sombre + or + gemme rouge)
$PAL_SCEPTER = @{
    'O' = '#1C1C24'  # contour
    's' = '#4A4A55'  # fer sombre
    't' = '#6E6E7E'  # fer clair
    'g' = '#F5C542'  # or clair
    'd' = '#B8860B'  # or sombre
    'r' = '#C03A2B'  # gemme rouge sombre
    'e' = '#E74C3C'  # gemme rouge claire (eclat)
}
# Matraque (bois sombre + poignée cuir)
$PAL_WOOD = @{
    'O' = '#1A120B'  # contour
    'p' = '#8B6537'  # bois pale/clair
    'w' = '#6B4A2B'  # bois moyen
    'k' = '#3A2A1A'  # poignée cuir
    'h' = '#A0784A'  # highlight
}
# Fer (chaînes, fers aux pieds, barreaux)
$PAL_IRON = @{
    'O' = '#1A1A1F'  # contour
    'i' = '#C9C9D2'  # fer clair
    's' = '#8A8A92'  # fer moyen
    'd' = '#55555C'  # fer sombre
    'k' = '#2B2B30'  # boulet/tres sombre
    'c' = '#C15A36'  # accent cuivre
}
# Cage (bloc) : barreaux sur fond sombre
$PAL_CAGE = @{
    'f' = '#5A5A63'  # cadre
    'b' = '#17171C'  # fond
    'i' = '#9A9AA4'  # barreau clair
    's' = '#5F5F68'  # barreau ombre
}

# --------------------------- TEXTURES --------------------------------
$TEXTURES = [ordered]@{
    'item/slave_key' = @{
        palette = $PAL_COPPER
        rows = @(
            '................',
            '.....OOOOO......',
            '....OhhaabO.....',
            '....Oa...bO.....',
            '....Oa...bO.....',
            '....Ob...cO.....',
            '....ObbbccO.....',
            '......ObO.......',
            '......OaO.......',
            '......ObO.......',
            '......ObO.......',
            '......ObbcO.....',
            '......ObO.......',
            '......ObbcO.....',
            '......OOO.......',
            '................'
        )
    }
    'item/slave_scepter' = @{
        palette = $PAL_SCEPTER
        rows = @(
            '................',
            '...........OOO..',
            '..........OerO..',
            '..........OrrO..',
            '.........OgdO...',
            '.........OtO....',
            '........OtO.....',
            '.......OsO......',
            '......OtO.......',
            '.....OsO........',
            '....OtO.........',
            '...OsO..........',
            '..OsO...........',
            '..OO............',
            '................',
            '................'
        )
    }
    'item/matraque' = @{
        palette = $PAL_WOOD
        rows = @(
            '................',
            '..........OOOO..',
            '.........OpphO..',
            '.........OpwwO..',
            '........OwwO....',
            '.......OwwO.....',
            '......OwO.......',
            '.....OwO........',
            '....OwO.........',
            '...OkO..........',
            '..OkO...........',
            '..OkO...........',
            '..OO............',
            '................',
            '................',
            '................'
        )
    }
    'item/slave_chains' = @{
        palette = $PAL_IRON
        rows = @(
            '................',
            '...OOO..........',
            '..OiisO.........',
            '..Os.dO.........',
            '..OsddO..OOO....',
            '...OOO..OisO....',
            '.......Os.dO....',
            '.......OsddO....',
            '........OOO.....',
            '...OOOO.........',
            '..OissdO........',
            '..Os..dO........',
            '..Oc..cO........',
            '..OddddO........',
            '...OOOO.........',
            '................'
        )
    }
    'item/foot_shackles' = @{
        palette = $PAL_IRON
        rows = @(
            '................',
            '..OOO....OOO....',
            '.Oi.sO..Oi.sO...',
            '.Os.dO..Os.dO...',
            '..OOO....OOO....',
            '...OdO..OdO.....',
            '....OddddO......',
            '.......OdO......',
            '......OOOO......',
            '.....OkkkkO.....',
            '....OkkikkkO....',
            '....OkkkkkkO....',
            '....OkkkkkdO....',
            '.....OkkkdO.....',
            '......OOOO......',
            '................'
        )
    }
    'item/prisoner_chains' = @{
        palette = $PAL_IRON
        rows = @(
            '................',
            '...OOO..........',
            '..OiisO.........',
            '..Os.dO.........',
            '..OsddO..OOO....',
            '...OOO..OisO....',
            '.......Os.dO....',
            '.......OsddO....',
            '........OOO.....',
            '...OOOO.........',
            '..OissdO........',
            '..Os..dO........',
            '..Od..dO........',
            '..OddddO........',
            '...OOOO.........',
            '................'
        )
    }
    'item/iron_chain' = @{
        palette = $PAL_IRON
        rows = @(
            '................',
            '............OO..',
            '...........OisO.',
            '..........Os.dO.',
            '..........OsddO.',
            '.........OisO...',
            '........Os.dO...',
            '........OsddO...',
            '.......OisO.....',
            '......Os.dO.....',
            '......OsddO.....',
            '..OOOOisO.......',
            '.Oi..ss.O.......',
            '.Os..dO.........',
            '..OOOO..........',
            '................'
        )
    }
    'item/wanted_poster' = @{
        palette = @{
            'O' = '#3A2A14'  # contour parchemin sombre
            'p' = '#D9C39A'  # parchemin clair
            'q' = '#C2A878'  # parchemin ombre
            'k' = '#2A2018'  # encre
            'f' = '#7A6A4A'  # visage esquissé
        }
        rows = @(
            '................',
            '.OOOOOOOOOOOO...',
            '.OppppppppppO...',
            '.OpkkkkkkkkpO...',
            '.OpppffffpppO...',
            '.OppffffffppO...',
            '.OppffffffppO...',
            '.OpppffffpppO...',
            '.OppppppppppO...',
            '.OpkpkpkpkkpO...',
            '.OppppppppppO...',
            '.OpkkkppkkkpO...',
            '.OppppppppppO...',
            '.OqqqqqqqqqqO...',
            '.OOOOOOOOOOOO...',
            '................'
        )
    }
    'item/escape_file' = @{
        palette = @{
            'O' = '#1A1A1F'  # contour
            'i' = '#C9C9D2'  # lame claire
            'd' = '#6E6E78'  # stries/dents
            'w' = '#6B4A2B'  # manche bois
            'k' = '#3A2A1A'  # manche sombre
        }
        rows = @(
            '................',
            '...........OOO..',
            '..........OidO..',
            '.........OidO...',
            '........OidO....',
            '.......OidO.....',
            '......OidO......',
            '.....OidO.......',
            '....OidO........',
            '...OkdO.........',
            '..OwkO..........',
            '.OwkO...........',
            '.OO.............',
            '................',
            '................',
            '................'
        )
    }
    'block/magnetite' = @{
        palette = @{
            'b' = '#2A2A33'  # pierre sombre
            'm' = '#3C3C4A'  # pierre moyenne
            'g' = '#22222A'  # grain sombre
            'v' = '#6E5BD0'  # veine magnetique
            'e' = '#8F7BEA'  # eclat de veine
        }
        rows = @(
            'mbmbbmbmmbbmbmbm',
            'bmmbgbmbbmgbmbmb',
            'mbvebmbmgbmbbmgm',
            'bmvvbmgbmbmbmbbm',
            'mbbvebmbmbvebmbm',
            'bgmbvbmbmvvbgbmb',
            'mbmbbvbgbvembmbm',
            'bmgbmvvbvbmbmbgb',
            'mbmbbmvevbgbmbmb',
            'bgbmgbmvbmbmbgmb',
            'mbmbvebmbmbvbmbm',
            'bmbvvbgbmbmvebgb',
            'mgbvembmgbmbvbmb',
            'bmbbvbmbmbgbmbmb',
            'mbgbmbmbvebmbmgm',
            'bmbmbgbmbmbgbmbb'
        )
    }
    'block/slave_market' = @{
        palette = @{
            'O' = '#2A1C0E'  # contour
            'w' = '#9C6B3A'  # bois clair
            'd' = '#6B4524'  # bois sombre
            'c' = '#7C5230'  # planche
            'e' = '#2ECC71'  # emeraude
            'k' = '#1E8E4E'  # emeraude sombre
        }
        rows = @(
            'OOOOOOOOOOOOOOOO',
            'OwwdwwdwwdwwdwwO',
            'OcccccccccccccwO',
            'OccekccccekcccdO',
            'OccekccccekcccwO',
            'OcccccccccccccdO',
            'OwwdwwdwwdwwdwwO',
            'OcccccccccccccwO',
            'OccekccccekcccdO',
            'OccekccccekcccwO',
            'OcccccccccccccdO',
            'OwwdwwdwwdwwdwwO',
            'OcccccccccccccwO',
            'OcccccccccccccdO',
            'OwwdwwdwwdwwdwwO',
            'OOOOOOOOOOOOOOOO'
        )
    }
    'block/cage' = @{
        palette = $PAL_CAGE
        rows = @(
            'ffffffffffffffff',
            'ffffffffffffffff',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'bisbbisbbisbbisb',
            'ffffffffffffffff',
            'ffffffffffffffff'
        )
    }
}

# --------------------------- GÉNÉRATION ------------------------------
foreach ($name in $TEXTURES.Keys) {
    $def = $TEXTURES[$name]
    $rel = $name -replace '/', '\'
    if ($name.StartsWith('item/')) {
        $out = Join-Path $ItemOut ($rel -replace '^item\\', '')
    } else {
        $out = Join-Path $BlockOut ($rel -replace '^block\\', '')
    }
    New-Texture -Path "$out.png" -Palette $def.palette -Rows $def.rows
}
Write-Output "Terminé : $($TEXTURES.Count) texture(s)."
