# Local Development

## Environment

Copy the environment template:

```sh
cp .env.example .env
chmod 600 .env
```

Required secrets vary by profile. At minimum, production and development
Compose require PostgreSQL passwords (including `REPORTS_DB_PASSWORD`),
Neo4j credentials, JWT secret, Cloudinary values, Grafana credentials, and API
Gateway TLS settings.

Never commit real credentials. Keep `.env` private.

## Docker Compose development

Start all development services:

```sh
docker compose -f compose.dev.yaml up -d
```

Watch service state:

```sh
docker compose -f compose.dev.yaml ps
docker compose -f compose.dev.yaml logs --tail=100 -f
```

Stop containers without deleting data:

```sh
docker compose -f compose.dev.yaml down
```

Stop and delete volumes only when an explicitly disposable database is
acceptable:

```sh
docker compose -f compose.dev.yaml down -v
```

## Frontend

```sh
cd frontend
npm ci
npm start
```

The npm development server binds to port 4200. Docker Compose publishes it
through port 4201 by default.

Test and build:

```sh
npm test -- --watch=false
npm run build
npm run test:e2e:stack
```

For a live HTTPS stack, create certificates and use production Compose:

```sh
./frontend/scripts/generate-dev-cert.sh
docker compose -f compose.prod.yaml up -d
```

## Backend services

The Travel service uses PostgreSQL and Elasticsearch; Recommendation owns
Neo4j. Start the development Compose stack first when running locally, or
configure `SPRING_DATASOURCE_*` and `SPRING_ELASTICSEARCH_URIS` for Travel and
`NEO4J_URI`, `NEO4J_USERNAME`, and `NEO4J_PASSWORD` for Recommendation.
Elasticsearch is available inside Compose at
`http://elasticsearch:9200`; the dev stack also publishes port 9200 on
localhost. Check its health with:

```sh
curl http://localhost:9200/_cluster/health?pretty
curl http://localhost:9200/travels/_mapping?pretty
```

Travel search accepts `q`, `status`, `startDate`, `endDate`,
`transportType`, `page`, and `size` query parameters. Keyword search covers
travel title and description, destination city and country, transport origin,
destination and type, activity name and description, and accommodation name
and address. The result ordering is newest travel first. If Elasticsearch is
unavailable, Travel uses equivalent PostgreSQL criteria, but newly added or
changed data follows the normal indexing pipeline after commit.

Elasticsearch/PostgreSQL integration tests use Testcontainers and require a
working Docker Engine. They run as normal tests and fail visibly if Docker is
unavailable; they are not silently skipped. Inspect Testcontainers logs when
troubleshooting startup.

Start Eureka before backend services and start the API Gateway after Eureka:

```sh
cd backend/eureka && ./mvnw spring-boot:run
cd backend/users && ./mvnw spring-boot:run
cd backend/Travel && ./mvnw spring-boot:run
cd backend/Payment && ./mvnw spring-boot:run
cd backend/Reports && ./mvnw spring-boot:run
cd backend/api-gateway && ./mvnw spring-boot:run
```

Run a service test suite:

```sh
cd backend/users
./mvnw --batch-mode --no-transfer-progress verify
```

The Travel service's full verification includes its PostgreSQL and
Elasticsearch Testcontainers integration tests:

```sh
cd backend/Travel
./mvnw clean verify
```

## Jenkins and SonarQube

Start the CI tools:

```sh
cd ci
docker compose up -d --build
```

Jenkins is on `127.0.0.1:8080` and SonarQube on `127.0.0.1:9000`.
Configure Jenkins credentials and SonarQube integration before using the
pipeline.

## Troubleshooting

### Containers fail to start

Validate Compose and inspect missing variables:

```sh
docker compose -f compose.dev.yaml config
docker compose -f compose.dev.yaml ps
docker compose -f compose.dev.yaml logs
```

### Database initialization does not run

The initialization script runs only when a PostgreSQL volume is first created.
For an existing volume, run the idempotent script manually inside the running
`postgres` container so existing data is preserved, for example:

```sh
docker compose -f compose.dev.yaml exec -T postgres sh /docker-entrypoint-initdb.d/init-databases.sh
```

For a disposable test database, recreate the volume only after confirming no
production data will be lost.

### Eureka cannot discover services

Confirm all containers are on the same network and use service names rather
than `localhost` from inside containers.

### Frontend certificate warning

The included development certificate is self-signed. This is expected for
local HTTPS. Do not treat it as a public-trusted certificate.
