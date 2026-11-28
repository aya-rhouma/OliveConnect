# OliveConnect : MongoDB de développement (replica set à un nœud)

Tâche T05. À faire **par chacun des trois membres** sur sa machine : la base est locale, et les scripts du dépôt rendent les trois bases identiques.

Pourquoi un replica set, même avec un seul nœud ? Les transactions MongoDB (lot 2 : réservation des ressources) n'existent que sur un replica set. Il vaut mieux l'activer dès le départ, sinon le code du membre 2 échouera sur votre machine.

---

## 1. Installer

- MongoDB Community Server (version 7.x ou 8.x) : installer **comme service Windows** (case cochée par défaut).
- MongoDB Shell (`mongosh`) et, si souhaité, MongoDB Compass (interface graphique).

Vérifier dans PowerShell :

```powershell
mongosh --version
```

## 2. Activer le replica set (Windows)

1. Ouvrir en **administrateur** le fichier de configuration du service, en général :
   `C:\Program Files\MongoDB\Server\<version>\bin\mongod.cfg`
2. Ajouter (ou compléter) la section `replication`, sans tabulation, avec deux espaces :

   ```yaml
   replication:
     replSetName: rs0
   ```

3. Redémarrer le service (PowerShell **administrateur**) :

   ```powershell
   net stop MongoDB
   net start MongoDB
   ```

4. Initialiser le replica set, **une seule fois** :

   ```powershell
   mongosh --eval "rs.initiate({ _id: 'rs0', members: [{ _id: 0, host: 'localhost:27017' }] })"
   ```

5. Vérifier : le nœud doit être `PRIMARY`.

   ```powershell
   mongosh --eval "rs.status().members[0].stateStr"
   ```

> Si `net start MongoDB` échoue, le fichier `mongod.cfg` contient probablement une erreur d'indentation YAML. Le journal est dans `C:\Program Files\MongoDB\Server\<version>\log\mongod.log`.

## 3. Créer la base et charger les données du lot 1

Depuis la **racine du dépôt** :

```powershell
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/init-lot1.js
mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/seed/seed-lot1.js
```

Résultat attendu à la fin du second script :

```
users      : 7
farmers    : 10
varieties  : 8
orchards   : 20
alerts     : 10
```

Les deux scripts peuvent être relancés sans risque : `init-lot1.js` met à jour les validateurs, `seed-lot1.js` remplace uniquement les documents `dataOrigin: "SYNTHETIC"`.

Les lots 2 et 3 ont leurs propres scripts dans le même dossier `db/` (`init-lot2.js`, `init-lot3.js`, et leurs `seed/`). Le membre 2 assemble ensuite le script d'initialisation commun (T13).

> `seed-lot1.js` lit les fichiers JSON de `db/seed/` : il faut donc le lancer **depuis la racine du dépôt**. Si `mongosh` signale `require is not defined`, charger les fichiers avec `mongoimport` (après avoir lancé `init-lot1.js`), par exemple :
> `mongoimport --uri "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" --collection farmers --file db/seed/farmers.json --jsonArray`

## 4. Brancher Spring Boot

Dans `oliveconnect-backend/src/main/resources/application.properties` :

```properties
spring.application.name=OliveConnect
spring.mongodb.uri=mongodb://localhost:27017/oliveconnect?replicaSet=rs0
spring.data.mongodb.auto-index-creation=false
server.port=8080
```

`auto-index-creation` reste à `false` : les index sont créés par `db/init-lot1.js` (et ses équivalents des lots 2 et 3). Les activer ferait créer en double les index `2dsphere` sous un autre nom et provoquerait une erreur au démarrage.

Sans `?replicaSet=rs0`, les transactions échouent. Ce fichier est partagé : faites un `git pull` avant de le modifier et faites une petite pull request rapide pour éviter les conflits.

## 5. Comptes de démonstration

Mot de passe commun à tous les comptes : **`Olive@2026`** (stocké en BCrypt, données fictives, jamais en production).

| Code | Email | Rôle | Agriculteur lié |
|---|---|---|---|
| USER-001 | admin@oliveconnect.tn | ADMIN | : |
| USER-002 | mohamed.trabelsi@oliveconnect.tn | FARMER | FARM-001 |
| USER-003 | collecte@oliveconnect.tn | COLLECTION_MANAGER | : |
| USER-004 | chef.equipe@oliveconnect.tn | TEAM_LEADER | : |
| USER-005 | logistique@oliveconnect.tn | LOGISTICS_MANAGER | : |
| USER-006 | pressoir@oliveconnect.tn | PRESS_MANAGER | : |
| USER-007 | salah.benammar@oliveconnect.tn | FARMER | FARM-002 |

Deux comptes FARMER permettent de démontrer que chaque agriculteur ne voit que ses propres vergers et alertes.

Pour le développement, MongoDB tourne **sans authentification** (accès limité à `localhost`). Les comptes MongoDB et l'accès réseau restreint relèvent de la phase 7 (T64, membre 3).

## 6. Vérifier que tout fonctionne

Dans `mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0"` :

```javascript
// 1. Les index existent
db.orchards.getIndexes().map(i => i.name)
// attendu : _id_, uq_orchards_code, geo_orchards_location, ix_orchards_farmerId, ix_orchards_delegation, ix_orchards_varietyId

// 2. Recherche de proximité : vergers à moins de 10 km du centre de Sfax
db.orchards.find({
  location: { $nearSphere: { $geometry: { type: "Point", coordinates: [10.76, 34.74] }, $maxDistance: 10000 } }
}, { code: 1, name: 1, _id: 0 })

// 3. Les vérifications de la base refusent une donnée invalide (doit afficher une erreur de validation)
db.alerts.insertOne({ code: "ALRT-999", severity: "ENORME" })

// 4. Les vergers d'un agriculteur (contrôle d'accès par farmerId)
db.orchards.find({ farmerId: db.farmers.findOne({ code: "FARM-001" })._id }, { code: 1, name: 1, _id: 0 })
```

Le point 3 doit échouer avec `Document failed validation` : c'est le comportement voulu.

## 7. Problèmes courants

| Symptôme | Cause probable | Solution |
|---|---|---|
| `MongoServerError: not primary` ou `no replset config` | `rs.initiate` pas encore fait | refaire l'étape 2.4 |
| `Transaction numbers are only allowed on a replica set` | URI sans `replicaSet=rs0` | corriger `application.properties` |
| `E11000 duplicate key` au rechargement | des documents `USER_ENTRY` portent le même code | supprimer ces documents ou changer le code |
| `Document failed validation` dans le seed | un champ ne respecte pas le schéma | lire `errInfo.details` dans le message |
| `mongosh` introuvable | pas dans le PATH | réinstaller `mongosh` ou ajouter son dossier au PATH |
