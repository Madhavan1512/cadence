ALTER TABLE auth_token
  ALTER COLUMN token_hash TYPE VARCHAR(64)
  USING btrim(token_hash);

ALTER TABLE mfa_login_challenge
  ALTER COLUMN token_hash TYPE VARCHAR(64)
  USING btrim(token_hash);

ALTER TABLE mfa_recovery_challenge
  ALTER COLUMN challenge_token_hash TYPE VARCHAR(64)
  USING btrim(challenge_token_hash);

ALTER TABLE user_device_session
  ALTER COLUMN device_token_hash TYPE VARCHAR(64)
  USING btrim(device_token_hash),
  ALTER COLUMN session_id_hash TYPE VARCHAR(64)
  USING btrim(session_id_hash);
