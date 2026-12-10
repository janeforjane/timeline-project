# Phase 3: Персистентность и авторизация (RLS) — Discussion Log

**Gathered:** 2026-12-09

> Лог обсуждения для аудита. Не потребляется downstream-агентами (researcher/planner/executor).
> Решения даны пользователем заранее (ДЗ#15) — интерактивного опроса не было.

## Источники решений

- Задание ДЗ#15 (контекст сессии): схема 4 таблиц, JWT HS256, RLS, CRUD, бизнес-сценарий, негативные RLS-тесты, стек.
- `.planning/REQUIREMENTS.md` (PERS-01/02, AUTH-01/02), `.planning/ROADMAP.md` (Phase 3), `.planning/PROJECT.md`.

## Решения (D-01..D-13)

| ID | Решение |
|----|---------|
| D-01 | Схема 4 таблиц: users / decision / node / edge (+FK) |
| D-02 | PostgreSQL 16 (Docker, база `timeline`) + Flyway + Spring Data JDBC + postgresql |
| D-03 | JWT HS256 (секрет env, короткий expiry, stateless); Spring Security + jjwt |
| D-04 | POST /api/register (BCrypt → JWT), POST /api/login (→ JWT); permitAll |
| D-05 | JwtFilter: Bearer → user_id → SecurityContext + SET app.user_id |
| D-06 | /api/** (кроме register/login/health) требует JWT; без токена → 401 |
| D-07 | RLS-политики на decision/node/edge по current_setting('app.user_id') |
| D-08 | 2 засеянных юзера (Flyway) для негативных RLS-тестов |
| D-09 | POST/GET/GET{id} /api/decisions (сохранить/история/загрузить) |
| D-10 | Сохранение атомарное (decision+nodes+edges+primary-путь) |
| D-11 | Бизнес-сценарий TDD: register → login → calculate → save → reopen |
| D-12 | Негативные RLS-тесты: юзер B не видит решения A |
| D-13 | Без LLM-слоя/раскладки дерева; секреты из env, не в репо |

## the agent's Discretion (зафиксировано по факту)

- Механизм проброса RLS-контекста: `SET LOCAL ROLE app` + `SET LOCAL app.user_id` через `ConnectionCallback` (суперпользователь обходил бы RLS).
- `current_setting('app.user_id', true)` (fail-closed вместо ошибки).
- Разбиение Flyway: V1 schema / V2 seed / V3 rls / V4 app-role.
- Env-имена: `JWT_SECRET`, `JWT_EXPIRY`, `DB_URL`/`DB_USER`/`DB_PASSWORD`.

## Deferred

- UI истории/карты (MAP/HIST) — Фаза 4; refresh/logout-blacklist/роли — вне scope; шифрование колонок — не требуется.
