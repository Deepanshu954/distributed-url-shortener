-- Lets LedgerPurger delete old dedup records with an index range scan.
CREATE INDEX IF NOT EXISTS ix_raw_click_events_created_at ON raw_click_events (created_at);
CREATE INDEX IF NOT EXISTS ix_raw_link_events_created_at ON raw_link_events (created_at);
