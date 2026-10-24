# category-service

Gestion des catégories de livres.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8084 |
| Nom d'application | `category-service` |
| Base de données | PostgreSQL, base `categorydb` |
| Jalon | 1 |
| Statut | Terminé |
| Responsable | À compléter |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/categories` | Lister les catégories | 200 |
| GET | `/categories/{id}` | Consulter une catégorie | 200, 404 |
| POST | `/categories` | Créer une catégorie | 201, 400, 409 |
| PUT | `/categories/{id}` | Modifier une catégorie | 200, 400, 404, 409 |
| DELETE | `/categories/{id}` | Supprimer une catégorie | 204, 404 |

## Modèle de données : Category

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| name | String | Obligatoire, unique, 2 à 100 caractères |
| description | String | Facultatif, 255 caractères maximum |

## Lancer le service

1. Créer la base `categorydb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

Aucun appel vers un autre service. Sera appelé par `book-service`.

[Retour au README principal](/README.md)