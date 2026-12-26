# Deployment

## Deployment components

```mermaid
flowchart LR
    Source["Git commit"] --> Jenkins["Jenkins"]
    Jenkins --> Build["Build and test"]
    Build --> Quality["SonarQube"]
    Quality --> Images["Commit-tagged Docker images"]
    Images --> Ansible["Ansible deployment"]
    Ansible --> Compose["Production Compose"]
    Compose --> Services["Application stack"]

    Release[("Release history")] -.->|Rollback| Images
```

- Jenkins builds images and runs CI stages.
- Jenkins credentials prepare `.env`, frontend certificates, and the API
  Gateway keystore.
- Docker builds application images tagged with the commit SHA.
- Ansible deploys `compose.prod.yaml`.
- Compose runs PostgreSQL, Neo4j, Eureka, application services, frontend,
  Loki, Alloy, Prometheus, and Grafana. Application containers expose
  readiness healthchecks so Compose can gate dependent services.
- The frontend Nginx proxy reads its DNS resolver from the container's
  `/etc/resolv.conf`, supporting Docker's embedded DNS and Podman's network DNS.

## Neo4j

The Recommendation service owns Neo4j and the popular-destinations endpoint.
Configure `NEO4J_PASSWORD` in the project `.env`; `NEO4J_USERNAME` defaults to
`neo4j`. Production Compose waits for Neo4j readiness before starting
Recommendation and persists its data in `neo4j_data` and logs in `neo4j_logs`.
Neo4j ports are not published to the production host. Development Compose
publishes the browser and Bolt ports on localhost (`7474` and `7687`). Travel
publishes events to Kafka and does not connect directly to Neo4j.

## Jenkins setup

Start Jenkins and SonarQube:

```sh
cd ci
docker compose up -d --build
```

Configure Jenkins:

1. Create a Multibranch or pipeline job connected to this repository.
2. Configure the `SonarQube` server under Jenkins.
3. Create the Jenkins file credentials:
   - `cert.pem`
   - `key.pem`
   - `gateway`
   - `travel-plan-env`
4. Protect `main` and restrict deployment parameters/credentials to authorized
   users.
5. Configure notification credentials for the pipeline email post-actions.

The Jenkins scripts live in `ci/jenkins/scripts/`. The Jenkinsfile delegates
build, test, image, release, and deployment shell operations to those scripts.
For host workspace mount permissions and Git's safe-directory setting, see
[Jenkins CI/CD](jenkins.md#start-jenkins-and-sonarqube).

## Jenkins stages

| Stage | Behavior |
|---|---|
| Build | Builds backend Maven packages and Angular frontend |
| Test | Runs Maven verify and frontend tests |
| SonarQube | Analyzes backend and frontend and waits for Quality Gates |
| Docker Build | Builds commit-tagged application images on `main` |
| Production Deploy | Tags images as `prod`, runs Ansible, and records the release |
| Rollback | Selects a trusted earlier release and restores its images |

Deployment only runs for `main` and `DEPLOY`; rollback only runs for `main`
and `ROLLBACK`.

## Manual production Compose deployment

```sh
cp .env.example .env
./frontend/scripts/generate-dev-cert.sh
docker compose -f compose.prod.yaml config --quiet
docker compose -f compose.prod.yaml up -d
```

Place real production TLS files in `frontend/certs/localhost.crt` and
`frontend/certs/localhost.key`. Keep private material out of Git.
Set `FRONTEND_BASE_URL` in `.env` to the public HTTPS frontend origin so PayPal
return and cancel links do not point to localhost.

## Ansible deployment

```sh
cd ci/ansible
ansible-inventory -i inventory/hosts.ini --list
ansible-playbook -i inventory/hosts.ini --syntax-check playbooks/deploy.yml
ansible-playbook -i inventory/hosts.ini playbooks/deploy.yml
```

The deploy playbook expects an active Rootless Docker environment and a valid
project `.env`.

## Release rollback

Jenkins tracks commit tags in `/var/jenkins_home/travel-plan-releases`.
Rollback requires:

- a valid 12-character commit tag
- the tag in release history
- Docker images for every deployed service
- confirmation in Jenkins

When a current release is recorded, production deployment verifies it and
automatically recovers to it if deployment fails. If no release state exists,
Jenkins permits an initial deployment, but there is no automatic recovery
target if that deployment fails. After a successful deployment, Jenkins records
the new release. If Jenkins release state was lost while production is already
running, restore it from backup or verify the deployed tag and confirm that all
six `travel-plan-*:<tag>` images are available to Jenkins' Docker engine. From
the checked-out repository inside the Jenkins container, initialize the state
with:

```sh
ci/jenkins/scripts/record-release.sh deploy \
  /var/jenkins_home/travel-plan-releases <verified-12-character-tag>
```

Do not initialize the state with the candidate build tag unless that release is
already the one deployed in production. If release state is lost, restore it
from backup or verify the deployed tag before initializing; the pipeline will
not guess a rollback target.

For application-only rollback, Jenkins retags the selected images as `prod`
and reruns the `deploy.yml` Ansible playbook. If deployment fails, Jenkins
automatically retags and redeploys the current release. Database rollback is
not performed; database restore playbooks are intentionally not included.

Never use `docker compose down -v` or prune volumes during deployment.
