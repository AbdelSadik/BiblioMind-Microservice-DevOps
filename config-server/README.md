# config-server

Serveur de configuration centralisé de BiblioMind. Il fournit aux applications leur configuration, lue dans un dépôt Git privé, et leurs secrets, lus dans Vault.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8888 |
| Nom d'application | `config-server` |
| Base de données | Aucune |
| Enregistrement Eureka | Non (il démarre avant Eureka) |
| Jalon | 3 |
| Statut | Terminé |

## Sources de configuration

| Source | Contenu | Authentification |
|---|---|---|
| Dépôt Git privé `bibliomind-config` (branche `master`) | Configuration non secrète : ports, URL Eureka, routes de la Gateway, paramètres JPA, durée d'emprunt | Token personnel en **lecture seule** |
| Vault (moteur `secret`) | Secrets : identifiants de base de données de chaque service | Token Vault |

Les deux sources sont combinées (mode composite) : Vault est prioritaire pour les secrets. Aucun secret ne figure dans Git.

Le fichier de configuration d'une application porte exactement son `spring.application.name` (par exemple `book-service.yml`), et `application.yml` contient les valeurs communes.

## Sécurité

- Toutes les requêtes exigent une authentification **HTTP Basic**. Sans identifiants ou avec de mauvais identifiants : 401.
- Les identifiants, le token Git et le token Vault sont fournis par **variables d'environnement**, jamais écrits dans le code ou dans Git.

## Variables d'environnement

| Variable | Rôle |
|---|---|
| `CONFIG_GIT_USERNAME` | Nom d'utilisateur Git (toute valeur non vide) |
| `CONFIG_GIT_TOKEN` | Token personnel d'accès au dépôt, lecture seule |
| `CONFIG_SERVER_USER` | Utilisateur exigé des applications clientes |
| `CONFIG_SERVER_PASSWORD` | Mot de passe exigé des applications clientes |
| `VAULT_TOKEN` | Token d'accès à Vault |

Les applications clientes ont seulement besoin de `CONFIG_SERVER_USER` et `CONFIG_SERVER_PASSWORD`.

## Lancer le service

1. Démarrer PostgreSQL et Vault, puis déverrouiller Vault (voir [le guide d'installation locale](/docs/installation-locale.md)).
2. Définir les variables d'environnement ci-dessus dans la configuration de lancement.
3. Démarrer `config-server` **avant** `eureka-server` et les autres applications.

## Vérifier le fonctionnement

| Requête | Résultat attendu |
|---|---|
| `GET http://localhost:8888/book-service/default` avec Basic Auth | 200 : propriétés du dépôt et secrets issus de Vault |
| Même requête sans authentification | 401 |

Les journaux au démarrage doivent indiquer que le dépôt de configuration est cloné sans erreur.

## Dépendances

Appelle : le dépôt Git privé et Vault. Appelé par : eureka-server, api-gateway, category-service, book-service, loan-service et review-service.

[Retour au README principal](/README.md)