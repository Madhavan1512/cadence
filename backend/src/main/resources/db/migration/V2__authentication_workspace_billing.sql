ALTER TABLE subscription DROP CONSTRAINT IF EXISTS subscription_status_check;
ALTER TABLE subscription ADD CONSTRAINT subscription_status_check
  CHECK (status IN ('PENDING_SETUP','TRIALING','EXPORT_GRACE','ACTIVE','PAST_DUE','FREE','CANCELLED'));

CREATE TABLE auth_token (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  token_hash CHAR(64) NOT NULL UNIQUE,
  purpose VARCHAR(30) NOT NULL CHECK (purpose IN ('EMAIL_VERIFY','PASSWORD_RESET')),
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_auth_token_user_purpose ON auth_token(user_id, purpose, expires_at);

CREATE TABLE workspace_document (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  owner_user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  section VARCHAR(40) NOT NULL CHECK (section IN ('profile','routines','goals','habits','lifemix','journal','settings','modules')),
  data JSONB NOT NULL DEFAULT '{}'::jsonb,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(owner_user_id, section)
);
CREATE INDEX idx_workspace_document_owner ON workspace_document(owner_user_id);

CREATE TABLE email_delivery_log (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipient_hash CHAR(64) NOT NULL,
  purpose VARCHAR(30) NOT NULL,
  delivered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  provider_message_id VARCHAR(180)
);

CREATE TABLE support_ticket_message (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  ticket_id UUID NOT NULL REFERENCES support_ticket(id) ON DELETE CASCADE,
  author_user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
  body TEXT NOT NULL CHECK (length(body) BETWEEN 1 AND 10000),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ticket_message_ticket ON support_ticket_message(ticket_id, created_at);

ALTER TABLE app_user ADD COLUMN IF NOT EXISTS last_upgrade_prompt_at TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS terms_accepted_at TIMESTAMPTZ;
ALTER TABLE app_user ADD COLUMN IF NOT EXISTS marketing_consent_at TIMESTAMPTZ;
CREATE UNIQUE INDEX IF NOT EXISTS idx_one_current_subscription_per_user
  ON subscription(user_id) WHERE status IN ('PENDING_SETUP','TRIALING','EXPORT_GRACE','ACTIVE','PAST_DUE');
