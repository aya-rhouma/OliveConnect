# Configuration Nginx pour le déploiement local d’OliveConnect

Ce guide décrit les modifications à apporter manuellement à `C:\nginx\conf\nginx.conf`. Il ne modifie pas ce fichier. La configuration suppose que Nginx écoute sur le port `40`, Angular sur `127.0.0.1:4200` et Spring Boot sur `127.0.0.1:8080`.

## 1. Déclarer la limite de débit

Dans le bloc global `http { ... }`, près de `server_tokens off;`, ajouter (si cette directive n’existe pas déjà) :

```nginx
limit_req_zone $binary_remote_addr zone=limite_ip:10m rate=5r/s;
```

`limit_req_zone` doit être dans `http`, et non dans un bloc `server` ou `location`. Si votre fichier contient déjà cette déclaration, gardez-en une seule. La valeur `10m` réserve la mémoire de suivi des adresses IP; `5r/s` fixe le débit moyen par IP.

## 2. Remplacer les routes du serveur localhost

Dans le premier bloc `server { ... }`, celui qui contient :

```nginx
listen 40;
server_name localhost;
```

Repérer et remplacer le bloc existant `location / { ... }` par les deux blocs ci-dessous. Insérer le bloc `/api/` avant `location /` :

```nginx
        # API : transmettre les requêtes au backend Spring Boot
        location ^~ /api/ {
            limit_req zone=limite_ip burst=20 nodelay;

            proxy_pass http://127.0.0.1:8080;
            proxy_http_version 1.1;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }

        # Frontend : transmettre les autres requêtes à Angular
        location / {
            limit_req zone=limite_ip burst=20 nodelay;

            proxy_pass http://127.0.0.1:4200;
            proxy_http_version 1.1;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
```

`^~` donne la priorité au chemin `/api/`, même si une autre règle correspond à une extension de fichier. `burst=20` autorise une rafale au-delà du débit moyen défini dans la zone. `nodelay` traite immédiatement les requêtes de cette rafale; les requêtes qui excèdent la limite sont rejetées.

## 3. Ajouter les protections de fichiers et les en-têtes

Toujours dans le même `server` `localhost`, ajouter les directives suivantes à l’intérieur de `server { ... }`, avant les blocs `location` :

```nginx
        # Refuser l'accès aux fichiers cachés
        location ~ /\.(?!well-known) {
            deny all;
        }

        # Refuser les fichiers de configuration, secrets, journaux et sauvegardes
        location ~* \.(env|ini|log|sql|bak|conf|ya?ml|properties)$ {
            deny all;
        }

        # En-têtes de sécurité
        add_header X-Content-Type-Options "nosniff" always;
        add_header X-Frame-Options "SAMEORIGIN" always;
        add_header Referrer-Policy "strict-origin-when-cross-origin" always;
```

`server_tokens off;` et `limit_req_zone` restent dans `http`. Les en-têtes ci-dessus s’ajoutent au niveau du serveur `localhost`.

## 4. Retirer la configuration PHP inutile

Dans le serveur `localhost`, supprimer le bloc actif suivant s’il est présent :

```nginx
location ~ \.php$ {
    fastcgi_pass 127.0.0.1:9000;
    fastcgi_index index.php;
    fastcgi_param SCRIPT_FILENAME $document_root$fastcgi_script_name;
    include fastcgi_params;
}
```

OliveConnect utilise Angular et Spring Boot, pas PHP. Les blocs PHP commentés peuvent rester commentés.

## 5. Directives déjà présentes à conserver

Dans `http`, ces directives couvrent des réglages utiles et ne sont pas à dupliquer si elles existent déjà :

```nginx
server_tokens off;
sendfile on;
keepalive_timeout 65;
gzip on;
gzip_vary on;
gzip_comp_level 6;
gzip_min_length 256;
```

Votre configuration utilise Angular en mode développement via `ng serve` sur le port 4200; les ressources statiques passent donc par ce serveur. Pour activer un cache long des fichiers Angular au niveau de Nginx, il faudra passer à un build de production servi directement par Nginx. Ne mettez pas un cache `immutable` sur le serveur de développement.

## 6. Démarrer et vérifier

Lancer Angular depuis le dossier du frontend :

```powershell
cd D:\tp\PROJECTS\JEE_MongoDB\OliveConnect\oliveconnect-frontend
npm start -- --host 127.0.0.1 --port 4200
```

Démarrer également le backend Spring Boot sur le port 8080 et MongoDB. Puis tester et recharger Nginx :

```powershell
cd C:\nginx
.\nginx.exe -t
.\nginx.exe -s reload
```

Ouvrir `http://localhost:40/`. Le frontend doit apparaître; les appels `/api/...` sont transmis à Spring Boot. Si `nginx.exe -t` échoue, corriger d’abord la ligne et le fichier indiqués dans son message.

## Mesures à présenter

- **Sécurité :** limitation de débit, masquage de la version Nginx, refus d’accès aux fichiers sensibles et en-têtes de sécurité.
- **Performances :** compression gzip, `sendfile`, connexions persistantes via `keepalive_timeout` et deux processus workers configurés dans le fichier. Le cache statique Nginx est une amélioration supplémentaire à configurer lors du passage au build Angular de production.
