// db/check-integrity.js — vérifie la base après initialisation (T13).
// usage : mongosh "mongodb://localhost:27017" --file db/check-integrity.js
// MongoDB n'impose pas les références : ce script compte les documents de chaque collection et
// les références orphelines entre lots. Il échoue (code de sortie 1) s'il en trouve.
const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect");

const COLLECTIONS = [
    "users", "farmers", "orchards", "varieties", "alerts",                      // lot 1
    "harvestRequests", "tours", "resources", "supplies", "notifications",       // lot 2
    "presses", "weighings", "weatherObservations", "agricultureStatistics",     // lot 3
    "importJobs", "operationHistory"
];

// [collection, champ (tableau accepté), collection cible]
const REFERENCES = [
    ["users", "farmerId", "farmers"],
    ["orchards", "farmerId", "farmers"],
    ["alerts", "orchardId", "orchards"],
    ["alerts", "farmerId", "farmers"],
    ["harvestRequests", "orchardId", "orchards"],
    ["harvestRequests", "farmerId", "farmers"],
    ["harvestRequests", "tourId", "tours"],
    ["tours", "stops.harvestRequestId", "harvestRequests"],
    ["tours", "stops.orchardId", "orchards"],
    ["tours", "resourceIds", "resources"],
    ["tours", "pressId", "presses"],
    ["notifications", "userId", "users"],
    ["weighings", "tourId", "tours"],
    ["weighings", "orchardId", "orchards"],
    ["weighings", "farmerId", "farmers"],
    ["weighings", "pressId", "presses"]
];

print("Documents par collection :");
for (const c of COLLECTIONS) print("  " + c.padEnd(22) + dbo.getCollection(c).countDocuments());

let orphans = 0;
print("\nRéférences entre collections :");
for (const [from, field, to] of REFERENCES) {
    const ids = dbo.getCollection(from).distinct(field).filter(v => v !== null);
    if (ids.length === 0) continue;
    const found = dbo.getCollection(to).countDocuments({ _id: { $in: ids } });
    const missing = ids.length - found;
    orphans += missing;
    print("  " + (missing ? "ÉCHEC " : "ok    ") + `${from}.${field} -> ${to} : ${ids.length} id(s), ${missing} introuvable(s)`);
}

// Copie de farmerId : doit rester égale à celle du verger (règle commune « Copies de farmerId »)
let copies = 0;
for (const c of ["harvestRequests", "alerts", "weighings"]) {
    const bad = dbo.getCollection(c).aggregate([
        { $lookup: { from: "orchards", localField: "orchardId", foreignField: "_id", as: "o" } },
        { $unwind: "$o" },
        { $match: { $expr: { $ne: ["$farmerId", "$o.farmerId"] } } },
        { $count: "n" }
    ]).toArray();
    const n = bad.length ? bad[0].n : 0;
    copies += n;
    print("  " + (n ? "ÉCHEC " : "ok    ") + `${c}.farmerId identique à celui du verger : ${n} écart(s)`);
}

if (orphans + copies > 0) {
    throw new Error(`${orphans} référence(s) orpheline(s) et ${copies} copie(s) de farmerId incohérente(s)`);
}
print("\nIntégrité OK");
