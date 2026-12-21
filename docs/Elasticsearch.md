# Travel-Plan --- Elasticsearch Search & Autocomplete

> A visual guide to how Elasticsearch powers travel search and
> autocomplete in the Travel-Plan project.

## 1. Overview

Travel-Plan uses **PostgreSQL as the source of truth** and
**Elasticsearch as a search engine**.

PostgreSQL stores the application's authoritative travel and destination
data. Elasticsearch keeps a search-optimized representation of that data
so users can find travels and destinations quickly, including when their
search contains small spelling mistakes.

The implementation also includes a PostgreSQL fallback: if Elasticsearch
is unavailable, the application can still attempt a simpler search using
PostgreSQL.

``` mermaid
flowchart LR
    U[User] --> FE[Angular Frontend]
    FE --> GW[API Gateway]
    GW --> TS[Travel Service]
    TS --> ES[(Elasticsearch)]
    TS -. fallback .-> PG[(PostgreSQL)]
    PG -. source data .-> TS
```

## 2. Elasticsearch fundamentals

### What is an index?

An **index** is a named collection of documents in Elasticsearch. It is
conceptually similar to a table in a relational database, but it is
designed for search and analytics rather than relational transactions.

### What is a document?

A **document** is an individual JSON record stored inside an index. For
example, a travel document could look like this:

``` json
{
  "id": "travel-123",
  "title": "A week in Morocco",
  "description": "Explore Morocco's cities and landscapes.",
  "destinationCities": ["Rabat", "Marrakech"],
  "destinationCountries": ["Morocco"],
  "destinationIds": ["destination-1", "destination-2"]
}
```

``` mermaid
flowchart TB
    I["Elasticsearch index: travels"] --> D1["Document: travel-123"]
    I --> D2["Document: travel-456"]
    I --> D3["Document: travel-789"]
    D1 --> F1["id"]
    D1 --> F2["title"]
    D1 --> F3["destinationCities"]
    D1 --> F4["destinationCountries"]
```

**Remember:** an index contains documents; each document contains
fields.

## 3. Why use a `TravelDocument` instead of the JPA entity?

The application's JPA `Travel` entity is designed around PostgreSQL
persistence and domain relationships. The Elasticsearch `TravelDocument`
is a separate search model designed around the fields users need to
search.

This separation is useful because the search representation can be
denormalized and optimized without changing the relational data model.

``` mermaid
flowchart LR
    subgraph PostgreSQL
        T["Travel row"]
        D1["Destination row"]
        D2["Destination row"]
        T --> D1
        T --> D2
    end

    subgraph Elasticsearch
        TD["TravelDocument"]
        TD --> C["destinationCities"]
        TD --> CO["destinationCountries"]
        TD --> TI["destinationIds"]
    end

    PostgreSQL -->|"map / transform"| Elasticsearch
```

### Denormalization

In a relational database, destination information may be stored in
separate related rows. For search, Elasticsearch can store the relevant
city and country names directly in the travel document.

This is called **denormalization**.

Benefits: - Search can match travel titles, destination cities, and
destination countries in one document. - Search does not need to perform
relational joins at query time. - The document is shaped around the
search use case.

Trade-off: - The search document must be updated when relevant travel or
destination data changes. - Elasticsearch is therefore a derived index,
not the authoritative database.

## 4. How data gets into Elasticsearch

The intended indexing flow uses the **Outbox Pattern** to avoid losing
indexing work when Elasticsearch is temporarily unavailable.

At a high level:

1.  A travel change is committed to PostgreSQL.
2.  The same database transaction records an event in the outbox.
3.  A background worker reads pending outbox events.
4.  The worker loads the relevant travel and destination data.
5.  It maps the data into a `TravelDocument`.
6.  It indexes or updates the document in Elasticsearch.
7.  The event is marked as processed; failures can be retried according
    to the retry mechanism.

``` mermaid
sequenceDiagram
    participant API as Travel API
    participant DB as PostgreSQL
    participant OB as Outbox Worker
    participant ES as Elasticsearch

    API->>DB: Save travel + outbox event
    DB-->>API: Transaction committed
    OB->>DB: Claim pending event
    OB->>DB: Load travel and destinations
    DB-->>OB: Travel data
    OB->>OB: Map to TravelDocument
    OB->>ES: Index / update document
    ES-->>OB: Success
    OB->>DB: Mark event processed
```

### Why the Outbox Pattern matters

Without an outbox, the application could save a travel successfully in
PostgreSQL and then fail to update Elasticsearch. The two systems would
become inconsistent.

The outbox records the indexing work in the same transaction as the
business-data change. A worker can retry the work later if Elasticsearch
is temporarily unavailable.

### Eventual consistency

PostgreSQL and Elasticsearch are not updated as one distributed atomic
transaction. There can be a short delay between saving a travel and
seeing it in search.

This is called **eventual consistency**: if processing succeeds, the
search index eventually catches up with the source data.

## 5. How the search query works

The search service builds an Elasticsearch query across three fields:

-   `title`
-   `destinationCities`
-   `destinationCountries`

The query uses a Boolean `should` structure with
`minimum_should_match = 1`. This means a document can match if at least
one of the search clauses matches.

``` mermaid
flowchart TD
    Q["User query"] --> B["Build Boolean should query"]
    B --> T["Match title"]
    B --> C["Match destinationCities"]
    B --> CO["Match destinationCountries"]
    T --> M["At least one clause must match"]
    C --> M
    CO --> M
    M --> R["Return matching documents"]
```

A simplified representation of the query logic:

``` json
{
  "bool": {
    "should": [
      {
        "match": {
          "title": {
            "query": "Rabbt",
            "fuzziness": "AUTO"
          }
        }
      },
      {
        "match": {
          "destinationCities": {
            "query": "Rabbt",
            "fuzziness": "AUTO"
          }
        }
      },
      {
        "match": {
          "destinationCountries": {
            "query": "Rabbt",
            "fuzziness": "AUTO"
          }
        }
      }
    ],
    "minimum_should_match": 1
  }
}
```

> This JSON is an illustrative representation of the query structure,
> not necessarily a byte-for-byte copy of the application's generated
> request.

## 6. Fuzzy search

Fuzzy search helps users find results even when they make small spelling
mistakes.

For example:

  User enters   Possible matching text
  ------------- ------------------------
  `Eiusmood`    `Eiusmod`
  `Rabbt`       `Rabat`
  `Morocoo`     `Morocco`

Elasticsearch fuzzy matching is based on edit distance (the number of
character edits needed to transform one term into another). The edits
can include: - Inserting a character - Removing a character - Replacing
a character

The query uses:

``` json
"fuzziness": "AUTO"
```

`AUTO` lets Elasticsearch choose an edit-distance threshold based on the
length of the term. The exact behavior can depend on the Elasticsearch
version and query configuration.

**Important:** fuzzy matching is provided by the Elasticsearch search
path. The PostgreSQL fallback is simpler and should not be expected to
provide identical typo tolerance.

## 7. Autocomplete API

The suggestions endpoint is:

``` http
GET /api/travels/suggestions?q={query}
```

Each suggestion contains: - `id`: the identifier of the matching travel
or destination. - `title`: the text displayed to the user. - `type`:
either `TRAVEL` or `DESTINATION`.

Example response:

``` json
[
  {
    "id": "a431099a-0ebc-4997-a854-961038fd4e60",
    "title": "Eiusmod aliquam rem",
    "type": "TRAVEL"
  }
]
```

### Suggestions flow

``` mermaid
flowchart TD
    A["User types in search box"] --> B{"Query length >= 2?"}
    B -- No --> C["Return empty suggestions"]
    B -- Yes --> D["Search Elasticsearch"]
    D --> E{"Elasticsearch available?"}
    E -- Yes --> F["Map results to suggestion DTOs"]
    E -- No --> G["Use PostgreSQL fallback"]
    G --> F
    F --> H["Remove duplicates"]
    H --> I["Limit to 10 suggestions"]
    I --> J["Return JSON response"]
```

The current behavior includes: - A minimum query length of 2
characters. - A maximum of 10 suggestions. - Duplicate removal. -
Suggestions for both travels and destinations. - PostgreSQL fallback
when Elasticsearch search fails.

## 8. Search vs. autocomplete suggestions

These two use cases are related, but they are not the same.

  -----------------------------------------------------------------------
  Feature                 Full search             Autocomplete
                                                  suggestions
  ----------------------- ----------------------- -----------------------
  Goal                    Show matching travel    Help the user complete
                          results                 a query

  Output                  Travel results /        Small suggestion
                          summaries               objects

  Typical UI              Search results page     Dropdown under the
                                                  search field

  Data                    May include filters and `id`, `title`, `type`
                          pagination              

  Result count            Depends on pagination   Maximum 10 in this
                                                  implementation
  -----------------------------------------------------------------------

## 9. PostgreSQL fallback

If Elasticsearch is unavailable, the service can fall back to
PostgreSQL.

``` mermaid
flowchart TD
    Q["Incoming search request"] --> ES["Try Elasticsearch"]
    ES --> OK{"Search successful?"}
    OK -- Yes --> ER["Return Elasticsearch results"]
    OK -- No --> PG["Run PostgreSQL fallback"]
    PG --> PR["Return fallback results"]
```

Why keep the fallback? - Search can remain partially available during an
Elasticsearch outage. - The application still has access to the
authoritative data in PostgreSQL.

What is the limitation? - The fallback provides simpler matching. - It
does not guarantee the same fuzzy typo matching as Elasticsearch. -
Search behavior may therefore differ depending on which path handled the
request.

## 10. Manual verification

The feature was manually checked through the API.

  -----------------------------------------------------------------------
  Query                               Observed result
  ----------------------------------- -----------------------------------
  `Eiusmod`                           Returned the matching travel

  `Eiusmood`                          Returned the same travel,
                                      demonstrating fuzzy matching

  `E`                                 Returned an empty list because the
                                      query is shorter than 2 characters

  `Xyzqwerty`                         Returned an empty list
  -----------------------------------------------------------------------

Example matching result:

``` json
[
  {
    "id": "a431099a-0ebc-4997-a854-961038fd4e60",
    "title": "Eiusmod aliquam rem",
    "type": "TRAVEL"
  }
]
```

## 11. Automated tests

The `TravelSearchServiceTest` suite was run with:

``` bash
./mvnw -Dtest=TravelSearchServiceTest test
```

Observed result:

``` text
Tests run: 12
Failures: 0
Errors: 0
Skipped: 0

BUILD SUCCESS
```

The tests cover cases including: - Exact title suggestions. - Fuzzy
title matching. - Fuzzy city and country matching. - Blank and too-short
queries. - Queries with no matching results. - Combined title and
destination suggestions. - Duplicate removal. - Maximum result limit. -
PostgreSQL fallback when Elasticsearch fails. - Verification of the
constructed fuzzy query and its three search fields.

**Testing note:** Mockito-based unit tests verify the query being
constructed by the service. They do not, by themselves, prove that a
real Elasticsearch cluster executes that query correctly. The manual API
checks provide additional evidence from the running application.

## 12. Main concepts to remember

  -----------------------------------------------------------------------
  Concept                             Meaning in this project
  ----------------------------------- -----------------------------------
  Source of truth                     PostgreSQL stores the authoritative
                                      application data

  Index                               Elasticsearch collection containing
                                      searchable documents

  Document                            JSON representation of a travel in
                                      Elasticsearch

  `TravelDocument`                    Search-oriented model, separate
                                      from the JPA entity

  Denormalization                     Copying relevant destination names
                                      into the search document

  Outbox Pattern                      Persisting indexing events reliably
                                      in PostgreSQL

  Background worker                   Processes outbox events and updates
                                      Elasticsearch

  Eventual consistency                Search data may update shortly
                                      after PostgreSQL data

  Fuzzy search                        Allows small spelling mistakes

  Autocomplete                        Returns short suggestions while the
                                      user types

  Fallback                            Uses PostgreSQL if Elasticsearch
                                      search fails
  -----------------------------------------------------------------------

## 13. Questions you should be able to answer in a code review

```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}Why do we use Elasticsearch instead of searching only
with PostgreSQL?`</strong>`{=html}
```{=html}
</summary>
```
Elasticsearch is designed for full-text search. It supports relevance
scoring, analyzers, and fuzzy matching, which are useful for a travel
search experience. PostgreSQL remains the source of truth.
```{=html}
</details>
```
```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}Why do we have a separate
TravelDocument?`</strong>`{=html}
```{=html}
</summary>
```
The JPA entity models relational persistence. The Elasticsearch document
models the fields and structure needed for efficient search. Keeping
them separate avoids coupling the search schema to the database schema.
```{=html}
</details>
```
```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}Why denormalize destination names?`</strong>`{=html}
```{=html}
</summary>
```
It allows Elasticsearch to search a travel title, city, and country in
one document without performing relational joins at query time.
```{=html}
</details>
```
```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}What happens if Elasticsearch is
down?`</strong>`{=html}
```{=html}
</summary>
```
The search service attempts the PostgreSQL fallback. Basic search can
remain available, but fuzzy matching may be reduced.
```{=html}
</details>
```
```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}Can PostgreSQL and Elasticsearch become temporarily
inconsistent?`</strong>`{=html}
```{=html}
</summary>
```
Yes. The outbox worker processes indexing events asynchronously, so
there may be a delay before a database change appears in Elasticsearch.
This is eventual consistency.
```{=html}
</details>
```
```{=html}
<details>
```
```{=html}
<summary>
```
`<strong>`{=html}Do the 12 unit tests prove the live Elasticsearch
integration works?`</strong>`{=html}
```{=html}
</summary>
```
Not on their own. The unit tests verify service behavior and query
construction. A real-cluster integration test or a manual API test
against a running Elasticsearch instance provides additional
verification.
```{=html}
</details>
```

------------------------------------------------------------------------

## 14. Final architecture summary

``` mermaid
flowchart TB
    U["User"] --> UI["Angular UI"]
    UI --> GW["API Gateway"]
    GW --> S["Travel Service"]

    S --> DB[("PostgreSQL<br/>Source of truth")]
    S --> ES[("Elasticsearch<br/>Search index")]

    DB --> OB["Outbox events"]
    OB --> W["Background indexing worker"]
    W --> ES

    S --> FB["PostgreSQL fallback"]
    FB --> DB
```

**The key idea:** PostgreSQL owns the data; Elasticsearch makes that
data easier to search. The outbox worker keeps the search index updated,
fuzzy matching improves the user experience, and the PostgreSQL fallback
provides a simpler alternative when Elasticsearch is unavailable.
