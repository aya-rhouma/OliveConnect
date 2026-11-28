#!/usr/bin/env bash
# Initialise la base OliveConnect complète (T13) : collections des 3 lots, jeu de démo, vérification.
# Même enchaînement que init-all.ps1, pour le serveur Linux (T67).
# usage : db/init-all.sh [--reset] [URI] [BASE]
#   db/init-all.sh                                                    # oliveconnect sur localhost
#   db/init-all.sh --reset "mongodb://localhost:27017/?replicaSet=rs0" oliveconnect
set -euo pipefail

RESET=false
if [[ "${1:-}" == "--reset" ]]; then RESET=true; shift; fi
URI="${1:-mongodb://localhost:27017}"
DATABASE="${2:-oliveconnect}"
SET_DB="globalThis.OC_DB = '${DATABASE}'; undefined"

cd "$(dirname "$0")/.."   # les scripts lisent db/seed/... en relatif

if $RESET; then
    echo "Suppression de la base ${DATABASE}"
    mongosh --quiet "$URI" --eval "${SET_DB}; db.getSiblingDB(OC_DB).dropDatabase()" > /dev/null
fi

for step in db/init-lot1.js db/init-lot2.js db/init-lot3.js \
            db/seed/seed-lot1.js db/seed/seed-lot3.js db/seed/seed-lot2.js db/seed/seed-lot3.js \
            db/check-integrity.js; do
    echo -e "\n=== ${step}"
    mongosh --quiet "$URI" --eval "$SET_DB" --file "$step"
done
echo -e "\nBase ${DATABASE} initialisée."
