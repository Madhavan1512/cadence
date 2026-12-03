-- Student pricing is restricted to adult, currently enrolled higher-education students.
-- Existing verification rows do not qualify automatically; external provider evidence must
-- populate both fields before checkout is allowed.
ALTER TABLE student_verification
  ADD COLUMN IF NOT EXISTS adult_18plus_verified_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS current_enrollment_verified_at TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_student_verification_eligible
  ON student_verification(user_id, verified_until DESC)
  WHERE status = 'VERIFIED'
    AND adult_18plus_verified_at IS NOT NULL
    AND current_enrollment_verified_at IS NOT NULL;
