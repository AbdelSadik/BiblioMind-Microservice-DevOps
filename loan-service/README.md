# loan-service

Gestion des emprunts et des retours de livres.

## Documentation de la résilience

La gestion des indisponibilités de `book-service`, le Circuit Breaker,
les retries, le mode dégradé et les scénarios de test Postman sont documentés
dans [RESILIENCE-TEST.md](./RESILIENCE-TEST.md).

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8083 |
| Nom d'application | `loan-service` |
| Base de données | PostgreSQL, base `loandb` |
| Jalon | 1 |
| Statut | Terminé |
| Responsable | Adnane El kihel |

## Endpoints

| Méthode | URL | Description | Codes |
|---|---|---|---|
| POST | `/loans` | Enregistrer un emprunt (`Idempotency-Key` obligatoire) | 201, 400, 404, 409, 503 |
| PUT | `/loans/{id}/return` | Enregistrer un retour | 200, 404, 409, 503 |
| GET | `/loans?page=0&size=10` | Lister les emprunts paginés avec les livres | 200, 400, 404, 502, 503 |
| GET | `/loans/{id}` | Consulter un emprunt | 200, 404 |
| GET | `/loans/{id}/details` | Consulter un emprunt avec ses livres | 200, 404, 502, 503 |
| GET | `/loans/check?userId=1&bookId=7` | Vérifier si l'adhérent a déjà emprunté le livre | 200, 400 |
| GET | `/loans/book/{bookId}/count` | Compter les emprunts associés à un livre | 200 |
| GET | `/loans/user/{userId}?page=0&size=10` | Historique paginé d'un adhérent avec les livres | 200, 400, 404, 502, 503 |
| GET | `/loans/overdue?page=0&size=10` | Emprunts en retard paginés avec les livres | 200, 400, 404, 502, 503 |

## Cache Redis

Les lectures suivantes sont mises en cache dans Redis pendant 5 minutes :

- `GET /loans/{id}` et `GET /loans/{id}/details` ;
- les listes paginées `GET /loans`, `GET /loans/user/{userId}` et `GET /loans/overdue` ;
- `GET /loans/book/{bookId}/count`.

Les clés de ce service utilisent le préfixe `bibliomind:loan:`. Une création réussie
(`POST /loans`) ou un retour réussi (`PUT /loans/{id}/return`) invalide les entrées de ce cache.
`GET /loans/check` reste volontairement hors cache : review-service l'utilise pour valider la
création d'un avis et doit consulter l'état courant des emprunts.

Redis doit être démarré et son accès (hôte, port et mot de passe) configuré dans la configuration
centralisée du service. Pour les vérifications, notamment les commandes `redis-cli` authentifiées
avec `"$REDIS_PASSWORD"`, voir [le guide de test Redis](../docs/redis-cache-test.md).

### Pagination et informations du livre

La pagination s'applique aux trois routes de liste. `page` commence à 0 ; `size` vaut 10 par défaut et doit être compris entre 1 et 50. Une page négative ou une taille hors limite renvoie `400 Bad Request`.

Les listes générales et par adhérent sont triées par date d'emprunt décroissante, puis par identifiant décroissant. Les retards sont triés par date de retour attendue croissante, puis par identifiant croissant.

Un emprunt peut contenir plusieurs livres. La création attend un tableau `bookIds` :

```json
{
  "userId": 1001,
  "bookIds": [7, 8, 9]
}
```

Le même livre ne peut pas apparaître deux fois dans une demande, et un adhérent ne peut pas avoir
deux emprunts en cours pour le même livre. Le plafond `loan.max-active-per-user` compte les livres
actuellement empruntés, y compris ceux regroupés dans un même emprunt.

Chaque élément de `content` contient l'emprunt dans `loan` et les informations récupérées depuis
`book-service` dans `books` :

```json
{
	"content": [
		{
			"loan": {
				"id": 8,
				"userId": 1,
				"bookIds": [8, 9],
				"loanDate": "2026-11-02",
				"expectedReturnDate": "2026-11-16",
				"actualReturnDate": "2026-11-02",
				"status": "RETURNED"
			},
			"books": [{
				"id": 8,
				"title": "Exemple de titre",
				"author": "Exemple d'auteur",
				"isbn": "9780000000000",
				"description": null,
				"price": 19.99,
				"stock": 3,
				"available": true
			}],
			"degraded": false,
			"message": null
		}
	],
	"page": 0,
	"size": 10,
	"totalElements": 1,
	"totalPages": 1,
	"first": true,
	"last": true
}
```

Exemple : `GET http://localhost:8083/loans/user/1?page=0&size=10`. Pour consulter la page suivante,
incrémentez `page` (`page=1`). En passant par la Gateway, utilisez `http://localhost:8080/loans`.

`POST /loans` exige l'en-tête `Idempotency-Key`. Un livre archivé est systématiquement refusé par
le contrôle effectué via `book-service`; aucun stock n'est modifié dans ce cas. Le service traite
les livres séquentiellement et restitue tous les livres lors du retour.

## Modèle de données : Loan

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| userId | Long | Obligatoire, sans vérification au jalon 1 |
| items | List<LoanItem> | Au moins un livre ; chaque livre est unique dans l'emprunt |
| loanDate | LocalDate | Date du jour, fixée par le serveur |
| expectedReturnDate | LocalDate | loanDate plus 14 jours |
| actualReturnDate | LocalDate | Vide jusqu'au retour |
| status | LoanStatus | `ONGOING`, `RETURNED`, `OVERDUE` |

## Lancer le service

1. Créer la base `loandb` dans PostgreSQL.
2. Lors de la migration d'une base existante, conserver `loans.book_id` pendant la transition :
   Hibernate crée `loan_items` et les nouvelles créations renseignent `loans.book_id` avec le premier
   livre pour rester compatibles avec l'ancien schéma. Les lignes historiques doivent être copiées
   vers `loan_items` avant de rendre l'ancien champ supprimable.
3. Démarrer le service (après `eureka-server`).

## Dépendances

Le service utilise OpenFeign pour communiquer de façon synchrone avec `book-service`. Chaque emprunt présent dans une page déclenche un appel de lecture du livre ; la taille maximale de 50 limite le nombre d'appels par réponse. Un livre inexistant peut produire `404` ; une réponse invalide peut produire `502`. Une indisponibilité temporaire de `book-service` est signalée en mode dégradé pour les consultations enrichies.

Lorsque `book-service` est temporairement indisponible pendant une consultation enrichie,
la réponse reste disponible avec `degraded: true`, un tableau `books` vide et un message explicatif.
Les erreurs 4xx de `book-service` ne sont pas considérées comme des indisponibilités.
Le retry automatique n'est pas appliqué aux mises à jour de stock, car une écriture distante
pourrait avoir réussi malgré une réponse réseau perdue.

[Retour au README principal](/README.md)
