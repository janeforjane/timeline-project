-- RLS: каждый пользователь видит только свои decision/node/edge.
-- FORCE ROW LEVEL SECURITY обязателен — иначе владелец таблицы (роль приложения)
-- обходит RLS и изоляция не работает.

ALTER TABLE decision ENABLE ROW LEVEL SECURITY;
ALTER TABLE decision FORCE ROW LEVEL SECURITY;
ALTER TABLE node ENABLE ROW LEVEL SECURITY;
ALTER TABLE node FORCE ROW LEVEL SECURITY;
ALTER TABLE edge ENABLE ROW LEVEL SECURITY;
ALTER TABLE edge FORCE ROW LEVEL SECURITY;

CREATE POLICY decision_isolation ON decision
    USING (user_id = current_setting('app.user_id', true)::bigint)
    WITH CHECK (user_id = current_setting('app.user_id', true)::bigint);

CREATE POLICY node_isolation ON node
    USING (decision_id IN (SELECT id FROM decision WHERE user_id = current_setting('app.user_id', true)::bigint))
    WITH CHECK (decision_id IN (SELECT id FROM decision WHERE user_id = current_setting('app.user_id', true)::bigint));

CREATE POLICY edge_isolation ON edge
    USING (decision_id IN (SELECT id FROM decision WHERE user_id = current_setting('app.user_id', true)::bigint))
    WITH CHECK (decision_id IN (SELECT id FROM decision WHERE user_id = current_setting('app.user_id', true)::bigint));
