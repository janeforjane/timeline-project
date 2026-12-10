# Phase 3: Персистентность и авторизация (RLS) — Research

**Researched:** 2026-12-09
**Domain:** PostgreSQL-персистентность дерева решений + JWT-авторизация + row-level security (backend, Spring Boot 3.3.5 / Java 17)
**Confidence:** HIGH — источник истины — локальные файлы (реализация Фазы 3 уже выполнена и зелёная; research фиксирует «что исследовали и что выбрали», а не предлагает новое).

<user_constraints>
## User Constraints (from 03-CONTEXT.md)

### Locked Decisions

- **D-01:** 4 таблицы: `users(id, login, password_hash)`, `decision(id, user_id, title, created_at)`, `node(id, decision_id, parent_id, level, text, is_final, final_summary)`, `edge(id, decision_id, parent_node_id, child_node_id, is_primary)`. FK: `decision.user_id → users.id`, `node.decision_id → decision.id`, `node.parent_id → node.id`, `edge.decision_id → decision.id`, `edge.parent_node_id/child_node_id → node.id`.
- **D-02:** PostgreSQL 16 (Docker), база `timeline`; Flyway-миграции; стек персистентности — Spring Data JDBC + `org.postgresql:postgresql` + Flyway.
- **D-03:** JWT HS256, секрет из env, короткий `expiry`, stateless (без сессий/кук). Стек — Spring Security + jjwt (`io.jsonwebtoken:jjwt`).
- **D-04:** `POST /api/register` (пароль хэшируется BCrypt, возвращает JWT), `POST /api/login` (возвращает JWT). Оба — `permitAll`.
- **D-05:** `JwtFilter` (OncePerRequestFilter) читает `Authorization: Bearer` → валидирует подпись/expiry → `user_id` в SecurityContext + устанавливает `SET app.user_id` на запрос (для RLS).
- **D-06:** Прочие `/api/**` (кроме register/login/health) требуют валидный JWT; без токена → 401.
- **D-07:** PostgreSQL-политики на `decision`/`node`/`edge` по `current_setting('app.user_id')`. Механизм проброса `app.user_id` — на усмотрение агента (обязательное требование — изоляция на чтение И запись).
- **D-08:** 2 засеянных пользователя (Flyway) для негативных RLS-тестов.
- **D-09:** `POST /api/decisions` (сохранить дерево + primary-путь), `GET /api/decisions` (история), `GET /api/decisions/{id}` (загрузить дерево).
- **D-10:** Сохранение атомарное (decision + nodes + edges в одной транзакции); дерево восстанавливается из `node`/`edge` (PERS-02).
- **D-11:** Бизнес-сценарий (TDD): регистрация → вход → расчёт → сохранить → переоткрыть.
- **D-12:** Негативные RLS-тесты: юзер B не видит `decision`/`node`/`edge` юзера A.
- **D-13:** Не менять LLM-слой (Фаза 1) и раскладку дерева (Фаза 2); CRUD — только бэкенд; секреты (`JWT_SECRET`, пароль БД) — из env, не в репо, не логируются.

### the agent's Discretion
- Имена env-переменных (`JWT_SECRET`, `JWT_EXPIRY`, `DB_URL`/`DB_USER`/`DB_PASSWORD`) — фиксирует агент.
- Механизм проброса `app.user_id` (транзакционный `SET LOCAL` vs обёртка `DataSource`) — выбор агента.
- Разбиение Flyway-миграций (`V1__schema`, `V2__seed`, `V3__rls`, `V4__app_role`) — выбор агента.

### Deferred Ideas (OUT OF SCOPE)
- UI истории/карты (MAP/HIST) — Фаза 4; refresh-токены/logout/blacklist/роли — вне scope; шифрование колонок — не требуется.
</user_constraints>

## Project Constraints (from AGENTS.md)

- Стек: Java 17 / Spring Boot 3.3.5 / Maven / PostgreSQL; слои `controller → service → repository` (LLM — только через `service → llm`).
- Только SLF4J (без `System.out`); тесты JUnit 5 `should_..._when_...`; перед коммитом `mvn test` + `mvn checkstyle:check` зелёные; checkstyle+spotless.
- Секреты в `.env`/`application-local.yml` (gitignored, агентом не читаются).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| PERS-01 | Данные в PostgreSQL (таблицы `decision`, `node`, `edge`) | D-01/D-02: 4 таблицы (плюс `users`) через Flyway V1; Spring Data JDBC-репозитории. |
| PERS-02 | Дерево и карта восстанавливаются после перезагрузки | D-09/D-10: `DecisionPersistenceService.load` собирает дерево из `node` (по `parent_id`) + `edge`; `BusinessFlowIntegrationTest` доказывает save→reopen. |
| AUTH-01 | Регистрация/вход через JWT (HS256, stateless) | D-03/D-04/D-05/D-06: `AuthController` (register/login) + `JwtService` (jjwt 0.12.6) + `JwtFilter` + `SecurityConfig` (stateless, `/api/**` authenticated). |
| AUTH-02 | RLS — каждый видит только свои решения | D-07/D-08/D-12: `FORCE ROW LEVEL SECURITY` + политики `*_isolation` по `current_setting('app.user_id', true)`; `RlsIsolationIntegrationTest` доказывает изоляцию. |
</phase_requirements>

## Summary

Фаза 3 делает приложение многопользовательским: персистентность (PostgreSQL 16 + Flyway + Spring Data JDBC) и авторизация (JWT HS256 через Spring Security + jjwt) с row-level security. Ключевой нетривиальный момент — **RLS при подключении суперпользователем**: postgres-образ создаёт `timeline` bootstrap-суперпользователем, который обходит RLS даже с `FORCE ROW LEVEL SECURITY`. Решение — непривилегированная роль `app` (`V4`) + `SET LOCAL ROLE app` + `SET LOCAL app.user_id` в транзакции перед запросом (D-07).

**Primary recommendation (уже реализовано):** единый datasource-пользователь `timeline` (владелец схемы, Flyway), runtime-запросы переключаются на `app` через `SET LOCAL ROLE` — RLS применяется и на чтение, и на запись; `current_setting('app.user_id', true)` делает политики fail-closed (GUC не установлен → NULL → строки не видны).

## Architectural Responsibility Map

| Capability | Primary Tier | Rationale |
|------------|-------------|-----------|
| Хранение/изоляция данных | PostgreSQL (RLS) | Политики `*_isolation` на decision/node/edge; `users` без RLS (для login/register). |
| JWT выпуск/валидация | Backend (`security/`) | `JwtService` (jjwt HS256), `JwtFilter` (Bearer → user_id). |
| Проброс RLS-контекста | Backend (`service/`) | `DecisionPersistenceService.applyRlsContext` = `SET LOCAL ROLE app` + `SET LOCAL app.user_id` (ConnectionCallback). |
| CRUD дерева | Backend (`service/` + `repository/`) | Spring Data JDBC: `DecisionRepository`/`NodeRepository`/`EdgeRepository`. |
| HTTP-слой | Backend (`controller/`) | `AuthController`, `DecisionCrudController`; валидация blank → 400. |
| Фронт-гейт | Browser (`static/app.js`) | `apiFetch` добавляет Bearer; 401 → очистка токена → экран входа. |

## Standard Stack

| Компонент | Версия | Роль |
|-----------|--------|------|
| Spring Boot | 3.3.5 | Рантайм (`pom.xml`) |
| Spring Security | (managed) | Auth + filter chain + BCrypt |
| jjwt | 0.12.6 | HS256 JWT (`pom.xml`) |
| Spring Data JDBC | (managed) | Репозитории |
| Flyway | 10.10.0 (managed) | Миграции V1–V4 |
| PostgreSQL driver | (managed) | JDBC |
| JUnit 5 / Mockito / Playwright | (managed / 1.65.1) | Тесты |

## Architecture Patterns

- **RLS через непривилегированную роль:** `applyRlsContext(userId)` в `@Transactional`-методе выполняет `SET LOCAL ROLE app; SET LOCAL app.user_id = '<id>'` через `JdbcTemplate.execute(ConnectionCallback)` на транзакционном соединении.
- **JWT stateless:** `SecurityConfig` (CSRF off, `SessionCreationPolicy.STATELESS`, `/api/register|login|health` permitAll, `/api/**` authenticated) + `JwtFilter` (Bearer → user_id → SecurityContext + `UserContext` ThreadLocal).
- **Spring Data JDBC:** мутабельные entity (`User`/`Decision`/`Node`/`Edge`) с `@Id`/`@Table`/`@Column`; derived-запросы `findByLogin`, `findByDecisionId`, `findAllByOrderByCreatedAtDesc`.

## Common Pitfalls

- **Суперпользователь обходит RLS** (даже с `FORCE ROW LEVEL SECURITY`); bootstrap-юзер (`timeline`) нельзя демотировать. → роль `app` + `SET LOCAL ROLE app`.
- **`current_setting('app.user_id')` без `missing_ok`** бросает «unrecognized configuration parameter» → `current_setting('app.user_id', true)` (fail-closed).
- **Testcontainers vs Docker 29** («client version 1.32 is too old») → локальный PostgreSQL из `docker-compose` (тестовая БД `timeline_test`).
- **`@WebMvcTest` + spring-security** подтягивает default-security/фильтр `JwtFilter` и ломает слайс → `JwtFilter` как `@Bean` в `SecurityConfig` (не `@Component`) + `@AutoConfigureMockMvc(addFilters = false)` в контроллерных тестах.
- **Интеграционные тесты не идемпотентны** на персистентной БД → уникальные логины (UUID) + без ассертов на точное число строк.

## Open Questions (RESOLVED)

1. **(RESOLVED) Как применить RLS, если приложение подключается суперпользователем?** — `SET LOCAL ROLE app` (непривилегированная роль, `V4__app_role.sql`) перед запросом.
2. **(RESOLVED) Testcontainers или локальный Docker PG?** — локальный PG: `docker-compose.yml` + `timeline_test` (init-скрипт); тесты через `@ActiveProfiles("test")` + `application-test.yml`.
3. **(RESOLVED) Поведение `current_setting` при незаданном GUC.** — `missing_ok=true` → NULL → fail-closed (строки не видны).
4. **(RESOLVED) Что хранить в `final_summary` на клиенте.** — фронт сводит ветки к строке `consequence`; при сохранении `finalSummary = null`, `isFinal = level >= 3`.

## Environment Availability

| Dependency | Required By | Available | Fallback |
|------------|------------|-----------|----------|
| PostgreSQL 16 | RLS-тесты / CRUD | ✓ (docker-compose, `timeline` + `timeline_test`) | — |
| jjwt / flyway / spring-security | build | ✓ (Maven Central) | — |
| Docker | поднятие БД | ✓ (daemon up) | ручная проверка пользователем |

## Validation Architecture

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (spring-boot-starter-test) + Mockito + Playwright Java 1.65.1 |
| Quick run | `mvn test -Dtest=AuthControllerTest,JwtServiceTest` |
| Full suite | `mvn test` (+ `mvn checkstyle:check`, `mvn spotless:check`) |

- Интеграционные тесты (`BusinessFlowIntegrationTest`, `RlsIsolationIntegrationTest`, `DecisionPageE2eTest`) — на `@ActiveProfiles("test")` против локального PG `timeline_test` (Flyway накатывает V1–V4).

## Security Domain

> ASVS L1. `security_enforcement: true`.

- **AUTH-01/02:** JWT HS256 (секрет из env, не логируется), BCrypt для паролей, stateless; RLS на БД.
- **Threat-модель** (`03-PLAN.md`): T-03-01 (подделка JWT → подпись+expiry), T-03-02 (чужой доступ → RLS), T-03-03 (хранение пароля → BCrypt), T-03-04 (SQL-инъекция → Spring Data JDBC, `app.user_id` не пользовательский литерал).

## Sources

- `.planning/phases/03-persist-i-auth/03-CONTEXT.md` — D-01..D-13.
- `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md` — Phase 3 goal, PERS-01/02, AUTH-01/02.
- `src/main/resources/db/migration/V1__schema.sql` … `V4__app_role.sql` — схема/seed/RLS/роль.
- `src/main/java/ru/janeforjane/timeline/{security,service,controller,repository}/**` — реализация.
- `src/main/resources/application.yml`, `application-test.yml`; `docker-compose.yml`.
- `pom.xml` — версии зависимостей.
- `src/test/java/.../{AuthControllerTest, JwtServiceTest, integration/*, controller/DecisionPageE2eTest}`.

---

*Research: 2026-12-09 (фиксация реализованного)*
