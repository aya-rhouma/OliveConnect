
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
