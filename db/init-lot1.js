/*
 * OliveConnect – Lot 1 (Membre 1) : initialisation MongoDB
 * Tâche T07 : collections du lot 1, validations $jsonSchema et index.
 *
 * Collections : users, farmers, orchards, varieties, alerts
 * Référence   : docs/conception/lot1/schema-nosql-lot1.md
 *
 * Usage (depuis la racine du projet) :
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/init-lot1.js
 *
 * Le script est IDEMPOTENT : on peut le relancer sans erreur.
 *   - collection absente  -> createCollection avec validateur
 *   - collection existante -> collMod pour mettre à jour le validateur
 *   - index déjà présent   -> createIndex ne fait rien
 *
 * Remarque : Spring Data ajoute un champ "_class" aux documents. Les validateurs
 * n'utilisent pas additionalProperties:false, donc ce champ est accepté.
 */

const database = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)

// ---------------------------------------------------------------- types communs
const num = ["double", "int", "long", "decimal"];

const point = {
  bsonType: "object",
  required: ["type", "coordinates"],
  properties: {
    type: { enum: ["Point"] },
    // [longitude, latitude]
    coordinates: { bsonType: "array", minItems: 2, maxItems: 2, items: { bsonType: num } }
  }
};

const origin = { enum: ["USER_ENTRY", "SYNTHETIC", "NASA_POWER", "OPEN_DATA_TN"] };
const alertStatus = { enum: ["OPEN", "ACKNOWLEDGED", "IN_PROGRESS", "RESOLVED", "CLOSED"] };

// ---------------------------------------------------------------- validateurs
const validators = {
  users: {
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
  },

  farmers: {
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
  },

  orchards: {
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
        bsonType: "array",
        minItems: 1,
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
  },

  varieties: {
    bsonType: "object",
    required: ["code", "name", "usage", "dataOrigin", "createdAt", "updatedAt"],
    properties: {
      code: { bsonType: "string", pattern: "^VAR-[0-9]{3,}$" },
      name: { bsonType: "string" },
      usage: { enum: ["OIL", "TABLE", "DUAL"] },
      oilContentPercent: {
        bsonType: "object",
        required: ["min", "max"],
        properties: {
          min: { bsonType: num, minimum: 0, maximum: 100 },
          max: { bsonType: num, minimum: 0, maximum: 100 }
        }
      },
      harvestPeriod: {
        bsonType: "object",
        required: ["startMonth", "endMonth"],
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
  },

  alerts: {
    bsonType: "object",
    required: ["code", "farmerId", "orchardId", "type", "severity", "status", "description", "location",
               "createdBy", "statusHistory", "dataOrigin", "createdAt", "updatedAt"],
    properties: {
      code: { bsonType: "string", pattern: "^ALRT-[0-9]{3,}$" },
      farmerId: { bsonType: "objectId" },
      orchardId: { bsonType: "objectId" },
      type: { enum: ["PEST_DISEASE", "DROUGHT", "FROST", "FIRE", "THEFT", "EQUIPMENT", "OTHER"] },
      severity: { enum: ["LOW", "MEDIUM", "HIGH", "CRITICAL"] },
      status: alertStatus,
      description: { bsonType: "string" },
      location: point,
      createdBy: { bsonType: "objectId" },
      handledBy: { bsonType: "objectId" },
      statusHistory: {
        bsonType: "array",
        minItems: 1,
        items: {
          bsonType: "object",
          required: ["status", "at", "by"],
          properties: {
            status: alertStatus,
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
  }
};

// ---------------------------------------------------------------- collections
const existing = database.getCollectionNames();

Object.keys(validators).forEach(function (name) {
  const validator = { $jsonSchema: validators[name] };
  if (existing.includes(name)) {
    database.runCommand({ collMod: name, validator: validator, validationLevel: "strict", validationAction: "error" });
    print("[collMod]           " + name + " : validateur mis à jour");
  } else {
    database.createCollection(name, { validator: validator, validationLevel: "strict", validationAction: "error" });
    print("[createCollection]  " + name + " : créée avec validateur");
  }
});

// ---------------------------------------------------------------- index
// users
database.users.createIndex({ code: 1 }, { unique: true, name: "uq_users_code" });
database.users.createIndex({ email: 1 }, { unique: true, name: "uq_users_email" });
database.users.createIndex({ farmerId: 1 },
  { unique: true, partialFilterExpression: { farmerId: { $exists: true } }, name: "uq_users_farmerId" });
database.users.createIndex({ role: 1 }, { name: "ix_users_role" });

// farmers
database.farmers.createIndex({ code: 1 }, { unique: true, name: "uq_farmers_code" });
database.farmers.createIndex({ lastName: 1, firstName: 1 }, { name: "ix_farmers_name" });
database.farmers.createIndex({ "address.delegation": 1 }, { name: "ix_farmers_delegation" });

// orchards
database.orchards.createIndex({ code: 1 }, { unique: true, name: "uq_orchards_code" });
database.orchards.createIndex({ location: "2dsphere" }, { name: "geo_orchards_location" });
database.orchards.createIndex({ farmerId: 1 }, { name: "ix_orchards_farmerId" });
database.orchards.createIndex({ delegation: 1 }, { name: "ix_orchards_delegation" });
database.orchards.createIndex({ "parcels.varietyId": 1 }, { name: "ix_orchards_varietyId" });

// varieties
database.varieties.createIndex({ code: 1 }, { unique: true, name: "uq_varieties_code" });
database.varieties.createIndex({ name: 1 },
  { unique: true, collation: { locale: "fr", strength: 2 }, name: "uq_varieties_name" });

// alerts
database.alerts.createIndex({ code: 1 }, { unique: true, name: "uq_alerts_code" });
database.alerts.createIndex({ location: "2dsphere" }, { name: "geo_alerts_location" });
database.alerts.createIndex({ farmerId: 1, createdAt: -1 }, { name: "ix_alerts_farmer_date" });
database.alerts.createIndex({ status: 1, severity: -1, createdAt: -1 }, { name: "ix_alerts_status_sev_date" });
database.alerts.createIndex({ orchardId: 1 }, { name: "ix_alerts_orchardId" });

print("");
print("Initialisation du lot 1 terminée (5 collections, index créés).");

// Index pour le tri des alertes par date (T61)
db.alerts.createIndex({ createdAt: -1 }, { name: "ix_alerts_createdAt" });
db.alerts.createIndex({ status: 1, createdAt: -1 }, { name: "ix_alerts_status_createdAt" });