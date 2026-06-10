# Valide TOUS les .json sous src/ (lang, recipe, modeles, blockstates...).
# Utilise JavaScriptSerializer (tolere les cles vides "" des blockstates, que
# ConvertFrom-Json refuse a tort). Sort 1 si un fichier est invalide.
Add-Type -AssemblyName System.Web.Extensions
$ser = New-Object System.Web.Script.Serialization.JavaScriptSerializer
$ser.MaxJsonLength = 67108864
$root = Join-Path (Split-Path $PSScriptRoot -Parent) "src"
$bad = @()
$files = Get-ChildItem $root -Recurse -Filter *.json -File
foreach ($f in $files) {
    try {
        $txt = [System.IO.File]::ReadAllText($f.FullName, [System.Text.Encoding]::UTF8)
        [void]$ser.DeserializeObject($txt)
    } catch {
        $bad += "$($f.FullName) : $($_.Exception.Message)"
    }
}
if ($bad.Count -gt 0) {
    Write-Output "JSON INVALIDE ($($bad.Count)) :"
    $bad | ForEach-Object { Write-Output "  $_" }
    exit 1
}
Write-Output "JSON OK ($($files.Count) fichiers valides)."
exit 0
