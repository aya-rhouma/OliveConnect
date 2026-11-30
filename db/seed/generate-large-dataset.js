// Générateur T58 : 50 documents par collection par défaut (orchards, harvestRequests,
// alerts, weighings), plus les tournées nécessaires aux références des pesées.
// Usage : mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/generate-large-dataset.js
// Taille personnalisée : --eval "var OC_GENERATOR_COUNT = 100" avant --file.
// Le script est relançable et n'efface aucune donnée existante.

const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect");
const fs = require("fs");
const localities = JSON.parse(fs.readFileSync("db/seed/sfax-localities.json", "utf8"));
const TOTAL = typeof OC_GENERATOR_COUNT !== "undefined" ? OC_GENERATOR_COUNT : 50;
const BATCH_SIZE = 1000;
const CODE_START = 900000;
const TOUR_SIZE = 30;
const startDate = new Date("2024-01-01T00:00:00Z");

if (!Number.isInteger(TOTAL) || TOTAL < 1 || CODE_START + TOTAL - 1 > 999999) {
    throw new Error("OC_GENERATOR_COUNT doit être compris entre 1 et 100000.");
}

const farmers = dbo.farmers.find({ dataOrigin: "SYNTHETIC" }).toArray();
const varieties = dbo.varieties.find({ dataOrigin: "SYNTHETIC" }).toArray();
const presses = dbo.presses.find({ dataOrigin: "SYNTHETIC", status: "ACTIVE" }).toArray();
const actor = dbo.users.findOne({ role: "ADMIN" }, { _id: 1 });

if (!farmers.length || !varieties.length || !presses.length || !actor) {
    throw new Error("Référentiels manquants : initialisez les lots 1, 2 et 3, puis chargez les seeds avant T58.");
}
if (TOTAL > localities.length) {
    throw new Error("Le fichier de localités réelles contient " + localities.length + " points; volume demandé : " + TOTAL + ".");
}

function idFor(namespace, n) {
    return new ObjectId(namespace + "0000000000000000" + n.toString().padStart(6, "0"));
}

function code(prefix, n) {
    return prefix + "-" + (CODE_START + n).toString();
}

function flush(collection, docs) {
    if (!docs.length) return;
    collection.bulkWrite(docs.map(doc => ({ replaceOne: { filter: { _id: doc._id }, replacement: doc, upsert: true } })), { ordered: false });
    docs.length = 0;
}

const orchards = dbo.orchards;
const requests = dbo.harvestRequests;
const alerts = dbo.alerts;
const weighings = dbo.weighings;
const tours = dbo.tours;
let orchardBatch = [], requestBatch = [], alertBatch = [], weighingBatch = [], tourBatch = [];
let generatedTours = 0;

for (let offset = 0; offset < TOTAL; offset += BATCH_SIZE) {
    const end = Math.min(offset + BATCH_SIZE, TOTAL);
    for (let i = offset; i < end; i++) {
        const sequence = CODE_START + i;
        const farmer = farmers[i % farmers.length];
        const variety = varieties[i % varieties.length];
        const press = presses[i % presses.length];
        const orchardId = idFor("58", sequence);
        const requestId = idFor("59", sequence);
        const alertId = idFor("5a", sequence);
        const weighingId = idFor("5b", sequence);
        const tourIndex = Math.floor(i / TOUR_SIZE);
        const tourCode = code("TOUR", tourIndex);
        const tourId = idFor("5c", CODE_START + tourIndex);
        const day = new Date(startDate.getTime() + (i % 1095) * 86400000);
        const locality = localities[i];
        const longitude = locality.longitude;
        const latitude = locality.latitude;
        const area = 1 + (i % 90) / 10;
        const treeCount = 80 + (i % 900);
        const netWeightKg = 300 + (i % 4700);
        const tareKg = 180 + (i % 220);
        const createdBy = actor._id;

        orchardBatch.push({ _id: orchardId, code: code("ORCH", i), farmerId: farmer._id,
            name: "Verger synthétique " + sequence + " — " + locality.name,
            delegation: locality.delegation,
            location: { type: "Point", coordinates: [longitude, latitude] },
            totalAreaHa: area, treeCount,
            parcels: [{ parcelCode: "P1", areaHa: area, treeCount, varietyId: variety._id,
                plantationYear: 1990 + (i % 35), irrigation: i % 3 === 0 ? "IRRIGATED" : "RAINFED" }],
            maturityLevel: i % 8, dataOrigin: "SYNTHETIC", createdAt: day, updatedAt: day });

        requestBatch.push({ _id: requestId, code: code("REQ", i), orchardId, farmerId: farmer._id,
            type: i % 5 === 0 ? "URGENT" : "PLANNED", priority: 1 + (i % 3),
            desiredDate: day, estimatedQuantityKg: netWeightKg, status: "COMPLETED",
            tourId, declaredAt: day, updatedAt: day,
            statusHistory: [{ status: "DECLARED", at: day, by: null },
                { status: "VALIDATED", at: day, by: createdBy },
                { status: "PLANNED", at: day, by: createdBy },
                { status: "IN_PROGRESS", at: day, by: createdBy },
                { status: "COMPLETED", at: day, by: createdBy }],
            version: NumberLong("0"), dataOrigin: "SYNTHETIC" });

        alertBatch.push({ _id: alertId, code: code("ALRT", i), farmerId: farmer._id, orchardId,
            type: ["PEST_DISEASE", "DROUGHT", "FROST", "FIRE", "OTHER"][i % 5],
            severity: ["LOW", "MEDIUM", "HIGH", "CRITICAL"][i % 4],
            status: "OPEN", description: "Alerte synthétique " + sequence,
            location: { type: "Point", coordinates: [longitude, latitude] }, createdBy,
            statusHistory: [{ status: "OPEN", at: day, by: createdBy }],
            dataOrigin: "SYNTHETIC", createdAt: day, updatedAt: day });

        const grossWeightKg = netWeightKg + tareKg;
        weighingBatch.push({ _id: weighingId, code: code("WEIGH", i), tourId, orchardId,
            farmerId: farmer._id, pressId: press._id, grossWeightKg, tareKg, netWeightKg,
            quality: ["A", "B", "C"][i % 3], receivedAt: day, recordedBy: createdBy,
            dataOrigin: "SYNTHETIC" });

        if ((i + 1) % TOUR_SIZE === 0 || i === TOTAL - 1) {
            const first = tourIndex * TOUR_SIZE;
            const stopCount = i - first + 1;
            const stops = [];
            for (let j = 0; j < stopCount; j++) {
                const requestSequence = first + j;
                stops.push({ order: j + 1, harvestRequestId: idFor("59", CODE_START + requestSequence),
                    orchardId: idFor("58", CODE_START + requestSequence), plannedAt: day,
                    status: "DONE", collectedQuantityKg: 300 + (requestSequence % 4700) });
            }
            tourBatch.push({ _id: tourId, code: tourCode, date: day, status: "COMPLETED",
                teamLeaderId: null, pressId: press._id, resourceIds: [], stops,
                startedAt: day, completedAt: day, createdAt: day, version: NumberLong("0"),
                dataOrigin: "SYNTHETIC" });
            generatedTours++;
        }
    }

    flush(orchards, orchardBatch);
    flush(requests, requestBatch);
    flush(alerts, alertBatch);
    flush(weighings, weighingBatch);
    flush(tours, tourBatch);
    print("Progression T58 : " + end + "/" + TOTAL + " enregistrements traités par collection");
}

print("T58 terminé : " + TOTAL + " vergers sur des localités réelles de Sfax, " + TOTAL +
    " demandes, " + TOTAL + " alertes, " + TOTAL + " pesées et " + generatedTours + " tournées synthétiques.");
