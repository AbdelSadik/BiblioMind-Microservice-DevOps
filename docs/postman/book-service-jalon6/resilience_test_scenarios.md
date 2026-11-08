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
- Après 3 tentatives (retry configuré)
- Temps total: ~3.5 secondes (500ms → 1s → 2s avec backoff exponentiel)

**Logs à vérifier:**
- 3 tentatives de connexion à category-service
- Circuit breaker commence à s'ouvrir

---

#### Scénario 3: Circuit ouvert (Circuit Breaker)
**Objectif:** Vérifier que le circuit breaker ouvre après seuil d'échecs.

**Pré-requis:**
- Category-service **ARRÊTÉ**
- Book-service démarré
- Circuit breaker configuré (seuil: 50% sur 10 appels)

**Actions:**
1. Exécuter 6 requêtes POST /books avec category-service arrêté
2. Chaque requête échoue avec retry
3. Circuit s'ouvre après 5 échecs (50% de 10)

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
- Réponse **IMMÉDIATE** (pas de retry)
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
5. **Arrêter category-service**
6. **Scénario 2**: Test retry (3-4 requêtes)
7. **Scénario 3**: Test circuit ouvert (2-3 requêtes supplémentaires)
8. **Vérifier Actuator** - Circuit state: OPEN
9. **Redémarrer category-service**
10. **Attendre 10 secondes**
11. **Scénario 4**: Test reprise
12. **Vérifier Actuator** - Circuit state: CLOSED

---

## Captures à enregistrer

Pour chaque scénario, enregistrer:
1. Requête HTTP (headers + body)
2. Réponse HTTP (status + body)
3. Capture d'écran Actuator /actuator/circuitbreakers
4. Logs du Book Service (circuit breaker events)
