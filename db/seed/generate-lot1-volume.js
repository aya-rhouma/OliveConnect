/*
 * OliveConnect - Lot 1 (membre 1) : générateur de volume pour T61 (explain des index).
 *
 * Crée des vergers (orchards) et des alertes (alerts) synthétiques répartis sur le gouvernorat de Sfax,
 * pour mesurer l'effet des index : recherche de proximité (2dsphere) et tri des alertes par date.
 *
 * Paramètres (variables d'environnement, PowerShell : $env:NOM = "valeur") :
 *   OC_LOT1_COUNT   nombre de vergers ET d'alertes à créer (défaut 100000, maximum 800000)
 *   OC_LOT1_CLEAN   "1" = supprimer seulement les documents générés par ce script, puis s'arrêter
 *   OC_DB           base visée (défaut "oliveconnect")
 *
 * Usage (depuis la racine du dépôt, après db/init-lot1.js et db/seed/seed-lot1.js) :
 *   $env:OC_LOT1_COUNT = "100000"
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" --file db/seed/generate-lot1-volume.js
 *
 * Nettoyage :
 *   $env:OC_LOT1_CLEAN = "1"
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" --file db/seed/generate-lot1-volume.js
 *   Remove-Item Env:OC_LOT1_CLEAN
 *
 * Le script est RELANÇABLE : il supprime d'abord ses propres documents (champ loadTest = "lot1-volume")
 * et ne touche à aucun autre document. Codes générés : ORCH-100000 et suivants, ALRT-100000 et suivants
 * (le générateur d'Aya utilise 900000 et suivants).
 *
 * ATTENTION : tant que ces données existent, GET /api/orchards (liste non paginée) renvoie
 * tous les vergers et l'écran des vergers devient très lent. Nettoyer après la mesure.
 */

const dbo = db.getSiblingDB(process.env.OC_DB || "oliveconnect");
const TOTAL = parseInt(process.env.OC_LOT1_COUNT || "100000", 10);
const CLEAN_ONLY = process.env.OC_LOT1_CLEAN === "1";
const MARK = "lot1-volume";
const CODE_START = 100000;
const BATCH = 2000;

// Zone de répartition : gouvernorat de Sfax, approximatif (longitude 10.2 à 11.0, latitude 34.3 à 35.0)
const LON_MIN = 10.2, LON_SPAN = 0.8;
const LAT_MIN = 34.3, LAT_SPAN = 0.7;

const DELEGATIONS = ["Sfax Sud", "Sakiet Ezzit", "Sakiet Eddaïer", "Agareb", "Jebiniana",
                     "El Hencha", "Menzel Chaker", "Thyna", "Mahrès", "Skhira"];
const AREAS = [1.0, 1.5, 2.0, 2.5, 3.0, 4.0];
const TYPES = ["PEST_DISEASE", "DROUGHT", "FROST", "FIRE", "THEFT", "EQUIPMENT", "OTHER"];
const SEVERITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
const CHAIN = ["OPEN", "ACKNOWLEDGED", "IN_PROGRESS", "RESOLVED", "CLOSED"];
// Répartition des statuts finaux : 30 % OPEN, 20 % ACKNOWLEDGED, 20 % IN_PROGRESS, 15 % RESOLVED, 15 % CLOSED
const STATUS_CUMULATIVE = [0.30, 0.50, 0.70, 0.85, 1.00];

const DATE_FROM = Date.UTC(2024, 0, 1);
const DATE_TO = Date.UTC(2026, 10, 30);

function pick(list) { return list[Math.floor(Math.random() * list.length)]; }
function round5(x) { return Math.round(x * 100000) / 100000; }
function code(prefix, n) { return prefix + "-" + (CODE_START + n); }
function randomMs(from, to) { return from + Math.floor(Math.random() * (to - from)); }

function insertBatch(collection, docs) {
  try {
    const result = collection.insertMany(docs, { ordered: false });
    return Object.keys(result.insertedIds).length;
  } catch (e) {
    print("  avertissement : " + String(e.message).split("\n")[0]);
    return (e.result && e.result.insertedCount) || 0;
  }
}

function cleanGenerated() {
  const alerts = dbo.alerts.deleteMany({ loadTest: MARK }).deletedCount;
  const orchards = dbo.orchards.deleteMany({ loadTest: MARK }).deletedCount;
  print("Documents générés supprimés : " + orchards + " vergers, " + alerts + " alertes.");
}

function main() {
  if (!Number.isInteger(TOTAL) || TOTAL < 1 || TOTAL > 800000) {
    throw new Error("OC_LOT1_COUNT doit être un entier compris entre 1 et 800000.");
  }
  cleanGenerated();
  if (CLEAN_ONLY) {
    return;
  }

  const farmers = dbo.farmers.find({}, { _id: 1 }).toArray();
  const varieties = dbo.varieties.find({}, { _id: 1 }).toArray();
  const admin = dbo.users.findOne({ role: "ADMIN" }, { _id: 1 });
  if (!farmers.length || !varieties.length || !admin) {
    throw new Error("Référentiels manquants : lancez db/init-lot1.js puis db/seed/seed-lot1.js avant ce script.");
  }

  const started = Date.now();
  print("Génération de " + TOTAL + " vergers et " + TOTAL + " alertes dans la base " + dbo.getName() + "...");

  // ---------------------------------------------------------------- vergers
  const orchardRefs = []; // [_id, farmerId, longitude, latitude]
  let orchardsInserted = 0;
  for (let start = 0; start < TOTAL; start += BATCH) {
    const end = Math.min(start + BATCH, TOTAL);
    const docs = [];
    for (let i = start; i < end; i++) {
      const farmerId = pick(farmers)._id;
      const lon = round5(LON_MIN + Math.random() * LON_SPAN);
      const lat = round5(LAT_MIN + Math.random() * LAT_SPAN);
      const parcels = [];
      let totalArea = 0;
      let totalTrees = 0;
      const parcelCount = 1 + Math.floor(Math.random() * 3);
      for (let k = 0; k < parcelCount; k++) {
        const area = pick(AREAS);
        const trees = Math.round(area * 100);
        totalArea += area;
        totalTrees += trees;
        parcels.push({
          parcelCode: "P" + (k + 1),
          areaHa: area,
          treeCount: NumberInt(trees),
          varietyId: pick(varieties)._id,
          plantationYear: NumberInt(1975 + Math.floor(Math.random() * 46)),
          irrigation: Math.random() < 0.3 ? "IRRIGATED" : "RAINFED"
        });
      }
      const createdAt = new Date(randomMs(DATE_FROM, DATE_TO));
      const doc = {
        _id: new ObjectId(),
        code: code("ORCH", i),
        farmerId: farmerId,
        name: "Verger de test " + (CODE_START + i),
        delegation: pick(DELEGATIONS),
        location: { type: "Point", coordinates: [lon, lat] },
        totalAreaHa: totalArea,
        treeCount: NumberInt(totalTrees),
        parcels: parcels,
        dataOrigin: "SYNTHETIC",
        loadTest: MARK,
        createdAt: createdAt,
        updatedAt: createdAt
      };
      if (Math.random() < 0.8) {
        doc.maturityLevel = NumberInt(Math.floor(Math.random() * 8));
      }
      docs.push(doc);
      orchardRefs.push([doc._id, farmerId, lon, lat]);
    }
    orchardsInserted += insertBatch(dbo.orchards, docs);
    if ((start / BATCH) % 10 === 9 || end === TOTAL) {
      print("  vergers : " + end + " / " + TOTAL);
    }
  }

  // ---------------------------------------------------------------- alertes
  let alertsInserted = 0;
  for (let start = 0; start < TOTAL; start += BATCH) {
    const end = Math.min(start + BATCH, TOTAL);
    const docs = [];
    for (let i = start; i < end; i++) {
      const ref = pick(orchardRefs);
      const draw = Math.random();
      let finalIndex = STATUS_CUMULATIVE.findIndex(function (limit) { return draw <= limit; });
      if (finalIndex < 0) { finalIndex = 0; }

      // chaque étape survient 1 à 48 h après la précédente : l'historique est chronologique
      let at = randomMs(DATE_FROM, DATE_TO);
      const history = [];
      for (let s = 0; s <= finalIndex; s++) {
        if (s > 0) { at += (1 + Math.floor(Math.random() * 48)) * 3600 * 1000; }
        const entry = { status: CHAIN[s], at: new Date(at), by: admin._id };
        if (s === 0) { entry.comment = "Signalement initial (test de charge)"; }
        history.push(entry);
      }

      const doc = {
        _id: new ObjectId(),
        code: code("ALRT", i),
        farmerId: ref[1],
        orchardId: ref[0],
        type: pick(TYPES),
        severity: pick(SEVERITIES),
        status: CHAIN[finalIndex],
        description: "Alerte de test de charge n° " + (CODE_START + i),
        location: {
          type: "Point",
          coordinates: [round5(ref[2] + (Math.random() - 0.5) * 0.01), round5(ref[3] + (Math.random() - 0.5) * 0.01)]
        },
        createdBy: admin._id,
        statusHistory: history,
        dataOrigin: "SYNTHETIC",
        loadTest: MARK,
        createdAt: history[0].at,
        updatedAt: history[history.length - 1].at
      };
      if (finalIndex > 0) { doc.handledBy = admin._id; }
      docs.push(doc);
    }
    alertsInserted += insertBatch(dbo.alerts, docs);
    if ((start / BATCH) % 10 === 9 || end === TOTAL) {
      print("  alertes : " + end + " / " + TOTAL);
    }
  }

  const seconds = Math.round((Date.now() - started) / 1000);
  print("");
  print("Terminé en " + seconds + " s : " + orchardsInserted + " vergers et " + alertsInserted + " alertes insérés.");
  print("Total dans la base : " + dbo.orchards.countDocuments() + " vergers, " + dbo.alerts.countDocuments() + " alertes.");
  print("Pensez à nettoyer après la mesure (OC_LOT1_CLEAN=1).");
}

main();
