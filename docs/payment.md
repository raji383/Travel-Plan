# Payment module

This document describes the payment functionality implemented in the Travel
Plan application at this stage.

## Current scope

The current payment module is a **payment gateway configuration module**. It
allows an administrator to store and manage gateway entries in the database.

The module currently supports:

- A provider: `STRIPE` or `PAYPAL`
- A display name of up to 100 characters
- An environment: `SANDBOX` or `PRODUCTION`
- An enabled or disabled status
- Creation, listing, editing, and deletion of gateway configurations

The module does **not** currently:

- Process a card or collect card details
- Create Stripe or PayPal transactions
- Capture, refund, or reverse payments
- Store provider API keys or credentials
- Start or stop a real provider integration
- Create payment receipts or invoices
- Implement a completed `/api/payments/**` transaction flow

Setting `enabled: true` marks a gateway configuration as active in the
application. It does not activate Stripe or PayPal, charge a user, or verify
provider credentials.

## Frontend architecture

The payment page is implemented with Angular and is available only below the
administrator dashboard.

```mermaid
flowchart LR
    Admin["Administrator"]
    Dashboard["Admin dashboard"]
    Payment["Payment component"]
    Service["PaymentGatewayService"]
    Gateway["API Gateway"]

    Admin --> Dashboard
    Dashboard -->|/dashboard/payment| Payment
    Payment --> Service
    Service -->|Bearer JWT + REST request| Gateway
```

### Frontend route

The route is declared in `app.routes.ts`:

```text
/dashboard/payment
```

The dashboard route is protected by `roleGuard(['ADMIN'])`. The Angular
sidebar and dashboard also expose payment management only to an administrator.
The route guard improves the user experience, but the API gateway remains the
authorization boundary.

### Frontend component

The payment component:

- Loads all gateway configurations on initialization
- Shows loading, empty, and error states
- Displays provider, display name, environment, status, and creation date
- Opens a create or edit form
- Validates provider, display name, environment, and enabled status
- Sends create, update, and delete requests
- Adds, replaces, or removes entries in local UI state after a successful
  response
- Uses a confirmation dialog before deletion
- Displays the number of configured gateways and enabled gateways

The supported form values come from the frontend enums:

| Field | Values |
|---|---|
| Provider | `STRIPE`, `PAYPAL` |
| Environment | `SANDBOX`, `PRODUCTION` |
| Enabled | `true`, `false` |

The frontend service uses `${environment.apiUrl}/api/payment-gateway` for all
CRUD calls:

| Method | Request |
|---|---|
| `GET` | `/api/payment-gateway` |
| `POST` | `/api/payment-gateway` |
| `GET` | `/api/payment-gateway/{id}` |
| `PUT` | `/api/payment-gateway/{id}` |
| `DELETE` | `/api/payment-gateway/{id}` |

## Backend architecture

```mermaid
flowchart LR
    UI["Angular payment page"]
    GW["Spring API gateway"]
    PAY["Payment microservice"]
    DB[("payment_db")]

    UI -->|HTTPS /api/payment-gateway/**| GW
    GW -->|JWT validation and privilege check| GW
    GW -->|lb://payment| PAY
    PAY -->|JPA| DB
```

The Payment microservice is a Spring Boot application running on the `payment`
service name. Eureka provides service discovery and the API gateway routes
requests to `lb://payment`.

The backend layers are:

| Layer | Responsibility |
|---|---|
| Controller | Maps REST routes and HTTP status codes |
| DTO | Validates and transports create, update, and response data |
| Service | Applies gateway CRUD operations |
| Repository | Reads and writes `PaymentGateway` entities with JPA |
| Entity | Represents a row in `payment_gateways` |
| Exception handler | Returns consistent validation and API errors |

### Stored data

The `payment_gateways` table stores:

| Field | Type | Rules |
|---|---|---|
| `id` | UUID | Generated primary key |
| `provider` | Enum | `STRIPE` or `PAYPAL` |
| `displayName` | String | Required, at most 100 characters |
| `environment` | Enum | `SANDBOX` or `PRODUCTION` |
| `enabled` | Boolean | Required for updates; defaults false on create |
| `createdAt` | Timestamp | Set when the row is created |
| `updatedAt` | Timestamp | Set when the row is created or updated |

The entity does not store payment account numbers, card details, or provider
secrets.

### REST behavior

| Operation | Success status |
|---|---|
| Create gateway | `201 Created` |
| List gateways | `200 OK` |
| Get gateway | `200 OK` |
| Update gateway | `200 OK` |
| Delete gateway | `204 No Content` |

Missing gateway identifiers return `404 Not Found`. Invalid or missing DTO
fields return `400 Bad Request`.

## Request flow

```mermaid
sequenceDiagram
    actor Admin
    participant UI as Angular
    participant GW as API Gateway
    participant PAY as Payment service
    participant DB as payment_db

    Admin->>UI: Add, edit, list, or delete gateway
    UI->>GW: REST request + Bearer JWT
    GW->>GW: Validate JWT and role privilege
    GW->>PAY: Forward sanitized request
    PAY->>PAY: Validate DTO
    PAY->>DB: Execute JPA operation
    DB-->>PAY: Stored entity
    PAY-->>GW: Gateway response
    GW-->>UI: HTTP response
    UI-->>Admin: Update view or error state
```

The gateway removes caller-supplied identity headers and derives authenticated
identity and role claims from the JWT before forwarding a request.

## Privileges

Payment-related privileges are centralized in the API gateway.

| Privilege | Purpose |
|---|---|
| `PAYMENT_GATEWAY_CREATE` | Create a gateway configuration |
| `PAYMENT_GATEWAY_READ` | List or retrieve gateway configurations |
| `PAYMENT_GATEWAY_UPDATE` | Update a gateway configuration |
| `PAYMENT_GATEWAY_DELETE` | Delete a gateway configuration |
| `PAYMENT_CREATE` | Create/confirm a payment operation |
| `PAYMENT_READ` | Retrieve payment information |

### Route privileges

| Route | Method | Required privilege |
|---|---|---|
| `/api/payment-gateway` | `GET` | `PAYMENT_GATEWAY_READ` |
| `/api/payment-gateway` | `POST` | `PAYMENT_GATEWAY_CREATE` |
| `/api/payment-gateway/{id}` | `GET` | `PAYMENT_GATEWAY_READ` |
| `/api/payment-gateway/{id}` | `PUT` | `PAYMENT_GATEWAY_UPDATE` |
| `/api/payment-gateway/{id}` | `DELETE` | `PAYMENT_GATEWAY_DELETE` |
| `/api/payments/**` | `GET` | `PAYMENT_READ` |
| `/api/payments/**` | `POST` | `PAYMENT_CREATE` |

### Role matrix

| Role | Gateway configuration | Payment operation privileges |
|---|---|---|
| `ADMIN` | All gateway operations | All privileges |
| `TRAVEL_MANAGER` | Not authorized | `PAYMENT_CREATE` and `PAYMENT_READ` |
| `TRAVELER` | Not authorized | `PAYMENT_CREATE` and `PAYMENT_READ` |

An unauthenticated request is rejected as `401`. An authenticated role without
the required gateway privilege is rejected as `403`.

## Security and ownership

- `/dashboard/payment` is restricted to `ADMIN` in the Angular route.
- `/api/payment-gateway/**` is an administration path in the API gateway.
- Gateway operations require one of the gateway privileges and are therefore
  available to `ADMIN`.
- Requests without a valid Bearer JWT cannot pass the gateway.
- The browser should not receive or store provider secrets.
- The database stores configuration metadata, not card or account credentials.
- Production configuration must not enable an unverified provider or expose
  provider secrets through environment variables, logs, or source control.

## Database

The Payment microservice owns `payment_db`. The Compose setup initializes
`payment_db` for `payment_user` separately from `users_db` and `travel_db`.
The service connects to PostgreSQL through `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`.
