// usage : mongosh "mongodb://localhost:27017/oliveconnect" --file db/seed/seed-lot2.js
// Réexécutable : chaque document est remplacé à partir de sa clé métier (code).
const fs = require("fs");
const read = f => JSON.parse(fs.readFileSync("db/seed/" + f, "utf8"));
const dbo = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)
const d = s => (s ? new Date(s) : undefined);
const PRIORITY_RANK = { HIGH: 1, MEDIUM: 2, LOW: 3 }; // même correspondance que l'enum Java Priority
const clean = o => Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));

// Upsert qui conserve l'_id existant, pour ne pas casser les références des autres lots.
function upsertByCode(coll, doc) {
    const existing = coll.findOne({ code: doc.code }, { _id: 1 });
    if (existing) coll.replaceOne({ _id: existing._id }, doc);
    else coll.insertOne(doc);
    return coll.findOne({ code: doc.code }, { _id: 1 })._id;
}

function loadResourcesAndSupplies() {
    const feed = read("resources.json");
    const updatedAt = d(feed.generatedAt);
    for (const r of feed.resources) {
        upsertByCode(dbo.resources, clean({ ...r, updatedAt, version: NumberLong("0"), dataOrigin: feed.dataOrigin }));
    }
    for (const s of feed.supplies) {
        const movements = (s.movements || []).map(m => {
            const tour = m.tourCode ? dbo.tours.findOne({ code: m.tourCode }, { _id: 1 }) : null;
            return clean({ type: m.type, quantity: NumberInt(m.quantity), at: d(m.at), supplier: m.supplier,
                tourId: tour ? tour._id : undefined });
        });
        upsertByCode(dbo.supplies, {
            code: s.code, item: s.item, label: s.label, unit: s.unit,
            quantityInStock: NumberInt(s.quantityInStock), minimumStock: NumberInt(s.minimumStock),
            movements, updatedAt, version: NumberLong("0"), dataOrigin: feed.dataOrigin
        });
    }
    print(`Flux simulé ${feed.feedId} : ${feed.resources.length} ressources, ${feed.supplies.length} stocks`);
}

function loadHarvestRequests() {
    let loaded = 0, skipped = 0;
    for (const r of read("harvest-requests.json")) {
        const orchard = dbo.orchards.findOne({ code: r.orchardCode }, { _id: 1, farmerId: 1 });
        if (!orchard || !orchard.farmerId) {
            print(`Demande ${r.code} ignorée : verger ${r.orchardCode} absent (lot 1 non chargé ?)`);
            skipped++;
            continue;
        }
        const history = r.history.map(([status, at]) => ({ status, at: d(at), by: null }));
        upsertByCode(dbo.harvestRequests, clean({
            code: r.code, orchardId: orchard._id, farmerId: orchard.farmerId,
            type: r.type, priority: NumberInt(PRIORITY_RANK[r.priority]), desiredDate: d(r.desiredDate),
            estimatedQuantityKg: r.estimatedQuantityKg, status: r.status, comment: r.comment,
            tourId: null, declaredAt: d(r.declaredAt), updatedAt: history[history.length - 1].at,
            statusHistory: history, version: NumberLong("0"), dataOrigin: "SYNTHETIC"
        }));
        loaded++;
    }
    print(`Demandes de récolte chargées : ${loaded}, ignorées : ${skipped}`);
}

function loadTours() {
    let loaded = 0, skipped = 0;
    for (const t of read("tours.json")) {
        const reqs = t.stops.map(s => dbo.harvestRequests.findOne({ code: s.requestCode }, { _id: 1, orchardId: 1 }));
        const missing = t.stops.filter((s, i) => !reqs[i]).map(s => s.requestCode);
        if (missing.length) {
            print(`Tournée ${t.code} ignorée : demande(s) ${missing.join(", ")} absente(s)`);
            skipped++;
            continue;
        }
        const stops = t.stops.map((s, i) => clean({ order: NumberInt(s.order), harvestRequestId: reqs[i]._id,
            orchardId: reqs[i].orchardId, plannedAt: d(s.plannedAt), status: s.status,
            collectedQuantityKg: s.collectedQuantityKg }));
        const resourceIds = [];
        for (const code of t.resourceCodes) {
            const res = dbo.resources.findOne({ code }, { _id: 1 });
            if (res) resourceIds.push(res._id);
            else print(`Tournée ${t.code} : ressource ${code} inconnue, retirée`);
        }
        const press = t.pressCode ? dbo.presses.findOne({ code: t.pressCode }, { _id: 1 }) : null;
        const tourId = upsertByCode(dbo.tours, clean({
            code: t.code, date: d(t.date), status: t.status, teamLeaderId: null,
            pressId: press ? press._id : null, resourceIds, stops,
            startedAt: d(t.startedAt), completedAt: d(t.completedAt), createdAt: d(t.date),
            version: NumberLong("0"), dataOrigin: "SYNTHETIC"
        }));
        dbo.harvestRequests.updateMany({ _id: { $in: stops.map(s => s.harvestRequestId) } }, { $set: { tourId } });
        loaded++;
    }
    print(`Tournées chargées : ${loaded}, ignorées : ${skipped}`);
}

// Destinataire « FARMER_OF:REQ-xxx » = compte utilisateur de l'agriculteur de la demande.
// Hypothèse à confirmer avec le lot 1 (T04) : users porte un champ farmerId.
function loadNotifications() {
    let loaded = 0, skipped = 0;
    for (const n of read("notifications.json")) {
        const reqCode = n.recipient.replace("FARMER_OF:", "");
        const req = dbo.harvestRequests.findOne({ code: reqCode }, { _id: 1, farmerId: 1 });
        const user = req ? dbo.users.findOne({ farmerId: req.farmerId }, { _id: 1 }) : null;
        if (!user) {
            print(`Notification « ${n.title} » ignorée : aucun utilisateur pour ${reqCode}`);
            skipped++;
            continue;
        }
        const doc = clean({ userId: user._id, type: n.type, title: n.title, message: n.message,
            entityType: n.entityType, entityId: req._id, entityCode: n.entityCode, read: n.read, createdAt: d(n.createdAt),
            readAt: n.readAt ? d(n.readAt) : null, dataOrigin: "SYNTHETIC" });
        dbo.notifications.replaceOne({ userId: doc.userId, type: doc.type, entityId: doc.entityId, createdAt: doc.createdAt },
            doc, { upsert: true });
        loaded++;
    }
    print(`Notifications chargées : ${loaded}, ignorées : ${skipped}`);
}

loadResourcesAndSupplies();
loadHarvestRequests();
loadTours();
loadResourcesAndSupplies(); // 2e passe : relie les mouvements de stock aux tournées désormais créées
loadNotifications();
print("Lot 2 : jeu de démo chargé");
