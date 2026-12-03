-- Tiered subscription catalogue. Legacy SKUs remain valid for grandfathered customers.
DO $$
DECLARE c RECORD;
BEGIN
  FOR c IN
    SELECT conname FROM pg_constraint
    WHERE conrelid = 'subscription'::regclass AND contype = 'c'
      AND pg_get_constraintdef(oid) ILIKE '%plan%'
  LOOP
    EXECUTE format('ALTER TABLE subscription DROP CONSTRAINT %I', c.conname);
  END LOOP;
END $$;

ALTER TABLE subscription
  ADD CONSTRAINT subscription_plan_check CHECK (plan IN (
    'FREE','MONTHLY','QUARTERLY','HALF_YEAR','ANNUAL','STUDENT',
    'ESSENTIAL_MONTHLY','ESSENTIAL_ANNUAL','PLUS_MONTHLY','PLUS_ANNUAL',
    'PRO_MONTHLY','PRO_ANNUAL','STUDENT_ESSENTIAL_ANNUAL'
  ));

ALTER TABLE subscription ADD COLUMN IF NOT EXISTS provider_plan_ref VARCHAR(180);
ALTER TABLE subscription ADD COLUMN IF NOT EXISTS quoted_amount_minor BIGINT;
ALTER TABLE subscription ADD COLUMN IF NOT EXISTS quoted_currency CHAR(3);
CREATE INDEX IF NOT EXISTS idx_subscription_plan_status ON subscription(plan,status);
