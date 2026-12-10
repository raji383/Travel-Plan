# Travel-Plan

Travel-Plan is a microservice-based travel administration system with an
Angular dashboard. It includes authentication, user administration, travel
catalog administration, and Payment Gateway configuration.

```mermaid
flowchart LR
    Browser["Browser<br/>Angular"] -->|HTTPS| Frontend["Nginx<br/>Frontend"]
    Frontend -->|/api/**| Gateway["API Gateway<br/>JWT & Routing"]
    Gateway --> Eureka["Eureka<br/>Discovery"]
    Gateway --> Users["Users"]
    Gateway --> Travel["Travel"]
    Gateway --> Payment["Payment"]
    Users --> Postgres[("PostgreSQL")]
    Travel --> Postgres
    Payment --> Postgres
    Travel --> Neo4j[("Neo4j")]:::backup
    Alloy["Grafana Alloy"] --> Loki["Loki"]
    Loki --> Grafana["Grafana"]
    Prometheus["Prometheus"] --> Grafana

    classDef backup fill:#fff3cd,stroke:#b45309,color:#1f2937
```

## Quick navigation

| | |
|---|---|
| **Architecture** | [Components and data ownership](docs/architecture.md) |
| **Development** | [Local setup and commands](docs/development.md) |
| **API** | [Routes and authentication](docs/api.md) |
| **Deployment** | [Docker, Jenkins, and Ansible](docs/deployment.md) |
| **Operations** | [Backup, monitoring, and recovery](docs/ansible.md) |

## Technology stack

| Area | Technology |
|---|---|
| Frontend | Angular 22, Vitest |
| Backend | Java 17, Spring Boot, Spring Cloud |
| Service registry | Eureka |
| API entry point | Spring Cloud Gateway |
| Databases | PostgreSQL 17, Neo4j 5 Community |
| Containers | Docker and Docker Compose |
| Deployment | Jenkins and Ansible |
| Code quality | SonarQube |
| Operations | Prometheus, Grafana, Loki, Grafana Alloy |
| Media | Cloudinary |

## Services

| Service | Default development port | Responsibility |
|---|---:|---|
| Angular frontend | 4201 via Compose, 4200 with `ng serve` | Admin dashboard |
| API Gateway | 8081 host port in development | JWT validation and request routing |
| Eureka | 8761 | Service discovery |
| Users | 8081 container port | Authentication and user administration |
| Travel | 8082 container port | Travels and related destinations, media, etc. |
| Payment | 8083 container port | Payment Gateway configuration |
| PostgreSQL | 5432 bound to localhost in development | Application data |
| Neo4j | 7474/7687 bound to localhost in development | Travel itinerary graph and popular-destination queries; not published in production |

## Prerequisites

- Git
- Docker Engine and Docker Compose v2
- Java 17 and Maven wrapper use only when running services outside Compose
- Node.js 24 and npm 11 for direct frontend runs
- Ansible 2.18+ for deployment and disaster-recovery playbooks

## Quick start

1. Create the environment file:

   ```sh
   cp .env.example .env
   chmod 600 .env
   ```

2. Replace every `CHANGE_ME` value and configure Cloudinary credentials.
   Do not commit `.env`.

3. Start the development stack:

   ```sh
   docker compose -f compose.dev.yaml up -d
   ```

4. Open:

   - Frontend: `http://localhost:4201`
   - Eureka: `http://localhost:8761`
   - API Gateway: `https://localhost:8081` or the value configured by Compose
   - Grafana: `http://localhost:3000`
   - Prometheus: `http://localhost:9090`
   - Neo4j: `http://localhost:7474`

5. Stop the stack:

   ```sh
   docker compose -f compose.dev.yaml down
   ```

Never use `docker compose down -v` unless permanent volume deletion is an
explicit, reviewed requirement.

## Development commands

Backend:

```sh
cd backend/users && ./mvnw spring-boot:run
cd backend/Travel && ./mvnw spring-boot:run
cd backend/Payment && ./mvnw spring-boot:run
cd backend/api-gateway && ./mvnw spring-boot:run
cd backend/eureka && ./mvnw spring-boot:run
```

Frontend:

```sh
cd frontend
npm ci
npm start
npm test
npm run build
npm run test:e2e:stack
```

## Production-style deployment

Generate local TLS material and prepare a production `.env`:

```sh
./frontend/scripts/generate-dev-cert.sh
cp .env.example .env
docker compose -f compose.prod.yaml config --quiet
docker compose -f compose.prod.yaml up -d
```

The production compose stack publishes only the frontend by default. The
frontend exposes HTTPS on `8443` and proxies API requests to the internal API
Gateway. PostgreSQL, Neo4j, Eureka, and application services remain on the
Compose network.

For Jenkins and Ansible deployment, see [Deployment](docs/deployment.md).

## Testing

- Backend tests: `./mvnw --batch-mode --no-transfer-progress verify` in each
  backend service directory.
- Frontend tests:
  `cd frontend && npm test -- --watch=false --coverage`
- Stack smoke tests:
  `cd frontend && npm run test:e2e:stack`
- SonarQube: analyses are executed by the Jenkins pipeline.

## Documentation

- [Documentation index](docs/README.md)
- [Project overview](docs/travelapp.md)
- [Architecture](docs/architecture.md)
- [Local development](docs/development.md)
- [API reference](docs/api.md)
- [Deployment](docs/deployment.md)
- [Jenkins CI/CD](docs/jenkins.md)
- [Ansible operations](docs/ansible.md)
- [Monitoring](docs/monitoring.md)
- [User service](docs/user-service.md)
- [Project roadmap](docs/project-roadmap.md)
- [Evaluation checklist](docs/todo.md)

## Security and recovery

- Keep `.env`, keystores, private keys, database dumps, and JWT secrets out of
  Git.
- The gateway removes caller-supplied identity headers and derives identity
  from the validated JWT.
- Internal service ports should not be exposed on an untrusted network.
- Backup and restore procedures are documented in [Ansible operations](docs/ansible.md).
- Never run destructive Compose volume commands during normal operations.