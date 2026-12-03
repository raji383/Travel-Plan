# Travel Management Platform Roadmap

## Goal

Complete the travel-management project as a secure, testable, and deployable
microservices platform with an administrator UI, PostgreSQL and Neo4j, Jenkins,
SonarQube, Docker, and Ansible.

This roadmap is based on the repository as it currently exists. Treat the
statuses below as a source-code snapshot; validate runtime and deployment
behavior as each phase is completed.

## Current Baseline

| Area | Current state | Remaining work |
| --- | --- | --- |
| Services and gateway | Compose defines Users, Travel, Payment, Eureka, and an API Gateway. | Travel and Payment currently contain application entry points but no domain APIs. Compose runs development Maven containers with source mounts; replicas, failover, and production images are not configured. |
| User administration | User authentication and admin user CRUD endpoints exist. The dashboard has user-management UI and API integration. | Expand end-to-end coverage and verify role handling and error states in the running stack. |
| Travel and payment administration | Dashboard sections exist. | The Travel and Payment frontend components are placeholders; there are no corresponding domain APIs or data models yet. |
| Databases | Compose starts PostgreSQL with separate databases/users for the services and starts Neo4j. | Neo4j is not integrated into application code. Document ownership, schemas, migrations, backup, and restore procedures. |
| CI/CD | Jenkins and SonarQube have Compose configuration. The Jenkinsfile builds/tests services and runs SonarQube analysis for PRs targeting `main` and `main`. | There is no deployment stage or Ansible integration. Configure and verify repository branch protections outside the Jenkinsfile. |
| Automation and packaging | Compose is available for local development. | No Ansible playbooks or application Dockerfiles are present. |
| Security | JWT verification and admin checks exist; Compose injects credentials from environment variables, and `.env` is ignored by Git. | Gateway TLS is disabled, no production secrets manager is configured, and downstream services rely on the gateway trust boundary. Harden network exposure and enforce least privilege. |
| Observability | No centralized logging or distributed tracing configuration was found. | Add structured, correlated logs, tracing, dashboards, and operational alerts. |

## Roadmap

### Phase 1 — Define service boundaries and contracts

**Priority:** Foundation

- Assign ownership for Users, Travels, and Payments; document which service owns
  each record and database.
- Define API contracts for admin CRUD, validation, pagination, and error
  responses before implementing Travel and Payment.
- Decide where Neo4j provides a real application capability. Define its graph
  model and service owner; do not treat a running database container as
  application integration.
- Document cross-service relationships and deletion behavior. Use database
  foreign keys/cascades only within a service-owned database; use an explicit
  workflow or compensating action for cross-service changes.
- Draw the deployment and request-flow diagrams, including gateway, services,
  databases, CI, and observability.

**Exit criteria**

- Service ownership, API contracts, and data relationships are reviewed and
  documented.
- PostgreSQL and Neo4j each have a stated purpose and a schema plan.

### Phase 2 — Complete Travel and Payment domains

**Priority:** Core functionality

- Implement Travel and Payment entities, repositories, services, validation,
  migrations, and REST endpoints.
- Implement admin-only create, read, update, and delete operations for travel
  records and payment methods.
- Model travel destinations, dates, duration, activities, accommodation, and
  transportation according to the agreed contract.
- Integrate payment providers only through server-side APIs. Store provider
  tokens/references rather than raw card data; never log payment secrets or
  sensitive payment details.
- Add integration tests for persistence, validation, authorization, error
  handling, and related-entity deletion behavior.

**Exit criteria**

- Travel and Payment CRUD flows pass API tests against PostgreSQL.
- Provider credentials are externalized and payment-sensitive data is not
  stored or logged by the application.

### Phase 3 — Finish the Admin Dashboard

**Priority:** Core functionality

- Connect the Travels and Payments dashboard sections to their real APIs.
- Add create, edit, detail, and delete flows with confirmation for destructive
  operations.
- Add loading, empty, validation, and server-error states consistently across
  all sections.
- Verify responsive behavior in Firefox and Chrome at desktop and mobile
  viewport sizes.
- Add component and end-to-end tests for user, travel, and payment workflows.

**Exit criteria**

- An authenticated admin can complete the required CRUD workflows from the UI.
- Unauthorized users cannot access admin pages or admin APIs.
- Critical workflows pass automated browser tests.

### Phase 4 — Harden security and secrets

**Priority:** Before any shared or public deployment

- Enable HTTPS at the public entry point and provision/renew certificates
  (for example, with Let's Encrypt). Redirect HTTP to HTTPS.
- Encrypt service-to-service communication where required by the deployment
  environment; do not expose internal service or database ports publicly.
- Store production secrets in a managed secret store such as HashiCorp Vault.
  Supply Jenkins credentials through its credential store; do not copy secret
  files into workspaces or images.
- Rotate credentials, use separate least-privilege database accounts, and grant
  only the schemas/operations each service needs.
- Keep Eureka and internal service APIs on private networks. Do not rely solely
  on client-supplied identity headers; ensure downstream services are reachable
  only through trusted authenticated paths or independently validate trusted
  identity.
- Review admin role assignment, session/token expiration, password policy,
  CORS, error responses, dependency vulnerabilities, and container permissions.
- [x] Complete and validate `.env.example` for local development without
  placing real credentials in it.

**Exit criteria**

- An automated security checklist confirms HTTPS, private service/database
  access, secret injection, and least-privilege accounts.
- Secrets are absent from Git, image layers, logs, and build artifacts.
- Security tests cover unauthenticated, regular-user, and admin access.

### Phase 5 — Package and automate deployment

**Priority:** Deployment readiness

- Create production Dockerfiles for each service and the frontend. Use
  multi-stage builds, pinned base images, non-root runtime users, and minimal
  runtime layers.
- Separate development Compose configuration from production deployment
  configuration. Add health checks, resource limits, restart behavior,
  persistent storage, and private networks.
- Implement idempotent Ansible roles/playbooks for prerequisites, secret
  references, image rollout, configuration, and health verification.
- Add rollback instructions and test re-running playbooks without unintended
  changes.
- Configure multiple stateless service replicas behind the gateway/load
  balancer. Design database backup, restore, and availability separately;
  increasing application replicas alone does not provide database failover.

**Exit criteria**

- A clean environment can be provisioned and deployed using documented
  automation.
- Services become healthy after deployment, and a failed service can be
  replaced without losing persistent data.
- Ansible playbooks pass syntax checks and repeat-run/idempotency checks.

### Phase 6 — Complete CI/CD quality and release gates

**Priority:** Release readiness

- Keep Jenkins PR checks for backend/frontend builds and tests; make failures
  block merging.
- Run SonarQube analysis and fail the pipeline on a failing Quality Gate.
- Add container vulnerability scanning, dependency checks, and secret scanning.
- Build and tag immutable images once, then promote the same artifacts between
  environments.
- Add an Ansible deployment stage for approved releases, with explicit
  environment approval and rollback on failed health checks.
- Configure Git branch protection, required reviews, and required Jenkins
  checks; these controls are repository settings, not just pipeline code.

**Exit criteria**

- A PR cannot merge with failing tests or a failing quality/security gate.
- A release can be traced to a commit, test results, scan results, and deployed
  image tags.

### Phase 7 — Add centralized observability and resilience validation

**Priority:** Operational readiness

- Emit structured logs with a request/correlation ID across gateway and
  services.
- Deploy a centralized log stack (for example, Loki/Grafana or ELK) and define
  retention, access control, and sensitive-data redaction.
- Add distributed tracing and service health/latency/error dashboards.
- Alert on service health, elevated error rates, database availability, and
  resource saturation.
- Exercise service restarts, dependency outages, backups/restores, and load
  scenarios; document results and recovery procedures.

**Exit criteria**

- An operator can trace a request across services and diagnose a simulated
  service failure from centralized telemetry.
- Load and recovery tests meet documented latency and availability targets.

## Suggested Order

1. Define service/API/data contracts.
2. Implement Travel and Payment APIs and their tests.
3. Connect the dashboard and verify all CRUD workflows.
4. Harden TLS, secrets, network boundaries, and least privilege before shared
   deployment.
5. Package services and automate deployment with Docker and Ansible.
6. Gate releases through Jenkins, tests, SonarQube, and security scans.
7. Add centralized observability and validate resilience/load behavior.

Kubernetes is an optional later step. First make container images, health
checks, secrets, deployments, and rollback procedures reliable; then migrate
the deployment model if orchestration or scaling needs justify it.
