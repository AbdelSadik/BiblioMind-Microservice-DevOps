# eureka-server

Annuaire des microservices : chaque service s'y enregistre au démarrage, et l'API Gateway l'interroge pour trouver les instances disponibles.

## Fiche technique

| Élément | Valeur |
|---|---|
| Port | 8761 |
| Nom d'application | `eureka-server` |
| Base de données | Aucune |
| Jalon | 2 |
| Statut | Terminé |

## Tableau de bord

http://localhost:8761 : liste des instances enregistrées et leur statut (UP ou DOWN).

## Configuration

- Le serveur ne s'enregistre pas lui-même et ne récupère pas de registre externe.
- L'auto-préservation est désactivée en développement uniquement.

## Lancer le service

Démarrer `eureka-server` **en premier**, avant tous les autres services.

## Dépendances

Aucune. Tous les services métier et l'API Gateway s'y enregistrent.

[Retour au README principal](/README.md)