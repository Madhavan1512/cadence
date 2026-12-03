ALTER TABLE app_user ADD COLUMN IF NOT EXISTS phone_e164 VARCHAR(16);
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS phone_verified_at TIMESTAMPTZ;
ALTER TABLE mfa_recovery_challenge ADD COLUMN IF NOT EXISTS channel VARCHAR(16) NOT NULL DEFAULT 'EMAIL';
CREATE TABLE IF NOT EXISTS mfa_phone_verification (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  phone_e164 VARCHAR(16) NOT NULL,
  otp_hash VARCHAR(100) NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_mfa_phone_verification_pending ON mfa_phone_verification(user_id) WHERE used_at IS NULL;
