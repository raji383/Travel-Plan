# Project Review & Complete TODO List

> **Note:** This assessment is based on the actual `main` source files rather than the older `docs/TODO.md` (which was performed on the `rtoken` branch).

---

## 1. What Is Already Implemented?

Before listing missing work, it is important not to rebuild features that already exist.

| Specification | Current Implementation |
| :--- | :--- |
| Role-based authentication | Implemented |
| Admin / Manager / Traveler roles | Implemented |
| Travel CRUD and management | Implemented |
| Elasticsearch search | Implemented |
| Search autocomplete | Implemented |
| Travel filtering and sorting | Implemented |
| Neo4j recommendation infrastructure | Implemented |
| Recommendation frontend | Implemented |
| Travel history API and frontend | Implemented |
| Subscription management | Implemented |
| Three-day subscription cutoff | Implemented |
| Feedback and ratings | Implemented |
| PayPal payment integration | Implemented |
| Card payment option | Verify provider flow |
| Manager payout infrastructure | Implemented |
| Manager public profile | Implemented |
| Manager dashboard | Incomplete |
| Admin analytics dashboard | Missing |
| Reporting system | Missing |
| Comprehensive E2E testing | Missing |
| PWA | Bonus |
| Multilingual support | Bonus |

> For example, recommendations are already connected to the frontend through `RecommendationService`, and the recommendation engine uses travel attributes such as destinations, activities, transportation, prices, and duration. You should **improve the existing implementation** rather than create another recommendation system.

---

## 2. Complete TODO List

Organized by priority and implementation dependencies.

### P0 – Critical Issues

These should be addressed before considering the platform complete.

#### TODO 1 – Fix feedback access for completed travels (`Backend bug`)
- **Problem:** Your feedback implementation requires travelers to access their completed travels to submit reviews. However, in `backend/Travel/.../service/TravelService.java`, the `checkTravelAccess()` method blocks travelers from accessing travels that are no longer `PUBLISHED`. Your feedback service calls Travel Service to verify the travel before accepting feedback, creating a conflict when a travel becomes `ARCHIVED` after its end date.
- **What you should do:**
  - [ ] Allow a traveler to access an archived travel if they have a confirmed subscription to it.
  - [ ] Keep private drafts inaccessible to ordinary travelers.
  - [ ] Continue preventing feedback on cancelled travels.
  - [ ] Preserve ownership and authorization checks.
  - [ ] Add integration tests for archived travel feedback.
- **Acceptance criteria:**
  - [ ] Traveler who participated in a completed travel can access its details.
  - [ ] Traveler can submit feedback after completion.
  - [ ] Traveler cannot review a travel they never participated in.
  - [ ] Traveler cannot review a cancelled travel.
  - [ ] Other users cannot access private travel information.

#### TODO 2 – Secure production Eureka (`Security`)
- **Problem:** In `compose.prod.yaml`, Eureka currently publishes:
  ```yaml
  eureka:
    ports:
      - "8761:8761"
  ```
  This makes the service registry accessible through the host network.
- **What you should do:**
  - [ ] Remove the published Eureka port from production.
  - [ ] Keep Eureka accessible internally through the Docker network.
  - [ ] Keep the health check working inside the container.
  - [ ] Verify that external users cannot access the Eureka dashboard or registry API.
  - [ ] Review Elasticsearch: production currently configures `xpack.security.enabled: "false"`. Enable suitable authentication and network restrictions for Elasticsearch, and configure the search service accordingly.

---

### P1 – Missing Core Features

These are the most important functional gaps relative to the specification.

#### A. Reporting System

##### TODO 3 – Implement the Report entity and persistence (`Missing feature`)
The specification explicitly requires travelers to report managers or travelers. Reporting-related authorization privileges exist in the API Gateway, but there is no complete reporting implementation.
- **What you should do:**
  - [ ] Create a reporting feature, preferably as a dedicated microservice or a clearly separated module.
  - [ ] Create a `Report` entity containing:
    - `id`
    - `reporterId`
    - `reportedUserId` (nullable when reporting a travel)
    - `travelId` (nullable when reporting a user)
    - `reason`
    - `description`
    - `status` (`PENDING`, `UNDER_REVIEW`, `RESOLVED`, `REJECTED`)
    - `createdAt`
    - `updatedAt`
    - `reviewedBy`
    - `reviewedAt`
    - `adminResponse`
  - [ ] Add validation ensuring that a report targets either a user or a travel, according to the chosen report type.
- **Acceptance criteria:**
  - [ ] Report entity.
  - [ ] Database migration.
  - [ ] Repository.
  - [ ] Request and response DTOs.
  - [ ] Validation.
  - [ ] Unit tests.

##### TODO 4 – Implement traveler reporting APIs
- **What you should do:**
  - [ ] Implement endpoints such as:
    - `POST /api/reports`
    - `GET /api/reports/me`
    - `GET /api/reports/{id}`
  - [ ] Allow travelers to report a Travel Manager, another traveler, or a travel.
  - [ ] Allow travelers to view their submitted reports and the status of each report.
- **Important authorization rules:**
  - [ ] A traveler cannot report themselves.
  - [ ] A traveler cannot access another user's private reports.
  - [ ] Prevent duplicate or abusive submissions.
  - [ ] Validate that reported users and travels exist.

##### TODO 5 – Implement Admin report management
- **What you should do:**
  - [ ] Create an Admin report management interface.
  - [ ] Implement backend endpoints:
    - `GET /api/admin/reports`
    - `GET /api/admin/reports/{id}`
    - `PATCH /api/admin/reports/{id}/status`
  - [ ] Allow Admin to:
    - [ ] View all submitted reports.
    - [ ] Filter by status and report type.
    - [ ] View the reporter and reported entity.
    - [ ] Read the reason and description.
    - [ ] Review and investigate reports.
    - [ ] Resolve or reject reports.
    - [ ] Add an administrative response.
  - [ ] Add an audit trail recording who reviewed each report and when.

##### TODO 6 – Display report counts on the Manager public page
Your Manager public page already has public profile, manager statistics, average ratings, and feedback history, but the specification also requires report counts.
- **What you should do:**
  - [ ] Add a report count to the public manager profile response.
  - [ ] Integrate it with the reporting service.
  - [ ] Display the count on `manager-public-page`.
  - [ ] Define which reports count (e.g., submitted reports versus confirmed reports).
  - [ ] Do not expose private report descriptions or reporter identities.

#### B. Travel Manager Dashboard

##### TODO 7 – Complete Manager dashboard statistics (`Incomplete`)
Currently, `frontend/src/app/features/manager-dashboard/manager-dashboard.ts` mainly displays feedback and rating statistics. Your backend already has manager travel statistics, manager earnings, and payout infrastructure, but these are not combined into a complete Manager dashboard.
- **Target structure:**
  - Total earnings (`MAD —`)
  - Organized travels (`—`)
  - Total travelers (`—`)
  - Average rating (`— / 5`)
  - Additional sections: Monthly income chart, Earnings and payout status, Travel performance, Feedback overview, Recent subscriptions.
- **What you should do:**
  - [ ] Fetch statistics from Travel Service.
  - [ ] Fetch earnings from Payment Service.
  - [ ] Fetch feedback from Feedback Service.
  - [ ] Aggregate the data in the frontend or through a dedicated dashboard endpoint.
  - [ ] Add date-range filters.
  - [ ] Clearly distinguish pending, available, processing, and paid earnings.
  - [ ] Handle multiple currencies correctly.
- **Acceptance criteria:**
  - [ ] Income statistics.
  - [ ] Organized travel count.
  - [ ] Traveler count.
  - [ ] Monthly income.
  - [ ] Feedback statistics.
  - [ ] Earnings and payouts.
  - [ ] Loading, empty, and error states.

##### TODO 8 – Implement subscriber management UI (`Backend exists, UI missing`)
Your backend already supports retrieving subscriptions for a specific travel and cancelling subscriptions. The missing part is the Manager-facing interface.
- **What you should do:**
  - [ ] Inside the Manager travel management interface, add a subscribers section displaying:

| Information | Description |
| :--- | :--- |
| Traveler | Name and username |
| Email | Traveler email |
| Subscription date | When they subscribed |
| Status | Pending, confirmed, cancelled |
| Payment | Payment status where authorized |

  - [ ] Add an unsubscribe action.
- **Important rules:**
  - [ ] Only the owner of the travel or Admin can access its subscriber list.
  - [ ] Managers cannot view another manager's subscribers.
  - [ ] A manager should not be able to cancel a subscription after the travel has ended.
  - [ ] Respect the existing refund/payment-release workflow when cancelling confirmed subscriptions.

##### TODO 9 – Implement traveler profile access for Managers
- **What you should do:**
  - [ ] When a Manager opens a subscriber's profile, show permitted information:
    - [ ] Username and public profile information.
    - [ ] Relevant participation history.
    - [ ] Feedback submitted by that traveler, if appropriate.
    - [ ] Subscription information related to the Manager's travel.
  - [ ] Do not expose private payment details, authentication information, or unrelated personal data.
  - [ ] Implement a dedicated authorized API rather than giving Managers unrestricted access to the Admin user-management endpoint.

##### TODO 10 – Add travel performance analytics
- **What you should do:**
  - [ ] For every travel organized by a Manager, display:
    - [ ] Number of subscribers.
    - [ ] Number of confirmed participants.
    - [ ] Available seats.
    - [ ] Average rating.
    - [ ] Number of feedback entries.
    - [ ] Revenue generated.
    - [ ] Cancellation rate.
  - [ ] Add sorting and filtering to help Managers identify their best and worst performing travels.

#### C. Admin Dashboard

##### TODO 11 – Implement Admin overview and income reports (`Missing feature`)
- **What you should do:**
  - [ ] Create an Admin overview page displaying:
    - [ ] Total number of users, travelers, and managers.
    - [ ] Total travels and total confirmed subscriptions.
    - [ ] Total income and monthly income.
    - [ ] Cancelled travels and cancelled subscriptions.
  - [ ] Add monthly income charts for recent months.
  - [ ] Use Payment Service as the source of financial information.
  - [ ] **Important:** Distinguish gross payment volume, platform commission, refunds, and Manager net earnings. Do not calculate income by simply adding all payment records.

##### TODO 12 – Implement top-ranking travels
- **What you should do:**
  - [ ] Create an endpoint returning the best-performing travels using metrics such as:
    - Number of confirmed subscribers.
    - Revenue generated.
    - Average rating.
    - Number of feedback entries.
    - Occupancy rate.
  - [ ] Display the results in the Admin dashboard.
  - [ ] Define a ranking formula and document it so the results are explainable.

##### TODO 13 – Implement Manager ranking (`Missing feature`)
The specification explicitly requires Managers to be ranked based on their performance.
- **Suggested scoring model (not imposed by the specification):**
  $$Score = 0.4R + 0.35I + 0.25T$$
  Where:
  - $R$: normalized feedback rating.
  - $I$: normalized income.
  - $T$: normalized travel performance.
- **Considerations:**
  - Minimum feedback count.
  - Cancelled travels and refunds.
  - Number of completed travels and travelers served.
- **What you should do:**
  - [ ] Create an endpoint such as `GET /api/admin/managers/ranking` returning Manager information, average rating, number of reviews, total income, number of organized travels, performance score, and ranking position.
  - [ ] Display the results in a ranked Admin table.

##### TODO 14 – Implement detailed Admin travel history
- **What you should do:**
  - [ ] Create a dedicated historical view where Admin can inspect:
    - Published, archived, and cancelled travels.
    - Travel Manager information.
    - Subscription history.
    - Payment/refund status.
    - Feedback associated with each travel.
  - [ ] Add filters by Travel Manager, travel status, date range, destination, and revenue.
  - [ ] Keep the existing feedback administration page available, while connecting feedback with the corresponding travel in the historical view.

#### D. Traveler Experience

##### TODO 15 – Complete personal statistics (`Partially implemented`)
You already have `frontend/src/app/features/my-stats/my-stats.ts` retrieving past travel, cancellation, and payment statistics, but the specification also asks for report statistics.
- **What you should do:**
  - [ ] Extend the existing statistics page with:
    - Total completed travels.
    - Total cancellations.
    - Total submitted reports.
    - Pending reports.
    - Resolved reports.
    - Preferred payment method (calculated from actual successful payment history rather than the latest transaction).

##### TODO 16 – Verify recommendation personalization (`Implemented, needs improvement`)
Your recommendation engine currently calculates personalized scores in Java using travel attributes stored in Neo4j. The specification explicitly says recommendations should be provided via Neo4j.
- **What you should do:**
  - [ ] Introduce actual graph-based recommendation queries modeling relationships between travelers, travels, destinations, activities, transportation types, and feedback.
  - [ ] Use Neo4j traversal to identify similar travelers and similar travel preferences.
  - [ ] Retain your existing Java scoring service as a ranking layer while Neo4j performs graph-based candidate discovery.

```mermaid
flowchart LR
  TA[Traveler A] -->|PARTICIPATED_IN| T1[Travel 1]
  TB[Traveler B] -->|PARTICIPATED_IN| T1
  TB -->|PARTICIPATED_IN| T2[Travel 2]
  T1 -->|HAS_DESTINATION| D[Destination]
  T2 -->|HAS_DESTINATION| D
  T1 -->|HAS_ACTIVITY| A[Activity]
  T2 -->|HAS_ACTIVITY| A
```

- **Acceptance criteria:**
  - [ ] Recommendations differ between users with different histories.
  - [ ] Feedback influences recommendations.
  - [ ] At least three travel attributes influence recommendations.
  - [ ] Graph traversal contributes to recommendation logic.
  - [ ] Users do not receive already-booked or unavailable travels.
  - [ ] Cold-start users receive sensible recommendations.

---

### P1 – Search and Data Consistency

#### TODO 17 – Preserve Elasticsearch result ordering (`Implementation issue`)
In `TravelService.getTravelSummariesByIds()`, `travelRepository.findAllById(ids)` does not guarantee that the returned entities retain the ordering of the input IDs already sorted by Elasticsearch.
- **What you should do:**
  - [ ] Build a map of fetched travels by UUID.
  - [ ] Iterate over the original Elasticsearch ID list.
  - [ ] Reconstruct the response in the same order.
  - [ ] Add tests for date sorting and price sorting.

#### TODO 18 – Make Elasticsearch indexing reliable
Your current `SearchIndexingClient` makes synchronous HTTP calls from Travel Service.
- **What you should do:**
  - [ ] Review indexing for all travel-related changes (creation, update, publication, cancellation, archiving, and destination/activity/transportation/accommodation modifications).
  - [ ] Implement reliable asynchronous indexing through an outbox/Kafka workflow.
  - [ ] Add retry handling and dead-letter handling.
  - [ ] Implement a real reindex operation.
  - [ ] Ensure indexing failure does not unexpectedly roll back a valid travel modification.
  - [ ] Add recovery tests.

#### TODO 19 – Verify Elasticsearch index mappings and fallback behavior
- **What you should do:**
  - [ ] Verify that the travel index is created with the expected mappings.
  - [ ] Test `status`, `transportTypes`, date, and price filters against a fresh Elasticsearch instance.
  - [ ] Verify autocomplete and typo handling.
  - [ ] Implement or document a PostgreSQL fallback when Elasticsearch is unavailable.
  - [ ] Verify behavior when Elasticsearch is unavailable during travel creation or modification.

---

## 3. Security, Privacy, and Compliance

#### TODO 20 – Improve password and authentication protection
- [ ] Add login rate limiting.
- [ ] Enforce a strong password policy.
- [ ] Verify refresh-token rotation and reuse detection.
- [ ] Test account lockout or throttling behavior.
- [ ] Review authentication error messages.
- [ ] Review where access tokens are stored in the frontend (investigate the security implications of storing access tokens in `localStorage`).

#### TODO 21 – Complete GDPR/privacy requirements
- [ ] Privacy policy page.
- [ ] User consent management where applicable.
- [ ] Personal data export.
- [ ] Account self-deletion.
- [ ] Data retention policy.
- [ ] Personal data deletion or anonymization across microservices.
- [ ] Implement a user-deletion event and handle it in dependent services (deleting a user should not leave their travels published and payable without an explicit lifecycle policy).

#### TODO 22 – Secure internal communication
Your production setup already has HTTPS at the frontend and API Gateway, but internal microservice communication still uses HTTP in several places.
- [ ] Review service-to-service authentication.
- [ ] Review TLS between internal services where required.
- [ ] Review secret rotation and internal token handling.
- [ ] Review Elasticsearch authentication, Kafka security, and database credentials.
- [ ] Verify that secrets are never exposed through logs or API responses.

#### TODO 23 – Improve frontend security
- [ ] Review Content Security Policy (CSP) and HTTP Strict Transport Security (HSTS).
- [ ] Review XSS protection and CORS configuration.
- [ ] Review input validation and user-generated feedback content.
- [ ] Review sensitive information in browser storage.
- [ ] Test the application against relevant OWASP recommendations.

#### TODO 24 – Verify payment compliance
- [ ] Verify that raw card information is never stored.
- [ ] Use provider-hosted or tokenized card processing.
- [ ] Review webhook authenticity and idempotency.
- [ ] Verify refund handling and payment reconciliation.
- [ ] Protect provider credentials and document the payment data lifecycle.
- [ ] Ensure production PayPal credentials and `PAYMENTS_ENVIRONMENT: PRODUCTION` configuration are deliberately approved before real transactions.

---

## 4. Testing and Quality Assurance

#### TODO 25 – Add comprehensive E2E tests (`Incomplete`)
Currently, `frontend/e2e/stack-auth.test.mjs` is not sufficient to validate the full platform.
- **Traveler journey:**
  - [ ] Register/authenticate, search travels, use autocomplete, browse recommendations, view details.
  - [ ] Subscribe, complete PayPal payment, verify confirmation, cancel subscription, verify refund.
  - [ ] Submit feedback, submit a report, view personal statistics.
- **Travel Manager journey:**
  - [ ] Request Manager role, Admin approves request.
  - [ ] Create, edit, and publish travel.
  - [ ] View/manage subscribers, view earnings, view feedback.
- **Admin journey:**
  - [ ] Manage users, approve Manager requests, view all travels, view feedback.
  - [ ] Review reports, view Manager rankings, view financial reports.

#### TODO 26 – Add integration tests for microservices
- **Service pairs to test:**
  - [ ] Travel Service $\leftrightarrow$ Payment Service.
  - [ ] Travel Service $\leftrightarrow$ Search Service.
  - [ ] Travel Service $\leftrightarrow$ Recommendation Service.
  - [ ] Feedback Service $\leftrightarrow$ Travel Service.
  - [ ] Users Service $\leftrightarrow$ API Gateway.
- **Failure scenarios to verify (retry, recovery, consistency):**
  - [ ] Kafka, Neo4j, Elasticsearch, Payment provider, and Redis unavailable.

#### TODO 27 – Add subscription cutoff boundary tests
Test both subscription and traveler cancellation against the three-day cutoff boundary, as well as Admin and Manager cancellation permissions:

| Days Before Departure | Expected |
| :--- | :--- |
| 5 days | Allowed |
| 4 days | Allowed |
| 3 days | Allowed |
| 2 days | Rejected |
| 1 day | Rejected |
| Departure day | Rejected |

#### TODO 28 – Add performance and load testing
- [ ] Use k6 or JMeter to test travel search, autocomplete, recommendations, subscription creation, payment creation/confirmation, and feedback submission.
- [ ] Measure average response time, P95 response time, throughput, error rate, and database performance.
- [ ] Use 5 seconds as a maximum target for critical user journeys and stricter targets for normal API calls.

---

## 5. UI/UX Improvements

#### TODO 29 – Verify responsive layouts
- [ ] Test all role-specific pages at Mobile (`375px`), Tablet (`768px`), and Desktop (`1440px`).
- [ ] Pay attention to Admin dashboard tables, Manager dashboard charts, subscriber tables, travel details, search filters, payment forms, and feedback forms.
- [ ] Ensure tables have usable mobile layouts instead of simply overflowing horizontally.

#### TODO 30 – Complete accessibility
- [ ] Verify keyboard navigation and visible focus indicators.
- [ ] Verify accessible form labels, validation messages, and screen-reader descriptions.
- [ ] Verify semantic HTML, accessible dialogs, color contrast, and error/success announcements.

---

## 6. Bonus Features (Optional)

#### TODO 31 – Progressive Web App (PWA)
- [ ] Add Angular service worker support, web app manifest, and icons.
- [ ] Enable installation, implement appropriate offline caching, and test mobile performance.

#### TODO 32 – Multilingual support
- [ ] Add language switching (e.g., English, French, Arabic) and persist the preference.
- [ ] Translate navigation, dashboards, travel details, forms, validation messages, notifications, and errors.

#### TODO 33 – Add one innovative feature
- [ ] Example: **Travel Manager verification and trust score** combining completed travels, verified feedback, cancellation history, and report outcomes to help travelers evaluate Managers before subscribing.

---

## 7. Recommended Implementation Order

1. **Phase 1 – Fix existing bugs and security (`TODO 1–2, 17–19, 20–24`)**
   Fix archived travel feedback access, production exposure, search consistency, and security weaknesses.
2. **Phase 2 – Reporting system (`TODO 3–6`)**
   Build reporting backend, traveler interface, Admin review queue, and report counts.
3. **Phase 3 – Manager experience (`TODO 7–10`)**
   Complete statistics, earnings, subscriber management, and travel analytics.
4. **Phase 4 – Admin experience (`TODO 11–14`)**
   Implement income reports, top travels, Manager ranking, and detailed travel history.
5. **Phase 5 – Traveler experience and Neo4j (`TODO 15–16`)**
   Complete personal statistics and improve graph-based personalization.
6. **Phase 6 – Testing and quality (`TODO 25–28`)**
   Complete E2E, integration, boundary, and load testing.
7. **Phase 7 – UI and bonus features (`TODO 29–33`)**
   Accessibility, responsive verification, PWA, multilingual support, and innovation.

---

## 8. Assessment Summary

The project already has a substantial technical foundation (Spring Boot microservices, Angular, PostgreSQL, Neo4j, Elasticsearch, Kafka, Redis, PayPal, Docker, Jenkins, Ansible, Prometheus, Grafana, and Loki). The biggest gap is between infrastructure and completed user-facing functionality.

**Top 5 deliverables to prioritize:**
1. **Reporting system:** Complete missing business feature.
2. **Manager dashboard:** Connect existing earnings and travel statistics to a proper interface.
3. **Admin analytics:** Implement ranking, income reports, and top travels.
4. **Subscriber management:** Connect existing backend APIs to the Manager interface.
5. **Complete E2E testing:** Demonstrate that all three roles can complete their main journeys.

**Recommended next step:** Start with **Phase 1**, then implement the **reporting system** before Manager ranking, because Manager ranking and public report statistics depend on having reliable reporting data.