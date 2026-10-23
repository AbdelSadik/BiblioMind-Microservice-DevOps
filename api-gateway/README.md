# api-gateway

Point d'entrée unique de BiblioMind. Il route les requêtes vers les services en les résolvant via Eureka, avec répartition de charge entre les instances (`lb://`).

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8080 |
| Nom d'application | `api-gateway` |
| Base de données | Aucune |
| Jalon | 2 |
| Statut | En cours |

## Routes

Aucun nom de service n'apparaît dans les URL : le chemin suffit.

| Chemin public | Service cible | Exemple |
|---|---|---|
| `/books/**` | `lb://book-service` | `GET http://localhost:8080/books` |
| `/loans/**` | `lb://loan-service` | `GET http://localhost:8080/loans` |
| `/categories/**` | `lb://category-service` | `GET http://localhost:8080/categories` |
| `/reviews/**` | `lb://review-service` | `GET http://localhost:8080/reviews` |

Les routes chargées sont visibles sur http://localhost:8080/actuator/gateway/routes.

## Lancer le service

Démarrer en **dernier**, après `eureka-server` et les services métier. Attendre environ 30 secondes avant de tester.

## Dépendances

Appelle : `eureka-server` et les 4 services métier, via `lb://`.

## Tests Postman

Variable d'environnement `baseUrl` = `http://localhost:8080`.

[Retour au README principal](/README.md)