-- Clicks before this moment belong to an earlier link with the same alias and are not counted.
ALTER TABLE link_stats ADD COLUMN IF NOT EXISTS counted_since TIMESTAMP WITH TIME ZONE;

-- One row per link and UTC day that had clicks.
CREATE TABLE IF NOT EXISTS link_clicks_daily (
    short_code VARCHAR(32) NOT NULL,
    click_day  DATE        NOT NULL,
    clicks     BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_link_clicks_daily PRIMARY KEY (short_code, click_day)
);
