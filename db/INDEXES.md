# Index MongoDB — collection `alerts` (T61)

Mesures réalisées le 01/12/2026 sur la base `oliveconnect` avec 100 020 vergers
et 100 011 alertes (générées par `db/seed/generate-lot1-volume.js`).

## Index existants (avant T61)

| Nom | Clé | Rôle |
|---|---|---|
| `_id_` | `{_id: 1}` | Identifiant (par défaut) |
| `uq_alerts_code` | `{code: 1}` (unique) | Unicité du code d'alerte |
| `geo_alerts_location` | `{location: "2dsphere"}` | Recherche géospatiale (carte) |
| `ix_alerts_farmer_date` | `{farmerId: 1, createdAt: -1}` | Alertes d'un agriculteur, triées par date |
| `ix_alerts_status_sev_date` | `{status: 1, severity: -1, createdAt: -1}` | Filtre statut + sévérité + tri date |
| `ix_alerts_orchardId` | `{orchardId: 1}` | Alertes d'un verger |

## Index ajoutés (T61)

| Nom | Clé | Justification | Requête concernée |
|---|---|---|---|
| `ix_alerts_createdAt` | `{createdAt: -1}` | Évite le `SORT > COLLSCAN` sur la liste paginée | `alerts : liste du personnel (page 1)` |
| `ix_alerts_status_createdAt` | `{status: 1, createdAt: -1}` | Complète `ix_alerts_status_sev_date` pour le tri par date après filtre statut | `alerts : liste du personnel, statut OPEN` |

## Résultats avant/après

| Requête | Avant | Après | Gain |
|---|---|---|---|
| liste du personnel (page 1) | 58 ms, COLLSCAN, 100 011 docs | À COMPLÉTER | À COMPLÉTER |
| liste du personnel, statut OPEN | 35 ms, 29 819 clés, tri mémoire | À COMPLÉTER | À COMPLÉTER |
| liste d'un agriculteur | 0 ms, IXSCAN | 0 ms, IXSCAN | inchangé |
| proximité 10 km | 35 ms | 36 ms | inchangé |
| carte : proximité 10 km | 102 ms | À COMPLÉTER | OK (< 10 s) |
| carte : proximité 100 km | 1 564 ms | À COMPLÉTER | OK (< 10 s) |

## Application

Les index sont créés par `db/init-lot1.js` :

    db.alerts.createIndex({ createdAt: -1 }, { name: "ix_alerts_createdAt" });
    db.alerts.createIndex({ status: 1, createdAt: -1 }, { name: "ix_alerts_status_createdAt" });

## Points d'attention

- Le doublon `ALRT-182654` a empêché l'insertion d'une alerte (99 999 au lieu de 100 000).
  Cause : collision avec un document existant. Correction : nettoyage préalable et
  changement de `CODE_START` si besoin.
- `ix_alerts_status_sev_date` et `ix_alerts_status_createdAt` se chevauchent
  (même préfixe `status: 1`). Décision à prendre avec l'équipe : garder les deux
  ou supprimer l'ancien.
- Les requêtes géospatiales (`GEO_NEAR_2DSPHERE`) produisent des plans illisibles
  (centaines de `FETCH > IXSCAN`). Un résumé est produit par `db/explain-lot1.js`.

## Commandes utilisées

    # Voir les index existants
    mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" --quiet --eval "printjson(db.alerts.getIndexes())"

    # Mesurer avant/après
    mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/explain-lot1.js

    # Appliquer les index
    $env:APPLY_INDEXES = "1"
    mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/explain-lot1.js
    Remove-Item Env:APPLY_INDEXES
