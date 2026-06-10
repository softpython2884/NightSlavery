# =====================================================================
# SlaveMC — Vérification runtime headless : boote le serveur dédié dev,
# vérifie l'init du mod + les mixins + une gamerule, puis stop propre.
# Usage : powershell -ExecutionPolicy Bypass -File scripts/run_server_check.ps1
# Sort avec code 0 si OK, 1 sinon. Log complet : build/server_check.log
# =====================================================================
$ErrorActionPreference = 'Continue'
$repo = Split-Path $PSScriptRoot -Parent
Set-Location $repo

# Garde-fou anti-regression : valider tous les JSON avant de booter
& powershell -ExecutionPolicy Bypass -File "$PSScriptRoot\validate_json.ps1"
if ($LASTEXITCODE -ne 0) {
    Write-Output "===== ABANDON : JSON invalide (voir ci-dessus) ====="
    exit 1
}

# EULA du serveur dev (dossier run/)
New-Item -ItemType Directory -Force "$repo\run" | Out-Null
Set-Content "$repo\run\eula.txt" "eula=true" -Encoding ascii
# Pas de online-mode en dev, port décalé pour ne rien percuter
Set-Content "$repo\run\server.properties" "online-mode=false`nserver-port=25599`nsync-chunk-writes=false" -Encoding ascii

$env:TMP = 'C:\Tmp'; $env:TEMP = 'C:\Tmp'
$env:GRADLE_OPTS = '-Djava.io.tmpdir=C:\Tmp'
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-22'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName = "$repo\gradlew.bat"
$psi.Arguments = "runServer --console=plain"
$psi.WorkingDirectory = $repo
$psi.RedirectStandardInput = $true
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError = $true
$psi.UseShellExecute = $false
$p = [System.Diagnostics.Process]::Start($psi)

# WriteLine ajoute un BOM qui casse Brigadier -> écriture ASCII brute
function Send-Command([string]$cmd) {
    $bytes = [System.Text.Encoding]::ASCII.GetBytes($cmd + "`n")
    $p.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length)
    $p.StandardInput.BaseStream.Flush()
}

$log = New-Object System.Collections.Generic.List[string]
$deadline = (Get-Date).AddMinutes(8)
$done = $false
$ruleChecked = $false
$stopSent = $false
$ruleSentAt = $null

while (-not $p.HasExited -and (Get-Date) -lt $deadline) {
    $line = $p.StandardOutput.ReadLine()
    if ($null -eq $line) { Start-Sleep -Milliseconds 100; continue }
    $log.Add($line)
    if (-not $done -and $line -match 'Done \(') {
        $done = $true
        Start-Sleep -Seconds 1
        # 1re commande sacrificielle : le relais stdin de Gradle préfixe un BOM
        # au début du flux, qui corrompt la première ligne reçue par Brigadier.
        Send-Command 'list'
        Start-Sleep -Milliseconds 500
        Send-Command 'gamerule slavemc:cage_capture_seconds'
        $ruleSentAt = Get-Date
    }
    if ($done -and -not $ruleChecked -and $line -match 'cage_capture_seconds' -and $line -match '45') {
        $ruleChecked = $true
        Send-Command 'stop'
        $stopSent = $true
    }
    if ($done -and -not $stopSent -and $ruleSentAt -and ((Get-Date) - $ruleSentAt).TotalSeconds -gt 20) {
        Send-Command 'stop'
        $stopSent = $true
    }
}
if (-not $p.HasExited) {
    try { $p.StandardInput.WriteLine('stop') } catch {}
    if (-not $p.WaitForExit(60000)) { $p.Kill($true) }
}

New-Item -ItemType Directory -Force "$repo\build" | Out-Null
$log | Out-File "$repo\build\server_check.log" -Encoding utf8

Write-Output "===== RESUME ====="
Write-Output ("Boot 'Done'        : " + $done)
Write-Output ("Gamerule 45 OK     : " + $ruleChecked)
$mixinErrors = $log | Where-Object { $_ -match 'Mixin apply|MixinApplyError|InjectionError|CRITICAL' }
$slavemcLines = $log | Where-Object { $_ -match 'SlaveMC|slavemc' } | Select-Object -First 12
$errors = $log | Where-Object { $_ -match '/ERROR|FATAL' } | Select-Object -First 10
Write-Output "----- Lignes SlaveMC -----"
$slavemcLines | ForEach-Object { Write-Output $_ }
Write-Output "----- Erreurs mixin -----"
if ($mixinErrors) { $mixinErrors | ForEach-Object { Write-Output $_ } } else { Write-Output "(aucune)" }
Write-Output "----- Erreurs serveur -----"
if ($errors) { $errors | ForEach-Object { Write-Output $_ } } else { Write-Output "(aucune)" }

if ($done -and $ruleChecked -and -not $mixinErrors) { exit 0 } else { exit 1 }
