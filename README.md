# OliveConnect

**Plateforme de gestion de la collecte des olives**

## 1. Présentation

OliveConnect est une application web destinée à une coopérative oléicole de la région de Sfax. Elle permet de centraliser et de faciliter la gestion des agriculteurs, des vergers, des récoltes et des ressources agricoles.

L'objectif est de faciliter le suivi des opérations de collecte, d'améliorer la gestion des ressources et de fournir des outils de suivi et d'aide à la décision.

## 2. Fonctionnalités principales

- Gestion des utilisateurs et des rôles.
- Gestion des agriculteurs et des vergers.
- Gestion des variétés d'olives.
- Gestion des demandes et des opérations de collecte.
- Gestion des alertes terrain.
- Gestion des tournées de collecte.
- Gestion des ressources humaines et matérielles.
- Gestion des pressoirs et des pesées.
- Carte interactive des vergers.
- Consultation des données météorologiques.
- Tableau de bord et suivi des performances.
- Importation et exploitation de données agricoles externes.

## 3. Technologies utilisées

| Composant | Technologies |
|---|---|
| Backend | Java 21, Spring Boot |
| API | Spring Web MVC, Spring Security |
| Base de données | MongoDB, Spring Data MongoDB |
| Frontend | Angular, TypeScript, HTML, CSS |
| Gestion du projet | Maven |
| Serveur web | Nginx |
| Gestion de versions | Git |

## 4. Architecture générale du projet

Le projet est organisé en deux applications distinctes qui communiquent à travers une API REST :

- **oliveconnect-backend** : contient l'application Spring Boot, les API REST, la logique métier et l'accès à MongoDB.
- **oliveconnect-frontend** : contient l'application Angular et l'interface utilisateur.

### 4.1. Arborescence générale

```text
OliveConnect/
│
├── oliveconnect-backend/
│   ├── .mvn/
│   ├── mvnw
│   ├── mvnw.cmd
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   │   └── isims/oliveconnect/
│       │   │       ├── config/
│       │   │       ├── controller/
│       │   │       ├── service/
│       │   │       ├── repository/
│       │   │       ├── entity/
│       │   │       ├── dto/
│       │   │       ├── exception/
│       │   │       └── security/
│       │   └── resources/
│       │       └── application.properties
│       └── test/
│
├── oliveconnect-frontend/
│   ├── .vscode/
│   ├── public/
│   ├── src/
│   │   ├── app/
│   │   │   ├── core/
│   │   │   ├── shared/
│   │   │   └── features/
│   │   ├── assets/
│   │   ├── main.ts
│   │   ├── index.html
│   │   └── styles.css
│   ├── angular.json
│   ├── package.json
│   ├── package-lock.json
│   └── tsconfig.json
│
└── README.md
```

*Remarque : `assets/` et les dossiers `core/`, `shared/` et `features/` sont des dossiers d'organisation à créer dans le frontend. Les fichiers et dossiers générés automatiquement par Angular sont conservés.*

## 5. Architecture du backend

Le backend suit une architecture en couches afin de séparer les responsabilités et de faciliter la maintenance.

| Package | Responsabilité |
|---|---|
| `config/` | Configuration générale de l'application. |
| `controller/` | Exposition des API REST et réception des requêtes HTTP. |
| `service/` | Implémentation de la logique métier. |
| `repository/` | Accès aux données MongoDB. |
| `entity/` | Modèles de données stockés dans MongoDB. |
| `dto/` | Objets de transfert de données entre le frontend et le backend. |
| `exception/` | Gestion des erreurs et exceptions. |
| `security/` | Authentification, autorisations et sécurité JWT. |

### 5.1. Fonctionnement général

Le traitement d'une requête suit le parcours suivant :

1. Le frontend Angular envoie une requête HTTP.
2. Le Controller reçoit la requête.
3. Le Service applique les règles métier.
4. Le Repository communique avec MongoDB.
5. Les données sont retournées au frontend sous forme de réponse JSON.

## 6. Architecture du frontend

Le frontend est développé avec Angular. Son organisation repose sur la séparation des fonctionnalités et la réutilisation des composants.

### 6.1. Organisation des dossiers

Les dossiers supplémentaires sont organisés dans `src/app/` :

```text
src/app/
│
├── core/
│   ├── services/
│   ├── guards/
│   └── interceptors/
│
├── shared/
│   ├── components/
│   └── models/
│
├── features/
│   ├── authentication/
│   ├── farmers/
│   ├── orchards/
│   ├── alerts/
│   ├── harvest-requests/
│   ├── tours/
│   ├── resources/
│   ├── presses/
│   ├── weighings/
│   └── dashboard/
│
├── app.ts
├── app.html
├── app.css
├── app.config.ts
└── app.routes.ts
```

### 6.2. Rôle des dossiers

| Dossier | Responsabilité |
|---|---|
| `core/` | Services globaux, guards et interceptors. |
| `shared/` | Composants réutilisables et modèles partagés. |
| `features/` | Regroupement des fonctionnalités métier. |

### 6.3. Fonctionnalités frontend

- `authentication/` : authentification et connexion.
- `farmers/` : gestion des agriculteurs.
- `orchards/` : gestion des vergers.
- `alerts/` : gestion des alertes terrain.
- `harvest-requests/` : gestion des demandes de récolte.
- `tours/` : gestion des tournées de collecte.
- `resources/` : gestion des ressources humaines et matérielles.
- `presses/` : gestion des pressoirs.
- `weighings/` : gestion des pesées.
- `dashboard/` : tableaux de bord et statistiques.

Chaque fonctionnalité pourra contenir ses propres composants, services et modèles selon les besoins de son implémentation.

## 7. Base de données

MongoDB est utilisé comme système de gestion de base de données NoSQL.

Les données opérationnelles sont organisées en collections :

- `users` : utilisateurs et informations d'authentification.
- `farmers` : agriculteurs.
- `orchards` : vergers.
- `varieties` : variétés d'olives.
- `alerts` : alertes terrain.
- `harvestRequests` : demandes de récolte.
- `tours` : tournées de collecte.
- `resources` : ressources humaines et matérielles.
- `supplies` : fournitures agricoles.
- `notifications` : notifications.
- `presses` : pressoirs.
- `weighings` : opérations de pesée.
- `weatherObservations` : observations météorologiques.
- `agricultureStatistics` : statistiques agricoles.
- `importJobs` : suivi des importations de données.
- `operationHistory` : historique des opérations.

## 8. Installation et lancement

### 8.1. Prérequis

- JDK 21
- MongoDB
- Node.js et npm
- Angular CLI
- IntelliJ IDEA ou Visual Studio Code
- Git

### 8.2. Configuration MongoDB

Dans le fichier :

`oliveconnect-backend/src/main/resources/application.properties`

Configuration de base :

```properties
spring.application.name=OliveConnect
spring.data.mongodb.uri=mongodb://localhost:27017/oliveconnect
server.port=8080
```

### 8.3. Lancer le backend sous Windows

Depuis le dossier racine du projet :

```powershell
cd oliveconnect-backend
.\mvnw.cmd spring-boot:run
```

Le backend sera accessible à l'adresse :

http://localhost:8080

### 8.4. Lancer le frontend

Ouvrir un deuxième terminal depuis le dossier racine :

```powershell
cd oliveconnect-frontend
npm install
ng serve
```

Le frontend sera accessible à l'adresse :

http://localhost:4200

### 8.5. Exécuter les tests backend

Depuis le dossier racine :

```powershell
cd oliveconnect-backend
.\mvnw.cmd test
```

## 9. Communication entre frontend et backend

Le frontend Angular communique avec le backend Spring Boot à travers des API REST.

| Application | Adresse locale |
|---|---|
| Frontend Angular | `http://localhost:4200` |
| Backend Spring Boot | `http://localhost:8080` |
| MongoDB | `mongodb://localhost:27017` |

Les requêtes HTTP du frontend permettent d'effectuer les opérations de consultation, d'ajout, de modification et de suppression des données.

## 10. Répartition du travail

Le projet est réalisé par une équipe de trois membres. Chaque membre prend en charge un ensemble de fonctionnalités métier.

- **Membre 1 :** utilisateurs, authentification, agriculteurs, vergers, variétés et alertes.
- **Membre 2 :** demandes de récolte, tournées, ressources, fournitures et notifications.
- **Membre 3 :** pressoirs, pesées, données météorologiques, imports, carte et tableaux de bord.

## 11. Gestion de versions

Git est utilisé pour le suivi des modifications et le travail collaboratif.

Chaque membre développe ses fonctionnalités sur une branche dédiée. Les modifications sont ensuite intégrées dans la branche commune après vérification et résolution des éventuels conflits.