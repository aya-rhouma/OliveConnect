// db/init-lot3.js — usage : mongosh "mongodb://localhost:27017/oliveconnect" --file db/init-lot3.js
const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)

function ensure(name, validator) {
    const opts = { validator, validationLevel: "strict", validationAction: "error" };
    if (!dbo.getCollectionNames().includes(name)) dbo.createCollection(name, opts);
    else dbo.runCommand({ collMod: name, ...opts });
}
const ORIGINS = ["USER_ENTRY","SYNTHETIC","NASA_POWER","OPEN_DATA_TN","INS","INM","FAOSTAT","OSM"];

// ---------- presses ----------
ensure("presses", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code","name","location","capacityKg","availableCapacityKg","status","dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^PRESS-\\d{3,6}$" },
            name: { bsonType: "string", minLength: 2, maxLength: 120 },
            location: { bsonType: "object", required: ["type","coordinates"],
                properties: { type: { enum: ["Point"] },
                    coordinates: { bsonType: "array", minItems: 2, maxItems: 2,
                        items: { bsonType: "number" } } } },
            capacityKg: { bsonType: "number", minimum: 0, exclusiveMinimum: true },
            availableCapacityKg: { bsonType: "number", minimum: 0 },
            status: { enum: ["ACTIVE","INACTIVE","MAINTENANCE"] },
            openingHours: { bsonType: "object", required: ["openAt", "closeAt"],
                properties: {
                    openAt: { bsonType: "string", pattern: "^([01]\\d|2[0-3]):[0-5]\\d$" },
                    closeAt: { bsonType: "string", pattern: "^([01]\\d|2[0-3]):[0-5]\\d$" }
                } },
            updatedAt: { bsonType: "date" },
            dataOrigin: { enum: ORIGINS }
        }
    },
    $expr: { $and: [
        { $lte: ["$availableCapacityKg", "$capacityKg"] },
        { $gte: [{ $arrayElemAt: ["$location.coordinates", 0] }, -180] },
        { $lte: [{ $arrayElemAt: ["$location.coordinates", 0] }, 180] },
        { $gte: [{ $arrayElemAt: ["$location.coordinates", 1] }, -90] },
        { $lte: [{ $arrayElemAt: ["$location.coordinates", 1] }, 90] }
    ] } // capacité disponible <= totale et coordonnées [longitude, latitude] valides
});
dbo.presses.createIndex({ code: 1 }, { unique: true });
dbo.presses.createIndex({ location: "2dsphere" });

// ---------- weighings ----------
ensure("weighings", {
    $jsonSchema: {
        bsonType: "object",
        required: ["code","tourId","orchardId","farmerId","pressId",
            "grossWeightKg","tareKg","netWeightKg","quality","receivedAt","dataOrigin"],
        properties: {
            code: { bsonType: "string", pattern: "^WEIGH-\\d{3,6}$" },
            tourId: { bsonType: "objectId" }, orchardId: { bsonType: "objectId" },
            farmerId: { bsonType: "objectId" }, pressId: { bsonType: "objectId" },
            grossWeightKg: { bsonType: "number", minimum: 0, exclusiveMinimum: true },
            tareKg: { bsonType: "number", minimum: 0 },
            netWeightKg: { bsonType: "number", minimum: 0 },
            quality: { enum: ["A","B","C"] },
            receivedAt: { bsonType: "date" },
            recordedBy: { bsonType: "objectId" },
            dataOrigin: { enum: ["USER_ENTRY","SYNTHETIC"] }
        }
    },
    $expr: { $and: [
            { $lte: ["$tareKg", "$grossWeightKg"] },
            { $lte: [ { $abs: { $subtract: ["$netWeightKg", { $subtract: ["$grossWeightKg","$tareKg"] }] } }, 0.001 ] }
        ] }
});
dbo.weighings.createIndex({ code: 1 }, { unique: true });
dbo.weighings.createIndex({ tourId: 1, receivedAt: -1 });
dbo.weighings.createIndex({ orchardId: 1, receivedAt: -1 });
dbo.weighings.createIndex({ pressId: 1, receivedAt: -1 });
dbo.weighings.createIndex({ receivedAt: 1 });

// ---------- weatherObservations ----------
ensure("weatherObservations", {
    $jsonSchema: {
        bsonType: "object",
        required: ["locationId","date","source","requestLat","requestLon","importedAt","dataOrigin"],
        properties: {
            locationId: { bsonType: "string", minLength: 1 }, date: { bsonType: "date" },
            source: { enum: ["NASA_POWER","INM"] },
            t2mC: { bsonType: "number" }, t2mMaxC: { bsonType: "number" }, t2mMinC: { bsonType: "number" },
            precipitationMm: { bsonType: "number", minimum: 0 },          // rejette -999
            humidityPct: { bsonType: "number", minimum: 0, maximum: 100 },
            windSpeedMs: { bsonType: "number", minimum: 0 },
            requestLat: { bsonType: "number", minimum: -90, maximum: 90 }, requestLon: { bsonType: "number", minimum: -180, maximum: 180 },
            importedAt: { bsonType: "date" }, dataOrigin: { enum: ORIGINS }
        }
    }
});
dbo.weatherObservations.createIndex({ locationId: 1, date: 1, source: 1 }, { unique: true });

// ---------- agricultureStatistics ----------
ensure("agricultureStatistics", {
    $jsonSchema: {
        bsonType: "object",
        required: ["territory","indicator","year","value","unit","source","sourceDataset","importedAt","dataOrigin"],
        properties: {
            territory: { bsonType: "string", minLength: 1 }, territoryLevel: { bsonType: "string" },
            indicator: { bsonType: "string", minLength: 1 },
            year: { bsonType: ["int","long"], minimum: 1900, maximum: 2100 },
            value: { bsonType: "number" }, unit: { bsonType: "string", minLength: 1 },
            source: { bsonType: "string", minLength: 1 }, sourceDataset: { bsonType: "string", minLength: 1 },
            importedAt: { bsonType: "date" }, dataOrigin: { enum: ORIGINS }
        }
    }
});
dbo.agricultureStatistics.createIndex(
    { source: 1, sourceDataset: 1, territory: 1, indicator: 1, year: 1 }, { unique: true });
dbo.agricultureStatistics.createIndex({ indicator: 1, territory: 1, year: 1 });

// ---------- importJobs ----------
ensure("importJobs", {
    $jsonSchema: {
        bsonType: "object",
        required: ["source","startedAt","status","readCount","insertedCount","updatedCount","rejectedCount"],
        properties: {
            source: { bsonType: "string", minLength: 1 }, startedAt: { bsonType: "date" }, finishedAt: { bsonType: "date" },
            status: { enum: ["RUNNING","SUCCESS","PARTIAL","FAILED"] },
            readCount: { bsonType: ["int","long"], minimum: 0 }, insertedCount: { bsonType: ["int","long"], minimum: 0 },
            updatedCount: { bsonType: ["int","long"], minimum: 0 }, rejectedCount: { bsonType: ["int","long"], minimum: 0 },
            errors: { bsonType: "array", maxItems: 50, items: { bsonType: "string", maxLength: 1000 } },
            triggeredBy: { bsonType: "string" }
        }
    }
});
dbo.importJobs.createIndex({ source: 1, startedAt: -1 });

// ---------- operationHistory ----------
ensure("operationHistory", {
    $jsonSchema: {
        bsonType: "object",
        required: ["actorId","action","entityType","entityId","timestamp"],
        properties: {
            actorId: { bsonType: ["objectId","null"] },   // null = action système (scheduler d'import)
            action: { bsonType: "string", minLength: 1 }, entityType: { bsonType: "string", minLength: 1 },
            entityId: { bsonType: "objectId" }, timestamp: { bsonType: "date" },
            details: { bsonType: "object" }, dataOrigin: { enum: ORIGINS }
        }
    }
});
dbo.operationHistory.createIndex({ entityType: 1, entityId: 1, timestamp: -1 });

print("Lot 3 : collections et index OK");
