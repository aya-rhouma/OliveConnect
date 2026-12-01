# Hébergement du backend Spring Boot (T66, T67, T70 — membre 2)

VM Oracle Cloud Ubuntu (offre Always Free). MongoDB (replica set `rs0`, T64) et Nginx (T69) tournent sur la même VM.
Le code du projet n'est pas modifié : toute la configuration de production passe par des variables d'environnement.

```
Internet ──443──> Nginx (T69) ──/api/──> Spring Boot 127.0.0.1:8080 ──> MongoDB 127.0.0.1:27017 (rs0)
                         └── frontend Angular (fichiers statiques)
```

Ce qui n'est jamais exposé : le port 8080 (Spring Boot écoute sur 127.0.0.1), le port 27017, `/actuator`.

Fichiers fournis dans `deploy/backend/` :

| Fichier du dépôt | Emplacement sur la VM |
|---|---|
| `oliveconnect-backend.service` | `/etc/systemd/system/oliveconnect-backend.service` |
| `backend.env.example` | modèle de `/etc/oliveconnect/backend.env` (secrets, hors Git) |
| `journald-oliveconnect.conf` | `/etc/systemd/journald.conf.d/oliveconnect.conf` |

Dans la suite, `<ip_vm>` est l'adresse publique de la VM et `ubuntu` l'utilisateur SSH d'Oracle Cloud.
Les clés privées et les mots de passe ne sont jamais copiés dans ce document, dans Git ou dans un message de groupe.

---

## T66 — Déployer le backend comme service

### 1. Construire le JAR (poste Windows, racine du dépôt)

Dépend de T60 et T62 (code fusionné sur `main`).

```powershell
git switch main; git pull
cd oliveconnect-backend
.\mvnw.cmd package
cd ..
```

Résultat : `oliveconnect-backend\target\OliveConnect-0.0.1-SNAPSHOT.jar` (~43 Mo, Java 21).
Si Maven échoue sur un certificat : `$env:MAVEN_OPTS="-Djavax.net.ssl.trustStoreType=Windows-ROOT"` avant la commande.
Les tests ont besoin d'un MongoDB local ; s'il n'est pas lancé : `.\mvnw.cmd package -DskipTests` (les tests ont été passés avant la fusion).

### 2. Copier les fichiers sur la VM

```powershell
scp -i $HOME\.ssh\<cle_oracle> oliveconnect-backend\target\OliveConnect-0.0.1-SNAPSHOT.jar ubuntu@<ip_vm>:/tmp/oliveconnect-backend.jar
scp -i $HOME\.ssh\<cle_oracle> deploy\backend\oliveconnect-backend.service deploy\backend\backend.env.example deploy\backend\journald-oliveconnect.conf ubuntu@<ip_vm>:/tmp/
```

### 3. Installer Java 21 (sur la VM)

```bash
ssh -i ~/.ssh/<cle_oracle> ubuntu@<ip_vm>
sudo apt update
sudo apt install -y openjdk-21-jre-headless
java -version          # doit afficher 21
```

### 4. Utilisateur système et dossiers

Le service tourne sous un compte sans shell ni droits d'administration.

```bash
sudo useradd --system --no-create-home --shell /usr/sbin/nologin oliveconnect
sudo install -d -o oliveconnect -g oliveconnect -m 750 /opt/oliveconnect
sudo install -o oliveconnect -g oliveconnect -m 640 /tmp/oliveconnect-backend.jar /opt/oliveconnect/oliveconnect-backend.jar
sudo install -d -o root -g oliveconnect -m 750 /etc/oliveconnect
```

### 5. Fichier de secrets protégé

M3 transmet l'URI MongoDB (compte applicatif `readWrite` sur `oliveconnect`) par un canal privé.

```bash
sudo install -o root -g oliveconnect -m 640 /tmp/backend.env.example /etc/oliveconnect/backend.env
openssl rand -base64 48                       # secret JWT de production, à coller dans le fichier
sudo nano /etc/oliveconnect/backend.env       # remplacer chaque <...> : MONGODB_URI, JWT_SECRET, APP_CORS_ALLOWED_ORIGINS
sudo ls -l /etc/oliveconnect/backend.env      # -rw-r----- root oliveconnect
rm /tmp/backend.env.example
```

Points d'attention :
- dans l'URI, les caractères spéciaux du mot de passe sont encodés (`@` → `%40`, `:` → `%3A`, `/` → `%2F`, `#` → `%23`) ;
- `SERVER_ADDRESS=127.0.0.1` : Spring Boot n'est joignable que depuis la VM, Nginx lui transmet les requêtes ;
- changer le secret JWT déconnecte tous les utilisateurs (leurs jetons deviennent invalides), rien d'autre.

### 6. Service systemd

```bash
sudo install -m 644 /tmp/oliveconnect-backend.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now oliveconnect-backend
systemctl status oliveconnect-backend         # active (running)
```

Mémoire : la ligne `ExecStart` fixe `-Xmx512m`. Sur une VM E2.1.Micro (1 Go pour MongoDB + Nginx + Java), passer à `-Xmx384m` ; sur une VM Ampere A1 (plusieurs Go), `-Xmx1g` convient. Après modification : `sudo systemctl daemon-reload && sudo systemctl restart oliveconnect-backend`.

### 7. Logs (journald, sans Log4j2)

Le projet écrit ses logs sur la sortie standard (Logback par défaut de Spring Boot) ; systemd les envoie dans journald.

```bash
sudo install -d /etc/systemd/journald.conf.d
sudo install -m 644 /tmp/journald-oliveconnect.conf /etc/systemd/journald.conf.d/oliveconnect.conf
sudo systemctl restart systemd-journald
journalctl --disk-usage
```

Rétention : 300 Mo au plus, 1 Go toujours libre sur le disque, un mois d'historique.

### 8. Vérifications T66

```bash
journalctl -u oliveconnect-backend -n 50 --no-pager   # "Tomcat started on port 8080" puis "Started OliveConnectApplication"
sudo ss -ltnp | grep 8080                             # 127.0.0.1:8080 uniquement, jamais 0.0.0.0:8080
curl -s http://127.0.0.1:8080/actuator/health          # {"status":"UP",...}
```

---

## T67 — Base de production

Dépend de T64 (MongoDB installé par M3, compte applicatif créé), T66 et T13 (`db/init-all.sh`).

### 1. Vérifier la connexion du backend

```bash
curl -s http://127.0.0.1:8080/actuator/health | python3 -m json.tool
```

Attendu : `"mongo": {"status": "UP", "details": {"maxWireVersion": ...}}`.
Si `DOWN` : `journalctl -u oliveconnect-backend -n 100 --no-pager | grep -i mongo` — causes fréquentes : mot de passe non encodé, mauvais `authSource`, `replicaSet=rs0` absent ou replica set non initialisé.

### 2. Récupérer le dossier `db` (même version que le JAR)

Soit par copie depuis le poste (le dépôt force les fins de ligne LF sur les `.sh`) :

```powershell
scp -i $HOME\.ssh\<cle_oracle> -r db ubuntu@<ip_vm>:~/oliveconnect-db
```

soit sur la VM : `git clone https://github.com/aya-rhouma/OliveConnect.git ~/OliveConnect` (même commit que le JAR).
Dans les deux cas le script est lancé depuis le dossier qui contient `db/` : avec la copie, renommer en `~/oc/db` (`mkdir -p ~/oc && mv ~/oliveconnect-db ~/oc/db`).

`mongosh` doit être installé sur la VM (M3 l'installe avec MongoDB ; sinon paquet `mongodb-mongosh` du dépôt MongoDB).

### 3. Lancer l'initialisation (sans `--reset`)

Le script modifie les validations des collections (`collMod`) : il faut un compte ayant `dbAdmin` + `readWrite` sur `oliveconnect` (ou `dbOwner`), fourni par M3. Le compte applicatif du backend (`readWrite`) ne suffit pas.

Pour que le mot de passe n'apparaisse ni dans l'historique bash ni dans un fichier :

```bash
cd ~/oc                     # ou ~/OliveConnect
chmod +x db/init-all.sh
read -rp "Compte admin MongoDB : " OC_ADMIN
read -rsp "Mot de passe : " OC_PASS; echo
OC_PASS_ENC=$(python3 -c 'import sys,urllib.parse; print(urllib.parse.quote(sys.argv[1], safe=""))' "$OC_PASS")
db/init-all.sh "mongodb://${OC_ADMIN}:${OC_PASS_ENC}@127.0.0.1:27017/?replicaSet=rs0&authSource=admin" oliveconnect
unset OC_PASS OC_PASS_ENC
```

(`authSource` = base où M3 a créé ce compte.)

**Ne pas utiliser `--reset`** : il supprime la base `oliveconnect` avant de la recréer. Il ne sert que pour repartir volontairement de zéro, après une sauvegarde (T71).

Le script est relançable. Au premier passage du lot 3, les 8 pesées sont signalées « REJET … tournée=false » : c'est attendu, elles sont chargées au second passage. Fin attendue : 7 utilisateurs, 10 agriculteurs, 20 vergers, 8 variétés, 10 alertes, 10 demandes, 4 tournées, 9 ressources, 2 stocks, 3 notifications, 5 pressoirs, 8 pesées, « Intégrité OK ».

### 4. Vérifier que l'application lit les données

```bash
read -rsp "Mot de passe du compte collecte@oliveconnect.tn : " OC_PASS; echo
TOKEN=$(OC_PASS="$OC_PASS" python3 -c 'import json,os; print(json.dumps({"email":"collecte@oliveconnect.tn","password":os.environ["OC_PASS"]}))' \
  | curl -s -X POST http://127.0.0.1:8080/api/auth/login -H 'Content-Type: application/json' --data-binary @- \
  | python3 -c 'import sys,json; print(json.load(sys.stdin)["token"])')
unset OC_PASS
curl -s -H "Authorization: Bearer $TOKEN" "http://127.0.0.1:8080/api/harvest-requests/queue?page=0&size=5" | head -c 400; echo
curl -s -H "Authorization: Bearer $TOKEN" "http://127.0.0.1:8080/api/resources" | head -c 400; echo
unset TOKEN
```

Les comptes de démonstration sont décrits dans `db/README.md`. Ensuite, depuis un navigateur : `https://<domaine>` (après T69), connexion, file des demandes, tournées, ressources.

Les comptes de démonstration ont un mot de passe commun connu : avant une ouverture réelle au public, le changer ou désactiver ces comptes.

---

## T70 — Supervision et exploitation

### 1. Démarrage automatique et redémarrage sur erreur

`enable` lance le service à chaque démarrage de la VM, après MongoDB. `Restart=on-failure` le relance 10 s après un arrêt anormal (5 essais au plus en 10 minutes).

Test de redémarrage :

```bash
systemctl show oliveconnect-backend -p MainPID -p NRestarts
sudo systemctl kill -s SIGKILL oliveconnect-backend      # simule un plantage
sleep 15
systemctl show oliveconnect-backend -p MainPID -p NRestarts  # nouveau PID, NRestarts +1
journalctl -u oliveconnect-backend -n 20 --no-pager       # "Main process exited, code=killed" puis "Scheduled restart job"
```

Test du démarrage de la VM : `sudo reboot`, se reconnecter, `systemctl status oliveconnect-backend`.

### 2. Actuator depuis la VM seulement

Spring Boot écoute sur 127.0.0.1 et Nginx (T69) ne transmet que `/api/` et le frontend : Actuator n'est pas joignable depuis Internet. À vérifier avec M1 dans la configuration Nginx : aucun `location /actuator`, et pas de `location /` qui proxifie tout vers 8080.

Sur la VM :

```bash
curl -s http://127.0.0.1:8080/actuator/health | python3 -m json.tool          # public sur la VM : UP + mongo + disque
curl -s http://127.0.0.1:8080/actuator/health/liveness                         # {"status":"UP"}
curl -s http://127.0.0.1:8080/actuator/health/readiness                        # {"status":"UP"}
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8080/actuator/metrics # 401 sans jeton
# avec un jeton administrateur (connexion comme en T67, avec admin@oliveconnect.tn) :
curl -s -H "Authorization: Bearer $TOKEN" http://127.0.0.1:8080/actuator/metrics/jvm.memory.used
curl -s -H "Authorization: Bearer $TOKEN" http://127.0.0.1:8080/actuator/metrics/http.server.requests
```

Depuis le poste (doit échouer) :

```powershell
curl.exe -s -o NUL -w "%{http_code}`n" https://<domaine>/actuator/health   # 404, jamais 200
curl.exe -s -m 5 http://<ip_vm>:8080/actuator/health                       # délai dépassé : port fermé
```

Les règles d'entrée Oracle Cloud (Security List) et `ufw` ne doivent ouvrir que 22, 80 et 443.

### 3. Commandes d'exploitation

| Action | Commande |
|---|---|
| État | `systemctl status oliveconnect-backend` |
| Démarrer | `sudo systemctl start oliveconnect-backend` |
| Arrêter | `sudo systemctl stop oliveconnect-backend` |
| Redémarrer | `sudo systemctl restart oliveconnect-backend` |
| Démarrage auto on/off | `sudo systemctl enable` / `disable oliveconnect-backend` |
| Logs en direct | `journalctl -u oliveconnect-backend -f` |
| 100 dernières lignes | `journalctl -u oliveconnect-backend -n 100 --no-pager` |
| Logs depuis le dernier démarrage | `journalctl -u oliveconnect-backend -b` |
| Erreurs seulement | `journalctl -u oliveconnect-backend -p err --since today` |
| Logs d'une période | `journalctl -u oliveconnect-backend --since "2026-12-01 08:00" --until "2026-12-01 12:00"` |
| Place prise par les logs | `journalctl --disk-usage` |
| Santé | `curl -s http://127.0.0.1:8080/actuator/health` |
| Après modification de `backend.env` | `sudo systemctl restart oliveconnect-backend` |
| Après modification du `.service` | `sudo systemctl daemon-reload && sudo systemctl restart oliveconnect-backend` |
| Service bloqué après 5 échecs | corriger la cause, puis `sudo systemctl reset-failed oliveconnect-backend && sudo systemctl start oliveconnect-backend` |

### 4. Mettre à jour le backend

```powershell
cd oliveconnect-backend; .\mvnw.cmd package; cd ..
scp -i $HOME\.ssh\<cle_oracle> oliveconnect-backend\target\OliveConnect-0.0.1-SNAPSHOT.jar ubuntu@<ip_vm>:/tmp/oliveconnect-backend.jar
```

```bash
sudo cp /opt/oliveconnect/oliveconnect-backend.jar /opt/oliveconnect/oliveconnect-backend.jar.prev
sudo install -o oliveconnect -g oliveconnect -m 640 /tmp/oliveconnect-backend.jar /opt/oliveconnect/oliveconnect-backend.jar
sudo systemctl restart oliveconnect-backend
journalctl -u oliveconnect-backend -f        # attendre "Started OliveConnectApplication"
```

Retour arrière : remettre `oliveconnect-backend.jar.prev` à la place puis redémarrer.

### 5. Problèmes fréquents

| Symptôme | Cause probable |
|---|---|
| `status=1/FAILURE`, « Failed to load environment files » | `/etc/oliveconnect/backend.env` absent ou illisible pour `oliveconnect` (vérifier propriétaire et droits 640) |
| « Port 8080 was already in use » | une ancienne instance lancée à la main : `sudo ss -ltnp \| grep 8080` |
| health `mongo: DOWN`, « Authentication failed » | URI, encodage du mot de passe ou `authSource` |
| health `mongo: DOWN`, « Timed out … rs0 » | replica set non initialisé ou nom d'hôte du membre non résolu (voir M3) |
| processus tué, `code=killed, signal=KILL` sans action manuelle | mémoire insuffisante : baisser `-Xmx`, `journalctl -k \| grep -i oom` |
| 502 côté Nginx | backend arrêté ou encore en démarrage (≈ 20 s) |
