## Connect to the local payment database:

```bash
docker compose -f compose.dev.yaml exec postgres psql -U payment_user -d payment_dbu
```

### Find the earning and note its current travel_end_date:

```bash
SELECT id, payment_id, manager_id, net_amount, currency, travel_end_date, status
FROM manager_earning
WHERE manager_id = 'b2d924a3-724c-42e7-99a9-21fdb4ad2c11'
ORDER BY created_at DESC;
```

## Make just that pending earning eligible:

```bash
UPDATE manager_earning
SET travel_end_date = CURRENT_DATE - 1
WHERE id = 'f1e7a5a9-8c19-4e56-a2b9-e2f35902fb3a'
  AND status = 'PENDING';
```

## Run this as an admin

```bash
POST https://localhost:8443/api/payments/payouts/run
```
