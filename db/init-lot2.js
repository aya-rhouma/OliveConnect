// db/init-lot2.js — usage : mongosh "mongodb://localhost:27017/oliveconnect" --file db/init-lot2.js
// Lot 2 (membre 2) : harvestRequests, tours, resources, supplies, notifications.
const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)

function ensure(name, validator) {
    const opts = { validator, validationLevel: "strict", validationAction: "error" };
    if (!dbo.getCollectionNames().includes(name)) dbo.createCollection(name, opts);
    else dbo.runCommand({ collMod: name, ...opts });
}
const DEMO_ORIGINS = ["USER_ENTRY", "SYNTHETIC"];
const INT = ["int", "long"];

// ---------- harvestRequests ----------
// Workflow : DECLARED -> VALIDATED -> PLANNED -> IN_PROGRESS -> COMPLETED (CANCELLED possible avant COMPLETED).
// farmerId est recopié depuis orchards pour les agrégations et le filtrage par agriculteur.
const REQUEST_STATUSES = ["DECLARED", "VALIDATED", "PLANNED", "IN_PROGRESS", "COMPLETED", "CANCELLED"];
ensure("harvestRequests", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code", "orchardId", "farmerId", "type", "priority", "desiredDate",
            "estimatedQuantityKg", "status", "declaredAt", "statusHistory", "dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^REQ-\\d{3,6}$" },
            orchardId: { bsonType: "objectId" },
            farmerId: { bsonType: "objectId" },
            type: { enum: ["PLANNED", "URGENT"] },
            priority: { bsonType: INT, minimum: 1, maximum: 3 }, // 1 = HIGH, 2 = MEDIUM, 3 = LOW (tri croissant = plus prioritaire d'abord)
            desiredDate: { bsonType: "date" },
            estimatedQuantityKg: { bsonType: "number", minimum: 0, exclusiveMinimum: true },
            status: { enum: REQUEST_STATUSES },
            comment: { bsonType: "string", maxLength: 500 },
            tourId: { bsonType: ["objectId", "null"] },
            declaredAt: { bsonType: "date" },
            updatedAt: { bsonType: "date" },
            statusHistory: {
                bsonType: "array", minItems: 1, maxItems: 20,
                items: {
                    bsonType: "object", required: ["status", "at"],
                    properties: {
                        status: { enum: REQUEST_STATUSES },
                        at: { bsonType: "date" },
                        by: { bsonType: ["objectId", "null"] }
                    }
                }
            },
            version: { bsonType: INT, minimum: 0 },
            dataOrigin: { enum: DEMO_ORIGINS }
        }
    }
});
dbo.harvestRequests.createIndex({ code: 1 }, { unique: true });
dbo.harvestRequests.createIndex({ status: 1, priority: 1, desiredDate: 1 }); // file du responsable de collecte
dbo.harvestRequests.createIndex({ farmerId: 1, declaredAt: -1 });              // « mes demandes » (agriculteur)
dbo.harvestRequests.createIndex({ orchardId: 1, desiredDate: -1 });

// ---------- tours ----------
// Les arrêts ordonnés sont imbriqués (volume limité, toujours lus avec la tournée).
const TOUR_STATUSES = ["PLANNED", "IN_PROGRESS", "COMPLETED", "CANCELLED"];
ensure("tours", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code", "date", "status", "resourceIds", "stops", "dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^TOUR-\\d{3,6}$" },
            date: { bsonType: "date" },
            status: { enum: TOUR_STATUSES },
            teamLeaderId: { bsonType: ["objectId", "null"] },
            pressId: { bsonType: ["objectId", "null"] },
            resourceIds: { bsonType: "array", maxItems: 30, uniqueItems: true, items: { bsonType: "objectId" } },
            stops: {
                bsonType: "array", minItems: 1, maxItems: 30,
                items: {
                    bsonType: "object",
                    required: ["order", "harvestRequestId", "orchardId", "status"],
                    properties: {
                        order: { bsonType: INT, minimum: 1 },
                        harvestRequestId: { bsonType: "objectId" },
                        orchardId: { bsonType: "objectId" },
                        plannedAt: { bsonType: "date" },
                        status: { enum: ["PENDING", "DONE", "SKIPPED"] },
                        collectedQuantityKg: { bsonType: "number", minimum: 0 }
                    }
                }
            },
            startedAt: { bsonType: "date" },
            completedAt: { bsonType: "date" },
            createdAt: { bsonType: "date" },
            version: { bsonType: INT, minimum: 0 },
            dataOrigin: { enum: DEMO_ORIGINS }
        }
    }
});
dbo.tours.createIndex({ code: 1 }, { unique: true });
dbo.tours.createIndex({ date: 1, status: 1 });
dbo.tours.createIndex({ resourceIds: 1, date: 1 });          // calendrier par ressource / double réservation
dbo.tours.createIndex({ "stops.harvestRequestId": 1 });

// ---------- resources ----------
// Ouvriers, tracteurs et bennes. capacityKg est obligatoire pour une benne (taux de remplissage).
ensure("resources", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code", "type", "name", "status", "dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^RES-\\d{3,6}$" },
            type: { enum: ["WORKER", "TRACTOR", "TRAILER"] },
            name: { bsonType: "string", minLength: 2, maxLength: 120 },
            status: { enum: ["AVAILABLE", "MAINTENANCE", "UNAVAILABLE"] },
            capacityKg: { bsonType: "number", minimum: 0, exclusiveMinimum: true },
            phone: { bsonType: "string", pattern: "^\\+?[0-9 ]{8,15}$" },
            notes: { bsonType: "string", maxLength: 500 },
            updatedAt: { bsonType: "date" },
            version: { bsonType: INT, minimum: 0 },
            dataOrigin: { enum: DEMO_ORIGINS }
        }
    },
    $expr: { $or: [{ $ne: ["$type", "TRAILER"] }, { $gt: [{ $ifNull: ["$capacityKg", 0] }, 0] }] }
});
dbo.resources.createIndex({ code: 1 }, { unique: true });
dbo.resources.createIndex({ type: 1, status: 1 });

// ---------- supplies ----------
// Stocks de filets et de vibrateurs ; les approvisionnements récents sont imbriqués (bornés).
ensure("supplies", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code", "item", "label", "unit", "quantityInStock", "minimumStock", "dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^SUP-\\d{3,6}$" },
            item: { enum: ["NET", "VIBRATOR"] },
            label: { bsonType: "string", minLength: 2, maxLength: 120 },
            unit: { bsonType: "string", minLength: 1, maxLength: 20 },
            quantityInStock: { bsonType: INT, minimum: 0 },
            minimumStock: { bsonType: INT, minimum: 0 },
            movements: {
                bsonType: "array", maxItems: 100,
                items: {
                    bsonType: "object", required: ["type", "quantity", "at"],
                    properties: {
                        type: { enum: ["IN", "OUT"] },
                        quantity: { bsonType: INT, minimum: 1 },
                        at: { bsonType: "date" },
                        supplier: { bsonType: "string", maxLength: 120 },
                        tourId: { bsonType: ["objectId", "null"] },
                        by: { bsonType: ["objectId", "null"] }
                    }
                }
            },
            updatedAt: { bsonType: "date" },
            version: { bsonType: INT, minimum: 0 },
            dataOrigin: { enum: DEMO_ORIGINS }
        }
    }
});
dbo.supplies.createIndex({ code: 1 }, { unique: true });
dbo.supplies.createIndex({ item: 1 });

// ---------- notifications ----------
// Volume élevé, pas de code métier : l'_id suffit. userId référence users (lot 1).
ensure("notifications", {
    $jsonSchema: {
        bsonType: "object",
        required: ["userId", "type", "title", "message", "read", "createdAt"],
        properties: {
            userId: { bsonType: "objectId" },
            type: { enum: ["REQUEST_DECLARED", "REQUEST_STATUS_CHANGED", "TOUR_ASSIGNED", "ALERT_CREATED", "SUPPLY_LOW"] },
            title: { bsonType: "string", minLength: 1, maxLength: 120 },
            message: { bsonType: "string", minLength: 1, maxLength: 1000 },
            entityType: { bsonType: "string" },
            entityId: { bsonType: ["objectId", "null"] },
            entityCode: { bsonType: "string", pattern: "^[A-Z]{3,6}-\\d{3,6}$" }, // ex. REQ-007, affiché dans la cloche
            read: { bsonType: "bool" },
            createdAt: { bsonType: "date" },
            readAt: { bsonType: ["date", "null"] },
            dataOrigin: { enum: DEMO_ORIGINS }
        }
    }
});
dbo.notifications.createIndex({ userId: 1, read: 1, createdAt: -1 }); // cloche : non lues d'abord

print("Lot 2 : collections et index OK");
