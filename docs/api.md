# API Reference

All APIs are normally reached through the Spring Cloud API Gateway. In the
Docker frontend stack, browser requests use `/api/**` and Nginx forwards them
to the gateway.

## Authentication

### Login

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "admin@example.com",
  "password": "example-password"
}
```

The response contains a JWT token. Include it in subsequent requests:

```http
Authorization: Bearer <token>
```

The gateway derives forwarded identity information from the JWT. It removes
caller-supplied identity headers before authentication context is attached.

### Current user

```http
GET /api/auth/me
Authorization: Bearer <token>
```

Public registration exists only as commented source and is not active by
default.

## Users

The following routes are intended for authorized administrators:

| Method | Route | Description |
|---|---|---|
| GET | `/api/users` | List users |
| GET | `/api/users/{id}` | Get a user |
| POST | `/api/users` | Create a user |
| PUT | `/api/users/{id}` | Update a user |
| DELETE | `/api/users/{id}` | Delete a user |

Deactivate/reactivate routes exist only as commented code.

## Travels

| Method | Route | Description |
|---|---|---|
| GET | `/api/travels` | List travels |
| GET | `/api/travels/{id}` | Get travel details |
| POST | `/api/travels` | Create a travel |
| PUT | `/api/travels/{id}` | Update a travel |
| POST | `/api/travels/{id}/cancel` | Cancel a travel |
| PATCH | `/api/travels/{id}/discount` | Set a discount |
| PATCH | `/api/travels/{id}/status` | Set status |
| DELETE | `/api/travels/{id}` | Delete a travel |
| GET | `/api/travels/destinations/popular` | Return the five most visited destinations from Neo4j |

Travel list/search also accepts optional `q`, `status`, `startDate`,
`endDate`, `transportType`, `page`, and `size` query parameters. For example:

```http
GET /api/travels?q=Rabat&status=PUBLISHED&startDate=2026-08-01&page=0&size=20
```

Keyword matching includes travel details and destination, transport, activity,
and accommodation fields. Results are sorted by creation time descending.
Elasticsearch serves search when available; PostgreSQL provides the search
fallback.

Related entities use routes beneath `/api/travels`, including destinations,
activities, accommodations, transportation, and media.

The popular-destinations route is backed by the Travel service's Neo4j graph.
Travel and destination changes are mirrored to that graph.

An example travel payload collection is available in
[testTravel.json](testTravel.json).

## Feedback

| Method | Route | Roles | Description |
|---|---|---|---|
| POST | `/api/feedback/travels/{travelId}` | Traveler | Submit feedback for an eligible confirmed subscription |
| GET | `/api/feedback/me` | Authenticated user | List the signed-in traveler's own feedback |
| GET | `/api/feedback/travels/{travelId}` | Traveler, Travel Manager, Admin | Traveler sees own feedback; manager sees feedback for owned travels; admin sees all |
| GET | `/api/feedback/manager` | Travel Manager | List feedback for travels owned by the signed-in manager |
| GET | `/api/feedback/admin` | Admin | List all feedback |
| DELETE | `/api/feedback/{id}` | Admin | Moderate and delete a feedback entry |

Feedback comments are required and limited to 2000 characters; ratings must be
between 1 and 5. These limits are enforced by both the backend and the Angular
client.

## Payment Gateway administration

| Method | Route | Description |
|---|---|---|
| POST | `/api/payment-gateway` | Create configuration |
| GET | `/api/payment-gateway` | List configurations |
| GET | `/api/payment-gateway/{id}` | Get configuration |
| PUT | `/api/payment-gateway/{id}` | Update configuration |
| DELETE | `/api/payment-gateway/{id}` | Delete configuration |

These routes currently provide gateway configuration administration. A
`/api/payments/**` route is present in gateway configuration, but no completed
transaction API should be assumed.

## Authorization behavior

The gateway and downstream controllers apply role and privilege restrictions
to protected routes. A missing or invalid JWT is rejected. The explicit HTTP
status depends on the route filter and should be tested through the gateway.

## Error handling

Backend services use centralized exception handlers. Clients should handle:

- `400` validation failures
- `401` missing or invalid authentication
- `403` authenticated but unauthorized access
- `404` missing resource
- `409` conflicts where implemented
- `500` unexpected server failures

Do not expose stack traces or secrets to end users.

## Recommendations

| Method | Route | Roles | Description |
|---|---|---|---|
| GET | `/api/recommendations` | Authenticated traveler | Personalized upcoming travels scored from prior participation and feedback; optional `limit` (1-50, default 10) |
| GET | `/api/recommendations/history` | Authenticated traveler | Subscription history enriched with travel dates and feedback |

The recommendation service consumes `travel-events` from Kafka and mirrors
travel attributes (destinations, countries, activities, transport types,
price, duration, status, and dates) into Neo4j. At request time it combines
that graph with the caller's confirmed/cancelled subscriptions and feedback
ratings. Already booked travels are excluded. When a traveler has no history,
results fall back to popular upcoming published travels. If Travel or Feedback
is unavailable, recommendations still return using the available signals.

| Method | Route | Roles | Description |
|---|---|---|---|
| GET | `/api/recommendations/destinations/popular` | Authenticated traveler | Five most visited destinations from the recommendation graph |

## Kafka Topics and Event Contracts

The following topics are used for event-driven integration:

| Topic | Producer | Consumer | Description |
|---|---|---|---|
| `travel-events` | Travel Service | Recommendation Service | Travel upsert/delete snapshots (key: travelId) |
| `travel-events-dlt` | Recommendation Service | (dead letter) | Failed travel events after retries |
| `subscription-events` | Travel Service | Recommendation Service | Subscription lifecycle (key: subscriptionId) |
| `feedback-events` | Feedback Service | Recommendation Service | Feedback lifecycle (key: feedbackId) |

All events are JSON-serialized records with `eventId`, `eventType`, and
`occurredAt` fields. Malformed or unsupported events are routed to the
corresponding dead letter topic instead of being silently discarded.

## Transactional Outbox

Travel Service and Feedback Service both use a transactional outbox pattern:
business changes and outbox rows are committed in the same database
transaction. A separate publisher drains `PENDING` rows to Kafka with retry
backoff. Failed sends remain `PENDING` and are retried on the next poll or
after service restart, guaranteeing no event loss.

## Subscription Events

Travel Service publishes subscription lifecycle events to `subscription-events`:

- `SUBSCRIPTION_CREATED` — when a traveler subscribes to a travel
- `SUBSCRIPTION_CONFIRMED` — when payment is confirmed
- `SUBSCRIPTION_CANCELLED` — when a subscription is cancelled
- `SUBSCRIPTION_EXPIRED` — when a pending payment subscription expires

Recommendation Service consumes these to maintain `(:Traveler)-[:SUBSCRIBED_TO]->(:Travel)`
and `(:Traveler)-[:PARTICIPATED_IN]->(:Travel)` graph relationships. Only
completed (past) confirmed travels count as participation.

## Feedback Events

Feedback Service publishes feedback lifecycle events to `feedback-events`:

- `FEEDBACK_CREATED` — when a traveler submits feedback
- `FEEDBACK_DELETED` — when an admin deletes feedback

Recommendation Service consumes these to maintain `(:Traveler)-[:RATED {rating}]->(:Travel)`
graph relationships. Feedback updates replace the existing rating relationship;
feedback deletion removes it.
