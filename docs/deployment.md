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
  Loki, Alloy, Prometheus, and Grafana.

## Neo4j

The Travel service uses Neo4j for itinerary graph data and the popular
destinations endpoint. Configure `NEO4J_PASSWORD` in the project `.env`;
`NEO4J_USERNAME` defaults to `neo4j`. Production Compose waits for Neo4j to
start before starting Travel, persists its data in `neo4j_data` and logs in
`neo4j_logs`, and checks database readiness. Neo4j ports are not published to
the production host. Development Compose publishes the browser and Bolt ports
on localhost (`7474` and `7687`).

Use the [Ansible operations](ansible.md) backup and restore procedures to
protect and recover Neo4j data.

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

For application-only rollback, Jenkins retags the selected images as `prod`
and reruns Ansible. Database rollback is a separate Ansible volume restore
operation.

## Database backup

See [Ansible operations](ansible.md) for complete backup, restore, recovery,
and rollback procedures.

At a minimum:

```sh
cd ci/ansible
ansible-playbook -i inventory/hosts.ini playbooks/backup.yml
```

Never use `docker compose down -v` or prune volumes as part of backup or
rollback.
