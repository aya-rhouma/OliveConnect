# CONTEXTE – OliveConnect (membre 1)

Fichier à placer à la **racine du dépôt**. Il résume le projet pour tout outil ou personne qui reprend le travail.

## Projet
OliveConnect : application web de gestion de la collecte des olives pour une coopérative de la région de Sfax (Tunisie). Projet d'équipe de 3 membres, planning de 30 h par membre (phases 1 à 8).

- Backend : Java 21, Spring Boot 4.2.0 (Jackson 3 : package `tools.jackson`), Spring Web MVC, Spring Security (JWT avec `jjwt-api`, `jjwt-impl`, `jjwt-gson`), Spring Data MongoDB, Maven.
- Frontend : Angular (dossier `oliveconnect-frontend`).
- Base : MongoDB `oliveconnect`, replica set à un nœud `rs0` (obligatoire pour les transactions).
- Package Java de base : `isims.oliveconnect` (sous-packages `config`, `controller`, `service`, `repository`, `entity`, `entity/enums`, `dto`, `exception`, `security`).
- Une seule API Spring Boot et une seule base pour les trois lots.

## Mon rôle : membre 1 (exploitations, alertes, accès)
Collections : `users`, `farmers`, `orchards` (parcelles imbriquées, GeoJSON), `varieties`, `alerts`.
Contrôleurs : authentification, agriculteurs, vergers, variétés, alertes.
Autres lots : membre 2 = demandes de récolte, tournées, ressources, notifications ; membre 3 = pressoirs, pesées, météo, imports, carte, tableau de bord.

## Conventions communes (à respecter)
- `_id` : ObjectId. Champ `code` lisible et unique : `USER-001`, `FARM-001`, `ORCH-001`, `VAR-001`, `ALRT-001`.
- Références entre collections par ObjectId ; le **service vérifie l'existence** du document référencé avant d'écrire.
- `farmerId` est copié dans `alerts` (et dans les collections des autres lots) ; la valeur de référence reste `orchards.farmerId`.
- Chaque document porte `dataOrigin` : `USER_ENTRY`, `SYNTHETIC`, `NASA_POWER`, `OPEN_DATA_TN` (enum `DataOrigin`, créée par le membre 3).
- Un agriculteur (rôle FARMER) ne voit que ses propres vergers, demandes et alertes (composant `FarmerAccess`).
- API : préfixe `/api`, JSON, `Authorization: Bearer <jwt>`, dates ISO-8601 UTC, positions GeoJSON `[longitude, latitude]`, erreurs au format `{timestamp, status, error, message, path}`.
- Spring Boot 4 : la connexion MongoDB se règle avec `spring.mongodb.uri` (pas `spring.data.mongodb.uri`). Sans elle, l'application utilise la base vide `test`.
- Index MongoDB créés par les scripts de `db/`, **pas** par Spring : `spring.data.mongodb.auto-index-creation=false`.
- Rôles : ADMIN, FARMER, COLLECTION_MANAGER, TEAM_LEADER, LOGISTICS_MANAGER, PRESS_MANAGER.

## Où est quoi
| Sujet | Emplacement |
|---|---|
| Schéma NoSQL et diagramme de classes du lot 1 | `docs/conception/lot1/` |
| Installation MongoDB (replica set) et comptes de démo | `docs/installation-mongodb.md` |
| Configuration et usage de l'authentification | `docs/phase3-configuration.md` |
| Collections, validations et index du lot 1 | `db/init-lot1.js` |
| Jeu de démo du lot 1 (JSON + chargeur) | `db/seed/` (`seed-lot1.js`, `users.json`, `farmers.json`, `varieties.json`, `orchards.json`, `alerts.json`) |
| Scripts des lots 2 et 3 | `db/` (ex. `init-lot3.js`, `db/seed/seed-lot3.js`) |

Comptes de démo (mot de passe `Olive@2026`) : `admin@oliveconnect.tn` (ADMIN), `mohamed.trabelsi@oliveconnect.tn` (FARMER, FARM-001), `salah.benammar@oliveconnect.tn` (FARMER, FARM-002), `collecte@`, `chef.equipe@`, `logistique@`, `pressoir@oliveconnect.tn`.

## État d'avancement (à mettre à jour)
- [x] T01 Diagramme de classes et schéma NoSQL du lot 1 (fichiers produits)
- [ ] T04 Réunion commune : contrat d'API, codes, énumérations (`contrat.md` à rédiger à trois)
- [ ] T05 MongoDB de développement : replica set `rs0` initialisé sur ma machine
- [x] T07 `db/init-lot1.js` (fichier produit) – [ ] testé sur ma machine
- [x] T10 Jeu de démo du lot 1 (fichiers produits) – [ ] testé sur ma machine
- [ ] Phases 1 et 2 poussées sur GitHub
- [x] T14 DTO, T17 entités et repositories, T21 authentification JWT (fichiers produits ; compilation : seules les erreurs de `security/` restaient, correctif appliqué, à recompiler)
- [ ] T21 testé : login, `/api/auth/me`, erreur 401
- [x] T24 agriculteurs · [x] T27 vergers (proximité, couche GeoJSON) · [x] T30 variétés · [x] T33 alertes : fichiers produits (`lot1-B`), compilation et tests à confirmer (guide : `docs/phase3-api-lot1.md`)
- [ ] T38 Swagger (compatibilité springdoc avec Spring Boot 4 à vérifier) · [ ] branchement de l'historique des opérations (service du lot 3 absent, seuls l'entité et le repository existent)

## Points à vérifier en priorité
1. Compiler le backend : `mvnw.cmd` est à la **racine** du dépôt et `pom.xml` dans `oliveconnect-backend` (donc `-f oliveconnect-backend/pom.xml`). Première compilation : 7 erreurs, toutes dans `security/` (dépendance JJWT absente et import Jackson 3), corrigées ; recompilation à confirmer.
2. Comparer avec le travail des autres lots : `config/CodeConvention.java`, enum `DataOrigin`, éventuel `@RestControllerAdvice` déjà présent (il ne doit y en avoir qu'un), `application.properties`.
3. Vérifier que les `farmerId`, `orchardId`, `userId` des données de démo des lots 2 et 3 correspondent aux identifiants fixes du lot 1 (`665f1a…` users, `665f1b…` farmers, `665f1c…` orchards, `665f1d…` varieties, `665f1e…` alerts).
4. `T24` dépend du service `operationHistory` du membre 3 (T20) : vérifier qu'il est poussé.

## Commandes utiles (PowerShell, depuis la racine du dépôt)
```powershell
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/init-lot1.js
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/seed/seed-lot1.js
.\mvnw.cmd -f oliveconnect-backend/pom.xml compile
.\mvnw.cmd -f oliveconnect-backend/pom.xml spring-boot:run
.\mvnw.cmd -f oliveconnect-backend/pom.xml test
```

## Consignes pour l'assistant
- Répondre en français, simplement, étape par étape.
- Ne pas inventer le contenu de fichiers non vus : le lire d'abord.
- Ne pas modifier les fichiers des autres lots sans le dire.
- Toujours proposer de tester ce qui vient d'être écrit, et dire clairement ce qui n'a pas pu l'être.
