# Collection de tests Postman — Jalon 06

Ce dossier contient la collection de tests fonctionnels et de résilience du
jalon 6 :

- [Tests Postman (Jalon 06).postman_collection.json](./Tests%20Postman%20%28Jalon%2006%29.postman_collection.json)

La collection est au format **Postman Collection v2.1**. Elle teste les routes
fonctionnelles via l'API Gateway et utilise les URLs directes des services pour
les endpoints Actuator et certains scénarios de résilience.

## Importer la collection

1. Ouvrir **Postman**.
2. Cliquer sur **Import**.
3. Choisir **File**.
4. Sélectionner le fichier `docs/postman/Tests Postman (Jalon 06).postman_collection.json`.
5. Cliquer sur **Import**.
6. La collection **Tests Postman (Jalon 06)** apparaît dans l'onglet
   **Collections**.

Ne pas modifier le fichier JSON avec un éditeur qui pourrait le sauvegarder dans
un format enrichi : Postman doit importer le fichier original.

## Variables à configurer

La collection utilise les variables suivantes :

| Variable | Valeur par défaut | Utilisation |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | API Gateway et routes métier |
| `bookServiceUrl` | `http://localhost:8081` | Actuator et scénarios directs de `book-service` |
| `loanSerivceUrl` | `http://localhost:8083` | Actuator et tests directs de `loan-service` |
| `reviewServiceUrl` | `http://localhost:8085` | Actuator et tests directs de `review-service` |

Créer un environnement Postman ou définir ces variables au niveau de la
collection. Le nom `loanSerivceUrl` est conservé tel qu'il apparaît dans
l'export JSON.

## Préparer l'environnement

Avant d'exécuter la collection :

1. Démarrer PostgreSQL, RabbitMQ, Vault et Mailpit.
2. Démarrer Config Server et Eureka.
3. Démarrer les services métier et l'API Gateway.
4. Vérifier la Gateway avec `GET {{baseUrl}}/actuator/gateway/routes`.
5. Vérifier que les services utilisés par les scénarios de résilience sont
   enregistrés dans Eureka.

Les ports principaux sont :

| Composant | Port |
|---|---:|
| API Gateway | 8080 |
| book-service | 8081 |
| loan-service | 8083 |
| category-service | 8084 |
| review-service | 8085 |
| notification-service | 8088 |

## Organisation de la collection

Les dossiers sont organisés comme suit :

1. **00 - Gateway** : vérification des routes de la Gateway.
2. **01 - Categories** : création, consultation, modification, archivage et
   restauration d'une catégorie.
3. **02 - Books** : création, consultation, recherche, pagination, stock,
   archivage et restauration d'un livre.
4. **03 - Loans** : consultation, création, retour, détails, retards et
   compteurs d'emprunts.
5. **04 - Reviews** : création, consultation, résumé, moyenne et masquage
   logique d'un avis.
6. **05 - Notifications** : envoi d'un e-mail de test et consultation des
   notifications.
7. **06 - Test Résilience** : tests Caffeine, Retry, Circuit Breaker,
   idempotence et reprise des services.

Pour exécuter une seule requête, ouvrir le dossier concerné puis cliquer sur
**Send**. Pour exécuter un dossier ou toute la collection, utiliser
**Run collection** en conservant l'ordre des dossiers.

## Règles générales des tests

- Utiliser `Idempotency-Key` pour les créations de catégories, livres, emprunts
  et avis.
- Utiliser une nouvelle clé pour une nouvelle opération.
- Pour tester l'idempotence, réutiliser la même clé avec le même corps, puis
  avec un corps différent.
- Adapter les identifiants (`categoryId`, `bookId`, `loanId` et `reviewId`) aux
  données présentes dans la base.
- Les catégories et les livres archivés ne figurent plus dans les listes, mais
  restent consultables par identifiant.
- `DELETE /reviews/{id}` rend l'avis invisible sans supprimer sa ligne en base.
- Les listes, moyennes et compteurs d'avis ignorent les avis invisibles.
- Un emprunt multi-livres utilise par exemple :

```json
{
  "userId": 1001,
  "bookIds": [1, 2, 3]
}
```

## Tests de résilience

Le dossier **06 - Test Résilience** contient les sous-dossiers
`book-service`, `loan-service` et `review-service`.

### book-service vers category-service

Les scénarios sont exécutés avec `POST http://localhost:8081/books` :

1. **Normal** : `category-service` est actif ; la création retourne `201`.
2. **Retry** : arrêter `category-service`, puis envoyer la requête ; les
   tentatives sont visibles dans `GET {{bookServiceUrl}}/actuator/retryevents`.
3. **Circuit ouvert** : répéter les échecs jusqu'à l'ouverture du circuit ;
   vérifier `GET {{bookServiceUrl}}/actuator/circuitbreakers`.
4. **Reprise** : redémarrer `category-service`, attendre la transition
   `HALF_OPEN`, puis vérifier le retour à `CLOSED`.
5. **Catégorie inexistante** : utiliser une catégorie comme `999` ; la réponse
   doit être `404` sans retry.
6. **Idempotence** : exécuter les scénarios 6a, 6b et 6c avec la même clé
   `resilience-test-006`.

Les endpoints de supervision disponibles dans la collection sont :

- `GET {{bookServiceUrl}}/actuator/health`
- `GET {{bookServiceUrl}}/actuator/circuitbreakers`
- `GET {{bookServiceUrl}}/actuator/retries`
- `GET {{bookServiceUrl}}/actuator/retryevents`
- `GET {{bookServiceUrl}}/actuator/circuitbreakerevents`
- `GET {{bookServiceUrl}}/actuator/caches`

### Cache Caffeine

`book-service` utilise le cache local `categories` uniquement pour les lectures
qui enrichissent les réponses (`GET /books/{id}` et
`GET /books/{id}/details`). Les opérations `POST /books` et `PUT /books/{id}`
valident toujours la catégorie par un appel direct à `category-service`, sans
utiliser Caffeine.

1. Envoyer `GET {{baseUrl}}/books/{bookId}` avec une catégorie valide : c'est un
   **cache miss** et `category-service` est appelé.
2. Envoyer à nouveau le même GET : c'est un **cache hit**.
3. Vérifier `GET {{bookServiceUrl}}/actuator/caches`.
4. Arrêter `category-service`, puis réutiliser la catégorie déjà chargée avec un
   GET : la valeur doit encore être servie par le cache.
5. Arrêter `category-service`, puis envoyer un `POST /books` avec une catégorie
   déjà chargée : la création doit échouer, car l'écriture ne lit pas le cache.
6. Utiliser une catégorie non chargée avec un GET : la requête doit échouer si
   le service distant est arrêté.

La configuration normale est `maximumSize=1000` et `expireAfterWrite=10m`.
Les catégories inexistantes et les erreurs ne sont pas mises en cache.

### loan-service vers book-service

1. Vérifier l'état initial avec :
   `GET {{loanSerivceUrl}}/actuator/health`.
2. Arrêter `book-service`.
3. Exécuter **LoanService - Tester un GET (down BOOK-SERVICE)**.
4. Vérifier les tentatives avec :
   `GET {{loanSerivceUrl}}/actuator/retryevents`.
5. Vérifier l'état du circuit avec :
   `GET {{loanSerivceUrl}}/actuator/circuitbreakers`.
6. Vérifier les compteurs Retry avec :
   `GET {{loanSerivceUrl}}/actuator/retries`.
7. Redémarrer `book-service` et vérifier la reprise.

### review-service vers book-service et loan-service

Les circuits `bookService` et `loanService` sont indépendants.

1. Vérifier l'état initial avec les endpoints `health` et `circuitbreakers`.
2. Tester **Créer un avis valide** lorsque les deux services distants sont
   disponibles.
3. Tester **Tester le résumé normal**.
4. Arrêter `book-service` ou `loan-service` selon le circuit à tester.
5. Répéter l'appel, puis consulter :
   - `GET {{reviewServiceUrl}}/actuator/retryevents`
   - `GET {{reviewServiceUrl}}/actuator/circuitbreakerevents`
   - `GET {{reviewServiceUrl}}/actuator/circuitbreakers`
6. Redémarrer le service arrêté et vérifier la reprise après la période
   d'attente du circuit.

Les erreurs fonctionnelles (`404`, erreurs métier et requêtes invalides) ne
doivent pas être traitées comme des indisponibilités ni déclencher un retry.

## Notifications asynchrones

Le dossier **05 - Notifications** permet de tester :

- `POST {{baseUrl}}/notifications/test`
- `GET {{baseUrl}}/notifications`
- `GET {{baseUrl}}/notifications/1`

Le flux attendu est :

`loan-service` → RabbitMQ → `notification-service` → Mailpit.

Les e-mails peuvent être consultés dans l'interface Mailpit :
`http://localhost:8025`.
