# Scénarios de Test de Résilience - Book Service

## J6-US11: Préparer et jouer les scénarios de démonstration de book-service

### Scénarios à tester

#### Scénario 1: Comportement normal (category-service actif)
**Objectif:** Vérifier que book-service fonctionne normalement quand category-service est disponible.

**Pré-requis:**
- Category-service démarré
- Book-service démarré
- Config Server démarré

**Requête:**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-001

{
  "title": "Test Résilience Normal",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-001",
  "description": "Livre pour test résilience - scénario normal",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 201 Created
- Livre créé avec succès
- Catégorie récupérée depuis category-service

---

#### Scénario 2: Category-service arrêté (retry mechanism)
**Objectif:** Vérifier que le retry fonctionne quand category-service est indisponible.

**Pré-requis:**
- Category-service **ARRÊTÉ**
- Book-service démarré
- Config Server démarré

**Requête:**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-002

{
  "title": "Test Résilience Retry",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-002",
  "description": "Livre pour test résilience - scénario retry",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 503 Service Unavailable
- Message: "Category service unavailable"
- Après 3 appels au total : 1 appel initial et 2 retries
- Attente entre les appels : 500 ms puis 1000 ms
- Le temps d'attente du retry est donc d'environ 1,5 seconde, auquel s'ajoute
  le temps de connexion ou de timeout Feign

**Logs à vérifier:**
- 3 appels au total vers `category-service`
- L'endpoint `retryevents` contient des événements pour `categoryService`
- Le Circuit Breaker comptabilise les échecs et peut ensuite s'ouvrir

**Vérifier les événements Retry:**
```http
GET http://localhost:8081/actuator/retryevents
```

Un événement de retry doit indiquer `retryName: "categoryService"` et
`numberOfAttempts: 2` lorsque les deux nouvelles tentatives ont été effectuées.

Si la réponse contient :

```json
{
  "type": "IGNORED_ERROR",
  "numberOfAttempts": 0
}
```

aucun retry n'a été exécuté. Vérifiez que la configuration centrale contient
`CategoryServiceUnavailableException` dans `retry-exceptions`, puis redémarrez
`book-service` pour recharger la configuration.

La configuration attendue est :

```yaml
resilience4j:
  retry:
    instances:
      categoryService:
        max-attempts: 3
        wait-duration: 500ms
        enable-exponential-backoff: true
        exponential-backoff-multiplier: 2
        retry-exceptions:
          - com.bibliomind.bookservice.exception.CategoryServiceUnavailableException
          - feign.RetryableException
          - feign.FeignException$ServiceUnavailable
        ignore-exceptions:
          - com.bibliomind.bookservice.exception.CategoryNotFoundException
          - feign.FeignException$NotFound
          - feign.FeignException$BadRequest
          - feign.FeignException$Conflict
```

---

#### Scénario 3: Circuit ouvert (Circuit Breaker)
**Objectif:** Vérifier que le circuit breaker ouvre après seuil d'échecs.

**Pré-requis:**
- Category-service **ARRÊTÉ**
- Book-service démarré
- Circuit breaker configuré (seuil: 50% sur 10 appels)

**Actions:**
1. Vérifier que le circuit est `CLOSED` avant le test
2. Exécuter plusieurs requêtes POST /books avec category-service arrêté
3. Chaque requête commence par ses retries configurés
4. Le circuit s'ouvre après au moins 5 appels comptabilisés et un taux d'échec
   supérieur ou égal à 50 % sur la fenêtre

**Requête (7ème - après ouverture):**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-003

{
  "title": "Test Circuit Ouvert",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-003",
  "description": "Livre pour test résilience - circuit ouvert",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 503 Service Unavailable
- Message: "Circuit breaker est ouvert - category service temporairement indisponible"
- Réponse **IMMÉDIATE** (pas de retry lorsque le circuit est déjà `OPEN`)
- Temps: < 1 seconde

**Vérifier Actuator:**
```http
GET http://localhost:8081/actuator/circuitbreakers
```

**Résultat attendu:**
```json
{
  "circuitBreakers": {
    "categoryService": {
      "state": "OPEN",
      "failureRate": "50%",
      "failureRateThreshold": "50%",
      "slidingWindowSize": 10
    }
  }
}
```

---

#### Scénario 4: Reprise (Circuit Recovery)
**Objectif:** Vérifier que le circuit se ferme et le service reprend normalement.

**Pré-requis:**
- Circuit en état OPEN
- Category-service **REDÉMARRÉ**
- Attendre 10 secondes (waitDurationInOpenState)

**Requête après attente:**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-004

{
  "title": "Test Reprise Service",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-004",
  "description": "Livre pour test résilience - reprise",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 201 Created
- Livre créé avec succès
- Circuit passe en HALF_OPEN puis CLOSED
- Catégorie récupérée

**Vérifier Actuator:**
```http
GET http://localhost:8081/actuator/circuitbreakers
```

**Résultat attendu:**
```json
{
  "circuitBreakers": {
    "categoryService": {
      "state": "CLOSED",
      "failureRate": "0%",
      "successfulCalls": 3
    }
  }
}
```

---

#### Scénario 5: Catégorie inexistante (404 - no retry)
**Objectif:** Vérifier qu'une catégorie inexistante retourne 404 immédiatement sans retry.

**Pré-requis:**
- Category-service démarré
- Book-service démarré

**Requête:**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-005

{
  "title": "Test Catégorie Inexistante",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-005",
  "description": "Livre pour test résilience - catégorie inexistante",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 99999
}
```

**Résultat attendu:**
- Status: 404 Not Found
- Message: "Category not found with id 99999"
- Réponse **IMMÉDIATE** (pas de retry)
- Circuit NON impacté

Le `404` est converti en `CategoryNotFoundException` par le fallback et cette
exception est explicitement ignorée par le retry. Il ne faut donc pas le
confondre avec `CategoryServiceUnavailableException`, qui est retryable.

---

#### Scénario 6: Idempotency avec rejeu
**Objectif:** Vérifier que le rejeu avec même clé renvoie la même réponse.

**Pré-requis:**
- Category-service démarré
- Book-service démarré

**Première requête:**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-006

{
  "title": "Test Idempotency",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-006",
  "description": "Livre pour test idempotency",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 201 Created
- Book ID: X (ex: 123)

**Seconde requête (même clé, même corps):**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-006

{
  "title": "Test Idempotency",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-006",
  "description": "Livre pour test idempotency",
  "price": 29.99,
  "stock": 5,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 201 Created
- Book ID: X (même ID = 123)
- Aucun nouveau livre créé

**Troisième requête (même clé, corps différent):**
```http
POST http://localhost:8081/books
Content-Type: application/json
Idempotency-Key: resilience-test-006

{
  "title": "Test Idempotency Modifié",
  "author": "Auteur Test",
  "isbn": "ISBN-RESILIENCE-006",
  "description": "Livre pour test idempotency modifié",
  "price": 39.99,
  "stock": 10,
  "available": true,
  "categoryId": 1
}
```

**Résultat attendu:**
- Status: 409 Conflict
- Message: "Cette clé d'idempotence a déjà été utilisée pour une autre demande"

---

## 5. Tests du cache Caffeine des catégories

Ces tests vérifient que `book-service` réutilise les catégories déjà chargées
depuis `category-service`.

Les identifiants de catégorie doivent être adaptés à la base utilisée.
Utilisez d'abord :

```http
GET {{baseUrl}}/categories
```

Le cache utilisé s'appelle `categories`. La configuration standard conserve
une entrée pendant 10 minutes :

```yaml
spring:
  cache:
    type: caffeine
    cache-names:
      - categories
    caffeine:
      spec: maximumSize=1000,expireAfterWrite=10m
```

Pour une démonstration rapide du scénario d'expiration, utilisez temporairement
`expireAfterWrite=30s` dans la configuration centralisée, redémarrez
`book-service`, puis restaurez la valeur de 10 minutes après le test.

### Résumé des cas

Le cache est utilisé uniquement par les lectures `GET /books/{id}` et
`GET /books/{id}/details`. Les écritures `POST /books` et `PUT /books/{id}`
valident toujours la catégorie par un appel direct à `category-service` :
elles n'utilisent pas Caffeine et n'alimentent pas le cache.

| Cas | Action | Résultat attendu |
|---|---|---|
| 1 | `GET /books/{id}` avec une catégorie existante | `200 OK`, une ligne `Cache miss` et la catégorie dans la réponse |
| 2 | Deuxième `GET /books/{id}` avec la même catégorie | `200 OK` sans nouvelle ligne `Cache miss` |
| 3 | `GET http://localhost:8081/actuator/caches` | Le cache `categories` est listé |
| 4 | Arrêter `category-service`, puis consulter un livre avec une catégorie déjà en cache | `200 OK`, sans appel distant |
| 5 | Même panne, consulter un livre avec une catégorie non encore chargée | `503 Service Unavailable` |
| 6 | Deux consultations avec une catégorie inexistante (`999`) | `404 Not Found` à chaque fois et deux `Cache miss` |
| 7 | Relancer `category-service`, attendre l'expiration, puis consulter le livre | `200 OK` et une nouvelle ligne `Cache miss` |

Les créations de livres ne servent pas à tester le cache. Elles doivent
continuer à valider la catégorie même si une ancienne valeur est déjà en cache.

### Cas 1 : premier chargement avec GET

```http
GET {{baseUrl}}/books/{bookId}
```

Utilisez un livre dont `categoryId` correspond à une catégorie existante.
Résultat attendu : `200 OK` avec l'objet `category` dans la réponse.

Dans les logs de `book-service`, une seule ligne doit apparaître :

```text
Cache miss : appel de category-service pour la catégorie 1
```

### Cas 2 : réutilisation de la valeur en cache avec GET

Envoyez une deuxième fois la même requête :

```http
GET {{baseUrl}}/books/{bookId}
```

Résultat attendu : `200 OK`.

Aucune nouvelle ligne `Cache miss` ne doit apparaître pour la catégorie `1`.
L'appel distant vers `category-service` est évité.

### Cas 3 : vérifier le cache avec Actuator

```http
GET http://localhost:8081/actuator/caches
```

Résultat attendu : le cache `categories` est listé.

### Cas 4 : catégorie déjà en cache pendant une panne

1. Exécutez les cas 1 et 2 avec `category-service` actif.
2. Arrêtez `category-service`.
3. Envoyez un nouveau `GET /books/{bookId}` avec la même catégorie.

Résultat attendu : `200 OK`. La catégorie est servie par le cache et
aucun appel distant n'est nécessaire.

### Cas 5 : catégorie non présente dans le cache pendant une panne

Avec `category-service` toujours arrêté, envoyez un `GET /books/{bookId}` avec une
autre catégorie existante qui n'a pas encore été chargée, par exemple
`categoryId: 2`.

Résultat attendu : `503 Service Unavailable`, car aucune valeur correspondante
n'est disponible dans le cache.

### Cas 6 : catégorie inexistante non mise en cache

Avec `category-service` démarré, consultez deux fois un livre dont la catégorie
est inexistante (`999`).

Résultat attendu pour chaque requête : `404 Not Found`.

Deux lignes `Cache miss` doivent apparaître pour la catégorie `999`, car les
erreurs ne sont pas mises en cache. Pour vérifier qu'une écriture ne lit pas le
cache, arrêtez `category-service` et envoyez un `POST /books` avec une
catégorie déjà chargée : la création doit échouer en `503`.

### Cas 7 : expiration de l'entrée

1. Redémarrez `category-service`.
2. Avec la configuration de démonstration `expireAfterWrite=30s`, attendez
   au moins 30 secondes.
3. Envoyez un nouveau `GET /books/{bookId}` avec la catégorie `1`.

Résultat attendu : `200 OK` et une nouvelle ligne :

```text
Cache miss : appel de category-service pour la catégorie 1
```

L'entrée précédente a expiré ; `book-service` appelle donc de nouveau
`category-service`.

---

## Actuator Endpoints pour monitoring

### Circuit Breakers
```http
GET http://localhost:8081/actuator/circuitbreakers
```

### Circuit Breaker Details
```http
GET http://localhost:8081/actuator/circuitbreakers/categoryService
```

### Retries
```http
GET http://localhost:8081/actuator/retries
```

### Retry Events
```http
GET http://localhost:8081/actuator/retryevents
```

### Caches
```http
GET http://localhost:8081/actuator/caches
```

### Health
```http
GET http://localhost:8081/actuator/health
```

---

## Order of Execution

1. **Setup**: Démarrer tous les services (PostgreSQL, Vault, Config Server, Eureka, Category, Book)
2. **Scénario 1**: Test normal (baseline)
3. **Scénario 5**: Test catégorie inexistante (404)
4. **Scénario 6**: Test idempotency
5. **Arrêter category-service** et vérifier que le circuit est `CLOSED`
7. **Scénario 2**: Test retry avec un appel unique
8. **Vérifier `/actuator/retryevents`** - 2 retries, pas `IGNORED_ERROR`
9. **Scénario 3**: Test circuit ouvert avec plusieurs requêtes
10. **Vérifier Actuator** - Circuit state: OPEN
11. **Redémarrer category-service**
12. **Attendre 10 secondes**
13. **Scénario 4**: Test reprise
14. **Vérifier Actuator** - Circuit state: CLOSED
15. **Scénarios cache Caffeine** - cas 1 à 7

---

## Captures à enregistrer

Pour chaque scénario, enregistrer:
1. Requête HTTP (headers + body)
2. Réponse HTTP (status + body)
3. Capture d'écran Actuator /actuator/circuitbreakers
4. Logs du Book Service (circuit breaker events)
