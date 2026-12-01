# OliveConnect : droits des utilisateurs (T69)

Les droits existent à deux niveaux : le **système** (comptes Linux, fichiers, réseau) et l'**application** (rôles OliveConnect, jeton JWT). Les deux se complètent : un utilisateur de l'application n'a aucun accès au serveur, et un compte du serveur n'a aucun rôle dans l'application.

Les valeurs marquées « à adapter » dépendent du serveur de production. Le relevé réel d'une machine se produit avec `sudo bash deploy/collect-system-info.sh > deploy/rapport-systeme.md`.

---

## 1. Comptes système

| Compte | Rôle | Shell de connexion | Droits |
|---|---|---|---|
| Compte d'administration (un par personne, à adapter) | Installer, configurer, déployer | oui | Membre du groupe `sudo`, connexion **par clé SSH uniquement** |
| `www-data` | Exécute les processus de Nginx | non | Lit le site (`/var/www/oliveconnect`) et la clé TLS (groupe), n'écrit nulle part |
| Compte de service de l'application (à adapter, géré par le membre 2) | Exécute le JAR Spring Boot sous systemd | non | Lit son JAR et sa configuration, écrit ses journaux |
| `mongodb` (géré par le membre 3) | Exécute MongoDB | non | Lit et écrit les fichiers de données de MongoDB |
| `root` | Administration système | connexion SSH interdite | Utilisé uniquement par `sudo` |

Principe appliqué : **moindre privilège**. Chaque service tourne sous son propre compte, sans shell de connexion, et ne possède que les fichiers dont il a besoin.

## 2. Permissions des fichiers

| Élément | Propriétaire et groupe | Droits | Raison |
|---|---|---|---|
| `/var/www/oliveconnect` (dossier du site) | `www-data:www-data` | `755`, fichiers `644` | Nginx lit, personne d'autre n'écrit |
| `/etc/nginx/sites-available/oliveconnect` | `root:root` | `644` | Configuration modifiable par l'administrateur seulement |
| `/etc/nginx/ssl/` | `root:www-data` | `750` | Dossier des certificats inaccessible aux autres comptes |
| Clé privée TLS (`*-key.pem`) | `root:www-data` | `640` | Nginx la lit au démarrage, personne d'autre |
| Certificat (`*.pem`, public) | `root:www-data` | `644` | Information publique |
| `/var/log/nginx/` | `root:adm` | `755` | Journaux lisibles par le groupe `adm` |

La clé privée et les certificats ne sont **jamais** ajoutés à Git.

## 3. Accès réseau (UFW)

| Port | Règle | Raison |
|---|---|---|
| 22/tcp (SSH) | autorisé, limité aux adresses des administrateurs | Administration à distance |
| 80/tcp, 443/tcp | autorisés (profil « Nginx Full ») | Site et API, le port 80 redirige vers 443 |
| 8080/tcp (Spring Boot) | **non ouvert** | Joint uniquement par Nginx sur `127.0.0.1` |
| 27017/tcp (MongoDB) | **non ouvert** | Joint uniquement par l'application sur `127.0.0.1` |

Politique par défaut : tout le trafic entrant est refusé, sauf les règles ci-dessus. Vérification : `sudo ufw status verbose`.

## 4. SSH durci (production)

Ajouter un administrateur (sur le serveur) :

```bash
sudo adduser prenom
sudo usermod -aG sudo prenom
sudo -u prenom mkdir -p /home/prenom/.ssh
# coller la clé publique de la personne (fichier .pub, jamais la clé privée) :
echo "ssh-ed25519 AAAA... prenom@poste" | sudo -u prenom tee /home/prenom/.ssh/authorized_keys
sudo chmod 700 /home/prenom/.ssh && sudo chmod 600 /home/prenom/.ssh/authorized_keys
```

Interdire les mots de passe et la connexion de `root`, **après** avoir vérifié qu'une connexion par clé fonctionne, en gardant une session ouverte pendant l'essai pour éviter de se verrouiller dehors :

```bash
printf 'PasswordAuthentication no\nPermitRootLogin no\nPubkeyAuthentication yes\n' | sudo tee /etc/ssh/sshd_config.d/50-oliveconnect.conf
sudo sshd -t && sudo systemctl reload ssh
sudo sshd -T | grep -E '^(permitrootlogin|passwordauthentication|pubkeyauthentication) '
```

Retirer un administrateur : `sudo deluser prenom sudo` puis, si la personne quitte le projet, `sudo deluser --remove-home prenom`.

---

## 5. Rôles de l'application

Six rôles : `ADMIN`, `FARMER` (agriculteur), `COLLECTION_MANAGER` (responsable de collecte), `TEAM_LEADER` (chef d'équipe), `LOGISTICS_MANAGER` (responsable logistique), `PRESS_MANAGER` (responsable du pressoir).

**Authentification.** Connexion par `POST /api/auth/login` (email et mot de passe), jeton JWT valable 24 heures (`app.jwt.expiration-ms`), envoyé dans `Authorization: Bearer ...`. Les mots de passe sont stockés sous forme de hash BCrypt. À chaque requête, le compte est relu en base : un compte **désactivé** est refusé immédiatement, même avec un jeton encore valide.

**Cloisonnement des agriculteurs.** Un compte `FARMER` est lié à un agriculteur (`farmerId`). Il ne voit et ne modifie que ses vergers, ses alertes et ses demandes ; la ressource d'un autre agriculteur répond 404. Un compte `FARMER` sans agriculteur associé est refusé.

### Menu et écrans (d'après `nav-items.ts` et `app.routes.ts`)

| Écran | ADMIN | FARMER | COLLECTION_MANAGER | TEAM_LEADER | LOGISTICS_MANAGER | PRESS_MANAGER |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| Tableau de bord | oui | | oui | | oui | |
| Mon espace (demandes de l'agriculteur) | | oui | | | | |
| Demandes de récolte, tournées | oui | | oui | | | |
| Vue équipe | oui | | | oui | | |
| Ressources | oui | | | | oui | |
| Vergers | oui | oui | oui | | | |
| Alertes | oui | oui | oui | oui | | |
| Référentiels et statistiques | oui | | oui | | | |
| Comptes (administration) | oui | | | | | |
| Capacité des pressoirs | oui | | | | | oui |
| Carte | oui | oui | oui | oui | | |
| Pesées | | oui | | | | |

Le menu masque seulement les liens inutiles. **Le serveur reste l'autorité** : chaque route de l'API vérifie le rôle, et un appel direct hors menu est refusé (403).

### API du lot 1

| Route | Rôles autorisés |
|---|---|
| `GET /api/farmers`, `GET /api/farmers/{ref}` | tous (un agriculteur ne voit que sa fiche) |
| `POST`, `PUT /api/farmers` | ADMIN, COLLECTION_MANAGER |
| `DELETE /api/farmers/{ref}` | ADMIN (refusé s'il a des vergers, des alertes ou un compte) |
| `GET /api/varieties` | tous |
| `POST`, `PUT`, `DELETE /api/varieties` | ADMIN (suppression refusée si la variété est utilisée) |
| `GET /api/orchards` (liste, `nearby`, `geojson`) | tous (un agriculteur ne voit que ses vergers) |
| `POST`, `PUT`, `DELETE /api/orchards` | FARMER (les siens), ADMIN, COLLECTION_MANAGER |
| `GET /api/alerts` | tous (un agriculteur ne voit que les siennes) |
| `POST /api/alerts` | FARMER, ADMIN, COLLECTION_MANAGER, TEAM_LEADER |
| `PATCH /api/alerts/{ref}/status` | ADMIN, COLLECTION_MANAGER, TEAM_LEADER |
| `GET`, `POST`, `PUT /api/users` | ADMIN uniquement |
| `POST /api/auth/login` | public |
| `GET /api/auth/me` | tout compte connecté |

Les droits des lots 2 et 3 sont déclarés dans leurs contrôleurs (`@PreAuthorize`) : les consulter pour compléter ce tableau.

### Règles de gestion des comptes

- Seul l'ADMIN crée, modifie, active ou désactive un compte. Il n'y a **pas de suppression** : on désactive.
- Un administrateur ne peut ni changer son propre rôle ni désactiver son propre compte, pour ne jamais se retrouver sans administrateur.
- Un compte `FARMER` doit être lié à un agriculteur existant, et un agriculteur n'a qu'un seul compte.
- Les adresses email sont uniques et enregistrées en minuscules.

### Désactiver un accès applicatif

Écran « Comptes » (administrateur), action « Désactiver » : le compte est refusé dès la requête suivante, sans attendre l'expiration du jeton. Pour retirer un accès **système** (SSH), voir la section 4.

## 6. Points d'amélioration identifiés

- Protéger les routes d'import (`/api/imports/**`) par rôle (`ADMIN`, `COLLECTION_MANAGER`, et `PRESS_MANAGER` pour la capacité des pressoirs) : à ce jour, tout compte connecté peut lancer un import.
- Limiter le nombre de tentatives de connexion par adresse (Nginx `limit_req` sur `/api/auth/login`) contre les attaques par essais répétés.
- Remplacer, en production, le certificat local `mkcert` par un certificat Let's Encrypt (`certbot --nginx`, renouvellement vérifié par `certbot renew --dry-run`).
