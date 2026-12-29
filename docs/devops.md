# BiblioMind : guide DevOps

## Architecture
```mermaid
flowchart LR
  Dev[Développeur] -->|push| GH[GitHub]
  GH --> CI[GitHub Actions : gitleaks, tests, SonarCloud, Trivy]
  CI -->|images| REG[GHCR]
  CI -->|kubectl| K3S
  REG --> K3S
  TF[Terraform] --> VM[VM Azure]
  ANS[Ansible] --> K3S
  subgraph VM
    K3S[K3s : dev, recette, prod] --> MON[Prometheus, Grafana, Loki, Alertmanager]
  end
  MON --> SL[Slack]
```

## Choix
- K3s sur une seule VM : un Kubernetes complet, moins coûteux et plus rapide à installer qu'un cluster managé.
- Secrets Kubernetes à la place de Vault (autorisé par le cahier des charges).
- Config Server en mode `native` : la configuration est versionnée dans `k8s/base/config`.

## Limites connues
- Une seule VM : pas de haute disponibilité.
- Certificat TLS auto-signé (Traefik) : avertissement du navigateur. Le trafic interne au cluster n'est pas chiffré.
- Ports 22 et 6443 ouverts à Internet (runners GitHub à IP variable).
- Le pipeline utilise le kubeconfig administrateur : un compte RBAC limité par namespace serait préférable.
- La limitation de débit de la Gateway (Redis) est retirée : le code ne contient ni la dépendance ni le `ipKeyResolver`.

## Installation (depuis Azure Cloud Shell, mode Bash)
1. Créer la clé SSH : `ssh-keygen -t rsa -b 4096 -N "" -f ~/.ssh/id_rsa`
2. Cloner le dépôt puis `gh auth login`.
3. Créer un webhook Slack (Incoming Webhook) pour le canal `#alertes`.
4. Exporter les variables (ne jamais les commiter) :
```bash
export TFSTATE_ACCOUNT=tfbiblio12345   # nom unique, minuscules et chiffres
export DB_PASSWORD=... RABBIT_PASSWORD=... CONFIG_PASSWORD=... GRAFANA_PASSWORD=...
export SLACK_WEBHOOK=https://hooks.slack.com/services/...
```
5. `make bootstrap` (une seule fois), puis `make up`.

## GitHub (réglages uniques)
- Dépôt public, branches `main` et `develop` protégées.
- Settings > Environments : créer `dev`, `recette`, `prod` ; sur `prod`, ajouter "Required reviewers" (vous-même).
- SonarCloud : importer le dépôt, désactiver "Automatic Analysis", ajouter le secret `SONAR_TOKEN` et les variables `SONAR_ORG` et `SONAR_PROJECT`.
- Après le premier push : rendre les 8 packages GHCR publics, puis relancer les jobs échoués.

## Utilisation
| Action | Comment |
|---|---|
| Déployer en dev | push sur `develop` |
| Déployer en recette puis prod | merge sur `main`, puis approuver `prod` |
| Rollback | Actions > Rollback > choisir l'environnement |
| Tester l'API | `curl -k https://recette.<IP>.sslip.io/categories` |
| Grafana | `https://grafana.<IP>.sslip.io` (utilisateur `admin`) |
| Recréer l'environnement | `make destroy` puis `make up`, puis relancer le pipeline |

## Tester 3 alertes (en recette)
1. ServiceIndisponible : `kubectl -n bibliomind-recette scale deploy category-service --replicas=0`, attendre 3 min, remettre à 1.
2. PodRedemarre : `kubectl -n bibliomind-recette set env deploy/book-service SPRING_DATASOURCE_PASSWORD=faux`, puis `kubectl -n bibliomind-recette rollout undo deploy/book-service`.
3. TauxErreurs5xx : arrêter `postgres` (`scale --replicas=0`), appeler `/categories` en boucle, puis le redémarrer.




- Qualité du code analysée par SonarCloud.
