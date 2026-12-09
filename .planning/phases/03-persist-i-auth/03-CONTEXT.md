# Phase 3: Персистентность и авторизация (RLS) - Context

**Gathered:** 2026-12-09
**Status:** Ready for planning

<domain>
## Phase Boundary

Фаза доставляет **персистентность дерева решений в PostgreSQL** и **авторизацию через JWT с row-level security (RLS)**. Пользователь регистрируется/входит, строит дерево (Фаза 1/2), сохраняет его (`POST /api/decisions`), переоткрывает из истории (`GET /api/decisions`, `GET /api/decisions/{id}`). Каждый пользователь видит только свои решения — изоляция на уровне БД RLS-политиками, а не только в сервисном слое.

Фаза делает приложение многопользовательским (убирается допущение «single-user локальный инструмент»): появляется таблица `users`, JWT-авторизация и row-level security.

</domain>

<decisions>
## Implementation Decisions

### Схема БД (D-01)
- **D-01:** 4 таблицы (все решения даны, не выдумывать новое):
  - `users(id, login, password_hash)` — пользователи.
  - `decision(id, user_id, title, created_at)` — корень линии (принадлежит пользователю).
  - `node(id, decision_id, parent_id, level, text, is_final, final_summary)` — узел дерева (`parent_id` = ссылка на родителя; корень — `parent_id IS NULL`).
  - `edge(id, decision_id, parent_node_id, child_node_id, is_primary)` — ребро с флагом основной («священной») линии.
  - Внешние ключи: `decision.user_id → users.id`, `node.decision_id → decision.id`, `edge.decision_id → decision.id`, `edge.parent_node_id/child_node_id → node.id`.
- **D-02:** БД — PostgreSQL 16 (Docker-контейнер), база `timeline`; миграции — **Flyway**. Стек персистентности: **Spring Data JDBC** + `org.postgresql:postgresql` + Flyway.

### Авторизация (D-03..D-06)
- **D-03:** JWT (HS256, секрет из env, короткий `expiry`), **stateless** — без серверных сессий и кук. Стек: **Spring Security** + **jjwt** (`io.jsonwebtoken:jjwt`).
- **D-04:** Эндпоинты: `POST /api/register` (логин+пароль, пароль хэшируется **BCrypt**, возвращает JWT), `POST /api/login` (возвращает JWT). Оба — без авторизации (permitAll).
- **D-05:** `JwtFilter` (OncePerRequestFilter) читает `Authorization: Bearer <token>` → валидирует подпись/expiry → извлекает `user_id` → кладёт в SecurityContext и устанавливает `SET app.user_id` на запрос (для RLS).
- **D-06:** Прочие `/api/**` (кроме register/login) требуют валидный JWT; без токена → 401.

### Row-level security (D-07..D-08)
- **D-07:** PostgreSQL-политики на `decision`, `node`, `edge` по `user_id` через `current_setting('app.user_id')`. Механизм установки `app.user_id` на транзакцию — на усмотрение агента (например, `ConnectionCallback`/`SET LOCAL` в транзакции вокруг запроса; RLS должен действовать и на чтение, и на запись).
- **D-08:** 2 засеянных пользователя (Flyway-миграция) для негативных RLS-тестов (юзер B не видит решения юзера A).

### CRUD на decision (D-09..D-10)
- **D-09:** `POST /api/decisions` — сохранить дерево (decision + nodes + edges) и primary-путь (`edge.is_primary`); `GET /api/decisions` — история (список своих); `GET /api/decisions/{id}` — загрузить полное дерево.
- **D-10:** Сохранение атомарное: decision + все узлы + все рёбра в одной транзакции. Дерево восстанавливается из `node`/`edge` (PERS-02).

### Проверка (D-11..D-12)
- **D-11:** Бизнес-сценарий (TDD): регистрация → вход → расчёт веток (LLM/fallback) → сохранить → переоткрыть. Тест на имена `should_..._when_...`.
- **D-12:** Негативные RLS-тесты: юзер B не видит `decision`/`node`/`edge` юзера A (и в списке `GET /api/decisions`, и в `GET /api/decisions/{id}`).

### Границы фазы
- **D-13:** НЕ менять LLM-слой (Фаза 1) и раскладку дерева (Фаза 2). CRUD — только на бэкенде; UI истории/карты — Фаза 4. Секреты (`JWT_SECRET`, БД-пароль) — из env, не в репо, не логируются.

### the agent's Discretion
- Точные имена env-переменных (`JWT_SECRET`, `JWT_EXPIRY`, `DB_URL`/`DB_USER`/`DB_PASSWORD`) — фиксирует агент; значения по умолчанию разумные для локального dev-профиля.
- Механизм проброса `app.user_id` в RLS (транзакционный `SET LOCAL` vs обёртка `DataSource`) — агент выбирает; обязательное требование — изоляция на чтение и запись.
- Разбиение миграций Flyway (`V1__schema.sql`, `V2__seed_users.sql`, `V3__rls_policies.sql`) — на усмотрение агента.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Требования и роадмап
- `.planning/REQUIREMENTS.md` — PERS-01/02, AUTH-01/02.
- `.planning/ROADMAP.md` — Phase 3 goal + success criteria.
- `.planning/PROJECT.md` — constraints, key decisions (core value: генерация и визуализация равнозначны).

### Существующий код (контракты Фаз 1/2)
- `src/main/java/ru/janeforjane/timeline/controller/dto/DecisionResponse.java`, `Branch.java` — DTO веток (совместимость при сохранении).
- `src/main/java/ru/janeforjane/timeline/service/DecisionService.java` — оркестрация LLM + кэш/лимит (расчёт веток переиспользуется).
- `src/main/java/ru/janeforjane/timeline/llm/LlmClient.java` — LLM-слой (не трогать).
- `src/main/resources/static/app.js` — фронт-контракт (`POST /api/decision`; история — Фаза 4, здесь не меняем).
- `pom.xml` — текущие зависимости (добавить Spring Security, jjwt, Spring Data JDBC, Flyway, postgresql).

### Конвенции
- `AGENTS.md` (корень) — слои `controller → service → repository → llm`, тесты `should_..._when_...`, SLF4J-only, запреты.
- `.planning/phases/01-llm-sloy-i-vvod-resheniya/01-CONTEXT.md` — конвенции пакетов/DTO (record + @JsonProperty).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `DecisionService.generateBranches(decision, level) → DecisionResponse` — расчёт веток (LLM + fallback + кэш + лимит), переиспользуется в сценарии «сохранить».
- `controller/dto/*` (`Branch`, `DecisionResponse`) — форма данных узлов при сохранении/загрузке.

### Established Patterns
- Слои `controller → service → repository` (repository — новый); constructor injection; DTO как `record`; SLF4J; checkstyle+spotless.
- Конфиг через `application.yml` + env (`@ConfigurationProperties` + `@ConfigurationPropertiesScan` — см. Фаза 1).

### Integration Points
- Новые эндпоинты: `POST /api/register`, `POST /api/login`, `POST /api/decisions`, `GET /api/decisions`, `GET /api/decisions/{id}`.
- Spring Security filter chain подключается к существующему `POST /api/decision` (теперь требует JWT).
- RLS-политики полагаются на `app.user_id`, устанавливаемый `JwtFilter` до выполнения запросов к БД.

</code_context>

<specifics>
## Specific Ideas

- RLS-изоляция должна быть на уровне БД (не только сервисная проверка) — это прямое требование AUTH-02.
- Негативный тест RLS использует 2 засеянных юзера (D-08), а не регистрирует их на лету.

</specifics>

<deferred>
## Deferred Ideas

- UI истории/карты линии (MAP/HIST) — Фаза 4.
- Refresh-токены, logout/blacklist, роли — вне scope (stateless JWT, короткий expiry).
- Шифрование/маскировка на уровне колонок — не требуется (хранится только `password_hash`).

</deferred>

---

*Phase: 3-Персистентность и авторизация (RLS)*
*Context gathered: 2026-12-09*
