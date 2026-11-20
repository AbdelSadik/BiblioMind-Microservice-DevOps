# category-service

Gestion des catégories de livres.

## Fiche technique

| Élément | Valeur                        |
|---|-------------------------------|
| Port | 8084                          |
| Nom d'application | `category-service`            |
| Base de données | PostgreSQL, base `categorydb` |
| Jalon | 1                             |
| Statut | Terminé                       |
| Responsable | Amine Bennana                 |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| GET | `/categories/_lb` | Diagnostic : identifie l'instance du service (test du load balancer) | 200 |
| GET | `/categories` | Lister les catégories visibles (non archivées) | 200 |
| GET | `/categories/{id}` | Consulter une catégorie, y compris archivée | 200, 404 |
| POST | `/categories` | Créer une catégorie (header `Idempotency-Key` obligatoire) | 201, 400, 409 |
| PUT | `/categories/{id}` | Modifier une catégorie | 200, 400, 404, 409 |
| DELETE | `/categories/{id}` | Archiver une catégorie | 204, 404 |
| PUT | `/categories/{id}/restore` | Restaurer une catégorie archivée | 204, 404 |

`POST /categories` exige un en-tête `Idempotency-Key` de 255 caractères maximum. Une
réutilisation avec le même corps rejoue la création ; avec un corps différent, elle renvoie
`409 Conflict`. La suppression est logique : la ligne est conservée et `archivedAt` est renseigné.

Les catégories archivées restent accessibles par leur identifiant, mais sont exclues de la liste.

## Modèle de données : Category

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| name | String | Obligatoire, unique, 2 à 100 caractères |
| description | String | Facultatif, 255 caractères maximum |
| archived | boolean | Indique si la catégorie est archivée |
| archivedAt | LocalDateTime | Date d’archivage, nullable |

## Lancer le service

1. Créer la base `categorydb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

Aucun appel vers un autre service. Sera appelé par `book-service`.

[Retour au README principal](/README.md)