ALTER TABLE subscription
  ALTER COLUMN quoted_currency TYPE VARCHAR(3)
  USING btrim(quoted_currency);

ALTER TABLE payment_event
  ALTER COLUMN currency TYPE VARCHAR(3)
  USING btrim(currency);
