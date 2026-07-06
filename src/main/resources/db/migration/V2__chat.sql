-- Persistent project chat

CREATE TABLE chat_messages (
    id         BIGSERIAL PRIMARY KEY,
    project_id BIGINT       NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    user_id    BIGINT       NOT NULL REFERENCES users (id),
    username   VARCHAR(60)  NOT NULL,
    text       VARCHAR(4000) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_chat_messages_project ON chat_messages (project_id, id);
