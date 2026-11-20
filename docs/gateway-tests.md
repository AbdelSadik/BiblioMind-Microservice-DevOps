# Tester le rate limiting et le load balancing de la Gateway

Ce guide vérifie les deux fonctions en passant par `api-gateway` (`http://localhost:8080`).
Le service utilisé pour tester le load balancing est `category-service`.


## Tester le rate limiting

La configuration limite chaque route à 10 requêtes par seconde par IP, avec un burst de 20. Une boucle envoie 35 requêtes rapidement à une même route :

```bash
for i in $(seq 1 35); do
  printf '%02d ' "$i"
  curl -sS -o /dev/null -w '%{http_code}\n' \
    "http://localhost:8080/categories/_lb"
done
```

Les réponses doivent inclure des `200` au début, puis des `429` lorsque le quota est épuisé. Le nombre exact peut varier légèrement selon le temps d'exécution de la boucle et le remplissage du quota. Attendre quelques secondes avant de relancer le test afin que les jetons se reconstituent.



## Vérifier la répartition via la Gateway

La route `lb://category-service` de la Gateway demande une instance à Eureka. Répéter la requête et afficher la réponse JSON :

```bash
for i in $(seq 1 15); do   echo -n "Requête $i -> ";   curl -sS http://localhost:8080/categories/_lb;   echo;   sleep 0.3; done
```


