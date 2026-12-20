-- V2: indexes for the scheduled purge (ExpiredDataPurger) so deleting expired
-- links and stale idempotency keys does not scan whole tables.
CREATE INDEX IF NOT EXISTS ix_links_expires_at ON links (expires_at);
CREATE INDEX IF NOT EXISTS ix_idempotency_keys_created_at ON idempotency_keys (created_at);
