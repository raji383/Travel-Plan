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
