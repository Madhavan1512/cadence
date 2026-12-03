-- Preserve trial eligibility across downgrade/re-subscription cycles.
ALTER TABLE subscription ADD COLUMN IF NOT EXISTS trial_used_at TIMESTAMPTZ;
-- Backfill existing accounts that already entered a trial.
UPDATE subscription SET trial_used_at = COALESCE(trial_started_at, trial_ends_at)
WHERE trial_used_at IS NULL AND (trial_started_at IS NOT NULL OR trial_ends_at IS NOT NULL);
