# review-service

Gestion des avis des adhérents sur les livres.

## Documentation de la résilience

Les scénarios Postman détaillés pour tester les retries, les Circuit Breakers,
le mode dégradé, la reprise et l'idempotence sont disponibles dans
[RESILIENCE-TEST.md](./RESILIENCE-TEST.md).

## Fiche technique

| Élément | Valeur                      |
|---|-----------------------------|
| Port | 8085                        |
| Nom d'application | `review-service`            |
| Base de données | PostgreSQL, base `reviewdb` |
| Jalon | 1                           |
| Statut | En cours                    |
| Responsable | Abdeladim Sadik             |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/reviews` | Ajouter un avis (en-tête `Idempotency-Key` obligatoire, livre existant et emprunt préalable requis) | 201, 400, 404, 409, 503 |
| DELETE | `/reviews/{id}` | Masquer un avis sans supprimer la ligne en base | 204, 404 |
| PUT | `/reviews/{id}/restore` | Rendre visible un avis masqué | 200, 404 |
| GET | `/reviews/{id}` | Consulter un avis visible | 200, 404 |
| GET | `/reviews/book/{bookId}` | Avis visibles d'un livre | 200 |
| GET | `/reviews/book/{bookId}/average` | Note moyenne d'un livre | 200 |
| GET | `/reviews/book/{bookId}/summary` | Résumé enrichi : livre (id, titre, auteur), note moyenne, nombre d'avis, indicateur `degraded` | 200, 404 |

## Cache Redis

Les quatre lectures GET (`GET /reviews/{id}`, `/reviews/book/{bookId}`,
`/reviews/book/{bookId}/average` et `/reviews/book/{bookId}/summary`) sont mises en cache dans
Redis pendant 5 minutes. Les clés de ce service utilisent le préfixe `bibliomind:review:`.

Une création réussie (`POST /reviews`), une suppression logique (`DELETE /reviews/{id}`) ou une
restauration (`PUT /reviews/{id}/restore`) invalide les entrées du cache afin que les prochaines
lectures reflètent les avis visibles à jour. Les opérations d'écriture ne sont jamais servies
depuis le cache.

Redis doit être démarré et son accès (hôte, port et mot de passe) configuré dans la configuration
centralisée du service. Pour les vérifications, notamment les commandes `redis-cli` authentifiées
avec `"$REDIS_PASSWORD"`, voir [le guide de test Redis](../docs/redis-cache-test.md).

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
`PUT /reviews/{id}/restore` réactive un avis masqué, renvoie l'avis rétabli et invalide le cache
Redis. Cette opération est idempotente : restaurer un avis déjà visible ne le modifie pas.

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
| Service distant injoignable, trop lent ou en erreur (après les tentatives) | 503 | Le service book-service est indisponible |
| Circuit ouvert (échec immédiat, sans appel) | 503 | Le service loan-service est indisponible (circuit ouvert) |

## Résilience (Resilience4j)

Les deux appels distants passent par des adaptateurs protégés (`BookServiceAdapter`, `LoanServiceAdapter`), composants séparés de `ReviewService`. Chaque service distant a sa propre instance, donc une panne de l'un n'affecte pas l'autre.

| Appel | Instance | Protection | Échec |
|---|---|---|---|
| Consultation d'un livre (book-service) | `bookService` | délais Feign, retry, circuit breaker | Création d'avis : 503. Résumé : réponse dégradée (`degraded: true`) |
| Vérification d'emprunt (loan-service) | `loanService` | délais Feign, retry, circuit breaker | Création d'avis : 503 |

| Paramètre | Valeur |
|---|---|
| Délais Feign | connexion 2 s, lecture 3 s |
| Retry | 3 tentatives au total, 500 ms puis 1 s |
| Circuit breaker | fenêtre de 10 appels (évaluation dès 5), seuil 50 %, 10 s ouvert, 3 appels d'essai en demi-ouvert |
| Réessayé et compté | service injoignable, délai dépassé, erreur 5xx (`ServiceUnavailableException`) |
| Ignoré (ni réessayé ni compté) | livre introuvable (404), refus métier (409), validation (400), circuit ouvert |

Le retry englobe le circuit breaker : chaque tentative est comptée. Avec 3 tentatives par requête, un circuit peut donc s'ouvrir après seulement deux requêtes en échec. Les valeurs sont dans `review-service.yml` du dépôt `config-biblio`, jamais dans le code.

- **Création d'un avis** : jamais dégradée (503, aucun avis créé). Un rejeu avec une clé déjà traitée reste possible même quand un service distant est arrêté, car la clé est lue avant tout appel distant.
- **Résumé** : si book-service est injoignable ou son circuit ouvert, `GET /reviews/book/{bookId}/summary` renvoie 200 avec `"degraded": true`, `"book": null`, la note moyenne et le nombre d'avis (base locale). Un livre introuvable reste en 404.

Exemple de réponse dégradée :

```json
{ "book": null, "averageRating": 4.0, "reviewCount": 2, "degraded": true }
```

État des circuits (directement sur review-service) :
- `GET http://localhost:8085/actuator/circuitbreakers`
- `GET http://localhost:8085/actuator/retries`
- `GET http://localhost:8085/actuator/circuitbreakerevents`

Les tentatives de chaque appel sont visibles dans les journaux (avertissements `Appel à book-service échoué…`).

## Configuration (dépôt `config-biblio`, fichier `review-service.yml`)

Contient le port, la base, les délais Feign (`connect-timeout: 2000`, `read-timeout: 3000`), les instances `bookService` et `loanService` (circuit breaker et retry) et l'exposition des endpoints Actuator (`health`, `info`, `circuitbreakers`, `circuitbreakerevents`, `retries`, `retryevents`). Aucun secret.

## Tests Postman

Collection : [docs/review-service.postman_collection.json](docs/review-service.postman_collection.json) (variables `baseUrl`, `userId`, `bookId`…, tous les appels métier passent par la Gateway ; `reviewDirectUrl` sert uniquement à lire Actuator). Le dossier « Jalon 6 - Résilience » regroupe les scénarios de panne, de reprise, de rejeu et de dégradation.

## Lancer le service

1. Démarrer Docker, le Config Server et `eureka-server`.
2. Démarrer `book-service` et `loan-service` (nécessaires pour créer un avis).
3. Démarrer `review-service`.

[Retour au README principal](/README.md)