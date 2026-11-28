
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
