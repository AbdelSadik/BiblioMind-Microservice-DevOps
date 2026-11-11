# Cache Redis de loan-service et review-service

`loan-service` et `review-service` mettent en cache les réponses GET dans Redis pendant 5 minutes.
Les clés des deux services ont des préfixes distincts (`bibliomind:loan:` et
`bibliomind:review:`). Les POST/PUT/DELETE ne sont jamais mis en cache et une écriture réussie
invalide le cache du service concerné.

`GET /loans/check` reste volontairement hors cache : `review-service` l'utilise pour vérifier
qu'un adhérent peut créer un avis. Une valeur périmée ne doit pas autoriser/refuser cette écriture.

## Démarrage

Depuis la racine de BiblioMind :

```bash
docker compose up -d redis
docker compose ps redis
source .env
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" ping
```

Le résultat de `redis-cli ping` doit être `PONG`. Les deux fichiers centralisés
`loan-service.yml` et `review-service.yml` doivent contenir les paramètres Redis. Si le
Config Server lit le dépôt Git distant, poussez les modifications de configuration dans ce dépôt.
Redémarrez ensuite `config-server`, puis `loan-service` et `review-service` pour qu'ils récupèrent
la nouvelle configuration.

## Vérifier un cache hit

Choisissez une lecture qui renvoie `200`. Exemple avec une page d'emprunts en retard :

```bash
source .env
curl -i "http://localhost:8083/loans/overdue?page=0&size=10"
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" --scan --pattern 'bibliomind:loan:*'
curl -i "http://localhost:8083/loans/overdue?page=0&size=10"
```

La première lecture crée une clé Redis ; la seconde doit réutiliser cette entrée. Pour les avis,
essayez par exemple :

```bash
source .env
curl -i "http://localhost:8085/reviews/book/1/average"
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" --scan --pattern 'bibliomind:review:*'
curl -i "http://localhost:8085/reviews/book/1/average"
```

Pour voir précisément les commandes Redis, lancez dans un terminal :

```bash
source .env
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" monitor
```

Puis envoyez deux fois la même requête GET dans un autre terminal. Vous verrez un `GET` suivi
d'un `SET` lors du remplissage, puis un `GET` sans nouveau `SET` lors du cache hit. `MONITOR`
est un outil de diagnostic local : quittez-le avec `Ctrl+C` après le test.

## Vérifier l'invalidation

Après avoir rempli le cache d'un service, effectuez une écriture réussie avec une requête existante
de votre collection Postman :

- `POST /loans` ou `PUT /loans/{id}/return` invalide les entrées `bibliomind:loan:*`.
- `POST /reviews`, `DELETE /reviews/{id}` ou `PUT /reviews/{id}/restore` invalide les entrées
  `bibliomind:review:*`.

Dans un terminal ouvert à la racine du projet, chargez le mot de passe puis relancez le scan :

```bash
source .env
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" --scan --pattern 'bibliomind:loan:*'
docker compose exec redis redis-cli -a "$REDIS_PASSWORD" --scan --pattern 'bibliomind:review:*'
```

Les clés correspondantes doivent avoir été supprimées. La prochaine lecture doit interroger à
nouveau la base et recréer son entrée.

Une requête qui échoue ne doit pas remplir de cache ni invalider les données existantes. Pour
`GET /loans/check`, aucun accès cache n'est attendu, même lors d'appels répétés.

## Configuration et TTL

La durée de vie est de 5 minutes ; les entrées expirent donc même en l'absence d'une écriture.
Les paramètres sont centralisés dans `loan-service.yml` et `review-service.yml` du dépôt
`config-biblio`. Les valeurs par défaut de connexion sont `localhost:6379` ; elles peuvent être
remplacées par `REDIS_HOST` et `REDIS_PORT`.
