# Notification Service

Le `notification-service` reçoit les événements d'emprunt publiés par `loan-service` via RabbitMQ et envoie des e-mails aux adhérents. En environnement local, les e-mails sont envoyés vers Mailpit afin de pouvoir les consulter sans utiliser un vrai serveur SMTP.

## Responsabilités

- écouter les événements `loan.created` et `loan.returned` ;
- construire un e-mail à partir des informations de l'emprunt et des livres ;
- envoyer l'e-mail via SMTP ;
- enregistrer chaque notification dans `notificationdb` ;
- éviter le traitement deux fois d'un même événement grâce à `eventId` ;
- conserver l'état `PENDING`, `SENT` ou `FAILED`.

Les détails de l'installation de RabbitMQ et Mailpit sont disponibles dans [`docs/installation-locale.md`](../docs/installation-locale.md).

## Configuration

Le service récupère sa configuration depuis le Config Server :

```yaml
spring:
  application:
    name: notification-service
  config:
    import: "configserver:http://localhost:8888"
```

Les variables suivantes doivent être présentes au lancement :

```text
CONFIG_SERVER_USER=bibliomind
CONFIG_SERVER_PASSWORD=bibliomind
```

La configuration centralisée doit fournir au minimum :

- la connexion PostgreSQL vers `notificationdb` ;
- la connexion RabbitMQ (`spring.rabbitmq.*`) ;
- les propriétés de l'exchange, de la file, de la clé de binding et de la DLQ (`app.messaging.*`) ;
- `spring.mail.host` et `spring.mail.port` ;
- `app.mail.from` ;
- le port HTTP du service, normalement `8088`.

Pour l'environnement local, Mailpit doit être configuré avec :

```yaml
spring:
  mail:
    host: localhost
    port: 1025
```

## Démarrage

Depuis la racine du dépôt :

```bash
docker compose up -d
./scripts/linux/vault-unseal.sh
./scripts/linux/vault-setup.sh
```

Après le démarrage du Config Server et d'Eureka, lancer le service avec les variables `CONFIG_SERVER_USER` et `CONFIG_SERVER_PASSWORD` :

```bash
cd notification-service
./mvnw spring-boot:run
```

Vérifications utiles :

```bash
docker compose ps rabbitmq mailpit
docker compose exec rabbitmq rabbitmq-diagnostics -q ping
curl -i http://localhost:8025
curl -i http://localhost:8088/actuator/health
```

L'interface RabbitMQ est disponible sur http://localhost:15672 et l'interface Mailpit sur http://localhost:8025.

## API HTTP

### Envoyer un e-mail de test

```bash
curl -X POST http://localhost:8088/notifications/test \
  -H 'Content-Type: application/json' \
  -d '{
    "to": "test@example.com",
    "subject": "Test BiblioMind",
    "message": "Ceci est un e-mail de test."
  }'
```

Le message doit apparaître dans Mailpit à l'adresse http://localhost:8025.

### Lister les notifications

```bash
curl -i http://localhost:8088/notifications
curl -i 'http://localhost:8088/notifications?status=SENT'
curl -i 'http://localhost:8088/notifications?recipient=test@example.com'
```

### Consulter une notification

```bash
curl -i http://localhost:8088/notifications/{id}
```

## Tests fonctionnels

### 1. Tester l'envoi SMTP avec Mailpit

1. Démarrer Mailpit avec `docker compose up -d mailpit`.
2. Appeler `POST /notifications/test`.
3. Vérifier la réception dans http://localhost:8025.
4. Vérifier que `GET /notifications?status=SENT` contient la notification.

### 2. Tester la création d'un emprunt

1. Vérifier que RabbitMQ, `loan-service` et `notification-service` sont démarrés.
2. Créer un emprunt depuis l'API Gateway ou directement depuis `loan-service`.
3. Vérifier dans RabbitMQ que le message est consommé.
4. Vérifier dans Mailpit l'e-mail de confirmation.
5. Vérifier que le message contient le titre, l'auteur, l'ISBN, la description et le prix de chaque livre.

### 3. Tester le retour d'un emprunt

1. Retourner un emprunt existant avec l'endpoint de `loan-service`.
2. Vérifier l'e-mail « retour enregistré » dans Mailpit.
3. Vérifier que la date de retour et les informations détaillées des livres sont présentes.

### 4. Tester l'idempotence

Un même événement RabbitMQ possède un `eventId`. Lorsqu'il est reçu une seconde fois après un envoi réussi, il ne doit pas créer une nouvelle notification ni envoyer un second e-mail.

### 5. Tester les erreurs

- envoyer une requête de test sans `to`, `subject` ou `message` : la validation doit échouer ;
- utiliser un e-mail invalide : la validation doit échouer ;
- arrêter Mailpit puis envoyer un e-mail : la notification doit passer à `FAILED` et l'erreur doit être visible dans `GET /notifications` ;
- consulter un identifiant inexistant : l'API doit répondre `404`.

## Événements RabbitMQ pris en charge

Le service traite les types suivants :

- `loan.created` : confirmation de création de l'emprunt ;
- `loan.returned` : confirmation du retour de l'emprunt.

Chaque message contient notamment `eventId`, `eventType`, l'utilisateur, les dates de l'emprunt et une liste de livres enrichie avec :

- identifiant ;
- titre ;
- auteur ;
- ISBN ;
- description ;
- prix.

Les événements inconnus ou invalides sont rejetés et ne doivent pas être considérés comme traités.

## Tests Maven

```bash
cd notification-service
./mvnw test
```

Le test de contexte nécessite que la configuration importée par le Config Server soit disponible. Pour un test isolé, fournir un profil de test avec une configuration locale de la base, de RabbitMQ et de Mailpit.
