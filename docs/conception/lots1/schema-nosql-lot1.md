# OliveConnect – Lot 1 (Membre 1) : schéma NoSQL MongoDB

Collections du lot : `users`, `farmers`, `orchards`, `varieties`, `alerts`.
Base commune : `oliveconnect`. Package Java des entités : `isims.oliveconnect.entity`.
Ce document est cohérent avec `diagramme-classes-lot1.puml` : mêmes noms de champs, mêmes types, mêmes énumérations.

---

## 1. Conventions

| Sujet | Règle |
|---|---|
| Identifiant technique | `_id` de type ObjectId (champ Java `id`) |
| Identifiant lisible | champ `code` (ex. `ORCH-001`), **index unique** |
| Références | par ObjectId (`farmerId`, `orchardId`, `varietyId`...). MongoDB n'impose pas l'intégrité : le **service vérifie l'existence** du document référencé avant chaque écriture |
| Dates | type BSON `date` en base (UTC), ISO-8601 dans l'API JSON |
| Géométrie | GeoJSON `Point`, coordonnées **[longitude, latitude]**, index `2dsphere` |
| Langue | valeurs d'énumérations et noms de champs en anglais, affichage en français côté frontend |
| Origine | chaque document porte `dataOrigin` : `USER_ENTRY`, `SYNTHETIC`, `NASA_POWER`, `OPEN_DATA_TN` |
| Dates de suivi | `createdAt`, `updatedAt` sur chaque document principal |

### Énumérations

| Énumération | Valeurs |
|---|---|
| `Role` | ADMIN, FARMER, COLLECTION_MANAGER, TEAM_LEADER, LOGISTICS_MANAGER, PRESS_MANAGER |
| `FarmerStatus` | ACTIVE, INACTIVE |
| `VarietyUsage` | OIL, TABLE, DUAL |
| `IrrigationType` | RAINFED, IRRIGATED |
| `AlertType` | PEST_DISEASE, DROUGHT, FROST, FIRE, THEFT, EQUIPMENT, OTHER |
| `AlertSeverity` | LOW, MEDIUM, HIGH, CRITICAL |
| `AlertStatus` | OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, CLOSED |
| `DataOrigin` | USER_ENTRY, SYNTHETIC, NASA_POWER, OPEN_DATA_TN |

---

## 2. Vue d'ensemble des relations

| Relation | Cardinalité | Mise en œuvre |
|---|---|---|
| Farmer → Orchard | 1 → 0..* | `orchards.farmerId` (référence) |
| Orchard → Parcel | 1 → 1..* | `orchards.parcels[]` (**imbriqué**) |
| Parcel → Variety | * → 1 | `orchards.parcels[].varietyId` (référence) |
| User → Farmer | 0..1 → 0..1 | `users.farmerId`, obligatoire si `role = FARMER`, absent sinon |
| Alert → Orchard | * → 1 | `alerts.orchardId` (référence) |
| Alert → Farmer | * → 1 | `alerts.farmerId` (**copie** de `orchards.farmerId`) |
| Alert → User | * → 1 et * → 0..1 | `alerts.createdBy`, `alerts.handledBy` (références) |
| Alert → StatusChange | 1 → 0..* | `alerts.statusHistory[]` (**imbriqué**) |
| StatusChange → User | * → 1 | `statusHistory[].by` (référence) |

Un agriculteur possède au plus un compte utilisateur (index unique partiel sur `users.farmerId`).

---

## 3. Collection `users`

| Champ | Type BSON | Obligatoire | Description / contrainte |
|---|---|---|---|
| `_id` | ObjectId | oui | |
| `code` | string | oui | `USER-001`, unique |
| `email` | string | oui | unique |
| `passwordHash` | string | oui | hash BCrypt, jamais le mot de passe en clair |
| `fullName` | string | oui | |
| `role` | string | oui | enum `Role` |
| `farmerId` | ObjectId | si `role = FARMER` | référence vers `farmers._id` |
| `enabled` | bool | oui | compte actif |
| `dataOrigin` | string | oui | enum `DataOrigin` |
| `createdAt` | date | oui | |
| `updatedAt` | date | oui | |

**Index**

```javascript
db.users.createIndex({ code: 1 }, { unique: true, name: "uq_users_code" });
db.users.createIndex({ email: 1 }, { unique: true, name: "uq_users_email" });
db.users.createIndex({ farmerId: 1 },
  { unique: true, partialFilterExpression: { farmerId: { $exists: true } }, name: "uq_users_farmerId" });
db.users.createIndex({ role: 1 }, { name: "ix_users_role" });
```

**Exemple**

```json
{
  "_id": { "$oid": "665f1a000000000000000001" },
  "code": "USER-002",
  "email": "mohamed.trabelsi@oliveconnect.tn",
  "passwordHash": "$2a$10$REMPLACER_PAR_UN_HASH_BCRYPT",
  "fullName": "Mohamed Trabelsi",
  "role": "FARMER",
  "farmerId": { "$oid": "665f1b000000000000000001" },
  "enabled": true,
  "dataOrigin": "SYNTHETIC",
  "createdAt": { "$date": "2026-11-25T08:00:00Z" },
  "updatedAt": { "$date": "2026-11-25T08:00:00Z" }
}
```

---

## 4. Collection `farmers`

| Champ | Type BSON | Obligatoire | Description / contrainte |
|---|---|---|---|
| `_id` | ObjectId | oui | |
| `code` | string | oui | `FARM-001`, unique |
| `firstName` | string | oui | |
| `lastName` | string | oui | |
| `phone` | string | oui | |
| `address` | object | oui | `{ governorate, delegation, village? }` (imbriqué) |
| `status` | string | oui | enum `FarmerStatus` |
| `dataOrigin` | string | oui | enum `DataOrigin` |
| `createdAt` | date | oui | |
| `updatedAt` | date | oui | |

**Index**

```javascript
db.farmers.createIndex({ code: 1 }, { unique: true, name: "uq_farmers_code" });
db.farmers.createIndex({ lastName: 1, firstName: 1 }, { name: "ix_farmers_name" });
db.farmers.createIndex({ "address.delegation": 1 }, { name: "ix_farmers_delegation" });
```

**Exemple**

```json
{
  "_id": { "$oid": "665f1b000000000000000001" },
  "code": "FARM-001",
  "firstName": "Mohamed",
  "lastName": "Trabelsi",
  "phone": "+21620000001",
  "address": { "governorate": "Sfax", "delegation": "Sfax Sud", "village": "El Ain" },
  "status": "ACTIVE",
  "dataOrigin": "SYNTHETIC",
  "createdAt": { "$date": "2026-11-25T08:00:00Z" },
  "updatedAt": { "$date": "2026-11-25T08:00:00Z" }
}
```

---

## 5. Collection `orchards`

| Champ | Type BSON | Obligatoire | Description / contrainte |
|---|---|---|---|
| `_id` | ObjectId | oui | |
| `code` | string | oui | `ORCH-001`, unique |
| `farmerId` | ObjectId | oui | référence `farmers._id`, **valeur de référence** pour les copies |
| `name` | string | oui | |
| `delegation` | string | oui | |
| `location` | object | oui | GeoJSON Point, index `2dsphere` |
| `totalAreaHa` | double | oui | > 0 |
| `treeCount` | int | oui | >= 0 |
| `parcels` | array\<object\> | oui (1 minimum) | parcelles imbriquées, voir ci-dessous |
| `maturityLevel` | int | non | 0 à 7, utilisé par la carte (à confirmer en T04 avec le membre 3) |
| `dataOrigin` | string | oui | enum `DataOrigin` |
| `createdAt` | date | oui | |
| `updatedAt` | date | oui | |

**Sous-document `parcels[]`**

| Champ | Type BSON | Obligatoire | Description |
|---|---|---|---|
| `parcelCode` | string | oui | `P1`, `P2`... unique **dans le verger** |
| `areaHa` | double | oui | > 0 |
| `treeCount` | int | oui | >= 0 |
| `varietyId` | ObjectId | oui | référence `varieties._id` |
| `plantationYear` | int | oui | |
| `irrigation` | string | oui | enum `IrrigationType` |

Règle de cohérence vérifiée par le service : `totalAreaHa` et `treeCount` du verger sont égaux à la somme des parcelles.

**Index**

```javascript
db.orchards.createIndex({ code: 1 }, { unique: true, name: "uq_orchards_code" });
db.orchards.createIndex({ location: "2dsphere" }, { name: "geo_orchards_location" });
db.orchards.createIndex({ farmerId: 1 }, { name: "ix_orchards_farmerId" });
db.orchards.createIndex({ delegation: 1 }, { name: "ix_orchards_delegation" });
db.orchards.createIndex({ "parcels.varietyId": 1 }, { name: "ix_orchards_varietyId" });
```

**Exemple**

```json
{
  "_id": { "$oid": "665f1c000000000000000001" },
  "code": "ORCH-001",
  "farmerId": { "$oid": "665f1b000000000000000001" },
  "name": "Verger El Ain",
  "delegation": "Sfax Sud",
  "location": { "type": "Point", "coordinates": [10.7603, 34.7406] },
  "totalAreaHa": 4.5,
  "treeCount": 450,
  "parcels": [
    { "parcelCode": "P1", "areaHa": 2.5, "treeCount": 250,
      "varietyId": { "$oid": "665f1d000000000000000001" },
      "plantationYear": 1998, "irrigation": "RAINFED" },
    { "parcelCode": "P2", "areaHa": 2.0, "treeCount": 200,
      "varietyId": { "$oid": "665f1d000000000000000002" },
      "plantationYear": 2008, "irrigation": "IRRIGATED" }
  ],
  "maturityLevel": 3,
  "dataOrigin": "SYNTHETIC",
  "createdAt": { "$date": "2026-11-25T08:00:00Z" },
  "updatedAt": { "$date": "2026-11-25T08:00:00Z" }
}
```

---

## 6. Collection `varieties`

| Champ | Type BSON | Obligatoire | Description / contrainte |
|---|---|---|---|
| `_id` | ObjectId | oui | |
| `code` | string | oui | `VAR-001`, unique |
| `name` | string | oui | unique, insensible à la casse |
| `usage` | string | oui | enum `VarietyUsage` |
| `oilContentPercent` | object | non | `{ min, max }`, valeurs entre 0 et 100 |
| `harvestPeriod` | object | non | `{ startMonth, endMonth }`, mois de 1 à 12 |
| `description` | string | non | |
| `dataOrigin` | string | oui | enum `DataOrigin` |
| `createdAt` | date | oui | |
| `updatedAt` | date | oui | |

**Index**

```javascript
db.varieties.createIndex({ code: 1 }, { unique: true, name: "uq_varieties_code" });
db.varieties.createIndex({ name: 1 },
  { unique: true, collation: { locale: "fr", strength: 2 }, name: "uq_varieties_name" });
```

**Exemple** (les valeurs de teneur en huile et de période sont **indicatives** : à vérifier auprès du COI/OleaDB ou de l'Institut de l'Olivier avant la démonstration)

```json
{
  "_id": { "$oid": "665f1d000000000000000001" },
  "code": "VAR-001",
  "name": "Chemlali",
  "usage": "OIL",
  "oilContentPercent": { "min": 18.0, "max": 24.0 },
  "harvestPeriod": { "startMonth": 11, "endMonth": 1 },
  "description": "Variété dominante du Centre et du Sud tunisien.",
  "dataOrigin": "SYNTHETIC",
  "createdAt": { "$date": "2026-11-25T08:00:00Z" },
  "updatedAt": { "$date": "2026-11-25T08:00:00Z" }
}
```

Variétés du jeu de démo : Chemlali, Chetoui, Oueslati, Zalmati, Chemchali, Zarrazi, Koroneiki, Meski (`VAR-001` à `VAR-008`).

---

## 7. Collection `alerts`

| Champ | Type BSON | Obligatoire | Description / contrainte |
|---|---|---|---|
| `_id` | ObjectId | oui | |
| `code` | string | oui | `ALRT-001`, unique |
| `farmerId` | ObjectId | oui | **copie** de `orchards.farmerId`, sert au contrôle d'accès |
| `orchardId` | ObjectId | oui | référence `orchards._id` |
| `type` | string | oui | enum `AlertType` |
| `severity` | string | oui | enum `AlertSeverity` |
| `status` | string | oui | enum `AlertStatus`, `OPEN` à la création |
| `description` | string | oui | |
| `location` | object | oui | GeoJSON Point, index `2dsphere` |
| `createdBy` | ObjectId | oui | référence `users._id` |
| `handledBy` | ObjectId | non | référence `users._id`, renseigné à la prise en charge |
| `statusHistory` | array\<object\> | oui | historique imbriqué, au moins l'entrée de création |
| `dataOrigin` | string | oui | enum `DataOrigin` |
| `createdAt` | date | oui | |
| `updatedAt` | date | oui | |

**Sous-document `statusHistory[]`**

| Champ | Type BSON | Obligatoire | Description |
|---|---|---|---|
| `status` | string | oui | enum `AlertStatus` |
| `at` | date | oui | |
| `by` | ObjectId | oui | référence `users._id` |
| `comment` | string | non | |

**Transitions autorisées** : `OPEN → ACKNOWLEDGED → IN_PROGRESS → RESOLVED → CLOSED`, avec réouverture possible `RESOLVED → IN_PROGRESS`. Chaque changement ajoute une entrée dans `statusHistory` et met à jour `status` et `updatedAt`.

**Index**

```javascript
db.alerts.createIndex({ code: 1 }, { unique: true, name: "uq_alerts_code" });
db.alerts.createIndex({ location: "2dsphere" }, { name: "geo_alerts_location" });
db.alerts.createIndex({ farmerId: 1, createdAt: -1 }, { name: "ix_alerts_farmer_date" });
db.alerts.createIndex({ status: 1, severity: -1, createdAt: -1 }, { name: "ix_alerts_status_sev_date" });
db.alerts.createIndex({ orchardId: 1 }, { name: "ix_alerts_orchardId" });
```

**Exemple**

```json
{
  "_id": { "$oid": "665f1e000000000000000001" },
  "code": "ALRT-001",
  "farmerId": { "$oid": "665f1b000000000000000001" },
  "orchardId": { "$oid": "665f1c000000000000000001" },
  "type": "PEST_DISEASE",
  "severity": "HIGH",
  "status": "ACKNOWLEDGED",
  "description": "Présence de mouche de l'olive sur la parcelle P1.",
  "location": { "type": "Point", "coordinates": [10.7611, 34.7399] },
  "createdBy": { "$oid": "665f1a000000000000000002" },
  "handledBy": { "$oid": "665f1a000000000000000003" },
  "statusHistory": [
    { "status": "OPEN", "at": { "$date": "2026-11-24T07:30:00Z" },
      "by": { "$oid": "665f1a000000000000000002" }, "comment": "Signalement initial" },
    { "status": "ACKNOWLEDGED", "at": { "$date": "2026-11-24T09:10:00Z" },
      "by": { "$oid": "665f1a000000000000000003" } }
  ],
  "dataOrigin": "SYNTHETIC",
  "createdAt": { "$date": "2026-11-24T07:30:00Z" },
  "updatedAt": { "$date": "2026-11-24T09:10:00Z" }
}
```

---

## 8. Validations `$jsonSchema` (tâche T07)

Ces validations sont réunies, avec les index, dans `db/init-lot1.js` (à exécuter dans `mongosh`). Le jeu de démo est dans `db/seed/seed-lot1.js` (données dans `db/seed/*.json`). Les coordonnées acceptent `int` ou `double` car mongosh et Java peuvent produire l'un ou l'autre.

```javascript
const num = ["double", "int", "long", "decimal"];
const point = {
  bsonType: "object",
  required: ["type", "coordinates"],
  properties: {
    type: { enum: ["Point"] },
    coordinates: { bsonType: "array", minItems: 2, maxItems: 2, items: { bsonType: num } }
  }
};
const origin = { enum: ["USER_ENTRY", "SYNTHETIC", "NASA_POWER", "OPEN_DATA_TN"] };

db.createCollection("users", { validator: { $jsonSchema: {
  bsonType: "object",
  required: ["code", "email", "passwordHash", "fullName", "role", "enabled", "dataOrigin", "createdAt", "updatedAt"],
  properties: {
    code: { bsonType: "string", pattern: "^USER-[0-9]{3,}$" },
    email: { bsonType: "string", pattern: "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$" },
    passwordHash: { bsonType: "string" },
    fullName: { bsonType: "string" },
    role: { enum: ["ADMIN", "FARMER", "COLLECTION_MANAGER", "TEAM_LEADER", "LOGISTICS_MANAGER", "PRESS_MANAGER"] },
    farmerId: { bsonType: "objectId" },
    enabled: { bsonType: "bool" },
    dataOrigin: origin,
    createdAt: { bsonType: "date" },
    updatedAt: { bsonType: "date" }
  }
}}});

db.createCollection("farmers", { validator: { $jsonSchema: {
  bsonType: "object",
  required: ["code", "firstName", "lastName", "phone", "address", "status", "dataOrigin", "createdAt", "updatedAt"],
  properties: {
    code: { bsonType: "string", pattern: "^FARM-[0-9]{3,}$" },
    firstName: { bsonType: "string" },
    lastName: { bsonType: "string" },
    phone: { bsonType: "string" },
    address: {
      bsonType: "object",
      required: ["governorate", "delegation"],
      properties: {
        governorate: { bsonType: "string" },
        delegation: { bsonType: "string" },
        village: { bsonType: "string" }
      }
    },
    status: { enum: ["ACTIVE", "INACTIVE"] },
    dataOrigin: origin,
    createdAt: { bsonType: "date" },
    updatedAt: { bsonType: "date" }
  }
}}});

db.createCollection("orchards", { validator: { $jsonSchema: {
  bsonType: "object",
  required: ["code", "farmerId", "name", "delegation", "location", "totalAreaHa", "treeCount",
            "parcels", "dataOrigin", "createdAt", "updatedAt"],
  properties: {
    code: { bsonType: "string", pattern: "^ORCH-[0-9]{3,}$" },
    farmerId: { bsonType: "objectId" },
    name: { bsonType: "string" },
    delegation: { bsonType: "string" },
    location: point,
    totalAreaHa: { bsonType: num, exclusiveMinimum: true, minimum: 0 },
    treeCount: { bsonType: ["int", "long"], minimum: 0 },
    parcels: {
      bsonType: "array", minItems: 1,
      items: {
        bsonType: "object",
        required: ["parcelCode", "areaHa", "treeCount", "varietyId", "plantationYear", "irrigation"],
        properties: {
          parcelCode: { bsonType: "string" },
          areaHa: { bsonType: num, exclusiveMinimum: true, minimum: 0 },
          treeCount: { bsonType: ["int", "long"], minimum: 0 },
          varietyId: { bsonType: "objectId" },
          plantationYear: { bsonType: ["int", "long"] },
          irrigation: { enum: ["RAINFED", "IRRIGATED"] }
        }
      }
    },
    maturityLevel: { bsonType: ["int", "long"], minimum: 0, maximum: 7 },
    dataOrigin: origin,
    createdAt: { bsonType: "date" },
    updatedAt: { bsonType: "date" }
  }
}}});

db.createCollection("varieties", { validator: { $jsonSchema: {
  bsonType: "object",
  required: ["code", "name", "usage", "dataOrigin", "createdAt", "updatedAt"],
  properties: {
    code: { bsonType: "string", pattern: "^VAR-[0-9]{3,}$" },
    name: { bsonType: "string" },
    usage: { enum: ["OIL", "TABLE", "DUAL"] },
    oilContentPercent: {
      bsonType: "object", required: ["min", "max"],
      properties: {
        min: { bsonType: num, minimum: 0, maximum: 100 },
        max: { bsonType: num, minimum: 0, maximum: 100 }
      }
    },
    harvestPeriod: {
      bsonType: "object", required: ["startMonth", "endMonth"],
      properties: {
        startMonth: { bsonType: ["int", "long"], minimum: 1, maximum: 12 },
        endMonth: { bsonType: ["int", "long"], minimum: 1, maximum: 12 }
      }
    },
    description: { bsonType: "string" },
    dataOrigin: origin,
    createdAt: { bsonType: "date" },
    updatedAt: { bsonType: "date" }
  }
}}});

db.createCollection("alerts", { validator: { $jsonSchema: {
  bsonType: "object",
  required: ["code", "farmerId", "orchardId", "type", "severity", "status", "description", "location",
            "createdBy", "statusHistory", "dataOrigin", "createdAt", "updatedAt"],
  properties: {
    code: { bsonType: "string", pattern: "^ALRT-[0-9]{3,}$" },
    farmerId: { bsonType: "objectId" },
    orchardId: { bsonType: "objectId" },
    type: { enum: ["PEST_DISEASE", "DROUGHT", "FROST", "FIRE", "THEFT", "EQUIPMENT", "OTHER"] },
    severity: { enum: ["LOW", "MEDIUM", "HIGH", "CRITICAL"] },
    status: { enum: ["OPEN", "ACKNOWLEDGED", "IN_PROGRESS", "RESOLVED", "CLOSED"] },
    description: { bsonType: "string" },
    location: point,
    createdBy: { bsonType: "objectId" },
    handledBy: { bsonType: "objectId" },
    statusHistory: {
      bsonType: "array", minItems: 1,
      items: {
        bsonType: "object",
        required: ["status", "at", "by"],
        properties: {
          status: { enum: ["OPEN", "ACKNOWLEDGED", "IN_PROGRESS", "RESOLVED", "CLOSED"] },
          at: { bsonType: "date" },
          by: { bsonType: "objectId" },
          comment: { bsonType: "string" }
        }
      }
    },
    dataOrigin: origin,
    createdAt: { bsonType: "date" },
    updatedAt: { bsonType: "date" }
  }
}}});
```

Si une collection existe déjà (créée automatiquement par Spring Data), utiliser `db.runCommand({ collMod: "orchards", validator: { $jsonSchema: ... } })` à la place de `createCollection`.

---

## 9. Règles d'intégrité et d'accès (appliquées par les services)

**Vérifications à l'écriture**

| Écriture | Vérification |
|---|---|
| Création / modification d'un verger | `farmerId` existe dans `farmers` ; chaque `parcels[].varietyId` existe dans `varieties` ; `parcelCode` unique dans le verger |
| Création d'une alerte | `orchardId` existe ; `farmerId` est **recopié depuis le verger** (jamais saisi par le client) ; `createdBy` est l'utilisateur authentifié |
| Création d'un compte `FARMER` | `farmerId` obligatoire et existant ; aucun autre compte n'y est déjà lié |
| Suppression d'un agriculteur | refusée s'il a des vergers ou des alertes (passer le statut à `INACTIVE`) |
| Suppression d'une variété | refusée si elle est utilisée par une parcelle |

**Contrôle d'accès par `farmerId`**

| Rôle | Portée |
|---|---|
| `FARMER` | uniquement les vergers, alertes (et demandes) dont `farmerId` = celui du compte, déduit du jeton JWT |
| `ADMIN`, `COLLECTION_MANAGER`, `TEAM_LEADER` | lecture sur tous les agriculteurs, vergers et alertes |
| `ADMIN` | gestion des comptes, des agriculteurs, des variétés |

---

## 10. Choix de conception (pour le rapport)

| Choix | Justification |
|---|---|
| `parcels` **imbriquées** dans `orchards` | toujours lues avec le verger, en nombre limité, sans existence indépendante |
| `statusHistory` **imbriqué** dans `alerts` | historique propre à l'alerte, de taille bornée, lu avec elle |
| `farmerId` **copié** dans `alerts` | filtrage d'accès direct sans jointure ; la valeur de référence reste `orchards.farmerId` |
| Références par ObjectId plutôt qu'imbrication de `farmers` | un agriculteur est partagé entre vergers, demandes, alertes et pesées |
| Champ `code` en plus de `_id` | identifiant lisible pour l'utilisateur et le jeu de démo, sans compteur séquentiel |
| Index `2dsphere` sur `orchards.location` et `alerts.location` | recherche de proximité et couche carte |
| Index composés sur `alerts` | requêtes fréquentes : alertes d'un agriculteur par date, alertes ouvertes par gravité |

---

## 11. Correspondance Java

| Collection | Classe | Objets imbriqués |
|---|---|---|
| `users` | `User` | : |
| `farmers` | `Farmer` | `Address` |
| `orchards` | `Orchard` | `Parcel`, `GeoPoint` (ou `GeoJsonPoint` de Spring Data) |
| `varieties` | `Variety` | `OilContentRange`, `HarvestPeriod` |
| `alerts` | `Alert` | `StatusChange`, `GeoPoint` |

Pour les positions, utiliser `org.springframework.data.mongodb.core.geo.GeoJsonPoint`, qui produit exactement le format GeoJSON ci-dessus.

---

## 12. Codes du jeu de démo (à confirmer en T04)

| Entité | Codes | Remarque |
|---|---|---|
| Utilisateurs | `USER-001` à `USER-007` | un par rôle + un 2e agriculteur pour tester le filtrage ; `USER-002` lié à `FARM-001`, `USER-007` lié à `FARM-002` |
| Agriculteurs | `FARM-001` à `FARM-010` | |
| Vergers | `ORCH-001` à `ORCH-020` | 2 vergers par agriculteur (`ORCH-00n` et `ORCH-0(n+10)`) |
| Variétés | `VAR-001` à `VAR-008` | Chemlali en `VAR-001` |
| Alertes | `ALRT-001` à `ALRT-010` | |

Les `_id` du jeu de démo sont fixés (`$oid` explicites) pour que les demandes de récolte (membre 2) et les pesées (membre 3) pointent vers des documents qui existent.

---

## 13. Points à valider avec les autres membres (T04)

1. Type des références : ObjectId partout (proposé ici).
2. `orchards.maturityLevel` : champ saisi ou calculé ? Qui le met à jour ? (le membre 3 l'affiche sur la carte)
3. Champs de la couche GeoJSON des vergers consommée par la carte : `code`, `name`, `farmerId`, `delegation`, `treeCount`, `maturityLevel`, nom de la variété principale.
4. Génération des codes (dernier code + 1, nouvelle tentative en cas de doublon).
5. Énumérations communes (`DataOrigin`) et convention de langue.
