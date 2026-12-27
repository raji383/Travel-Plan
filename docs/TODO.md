# Travel-Plan: phase 2 TODO

Reviewed branch: `rtoken` (26 Dec 2026). This comes from reading the code. Nothing was built or run, so reproduce each bug before and after fixing it.

`main` / `recommendations` have 2 Jenkins/Ansible commits that `rtoken` lacks. A test merge is clean: **merge them first**.

## P0: security holes

- [ ] **Any logged-in user can write or delete search documents.** `/api/index/**` is routed by the gateway but is not in `AuthorizationPolicy`, and `search-service` only requires a valid JWT. Fix: remove the gateway route and protect `IndexController` with the internal token.
- [ ] **Travelers can list drafts.** `TravelService.getTravels` forces `PUBLISHED` only when `status` is null, so `?status=DRAFT` works. Always overwrite it for travelers.
- [ ] **Suggestions leak unpublished travels.** `ElasticsearchService.suggest` has no status filter.
- [ ] **`/api/travels/internal/summaries?ids=` is public to any traveler** and has no status or ownership check. Move it under `/internal/**`.
- [ ] **Identity headers are trusted blindly** by Travel, Users, Payment and Feedback. Only Recommendation checks `X-Internal-Gateway-Secret`. Check it everywhere (service-to-service calls must send it too).
- [ ] **Eureka is published on 8761 with no auth** in `compose.prod.yaml`. Remove the port.

## P1: functional bugs

- [ ] **Cancellations are never refunded (fix first).** `SubscriptionPaymentReleaseOutboxListener` waits for a Spring event that nothing publishes. Commit `0c6d889` removed `publishEvent`. Payment is never told, so the traveler is not refunded and the manager earning stays `PENDING` (it will be paid out). Call the release outbox `enqueue` (or `publishEvent`) in `cancel`, `cancelAllForTravel` and `expirePending`, inside the same transaction.
- [ ] **Archiving always fails.** The scheduler has no request, so no `Authorization` header is sent to `search-service`. The call is rejected and the whole transaction rolls back. Use an internal token for indexing.
- [ ] **Feedback will break once archiving works.** `checkTravelAccess` returns 403 to travelers for any non-`PUBLISHED` travel, and feedback needs that travel after it ends. Let subscribers read their archived travels.
- [ ] **Search filters are very likely broken on a fresh Elasticsearch.** `createIndex = false` and I found no code that creates the mapping. With dynamic mapping, `term` filters on `status` and `transportTypes` won't match. Check `curl localhost:9200/travels/_mapping`, then create the index from the annotations.
- [ ] **Price/date sort is lost.** `getTravelSummariesByIds` uses `findAllById`, which does not keep the Elasticsearch order. Reorder by the input IDs.
- [ ] **Search gets stale.** Destination, activity, accommodation, transportation and media changes never update Elasticsearch. Index from the Kafka/outbox events.
- [ ] **`POST /api/index/reindex` does nothing** (returns 202 only). Implement it.
- [ ] **Travel writes fail when search is down** (synchronous call inside the transaction). Make indexing asynchronous.
- [ ] **No PostgreSQL search fallback**, although `docs/development.md` says there is one. `TravelSpecification` is unused.
- [ ] **Managers can't act as travelers.** They only see their own travels and get 403 on others. The subject requires all traveler features.
- [ ] **Cancel skips the status rules.** `cancelTravel` can cancel a `DRAFT` or `ARCHIVED` travel. Use `canMoveTo`.
- [ ] **Production uses live PayPal** (`PAYMENTS_ENVIRONMENT: PRODUCTION`, live URLs in `compose.prod.yaml`). Switch to sandbox for the audit.
- [ ] **Deleting a user leaves their data** in other services. A deleted manager's travels stay published and payable. Publish a `USER_DELETED` event.
- [ ] **`STRIPE` can be enabled in the admin UI but has no processor.** Remove it or implement it.

## P2: missing features

| Role | Missing | State |
|---|---|---|
| Traveler | Personalized recommendations page | API exists, frontend never calls it |
| Traveler | Travel history view from `/recommendations/history` | API exists, profile only lists subscriptions |
| Traveler | Personal stats: past trips, reports, cancellations, preferred payment method | Missing |
| Traveler | Report a manager or traveler | Only a `REPORT_CREATE` privilege exists |
| Traveler | Manager public page: stats, past ratings, report count | Missing |
| Manager | Dashboard with income, number of trips, number of travelers | Only feedback stats (earnings API exists) |
| Manager | Subscriber list, traveler profile, unsubscribe button | List and cancel APIs exist, no UI; no profile API for managers |
| Admin | Top managers and travels, income for recent months, trips organized | Missing |
| Admin | Manager ranking by performance score | Missing |
| Admin | Review reports | Missing |
| Admin | Travel history with feedback | Feedback page exists, check history is complete |

Suggested order: reports, then manager stats, then admin rankings (they depend on the first two), then the traveler pages.

## P3: audit requirements

- [ ] **Neo4j:** scoring happens in Java; the graph mostly serves as a catalog with rating and participant counts. Add a real traversal query (similar travelers, shared cities or activities) so you can defend "why Neo4j".
- [ ] **Consistency:** Neo4j uses an outbox and Kafka, Elasticsearch uses a direct HTTP call. Use the outbox for both.
- [ ] **E2E tests:** there is only `stack-auth.test.mjs`, and the Jenkinsfile has no e2e stage. Cover search, subscribe, pay, cancel and feedback.
- [ ] **Load test:** show actions complete in under 5 s (k6 or JMeter).
- [ ] **Scaling:** Search and Recommendation have one instance; Elasticsearch and Neo4j are single nodes. Scale the services and be ready to explain the database limits.
- [ ] **Fallback:** beyond search, Redis down means the gateway answers 503. Document that choice.
- [ ] **GDPR:** add consent, data export, account self-deletion and a privacy page.
- [ ] **Hardening:** login rate limit, password rule (`@Pattern` is commented out), CSP and HSTS in Nginx, Elasticsearch security, access token out of `localStorage`.
- [ ] **Secrets and TLS:** internal traffic is mostly plain HTTP, certificates are local. Your phase 1 notes listed Let's Encrypt and Vault: confirm whether the audit still expects them.
- [ ] **UI:** test every page on phone, tablet and desktop, plus keyboard navigation.
- [ ] **README:** add Feedback, Recommendation, Search, Kafka, Redis and Elasticsearch to the diagram, and remove the Travel → Neo4j arrow.

## Already in good shape (show these in the audit)

- BCrypt passwords.
- Refresh token rotation with reuse detection in Redis.
- I saw no string-built queries (SQL injection) and no `innerHTML` use (XSS).
- 3-day cutoff for subscribing and cancelling, with seat locking.
- PayPal/card flow with idempotency keys, retry jobs and manager payouts (but see the cancellation refund bug in P1).

## Bonus (after P0 to P2)

PWA, multilingual support, one extra innovative feature.
