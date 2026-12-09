CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    login VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE decision (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users (id),
    title VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE node (
    id BIGSERIAL PRIMARY KEY,
    decision_id BIGINT NOT NULL REFERENCES decision (id),
    parent_id BIGINT REFERENCES node (id),
    level INT NOT NULL,
    text VARCHAR NOT NULL,
    is_final BOOLEAN NOT NULL DEFAULT FALSE,
    final_summary VARCHAR
);

CREATE TABLE edge (
    id BIGSERIAL PRIMARY KEY,
    decision_id BIGINT NOT NULL REFERENCES decision (id),
    parent_node_id BIGINT NOT NULL REFERENCES node (id),
    child_node_id BIGINT NOT NULL REFERENCES node (id),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_decision_user ON decision (user_id);
CREATE INDEX idx_node_decision ON node (decision_id);
CREATE INDEX idx_edge_decision ON edge (decision_id);
