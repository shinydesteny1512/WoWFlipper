CREATE INDEX ix_daily_price_history_realm_day
    ON daily_price_history (realm_id, price_day, item_key) INCLUDE (min_price_copper);
