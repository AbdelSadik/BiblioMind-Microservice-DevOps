# Installation locale de BiblioMind

Ce guide permet à chaque membre de lancer l'infrastructure (PostgreSQL, Vault, RabbitMQ, Mailpit et Redis) sur sa machine. Chacun a ses propres conteneurs et ses propres données.

## 0. Cloner le dépôt de configuration (externe au projet)

Le dépôt contenant les fichiers de configuration centralisée est distinct du dépôt principal BiblioMind. Il doit être cloné dans un dossier séparé, en dehors du répertoire du projet.

Depuis le dossier parent de BiblioMind, exécutez :

```bash
git clone https://elkadn@dev.azure.com/elkadn/BibiloMind/_git/config-repo
```

Si vous souhaitez utiliser SSH et que votre clé SSH est configurée sur GitHub :

```bash
git clone git@ssh.dev.azure.com:v3/elkadn/BibiloMind/config-repo
```

Par exemple, votre organisation locale peut être la suivante :

```text
Documents/programming/projets/
├── BibiloMind/       # Projet principal : microservices et infrastructure
└── config-biblio/    # Dépôt externe : configuration centralisée
```

**Important :**
- Le dépôt `config-biblio` doit rester séparé du projet principal.
- Le Config Server récupère la configuration depuis ce dépôt Git selon l'URL définie dans sa configuration.
- Si le dépôt est privé, configurez les identifiants d'accès requis dans les variables d'environnement du Config Server.
- Le clonage local sert à consulter ou modifier la configuration ; il ne remplace pas le clonage automatique effectué par le Config Server au démarrage.



## 1. Démarrer PostgreSQL, Vault, RabbitMQ, Mailpit et Redis

```bash
cp .env.example .env        # laisser les mêmes champs, choisir un mot de passe
docker compose up -d
docker compose ps           # postgres et rabbitmq doivent être "healthy"
```

PostgreSQL est exposé sur le port **5433** de la machine. Les 5 bases (`categorydb`, `bookdb`, `loandb`, `reviewdb`, `notificationdb`) sont créées automatiquement au premier démarrage.

Redis est exposé sur le port **6379** et utilisé par `loan-service` et `review-service` pour le cache de leurs lectures GET, ainsi que par `api-gateway` pour limiter les requêtes. Le gateway doit recevoir `REDIS_PASSWORD` et, si Redis n'est pas accessible sur `localhost:6379`, `REDIS_HOST` et `REDIS_PORT`. Vérifiez l'état de Redis avec `docker compose ps redis` et `docker compose exec redis redis-cli ping` (résultat attendu : `PONG`). Les scénarios de cache et d'invalidation sont détaillés dans [redis-cache-test.md](./redis-cache-test.md).

### Vérifier RabbitMQ

RabbitMQ utilise les ports suivants :

| Port | Utilisation |
|---|---|
| 5672 | Connexion AMQP utilisée par `loan-service` et `notification-service` |
| 15672 | Interface de gestion RabbitMQ |

Après `docker compose up -d`, vérifiez le conteneur et son healthcheck :

```bash
docker compose ps rabbitmq
docker compose exec rabbitmq rabbitmq-diagnostics -q ping
```

Le résultat de la deuxième commande doit être `Ping succeeded`. L'interface de gestion est accessible à l'adresse http://localhost:15672 avec les valeurs `RABBITMQ_USER` et `RABBITMQ_PASSWORD` du fichier `.env`.

Après le démarrage de `loan-service` et `notification-service`, vérifiez dans l'onglet **Exchanges** que l'exchange configuré pour les événements d'emprunt existe, puis dans **Queues and Streams** que la file de notification et sa DLQ sont présentes. Les noms exacts sont définis dans la configuration centralisée du service.

### Vérifier Mailpit

Mailpit fournit le serveur SMTP local et son interface de consultation :

| Port | Utilisation |
|---|---|
| 1025 | Serveur SMTP utilisé par `notification-service` |
| 8025 | Interface web de consultation des e-mails |

Vérifiez que le conteneur est démarré :

```bash
docker compose ps mailpit
docker compose logs --tail=50 mailpit
```

L'interface Mailpit est accessible à l'adresse http://localhost:8025. Aucun compte n'est nécessaire en environnement local.

## 2. Initialiser Vault (sans l'interface graphique)

Ordre à respecter. Les étapes 1 et 3 se font **une seule fois**.

| Étape | Linux | Windows |
|---|---|---|
| 1. Initialiser | `./scripts/linux/vault-init.sh` | `powershell -ExecutionPolicy Bypass -File scripts\windows\vault-init.ps1` |
| 2. Déverrouiller | `./scripts/linux/vault-unseal.sh` | `powershell -ExecutionPolicy Bypass -File scripts\windows\vault-unseal.ps1` |
| 3. Créer les secrets | `./scripts/linux/vault-setup.sh` | `powershell -ExecutionPolicy Bypass -File scripts\windows\vault-setup.ps1` |

- Après l'étape 1, le dossier `.vault/` apparaît et contient `init.json` (clé de déverrouillage et `root_token`). **Ne jamais le commiter ni le supprimer** : sans ce fichier, les données de Vault sont perdues.
- Après l'étape 3, ouvrez http://localhost:8200 (connexion avec le `root_token`) et vérifiez que les secrets de chaque microservice existent.
- Après **chaque redémarrage** de la machine ou du conteneur Vault, relancez uniquement l'étape 2 (le déverrouillage).

## 3. Variables d'environnement dans IntelliJ

Pour chaque application : **Run > Edit Configurations**, sélectionnez l'application, puis le champ **Environment variables** (s'il n'est pas visible : **Modify options > Environment variables**).

### config-server

```
CONFIG_GIT_USERNAME=adnaneelkihel63;CONFIG_GIT_TOKEN=52wDgtqU0cQOC4Yp7gZjLZSGtoIpsQHfsp2vr0y8Wadl1ECjnP5qJQQJ99CKACAAAAAAAAAAAAASAZDOGJ4B;CONFIG_SERVER_USER=bibliomind;CONFIG_SERVER_PASSWORD=bibliomind;VAULT_TOKEN=<VOTRE_ROOT_TOKEN_VAULT>
```

| Variable | Valeur |
|---|---|
| `CONFIG_GIT_USERNAME` | Votre nom (toute valeur non vide) |
| `CONFIG_GIT_TOKEN` | Votre token personnel, **lecture seule** |
| `CONFIG_SERVER_USER` | Utilisateur du Config Server, identique pour toute l'équipe |
| `CONFIG_SERVER_PASSWORD` | Mot de passe du Config Server, identique pour toute l'équipe |
| `VAULT_TOKEN` | Token Vault de votre machine, issu de `.vault/` (jamais le même pour deux personnes) |

### Chaque autre application (eureka-server, api-gateway, category-service, book-service, loan-service, review-service, notification-service)

```
CONFIG_SERVER_USER=bibliomind;CONFIG_SERVER_PASSWORD=bibliomind
```

## 4. Ordre de démarrage

1. `docker compose up -d`, puis déverrouillage de Vault
2. `config-server`
3. `eureka-server`
4. `category-service`, `book-service`, `loan-service`, `review-service`, `notification-service`
5. `api-gateway`

## 5. Vérifications

| Vérification | Résultat attendu |
|---|---|
| Journaux du `config-server` | Le dépôt de configuration est cloné sans erreur |
| `GET http://localhost:8888/book-service/default` avec Basic Auth | 200, avec les propriétés du dépôt et les secrets issus de Vault |
| Même requête sans authentification | 401 |
| Journaux d'un microservice | La configuration est récupérée depuis `http://localhost:8888` |
| `docker compose exec rabbitmq rabbitmq-diagnostics -q ping` | `Ping succeeded` |
| http://localhost:15672 | Interface RabbitMQ accessible |
| Onglet **Queues and Streams** de RabbitMQ | File de notification et DLQ créées après le démarrage du service |
| http://localhost:8025 | Interface Mailpit accessible |
| Envoi d'un e-mail de test | Le message apparaît dans Mailpit |
| `GET http://localhost:8080/books` (via la Gateway) | 200 |
| http://localhost:8761 | Les applications sont en UP |

## 6. Commandes utiles

| Commande | Effet |
|---|---|
| `docker compose stop` | Arrête les conteneurs, données conservées |
| `docker compose down` | Supprime les conteneurs, volumes conservés |
| `docker compose down -v` | Supprime aussi les données (PostgreSQL et Vault) : il faut ensuite refaire l'étape 2 |

## 7. Problèmes fréquents

| Symptôme | Cause probable |
|---|---|
| Les bases n'existent pas | Le volume existait déjà : `docker compose down -v` puis relancer |
| Le Config Server ne clone pas le dépôt | Token expiré, mauvaise permission ou mauvaise URL |
| 401 au démarrage d'un microservice | `CONFIG_SERVER_USER` ou `CONFIG_SERVER_PASSWORD` absent ou différent |
| Erreur Vault « sealed » | Relancer le déverrouillage (étape 2) |
| Un service ne se connecte pas à PostgreSQL | Vérifier le port **5433** dans la configuration du service |
| RabbitMQ n'est pas `healthy` | Vérifier `docker compose logs rabbitmq` et les variables `RABBITMQ_USER` / `RABBITMQ_PASSWORD` |
| L'e-mail n'apparaît pas dans Mailpit | Vérifier que Mailpit écoute sur le port **1025** et que `spring.mail.host` / `spring.mail.port` sont configurés dans le Config Server |
| La file de notification n'existe pas | Vérifier que RabbitMQ est démarré avant `notification-service` et consulter ses journaux |

[Retour au README principal](/README.md)