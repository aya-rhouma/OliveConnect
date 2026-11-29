<#
.SYNOPSIS
    Initialise la base OliveConnect complète (T13) : collections, validations et index des 3 lots,
    puis jeu de démonstration commun, puis vérification des références.

.EXAMPLE
    .\db\init-all.ps1                                   # base "oliveconnect" sur localhost
.EXAMPLE
    .\db\init-all.ps1 -Reset                            # repart d'une base vide (supprime la base !)
.EXAMPLE
    .\db\init-all.ps1 -Uri "mongodb://localhost:27017/?replicaSet=rs0" -Database oliveconnect_demo
#>
param(
    [string]$Uri = "mongodb://localhost:27017",
    [string]$Database = "oliveconnect",
    [switch]$Reset
)

$ErrorActionPreference = "Stop"
# Les scripts lisent db/seed/... en relatif : on se place à la racine du dépôt.
Set-Location (Split-Path -Parent $PSScriptRoot)

$steps = @(
    "db/init-lot1.js", "db/init-lot2.js", "db/init-lot3.js",   # collections, validations, index
    "db/seed/seed-lot1.js",   # utilisateurs, agriculteurs, vergers, variétés, alertes
    "db/seed/seed-lot3.js",   # pressoirs, météo, statistiques (pesées ignorées : pas encore de tournées)
    "db/seed/seed-lot2.js",   # ressources, demandes, tournées, notifications (besoin des vergers et pressoirs)
    "db/seed/seed-lot3.js",   # 2e passage : pesées, maintenant que les tournées existent
    "db/check-integrity.js"   # comptages et références orphelines
)

$setDb = "globalThis.OC_DB = '$Database'; undefined"

if ($Reset) {
    Write-Host "Suppression de la base $Database" -ForegroundColor Yellow
    mongosh --quiet $Uri --eval "$setDb; db.getSiblingDB(OC_DB).dropDatabase()" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Impossible de supprimer la base $Database" }
}

foreach ($step in $steps) {
    Write-Host "`n=== $step" -ForegroundColor Cyan
    mongosh --quiet $Uri --eval $setDb --file $step
    if ($LASTEXITCODE -ne 0) { throw "Échec à l'étape $step (base $Database)" }
}
Write-Host "`nBase $Database initialisée." -ForegroundColor Green
