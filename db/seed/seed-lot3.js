// usage : mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/seed-lot3.js
const fs = require("fs");
const read = f => JSON.parse(fs.readFileSync("db/seed/" + f, "utf8"));
const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)

function loadPresses() {
    let count = 0;
    for (const p of read("presses.json")) {
        const doc = { ...p, updatedAt: new Date(p.updatedAt) };
        dbo.presses.replaceOne({ code: doc.code }, doc, { upsert: true });
        count++;
    }
    print(`Pressoirs chargés : ${count}`);
}

function applyPressCapacityFeed() {
    const feed = read("press-capacity-feed.json");
    const updatedAt = new Date(feed.generatedAt);
    let updated = 0, skipped = 0;
    for (const item of feed.items) {
        const press = dbo.presses.findOne({ code: item.pressCode });
        if (!press) {
            print(`Flux ${feed.feedId} ignoré pour ${item.pressCode} : pressoir inconnu`);
            skipped++;
            continue;
        }
        if (item.availableCapacityKg < 0 || item.availableCapacityKg > press.capacityKg) {
            print(`Flux ${feed.feedId} rejeté pour ${item.pressCode} : capacité hors limites`);
            skipped++;
            continue;
        }
        dbo.presses.updateOne({ _id: press._id }, { $set: {
            availableCapacityKg: item.availableCapacityKg,
            status: item.status,
            updatedAt
        } });
        updated++;
    }
    print(`Flux simulé ${feed.feedId} : ${updated} pressoirs actualisés, ${skipped} entrées ignorées`);
}

function loadWeatherObservations() {
    const records = read("weather-observations.json");
    for (const row of records) {
        const doc = { ...row, date: new Date(row.date), importedAt: new Date(row.importedAt) };
        dbo.weatherObservations.replaceOne(
            { locationId: doc.locationId, date: doc.date, source: doc.source }, doc, { upsert: true });
    }
    print(`Observations météo chargées : ${records.length}`);
}

function loadAgricultureStatistics() {
    const records = read("agriculture-statistics.json");
    for (const row of records) {
        const doc = { ...row, importedAt: new Date(row.importedAt) }; // le schéma exige une date, pas une chaîne
        dbo.agricultureStatistics.replaceOne({
            source: doc.source, sourceDataset: doc.sourceDataset, territory: doc.territory,
            indicator: doc.indicator, year: doc.year
        }, doc, { upsert: true });
    }
    print(`Statistiques agricoles chargées : ${records.length}`);
}

function loadImportJobs() {
    const records = read("import-jobs.json");
    for (const row of records) {
        const doc = { ...row, startedAt: new Date(row.startedAt), finishedAt: new Date(row.finishedAt) };
        dbo.importJobs.replaceOne({ source: doc.source, startedAt: doc.startedAt }, doc, { upsert: true });
    }
    print(`Historique des imports chargé : ${records.length}`);
}

function loadPressHistory() {
    const rows = read("operation-history.json");
    for (const row of rows) {
        const press = dbo.presses.findOne({ code: row.pressCode });
        if (!press) {
            print(`Historique ignoré : pressoir ${row.pressCode} introuvable`);
            continue;
        }
        const doc = {
            actorId: null,
            action: row.action,
            entityType: "PRESS",
            entityId: press._id,
            timestamp: new Date(row.timestamp),
            details: row.details,
            dataOrigin: "SYNTHETIC"
        };
        dbo.operationHistory.replaceOne({
            entityType: doc.entityType, entityId: doc.entityId,
            action: doc.action, timestamp: doc.timestamp
        }, doc, { upsert: true });
    }
    print(`Événements d'historique traités : ${rows.length}`);
}

// Les jeux de référence du lot 3 sont réexécutables (upsert sur leur clé métier).
loadPresses();
applyPressCapacityFeed();
loadWeatherObservations();
loadAgricultureStatistics();
loadImportJobs();
loadPressHistory();

// 2) Pesées (nécessitent les vergers de M1 et les tournées de M2)
let ok = 0, ko = 0;
for (const w of read("weighings.json")) {
    const orchard = dbo.orchards.findOne({ code: w.orchardCode });
    const tour    = dbo.tours.findOne({ code: w.tourCode });
    const press   = dbo.presses.findOne({ code: w.pressCode });
    if (!orchard || !tour || !press || !orchard.farmerId) {
        print(`REJET ${w.code} : référence introuvable/incomplète (verger=${!!orchard}, agriculteur=${!!(orchard && orchard.farmerId)}, tournée=${!!tour}, pressoir=${!!press})`);
        ko++; continue;
    }
    const { orchardCode, tourCode, pressCode, ...rest } = w;
    const doc = {
        ...rest,
        orchardId: orchard._id,
        farmerId: orchard.farmerId,                 // recopié depuis le verger
        tourId: tour._id,
        pressId: press._id,
        netWeightKg: w.grossWeightKg - w.tareKg,    // calculé, jamais saisi
        receivedAt: new Date(w.receivedAt)
    };
    dbo.weighings.replaceOne({ code: w.code }, doc, { upsert: true });
    ok++;
}
print(`Pesées chargées : ${ok}, rejetées : ${ko}`);
