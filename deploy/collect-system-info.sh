#!/usr/bin/env bash
# OliveConnect - relevé système pour le rapport (T69) : comptes, permissions, SSH, ports, pare-feu.
# Produit du Markdown. Ne contient aucun secret : jamais le contenu d'une clé privée ni d'authorized_keys.
#
# Usage (sudo donne des résultats complets : pare-feu, processus des ports, configuration SSH) :
#   sudo bash deploy/collect-system-info.sh > deploy/rapport-systeme.md

set -u
section() { printf '\n## %s\n\n' "$1"; }
run() {   # run "<titre>" commande...
  local title="$1"; shift
  printf '**%s**\n\n```\n' "$title"
  "$@" 2>&1 || true
  printf '```\n\n'
}
have() { command -v "$1" >/dev/null 2>&1; }
is_root() { [ "$(id -u)" -eq 0 ]; }

printf '# Relevé système OliveConnect\n\nGénéré le %s sur `%s`.\n' "$(date '+%d/%m/%Y %H:%M')" "$(hostname)"
is_root || printf '\n> Exécuté sans sudo : le pare-feu, la configuration SSH et les processus des ports seront incomplets.\n'

section "Système"
run "Distribution et noyau" bash -c '. /etc/os-release; echo "$PRETTY_NAME"; uname -r'

section "Nginx"
if have nginx; then
  run "Version" nginx -v
  run "Test de la configuration" nginx -t
  run "Service" bash -c 'systemctl is-active nginx 2>/dev/null || echo "systemctl indisponible ou service arrêté"'
else
  echo "Nginx n'est pas installé."
fi

section "Comptes Linux avec un shell de connexion"
run "Comptes (nom, uid, shell)" bash -c "getent passwd | awk -F: '\$7 !~ /(nologin|false|sync|halt|shutdown)\$/ {printf \"%s (uid %s) shell %s\n\", \$1, \$3, \$7}'"
run "Membres du groupe sudo (administrateurs)" bash -c 'getent group sudo | cut -d: -f4'
run "Clés SSH autorisées par compte (nombre de lignes seulement)" bash -c '
for f in /root/.ssh/authorized_keys /home/*/.ssh/authorized_keys; do
  [ -f "$f" ] && printf "%s : %s clé(s), permissions %s\n" "$f" "$(grep -cE "^(ssh|ecdsa)-" "$f")" "$(stat -c %a "$f")"
done; true'

section "Permissions des fichiers de l'application"
run "Propriétaire et droits" bash -c '
for p in /var/www/oliveconnect /etc/nginx/sites-available/oliveconnect /etc/nginx/ssl /etc/nginx/ssl/* /var/log/nginx; do
  [ -e "$p" ] && stat -c "%A %U:%G %n" "$p"
done; true'
run "Un fichier du site (exemple)" bash -c 'f=$(ls /var/www/oliveconnect/index.html 2>/dev/null); [ -n "$f" ] && stat -c "%A %U:%G %n" "$f"'

section "SSH"
run "Empreintes des clés du serveur (clés publiques)" bash -c 'for k in /etc/ssh/ssh_host_*_key.pub; do [ -f "$k" ] && ssh-keygen -lf "$k"; done'
if is_root && have sshd; then
  run "Paramètres SSH effectifs" bash -c "sshd -T | grep -E '^(port|permitrootlogin|passwordauthentication|pubkeyauthentication|maxauthtries) '"
else
  echo "Paramètres SSH effectifs : relancer avec sudo."
fi

section "Ports en écoute"
if have ss; then run "TCP en écoute (processus visibles avec sudo)" ss -ltnp; else echo "ss indisponible."; fi

section "Pare-feu"
if have ufw; then run "UFW" ufw status verbose; else echo "UFW n'est pas installé."; fi
