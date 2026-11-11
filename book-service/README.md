# book-service

Gestion du catalogue de livres et de leur stock.

## Documentation de la résilience

La gestion des indisponibilités de `book-service`, le Circuit Breaker,
les retries, le mode dégradé et les scénarios de test Postman sont documentés
dans [RESILIENCE-TEST.md](./RESILIENCE-TEST.md).

## Fiche technique

| Élément | Valeur                    |
|---|---------------------------|
| Port | 8081                      |
| Nom d'application | `book-service`            |
| Base de données | PostgreSQL, base `bookdb` |
| Jalon | 1                         |
| Statut | Terminé                   |
| Responsable | Ilyass Mahfouf            |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/books` | Lister les livres actifs paginés (`page`, `size`) | 200, 400 |
| GET | `/books/{id}/details` | Consulter un livre avec catégorie, avis visibles et nombre d'emprunts | 200, 404, 503 |
| GET | `/books/{id}` | Consulter un livre, y compris archivé | 200, 404 avec message |
| POST | `/books` | Ajouter un livre (header `Idempotency-Key` obligatoire) | 201, 400, 409 |
| PUT | `/books/{id}` | Modifier un livre | 200, 400, 404, 409 |
| DELETE | `/books/{id}` | Archiver un livre sans supprimer la ligne | 204, 404 |
| PUT | `/books/{id}/restore` | Restaurer un livre archivé | 200, 404 |
| GET | `/books/search/title?title=&page=&size=` | Rechercher par titre, paginé | 200, 400 |
| GET | `/books/search/author?author=&page=&size=` | Rechercher par auteur, paginé | 200, 400 |
| GET | `/books/search?title=&author=&page=&size=` | Rechercher par titre ou auteur, paginé | 200, 400 |
| PATCH | `/books/{id}/stock?quantity=` | Remplacer le stock disponible | 200, 404, 409 |

## Modèle de données : Book

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| title | String | Obligatoire, 200 caractères maximum |
| author | String | Obligatoire, 150 caractères maximum |
| isbn | String | Obligatoire, unique, 10 ou 13 caractères |
| description | String | Facultatif, 1000 caractères maximum |
| price | Double | Facultatif, strictement positif si renseigné |
| stock | Integer | Obligatoire, supérieur ou égal à 0 |
| available | Boolean | Calculé/actualisé selon le stock |
| categoryId | Long | Obligatoire, sans vérification au jalon 1 |
| archived | Boolean | `false` par défaut |
| archivedAt | LocalDateTime | Date d'archivage, nullable |

Les listes et les trois recherches (`/search/title`, `/search/author`, `/search`) excluent les
livres archivés. `page` commence à 0, `size` vaut 10 par défaut et est limité à 50. La réponse
contient `content`, `page`, `size`, `totalElements`, `totalPages`, `first` et `last`.

`GET /books/{id}` ajoute les informations de `category` en plus de `categoryId`.
`GET /books/{id}/details` ajoute également `reviews` et `loanCount`. Les avis sont récupérés
depuis `review-service` et seuls les avis visibles sont exposés.

`POST /books` exige un en-tête `Idempotency-Key` de 255 caractères maximum. Le rejeu avec le même
corps restitue la même création ; une même clé avec un corps différent renvoie `409 Conflict`.

## Lancer le service

1. Créer la base `bookdb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

| Service appelé | Endpoint | Objectif |
|---|---|---|
| `category-service` | `GET /categories/{id}` | Enrichir les détails du livre avec sa catégorie |
| `review-service` | `GET /reviews/book/{bookId}` | Ajouter les avis visibles dans les détails |
| `loan-service` | `GET /loans/book/{bookId}/count` | Ajouter le nombre d'emprunts dans les détails |

Les appels d'enrichissement de catégorie sont effectués par `GET /books/{id}` et
`GET /books/{id}/details`. Les écritures `POST /books` et `PUT /books/{id}`
valident toujours la catégorie par un appel direct, sans utiliser le cache.
Une indisponibilité d'un service distant est renvoyée comme erreur de disponibilité.

[Retour au README principal](/README.md)