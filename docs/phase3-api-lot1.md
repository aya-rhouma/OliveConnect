# API du lot 1 : agriculteurs, vergers, variétés, alertes

Tous les appels demandent `Authorization: Bearer <jeton>` (jeton obtenu par `POST /api/auth/login`).
`{ref}` accepte le **code métier** (`FARM-001`, `ORCH-001`, `VAR-001`, `ALRT-001`) ou l'`_id` hexadécimal.
Erreurs au format `{timestamp, status, error, message, path}` : 400 donnée invalide, 401 non authentifié, 403 droits insuffisants, 404 introuvable (aussi pour la ressource d'un autre agriculteur), 409 règle métier ou doublon.

## Endpoints et droits

| Méthode et chemin | Rôles autorisés | Remarque |
|---|---|---|
| `GET /api/farmers` | tous | agriculteur : sa fiche seulement |
| `GET /api/farmers/{ref}` | tous | 404 pour la fiche d'un autre agriculteur |
| `POST /api/farmers` | ADMIN, COLLECTION_MANAGER | code `FARM-xxxxxx` généré |
| `PUT /api/farmers/{ref}` | ADMIN, COLLECTION_MANAGER | |
| `DELETE /api/farmers/{ref}` | ADMIN | 409 s'il a des vergers, alertes ou un compte |
| `GET /api/varieties`, `GET /api/varieties/{ref}` | tous | |
| `POST`, `PUT`, `DELETE /api/varieties[/{ref}]` | ADMIN | nom unique ; 409 si utilisée par une parcelle |
| `GET /api/orchards?farmerId=` | tous | agriculteur : ses vergers ; filtre `farmerId` pour le personnel |
| `GET /api/orchards/nearby?lat=&lng=&radiusKm=10` | tous | rayon max 100 km, triés du plus proche |
| `GET /api/orchards/geojson` | tous | FeatureCollection pour la carte (lot 3) |
| `GET /api/orchards/{ref}` | tous | |
| `POST /api/orchards` | FARMER, ADMIN, COLLECTION_MANAGER | agriculteur : propriétaire = lui ; personnel : `farmerId` obligatoire |
| `PUT`, `DELETE /api/orchards/{ref}` | FARMER (les siens), ADMIN, COLLECTION_MANAGER | propriétaire non modifiable ; 409 si alertes |
| `GET /api/alerts?status=&page=&size=` | tous | les plus récentes d'abord, 50 par page au maximum |
| `GET /api/alerts/{ref}` | tous | |
| `POST /api/alerts` | FARMER, ADMIN, COLLECTION_MANAGER, TEAM_LEADER | notifie les COLLECTION_MANAGER |
| `PATCH /api/alerts/{ref}/status` | ADMIN, COLLECTION_MANAGER, TEAM_LEADER | transitions ci-dessous |

Transitions de statut d'une alerte : `OPEN` vers `ACKNOWLEDGED` vers `IN_PROGRESS` vers `RESOLVED` vers `CLOSED`, et `RESOLVED` vers `IN_PROGRESS` (réouverture). Toute autre transition répond 409.

## Corps de requête

Agriculteur : `{ "firstName", "lastName", "phone", "address": { "governorate", "delegation", "village" }, "status": "ACTIVE" }`

Verger (surface et nombre d'arbres calculés par le serveur) :

```json
{
  "farmerId": "FARM-001",
  "name": "Verger Test",
  "delegation": "Sfax Sud",
  "location": { "longitude": 10.76, "latitude": 34.74 },
  "parcels": [
    { "parcelCode": "P1", "areaHa": 2.5, "treeCount": 250, "varietyId": "VAR-001",
      "plantationYear": 2000, "irrigation": "RAINFED" }
  ],
  "maturityLevel": 3
}
```

Alerte : `{ "orchardId": "ORCH-001", "type": "PEST_DISEASE", "severity": "HIGH", "description": "...", "location": { "longitude": 10.76, "latitude": 34.74 } }`
Changement de statut : `{ "status": "ACKNOWLEDGED", "comment": "Pris en charge" }`

## Test complet en PowerShell (application lancée sur le port 8081)

```powershell
$base = "http://localhost:8081"
function Token($email) {
  $b = @{ email = $email; password = "Olive@2026" } | ConvertTo-Json
  (Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" -ContentType "application/json" -Body $b).token
}
function Code($sb) { try { & $sb } catch { "HTTP " + $_.Exception.Response.StatusCode.value__ } }
$admin   = @{ Authorization = "Bearer $(Token 'admin@oliveconnect.tn')" }
$farmer  = @{ Authorization = "Bearer $(Token 'mohamed.trabelsi@oliveconnect.tn')" }
$collect = @{ Authorization = "Bearer $(Token 'collecte@oliveconnect.tn')" }

# 1. Droits par agriculteur
(Invoke-RestMethod "$base/api/farmers" -Headers $admin).Count              # attendu : 10
(Invoke-RestMethod "$base/api/farmers" -Headers $farmer).Count             # attendu : 1 (FARM-001)
(Invoke-RestMethod "$base/api/orchards" -Headers $farmer).code             # attendu : ORCH-001 et ORCH-011
Code { Invoke-RestMethod "$base/api/orchards/ORCH-002" -Headers $farmer }  # attendu : HTTP 404 (verger de FARM-002)
Code { Invoke-RestMethod -Method Post "$base/api/farmers" -Headers $farmer -ContentType "application/json" -Body "{}" }  # attendu : HTTP 403

# 2. Carte et proximité
(Invoke-RestMethod "$base/api/orchards/geojson" -Headers $admin).features.Count        # attendu : 20
(Invoke-RestMethod "$base/api/orchards/nearby?lat=34.74&lng=10.76&radiusKm=10" -Headers $admin).code

# 3. Variété utilisée : suppression refusée
Code { Invoke-RestMethod -Method Delete "$base/api/varieties/VAR-001" -Headers $admin }  # attendu : HTTP 409

# 4. Alerte : création par l'agriculteur, prise en charge par le responsable
$a = @{ orchardId = "ORCH-001"; type = "PEST_DISEASE"; severity = "HIGH"; description = "Test mouche de l'olive"
        location = @{ longitude = 10.76; latitude = 34.74 } } | ConvertTo-Json -Depth 3
$alert = Invoke-RestMethod -Method Post "$base/api/alerts" -Headers $farmer -ContentType "application/json" -Body $a
$alert.code ; $alert.status                                                   # ALRT-xxxxxx, OPEN
$s = @{ status = "ACKNOWLEDGED"; comment = "Pris en charge" } | ConvertTo-Json
(Invoke-RestMethod -Method Patch "$base/api/alerts/$($alert.code)/status" -Headers $collect -ContentType "application/json" -Body $s).status   # ACKNOWLEDGED
Code { Invoke-RestMethod -Method Patch "$base/api/alerts/$($alert.code)/status" -Headers $collect -ContentType "application/json" -Body (@{ status = "CLOSED" } | ConvertTo-Json) }  # HTTP 409
```

Les notifications créées pour les responsables se lisent avec l'API du lot 2 (`NotificationController`).
