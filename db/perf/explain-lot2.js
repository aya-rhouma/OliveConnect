// db/perf/explain-lot2.js — T62 : effet des index du lot 2 mesuré avec explain("executionStats").
//
// Génère un volume réaliste de demandes de récolte et de tournées dans une base DÉDIÉE, puis compare
// pour les 5 requêtes principales du lot 2 le plan avec index et un parcours complet forcé
// (hint {$natural: 1}). Résultat : un tableau Markdown, à reprendre dans le rapport (T74/T75).
//
// Usage, depuis la racine du dépôt (la base est créée par init-lot2.js) :
//   mongosh "mongodb://localhost:27017" --eval "globalThis.OC_DB='oliveconnect_perf'" --file db/init-lot2.js
//   mongosh "mongodb://localhost:27017" --eval "globalThis.OC_DB='oliveconnect_perf'" --file db/perf/explain-lot2.js
// Volume : --eval "globalThis.OC_DB='oliveconnect_perf'; globalThis.OC_PERF_COUNT=100000" (défaut 100 000 demandes).
//
// Le générateur T58 du lot 3 est limité à ~50 documents (un par localité réelle de Sfax) et toutes ses
// demandes sont terminées : trop peu et trop uniforme pour que explain() montre l'effet d'un index.

const DB_NAME = typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect_perf";
if (DB_NAME === "oliveconnect") {
    throw new Error("Refus : ce script génère 100 000 demandes. Utilisez une base dédiée (OC_DB='oliveconnect_perf').");
}
const dbo = db.getSiblingDB(DB_NAME);
const COUNT = typeof OC_PERF_COUNT !== "undefined" ? OC_PERF_COUNT : 100000;
const STOPS_PER_TOUR = 10, FARMERS = 2000, ORCHARDS = 5000, RESOURCES = 300, BATCH = 5000;
const NOW = new Date("2026-12-01T00:00:00Z"); // date de référence fixe : résultats reproductibles
const DAY = 86400000;

for (const [coll, name] of [["harvestRequests", "status_1_priority_1_desiredDate_1"], ["tours", "resourceIds_1_date_1"]]) {
    if (!dbo.getCollection(coll).getIndexes().some(i => i.name === name)) {
        throw new Error(`Index ${coll}.${name} absent : lancez d'abord db/init-lot2.js sur ${DB_NAME}.`);
    }
}

// ------------------------------------------------------------------ génération
// Générateur pseudo-aléatoire à graine fixe (mulberry32) : mêmes données à chaque exécution.
let seed = 20261201;
function rnd() {
    seed |= 0; seed = seed + 0x6D2B79F5 | 0;
    let t = Math.imul(seed ^ seed >>> 15, 1 | seed);
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
    return ((t ^ t >>> 14) >>> 0) / 4294967296;
}
const pick = n => Math.floor(rnd() * n);
const oid = (prefix, n) => new ObjectId(prefix + n.toString(16).padStart(24 - prefix.length, "0"));
const farmerId = k => oid("f1", k);
const orchardId = k => oid("0c", k);
const resourceId = k => oid("e5", k);

/** Date de récolte : saisons oct.–janv. de 2024 à 2026, plus quelques demandes à venir. */
function harvestDate() {
    const season = pick(3);                                   // 2024-25, 2025-26, 2026-27
    const start = Date.UTC(2024 + season, 9, 15);             // 15 octobre
    return new Date(start + pick(110) * DAY);
}

function generate() {
    print(`Génération de ${COUNT} demandes et des tournées associées dans ${DB_NAME}…`);
    dbo.harvestRequests.deleteMany({});
    dbo.tours.deleteMany({});
    let requests = [], tours = [], inTour = [], tourSeq = 0, total = 0;

    const flushTour = () => {
        if (!inTour.length) return;
        const date = inTour[0].desiredDate;
        const status = date < new Date(NOW.getTime() - DAY) ? "COMPLETED"
            : date <= new Date(NOW.getTime() + DAY) ? "IN_PROGRESS" : "PLANNED";
        const tourId = oid("70", tourSeq);
        const crew = new Set();
        while (crew.size < 4) crew.add(pick(RESOURCES));
        tours.push({ _id: tourId, code: "TOUR-" + (100000 + tourSeq), date, status, teamLeaderId: null, pressId: null,
            resourceIds: [...crew].map(resourceId),
            stops: inTour.map((r, i) => ({ order: NumberInt(i + 1), harvestRequestId: r._id, orchardId: r.orchardId,
                status: status === "COMPLETED" ? "DONE" : "PENDING",
                ...(status === "COMPLETED" ? { collectedQuantityKg: r.estimatedQuantityKg } : {}) })),
            createdAt: date, version: NumberLong("0"), dataOrigin: "SYNTHETIC" });
        for (const r of inTour) {
            r.tourId = tourId;
            r.status = status === "COMPLETED" ? "COMPLETED" : status;
            r.statusHistory.push({ status: "PLANNED", at: date, by: null });
            if (status !== "PLANNED") r.statusHistory.push({ status: "IN_PROGRESS", at: date, by: null });
            if (status === "COMPLETED") r.statusHistory.push({ status: "COMPLETED", at: date, by: null });
            requests.push(r);
        }
        inTour = [];
        tourSeq++;
    };
    const flush = (force) => {
        if (requests.length >= BATCH || force) {
            if (requests.length) dbo.harvestRequests.insertMany(requests, { ordered: false });
            total += requests.length;
            requests = [];
        }
        if (tours.length >= BATCH / STOPS_PER_TOUR || force) {
            if (tours.length) dbo.tours.insertMany(tours, { ordered: false });
            tours = [];
        }
    };

    for (let i = 0; i < COUNT; i++) {
        const orchard = pick(ORCHARDS);
        const desiredDate = harvestDate();
        const declaredAt = new Date(desiredDate.getTime() - (1 + pick(10)) * DAY);
        const r = { _id: oid("5e", i), code: "REQ-" + (100000 + i), orchardId: orchardId(orchard),
            farmerId: farmerId(orchard % FARMERS), type: rnd() < 0.15 ? "URGENT" : "PLANNED",
            priority: NumberInt(1 + pick(3)), desiredDate, estimatedQuantityKg: 300 + pick(4700),
            declaredAt, updatedAt: declaredAt, tourId: null,
            statusHistory: [{ status: "DECLARED", at: declaredAt, by: null }],
            version: NumberLong("0"), dataOrigin: "SYNTHETIC" };
        const draw = rnd();
        const future = desiredDate > NOW;
        if (draw < 0.05) {                                       // 5 % annulées
            r.status = "CANCELLED";
            r.statusHistory.push({ status: "CANCELLED", at: declaredAt, by: null });
            requests.push(r);
        } else if (future && draw < 0.55) {                      // à venir : en attente de traitement
            r.status = draw < 0.30 ? "DECLARED" : "VALIDATED";
            if (r.status === "VALIDATED") r.statusHistory.push({ status: "VALIDATED", at: declaredAt, by: null });
            requests.push(r);
        } else {                                                 // les autres partent en tournée
            r.statusHistory.push({ status: "VALIDATED", at: declaredAt, by: null });
            inTour.push(r);
            if (inTour.length === STOPS_PER_TOUR) flushTour();
        }
        flush(false);
    }
    flushTour();
    flush(true);
    print(`  ${dbo.harvestRequests.countDocuments()} demandes, ${dbo.tours.countDocuments()} tournées générées.`);
}

if (dbo.harvestRequests.countDocuments() !== COUNT) generate();
else print(`${COUNT} demandes déjà présentes dans ${DB_NAME} : génération ignorée.`);

// ------------------------------------------------------------------ mesures
/** Résumé d'un plan : « FETCH > IXSCAN(nom) », SORT signalé (tri en mémoire). */
function planSummary(stage) {
    const parts = [];
    for (let s = stage; s; s = s.inputStage || (s.inputStages && s.inputStages[0])) {
        parts.push(s.stage === "IXSCAN" ? `IXSCAN(${s.indexName})` : s.stage);
    }
    return parts.join(" > ");
}

/** Meilleur de 3 exécutions (le premier passage charge les pages en mémoire). */
function measure(cursorFactory) {
    let best = null;
    for (let i = 0; i < 3; i++) {
        const e = cursorFactory().explain("executionStats");
        const s = e.executionStats;
        if (!best || s.executionTimeMillis < best.ms) {
            best = { ms: s.executionTimeMillis, returned: s.nReturned, keys: s.totalKeysExamined,
                docs: s.totalDocsExamined, plan: planSummary(e.queryPlanner.winningPlan.queryPlan || e.queryPlanner.winningPlan) };
        }
    }
    return best;
}

const sampleFarmer = farmerId(42);
const sampleResource = resourceId(7);
const busyTour = dbo.tours.find({ status: "PLANNED" }).sort({ date: 1 }).limit(1).next()
    || dbo.tours.findOne();
const sampleRequest = busyTour.stops[3 % busyTour.stops.length].harvestRequestId;

const QUERIES = [
    { name: "File du responsable (T48) : DECLARED/VALIDATED triées par priorité puis date",
      index: "status_1_priority_1_desiredDate_1",
      run: hint => dbo.harvestRequests.find({ status: { $in: ["DECLARED", "VALIDATED"] } })
          .sort({ priority: 1, desiredDate: 1 }).hint(hint ?? "status_1_priority_1_desiredDate_1") },
    { name: "File du responsable, 50 premières (si l'API était paginée)",
      index: "status_1_priority_1_desiredDate_1",
      run: hint => dbo.harvestRequests.find({ status: { $in: ["DECLARED", "VALIDATED"] } })
          .sort({ priority: 1, desiredDate: 1 }).limit(50).hint(hint ?? "status_1_priority_1_desiredDate_1") },
    { name: "« Mes demandes » d'un agriculteur (T44), 20 plus récentes",
      index: "farmerId_1_declaredAt_-1",
      run: hint => dbo.harvestRequests.find({ farmerId: sampleFarmer }).sort({ declaredAt: -1 }).limit(20)
          .hint(hint ?? "farmerId_1_declaredAt_-1") },
    { name: "Calendrier d'une ressource sur 3 mois (T37/T41)",
      index: "resourceIds_1_date_1",
      run: hint => dbo.tours.find({ resourceIds: sampleResource,
          date: { $gte: new Date("2025-10-01T00:00:00Z"), $lte: new Date("2025-12-31T00:00:00Z") } })
          .hint(hint ?? "resourceIds_1_date_1") },
    { name: "Tournées actives d'un jour (double réservation, T34)",
      index: "date_1_status_1",
      run: hint => dbo.tours.find({ date: busyTour.date, status: { $in: ["PLANNED", "IN_PROGRESS"] } })
          .hint(hint ?? "date_1_status_1") },
    { name: "Tournée d'une demande (traçabilité)",
      index: "stops.harvestRequestId_1",
      run: hint => dbo.tours.find({ "stops.harvestRequestId": sampleRequest })
          .hint(hint ?? "stops.harvestRequestId_1") },
];

print(`\nBase ${DB_NAME} : ${dbo.harvestRequests.countDocuments()} demandes, ${dbo.tours.countDocuments()} tournées.\n`);
print("| Requête | Plan | Résultats | Clés examinées | Documents examinés | Temps (ms) |");
print("|---|---|---:|---:|---:|---:|");
const results = [];
for (const q of QUERIES) {
    const withIndex = measure(() => q.run());
    const scan = measure(() => q.run({ $natural: 1 }));
    if (withIndex.returned !== scan.returned) {
        throw new Error(`Résultats différents avec et sans index pour « ${q.name} »`);
    }
    results.push({ q, withIndex, scan });
    print(`| ${q.name} — **avec index** | ${withIndex.plan} | ${withIndex.returned} | ${withIndex.keys} | ${withIndex.docs} | ${withIndex.ms} |`);
    print(`| ${q.name} — sans index | ${scan.plan} | ${scan.returned} | ${scan.keys} | ${scan.docs} | ${scan.ms} |`);
}

print("\nSynthèse (documents examinés et temps, sans index → avec index) :");
for (const { q, withIndex, scan } of results) {
    const ratio = withIndex.docs ? (scan.docs / withIndex.docs).toFixed(0) : "∞";
    const sorted = withIndex.plan.includes("SORT") && !withIndex.plan.includes("SORT_MERGE") ? " ; tri en mémoire" : "";
    print(`- ${q.name} : ${scan.docs} → ${withIndex.docs} documents (÷${ratio}), ${scan.ms} → ${withIndex.ms} ms${sorted}`);
}
