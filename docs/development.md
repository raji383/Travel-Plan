# Local Development

## Environment

Copy the environment template:

```sh
cp .env.example .env
chmod 600 .env
```

Required secrets vary by profile. At minimum, production and development
Compose require PostgreSQL passwords, Neo4j credentials, JWT secret,
Cloudinary values, Grafana credentials, and API Gateway TLS settings.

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

Start Eureka before backend services and start the API Gateway after Eureka:

```sh
cd backend/eureka && ./mvnw spring-boot:run
cd backend/users && ./mvnw spring-boot:run
cd backend/Travel && ./mvnw spring-boot:run
cd backend/Payment && ./mvnw spring-boot:run
cd backend/api-gateway && ./mvnw spring-boot:run
```

Run a service test suite:

```sh
cd backend/users
./mvnw --batch-mode --no-transfer-progress verify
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
For a disposable test database, recreate the volume only after confirming no
production data will be lost.

### Eureka cannot discover services

Confirm all containers are on the same network and use service names rather
than `localhost` from inside containers.

### Frontend certificate warning

The included development certificate is self-signed. This is expected for
local HTTPS. Do not treat it as a public-trusted certificate.
