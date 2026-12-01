/*
 * T61 : explain() sur orchards (2dsphere) et alerts, et temps de la recherche de la carte (objectif : sous 10 s).
 *
 * Usage (depuis la racine du dépôt) :
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/explain-lot1.js
 *
 * Variante « avant / après » avec les index proposés pour les alertes :
 *   $env:APPLY_INDEXES = "1"
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/explain-lot1.js
 *
 * Le script ne modifie rien sans APPLY_INDEXES=1. Les requêtes reproduisent celles de l'application
 * (OrchardRepository, AlertRepository). À lancer APRÈS le générateur de données volumineuses (T58).
 */
const database = db.getSiblingDB(process.env.OLIVE_DB || db.getName());
console.log("Base : " + database.getName());
["orchards", "alerts", "farmers", "varieties"].forEach(c =>
  console.log("  " + c + " : " + database.getCollection(c).countDocuments() + " documents"));

const o = database.orchards.findOne();
if (!o) { console.log("Aucun verger : chargez d'abord les données (db/seed)."); quit(1); }
const a = database.alerts.findOne();
const centre = o.location.coordinates;           // [longitude, latitude]
const farmerId = a ? a.farmerId : o.farmerId;
const orchardId = a ? a.orchardId : o._id;
const varietyId = o.parcels[0].varietyId;
const near = (field, metres) => ({ [field]: { $near: { $geometry: { type: "Point", coordinates: centre }, $maxDistance: metres } } });

const queries = [
  { n: "orchards : proximité 10 km",             c: () => database.orchards.find(near("location", 10000)) },
  { n: "orchards : proximité 100 km",            c: () => database.orchards.find(near("location", 100000)) },
  { n: "orchards : par agriculteur",             c: () => database.orchards.find({ farmerId }) },
  { n: "orchards : par délégation",              c: () => database.orchards.find({ delegation: o.delegation }) },
  { n: "orchards : par variété (suppression)",   c: () => database.orchards.find({ "parcels.varietyId": varietyId }).limit(1) },
  { n: "orchards : couche GeoJSON (tout, tri code)", c: () => database.orchards.find({}).sort({ code: 1 }) },
  { n: "alerts : liste du personnel (page 1)",   c: () => database.alerts.find({}).sort({ createdAt: -1 }).limit(20) },
  { n: "alerts : liste du personnel, statut OPEN", c: () => database.alerts.find({ status: "OPEN" }).sort({ createdAt: -1 }).limit(20) },
  { n: "alerts : liste d'un agriculteur",        c: () => database.alerts.find({ farmerId }).sort({ createdAt: -1 }).limit(20) },
  { n: "alerts : par verger (suppression)",      c: () => database.alerts.find({ orchardId }).limit(1) },
  { n: "alerts : proximité 10 km",               c: () => database.alerts.find(near("location", 10000)) },
];

function stages(node, out) {
  if (!node) return out;
  out.push(node.stage + (node.indexName ? "[" + node.indexName + "]" : ""));
  if (node.queryPlan) stages(node.queryPlan, out);
  if (node.inputStage) stages(node.inputStage, out);
  if (node.inputStages) node.inputStages.forEach(s => stages(s, out));
  return out;
}

function verdict(plan, st) {
  if (plan.some(s => s.startsWith("COLLSCAN"))) return "COLLSCAN : à indexer";
  if (plan.some(s => s === "SORT")) return "tri en mémoire : index à ajuster";
  if (st.nReturned > 0 && st.totalDocsExamined > 10 * st.nReturned) return "index peu sélectif";
  return "OK";
}

function run(label) {
  console.log("\n===== " + label + " =====");
  const rows = queries.map(q => {
    try {
      const ex = q.c().explain("executionStats");
      const st = ex.executionStats;
      const plan = stages(ex.queryPlanner.winningPlan, []);
      return { requete: q.n, plan: plan.join(" > "), retournes: st.nReturned, cles: st.totalKeysExamined,
               docs: st.totalDocsExamined, ms: st.executionTimeMillis, verdict: verdict(plan, st) };
    } catch (e) {
      return { requete: q.n, plan: "ERREUR : " + e.message, verdict: "index manquant ?" };
    }
  });
  console.table(rows);
}

function timed(name, fn) {
  const t = Date.now();
  const n = fn();
  const ms = Date.now() - t;
  console.log(name + " : " + n + " résultats en " + ms + " ms -> " + (ms < 10000 ? "OK (< 10 s)" : "TROP LENT (> 10 s)"));
}

run("AVANT");
console.log("\n----- Temps de la recherche de la carte (objectif : sous 10 s) -----");
timed("Carte : proximité 10 km ", () => database.orchards.find(near("location", 10000)).toArray().length);
timed("Carte : proximité 100 km", () => database.orchards.find(near("location", 100000)).toArray().length);
timed("Carte : couche GeoJSON complète", () => database.orchards.find({}).sort({ code: 1 }).toArray().length);

if (process.env.APPLY_INDEXES === "1") {
  console.log("\nCréation des index proposés pour alerts...");
  database.alerts.createIndex({ createdAt: -1 }, { name: "ix_alerts_createdAt" });
  database.alerts.createIndex({ status: 1, createdAt: -1 }, { name: "ix_alerts_status_createdAt" });
  run("APRÈS (index proposés)");
} else {
  console.log("\n(Index proposés non créés : définissez APPLY_INDEXES=1 pour les créer et comparer.)");
}

// Résumé lisible pour le rapport
const summary = results.map(r => ({
  Requête: r.requete,
  Plan: r.plan.split(" > ").slice(0, 2).join(" > ") + (r.plan.includes(" > ") ? " …" : ""),
  Docs: r.docs,
  ms: r.ms,
  Verdict: r.verdict,
}));
console.log("\n===== RÉSUMÉ =====");
console.table(summary);