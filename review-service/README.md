# review-service

Gestion des avis des adhérents sur les livres.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8085 |
| Nom d'application | `review-service` |
| Base de données | PostgreSQL, base `reviewdb` |
| Jalon | 4 (communication inter-services) |
| Statut | En cours |
| Responsable | À compléter |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/reviews` | Ajouter un avis (en-tête `Idempotency-Key` obligatoire, livre existant et emprunt préalable requis) | 201, 400, 404, 409, 503 |
| DELETE | `/reviews/{id}` | Masquer un avis sans supprimer la ligne en base | 204, 404 |
| GET | `/reviews/{id}` | Consulter un avis visible | 200, 404 |
| GET | `/reviews/book/{bookId}` | Avis visibles d'un livre | 200 |
| GET | `/reviews/book/{bookId}/average` | Note moyenne d'un livre | 200 |
| GET | `/reviews/book/{bookId}/summary` | Résumé enrichi : livre (id, titre, auteur), note moyenne, nombre d'avis | 200, 404, 503 |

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
| visible | Boolean | `true` par défaut ; `false` après suppression logique |

Un adhérent ne peut laisser qu'un seul avis par livre.

Les avis ne sont exposés par aucun endpoint de lecture lorsqu'ils ont `visible=false`.
`DELETE /reviews/{id}` effectue une suppression logique et renvoie `204 No Content`. Il ne supprime
pas la ligne en base ; il positionne `visible=false`. Un avis invisible est traité comme inexistant
par les endpoints de lecture et n'est pas inclus dans les statistiques.
La moyenne et le nombre d'avis utilisent uniquement les avis visibles. Une nouvelle création
reste interdite pour le même couple `(userId, bookId)`, même si l'ancien avis est masqué.

## Dépendances (appels OpenFeign)

| Service appelé | Endpoint | Objectif |
|---|---|---|
| `book-service` | `GET /books/{id}` | Vérifier que le livre existe, enrichir le résumé |
| `loan-service` | `GET /loans/check?userId=X&bookId=Y` | Vérifier que l'adhérent a déjà emprunté le livre |

Les services sont appelés par leur nom Eureka (aucune adresse ni port en dur). L'existence de l'adhérent n'est pas vérifiée directement (`user-service` est reporté) : la preuve est l'existence d'un emprunt.

## Création d'un avis : ordre des contrôles

1. Doublon local `(userId, bookId)` : 409.
2. Livre existant (book-service) : 404 sinon.
3. Emprunt préalable (loan-service) : 409 sinon.
4. Enregistrement en base, uniquement si tous les contrôles ont réussi.

## Idempotence de la création d'un avis

`POST /reviews` exige l'en-tête `Idempotency-Key` (400 s'il est absent, vide ou de plus de 255 caractères).

| Situation | Résultat |
|---|---|
| Première requête avec une clé | Traitement normal (201), la clé, l'empreinte SHA-256 du corps et l'identifiant de l'avis sont enregistrés (table `idempotency_keys`, horodatée) |
| Même clé, même corps | Même réponse (201, même identifiant), aucun nouvel avis |
| Même clé, corps différent | 409 « La clé d'idempotence a déjà été utilisée pour une autre demande » |
| Requêtes simultanées avec la même clé | Un seul avis créé (unicité garantie par la base) |
| Refus (404, 409, 503) | La clé n'est pas consommée : on peut réessayer avec la même clé |

Un second avis du même adhérent pour le même livre avec une **nouvelle** clé reste refusé (409).

## Gestion des erreurs de communication

| Situation | Code | Exemple de message |
|---|---|---|
| Livre introuvable | 404 | Livre introuvable avec l'id 42 |
| Aucun emprunt préalable ou avis déjà donné | 409 | L'adhérent doit avoir emprunté ce livre pour le noter |
| Service distant injoignable, trop lent ou en erreur | 503 | Le service book-service est indisponible |

## Configuration (dépôt `config-biblio`, fichier `review-service.yml`)

```yaml
spring:
  cloud:
    openfeign:
      client:
        config:
          default:
            connect-timeout: 2000
            read-timeout: 5000
```

## Tests Postman

Collection : [docs/review-service.postman_collection.json](docs/review-service.postman_collection.json) (variables `baseUrl`, `userId`, `bookId`…, tous les appels passent par la Gateway).

## Lancer le service

1. Démarrer Docker, le Config Server et `eureka-server`.
2. Démarrer `book-service` et `loan-service` (nécessaires pour créer un avis).
3. Démarrer `review-service`.

[Retour au README principal](/README.md)