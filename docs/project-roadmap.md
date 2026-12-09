# Travel-Plan — Project Evaluation & Implementation Checklist

> **Repository reviewed:** `raji383/Travel-Plan`, branch `CI/CD`  
> **Review basis:** source code and configuration currently committed to this branch.  
> **Important:** `[x]` means implementation/configuration is present in the repository; it does **not** mean I executed and verified it at runtime. `[~]` means partially implemented. `[ ]` means not found or still required.

## 1. Architecture and environment

- [x] Spring Boot microservice projects exist for Users, Travel, and Payment.
- [x] Eureka service registry exists.
- [x] Spring Cloud API Gateway exists.
- [x] Gateway routes are configured for auth/users, travels, and payments.
- [x] Docker Compose defines the application stack.
- [x] A shared Docker bridge network is defined for application containers.
- [x] PostgreSQL runs in a container.
- [x] PostgreSQL initialization script creates separate databases/users for Users, Travel, and Payment.
- [x] Neo4j runs in a container with persistent data volume.
- [x] PostgreSQL and Neo4j data volumes are configured.
- [x] `.env.example` documents the required local environment variables.
- [x] Travel service owns Neo4j's `Travel` and `City` nodes and `VISITS` relationships; PostgreSQL remains the source of truth.
- [x] Travel service synchronizes graph data on travel/destination changes, deletes graph data with deleted travels, and exposes the five most-visited cities.
- [ ] Document service boundaries, database ownership, API contracts, and request flow.
- [ ] Add architecture and deployment diagrams.
- [ ] Configure multiple replicas for stateless services and verify load balancing.
- [ ] Define failover/recovery behavior for services and databases; replicas alone do not provide database high availability.
- [ ] Add service health checks and readiness checks to Compose.
- [ ] Add resource limits and suitable restart policies for application services.
- [ ] Validate the complete stack from a clean environment.

## 2. Backend — authentication and Users administration

- [x] Users service has a PostgreSQL datasource configuration.
- [x] User entity/repository/service/controller layers exist.
- [x] Registration and login endpoints exist.
- [x] Password hashing uses BCrypt.
- [x] JWT generation/validation code exists.
- [x] Admin account seeding from environment variables exists.
- [x] Admin user endpoints provide list, detail, create, update, and delete operations.
- [x] User DTO validation and centralized exception handling exist.
- [x] Gateway removes incoming identity headers before adding identity claims from the validated JWT.
- [x] Gateway performs role/privilege checks for the Users administration routes.
- [x] Unit tests exist for Users services, controllers, validation, security, and gateway authorization.
- [x] Admin user CRUD is connected to the Angular UI; verify every workflow and error state against the running stack.
- [x] Verify that an unauthenticated request cannot access protected APIs.
- [x] Verify that a normal USER cannot access admin APIs.
- [x] Verify that an ADMIN can perform all intended admin operations.
- [x] Verify that admin role assignment cannot be abused to create privilege escalation.
- [ ] Review the trust boundary: downstream services must not be directly reachable by untrusted clients or blindly trust caller-supplied identity headers.
- [ ] Add/verify account lifecycle behavior (disable/reactivate) if required by the final evaluation.

## 3. Backend — Travel administration

- [ ] Define the Travel domain model and API contract.
- [ ] Implement Travel entity/entities and relationships.
- [ ] Implement repositories and service layer.
- [ ] Implement admin-only list/detail/create/update/delete endpoints.
- [ ] Include destination(s), dates, duration, activities, accommodation, and transportation details.
- [ ] Add validation and consistent API error responses.
- [ ] Define deletion and relationship/cascade behavior.
- [ ] Add database migration/schema management.
- [ ] Add unit and integration tests for Travel CRUD, validation, authorization, and persistence.
- [ ] Connect the Angular Travels page to the real API.
- [ ] Implement create/edit/detail/delete UI, confirmation dialogs, loading, empty, and error states.
- [ ] Verify the complete Travel CRUD flow through the dashboard.

> Current repository evidence: the Travel Spring Boot project and datasource configuration exist, but the committed service currently has only its application entry point and basic tests; no Travel domain API/model was found. The Angular Travels component is a placeholder.

## 4. Backend — Payment administration and provider integration

- [ ] Define the Payment Method domain model and API contract.
- [ ] Implement payment entities, repositories, and service layer.
- [ ] Implement admin-only list/detail/create/update/delete endpoints.
- [ ] Decide which provider(s) to integrate (e.g. Stripe and/or PayPal).
- [ ] Implement provider integration server-side.
- [ ] Store provider identifiers/tokens only where appropriate; never store raw card data.
- [ ] Externalize provider credentials and prevent secrets/sensitive payment data from entering logs.
- [ ] Define deletion and related-entity behavior.
- [ ] Add database migration/schema management.
- [ ] Add unit and integration tests for Payment CRUD, validation, authorization, provider errors, and persistence.
- [ ] Connect the Angular Payments page to the real API.
- [ ] Implement create/edit/detail/delete UI and loading, empty, confirmation, and error states.
- [ ] Verify the complete Payment CRUD flow through the dashboard.

> Current repository evidence: the Payment Spring Boot project and PostgreSQL datasource configuration exist, but the committed service currently has only its application entry point and basic tests; no Payment domain API/model was found. The Angular Payment component is a placeholder.

## 5. Frontend — Admin Dashboard

- [x] Angular application exists.
- [x] Login page and authentication service exist.
- [x] Authentication interceptor exists.
- [x] Auth, guest, and role guards exist.
- [x] Protected dashboard routes exist for Users, Travels, and Payment.
- [x] Dashboard/layout/navigation components exist.
- [x] Users administration page is connected to AdminService.
- [x] User create/edit form includes client-side validation.
- [x] Component/service/guard tests exist.
- [x] An end-to-end authentication test file exists.
- [ ] Complete Travels administration UI after implementing its API.
- [ ] Complete Payment administration UI after implementing its API.
- [ ] Improve destructive-action confirmation and visible delete errors in Users UI.
- [ ] Ensure consistent loading, empty, validation, and server-error states across all pages.
- [ ] Verify responsive layout on desktop, tablet, and mobile.
- [ ] Test the UI in both Mozilla Firefox and Google Chrome.
- [ ] Add end-to-end tests for Admin user, travel, and payment CRUD workflows.
- [ ] Verify keyboard accessibility and form feedback.

## 6. Docker and application packaging

- [x] Development-oriented Compose stack exists.
- [x] PostgreSQL initialization script is mounted into the PostgreSQL container.
- [x] Persistent volumes are configured for database data.
- [x] CI tools have a separate Compose configuration.
- [ ] Implement Dockerfiles for API Gateway, Eureka, Users, Travel, Payment, and Frontend.
- [ ] Use multi-stage builds and production runtime images.
- [ ] Run application containers as non-root users where possible.
- [ ] Pin and regularly update base image versions.
- [ ] Add `.dockerignore` entries (the root `.dockerignore` is currently empty).
- [ ] Replace source-mounted Maven development containers with built application images for production.
- [ ] Implement separate development and production Compose files (`compose.dev.yaml` and `compose.prod.yaml` are currently empty).
- [ ] Ensure only the public entry point is exposed in production; keep databases, Eureka, and internal services private.
- [ ] Add container health checks, restart behavior, resource limits, and deployment configuration.
- [ ] Test image build, startup, shutdown, persistence, and recovery.

## 7. Jenkins, CI/CD, and SonarQube

- [x] Jenkins Compose service exists.
- [x] Custom Jenkins Dockerfile exists and adds Node/npm to the Jenkins image.
- [x] SonarQube Compose service exists with persistent volumes.
- [x] Jenkinsfile exists.
- [x] Jenkinsfile includes a credentials-based environment-file preparation stage.
- [x] Jenkinsfile defines backend build stages.
- [x] Jenkinsfile defines backend and frontend test stages.
- [x] JaCoCo report generation is configured for backend services.
- [x] SonarQube analysis is configured for backend services.
- [x] SonarQube analysis is configured for the frontend.
- [x] Quality Gate checks are configured to abort the pipeline on failure.
- [x] Jenkins pipeline includes build retention, timeout, timestamps, workspace cleanup, and success/failure email notifications.
- [~] Pipeline stages are conditional on `main` or pull requests targeting `main`; verify the multibranch/PR trigger configuration in Jenkins.
- [ ] Run the complete pipeline successfully and fix any build/test/report-path issues.
- [ ] Confirm Jenkins can reach SonarQube and that the configured Jenkins SonarQube server name matches the global configuration.
- [ ] Confirm Jenkins credentials exist (`travel-plan-env` and the SonarQube token/configuration).
- [ ] Ensure PR builds receive the correct secrets safely; avoid exposing deployment secrets to untrusted fork PRs.
- [ ] Configure GitHub branch protection: required PR review, required Jenkins checks, and no direct push to the protected branch.
- [ ] Add container image build/tag/publish stages.
- [ ] Add dependency, container vulnerability, and secret scanning.
- [ ] Add deployment stage for approved releases.
- [ ] Add release approval, health verification, and rollback behavior.
- [ ] Ensure the deployed artifact is traceable to a commit and immutable image tag.

> Current repository evidence: Jenkins and SonarQube configuration plus build/test/analysis pipeline are present. No deployment stage or Ansible invocation was found in the Jenkinsfile.

## 8. Ansible automation

- [ ] Add an Ansible project structure (for example `ansible/inventory`, `ansible/group_vars`, `ansible/roles`, and `ansible/playbooks`).
- [ ] Create inventory and environment-specific variables.
- [ ] Automate host prerequisites and Docker installation/configuration.
- [ ] Automate deployment/configuration of application services.
- [ ] Load secrets from a secure source rather than committing them to playbooks or inventories.
- [ ] Add health checks and deployment verification tasks.
- [ ] Make playbooks idempotent.
- [ ] Add rollback/recovery tasks or documented procedures.
- [ ] Run `ansible-playbook --syntax-check`.
- [ ] Run playbooks twice and verify the second run makes no unintended changes.
- [ ] Document and demonstrate at least one playbook during evaluation.
- [ ] Integrate Ansible deployment into the Jenkins release pipeline.

## 9. Security

- [x] Local secrets are documented as environment variables in `.env.example`.
- [x] `.env` is intended to remain local and is ignored by Git.
- [x] JWT-based authentication is implemented.
- [x] Gateway strips incoming identity headers and derives them from validated JWT claims.
- [x] Passwords are hashed with BCrypt.
- [x] Admin role checks exist for Users administration.
- [~] Database ports are bound to localhost in the current Compose configuration; verify the production network exposure separately.
- [ ] Enable HTTPS/TLS at the public entry point.
- [ ] Configure certificate provisioning and renewal (e.g. Let's Encrypt).
- [ ] Redirect HTTP to HTTPS in production.
- [ ] Keep PostgreSQL, Neo4j, Eureka, and internal services on private networks.
- [ ] Use HashiCorp Vault or an equivalent production secret manager.
- [ ] Store Jenkins credentials securely and restrict credential scope.
- [ ] Use least-privilege database users and permissions.
- [ ] Review JWT expiration, signing-key rotation, password policy, CORS, and error leakage.
- [ ] Add security tests for unauthenticated, USER, and ADMIN access.
- [ ] Scan dependencies and container images for known vulnerabilities.
- [ ] Verify secrets are absent from Git history, image layers, logs, and build artifacts.

## 10. Logging, monitoring, and resilience

- [ ] Add structured application logs.
- [ ] Propagate a correlation/request ID from the gateway through downstream services.
- [ ] Redact passwords, JWTs, provider secrets, and sensitive payment data from logs.
- [ ] Deploy centralized logging (e.g. Loki + Grafana or ELK).
- [ ] Add service health and availability dashboards.
- [ ] Add metrics for request count, latency, error rate, and resource usage.
- [ ] Add distributed tracing if feasible.
- [ ] Configure useful operational alerts.
- [ ] Test service restart and dependency outage scenarios.
- [ ] Test database backup and restore.
- [ ] Run load tests and record latency/error-rate results.
- [ ] Demonstrate load balancing and recovery from a service failure.

## 11. Documentation, collaboration, and review

- [x] Project roadmap document exists.
- [x] Evaluation checklist document exists.
- [x] User service documentation exists.
- [ ] Write a complete root README with prerequisites, environment setup, startup, shutdown, test, and troubleshooting commands.
- [ ] Document PostgreSQL schemas, Neo4j graph model, and migrations.
- [ ] Document API endpoints and example requests/responses.
- [ ] Document Docker, Jenkins, SonarQube, and Ansible setup.
- [ ] Document deployment, backup/restore, and rollback procedures.
- [ ] Use Pull Requests for all changes.
- [ ] Require at least one review before merging.
- [ ] Record review feedback and how it was addressed.
- [ ] Ensure required CI checks pass before merging.
- [ ] Keep branches focused and use clear commit/PR descriptions.

## 12. Recommended implementation order

1. [ ] Finish Travel and Payment backend models, APIs, persistence, validation, and tests.
2. [ ] Connect the Travels and Payments dashboard components to those APIs.
3. [ ] Verify complete admin CRUD and role-based access for all three domains.
4. [ ] Decide Neo4j's concrete purpose and integrate it, or document its intended role clearly.
5. [ ] Finish Dockerfiles and separate development/production deployment configuration.
6. [ ] Implement Ansible roles/playbooks and verify idempotency.
7. [ ] Extend Jenkins from CI (build/test/quality) to controlled CD (image publish/deploy/rollback).
8. [ ] Harden TLS, network isolation, secret management, and least privilege.
9. [ ] Add centralized logging/monitoring and demonstrate resilience/load behavior.
10. [ ] Complete documentation, PR review evidence, and final evaluation rehearsal.

## Notes for the evaluation

- Do not claim that a feature is complete merely because its folder, component, container, or configuration file exists.
- Demonstrate each important feature live: login as Admin, login as normal User, denied access, and successful CRUD.
- Show Jenkins build/test/SonarQube results from an actual run, not only the Jenkinsfile.
- Show Ansible execution and a second idempotent run.
- Explain that database cascading should generally stay within a service-owned database. Cross-service deletion should use an explicit workflow/compensating action rather than relying on cross-database cascade behavior.
- Kubernetes is optional in the subject. Prioritize a working, secure Docker + Ansible deployment before adding Kubernetes.