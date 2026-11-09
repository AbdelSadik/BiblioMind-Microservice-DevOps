# Collection de tests Postman

Ce dossier contient la collection de tests :

- [Tests Postman (Jalon 04).postman_collection.json](./Tests%20Postman%20%28Jalon%2004%29.postman_collection.json)

La collection utilise exclusivement l'API Gateway avec l'URL `http://localhost:8080`.
Les requêtes ne doivent pas être envoyées directement vers les ports des microservices.


## Importer la collection dans Postman

1. Ouvrir **Postman**.
2. Cliquer sur **Import** dans la barre latérale ou en haut à gauche.
3. Choisir **File**.
4. Sélectionner le fichier :
   `docs/postman/Tests Postman (Jalon 04).postman_collection.json`.
5. Cliquer sur **Import**.
6. La collection **Tests Postman (Jalon 04)** apparaît dans l'onglet **Collections**.


Le fichier est au format **Postman Collection v2.1**. Il ne faut pas l'ouvrir dans un
éditeur puis le sauvegarder comme un fichier texte enrichi : Postman doit importer le
fichier JSON original.

## Configurer les variables

La collection utilise la variable `baseUrl`.

1. Ouvrir la collection **Tests Postman (Jalon 04)**.
2. Ouvrir l'onglet **Variables**.
3. Vérifier la variable :

| Variable | Valeur |
|---|---|
| `baseUrl` | `http://localhost:8080` |


Sélectionner cet environnement en haut à droite de Postman. Les URL de la collection
utilisent la forme `{{baseUrl}}/categories`, `{{baseUrl}}/books`, `{{baseUrl}}/loans`
et `{{baseUrl}}/reviews`.

## Exécuter les tests

Les dossiers de la collection sont organisés dans l'ordre suivant :

1. **00 - Gateway** : vérifier les routes de la Gateway ;
2. **01 - Categories** : créer, modifier, archiver et restaurer une catégorie ;
3. **02 - Books** : créer, modifier, rechercher, paginer, archiver et restaurer un livre ;
4. **03 - Loans** : créer un emprunt mono-livre ou multi-livres, consulter les détails et retourner l'emprunt ;
5. **04 - Reviews** : créer un avis, consulter les avis visibles et tester leur masquage logique.

Pour lancer toute la collection :

1. Cliquer sur les trois points `...` de **Tests Postman (Jalon 04)**.
2. Choisir **Run collection**.
3. Conserver l'ordre des dossiers.
4. Cliquer sur **Run Tests Postman (Jalon 04)**.

Pour lancer une seule requête, ouvrir le dossier concerné et cliquer sur **Send**.
Les scripts `Tests` de la collection vérifient automatiquement les statuts HTTP attendus
lorsqu'ils sont présents.

## Points importants

- Utiliser `Idempotency-Key` pour les créations de catégories, livres, emprunts et avis.
- Utiliser une nouvelle clé pour une nouvelle opération.
- Pour rejouer volontairement une requête, réutiliser la même clé avec le même corps JSON.
- Les catégories et les livres archivés ne sont plus présents dans leurs listes, mais restent
  consultables par identifiant.
- Un livre archivé ne peut pas être emprunté et ne peut pas recevoir de nouvel avis.
- `DELETE /reviews/{id}` masque l'avis (`visible=false`) sans supprimer sa ligne en base.
- Les listes d'avis, les moyennes et les compteurs ignorent les avis masqués.
- Les emprunts multi-livres utilisent un corps de la forme :

```json
{
  "userId": 1001,
  "bookIds": [1, 2, 3]
}
```

## Cache des catégories dans book-service

`book-service` utilise un cache Caffeine pour les catégories récupérées depuis
`category-service`. Les appels passent par `CategoryLookup.getCategory(categoryId)`.
Le premier appel pour un identifiant donné appelle `category-service` ; les appels
suivants réutilisent la valeur mise en cache pendant sa durée de vie.

La configuration centralisée de `book-service` définit :

```yaml
spring:
  cache:
    type: caffeine
    cache-names:
      - categories
    caffeine:
      spec: maximumSize=1000,expireAfterWrite=10m
```

### Vérification classique avec Postman

1. Démarrer `category-service` et `book-service`.
2. Appeler deux fois le même endpoint de détails :

   ```http
   GET {{baseUrl}}/books/{bookId}/details
   ```

3. Vérifier dans les logs de `book-service` que le message suivant apparaît
   uniquement lors du premier appel :

   ```text
   Cache miss : appel de category-service pour la catégorie {categoryId}
   ```

4. Arrêter `category-service`.
5. Réappeler le même endpoint avant l'expiration des 10 minutes.

La catégorie déjà chargée doit encore être servie depuis le cache. Une nouvelle
catégorie non présente en cache échouera avec `503 Service Unavailable` si
`category-service` reste indisponible.

Après 10 minutes, l'entrée expire et le prochain appel tente à nouveau de joindre
`category-service`.

