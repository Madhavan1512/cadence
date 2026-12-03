ALTER TABLE workspace ADD COLUMN IF NOT EXISTS is_default BOOLEAN NOT NULL DEFAULT false;

-- Every existing account receives exactly one default workspace. Legacy documents
-- are copied into this workspace so deployment does not strand existing data.
INSERT INTO workspace(owner_user_id, name, preferences, is_default)
SELECT u.id, 'My workspace', '{}'::jsonb, true
FROM app_user u
WHERE NOT EXISTS (SELECT 1 FROM workspace w WHERE w.owner_user_id=u.id);

WITH ranked AS (
  SELECT id, owner_user_id,
         row_number() OVER (PARTITION BY owner_user_id ORDER BY created_at, id) AS rn
  FROM workspace
)
UPDATE workspace w SET is_default=(ranked.rn=1)
FROM ranked WHERE ranked.id=w.id;
CREATE UNIQUE INDEX IF NOT EXISTS uq_workspace_default_per_owner
  ON workspace(owner_user_id) WHERE is_default=true;

CREATE TABLE IF NOT EXISTS workspace_section_document (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  workspace_id UUID NOT NULL REFERENCES workspace(id) ON DELETE CASCADE,
  section VARCHAR(40) NOT NULL CHECK (section IN ('profile','routines','goals','habits','lifemix','journal','settings','modules')),
  data JSONB NOT NULL DEFAULT '{}'::jsonb,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(workspace_id, section)
);
CREATE INDEX IF NOT EXISTS idx_workspace_section_workspace ON workspace_section_document(workspace_id);

INSERT INTO workspace_section_document(workspace_id, section, data, updated_at)
SELECT w.id, d.section, d.data, d.updated_at
FROM workspace_document d
JOIN workspace w ON w.owner_user_id=d.owner_user_id AND w.is_default=true
ON CONFLICT(workspace_id, section) DO NOTHING;

CREATE TABLE IF NOT EXISTS student_verification (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  provider VARCHAR(30) NOT NULL CHECK (provider IN ('SHEERID','DIGILOCKER_NAD','MANUAL_REVIEW')),
  provider_reference VARCHAR(180),
  country_code CHAR(2),
  institution_name VARCHAR(240),
  status VARCHAR(24) NOT NULL CHECK (status IN ('PENDING','VERIFIED','REJECTED','EXPIRED','REVIEW_REQUIRED')),
  verified_until TIMESTAMPTZ,
  consent_recorded_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_student_verification_user ON student_verification(user_id, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS uq_student_verification_provider_ref
  ON student_verification(provider, provider_reference) WHERE provider_reference IS NOT NULL;

CREATE TABLE IF NOT EXISTS user_device_session (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  device_token_hash CHAR(64) NOT NULL,
  session_id_hash CHAR(64) NOT NULL,
  device_label VARCHAR(160) NOT NULL DEFAULT 'Browser device',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ,
  UNIQUE(user_id, device_token_hash)
);
CREATE INDEX IF NOT EXISTS idx_user_device_active ON user_device_session(user_id, expires_at) WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_user_device_session_hash ON user_device_session(session_id_hash) WHERE revoked_at IS NULL;
