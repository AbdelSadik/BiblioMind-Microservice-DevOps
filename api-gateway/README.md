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
| `/notifications/**` | `lb://notification-service` | `GET http://localhost:8080/notifications` |

Les routes chargées sont visibles sur http://localhost:8080/actuator/gateway/routes.

## Limitation de débit

Chaque route API a sa propre limite de **10 requêtes par seconde par adresse IP**, avec un burst maximal de **20 requêtes**. Le compteur est stocké dans Redis et partagé entre les instances du gateway. Les requêtes au-delà de la limite reçoivent une réponse `429 Too Many Requests`.

Le gateway doit pouvoir joindre Redis. Par défaut, il utilise `localhost:6379`; les variables `REDIS_HOST` et `REDIS_PORT` permettent de changer cette adresse. `REDIS_PASSWORD` doit correspondre au mot de passe configuré pour Redis. L'adresse utilisée est celle du pair réseau directement connecté au gateway ; derrière un proxy, il faudra configurer le proxy pour exposer une identité client fiable avant d'utiliser cette limite par IP.

## Lancer le service

Démarrer Redis, puis `config-server`, `eureka-server` et les services métier avant le gateway. Attendre environ 30 secondes avant de tester.

## Dépendances

Appelle : Redis, `eureka-server` et les services métier, via `lb://`.

## Tests Postman

Variable d'environnement `baseUrl` = `http://localhost:8080`.

[Retour au README principal](/README.md)