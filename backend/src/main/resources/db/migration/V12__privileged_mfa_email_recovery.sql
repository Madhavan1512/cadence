CREATE TABLE IF NOT EXISTS mfa_recovery_challenge (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  challenge_token_hash CHAR(64) NOT NULL,
  otp_hash VARCHAR(100) NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(user_id, challenge_token_hash)
);
CREATE INDEX IF NOT EXISTS idx_mfa_recovery_expiry ON mfa_recovery_challenge(expires_at) WHERE used_at IS NULL;
