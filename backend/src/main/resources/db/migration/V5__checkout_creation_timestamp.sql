-- Track the age of a payment-method setup independently of account creation.
ALTER TABLE subscription ADD COLUMN IF NOT EXISTS provider_checkout_created_at TIMESTAMPTZ;
