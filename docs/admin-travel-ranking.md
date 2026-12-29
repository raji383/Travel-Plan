# Admin travel ranking

The administrator endpoint `GET /api/travels/admin/rankings` returns eligible travels ordered by a composite ranking score. Draft and cancelled travels are omitted; published and archived travels are included.

## Formula

For each travel:

```text
subscriber score = confirmed subscribers / highest confirmed subscriber count across eligible travels
occupancy rate   = min(confirmed subscribers / capacity, 1)
ranking score    = 100 × (0.70 × subscriber score + 0.30 × occupancy rate)
```

Both components are between zero and one. If there are no confirmed subscribers across all eligible travels, subscriber scores and the overall scores are zero. The endpoint sorts by score descending, then confirmed subscribers descending, occupancy descending, and travel title alphabetically.

Only confirmed subscriptions count toward both components. Payment totals and feedback ratings are not part of this ranking; the admin dashboard displays payment and feedback metrics separately. This keeps this score reproducible from the Travel Service data and avoids treating payment attempts or cancelled subscriptions as performance.
