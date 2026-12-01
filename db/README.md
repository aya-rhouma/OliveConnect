# Initialisation complète de la base (T13)

Une seule commande crée les collections des 3 lots (validations et index), charge le jeu de démonstration commun puis vérifie les références entre lots. Depuis la racine du dépôt :

```powershell
.\db\init-all.ps1                    # base "oliveconnect" sur localhost
.\db\init-all.ps1 -Reset             # repart d'une base vide : SUPPRIME la base avant de la recréer
.\db\init-all.ps1 -Uri "mongodb://localhost:27017/?replicaSet=rs0" -Database oliveconnect
```

Sous Linux (serveur) : `db/init-all.sh [--reset] [URI] [BASE]`. Si PowerShell refuse d'exécuter le script : `powershell -ExecutionPolicy Bypass -File .\db\init-all.ps1`.

Ordre d'exécution : `init-lot1`, `init-lot2`, `init-lot3`, puis `seed-lot1` (utilisateurs, vergers…), `seed-lot3` (pressoirs, météo…), `seed-lot2` (demandes et tournées, qui ont besoin des vergers et des pressoirs), à nouveau `seed-lot3` (les pesées, qui ont besoin des tournées), et enfin `check-integrity.js`. Au premier passage du lot 3, les 8 pesées sont signalées « REJET … tournée=false » : c'est attendu, elles sont chargées au second passage.

Le script est relançable. Chaque script de lot lit le nom de la base dans `OC_DB` (valeur par défaut : `oliveconnect`), ce qui permet de tester sur une base jetable sans toucher la base de développement.

`check-integrity.js` affiche le nombre de documents par collection et compte les références orphelines (verger, agriculteur, demande, tournée, ressource, pressoir, utilisateur), ainsi que les copies de `farmerId` différentes de celle du verger. Il se termine en erreur s'il en trouve. On peut le lancer seul :

```powershell
mongosh "mongodb://localhost:27017" --file db/check-integrity.js
```

Résultat attendu sur une base vide : 7 utilisateurs, 10 agriculteurs, 20 vergers, 8 variétés, 10 alertes, 10 demandes, 4 tournées, 9 ressources, 2 stocks, 3 notifications, 5 pressoirs, 8 pesées, « Intégrité OK ».

## Lot 1 : utilisateurs, agriculteurs, vergers, variétés, alertes (membre 1)

Collections : `users`, `farmers`, `orchards`, `varieties`, `alerts`.

| Fichier | Rôle |
|---|---|
| `init-lot1.js` | crée les 5 collections avec validations `$jsonSchema` et index (`2dsphere`, codes uniques), relançable |
| `seed/seed-lot1.js` | charge le jeu de démonstration (remplace les documents `dataOrigin: "SYNTHETIC"`) |
| `seed/users.json`, `farmers.json`, `varieties.json`, `orchards.json`, `alerts.json` | 7 utilisateurs, 10 agriculteurs, 8 variétés, 20 vergers, 10 alertes |

Exécution depuis la racine du dépôt, dans cet ordre :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/init-lot1.js
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/seed/seed-lot1.js
```

Identifiants fixes partagés avec les autres lots : `665f1<lettre><n sur 18 chiffres>` avec `a` = users, `b` = farmers, `c` = orchards, `d` = varieties, `e` = alerts (ex. `ORCH-001` = `665f1c000000000000000001`).
Comptes de démonstration : mot de passe commun `Olive@2026`. Installation de MongoDB : `docs/installation-mongodb.md`. Schéma : `docs/conception/lot1/schema-nosql-lot1.md`.
# Données du lot 3

Depuis la racine du dépôt, initialiser les collections et leurs validations/index, puis charger les exemples :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect" --file db/init-lot3.js
mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/seed-lot3.js
```

Le seed est réexécutable : il remplace les documents de démonstration à partir de leurs clés métier. Il charge les pressoirs, applique le flux simulé de capacité, puis charge météo, statistiques agricoles, journaux d'import et historique des pressoirs. Enfin, il charge les pesées si les collections `orchards` et `tours` contiennent déjà les codes de référence du jeu (`ORCH-001` à `ORCH-003`, `TOUR-001` à `TOUR-003`). Les pesées sans verger, agriculteur, tournée ou pressoir associé sont signalées et ignorées.

`press-capacity-feed.json` représente un relevé simulé. `PRESS-999` est volontairement inconnu afin de montrer le traitement d'une référence absente : il est signalé puis ignoré. Les cas négatifs de pesée restent dans `weighings-invalid.json` comme fixtures de revue; le seed ne les insère pas.

# Données du lot 2

```powershell
mongosh "mongodb://localhost:27017/oliveconnect" --file db/init-lot2.js
mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/seed-lot2.js
```

`init-lot2.js` crée `harvestRequests`, `tours`, `resources`, `supplies` et `notifications` avec leurs validations `$jsonSchema` et leurs index. La priorité d'une demande est stockée en rang (1 = HIGH, 2 = MEDIUM, 3 = LOW) pour que l'index `{status, priority, desiredDate}` donne directement la file du responsable de collecte.

`resources.json` est le fichier simulé des ressources (ouvriers, tracteurs, bennes) et des stocks (filets, vibreurs), prévu pour être repris par le cadre d'import du lot 3. Le seed est réexécutable (upsert sur `code`, `_id` conservé). Les demandes de récolte ont besoin des vergers `ORCH-001` à `ORCH-003` du lot 1, les tournées `TOUR-001` à `TOUR-004` des demandes, et les notifications d'un compte `users` portant le `farmerId` de l'agriculteur : une référence absente est signalée puis ignorée. Ordre conseillé : lot 1, `seed-lot3.js`, `seed-lot2.js`, puis à nouveau `seed-lot3.js` pour charger les pesées une fois les tournées créées.

## T58 : générateur de données volumineuses

Après avoir initialisé et chargé les jeux des lots 1, 2 et 3, lancez depuis la racine du dépôt :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/generate-large-dataset.js
```

Le générateur crée par défaut 50 vergers, demandes de récolte, alertes et pesées synthétiques, ainsi que les tournées nécessaires pour relier les pesées et demandes. Il réutilise les agriculteurs, variétés, pressoirs actifs et l'administrateur existants. Les 50 coordonnées proviennent de points de localités/secteurs de référence répartis dans les 16 délégations de Sfax ; elles ne sont pas décalées artificiellement. Elles situent les vergers dans des lieux réels, sans prétendre que chaque point désigne une parcelle agricole précise. Les noms et coordonnées sont repris de [`sfax-localities.json`](seed/sfax-localities.json), extrait des points de secteur de [Map Tunisia](https://github.com/Alaa-Taieb/map-tunisia/blob/main/dist/data/sectors.csv). Les données cartographiques sont dérivées d'OpenStreetMap et sous licence ODbL ; attribution : `© OpenStreetMap contributors · Map Tunisia by Alaa Taieb`.

Les documents sont écrits par lots de 1 000 et possèdent des identifiants déterministes : le script peut être relancé sans supprimer la base. Les codes générés utilisent la plage `900000`–`900049`.

Pour choisir un autre volume, par exemple 100 documents par collection :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect" --eval "var OC_GENERATOR_COUNT = 100" --file db/seed/generate-large-dataset.js
```

## T62 : mesures explain() du lot 2

`db/perf/explain-lot2.js` génère 100 000 demandes de récolte et environ 8 500 tournées dans une base dédiée (`oliveconnect_perf`, jamais `oliveconnect`), puis compare avec `explain("executionStats")` chaque requête du lot 2 avec son index et sans index. Mode d'emploi, résultats et analyse : [`docs/performance/explain-lot2.md`](../docs/performance/explain-lot2.md).
