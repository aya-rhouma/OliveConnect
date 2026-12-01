#!/usr/bin/env bash
# OliveConnect - supervision du site (T69) : page, API, certificat.
#
# Usage :   bash deploy/check-site.sh
# Variables (toutes facultatives) :
#   SITE_URL   adresse du site                       (défaut : https://localhost)
#   WARN_DAYS  alerte si le certificat expire avant  (défaut : 14 jours)
#   INSECURE   1 = accepter un certificat non reconnu, comme mkcert ou auto-signé (défaut : 1)
#              mettre 0 en production avec un certificat Let's Encrypt
# Code de sortie : 0 si tout est OK, 1 sinon (utilisable dans cron ou un minuteur systemd).

set -u
SITE_URL="${SITE_URL:-https://localhost}"
SITE_URL="${SITE_URL%/}"
WARN_DAYS="${WARN_DAYS:-14}"
INSECURE="${INSECURE:-1}"

CURL=(curl -sS --max-time 10)
[ "$INSECURE" = "1" ] && CURL+=(-k)

status=0
ok() { printf 'OK     %s\n' "$*"; }
ko() { printf 'ECHEC  %s\n' "$*"; status=1; }

# 1. Le site répond et sert l'application Angular
body="$(mktemp)"
trap 'rm -f "$body"' EXIT
code="$("${CURL[@]}" -o "$body" -w '%{http_code}' "$SITE_URL/" 2>/dev/null)" || code="000"
if [ "$code" = "200" ] && grep -q '<app-root' "$body"; then
  ok "Site : $SITE_URL répond 200 et sert l'application"
elif [ "$code" = "000" ]; then
  ko "Site : $SITE_URL injoignable (Nginx arrêté, port pris ou certificat refusé)"
else
  ko "Site : $SITE_URL répond $code (200 avec <app-root> attendu)"
fi

# 2. L'API répond via le reverse proxy : sans jeton, Spring Boot doit renvoyer 401 en JSON
code="$("${CURL[@]}" -o "$body" -w '%{http_code}' "$SITE_URL/api/auth/me" 2>/dev/null)" || code="000"
if [ "$code" = "401" ] && grep -Eq '"status" *: *401' "$body"; then
  ok "API : /api/auth/me renvoie 401 (Spring Boot joint par Nginx)"
elif [ "$code" = "502" ] || [ "$code" = "504" ]; then
  ko "API : $code, Nginx n'atteint pas Spring Boot (application arrêtée ? mauvais port de l'upstream ?)"
elif [ "$code" = "000" ]; then
  ko "API : $SITE_URL injoignable"
else
  ko "API : /api/auth/me répond $code (401 attendu sans jeton)"
fi

# 3. Certificat : jours restants avant expiration
hostport="${SITE_URL#*://}"; hostport="${hostport%%/*}"
host="${hostport%%:*}"; port="${hostport##*:}"
[ "$port" = "$hostport" ] && port=443
end="$(echo | timeout 10 openssl s_client -connect "$host:$port" -servername "$host" 2>/dev/null \
        | openssl x509 -noout -enddate 2>/dev/null | cut -d= -f2)"
if [ -z "$end" ]; then
  ko "Certificat : impossible de lire le certificat de $host:$port"
else
  end_ts="$(date -d "$end" +%s 2>/dev/null)" || end_ts=0
  days=$(( (end_ts - $(date +%s)) / 86400 ))
  if [ "$days" -lt 0 ]; then
    ko "Certificat : expiré depuis $(( -days )) jour(s) ($end)"
  elif [ "$days" -lt "$WARN_DAYS" ]; then
    ko "Certificat : expire dans $days jour(s) ($end), renouvellement nécessaire (seuil : $WARN_DAYS)"
  else
    ok "Certificat : valide encore $days jour(s) (expire le $end)"
  fi
fi

exit "$status"
