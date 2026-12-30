# Travel-Plan: what is still missing

Checked on `main` at `b6a183d` (30 Dec 2026). Frontend tests pass (46 test files). Backend tests and the running app were **not** checked.

**Already done, don't rebuild** (`docs/TODO.md` is out of date on these): manager dashboard, travel analytics, subscriber list with unsubscribe, traveler profile for managers, admin overview and income, top travels, manager ranking, admin travel history, My stats (except reports), recommendations page, manager public page (except reports).

## 1. Reports: the one big missing feature

Put it in the Feedback service (it already has a database and checks the gateway secret).

- [ ] **Model:** `Report(id, reporterId, targetType: MANAGER | TRAVELER | TRAVEL, targetId, reason, description, status: PENDING | RESOLVED | REJECTED, createdAt, reviewedBy, reviewedAt, adminNote)`.
- [ ] **API:** `POST /api/reports`, `GET /api/reports/me`, `GET /api/reports/admin?status=`, `PATCH /api/reports/admin/{id}`.
- [ ] **Rules:** reporter id comes from the logged-in user. No self-reports. The target must exist. Only one `PENDING` report per reporter and target.
- [ ] **Gateway:** route `/api/reports/**`. `REPORT_CREATE` exists; add an admin-only privilege for the `/admin` paths.
- [ ] **UI:** report button on travel details, manager page and subscriber profile; admin "Reports" tab with resolve and reject.
- [ ] **Reporting a traveler:** travelers can't see each other today. Simplest choice: show first names of co-participants on a completed travel.
- [ ] **Connect:** report count on the manager page, real numbers in My stats (they say "Unavailable"), and a penalty in the manager ranking. Count only `RESOLVED` reports publicly and in the ranking.

## 2. Bugs

- [ ] **Travelers can't open or review a finished travel** (403 once it is `ARCHIVED`). In `TravelService`, inject `SubscriptionRepository` and add before the last check in `checkTravelAccess`:
  ```java
  if (travel.getStatus() == TravelStatus.ARCHIVED
          && subscriptionRepository.findByTravel_IdAndTravelerIdAndStatus(
                  travel.getId(), userId, SubscriptionStatus.CONFIRMED).isPresent()) {
      return;
  }
  ```
  Add a test: participant allowed, stranger rejected.
- [ ] **Price/date sort is lost.** In `getTravelSummariesByIds`, map the `findAllById` result by id, then rebuild the list in the order of `ids`.
- [ ] **No Elasticsearch mapping.** At search-service startup, if the index is missing, call `elasticsearchOperations.indexOps(TravelDocument.class).createWithMapping()`. An index that already has a wrong mapping must be deleted and reindexed.
- [ ] **Search gets stale.** Only `TravelService` updates the index. Do the same after destination, activity, accommodation and transportation changes.
- [ ] **Reindex does nothing.** Have Travel loop over all travels and send each to the index endpoint.
- [ ] **Search down means travel writes fail.** Index after commit through an outbox job with retries, like the payment release outbox.
- [ ] **Deleting a user only deletes the row.** Users calls a Travel cleanup endpoint first (block if a travel is in progress, cancel upcoming ones so they are refunded, delete drafts), then anonymizes the account. Keep `paypalEmail` until earnings are paid.

## 3. Role gaps

- [ ] **Recommendations are `TRAVELER` only.** Add `TRAVEL_MANAGER` and `ADMIN` to the route guard and the sidebar entry, then test the API with both.
- [ ] **Admin can't open manager stats or manager feedback.** Add `ADMIN` to those routes, or be ready to show that the admin pages cover them.

## 4. Audit points

- [ ] **Neo4j:** add a real traversal for candidates (travelers who joined my travels also joined X; shared destinations or activities). Keep the Java scoring for ranking.
- [ ] **E2E:** only login is covered. Add one journey per role and a Jenkins stage for it.
- [ ] **SonarQube stages are commented out** in the Jenkinsfile. Turn them back on.
- [ ] **PayPal:** `compose.prod.yaml` is set to `PRODUCTION`. Use sandbox for the demo.
- [ ] **Security:** enable the password `@Pattern`, add login rate limiting, add CSP and HSTS in Nginx, enable Elasticsearch security. Be ready to explain `proxy_ssl_verify off`.
- [ ] **GDPR:** privacy page, consent, data export, account self-deletion.
- [ ] **Speed:** admin statistics and history make one request per travel (and per manager), and some failures show as zero. Add aggregate endpoints, then load test for the 5 s limit.
- [ ] **Fallback:** add the PostgreSQL search fallback, or remove that claim from `docs/development.md`.
- [ ] **UI:** check phone, tablet and keyboard navigation on every page.

## Order

1. Feedback 403 and search sort/mapping (small, visible in the demo)
2. Reports
3. User deletion and role gaps
4. Neo4j, E2E, SonarQube
5. Security, GDPR, load test

## Bonus

PWA, multilingual support, one innovative feature. None of the first two are set up.

*Eureka's public port is left out on purpose, as you asked.*
