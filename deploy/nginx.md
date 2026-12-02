# Nginx local pour OliveConnect

Ce guide décrit les modifications à faire manuellement dans `C:\nginx\conf\nginx.conf`. Il ne modifie pas ce fichier. La configuration visée utilise Nginx comme reverse proxy : Angular écoute sur `127.0.0.1:4200` et Spring Boot sur `127.0.0.1:8081`.

## 1. Vérifier la zone de limitation de débit

Dans le bloc global `http { ... }`, conserver une seule déclaration de zone, près de `server_tokens off;` :

```nginx
limit_req_zone $binary_remote_addr zone=limite_ip:10m rate=5r/s;
```

Cette zone sera appliquée aux requêtes API. Ne mettez pas `limit_req` dans le bloc frontend `location /` : le serveur de développement Angular (Vite) charge de nombreux modules et fichiers JavaScript, et la limite avait rejeté certaines de ces requêtes.

## 2. Configurer HTTP et HTTPS pour OliveConnect

À l’intérieur de `http { ... }`, remplacez l’ancien bloc serveur OliveConnect par ces deux blocs. Le premier redirige tout HTTP vers HTTPS; le second reçoit les requêtes chiffrées et les transmet aux services. Placez-les avant le bloc `listen 40 default_server;` :

```nginx
    # Redirection HTTP vers HTTPS
    server {
        listen 80;
        server_name oliveconnect.test;

        return 301 https://$host$request_uri;
    }

    # Serveur HTTPS OliveConnect
    server {
        listen 443 ssl;
        server_name oliveconnect.test;

        auth_basic off;

        ssl_certificate     C:/nginx/certs/oliveconnect.test.pem;
        ssl_certificate_key C:/nginx/certs/oliveconnect.test-key.pem;
        ssl_protocols TLSv1.2 TLSv1.3;

        server_tokens off;
        client_max_body_size 10m;

        # En développement Angular/Vite demande des modules sous /.angular/cache.
        # Cette exception est uniquement destinée au serveur ng serve local.
        location ~ /\.(?!well-known|angular) {
            deny all;
        }

        location ~* \.(env|ini|log|sql|bak|conf|ya?ml|properties)$ {
            deny all;
        }

        # En-têtes de sécurité
        add_header X-Content-Type-Options "nosniff" always;
        add_header X-Frame-Options "SAMEORIGIN" always;
        add_header Referrer-Policy "strict-origin-when-cross-origin" always;

        # API : Spring Boot
        location ^~ /api/ {
            auth_basic off;
            proxy_hide_header WWW-Authenticate;

            limit_req zone=limite_ip burst=20 nodelay;

            proxy_pass http://127.0.0.1:8081;
            proxy_http_version 1.1;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
            proxy_connect_timeout 5s;
            proxy_read_timeout 60s;
        }

        # Frontend : Angular en développement
        location / {
            auth_basic off;

            proxy_pass http://127.0.0.1:4200;
            proxy_http_version 1.1;
            proxy_set_header Host $host;
            proxy_set_header X-Real-IP $remote_addr;
            proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
            proxy_set_header X-Forwarded-Proto $scheme;
        }
    }
```

Le serveur du port 80 ne sert pas l’application : `return 301` redirige vers HTTPS en conservant le nom d’hôte et le chemin demandé. Le port 443 termine TLS. Le bloc `/api/` est placé avant `/`; le préfixe `^~` donne priorité aux appels API afin qu’ils ne soient pas envoyés au frontend. Le `proxy_pass` conserve le chemin : `/api/users` arrive au backend sous `/api/users`.

### Explication des directives

- `listen 80;` reçoit HTTP; `return 301 https://$host$request_uri;` redirige vers la version chiffrée en gardant l’URL.
- `listen 443 ssl;` active TLS sur le port HTTPS standard. `ssl_certificate` indique le certificat public et `ssl_certificate_key` sa clé privée. `ssl_protocols` limite les versions aux protocoles TLS 1.2 et 1.3.
- `server_name oliveconnect.test;` sélectionne ce bloc quand le navigateur demande ce nom d’hôte.
- `proxy_pass` transmet la requête au service indiqué : port `8081` pour Spring Boot, port `4200` pour Angular.
- `proxy_http_version 1.1;` utilise HTTP/1.1 vers le service cible.
- Les `proxy_set_header` transmettent au service cible le nom demandé, l’adresse du client et le protocole reçu par Nginx.
- `limit_req zone=limite_ip burst=20 nodelay;` applique à l’API la zone définie dans `http`, avec un débit moyen de 5 requêtes/seconde par IP et une tolérance de rafale jusqu’à 20. Les requêtes au-delà sont rejetées. Cette limitation n’est pas appliquée au frontend afin de ne pas casser le chargement des modules Angular en développement.
- `proxy_connect_timeout 5s;` limite l’attente de connexion au backend; `proxy_read_timeout 60s;` autorise une réponse plus longue pour les opérations API.
- `server_tokens off;` masque la version de Nginx dans les réponses d’erreur.
- Les deux `location` avec `deny all` bloquent les fichiers cachés et certaines extensions sensibles (secrets, configuration, sauvegardes, journaux). L’exception `.angular` permet à Vite, en mode développement seulement, de charger ses modules; elle sera retirée en production.
- `client_max_body_size 10m;` plafonne la taille des corps de requête, notamment les imports de fichiers.
- `add_header ... always;` ajoute des en-têtes de sécurité y compris sur les réponses d’erreur : `nosniff` désactive le MIME sniffing, `SAMEORIGIN` limite l’intégration en iframe, et `Referrer-Policy` réduit les informations de référent envoyées.

## 3. Autoriser le nom dans Angular

Dans `oliveconnect-frontend/angular.json`, sous `projects.oliveconnect-frontend.architect.serve.options`, ajouter le nom à côté de `proxyConfig` :

```json
"options": {
  "proxyConfig": "proxy.conf.json",
  "allowedHosts": ["oliveconnect.test"]
}
```

Cette option autorise le serveur de développement Angular à accepter le nom transmis par Nginx. Redémarrez `ng serve` après ce changement.

## 4. Créer et faire reconnaître le certificat local

La méthode ci-dessous utilise OpenSSL s’il est déjà présent avec Git for Windows. Dans PowerShell, vérifiez-le avec `where.exe openssl`; adaptez le chemin de l’exécutable dans la commande si besoin. Exemple avec OpenSSL de Git :

```powershell
New-Item -ItemType Directory -Force C:\nginx\certs
& "C:\Program Files\Git\usr\bin\openssl.exe" req -x509 -newkey rsa:2048 -nodes -sha256 -days 365 -keyout C:\nginx\certs\oliveconnect.test-key.pem -out C:\nginx\certs\oliveconnect.test.pem -subj "/CN=oliveconnect.test" -addext "subjectAltName=DNS:oliveconnect.test" -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,digitalSignature,keyEncipherment,keyCertSign,cRLSign"
```

Faites confiance au certificat pour le compte Windows courant (PowerShell administrateur recommandé) :

```powershell
certutil -user -addstore -f Root C:\nginx\certs\oliveconnect.test.pem
```

Ne partagez pas le fichier de clé `oliveconnect.test-key.pem`. Le certificat est destiné à la démonstration locale, pas à un site public.

Vérifiez que le Nginx installé inclut le module SSL :

```powershell
C:\nginx\nginx.exe -V 2>&1 | Select-String "http_ssl_module"
```

La sortie doit contenir `--with-http_ssl_module`.

## 5. Résoudre le nom localement

Ouvrez le Bloc-notes en tant qu’administrateur et ajoutez cette ligne à `C:\Windows\System32\drivers\etc\hosts` :

```text
127.0.0.1 oliveconnect.test
```

Le fichier `hosts` associe ce nom à votre machine. Pour utiliser `https://oliveconnect.test/` sans numéro de port, Nginx doit pouvoir écouter sur les ports 80 et 443. Si Apache (`httpd`) utilise l’un de ces ports, arrêtez-le ou configurez-le pour libérer les ports. Pour un port HTTPS personnalisé, par exemple 4443, utilisez `listen 4443 ssl;` et l’URL `https://oliveconnect.test:4443/`.

## 6. Démarrer et vérifier les services

Terminal Angular :

```powershell
cd D:\tp\PROJECTS\JEE_MongoDB\OliveConnect\oliveconnect-frontend
npm start -- --host 127.0.0.1 --port 4200
```

Terminal backend : définissez le port et les origines CORS avant de démarrer Spring Boot :

Le domaine du navigateur doit aussi figurer dans `app.cors.allowed-origins`. La configuration de développement inclut `https://oliveconnect.test`; si `APP_CORS_ALLOWED_ORIGINS` est défini dans l’environnement, cette variable remplace la liste par défaut et doit donc contenir cette origine exacte.

```powershell
cd D:\tp\PROJECTS\JEE_MongoDB\OliveConnect\oliveconnect-backend
$env:SERVER_PORT = "8081"
$env:APP_CORS_ALLOWED_ORIGINS = "https://oliveconnect.test,http://localhost:4200,http://127.0.0.1:4200"
..\mvnw.cmd spring-boot:run
```

MongoDB doit aussi être démarré. Avant d’essayer le site via Nginx, les deux destinations doivent répondre :

```powershell
Invoke-WebRequest http://127.0.0.1:4200/ -UseBasicParsing
Test-NetConnection 127.0.0.1 -Port 8081
```

Testez puis rechargez Nginx :

```powershell
cd C:\nginx
.\nginx.exe -t
.\nginx.exe -s reload
```

Ouvrez `https://oliveconnect.test/`. Testez également la redirection et la réponse HTTPS :

```powershell
curl.exe -I http://oliveconnect.test/
curl.exe -I https://oliveconnect.test/
```

La première commande doit répondre `301` avec un en-tête `Location: https://oliveconnect.test/`; la seconde doit répondre `200`. Si le navigateur a été ouvert avant l’ajout du certificat dans le magasin de confiance, fermez-le puis rouvrez-le. Si Nginx renvoie `502 Bad Gateway`, vérifiez les services cibles et `C:\nginx\logs\error.log` : `connect() failed` indique que le service du port ciblé ne répond pas.

## Mesures de sécurité et de performance

Sécurité configurée ou conservée : limitation de débit sur l’API, masquage de version, refus de fichiers sensibles, en-têtes de sécurité et taille maximale des requêtes.

Performances déjà configurées dans le bloc global `http` du fichier existant : `gzip on` compresse les réponses compatibles, `keepalive_timeout` garde les connexions client réutilisables, et `worker_processes 2` permet à Nginx de traiter plusieurs connexions. `sendfile on` aide lorsque Nginx sert directement des fichiers. Avec le proxy actuel vers Angular en développement, le cache long des fichiers statiques n’est pas activé; pour cela, il faudra utiliser un build de production servi directement par Nginx.
