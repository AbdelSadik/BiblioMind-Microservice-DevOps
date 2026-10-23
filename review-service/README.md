# review-service

Gestion des avis des adhérents sur les livres.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8085 |
| Nom d'application | `review-service` |
| Base de données | PostgreSQL, base `reviewdb` |
| Jalon | 1 |
| Statut | Terminé |
| Responsable | À compléter |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/reviews` | Ajouter un avis | 201, 400, 409 |
| GET | `/reviews/{id}` | Consulter un avis | 200, 404 |
| GET | `/reviews/book/{bookId}` | Avis d'un livre | 200 |
| GET | `/reviews/book/{bookId}/average` | Note moyenne d'un livre | 200 |

## Modèle de données : Review

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| userId | Long | Obligatoire, sans vérification au jalon 1 |
| bookId | Long | Obligatoire, sans vérification au jalon 1 |
| rating | Integer | Obligatoire, entre 1 et 5 |
| comment | String | Obligatoire, 1000 caractères maximum |
| date | LocalDateTime | Fixée par le serveur |
| sentiment | Sentiment | `NOT_ANALYZED` par défaut |

Un adhérent ne peut laisser qu'un seul avis par livre.

## Lancer le service

1. Créer la base `reviewdb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

Aucun appel vers un autre service pour l'instant.

[Retour au README principal](/README.md)