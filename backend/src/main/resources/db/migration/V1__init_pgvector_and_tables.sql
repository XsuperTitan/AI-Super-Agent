CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS chat_session (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS chat_message (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES chat_session(id) ON DELETE CASCADE,
    role VARCHAR(30) NOT NULL,
    content TEXT NOT NULL,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_chat_message_session_created
    ON chat_message(session_id, created_at);

CREATE TABLE IF NOT EXISTS hot_keyword (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interval_minutes INTEGER NOT NULL DEFAULT 360,
    sources JSONB NOT NULL DEFAULT '["web","hackernews","china"]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_hot_keyword_name
    ON hot_keyword(lower(name));

CREATE TABLE IF NOT EXISTS hot_collect_run (
    id UUID PRIMARY KEY,
    keyword_id UUID NOT NULL REFERENCES hot_keyword(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL,
    message TEXT NOT NULL DEFAULT '',
    items_collected INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_hot_collect_run_keyword_started
    ON hot_collect_run(keyword_id, started_at DESC);

CREATE TABLE IF NOT EXISTS hot_item (
    id UUID PRIMARY KEY,
    keyword_id UUID NOT NULL REFERENCES hot_keyword(id) ON DELETE CASCADE,
    source VARCHAR(80) NOT NULL,
    title TEXT NOT NULL,
    url TEXT NOT NULL,
    raw_content TEXT NOT NULL DEFAULT '',
    published_at TIMESTAMPTZ,
    collected_at TIMESTAMPTZ NOT NULL,
    relevance_score INTEGER NOT NULL DEFAULT 0,
    importance_score INTEGER NOT NULL DEFAULT 0,
    credibility_score INTEGER NOT NULL DEFAULT 0,
    summary TEXT NOT NULL DEFAULT '',
    reason TEXT NOT NULL DEFAULT ''
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_hot_item_keyword_url
    ON hot_item(keyword_id, url);

CREATE INDEX IF NOT EXISTS idx_hot_item_scores
    ON hot_item(keyword_id, importance_score DESC, relevance_score DESC, collected_at DESC);

CREATE TABLE IF NOT EXISTS report (
    id UUID PRIMARY KEY,
    title VARCHAR(240) NOT NULL,
    markdown TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS agent_run (
    id UUID PRIMARY KEY,
    session_id UUID REFERENCES chat_session(id) ON DELETE SET NULL,
    user_goal TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    steps JSONB NOT NULL DEFAULT '[]'::jsonb,
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS knowledge_chunk (
    id UUID PRIMARY KEY,
    title TEXT NOT NULL,
    content TEXT NOT NULL,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    embedding vector(1024),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_knowledge_chunk_embedding_hnsw
    ON knowledge_chunk USING hnsw (embedding vector_cosine_ops);

