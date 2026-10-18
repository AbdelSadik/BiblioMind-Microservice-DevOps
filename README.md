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

![Diagramme de classes](/docs/images/diag-class.png)

## 3. Architecture du système

Le schéma ci-dessous indique les applications du système avec leurs noms et leurs ports.

![Architecture du système](/docs/images/architecture.png)

### Applications et ports

| Application | Type | Port | Jalon |
|---|---|---|---|
| `eureka-server` | Infrastructure | 8761 | 2 |
| `api-gateway` | Infrastructure | 8080 | 2 |
| `config-server` | Infrastructure | 8888 | À venir |
| `book-service` | Service métier | 8081 | 1 |
| `user-service` | Service métier | 8082 | 1 |
| `loan-service` | Service métier | 8083 | 1 |
| `category-service` | Service métier | 8084 | 1 |
| `review-service` | Service métier | 8085 | 1 |
| `sentiment-service` | Service métier (IA) | 8086 | À venir |
| `ai-assistant-service` | Service métier (IA) | 8087 | À venir |
| `notification-service` | Service métier | 8088 | À venir |
| `stats-service` | Service métier | 8089 | À venir |
| `payment-service` | Service métier | 8090 | À venir |

## 4. Stack technique

| Domaine | Technologie                                       |
|---|---------------------------------------------------|
| Langage | Java 25                                           |
| Framework | Spring Boot 3.x                                   |
| Microservices | Spring Cloud (Eureka, Gateway, Config, OpenFeign) |
| Persistance | Spring Data JPA, H2                               |
| Build | Maven                                             |
| Versioning | Git, Azure Repos                                  |
| Gestion de projet | Azure Boards                                      |

## 5. Structure du dépôt

Chaque application est un projet Maven situé directement à la racine du dépôt.

bibliomind/
├── README.md
├── .gitignore
├── docs/
│   └── images/
├── eureka-server/
├── api-gateway/
├── category-service/
├── user-service/
├── book-service/
├── loan-service/
└── review-service/

## 6. Organisation Git

- `master` : branche principale, contient uniquement les versions de jalon validées.
- Une branche personnelle par membre de l'équipe : `adnane`, `abdeladim`, `ilyass`, `amine`.
- Les fusions vers `master` sont faites une fois les changements sont validés.
- Chaque jalon est identifié par un **tag** : `v0.0`, `v1.0`, `v2.0`, etc.

| Jalon | Contenu | Tag |
|---|---|---|
| 0 | Conception : description, diagramme de classes, architecture | `v0.0` |
| 1 | Microservices fonctionnels simples | `v1.0` |
| 2 | Eureka Server et API Gateway | `v2.0` |

## 7. Équipe

- Adnane El kihel
- Abdeladmim Sadik
- Ilyass Mahfouf
- Amine Benana

