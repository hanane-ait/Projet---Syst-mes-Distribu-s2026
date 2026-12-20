# E-Bank — Demande de crédit sécurisée

Application micro-services E-Bank complétée par un **parcours de demande de crédit**, du dépôt par le client à la décision du conseiller, avec **deux canaux de dépôt** : Angular et le chatbot Telegram via MCP.
Technologies : Spring Boot 4, Spring Security (OAuth2 resource server), Spring AI MCP, Apache Kafka, PostgreSQL, Keycloak (OIDC), Angular.

> **État des preuves.** Les captures des sections 6.1 à 6.6 proviennent de tests réels exécutés sur ce projet (API, base, Kafka, Angular). Les captures du parcours **Telegram** (section 7) restent à réaliser avec le bot : la liste exacte est donnée plus bas.

---

## 1. Architecture

<img width="334" height="201" alt="image" src="https://github.com/user-attachments/assets/ff2aeecd-4372-4fae-881e-6ccfd48291e9" />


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
<img width="340" height="177" alt="image" src="https://github.com/user-attachments/assets/92266114-f127-4064-9579-f0a363a48499" />

*Capture 32 — Page de connexion Keycloak depuis Angular (OIDC)*

<img width="357" height="163" alt="image" src="https://github.com/user-attachments/assets/7f201aeb-e5e2-40ca-8295-02497977046c" />

*Capture 33 — Espace client : formulaire de dépôt et référence reçue*
<img width="353" height="140" alt="image" src="https://github.com/user-attachments/assets/2610f934-08a7-474e-9b8e-02d6ddebfd1b" />

*Capture 34 — Espace client : historique des demandes (source, statut, motif)*
<img width="353" height="140" alt="image" src="https://github.com/user-attachments/assets/27cf7662-7b88-4074-97b9-3bcbd1ce8c1e" />

*Capture 02 — Dépôt d'une demande (source ANGULAR) : réponse de l'API et ligne en base creditdb*

### 6.2 Événement Kafka à la création
<img width="370" height="154" alt="image" src="https://github.com/user-attachments/assets/3599ddaa-a94c-4c85-b91b-e6064023f379" />
<img width="344" height="109" alt="image" src="https://github.com/user-attachments/assets/93e69172-8c8c-4ba6-b605-56b5b9db1723" />

*Capture 03 — Événement credit.request.created dans Kafka (clé = référence, eventId unique)*

### 6.3 Décision du conseiller
<img width="361" height="337" alt="image" src="https://github.com/user-attachments/assets/66ec4d5a-c7e9-413e-a300-46428eb6973c" />
<img width="366" height="94" alt="image" src="https://github.com/user-attachments/assets/bbaed518-45e2-45ff-ab2a-14c7b51a8fb8" />



### 6.4 Notification consultable par le client
<img width="367" height="353" alt="image" src="https://github.com/user-attachments/assets/eac01173-4dcc-49cc-a9d8-4fe308860ed9" />
<img width="343" height="101" alt="image" src="https://github.com/user-attachments/assets/70140a32-78d6-4307-a448-6f950fdfe742" />



### 6.5 Idempotence : rejeu du même événement
Le consommateur est repositionné sur l'offset 0 pour relire l'événement de décision ; le client conserve **une seule** notification.

<img width="351" height="392" alt="image" src="https://github.com/user-attachments/assets/0fd5f7d5-aecd-46c2-a51b-629d3b13ef2f" />


### 6.6 Sécurité et isolation entre clients
Création d'un second client puis preuves d'isolation :

<img width="358" height="372" alt="image" src="https://github.com/user-attachments/assets/5d7e776a-eaaf-4260-a298-91e2c11d90b5" />

![Définition du mot de passe de client2.demo](docs/captures/19-keycloak-mot-de-passe-client2.png)
*Capture 19 — Définition du mot de passe de client2.demo*
<img width="360" height="203" alt="image" src="https://github.com/user-attachments/assets/39a5aa90-25ac-4906-b3c3-1c97c04cdbe8" />

<img width="362" height="263" alt="image" src="https://github.com/user-attachments/assets/33dc427a-4bb5-4fff-9b25-1cfa5e6f2172" />


Un client ne peut ni lister toutes les demandes, ni décider, ni lire la demande d'un autre :

![Un CLIENT ne peut pas lister toutes les demandes : HTTP 403](<img width="375" height="158" alt="image" src="https://github.com/user-attachments/assets/3f8ef4c2-fe63-47c9-9999-385d1efb930e" />
)
*Capture 15 — Un CLIENT ne peut pas lister toutes les demandes : HTTP 403*

![Un CLIENT ne peut pas prendre de décision : HTTP 403](docs/captures/16-securite-client-decision-403.png)
*Capture 16 — Un CLIENT ne peut pas prendre de décision : HTTP 403*
<img width="346" height="162" alt="image" src="https://github.com/user-attachments/assets/74c30fad-c383-4701-b541-cd5b5f8ec10a" />


!<img width="248" height="316" alt="image" src="https://github.com/user-attachments/assets/9f50585b-7974-4e0e-a009-5e368e3a71b9" />


---

## 7. Parcours Telegram : captures à réaliser avec le bot

Ces captures ne peuvent pas être remplacées par des images simulées : elles doivent venir d'une exécution réelle. Placez-les dans `docs/captures/` avec les noms ci-dessous, puis ajoutez les liens `![](docs/captures/NOM.png)` dans cette section.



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
