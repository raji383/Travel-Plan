# Travel-Plan — Subscriptions, Payments, Refunds & Manager Payouts

This document explains the end-to-end architecture, lifecycle, API contracts, security rules, and testing workflow for the **Subscription, Payment (PayPal + Card), Refund/Release, Manager Earnings, and PayPal Payouts** feature in **Travel-Plan**.

---

## 1. High-Level Architecture & Money Flow

Because **Travel-Plan** is a multi-manager marketplace with a **3-day pre-departure cancellation cutoff** (and instant refunds if an Admin or Manager cancels a trip), the platform uses a **Collect & Payout** model rather than sending funds directly to a manager at checkout:

```text
Traveler ──(PayPal Wallet or Card)──> Platform Business Account (holds funds)
                                              │
                 ┌────────────────────────────┴────────────────────────────┐
                 ▼                                                         ▼
   Cancelled before end date                                 Travel ends (travelEndDate < today)
   (Refund via PayPal Captures API)                          (Payout via PayPal Payouts API)
                 │                                                         │
                 ▼                                                         ▼
       Traveler's Wallet                                      Travel Manager's PayPal Email
   (Earning marked REVERSED)                                    (Net amount after commission)
```

### Why Collect & Payout?
1. **Refund Safety:** The platform keeps the funds until the travel ends, ensuring refunds can always be issued immediately without needing to pull money back from a manager.
2. **Commission Control:** Platform commission (`payments.commission-rate`) is automatically deducted before payout.
3. **PayPal & Regional Compatibility:** Works cleanly in **Morocco** with PayPal Sandbox and avoids the partner-approval requirements and 28-day delayed-disbursement limit of PayPal Multiparty.
4. **PCI Safety:** Both **PayPal Wallet** and **Credit/Debit Card** run through PayPal’s hosted checkout. The platform never collects or stores raw card numbers (only optional `cardBrand` and `cardLast4` metadata).

---

## 2. `PaymentProvider` vs. `PaymentMethod`

To avoid ambiguity between *who processes the money* and *how the traveler pays*, the domain separates them into two concepts:

| Field | Meaning | Values |
| :--- | :--- | :--- |
| **`PaymentProvider`** | Which gateway/company processes the API call | `PAYPAL` *(extensible via `PaymentProcessorRegistry`)* |
| **`PaymentMethod`** | How the traveler chooses to pay | `PAYPAL` (PayPal Balance/Account), `CARD` (Debit/Credit Card via PayPal Guest Checkout) |

Example checkout payload for paying by card through PayPal:
```json
{
  "subscriptionId": "69183a84-3d2e-46ea-b1c8-7134348d7fb2",
  "provider": "PAYPAL",
  "method": "CARD"
}
```
* In `PayPalClient.createOrder(...)`, `method` maps to PayPal's `experience_context.landing_page`:
  * `PAYPAL` → `"LOGIN"`
  * `CARD` → `"GUEST_CHECKOUT"`
* On the frontend, travelers only choose between **PayPal** and **Credit / Debit Card**; the UI maps both to `provider: "PAYPAL"`.

---

## 3. End-to-End Lifecycle

### Phase A: Subscription Hold (15-Minute Reservation)
1. Traveler calls `POST /api/travels/{travelId}/subscriptions`.
2. `Travel` locks the travel row (`findByIdForUpdate`) to prevent two travelers from taking the last seat.
3. A `Subscription` is created with status `PENDING_PAYMENT`, snapshotted `amount` and `currency`, and `expiresAt = now + 15 minutes`.
4. **Anti-hoarding protections (recommended):**
   * Re-subscribe cooldown after expired holds.
   * Cap on simultaneous `PENDING_PAYMENT` holds per traveler.
   * Rate limiting on the subscribe endpoint at the API Gateway.
   * Email verification on public registration.

### Phase B: Checkout & Payment Capture
1. Traveler calls `POST /api/payments` with `{ subscriptionId, provider, method }`.
2. `PaymentService` fetches authoritative data from `Travel` via internal Feign call:
   * `GET /internal/subscriptions/{id}/payment-info` (returns `subscriptionId`, `travelId`, `travelerId`, `status`, `amount`, `currency`, `expiresAt`, `managerId`, `travelEndDate`).
   * **The browser is never trusted for price, currency, or owner.**
3. `ChargeCurrencyConverter` converts `MAD` → charge currency (e.g., `USD`), storing `originalAmount`, `originalCurrency`, and `exchangeRate`.
4. A `Payment` row is saved first (guarded by `uq_payment_active_per_subscription` partial unique index) with a unique `idempotencyKey` sent as `PayPal-Request-Id`.
5. `PayPalClient.createOrder(...)` creates a PayPal Order (`intent: CAPTURE`) with `return_url` and `cancel_url` and returns the approval URL.
6. After the buyer approves on PayPal, the frontend calls `POST /api/payments/{id}/confirm`.
7. `PaymentService` transitions `CREATED → PROCESSING`, captures via PayPal, verifies the captured amount and currency match, and moves to `SUCCEEDED`.
   * If PayPal returns `ORDER_NOT_APPROVED` (`422`), the payment reverts cleanly to `CREATED` (`backToCreated()`).
   * If the outcome is uncertain (`5xx`/timeout), the payment stays `PROCESSING` and the reconciliation job safely retries with the same `idempotencyKey`.

### Phase C: Confirming the Subscription & Recording Manager Earnings
1. Once `Payment` is `SUCCEEDED`, `PaymentService.notifyTravel(...)` calls `Travel`:
   * `POST /internal/subscriptions/{id}/confirm`
2. If `Travel` confirms (`PENDING_PAYMENT` and not expired):
   * `Subscription` transitions to `CONFIRMED`.
   * `EarningService.record(payment)` creates a `ManagerEarning` row with status `PENDING` (`grossAmount`, `commission`, `netAmount`, `currency`, `travelEndDate`, unique `paymentId`).
3. If `Travel` refuses (expired or cancelled while paying):
   * `PaymentService` automatically triggers a refund (`SUBSCRIPTION_NOT_PENDING`), and no earning is recorded.

### Phase D: Cancellation & Automatic Refunds
Refunds are triggered when:
* A traveler cancels a `CONFIRMED` subscription **at least 3 days before departure**.
* A Travel Manager or Admin cancels a subscription (bypasses the 3-day cutoff).
* An Admin cancels an entire travel (`cancelAllForTravel(...)`, bypasses the 3-day cutoff).

Flow:
1. `Travel` marks the subscription `CANCELLED` and publishes `SubscriptionCancelledEvent` (persisted/dispatched after commit to `Payment`).
2. `Payment`'s internal endpoint `POST /internal/payments/subscriptions/{subscriptionId}/release` runs `PaymentService.releaseSubscription(...)`:
   * Unpaid `CREATED` payments are marked `CANCELLED`.
   * Captured `SUCCEEDED` payments trigger `PayPalClient.refundCapture(...)` with `idempotencyKey + "-refund"`.
3. Once the refund is accepted by PayPal:
   * `Payment` transitions to `REFUNDED`.
   * `EarningService.reverse(paymentId)` marks the `PENDING` `ManagerEarning` as `REVERSED`.

### Phase E: Manager Payouts (After Travel Ends)
1. **Eligibility:** A `ManagerEarning` is payable when `status == PENDING` and `travelEndDate < today`. (There is no separate `AVAILABLE` status; the dashboard computes it dynamically from `PENDING` + `travelEndDate`.)
2. **Manager PayPal Email:** Stored on the `users` table (`paypal_email`, max 127 chars). Managers manage it via `GET / PUT /api/users/me/paypal-email`. `Payment` fetches it via `GET /internal/users/{id}/paypal-email`.
3. **Scheduled Jobs (`PaymentMaintenanceJob`):**
   * `runPayouts()` (hourly) — groups eligible `PENDING` earnings by `(managerId, currency)`, claims them inside a short transaction (`@Version`-locked so multiple replicas never double-pay), creates a `ManagerPayout` with a unique `sender_batch_id`, and submits `POST /v1/payments/payouts`.
   * `reconcilePayouts()` (every 5 minutes) — retries stuck `SENDING` payouts (same `sender_batch_id`) and polls `GET /v1/payments/payouts/{id}` for `PROCESSING` payouts.
4. **Settlement:**
   * `SUCCESS` → `ManagerPayout` and linked `ManagerEarning` rows move to `PAID`.
   * `FAILED` / `DENIED` / `CANCELED` / `RETURNED` / `BLOCKED` / `REFUNDED` / `REVERSED` → `ManagerPayout` marked `FAILED` and earnings released back to `PENDING`.
   * `PENDING` / `PROCESSING` / `ONHOLD` / `UNCLAIMED` → kept in `PROCESSING` (never re-paid to avoid double payouts).

---

## 4. State Machines

### `SubscriptionStatus` (`Travel`)
```text
PENDING_PAYMENT ──(payment confirmed)──> CONFIRMED ──(cancelled before cutoff / by admin)──> CANCELLED
       │                                      
       ├──(15 min timeout)──> EXPIRED
       └──(abandoned/cancelled)──> CANCELLED
```

### `PaymentStatus` (`Payment`)
```text
CREATED ──> PROCESSING ──> SUCCEEDED ──> REFUND_PENDING ──> REFUNDED
   │            │                              │
   │            ├──(ORDER_NOT_APPROVED)──> CREATED
   │            └──(422 decline)──> FAILED     └──(error)──> REFUND_FAILED (retried)
   └──(abandoned)──> CANCELLED
```

### `EarningStatus` (`Payment`)
```text
PENDING ──(refunded before payout)──> REVERSED
   │
   └──(travel ended & payout claimed)──> PROCESSING ──(PayPal SUCCESS)──> PAID
                                             │
                                             └──(PayPal FAILED/DENIED)──> PENDING
```

### `PayoutStatus` (`Payment`)
```text
SENDING ──(submitted to PayPal)──> PROCESSING ──> PAID
   │                                    │
   └──(4xx rejected)──> FAILED <────────┘
```

---

## 5. Key API Endpoints

### Public / Gateway-Routed Endpoints
| Service | Method & Path | Access | Purpose |
| :--- | :--- | :--- | :--- |
| `Travel` | `POST /api/travels/{travelId}/subscriptions` | `TRAVELER`, `TRAVEL_MANAGER` | Create 15-min `PENDING_PAYMENT` subscription |
| `Travel` | `POST /api/subscriptions/{id}/cancel` | Owner, Manager, `ADMIN` | Cancel subscription (3-day cutoff for owner) |
| `Payment` | `GET /api/payments/providers` | Authenticated | List enabled providers & supported methods |
| `Payment` | `POST /api/payments` | Authenticated | Create PayPal order & return `approveUrl` |
| `Payment` | `POST /api/payments/{id}/confirm` | Owner | Capture PayPal order & notify `Travel` |
| `Payment` | `GET /api/payments` / `/{id}` | Owner (`ADMIN` for any) | List or inspect payments |
| `Users` | `GET / PUT /api/users/me/paypal-email` | `TRAVEL_MANAGER`, `ADMIN` | Read/update manager PayPal payout email |
| `Payment` | `GET /api/payments/earnings/me` | `TRAVEL_MANAGER`, `ADMIN` | Earnings totals (`pending`, `available`, `processing`, `paid`) & lists |
| `Payment` | `POST /api/payments/payouts/run` | `ADMIN` | Manually trigger payout & reconciliation jobs |

### Internal Service-to-Service Endpoints (`X-Internal-Token` only — **not** exposed on Gateway)
| Direction | Method & Path | Purpose |
| :--- | :--- | :--- |
| `Payment → Travel` | `GET /internal/subscriptions/{id}/payment-info` | Fetch trusted price, owner, status, `managerId`, `travelEndDate` |
| `Payment → Travel` | `POST /internal/subscriptions/{id}/confirm` | Mark subscription `CONFIRMED` after capture |
| `Travel → Payment` | `POST /internal/payments/subscriptions/{id}/release` | Cancel unpaid payment or refund captured payment |
| `Payment → Users` | `GET /internal/users/{id}/paypal-email` | Fetch manager's PayPal payout email |

---

## 6. Configuration & Environment Variables

| Variable | Service(s) | Purpose |
| :--- | :--- | :--- |
| `INTERNAL_TOKEN` | `users`, `travel`, `payment` | Shared secret for `X-Internal-Token` on `/internal/**` |
| `PAYMENTS_ENVIRONMENT` | `payment` | `SANDBOX` or `PRODUCTION` |
| `PAYMENTS_COMMISSION_RATE` | `payment` | Decimal fee (e.g., `0.10` for 10%, default `0`) |
| `PAYMENTS_PAYOUTS_ENABLED` | `payment` | Enable/disable scheduled payout jobs (`true`) |
| `PAYPAL_BASE_URL` | `payment` | `https://api-m.sandbox.paypal.com` (or live) |
| `PAYPAL_CHECKOUT_URL` | `payment` | `https://www.sandbox.paypal.com/checkoutnow` (or live) |
| `PAYPAL_CLIENT_ID` / `PAYPAL_CLIENT_SECRET` | `payment` | PayPal Business app credentials |
| `FRONTEND_BASE_URL` | `payment` | Base URL for `/checkout/return` and `/checkout/cancel` |

---

## 7. Sandbox Testing Setup

You only need **one PayPal Developer account**. Inside **Testing Tools → Sandbox Accounts**, use separate sub-accounts:

| App Role | Sandbox Account Type | Notes |
| :--- | :--- | :--- |
| **Admin / Platform** | Default **Business** account | Owns API credentials; enables **PayPal account optional** for Guest Checkout |
| **Traveler** | Default **Personal** account | Test in **Incognito** for `method: "CARD"` to see the guest card form |
| **Travel Manager** | New **Personal** or **Business** account | Must be a different email from Admin Business (`SELF_PAY_NOT_ALLOWED`) |

### Quick Test Checklist
1. **PayPal & Card Checkout:** Subscribe, pay with `method: "PAYPAL"` and `method: "CARD"`, verify `payments` is `SUCCEEDED`, `subscription` is `CONFIRMED`, and `manager_earning` has one `PENDING` row.
2. **Refund on Cancellation:** Cancel the subscription before the 3-day cutoff (or cancel the travel as Admin). Verify `payments` is `REFUNDED`, funds return to the buyer's Sandbox wallet, and `manager_earning` is `REVERSED`.
3. **Manager Payout:**
   * Log in as the manager and call `PUT /api/users/me/paypal-email` with the manager's Sandbox email.
   * Set a `PENDING` earning's `travel_end_date` to yesterday in PostgreSQL.
   * Call `POST /api/payments/payouts/run` as `ADMIN`.
   * Verify `manager_payout` moves `SENDING → PROCESSING → PAID`, linked earnings become `PAID`, and the payout appears in the Admin Sandbox **Activity → Payouts**.
4. **Missing Payout Email:** With `paypal_email = NULL`, verify earnings stay `PENDING` and no payout is created.

---

## 8. Key Files & Pending Follow-Ups

* **Database safety:** Keep `V1__payment_active_subscription_unique_index.sql` (`uq_payment_active_per_subscription`) applied to prevent duplicate active payments.
* **Known follow-ups to tighten before final submission:**
  1. Ensure `earnings.reverse(x.getId())` in `PaymentService.refund(...)` only runs after PayPal confirms `result.accepted()`.
  2. Add `ADMIN` to `@PreAuthorize` on `SubscriptionController` (`get`, `cancel`, `forTravel`).
  3. Parameterize `paypal.checkout-url` and `FRONTEND_BASE_URL` in `compose.prod.yaml`.
  4. Replace `captureId.equals(...)` with `Objects.equals(...)` in `Payment.markSucceeded(...)`.
  5. Add unit tests for `EarningService`, `PayoutService`, `InternalPaymentController`, and `UserClient` to satisfy JaCoCo coverage thresholds.






  SELECT id, manager_id, travel_id, net_amount, currency, travel_end_date, status
FROM manager_earning
WHERE travel_id = '7dbf6fb2-1814-459e-8a49-226b7af91ccb'
  AND status = 'PENDING';


  UPDATE manager_earning
SET travel_end_date = CURRENT_DATE - 1
WHERE id = '<EARNING_ID>'
  AND status = 'PENDING'
RETURNING id, net_amount, currency, travel_end_date, status;