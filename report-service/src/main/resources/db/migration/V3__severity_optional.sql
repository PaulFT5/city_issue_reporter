-- Severity is set by triage (AI proposes, admin approves or changes it); a new report has none yet.
ALTER TABLE report ALTER COLUMN severity DROP NOT NULL;
