# Tests de résilience de `review-service`

Cette documentation décrit les tests Postman du Circuit Breaker et du Retry
entre `review-service`, `book-service` et `loan-service`.

## Préparation

Démarrer les services dans cet ordre :

1. PostgreSQL ;
2. Config Server ;
3. Eureka Server ;
4. `book-service` ;
5. `loan-service` ;
6. `review-service`.

La configuration Resilience4j est chargée depuis le dépôt Git utilisé par Config
Server, dans `review-service.yml`.

Variables Postman recommandées :

```text
baseUrl = http://localhost:8080
reviewServiceUrl = http://localhost:8085
bookId = 1
userId = 1001
```

Les appels métier passent par `baseUrl`. Les endpoints Actuator sont appelés
directement sur `reviewServiceUrl`.

## Configuration vérifiée

Chaque service distant possède une instance indépendante :

```text
bookService
loanService
```

Pour chaque instance :

```text
Fenêtre : 10 appels
Évaluation à partir de : 5 appels
Seuil d'ouverture : 50 %
Durée OPEN : 10 secondes
Appels autorisés en HALF_OPEN : 3
Tentatives totales : 3
Attente : 500 ms puis 1000 ms
```

Les erreurs suivantes sont retryables et comptées par le Circuit Breaker :

- indisponibilité réseau ;
- timeout ;
- réponse HTTP 5xx ;
- réponse HTTP 408 ou 429.

Les erreurs suivantes ne déclenchent ni Retry ni ouverture du circuit :

- requête invalide (`400`, `401`, `403`, `422`) ;
- ressource absente (`404`) ;
- règle métier (`409`) ;
- circuit déjà ouvert.

## Endpoints Actuator

```http
GET http://localhost:8085/actuator/health
GET http://localhost:8085/actuator/circuitbreakers
GET http://localhost:8085/actuator/circuitbreakerevents
GET http://localhost:8085/actuator/retries
GET http://localhost:8085/actuator/retryevents
```

Après chaque scénario de panne, consulter `retryevents` et
`circuitbreakerevents`.

## Scénario 1 — Vérifier l'état initial

```http
GET {{reviewServiceUrl}}/actuator/circuitbreakers
```

Résultat attendu :

```json
{
  "circuitBreakers": {
    "bookService": {
      "state": "CLOSED"
    },
    "loanService": {
      "state": "CLOSED"
    }
  }
}
```

Vérifier également :

```http
GET {{reviewServiceUrl}}/actuator/retries
```

Les instances `bookService` et `loanService` doivent être présentes.

## Scénario 2 — Création normale d'un avis

Précondition : l'utilisateur doit avoir emprunté le livre.

```http
POST {{baseUrl}}/reviews
```

Headers :

```text
Content-Type: application/json
Idempotency-Key: review-test-001
```

Body :

```json
{
  "userId": 1001,
  "bookId": 1,
  "rating": 5,
  "comment": "Excellent livre"
}
```

Résultat attendu : `201 Created`.

## Scénario 3 — Requête invalide sans Retry

Envoyer une note hors de l'intervalle autorisé :

```http
POST {{baseUrl}}/reviews
```

```json
{
  "userId": 1001,
  "bookId": 1,
  "rating": 8,
  "comment": "Note invalide"
}
```

Résultat attendu :

```text
400 Bad Request
```

Aucun événement Retry ne doit être ajouté et l'état des circuits ne doit pas
changer.

## Scénario 4 — Livre inexistant

```http
POST {{baseUrl}}/reviews
```

Headers :

```text
Idempotency-Key: review-not-found-001
```

Body :

```json
{
  "userId": 1001,
  "bookId": 999999,
  "rating": 5,
  "comment": "Livre inexistant"
}
```

Résultat attendu : `404 Not Found`.

Le circuit `bookService` reste `CLOSED` et aucun Retry n'est exécuté.

## Scénario 5 — Refus métier

Utiliser un livre existant mais qui n'a pas été emprunté par l'utilisateur.

```http
POST {{baseUrl}}/reviews
```

Résultat attendu : `409 Conflict`.

Cette réponse ne doit ni déclencher de Retry ni ouvrir `loanService`.

## Scénario 6 — Résumé normal

```http
GET {{baseUrl}}/reviews/book/1/summary
```

Résultat attendu :

```text
200 OK
```

avec :

```json
{
  "book": {
    "id": 1,
    "title": "Titre",
    "author": "Auteur"
  },
  "averageRating": 4.5,
  "reviewCount": 2,
  "degraded": false
}
```

## Scénario 7 — Retry de `book-service`

1. Vérifier que `bookService` est `CLOSED`.
2. Arrêter `book-service`.
3. Envoyer une seule requête :

```http
GET {{baseUrl}}/reviews/book/1/summary
```

Résultat attendu :

```text
200 OK
```

avec :

```json
{
  "book": null,
  "degraded": true
}
```

Le résumé conserve la note moyenne et le nombre d'avis locaux.

Consulter ensuite :

```http
GET {{reviewServiceUrl}}/actuator/retryevents
```

Des événements doivent apparaître pour `bookService`, correspondant à l'appel
initial puis aux retries après environ `500 ms` et `1000 ms`.

## Scénario 8 — Ouverture du circuit `bookService`

Avec `book-service` toujours arrêté, répéter le scénario 7 plusieurs fois.

Vérifier :

```http
GET {{reviewServiceUrl}}/actuator/circuitbreakers
```

Résultat attendu :

```json
{
  "bookService": {
    "state": "OPEN"
  }
}
```

Le résumé reste disponible en `200 OK` avec `"degraded": true`.
Lorsque le circuit est déjà `OPEN`, la réponse est immédiate et aucun Retry
n'est exécuté.

## Scénario 9 — Création impossible avec `book-service` indisponible

Avec `book-service` arrêté ou son circuit ouvert :

```http
POST {{baseUrl}}/reviews
```

Résultat attendu : `503 Service Unavailable`.

Aucun avis ne doit être créé.

## Scénario 10 — Retry et circuit de `loan-service`

1. Redémarrer `book-service`.
2. Vérifier que `bookService` est `CLOSED`.
3. Arrêter `loan-service`.
4. Envoyer une création d'avis valide.

Résultat attendu : `503 Service Unavailable`.

Vérifier :

```http
GET {{reviewServiceUrl}}/actuator/retryevents
GET {{reviewServiceUrl}}/actuator/circuitbreakers
```

Les événements doivent concerner `loanService`. Son circuit peut passer à
`OPEN`, tandis que `bookService` reste indépendant.

## Scénario 11 — Reprise après une panne

1. Redémarrer le service distant arrêté.
2. Attendre au moins 10 secondes.
3. Consulter :

```http
GET {{reviewServiceUrl}}/actuator/circuitbreakerevents
```

Le cycle attendu est :

```text
OPEN → HALF_OPEN → CLOSED
```

Les trois appels de test autorisés en `HALF_OPEN` doivent réussir pour confirmer
la fermeture du circuit.

## Scénario 12 — Idempotence pendant une panne

1. Créer un avis avec :

```text
Idempotency-Key: review-idempotent-001
```

2. Arrêter `book-service` et `loan-service`.
3. Renvoyer exactement la même requête avec la même clé.

Résultat attendu : `201 Created` avec le même identifiant d'avis.

La clé d'idempotence est vérifiée avant les appels distants. Aucun nouvel avis
ne doit être créé.

## Scénario 13 — Vérifier l'absence de Retry pour les erreurs fonctionnelles

Tester successivement :

- une requête invalide (`400`) ;
- un livre inexistant (`404`) ;
- un emprunt inexistant ou un refus métier (`409`).

Après chaque requête :

```http
GET {{reviewServiceUrl}}/actuator/retryevents
```

Aucun nouvel événement Retry ne doit être généré pour ces erreurs.

## Ordre conseillé

1. Scénario 1 — état initial ;
2. Scénario 2 — création normale ;
3. Scénarios 3 à 5 — erreurs fonctionnelles ;
4. Scénario 6 — résumé normal ;
5. Scénarios 7 à 9 — panne de `book-service` ;
6. Scénario 10 — panne de `loan-service` ;
7. Scénario 11 — reprise ;
8. Scénario 12 — idempotence ;
9. Scénario 13 — vérification finale des événements.

