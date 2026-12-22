-- The key is reserved before the link exists. link_id says which link it reserves (a later link
-- may reuse the same alias); request_hash detects a key reused for a different request.
-- NULL in rows written before this migration.
ALTER TABLE idempotency_keys ADD COLUMN IF NOT EXISTS link_id BIGINT;
ALTER TABLE idempotency_keys ADD COLUMN IF NOT EXISTS request_hash VARCHAR(64);
