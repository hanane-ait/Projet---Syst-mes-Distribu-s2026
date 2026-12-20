# E-Bank — Demande de crédit sécurisée

Application micro-services E-Bank complétée par un **parcours de demande de crédit**, du dépôt par le client à la décision du conseiller, avec **deux canaux de dépôt** : Angular et le chatbot Telegram via MCP.
Technologies : Spring Boot 4, Spring Security (OAuth2 resource server), Spring AI MCP, Apache Kafka, PostgreSQL, Keycloak (OIDC), Angular.

> **État des preuves.** Les captures des sections 6.1 à 6.6 proviennent de tests réels exécutés sur ce projet (API, base, Kafka, Angular). Les captures du parcours **Telegram** (section 7) restent à réaliser avec le bot : la liste exacte est donnée plus bas.

---

## 1. Architecture

![Architecture E-Bank](docs/architecture.svg)

| Composant | Port | Rôle |
|---|---|---|
| Keycloak (Docker) | 8080 | Authentification OIDC/OAuth2, rôles `CLIENT` et `CONSEILLER` |
| API Gateway | 9999 | Point d'entrée d'Angular, validation des JWT, CORS |
| **credit-service** | 8058 | Demandes de crédit (PostgreSQL 5433), API REST, **serveur MCP**, liaison Telegram, publication Kafka |
| **notification-service** | 8059 | Consomme les décisions, notifications consultables (PostgreSQL 5434) |
| **ebank-bot** | 8060 | Chatbot Telegram : dialogue de dépôt, client MCP |
| Apache Kafka (Docker) | 9092 | Topics `credit.request.created` et `credit.request.decided` |
| Angular | 4200 | Espace client et espace conseiller |

### 1.1 Les deux parcours de dépôt

```mermaid
sequenceDiagram
    autonumber
    actor C as Client
    participant A as Angular
    participant K as Keycloak
    participant G as Gateway
    participant CS as credit-service
    participant T as Bot Telegram
    participant Q as Kafka
    participant N as notification-service

    Note over C,CS: Parcours 1 : Angular
    C->>A: formulaire montant + durée, confirmation
    A->>K: login OIDC (PKCE)
    K-->>A: JWT (sub, rôle CLIENT)
    A->>G: POST /credit-service/credit-requests (Bearer)
    G->>CS: JWT validé
    CS->>CS: enregistre (En attente) puis commit SQL
    CS->>Q: credit.request.created (clé = référence)
    CS-->>A: référence

    Note over C,CS: Parcours 2 : Telegram via MCP
    C->>A: « Associer Telegram » (session authentifiée)
    A->>CS: POST /telegram-links/code
    CS-->>A: code à usage unique (10 min)
    C->>T: /link CODE
    T->>CS: outil MCP link_telegram_account
    CS->>CS: lie chatId ↔ sub Keycloak
    C->>T: /credit, montant, durée, récapitulatif, « OUI »
    T->>CS: outil MCP submit_credit_request
    CS->>CS: même service de création que l'API REST
    CS->>Q: credit.request.created
    CS-->>T: référence
    T-->>C: référence

    Note over CS,N: Décision et notification
    CS->>Q: credit.request.decided (après décision du conseiller)
    Q->>N: consommation, déduplication par eventId
    N->>N: une notification par événement
    C->>A: consulte statut et notification
```

**Un seul service pour les deux canaux.** Angular appelle `POST /credit-requests`, le bot appelle l'outil MCP `submit_credit_request` ; les deux passent par `CreditRequestService.create(...)` : mêmes règles, même base, mêmes événements Kafka, mêmes indicateurs de tableau de bord.

### 1.2 Rôle de Keycloak
- Connexion Angular par OpenID Connect (flux code + PKCE), jeton JWT avec les rôles du realm.
- Les API (credit-service, notification-service, gateway) sont des *resource servers* OAuth2 : elles valident la signature et l'émetteur du JWT, puis appliquent les droits **côté serveur**.
- Le `sub` du JWT est l'identité vérifiée du client ; il rattache chaque demande et chaque notification à son propriétaire.

### 1.3 Appel via MCP
- `credit-service` expose des outils MCP : `get_telegram_link_status`, `link_telegram_account`, `submit_credit_request`, `list_my_credit_requests`.
- L'identité n'est **jamais** fournie par le bot : le client génère dans Angular (session authentifiée) un code à usage unique ; le bot le transmet ; le microservice lie alors le `chatId` Telegram au `sub` Keycloak.
- Le dialogue Telegram est une **machine d'états déterministe** : montant → durée → récapitulatif → réponse « OUI ». Aucun appel MCP avant la confirmation ; abandon, « NON », `/annuler` ou expiration (10 min) ne créent aucune demande.
- Un canal MCP est protégé par un secret partagé (`BOT_CHANNEL_SECRET`) ; l'identifiant du brouillon sert de clé d'idempotence (pas de doublon si « OUI » est renvoyé après une panne).

### 1.4 Échanges Kafka
- Publication **après le commit SQL** (`AFTER_COMMIT`), clé Kafka = référence de la demande, `eventId` UUID unique.
- `notification-service` consomme `credit.request.decided` ; déduplication par `eventId` (contrôle applicatif + contrainte SQL `UNIQUE`), reprise à l'offset après arrêt, retry en cas d'erreur de base.

---

## 2. Droits appliqués côté serveur

| Opération | CLIENT | CONSEILLER |
|---|---|---|
| `POST /credit-requests` (dépôt) | oui | 403 |
| `GET /credit-requests/me`, `GET /credit-requests/{ref}` | oui, **ses demandes uniquement** (403 sinon) | – |
| `GET /credit-requests`, `/advisor/{ref}` | 403 | oui |
| `PUT /credit-requests/{ref}/decision` | 403 | oui (motif obligatoire au refus, décision définitive) |
| `GET /credit-requests/dashboard?from=&to=` | 403 | oui |
| `POST /telegram-links/code`, `GET/DELETE /telegram-links/me` | oui | 403 |
| `GET /notification-service/notifications/me` | ses notifications | – |

---

## 3. Prérequis
Java 21, Node 20+, Docker, un bot Telegram (`@BotFather`). Chaque module fournit son `mvnw`.

## 4. Lancement
```powershell
# 0. Configuration (jamais de secret dans Git)
copy .env.example .env      # renseigner TELEGRAM_BOT_TOKEN, TELEGRAM_BOT_USERNAME, DISCORD_BOT_TOKEN...
Get-Content .env | Where-Object { $_ -match '^\s*[^#\s][^=]*=' } | ForEach-Object { $k,$v = $_ -split '=',2; Set-Item "env:$($k.Trim())" $v.Trim() }

# 1. Infrastructure : Kafka, 2 PostgreSQL, Keycloak (realm importé)
docker compose up -d

# 2. Micro-services (un terminal chacun, dans cet ordre)
cd discovery-service;    .\mvnw.cmd spring-boot:run
cd customer-service;     .\mvnw.cmd spring-boot:run
cd ebank-service;        .\mvnw.cmd spring-boot:run
cd credit-service;       .\mvnw.cmd spring-boot:run
cd notification-service; .\mvnw.cmd spring-boot:run
cd gateway-service;      .\mvnw.cmd spring-boot:run
cd ebank-bot;            .\mvnw.cmd spring-boot:run   # .env chargé dans ce terminal

# 3. Front
cd angular-front; npm install; npm start     # http://localhost:4200
```
Tests unitaires (sans infrastructure) : `.\mvnw.cmd test` dans `credit-service`, `notification-service` et `ebank-bot`.

### Configuration de Kafka
- Image `apache/kafka:4.1.1`, mode KRaft, un nœud, `localhost:9092` (voir `docker-compose.yml`). Topics créés à la première publication.
- Producteur : `acks=all`, idempotence activée, sérialiseurs `String` (JSON construit par `CreditEvent#toJson`).
- Consommateur : groupe `notification-service`, `auto.offset.reset=earliest`, `DefaultErrorHandler` (10 tentatives × 2 s).
- Observer les événements :
```powershell
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --include 'credit\..*' --from-beginning --property print.key=true
```

## 5. Comptes de démonstration (realm `ebank-realm`)

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `client.demo` | `ClientDemo123!` | CLIENT |
| `client2.demo` | `Client2Demo123!` | CLIENT (preuve d'isolation) |
| `advisor.demo` | `AdvisorDemo123!` | CONSEILLER |

Console Keycloak : http://localhost:8080. Mots de passe de démonstration uniquement. Données fictives : 4 demandes `CR-DEMO…` au premier démarrage (`SEED_ENABLED=false` pour les désactiver).

---

## 6. Tests réalisés et captures (parcours API / Angular)

### 6.1 Connexion et dépôt depuis Angular
![Page de connexion Keycloak depuis Angular (OIDC)](docs/captures/32-login-angular-keycloak.png)
*Capture 32 — Page de connexion Keycloak depuis Angular (OIDC)*

![Espace client : formulaire de dépôt et référence reçue](docs/captures/33-espace-client-depot.png)
*Capture 33 — Espace client : formulaire de dépôt et référence reçue*

![Espace client : historique des demandes (source, statut, motif)](docs/captures/34-historique-demandes.png)
*Capture 34 — Espace client : historique des demandes (source, statut, motif)*

![Dépôt d'une demande (source ANGULAR) : réponse de l'API et ligne en base creditdb](docs/captures/02-depot-angular-api-et-base.png)
*Capture 02 — Dépôt d'une demande (source ANGULAR) : réponse de l'API et ligne en base creditdb*

### 6.2 Événement Kafka à la création
![Événement credit.request.created dans Kafka (clé = référence, eventId unique)](docs/captures/03-kafka-evenement-created.png)
*Capture 03 — Événement credit.request.created dans Kafka (clé = référence, eventId unique)*

### 6.3 Décision du conseiller
![Obtention du jeton OAuth2 du conseiller (advisor.demo)](docs/captures/04-token-conseiller.png)
*Capture 04 — Obtention du jeton OAuth2 du conseiller (advisor.demo)*

![La demande est « En attente » avant décision](docs/captures/05-demande-en-attente.png)
*Capture 05 — La demande est « En attente » avant décision*

![Décision du conseiller : demande acceptée avec motif](docs/captures/06-decision-acceptee.png)
*Capture 06 — Décision du conseiller : demande acceptée avec motif*

![Décision conservée en base et événement credit.request.decided publié](docs/captures/07-base-et-kafka-decided.png)
*Capture 07 — Décision conservée en base et événement credit.request.decided publié*

### 6.4 Notification consultable par le client
![notification-service actif (UP) et sa base notificationdb](docs/captures/08-notification-service-actif.png)
*Capture 08 — notification-service actif (UP) et sa base notificationdb*

![Groupe de consommateurs Kafka et notification créée à partir de l'événement](docs/captures/09-consommateur-et-notification.png)
*Capture 09 — Groupe de consommateurs Kafka et notification créée à partir de l'événement*

![Notification retournée au client par l'API](docs/captures/10-notification-via-api.png)
*Capture 10 — Notification retournée au client par l'API*

![Espace client : notification de décision](docs/captures/35-notification-angular.png)
*Capture 35 — Espace client : notification de décision*

### 6.5 Idempotence : rejeu du même événement
Le consommateur est repositionné sur l'offset 0 pour relire l'événement de décision ; le client conserve **une seule** notification.

![Contrôle : un seul enregistrement par eventId, offsets du groupe](docs/captures/11-un-seul-eventid-avant-rejeu.png)
*Capture 11 — Contrôle : un seul enregistrement par eventId, offsets du groupe*

![Rejeu de l'événement : réinitialisation des offsets (dry-run puis exécution)](docs/captures/12-rejeu-reset-offsets.png)
*Capture 12 — Rejeu de l'événement : réinitialisation des offsets (dry-run puis exécution)*

![Après rejeu : toujours une seule notification par eventId](docs/captures/13-aucun-doublon-apres-rejeu.png)
*Capture 13 — Après rejeu : toujours une seule notification par eventId*

![Offsets du groupe après rejeu : événement relu et ignoré](docs/captures/14-offsets-apres-rejeu.png)
*Capture 14 — Offsets du groupe après rejeu : événement relu et ignoré*

### 6.6 Sécurité et isolation entre clients
Création d'un second client puis preuves d'isolation :

![Création du second client client2.demo dans Keycloak](docs/captures/17-keycloak-creation-client2.png)
*Capture 17 — Création du second client client2.demo dans Keycloak*

![Attribution du rôle CLIENT à client2.demo](docs/captures/18-keycloak-role-client.png)
*Capture 18 — Attribution du rôle CLIENT à client2.demo*

![Définition du mot de passe de client2.demo](docs/captures/19-keycloak-mot-de-passe-client2.png)
*Capture 19 — Définition du mot de passe de client2.demo*

![Jeton obtenu pour client2.demo](docs/captures/20-token-client2.png)
*Capture 20 — Jeton obtenu pour client2.demo*

![Demande du client 2 et lignes en base (deux clients distincts)](docs/captures/21-demande-client2-et-base.png)
*Capture 21 — Demande du client 2 et lignes en base (deux clients distincts)*

Un client ne peut ni lister toutes les demandes, ni décider, ni lire la demande d'un autre :

![Un CLIENT ne peut pas lister toutes les demandes : HTTP 403](docs/captures/15-securite-client-liste-403.png)
*Capture 15 — Un CLIENT ne peut pas lister toutes les demandes : HTTP 403*

![Un CLIENT ne peut pas prendre de décision : HTTP 403](docs/captures/16-securite-client-decision-403.png)
*Capture 16 — Un CLIENT ne peut pas prendre de décision : HTTP 403*

![Le client 1 ne peut pas lire la demande du client 2 : HTTP 403](docs/captures/22-client1-lit-demande-client2-403.png)
*Capture 22 — Le client 1 ne peut pas lire la demande du client 2 : HTTP 403*

![Le client 2 lit sa propre demande : autorisé](docs/captures/23-client2-lit-sa-demande.png)
*Capture 23 — Le client 2 lit sa propre demande : autorisé*

![Le conseiller voit les demandes de tous les clients](docs/captures/24-conseiller-voit-toutes-les-demandes.png)
*Capture 24 — Le conseiller voit les demandes de tous les clients*

Traitement de la demande du client 2 et notifications rattachées à la bonne identité :

![Décision du conseiller sur la demande du client 2](docs/captures/25-decision-demande-client2.png)
*Capture 25 — Décision du conseiller sur la demande du client 2*

![Notifications en base : une par événement, chacune rattachée à son client](docs/captures/26-notifications-en-base.png)
*Capture 26 — Notifications en base : une par événement, chacune rattachée à son client*

![Notifications du client 1 via l'API](docs/captures/27-notifications-client1-api.png)
*Capture 27 — Notifications du client 1 via l'API*

![Identité : le sub Keycloak correspond au customerId de la notification](docs/captures/28-identite-sub-keycloak.png)
*Capture 28 — Identité : le sub Keycloak correspond au customerId de la notification*

![Notifications du client 2 via la gateway](docs/captures/29-notifications-client2-gateway.png)
*Capture 29 — Notifications du client 2 via la gateway*

![Détail des notifications du client 2](docs/captures/30-notifications-client2-detail.png)
*Capture 30 — Détail des notifications du client 2*

![Synthèse : chaque client ne voit que ses notifications](docs/captures/31-synthese-isolation-notifications.png)
*Capture 31 — Synthèse : chaque client ne voit que ses notifications*

---

## 7. Parcours Telegram : captures à réaliser avec le bot

Ces captures ne peuvent pas être remplacées par des images simulées : elles doivent venir d'une exécution réelle. Placez-les dans `docs/captures/` avec les noms ci-dessous, puis ajoutez les liens `![](docs/captures/NOM.png)` dans cette section.

| Fichier à créer | Ce qu'il faut montrer | Comment |
|---|---|---|
| `T1-telegram-association.png` | Code généré dans Angular + `/link CODE` + confirmation du bot | Espace client → « Associer Telegram », puis `/link CODE` |
| `T2-telegram-depot.png` | `/credit`, montant, durée, récapitulatif, « OUI », référence | Dialogue complet dans Telegram |
| `T3-telegram-abandon.png` | Dialogue interrompu (« NON » ou `/annuler`) + liste Angular inchangée | Récapitulatif puis `NON` |
| `T4-deux-demandes-meme-client.png` | Une demande ANGULAR et une TELEGRAM pour le même compte | Espace client, colonne « Source » |
| `T5-conseiller-liste.png` | Les deux demandes dans l'interface conseiller | Connexion `advisor.demo` |
| `T6-dashboard-avant-apres.png` | Compteurs et délai moyen avant/après décision, filtre de période | Page conseiller |
| `T7-statut-client-apres-decision.png` | Statut mis à jour dans l'espace client | Après décision de la demande Telegram |
| `T8-notification-consommateur-arrete.png` | Consommateur arrêté, décision, redémarrage, notification reçue | Arrêter puis relancer `notification-service` |
| `T9-extension-mes-demandes.png` | `/mes_demandes` dans Telegram | Extension « suivi via Telegram » |
| `T10-service-indisponible.png` | Message du bot quand credit-service est arrêté | Arrêter `credit-service`, confirmer un dépôt |

Vérification de l'abandon côté serveur (aucune demande créée) :
```powershell
docker exec ebank-credit-db psql -U ebank -d creditdb -c "SELECT reference, source, status FROM credit_requests ORDER BY created_at DESC LIMIT 5;"
```

---

## 8. Extension choisie : suivi des demandes via Telegram
Outil MCP `list_my_credit_requests`, exposé par la commande `/mes_demandes` : le client consulte le statut et le motif de **ses seules** demandes ; l'identité vient de la liaison `chatId ↔ sub`, jamais d'un paramètre fourni par le bot. Test unitaire : `CreditMcpToolsTest.listReturnsOnlyRequestsOfTheLinkedCustomer`.

## 9. Scénarios à tester (récapitulatif)

| # | Scénario | Résultat attendu | Preuve |
|---|---|---|---|
| A | Deux demandes (Angular + Telegram), même compte | Les deux dans l'espace client et chez le conseiller | 6.1 + section 7 |
| B | Un autre client lit la demande | 403 | Captures 22 |
| B | Un client appelle dashboard / décision / liste | 403 | Captures 15, 16 |
| C | Dépôt Telegram interrompu | Aucune demande créée | Section 7 (T3) |
| D | Consommateur arrêté puis redémarré | Notification reçue après redémarrage | Section 7 (T8) |
| E | Rejeu du même événement | Aucun doublon | Captures 11 à 14 |
| F | Service de crédit arrêté | Message clair, aucune demande enregistrée | Section 7 (T10) |

Script de vérification automatique des droits : `scripts/demo-scenarios.ps1` (ou `.sh`).

## 10. Choix de conception et limites
- **Canal MCP** protégé par un secret partagé ; en production, un jeton `client_credentials` Keycloak et TLS.
- **Publication Kafka** après commit, sans table « outbox » : si Kafka est indisponible à cet instant, l'erreur est journalisée et l'état SQL reste correct.
- **Sessions de dialogue Telegram** en mémoire du bot : un redémarrage équivaut à un abandon et ne crée jamais de demande.
- Le bot n'est connecté qu'à `credit-service` (les serveurs MCP clients/comptes exigent un jeton CONSEILLER).
- Ne jamais committer `.env` ; régénérer tout jeton exposé.

## 11. Structure
```
credit-service/        demandes, droits, MCP, liaison Telegram, événements Kafka (+ tests)
notification-service/  consommateur Kafka idempotent, notifications (+ tests)
ebank-bot/             dialogue Telegram, passerelle MCP (+ tests)
gateway-service/       routes, JWT, CORS
angular-front/         espace client et espace conseiller
keycloak/              realm-export.json
scripts/               demo-scenarios, replay-event, watch-events
docs/                  architecture.svg, captures/, README du socle E-Bank
```
