# loan-service

Gestion des emprunts et des retours de livres.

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
| POST | `/loans` | Enregistrer un emprunt | 201, 400 |
| PUT | `/loans/{id}/return` | Enregistrer un retour | 200, 404, 409 |
| GET | `/loans` | Lister les emprunts | 200 |
| GET | `/loans/{id}` | Consulter un emprunt | 200, 404 |
| GET | `/loans/user/{userId}` | Historique d'un adhérent | 200 |
| GET | `/loans/overdue` | Emprunts en retard | 200 |

## Modèle de données : Loan

| Attribut | Type | Contraintes |
|---|---|---|
| id | Long | Généré automatiquement |
| userId | Long | Obligatoire, sans vérification au jalon 1 |
| bookId | Long | Obligatoire, sans vérification au jalon 1 |
| loanDate | LocalDate | Date du jour, fixée par le serveur |
| expectedReturnDate | LocalDate | loanDate plus 14 jours |
| actualReturnDate | LocalDate | Vide jusqu'au retour |
| status | LoanStatus | `ONGOING`, `RETURNED`, `OVERDUE` |

## Lancer le service

1. Créer la base `loandb` dans PostgreSQL.
2. Démarrer le service (après `eureka-server`).

## Dépendances

Aucun appel vers un autre service pour l'instant.

[Retour au README principal](/README.md)