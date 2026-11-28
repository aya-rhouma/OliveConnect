/*
 * OliveConnect – Lot 1 (Membre 1) : chargement du jeu de démonstration
 * Tâche T10 : 7 utilisateurs, 10 agriculteurs, 8 variétés, 20 vergers, 10 alertes.
 *
 * Fichiers lus (dossier db/seed/) :
 *   varieties.json, users.json, farmers.json, orchards.json, alerts.json
 *
 * Usage : depuis la RACINE du dépôt, APRÈS db/init-lot1.js
 *   mongosh "mongodb://localhost:27017/oliveconnect?replicaSet=rs0" db/seed/seed-lot1.js
 *
 * Script RELANÇABLE : il supprime d'abord les documents dataOrigin = "SYNTHETIC"
 * des 5 collections du lot 1, puis les réinsère. Les documents saisis par les
 * utilisateurs (USER_ENTRY) ne sont pas touchés.
 *
 * DONNÉES FICTIVES : noms, téléphones, positions et dates sont synthétiques.
 * Les teneurs en huile et périodes de récolte des variétés sont INDICATIVES
 * (à vérifier avec le COI / OleaDB / Institut de l'Olivier avant la démo).
 *
 * Comptes de démonstration : mot de passe commun  Olive@2026
 * (hash BCrypt stocké ; ne jamais utiliser ces comptes en production).
 *
 * Identifiants fixes (partagés avec les lots 2 et 3) : 665f1<lettre><n sur 18 chiffres>
 *   a = users   b = farmers   c = orchards   d = varieties   e = alerts
 *   ex. ORCH-001 = 665f1c000000000000000001
 */

const fs = require("fs");
const database = db.getSiblingDB(typeof OC_DB !== "undefined" ? OC_DB : "oliveconnect"); // OC_DB : fixé par db/init-all (T13)
const SEED_DIR = "db/seed/";

const load = (file) => EJSON.parse(fs.readFileSync(SEED_DIR + file, "utf8"));

const plan = [
  { collection: "varieties", file: "varieties.json" },
  { collection: "users",     file: "users.json" },
  { collection: "farmers",   file: "farmers.json" },
  { collection: "orchards",  file: "orchards.json" },
  { collection: "alerts",    file: "alerts.json" }
];

// Nettoyage dans l'ordre inverse des dépendances
plan.slice().reverse().forEach(function (p) {
  database.getCollection(p.collection).deleteMany({ dataOrigin: "SYNTHETIC" });
});

// Insertion dans l'ordre des dépendances
plan.forEach(function (p) {
  const docs = load(p.file);
  database.getCollection(p.collection).insertMany(docs);
  print(p.collection.padEnd(10) + ": " + docs.length + " documents insérés");
});

print("");
print("Jeu de démonstration du lot 1 chargé.");
