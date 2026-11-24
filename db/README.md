# Données du lot 3

Depuis la racine du dépôt, initialiser les collections et leurs validations/index, puis charger les exemples :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect" --file db/init-lot3.js
mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/seed-lot3.js
```

Le seed est réexécutable : il remplace les documents de démonstration à partir de leurs clés métier. Il charge les pressoirs, applique le flux simulé de capacité, puis charge météo, statistiques agricoles, journaux d'import et historique des pressoirs. Enfin, il charge les pesées si les collections `orchards` et `tours` contiennent déjà les codes de référence du jeu (`ORCH-001` à `ORCH-003`, `TOUR-001` à `TOUR-003`). Les pesées sans verger, agriculteur, tournée ou pressoir associé sont signalées et ignorées.

`press-capacity-feed.json` représente un relevé simulé. `PRESS-999` est volontairement inconnu afin de montrer le traitement d'une référence absente : il est signalé puis ignoré. Les cas négatifs de pesée restent dans `weighings-invalid.json` comme fixtures de revue; le seed ne les insère pas.
