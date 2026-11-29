# Phase 3 – Lot 1 : configuration et utilisation de l'authentification

Livrables T14 (DTO), T17 (entités et repositories) et T21 (authentification JWT, rôles, filtrage par `farmerId`).

## 1. Dépendances à vérifier dans `oliveconnect-backend/pom.xml`

N'ajoutez que celles qui manquent. Les versions de Spring sont gérées par le parent Spring Boot.

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-web</artifactId></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-data-mongodb</artifactId></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-security</artifactId></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-validation</artifactId></dependency>

<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-api</artifactId><version>0.12.6</version></dependency>
<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-impl</artifactId><version>0.12.6</version><scope>runtime</scope></dependency>
<dependency><groupId>io.jsonwebtoken</groupId><artifactId>jjwt-jackson</artifactId><version>0.12.6</version><scope>runtime</scope></dependency>
```

Le code suppose Spring Boot 3.x (imports `jakarta.*`) et Java 21.

## 2. `application.properties`

Fichier partagé : faites un `git pull` avant, ajoutez seulement les lignes manquantes, et poussez vite.

```properties
spring.data.mongodb.uri=mongodb://localhost:27017/oliveconnect?replicaSet=rs0
spring.data.mongodb.auto-index-creation=false

app.jwt.secret=${JWT_SECRET:oliveconnect-dev-secret-change-me-0123456789}
app.jwt.expiration-ms=86400000
app.cors.allowed-origins=http://localhost:4200
```

- Le secret JWT doit contenir **au moins 32 caractères**, sinon l'application refuse de démarrer.
- En production, la valeur vient de la variable d'environnement `JWT_SECRET` (prévu en phase 7, membre 2).
- `auto-index-creation=false` : les index sont créés par les scripts de `db/`.

## 3. Tester l'authentification (PowerShell)

Base initialisée et chargée (`db/init-lot1.js` puis `db/seed/seed-lot1.js`), backend lancé avec `.\mvnw.cmd spring-boot:run` :

```powershell
$body = @{ email = "admin@oliveconnect.tn"; password = "Olive@2026" } | ConvertTo-Json
$r = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login -ContentType "application/json" -Body $body
$r.user          # code USER-001, rôle ADMIN
$r.token         # jeton JWT

Invoke-RestMethod -Uri http://localhost:8080/api/auth/me -Headers @{ Authorization = "Bearer $($r.token)" }
```

Cas d'erreur à constater :

| Appel | Résultat attendu |
|---|---|
| `/api/auth/me` sans en-tête `Authorization` | 401 avec le JSON `{timestamp, status, error, message, path}` |
| `/api/auth/login` avec un mauvais mot de passe | 401 « Identifiants invalides » |
| `/api/auth/login` avec un corps vide | 400 avec le détail des champs invalides |

Comptes de démonstration (mot de passe `Olive@2026`) : voir `docs/installation-mongodb.md`.

## 4. Utilisation par les lots 2 et 3

**Protéger un endpoint par rôle** (dans un contrôleur) :

```java
@PreAuthorize("hasAnyRole('ADMIN','COLLECTION_MANAGER')")
@PostMapping("/api/harvest-requests/{id}/validate")
public HarvestRequestDto validate(@PathVariable String id) { ... }
```

**Filtrer par agriculteur** (dans un service), avec `FarmerAccess` (package `isims.oliveconnect.security`) :

```java
ObjectId only = farmerAccess.restrictedFarmerId();   // null pour le personnel, farmerId pour un FARMER
List<HarvestRequest> list = (only == null) ? repo.findAll() : repo.findByFarmerId(only);

farmerAccess.assertCanAccessFarmer(request.getFarmerId());   // 403 si l'agriculteur vise les données d'un autre
AuthUser me = farmerAccess.currentUser();                    // id, code, email, role, farmerId
```

Erreurs : lancez `ResourceNotFoundException` (404), `DuplicateResourceException` (409) ou `BusinessRuleException` (400). `GlobalExceptionHandler` les convertit au format d'erreur commun. **S'il existe déjà un handler global dans le dépôt (lot 2 ou 3), fusionnez les deux : il ne doit y en avoir qu'un.**

## 5. Points d'attention

- `JwtAuthFilter` n'est volontairement pas un `@Component` (voir son commentaire) : ne le déclarez pas comme bean.
- Les emails sont comparés en minuscules : les comptes créés doivent être enregistrés en minuscules.
- Les identifiants sont exposés dans l'API en `String` hexadécimal (24 caractères), en base ils restent des `ObjectId`.
- Les positions sont reçues en `{ "longitude": ..., "latitude": ... }` et stockées en GeoJSON `[longitude, latitude]`.
