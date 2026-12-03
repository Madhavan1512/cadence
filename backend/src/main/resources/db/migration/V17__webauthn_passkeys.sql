CREATE TABLE IF NOT EXISTS user_entities (
  id VARCHAR(1000) NOT NULL PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  display_name VARCHAR(200)
);
CREATE INDEX IF NOT EXISTS idx_user_entities_name ON user_entities(name);

CREATE TABLE IF NOT EXISTS user_credentials (
  credential_id VARCHAR(1000) NOT NULL PRIMARY KEY,
  user_entity_user_id VARCHAR(1000) NOT NULL REFERENCES user_entities(id) ON DELETE CASCADE,
  public_key BYTEA NOT NULL,
  signature_count BIGINT,
  uv_initialized BOOLEAN,
  backup_eligible BOOLEAN NOT NULL,
  authenticator_transports VARCHAR(1000),
  public_key_credential_type VARCHAR(100),
  backup_state BOOLEAN NOT NULL,
  attestation_object BYTEA,
  attestation_client_data_json BYTEA,
  created TIMESTAMP,
  last_used TIMESTAMP,
  label VARCHAR(1000) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_user_credentials_user_entity ON user_credentials(user_entity_user_id);

CREATE TABLE IF NOT EXISTS passkey_challenge (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES app_user(id) ON DELETE CASCADE,
  challenge_type VARCHAR(16) NOT NULL CHECK (challenge_type IN ('REG', 'AUTH')),
  token_hash CHAR(64) NOT NULL UNIQUE,
  options_json TEXT NOT NULL,
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_passkey_challenge_expiry ON passkey_challenge(expires_at) WHERE used_at IS NULL;
