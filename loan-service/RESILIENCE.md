# Résilience et gestion des indisponibilités

Cette documentation décrit la résilience de `loan-service` lors de ses appels
vers `book-service`.

## Architecture

Les appels passent par `BookServiceAdapter` et utilisent :

- **Circuit Breaker** Resilience4j pour arrêter temporairement les appels lorsque
  `book-service` échoue de manière répétée ;
- **Retry** Resilience4j pour retenter les lectures de livres qui échouent à
  cause d'une indisponibilité temporaire ;
- **OpenFeign** pour la communication synchrone avec `book-service`.

La configuration est centralisée dans le dépôt Git utilisé par Config Server.
`loan-service` la charge au démarrage avec :

```yaml
spring:
  config:
    import: "configserver:http://localhost:8888"
```

L'instance Resilience4j utilisée par le code s'appelle `bookService`.

## Configuration attendue

```yaml
resilience4j:
  circuitbreaker:
    instances:
      bookService:
        sliding-window-type: COUNT_BASED
        sliding-window-size: 10
        minimum-number-of-calls: 5
        failure-rate-threshold: 50
        wait-duration-in-open-state: 10s
        permitted-number-of-calls-in-half-open-state: 3
        automatic-transition-from-open-to-half-open-enabled: true
        register-health-indicator: true
        record-exceptions:
          - com.bibliomind.loan.exception.ServiceUnavailableException
        ignore-exceptions:
          - com.bibliomind.loan.exception.ResourceNotFoundException
          - com.bibliomind.loan.exception.BusinessRuleException
  retry:
    instances:
      bookService:
        max-attempts: 3
        wait-duration: 500ms
        enable-exponential-backoff: true
        exponential-backoff-multiplier: 2
        retry-exceptions:
          - com.bibliomind.loan.exception.ServiceUnavailableException
        ignore-exceptions:
          - io.github.resilience4j.circuitbreaker.CallNotPermittedException
          - com.bibliomind.loan.exception.ResourceNotFoundException
          - com.bibliomind.loan.exception.BusinessRuleException
```

## Règles de classification des erreurs

| Situation | Exception | Effet |
|---|---|---|
| Livre inexistant (`404`) | `ResourceNotFoundException` | Pas de retry, pas d'ouverture du circuit |
| Règle métier (`400` ou `409`) | `BusinessRuleException` | Pas de retry, pas d'ouverture du circuit |
| Erreur client inattendue (`4xx`) | `BadGatewayException` ou `BadRequestException` | Pas de retry |
| Erreur serveur (`5xx`) | `ServiceUnavailableException` | Retry puis comptabilisation par le circuit |
| Timeout ou erreur réseau | `ServiceUnavailableException` | Retry puis comptabilisation par le circuit |
| Circuit déjà ouvert | `CallNotPermittedException` | Appel refusé immédiatement |

Les erreurs fonctionnelles ne doivent pas ouvrir le circuit : elles indiquent
que l'appel a atteint `book-service`, mais que la demande n'est pas acceptable.

## Circuit Breaker

Le circuit possède trois états :

```text
CLOSED → OPEN → HALF_OPEN → CLOSED
```

### CLOSED

Les appels sont autorisés. Les échecs de type
`ServiceUnavailableException` sont comptabilisés.

Avec la configuration actuelle, le circuit commence son calcul après
5 appels et s'ouvre lorsque le taux d'échec atteint 50 % sur la fenêtre
de 10 appels.

### OPEN

Les appels sont refusés pendant 10 secondes. Les opérations qui nécessitent
`book-service`, comme la création ou le retour d'un emprunt, renvoient
`503 Service Unavailable`.

Les consultations enrichies peuvent rester disponibles en mode dégradé.

### HALF_OPEN

Après 10 secondes, 3 appels de test sont autorisés. Si les appels réussissent,
le circuit revient à `CLOSED`. Si les échecs persistent, il revient à `OPEN`.

## Retry

Le retry est appliqué aux lectures de livres (`getBook`), avec au maximum
3 tentatives et un délai exponentiel :

```text
500 ms → 1000 ms
```

Le retry n'est pas appliqué à `updateStock`. Cette opération modifie une donnée
distante ; la rejouer automatiquement pourrait appliquer deux fois une écriture
si la première requête a réussi mais que sa réponse a été perdue.

## Mode dégradé

Les consultations enrichies suivantes peuvent répondre en mode dégradé lorsque
`book-service` est indisponible :

- `GET /loans`
- `GET /loans/{id}/details`
- `GET /loans/user/{userId}`
- `GET /loans/overdue`

Réponse attendue :

```json
{
  "degraded": true,
  "message": "Informations des livres indisponibles : book-service ne répond pas",
  "books": []
}
```

Les opérations d'écriture ne sont pas dégradées :

- `POST /loans`
- `PUT /loans/{id}/return`

Elles renvoient `503` si le stock ne peut pas être vérifié ou modifié.

## Endpoints Actuator

Les endpoints suivants permettent d'observer le comportement :

```http
GET http://localhost:8083/actuator/health
GET http://localhost:8083/actuator/circuitbreakers
GET http://localhost:8083/actuator/circuitbreakerevents
GET http://localhost:8083/actuator/retries
GET http://localhost:8083/actuator/retryevents
```

Ils sont exposés par la configuration centralisée. En production, ils doivent
être protégés par une authentification et ne pas être rendus publiquement
accessibles.

## Scénarios de test Postman

### 1. Appel nominal

```http
GET http://localhost:8083/loans/1/details
```

Résultat attendu : `200 OK`, `degraded: false` et les informations du livre.

### 2. Livre inexistant

Créez ou consultez un emprunt qui référence un livre inexistant.

Résultat attendu : `404 Not Found`. Le circuit reste fermé.

### 3. Erreur métier

Essayez d'emprunter un livre archivé ou sans stock.

Résultat attendu : `409 Conflict`. Cette erreur ne déclenche ni retry ni
ouverture du circuit.

### 4. Indisponibilité pendant une consultation

1. Arrêtez `book-service`.
2. Appelez `GET /loans/1/details`.
3. Répétez l'appel plusieurs fois.

Résultat attendu : après les tentatives de retry, `200 OK` avec
`degraded: true`.

### 5. Ouverture du circuit

1. Laissez `book-service` arrêté.
2. Appelez plusieurs fois une opération de création :

```http
POST http://localhost:8083/loans
```

avec :

```text
Content-Type: application/json
Idempotency-Key: resilience-test-001
```

et :

```json
{
  "userId": 1001,
  "bookIds": [7],
  "userEmail": "test@example.com"
}
```

Résultat attendu : `503 Service Unavailable`, puis un événement indiquant que
le circuit est `OPEN`.

### 6. Retour à l'état normal

1. Redémarrez `book-service`.
2. Attendez au moins 10 secondes.
3. Appelez `GET /loans/1/details` jusqu'à trois fois.

Résultat attendu : passage `OPEN → HALF_OPEN → CLOSED`, puis retour de
`degraded: false`.

## Limite connue : cohérence distribuée du stock

La transaction JPA de `loan-service` ne peut pas annuler une modification déjà
effectuée dans `book-service`. Lors d'un emprunt contenant plusieurs livres,
un échec après une première mise à jour peut donc laisser un stock distant
partiellement modifié.

Une évolution dédiée est nécessaire pour traiter ce cas avec une réservation,
une compensation ou une opération idempotente côté `book-service`.
