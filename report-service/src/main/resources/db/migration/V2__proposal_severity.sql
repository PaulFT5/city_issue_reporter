-- A dispatch proposal may also set the report's severity (LOW / MEDIUM / HIGH); NULL keeps the current one.
ALTER TABLE proposal ADD COLUMN severity VARCHAR(10);
