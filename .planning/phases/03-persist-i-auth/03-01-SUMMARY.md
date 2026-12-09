---
phase: 03-persist-i-auth
plan: 01
subsystem: api
tags: [postgres, flyway, jwt, rls, spring-security, spring-data-jdbc]

requires:
  - phase: 01
    provides: [DecisionService.generateBranches, Branch/DecisionResponse DTO, LlmClient]
provides:
  - PostgreSQL 16 + Flyway-миграции (users/decision/node/edge + seed + RLS)
  - JWT-авторизация (HS256, register/login + JwtFilter)
  - Row-level security через SET LOCAL ROLE app + app.user_id
  - CRUD /api/decisions (сохранение/история/загрузка дерева)
affects: [персистентность, авторизация]

actuals:
  tokens: 24000
  tasks: 6
  commits: 5

tech-stack:
  added: [spring-boot-starter-security, spring-boot-starter-data-jdbc, jjwt 0.12.6, flyway-core, flyway-database-postgresql, postgresql]
  patterns: [SET LOCAL ROLE app + SET LOCAL app.user_id для RLS, @ConfigurationPropertiesScan + record]

key-files:
  created: [security/*, repository/*, AuthController, DecisionCrudController, DecisionPersistenceService, db/migration/*, docker-compose.yml]
  modified: [application.yml, application-test.yml, static/app.js, pom.xml]

key-decisions:
  - "RLS-изоляция через отдельную роль `app` (непривилегированную) + SET LOCAL ROLE app — суперпользователь обходит RLS"
  - "Проброс user_id через SET LOCAL app.user_id в транзакции (ConnectionCallback)"

patterns-established:
  - "Pattern: applyRlsContext = SET LOCAL ROLE app + SET LOCAL app.user_id перед запросом"

requirements-completed: [PERS-01, PERS-02, AUTH-01, AUTH-02]

coverage:
  - id: D1
    description: "Регистрация/вход через JWT; /api/** без токена → 401"
    requirement: AUTH-01
    verification:
      - kind: unit
        ref: "AuthControllerTest#should_return_token_when_registered"
        status: pass
    human_judgment: false
  - id: D2
    description: "Дерево сохраняется и переоткрывается (POST/GET /api/decisions)"
    requirement: PERS-01
    verification:
      - kind: integration
        ref: "BusinessFlowIntegrationTest#should_register_login_calculate_save_and_reopen_when_full_flow"
        status: pass
    human_judgment: false
  - id: D3
    description: "Юзер B не видит решения юзера A (RLS на уровне БД)"
    requirement: AUTH-02
    verification:
      - kind: integration
        ref: "RlsIsolationIntegrationTest#should_not_see_foreign_decision_when_user_b"
        status: pass
    human_judgment: false

duration: 90min
completed: 2026-12-09
status: complete
---

# Phase 3: Персистентность и авторизация (RLS) — Plan 01 Summary

**PostgreSQL + Flyway + JWT-авторизация + row-level security + CRUD /api/decisions.**

## Performance
- **Tasks:** 6
- **Tests:** 24 (все зелёные)

## Accomplishments
- 4 таблицы (users/decision/node/edge) + seed 2 юзеров + RLS-политики (V1-V4)
- JWT HS256: register/login + JwtFilter (Bearer → user_id → SET LOCAL)
- RLS через `SET LOCAL ROLE app` + `SET LOCAL app.user_id` (суперпользователь обходит RLS)
- CRUD /api/decisions: атомарное сохранение дерева + primary-путь, история, загрузка

## Task Commits
1. `chore(03)` — deps + docker-compose + миграции
2. `feat(03)` — JWT auth (security + register/login)
3. `feat(03)` — persistence + CRUD
4. `feat(03)` — frontend token + тесты (auth/business/RLS) + обновление существующих
5. `docs` — планировочные артефакты

## Deviations from Plan
- Testcontainers → локальный PostgreSQL (docker-compose): Docker 29.1.3 требует API >= 1.44, а testcontainers слал 1.32.

## Issues Encountered
- Суперпользователь (`timeline`) обходил RLS — пришлось ввести непривилегированную роль `app` + `SET LOCAL ROLE app`.
- `current_setting('app.user_id')` без `missing_ok` бросает «unrecognized configuration parameter» — исправлено на `current_setting('app.user_id', true)`.

## User Setup Required
- `docker compose up -d` (PostgreSQL 16, база `timeline` + тестовая `timeline_test`).
- `.env`: `JWT_SECRET` (>=32 байта), `DB_URL`/`DB_USER`/`DB_PASSWORD` для прод-профиля.

## Next Phase Readiness
- Фаза 4 (Карта линии + история) готова к планированию; CRUD-эндпоинты истории уже есть.

---
*Phase: 03-persist-i-auth*
*Completed: 2026-12-09*
