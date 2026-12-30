# Architecture

## System view

```mermaid
flowchart TB
    subgraph Edge["External entry"]
        Browser["Browser"]
        Frontend["Angular + Nginx"]
        Browser -->|HTTPS| Frontend
    end

    subgraph Core["Application services"]
        Gateway["API Gateway"]
        Eureka["Eureka"]
        Users["Users"]
        Travel["Travel"]
        Payment["Payment"]
        Feedback["Feedback"]
        Reports["Reports"]
        Recommendation["Recommendation"]

        Frontend -->|/api/**| Gateway
        Gateway <--> Eureka
        Gateway --> Users
        Gateway --> Travel
        Gateway --> Payment
        Gateway --> Feedback
        Gateway --> Reports
        Gateway --> Recommendation
    end

    subgraph Messaging["Event streaming"]
        Kafka[("Kafka")]
    end

    subgraph Data["Data layer"]
        UsersDB[("users_db")]
        TravelDB[("travel_db")]
        PaymentDB[("payment_db")]
        FeedbackDB[("feedback_db")]
        ReportsDB[("reports_db")]
        Neo4j[("Neo4j")]
        Elasticsearch[("Elasticsearch")]

        Users --> UsersDB
        Travel --> TravelDB
        Payment --> PaymentDB
        Feedback --> FeedbackDB
        Reports --> ReportsDB
        Recommendation -.-> Neo4j
        Travel -.->|writes events| Kafka
        Feedback -.->|writes events| Kafka
        Recommendation -.->|reads events| Kafka
    end

    subgraph Observability["Observability"]
        Alloy["Grafana Alloy"]
        Loki["Loki"]
        Prometheus["Prometheus"]
        Grafana["Grafana"]

        Alloy --> Loki
        Prometheus --> Grafana
        Loki --> Grafana
    end
```

## Components

### Eureka

The Eureka server is a service registry. It does not itself authenticate
clients. Downstream services register through Eureka, and the gateway uses
load-balanced service names.

### API Gateway

The gateway is the external backend entry point. It routes:

- `/api/auth/**` to Users
- `/api/users/**` to Users
- `/api/travels/**` to Travel
- `/api/payments/**` to Payment
- `/api/payment-gateway/**` to Payment

The gateway validates JWT tokens and removes caller-supplied identity headers
before forwarding claims to downstream services.

### Users

The Users service manages authentication and user records. It owns
`users_db`, creates an administrator from environment variables, and
generates JWT tokens for login.

### Travel

The Travel service manages travel records and related destinations,
accommodations, activities, transportation, and media. It owns `travel_db`.
Cloudinary credentials are read from environment variables.

Travel publishes travel snapshots through its transactional outbox to the
`travel-events` Kafka topic. Travel no longer writes directly to Neo4j; the
Recommendation Service is the exclusive Neo4j writer for recommendation graph
data. Travel also publishes subscription lifecycle events to
`subscription-events`.

### Feedback

The Feedback service manages traveler feedback records. It owns `feedback_db`.
Feedback is published through its transactional outbox to the `feedback-events`
Kafka topic.

### Reports

The Reports service manages reports filed against travels and managers. It
owns `reports_db` and authenticates trusted API Gateway headers using the
internal gateway secret.

### Recommendation

The Recommendation Service is the exclusive owner of Neo4j write operations.
It consumes `travel-events`, `subscription-events`, and `feedback-events`
from Kafka and maintains the recommendation graph:

- `(:Travel)-[:VISITS]->(:City)` — from travel events
- `(:Traveler)-[:SUBSCRIBED_TO]->(:Travel)` — from subscription events
- `(:Traveler)-[:PARTICIPATED_IN]->(:Travel)` — from completed confirmed subscriptions
- `(:Traveler)-[:RATED {rating}]->(:Travel)` — from feedback events

It also serves personalized recommendations (`/api/recommendations`) and
travel history (`/api/recommendations/history`).

### Payment

The Payment service currently exposes Payment Gateway configuration CRUD.
It owns `payment_db`. No real provider transaction or card-processing flow is
implemented unless added and documented separately.

### PostgreSQL

PostgreSQL initializes five application databases and owners using
`scripts/init-databases.sh`:

- `users_db` / `users_user`
- `travel_db` / `travel_user`
- `payment_db` / `payment_user`
- `feedback_db` / `feedback_user`
- `reports_db` / `reports_user`

The initialization script is idempotent and does not alter existing databases,
users, or passwords when rerun.

### Neo4j

Neo4j runs in development and production Compose stacks and has persisted
volumes. The Recommendation service owns the graph integration, consuming
travel, subscription, and feedback events and maintaining its graph. Travel
publishes events through its outbox and does not connect directly to Neo4j.

PostgreSQL remains the Travel service's primary relational store; Neo4j is
owned by Recommendation and is not a replacement for `travel_db`.

### Elasticsearch

Elasticsearch stores a denormalized travel search document. The Travel service
continues to own travel data in PostgreSQL. Transactional indexing events write
INDEX or DELETE operations to a PostgreSQL outbox before commit; a scheduled
worker claims operations with leases, applies them to Elasticsearch, then
removes successful rows. Failed operations remain retryable with backoff.
Operations are ordered per travel, and PostgreSQL `SKIP LOCKED` lets multiple
Travel replicas claim different work safely. Startup queues a one-time
reindex for existing travels when the integration is first enabled. Search
falls back to PostgreSQL when Elasticsearch
is unavailable; the fallback searches the same travel and related-entity text
fields with JPA `EXISTS` queries to preserve pagination.

Development and production Compose run Elasticsearch as an internal service.
Travel connects through `SPRING_ELASTICSEARCH_URIS` (default
`http://elasticsearch:9200`). Keep Elasticsearch off public network bindings.

## Request flow

```mermaid
sequenceDiagram
    actor User as Browser user
    participant UI as Angular
    participant GW as API Gateway
    participant USR as Users service
    participant DB as PostgreSQL

    User->>UI: Open application
    UI->>GW: POST /api/auth/login
    GW->>USR: Route login request
    USR->>DB: Validate credentials
    DB-->>USR: User record
    USR-->>GW: JWT
    GW-->>UI: JWT response
    UI->>GW: API request with Bearer token
    GW->>GW: Validate JWT and authorization
    GW->>USR: Forward sanitized request
    USR->>DB: Read or update data
    DB-->>USR: Result
    USR-->>GW: API response
    GW-->>UI: API response
```

1. The browser loads the Angular application.
2. Login calls `/api/auth/login`.
3. The users service returns a JWT.
4. Angular stores the token and adds it to API requests.
5. Nginx or direct development Gateway routing forwards `/api/**`.
6. The gateway validates the JWT, applies route authorization, and forwards
   the request to a discovered service.
7. The downstream service processes the request against its own PostgreSQL
    database; Recommendation uses Neo4j for graph-backed recommendations.

## Network boundaries

- Development and production application containers share private Compose
  networks.
- Production Compose does not publish PostgreSQL, Neo4j, Eureka, or backend
  service ports to the host.
- The frontend is the production browser entry point.
- Direct access to backend containers must not be treated as a trusted user
  authorization boundary.
