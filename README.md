# BiblioMind

> Application de gestion de bibliothèque universitaire construite sur une architecture **microservices** (Spring Boot et Spring Cloud).

## 1. Description du projet

**BiblioMind** est une plateforme de gestion de bibliothèque universitaire. Elle permet de gérer les **livres**, les **catégories**, les **adhérents**, les **emprunts** et les **avis**, et intègre l'intelligence artificielle pour **recommander des livres** et **analyser automatiquement le sentiment des avis**.

Le projet est réalisé dans le cadre du module **JEE et Architecture Microservices**. Il est livré par **jalons** : à chaque fois qu'une notion est étudiée en cours, elle est appliquée au projet.

### Fonctionnalités principales

- Gestion du catalogue de livres et des catégories
- Gestion des adhérents
- Gestion des emprunts et des retours
- Avis des adhérents sur les livres
- Recommandation de livres et analyse de sentiment via un LLM
- Gestion des amendes de retard et des paiements

## 2. Diagramme de classes UML global

Le diagramme présente les classes de chaque service métier. Les interactions entre services sont représentées par des flèches de dépendance en pointillés.

![Diagramme de classes](docs/images/diag-class.png)

## 3. Architecture du système

Le schéma ci-dessous indique les applications du système avec leurs noms et leurs ports.

![Architecture du système](docs/images/architecture.png)

### Caches Caffeine et Redis

Cette illustration présente les deux mécanismes de cache du projet : **Caffeine**, cache local à
`book-service` pour limiter les appels répétés à `category-service`, et **Redis**, cache partagé
par `loan-service` et `review-service` pour leurs lectures GET. Elle montre les scénarios de
**cache hit** et **cache miss**, l'expiration des entrées Redis après cinq minutes et leur
invalidation après une écriture réussie. Les opérations d'écriture ne sont pas servies depuis le
cache ; `GET /loans/check` reste également hors cache pour préserver la validation métier.

![Caches Caffeine et Redis](docs/images/caffeine-redis.png)

Pour démarrer Redis et vérifier le cache et son invalidation, consultez le
[guide de test Redis](docs/redis-cache-test.md).

Pour tester le rate limiting et le load balancing de la Gateway, consultez le
[guide de test de la Gateway](docs/gateway-tests.md).

### Résilience avec Resilience4j

Cette illustration présente l'utilisation de Resilience4j entre les microservices, notamment le **Retry**, le **Circuit Breaker**, les états `CLOSED`, `OPEN` et `HALF_OPEN`, ainsi que la gestion des erreurs et des indisponibilités.

![Résilience avec Resilience4j](docs/images/Resilience4j.png)

### Communication asynchrone avec RabbitMQ

Cette illustration décrit la communication événementielle asynchrone entre les services, notamment le flux `loan-service` → RabbitMQ → `notification-service` et l'envoi des notifications par Mailpit.

![Communication asynchrone avec RabbitMQ](docs/images/Communication-Async.png)


### Applications et ports

Cliquez sur le nom d'une application pour accéder à sa documentation.

| Application                                       | Type | Port | Jalon   | Statut  |
|---------------------------------------------------|---|---|---------|---------|
| [`eureka-server`](/eureka-server/README.md)       | Infrastructure | 8761 | 2       | Terminé |
| [`api-gateway`](/api-gateway/README.md)           | Infrastructure | 8080 | 2       | Terminé |
| [`config-server`](/config-server/README.md)       | Infrastructure | 8888 | 3       | Terminé |
| [`book-service`](/book-service/README.md)         | Service métier | 8081 | 1       | Terminé |
| `user-service`                                    | Service métier | 8082 | Reporté | Reporté |
| [`loan-service`](/loan-service/README.md)         | Service métier | 8083 | 1       | Terminé |
| [`category-service`](/category-service/README.md) | Service métier | 8084 | 1       | Terminé |
| [`review-service`](/review-service/README.md)     | Service métier | 8085 | 1       | Terminé |
| `sentiment-service`                               | Service métier (IA) | 8086 | À venir | À venir |
| `ai-assistant-service`                            | Service métier (IA) | 8087 | À venir | À venir |
| [`notification-service`](/notification-service/README.md) | Service métier | 8088 | 5       | Terminé       |
| `stats-service`                                   | Service métier | 8089 | À venir | À venir |
| `payment-service`                                 | Service métier | 8090 | À venir | À venir |

## 4. Stack technique

| Domaine | Technologie |
|---|---|
| Langage et framework | Java et Spring Boot (versions définies dans les `pom.xml`) |
| Microservices | Spring Cloud (Eureka, Gateway, Config, OpenFeign) |
| Persistance | Spring Data JPA, PostgreSQL |
| Build | Maven |
| Tests d'API | Postman |
| Versioning | Git, Azure Repos |
| Gestion de projet | Azure Boards |

## 5. Structure du dépôt

Chaque application est un projet Maven situé directement à la racine du dépôt, avec son propre `README.md`.

```
BiblioMind/
├── README.md
├── .gitignore
├── docs/
│   └── images/
├── docker/
│   └── linux/
│   └── windows/
├── docker/
│   └── postgres/
│   └── vault/
├── eureka-server/
├── api-gateway/
├── category-service/
├── book-service/
├── loan-service/
└── review-service/
├── notification-service/
└── docker-compose.yml
```

## 6. Lancer le projet

Le guide détaillé (Docker, Vault, Config Server, variables d'environnement) se trouve dans
[docs/installation-locale.md](/docs/installation-locale.md).

### Ordre de démarrage (résumé)

1. `docker compose up -d` et déverrouillage de Vault
2. `config-server`
3. `eureka-server`
4. Les services métier
5. `api-gateway`


### Prérequis

- JDK et Maven installés
- PostgreSQL démarré, avec une base par service (`categorydb`, `bookdb`, `loandb`, `reviewdb`)


### Adresses utiles

| Élément | URL |
|---|---|
| Tableau de bord Eureka | http://localhost:8761 |
| API Gateway | http://localhost:8080 |
| Routes de la Gateway | http://localhost:8080/actuator/gateway/routes |

Le détail de chaque service (endpoints, modèle de données, base de données) se trouve dans son propre `README.md`.

## 7. Organisation Git

- `master` : branche principale, contient uniquement les versions de jalon validées.
- Une branche personnelle par membre de l'équipe : `adnane`, `abdeladim`, `ilyass`, `amine`.
- Les fusions vers `master` sont faites par le responsable du projet, une fois les changements validés.
- Chaque jalon est identifié par un **tag** posé sur `master`.

| Jalon | Contenu                                                      | Tag    | Statut  |
|-------|--------------------------------------------------------------|--------|---------|
| 0     | Conception : description, diagramme de classes, architecture | `v0.0` | Terminé |
| 1     | Microservices fonctionnels simples                           | `v1.0` | Terminé |
| 2     | Eureka Server et API Gateway                                 | `v2.0` | Terminé |
| 3     | Config Server                                                | `v3.0` | Terminé |
| 4     | Communication Synchrone via OpenFeign                        | `v4.0` | Terminé |
| 5     | Communication Asynchrone RabbitMQ                            | `v5.0` | Terminé |
| 6     | Résilience, gestion des erreurs et idempotence               | `v6.0` | À venir |

## 8. Équipe

- Adnane El kihel
- Abdeladim Sadik
- Ilyass Mahfouf
- Amine Benana