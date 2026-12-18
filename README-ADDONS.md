# E-Bank — modules complémentaires (socle initial)

Ce dossier complète le dépôt existant sans remplacer ses services actuels. Versions alignées sur le dépôt fourni : Java 21, Spring Boot 4.1.1, Spring Cloud 2025.1.3.

## Modules ajoutés

- `credit-service` : API de dépôt, consultation, décision et indicateurs. Port 8058.
- `notification-service` : consommateur Kafka des décisions et consultation des notifications. Port 8059.
- `keycloak/realm-export.json` : realm de développement, client Angular et comptes fictifs.
- `docker-compose.yml` : Kafka KRaft, deux bases PostgreSQL indépendantes et Keycloak.

## Intégration dans le dépôt

Copier les dossiers `credit-service`, `notification-service`, `keycloak` et le fichier `docker-compose.yml` à la racine de `ebank-ms-app`. Copier ou fusionner le contenu de ce README dans le README principal après validation.

Ne pas remplacer le `pom.xml` racine existant : les services actuels sont des projets Maven indépendants et le POM racine n'est pas un parent multi-module.

## Démarrage de l'infrastructure

```powershell
docker compose up -d
```

Vérifier :

```powershell
docker compose ps
```

Keycloak : http://localhost:8080 — compte admin local `admin` / `admin_dev_password`.
Realm importé : `ebank-realm`.

Comptes de démonstration :
- `client.demo` / `ClientDemo123!` — rôle CLIENT
- `advisor.demo` / `AdvisorDemo123!` — rôle CONSEILLER

Ces mots de passe sont exclusivement des valeurs de démonstration locales. Les remplacer avant toute exposition réseau.

## Compiler et lancer les services

Dans deux terminaux PowerShell distincts :

```powershell
cd credit-service
./mvnw.cmd clean package
./mvnw.cmd spring-boot:run
```

```powershell
cd notification-service
./mvnw.cmd clean package
./mvnw.cmd spring-boot:run
```

Les deux projets contiennent déjà leur Maven Wrapper (`mvnw`, `mvnw.cmd` et `.mvn/wrapper`). Au premier lancement, le wrapper télécharge la distribution Maven si elle n'est pas déjà disponible.

## API crédit (JWT requis)

- `POST /credit-requests?source=ANGULAR` — créer une demande (rôle CLIENT ou CONSEILLER).
- `GET /credit-requests/me` — demandes de l'identité authentifiée.
- `GET /credit-requests/{reference}` — détail uniquement si propriétaire.
- `GET /credit-requests` — liste conseiller.
- `GET /credit-requests/dashboard?from=2026-01-01&to=2026-12-31` — indicateurs conseiller.
- `PUT /credit-requests/{reference}/decision` — décision conseiller.

Exemple de dépôt :
```json
{"amount":120000.00,"durationMonths":48}
```
Exemple de décision :
```json
{"decision":"REJECTED","reason":"Capacité de remboursement insuffisante"}
```
Pour accepter : `{"decision":"ACCEPTED","reason":"Dossier validé"}`.

## Notifications

- Topic Kafka de décision : `credit.request.decided`.
- Endpoint : `GET /notifications/me` (JWT requis).
- Déduplication : contrainte SQL unique sur `event_id`.

Le producteur publie `credit.request.created` et `credit.request.decided`, avec `creditReference` comme clé Kafka.

## Limites à traiter dans les étapes suivantes

1. Ajouter les routes Gateway pour `credit-service` et `notification-service`.
2. Ajouter les services au démarrage global et vérifier leur enregistrement Eureka.
3. Ajouter l'authentification Angular OIDC/PKCE et l'envoi du bearer token.
4. Ajouter les rôles et tests d'autorisation. Les microservices valident actuellement le JWT Keycloak directement.
5. Ajouter l'association Telegram sécurisée et l'outil MCP `submit_credit_request` dans `ebank-bot`.
6. Pour une garantie forte de publication après commit SQL, remplacer l'envoi Kafka direct par un Transactional Outbox. Le code fourni publie après le `save` dans la méthode transactionnelle, mais n'implémente pas encore l'Outbox.
7. Ajouter des tests d'intégration Kafka, sécurité, concurrence et reprise du consommateur.

Ce socle est une première base d'intégration, pas la totalité du travail demandé par le sujet.
