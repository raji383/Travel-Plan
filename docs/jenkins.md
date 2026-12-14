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
cd ci/jenkins
docker compose --env-file ../../.env up -d --build
```

Jenkins is published on `127.0.0.1:8080`; SonarQube is published on
`127.0.0.1:9000`.

The Compose configuration uses the host Docker socket configured by
`DOCKER_SOCKET` and host workspace directory configured by
`JENKINS_WORKSPACE_DIR` in the repository-root `.env` file. Set
`JENKINS_WORKSPACE_DIR` to a directory under your host user's home; for
example, `/home/ranniz/jenkins-workspaces`. Pass `--env-file ../.env` when
running Compose from `ci` so it loads these paths.
The Jenkins container receives supplemental groups `0` and `55297`; `55297`
must match the host group that can write to the workspace mount. If the host
uses a different group ID, update `group_add` in `ci/compose.yaml` accordingly.
Existing workspace files must also be group-writable by that group. Use your
configured host path in commands like:

```sh
chmod -R g+rwX /home/your-user/jenkins-workspaces/job-workspace
```

Git also needs to trust the mounted workspace because host and container user
IDs may differ. This rule is stored in Jenkins's persistent
`/var/jenkins_home/.gitconfig` and trusts only repositories below the workspace
directory:

```sh
docker exec --user jenkins jenkins \
  git config --global --add safe.directory \
  '/home/azraji/jenkins-workspaces/*'
```

Verify the Docker socket path and host workspace group before starting Jenkins
on a different machine.

## Jenkins credentials

Create Jenkins file credentials with these IDs:

| Credential ID | Purpose |
|---|---|
| `cert.pem` | Frontend/public TLS certificate |
| `key.pem` | Frontend TLS private key |
| `gateway` | API Gateway PKCS12 keystore |
| `travel-plan-env` | Complete production `.env` file |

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