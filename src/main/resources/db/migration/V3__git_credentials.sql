-- Per-project Git credentials (username + encrypted personal access token)

ALTER TABLE projects ADD COLUMN git_username  VARCHAR(255);
ALTER TABLE projects ADD COLUMN git_token_enc TEXT;
