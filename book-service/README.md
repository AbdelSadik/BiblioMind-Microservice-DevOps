# book-service

Gestion du catalogue de livres et de leur stock.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8081 |
| Nom d'application | `book-service` |
| Base de données | PostgreSQL, base `bookdb` |
| Jalon | 1 |
| Statut | Terminé |
| Responsable | À compléter |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/books` | Lister les livres | 200 |
| GET | `/books/{id}` | Consulter un livre | 200, 404 |
| POST | `/books` | Ajouter un livre | 201, 400, 409 |
| PUT | `/books/{id}` | Modifier un livre | 200, 400, 404, 409 |
| DELETE | `/books/{id}` | Supprimer un livre | 204, 404 |
| GET | `/books/search?title=&author=` | Rechercher par titre ou auteur | 200, 400 |
| PUT | `/books/{id}/stock?delta=` | Mettre à jour le stock | 200, 404, 409 |

## Modèle de données : Book

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| title | String | Obligatoire, 200 caractères maximum |
| author | String | Obligatoire, 150 caractères maximum |
| isbn | String | Obligatoire, unique, 10 ou 13 caractères |
| description | String | Facultatif, 1000 caractères maximum |
| publicationYear | Integer | Obligatoire, entre 1450 et 2100 |
| totalCopies | Integer | Obligatoire, au minimum 1 |
| availableCopies | Integer | Calculé par le serveur, entre 0 et totalCopies |
| categoryId | Long | Obligatoire, sans vérification au jalon 1 |

## Lancer le service

1. Créer la base `bookdb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

Aucun appel vers un autre service pour l'instant.

[Retour au README principal](/README.md)