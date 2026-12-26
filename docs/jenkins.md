# Jenkins CI/CD

## Components

- `ci/compose.yaml` runs Jenkins and SonarQube.
- `ci/jenkins/Dockerfile` builds a Jenkins image containing Node.js, npm,
  Docker CLI/Compose, Python, and Ansible.
- `ci/jenkins/Jenkinsfile` defines Build, Test, SonarQube, Docker Build,
  deployment, and rollback stages.
- `ci/jenkins/scripts/` contains shell scripts called by the Jenkinsfile.

## Start Jenkins and SonarQube

```sh
cd ci
sudo docker compose --env-file ../.env up -d --build
```

Jenkins is published on `127.0.0.1:8080`; SonarQube is published on
`127.0.0.1:9000`.

The Compose configuration mounts the standard rootful Docker socket at
`/var/run/docker.sock`. Set `DOCKER_GID` in the repository `.env` to the GID
of the host's `docker` group so the Jenkins process can access that socket.
Find it with:

```sh
getent group docker
```

For example, if the output is `docker:x:999:...`, set `DOCKER_GID=999`.

Rebuild the Jenkins image after changing `ci/jenkins/Dockerfile` or CI
dependencies. `deploy-ansible.sh` also checks the standard Ansible locations
(`/opt/ansible/bin` and `${HOME}/.local/bin`) and bootstraps Ansible with
`scripts/install-ansible.sh` if it is unavailable in an existing container.
When `ensurepip` is missing from the host Python, the installer creates the
virtual environment without pip and bootstraps pip with `get-pip.py`.

Jenkins workspaces use a Docker-managed volume, so no host workspace path or
manual workspace chmod is needed. Git trusts repositories under the workspace
directory through Jenkins's persistent `/var/jenkins_home/.gitconfig`:

```sh
docker exec --user jenkins jenkins \
  git config --global --add safe.directory \
  '/home/jenkins/workspaces/*'
```

On the VM, use `sudo docker ...` for Docker commands unless your account has
been deliberately added to the host `docker` group.

## Jenkins credentials

Create Jenkins file credentials with these IDs:

| Credential ID | Purpose |
|---|---|
| `cert.pem` | Frontend/public TLS certificate |
| `key.pem` | Frontend TLS private key |
| `gateway` | API Gateway PKCS12 keystore |
| `travel-plan-env` | Complete production `.env` file |

If the production credential predates newer Compose requirements,
`prepare-production-env.sh` supplies stable fallback values for
`KAFKA_SASL_USERNAME`, `KAFKA_SASL_PASSWORD`, and `INTERNAL_GATEWAY_SECRET`.
The password and gateway secret are derived with domain-separated HMAC-SHA256
from the credential's `JWT_SECRET`; add explicit values to `travel-plan-env`
when independent rotation is required.

Restrict these credentials to the authorized deployment job and protected
branches. Do not make them available to untrusted fork pull requests.

## SonarQube

The Jenkins pipeline uses the Jenkins server name `SonarQube`. Configure a
SonarQube server connection with the matching name and create credentials or
authentication as required by your Jenkins security model.

Backend projects use Maven JaCoCo coverage data. Frontend coverage uses
`coverage/frontend/lcov.info`.

## Pipeline behavior

```mermaid
flowchart LR
    Build["Build"] --> Test["Test"]
    Test --> Sonar["SonarQube"]
    Sonar --> Docker["Docker Build"]
    Docker --> Deploy["Ansible Deploy"]

    Docker -.->|Main + ROLLBACK| Rollback["Interactive rollback"]
```

| Stage | Branch/action |
|---|---|
| Build | `main`, `Ansible`, or change request with `DEPLOY` |
| Test | `main`, `Ansible`, or change request with `DEPLOY` |
| SonarQube | `main`, `Ansible`, or change request with `DEPLOY` |
| Docker Build | `main` with `DEPLOY` |
| Production Deploy | `main` with `DEPLOY` |
| Rollback | `main` with `ROLLBACK` |

The pipeline disables concurrent builds, has a 60-minute timeout, retains 20
builds, timestamps output, cleans its workspace, and sends success/failure
email notifications.

## Script directory

The script directory separates reusable shell operations from Jenkins
orchestration:

- backend and frontend build/test scripts
- backend and frontend SonarQube scripts
- Docker secret preparation and image validation
- Docker image inspection/tagging
- production environment preparation
- Ansible deployment
- release history and rollback scripts

Run a script by itself only when the required environment variables and
credentials are already available.

## Release and rollback

Docker images are tagged with a 12-character commit SHA. Jenkins stores the
current and historical release tags in:

```text
/var/jenkins_home/travel-plan-releases
```

The production deploy stage verifies new images, deploys with Ansible, and
records the successful release. When a current release is recorded, it also
verifies that release and uses it for recovery if deployment fails. An initial
deployment with no recorded release is allowed, but a failure has no automatic
recovery target and requires manual production recovery.

Rollback is interactive. Jenkins reads trusted release history, asks for a
release tag, confirms the action, verifies both the selected and current
images, and runs `rollback-production.sh`.

The rollback script retags the selected images as `prod`, redeploys them
through the remaining `deploy.yml` Ansible playbook, and automatically retags
and redeploys the current release if the rollback deployment fails. If both
attempts fail, the pipeline reports a critical manual-intervention condition.
Rollback is application-only: database content and schema are not restored
because no database restore or rollback playbooks are part of this project.

## Validation

Validate Jenkins pipeline syntax using Jenkins Declarative Pipeline Linter.
For shell scripts:

```sh
bash -n ci/jenkins/scripts/*.sh
```

For Compose:

```sh
docker compose -f ci/compose.yaml config
docker compose -f compose.prod.yaml config --quiet
```
