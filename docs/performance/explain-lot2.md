# T62 — Effet des index du lot 2 mesuré avec `explain()`

Mesures faites le 01/12/2026 sur MongoDB 9.0.4 (poste de développement, instance locale sans replica set).

## Méthode

Le générateur de données volumineuses du lot 3 (T58) produit au plus une cinquantaine de documents par collection (un par localité réelle de Sfax), avec des demandes toutes terminées : trop peu et trop uniforme pour qu'un index change quoi que ce soit. Le script [`db/perf/explain-lot2.js`](../../db/perf/explain-lot2.js) génère donc son propre volume, dans une base dédiée `oliveconnect_perf` (il refuse de s'exécuter sur `oliveconnect`) :

- **100 000 demandes de récolte** sur 3 saisons (octobre à janvier, 2024 à 2026), 5 000 vergers et 2 000 agriculteurs ; 15 % urgentes, priorités réparties ;
- répartition des statuts : 5 % annulées ; parmi les demandes à venir, environ la moitié déclarées ou validées (à traiter) ; les autres partent en tournée ;
- **8 556 tournées** de 10 arrêts, 4 ressources tirées parmi 300 ; terminées dans le passé, planifiées à venir.

La génération utilise une graine fixe : les mêmes données sont produites à chaque exécution. Les collections sont créées par `init-lot2.js`, avec leurs validations `$jsonSchema` : les données générées les respectent.

Pour chaque requête du lot 2, le script lance `explain("executionStats")` deux fois :

- **avec index** : le plan retenu, avec l'index prévu pour cette requête ;
- **sans index** : un parcours complet de la collection forcé par `hint({ $natural: 1 })`.

Il vérifie que les deux renvoient le même nombre de résultats et garde le meilleur temps sur 3 exécutions (la première charge les pages en mémoire).

## Résultats

| Requête (écran) | Index | Plan avec index | Résultats | Documents examinés sans index → avec index | Temps sans → avec index |
|---|---|---|---:|---:|---:|
| File du responsable, toute la file (T48) | `status_1_priority_1_desiredDate_1` | `FETCH > SORT_MERGE > IXSCAN` | 9 533 | 100 000 → 9 533 | 266 → 79 ms |
| File du responsable, 50 premières | `status_1_priority_1_desiredDate_1` | `LIMIT > FETCH > SORT_MERGE > IXSCAN` | 50 | 100 000 → 50 | 213 → 0 ms |
| « Mes demandes » d'un agriculteur, 20 plus récentes (T44) | `farmerId_1_declaredAt_-1` | `LIMIT > FETCH > IXSCAN` | 20 | 100 000 → 20 | 196 → 0 ms |
| Calendrier d'une ressource sur 3 mois (T37, T41) | `resourceIds_1_date_1` | `FETCH > IXSCAN` | 27 | 8 556 → 27 | 16 → 0 ms |
| Tournées actives d'un jour, contrôle de double réservation (T34) | `date_1_status_1` | `FETCH > IXSCAN` | 14 | 8 556 → 14 | 15 → 0 ms |
| Tournée d'une demande, traçabilité | `stops.harvestRequestId_1` | `FETCH > IXSCAN` | 1 | 8 556 → 1 | 67 → 0 ms |

Un temps de 0 ms signifie moins d'une milliseconde.

## Analyse

- **Chaque index fait passer la requête d'un parcours complet à une lecture ciblée.** Le nombre de documents examinés devient égal au nombre de résultats (ou presque : 15 clés pour 14 tournées actives). Sans index, MongoDB lit les 100 000 demandes ou les 8 556 tournées à chaque appel.
- **Plus d'aucun tri en mémoire.** Sans index, les requêtes triées passent par une étape `SORT` sur toute la collection. Avec l'index `{status, priority, desiredDate}`, la priorité est stockée en rang (1 = haute) pour que l'ordre de l'index soit l'ordre métier. MongoDB fusionne alors les deux statuts déjà triés (`SORT_MERGE`) au lieu de trier. De même, l'index `{farmerId, declaredAt: -1}` donne directement les 20 demandes les plus récentes (`LIMIT` sans `SORT`).
- **L'index multiclé `resourceIds` sert le calendrier et la double réservation.** Une tournée y figure une fois par ressource, et l'index trouve les 27 tournées d'une ressource sur un trimestre sans lire les 8 556 autres.
- **Traçabilité.** L'index sur `stops.harvestRequestId` (champ d'un sous-document imbriqué dans un tableau) retrouve la tournée d'une demande en lisant un seul document, au lieu de 8 556.

## Point d'amélioration constaté : paginer la file du responsable

L'index fonctionne pour la file du responsable de collecte (79 ms au lieu de 266), mais **l'API `GET /api/harvest-requests/queue` renvoie toute la file**. À ce volume, cela fait 9 533 demandes, transférées puis affichées d'un coup par l'écran T48. Limitée aux 50 premières, la même requête n'examine plus que 50 documents et répond en moins d'une milliseconde : l'index et le tri restent identiques, seul le volume renvoyé change.

**Recommandation :** ajouter `page` et `size` à cet endpoint, comme pour « mes demandes » et les notifications, et afficher la file par pages.

## Reproduire les mesures

Depuis la racine du dépôt :

```powershell
mongosh "mongodb://localhost:27017" --eval "globalThis.OC_DB='oliveconnect_perf'" --file db/init-lot2.js
mongosh "mongodb://localhost:27017" --eval "globalThis.OC_DB='oliveconnect_perf'" --file db/perf/explain-lot2.js
```

La première exécution génère les données (environ 20 secondes). Les suivantes ne font que mesurer. Pour supprimer la base de test : `mongosh "mongodb://localhost:27017/oliveconnect_perf" --eval "db.dropDatabase()"`.
