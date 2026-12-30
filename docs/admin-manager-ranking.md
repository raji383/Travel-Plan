# Admin manager ranking

The Admin dashboard scores all users with the `TRAVEL_MANAGER` role and assigns positions by descending score. The score is from 0 to 100:

```text
Score = 100 × (0.40 × R + 0.35 × I + 0.25 × T)

R = average rating / 5, only when the manager has at least 3 reviews; otherwise 0
I = manager net income / highest manager net income in the selected currency
T = 0.50 × normalized completed travels
  + 0.30 × normalized travelers served
  + 0.20 × cancellation quality
cancellation quality = 1 - cancelled travels / organized travels
```

Normalized travel counts divide by the highest count among managers. If the highest count or income is zero, that component is zero. Income uses Payment Service manager earnings (`netAmount`) and excludes reversed earnings, so refunded earnings do not inflate the score. The dashboard shows income totals separately by currency while the selected currency controls the income score.

The minimum review threshold keeps very small samples from receiving a full rating contribution. Ties sort by review count, then manager name. Travel statistics come from the manager stats endpoint; ratings and earnings come from Feedback and Payment Service data loaded by the Admin dashboard.
