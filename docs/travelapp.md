## Travel-Plan Application

Travel-Plan is an Angular and Spring microservice application for managing
travel offers and an administrator dashboard.

## Implemented features

- JWT login for registered users
- Admin, authenticated-user, and guest route guards
- Admin user listing and CRUD operations
- Travel, destination, activity, accommodation, transportation, and media
  management
- Payment Gateway configuration administration
- Eureka service discovery
- Spring Cloud Gateway routing and JWT enforcement
- PostgreSQL databases owned separately by Users, Travel, and Payment
- Neo4j graph storage for Travel itineraries and popular-destination queries
- Neo4j and PostgreSQL Docker volumes
- Docker Compose development and production stacks
- Jenkins build/test/quality/deploy pipeline
- Ansible deployment and database snapshot/restore automation
- Prometheus, Grafana, Loki, and Grafana Alloy monitoring configuration

## Roles

- `ADMIN`: access to the dashboard and protected administration endpoints
- `USER`: authenticated application access subject to route and API rules
- Anonymous: login page only

## Main screens

| Route | Purpose |
|---|---|
| `/login` | Sign in |
| `/dashboard/users` | User administration |
| `/dashboard/travels` | Travel administration |
| `/dashboard/travels/:travelId` | Travel details and editing |
| `/dashboard/payment` | Payment Gateway configuration |

## Data ownership

- Users service owns `users_db`.
- Travel service owns `travel_db`.
- Payment service owns `payment_db`.
- PostgreSQL initialization creates the databases and service users.
- The Travel service mirrors itinerary data to Neo4j: `Travel` nodes connect
  to `City` nodes through ordered `VISITS` relationships. PostgreSQL remains
  the primary store for Travel records.

## Current limitations

- Public registration is commented out.
- Payment functionality currently represents gateway configuration, not a
  confirmed real transaction integration.
- JPA uses `ddl-auto: update`; formal Flyway/Liquibase migrations are not
  configured.
- A browser end-to-end suite is not integrated into the Jenkins `npm test`
  stage unless the suite is explicitly added to a pipeline command.