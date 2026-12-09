-- Отдельная непривилегированная роль для runtime-запросов.
-- Приложение подключается как `timeline` (суперпользователь, владелец схемы),
-- но перед запросами к decision/node/edge делает SET LOCAL ROLE app, чтобы
-- подчиняться RLS (суперпользователь обходит RLS). Привилегии на таблицы
-- выдаются здесь, чтобы `app` мог читать/писать данные.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'app') THEN
        CREATE ROLE app NOLOGIN;
    END IF;
END
$$;

GRANT SELECT, INSERT, UPDATE, DELETE ON users TO app;
GRANT SELECT, INSERT, UPDATE, DELETE ON decision TO app;
GRANT SELECT, INSERT, UPDATE, DELETE ON node TO app;
GRANT SELECT, INSERT, UPDATE, DELETE ON edge TO app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO app;
