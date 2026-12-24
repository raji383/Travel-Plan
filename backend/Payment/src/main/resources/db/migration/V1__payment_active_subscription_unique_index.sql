-- A subscription may have at most one payment that is still being processed,
-- or one that has already succeeded. Failed, cancelled, and refunded attempts
-- remain in the history and do not block a new attempt.
CREATE UNIQUE INDEX IF NOT EXISTS uq_payment_active_per_subscription
    ON payments (subscription_id)
    WHERE status IN ('CREATED', 'PROCESSING', 'SUCCEEDED');
