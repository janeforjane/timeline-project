---
phase: 03-persist-i-auth
plan: 01
type: execute
requirements: [PERS-01, PERS-02, AUTH-01, AUTH-02]

estimate:
  tokens: 60000
  raw_tokens: 60000
  tasks: 6
  confidence: low

must_haves:
  truths:
    - "Пользователь регистрируется и входит через JWT (HS256, stateless); без валидного токена /api/** → 401 (AUTH-01, D-03/D-04)"
    - "Пользователь сохраняет дерево (POST /api/decisions) и переоткрывает его из истории (GET /api/decisions, GET /api/decisions/{id}) (PERS-01/02, D-09)"
    - "Юзер B не видит decision/node/edge юзера A — изоляция на уровне RLS, а не только сервиса (AUTH-02, D-07/D-12)"
    - "Дерево сохраняется атомарно (decision + nodes + edges + primary-путь в одной транзакции) (D-10)"
  artifacts:
    - path: "src/main/resources/db/migration/V1__schema.sql"
      provides: "4 таблицы users/decision/node/edge + FK + индексы (D-01)"
      min_lines: 40
    - path: "src/main/java/ru/janeforjane/timeline/security/JwtFilter.java"
      provides: "Bearer → user_id → SecurityContext + SET app.user_id (D-05)"
      min_lines: 40
    - path: "src/main/java/ru/janeforjane/timeline/controller/AuthController.java"
      provides: "POST /api/register + /api/login → JWT (BCrypt) (D-04)"
      min_lines: 30
  key_links:
    - from: "src/main/java/ru/janeforjane/timeline/security/JwtFilter.java"
      to: "src/main/java/ru/janeforjane/timeline/repository/DecisionRepository.java"
      via: "SecurityContext user_id → SET app.user_id → RLS-политика current_setting('app.user_id')"
      pattern: "app.user_id"
    - from: "src/main/java/ru/janeforjane/timeline/controller/DecisionController.java"
      to: "src/main/java/ru/janeforjane/timeline/service/DecisionService.java"
      via: "POST /api/decision → generateBranches (переиспользуем Фазу 1)"
      pattern: "generateBranches"
---

<objective>
**Как** пользователь, **я хочу** зарегистрироваться, войти, построить дерево последствий и сохранить его, а затем переоткрыть сохранённое, **чтобы** мои решения сохранялись между сессиями и были видны только мне.

Purpose: Добавить персистентность (PostgreSQL 16 + Flyway + Spring Data JDBC) и авторизацию (JWT HS256 + Spring Security + jjwt) с row-level security (RLS). Заменяет допущение «single-user» на многопользовательскую модель: каждый видит только свои `decision`/`node`/`edge`.
Output: Flyway-миграции (схема + seed + RLS), auth-слой (register/login + JwtFilter), CRUD `/api/decisions`, интеграционные TDD-тесты (бизнес-сценарий + негативные RLS).

## Artifacts this phase produces

- `src/main/resources/db/migration/V1__schema.sql` — 4 таблицы (users/decision/node/edge) + FK.
- `src/main/resources/db/migration/V2__seed_users.sql` — 2 засеянных юзера (BCrypt-хэши) для RLS-тестов.
- `src/main/resources/db/migration/V3__rls_policies.sql` — RLS-политики на decision/node/edge.
- `src/main/java/ru/janeforjane/timeline/security/JwtService.java` — выпуск/валидация JWT (HS256).
- `src/main/java/ru/janeforjane/timeline/security/JwtFilter.java` — Bearer → user_id → SecurityContext + SET app.user_id.
- `src/main/java/ru/janeforjane/timeline/security/SecurityConfig.java` — filter chain (permitAll: register/login; остальное auth).
- `src/main/java/ru/janeforjane/timeline/controller/AuthController.java` — POST /api/register, POST /api/login.
- `src/main/java/ru/janeforjane/timeline/controller/DecisionCrudController.java` — POST/GET/GET{id} /api/decisions.
- `src/main/java/ru/janeforjane/timeline/repository/*` — Spring Data JDBC репозитории (Decision/Node/Edge/User).
- `src/main/java/ru/janeforjane/timeline/service/DecisionPersistenceService.java` — атомарное сохранение/загрузка дерева.
- `src/main/java/ru/janeforjane/timeline/controller/dto/*` — DTO запросов/ответов (register/login/save/load).
- `src/test/java/ru/janeforjane/timeline/integration/*` — интеграционные тесты (сценарий + RLS).

</objective>

<waves>

## Волны

| Wave | Задачи | Что строит |
|------|--------|-----------|
| 1 | T1, T2 | Фундамент: БД (схема+seed+RLS) и auth (register/login + JwtFilter) — tracer-срез «вход → сохранение» |
| 2 | T3, T4 | CRUD: репозитории + сервис сохранения/загрузки дерева + контроллеры |
| 3 | T5, T6 | Верификация: бизнес-сценарий (TDD) + негативные RLS-тесты |

</waves>

<tasks>

<task type="tracer" tdd="true">
  <name>[Wave 1 · T1] БД: Flyway-миграции (схема 4 таблиц + seed 2 юзеров + RLS-политики) + конфиг PostgreSQL</name>
  <files>
    src/main/resources/db/migration/V1__schema.sql
    src/main/resources/db/migration/V2__seed_users.sql
    src/main/resources/db/migration/V3__rls_policies.sql
    src/main/resources/application.yml
    pom.xml
  </files>
  <read_first>
    pom.xml — добавить spring-boot-starter-security, spring-boot-starter-data-jdbc, jjwt (api/impl/jackson), flyway-core+flyway-database-postgresql, org.postgresql:postgresql.
    src/main/resources/application.yml — добавить spring.datasource.* (env), spring.flyway.enabled, jwt.* (secret/expiry из env).
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-01/D-02 (схема), D-07/D-08 (RLS/seed).
  </read_first>
  <behavior>
    - Транзакция: 4 таблицы существуют; RLS включён (ALTER TABLE ... ENABLE ROW LEVEL SECURITY); 2 seed-юзера созданы.
    - Вставка decision от user_id=1 и user_id=2: после SET app.user_id=1 запрос к decision возвращает только строки user_id=1.
  </behavior>
  <action>
    Написать V1__schema.sql: `users(id bigserial PK, login varchar unique not null, password_hash varchar not null)`, `decision(id bigserial PK, user_id bigint not null FK→users, title varchar not null, created_at timestamptz default now())`, `node(id bigserial PK, decision_id bigint FK→decision, parent_id bigint FK→node, level int not null, text varchar not null, is_final boolean default false, final_summary varchar)`, `edge(id bigserial PK, decision_id bigint FK→decision, parent_node_id bigint FK→node, child_node_id bigint FK→node, is_primary boolean default false)`. V2__seed_users.sql: 2 юзера с BCrypt-хэшами известных паролей. V3__rls_policies.sql: `ALTER TABLE decision/node/edge ENABLE ROW LEVEL SECURITY` + политики `USING (user_id = current_setting('app.user_id')::bigint)` (для decision — прямо; для node/edge — через подзапрос к decision по decision_id). В application.yml добавить datasource (env DB_*), flyway, и `jwt.secret`/`jwt.expiry` (env). В pom добавить перечисленные зависимости.
  </action>
  <verify>
    <automated>mvn test -Dtest=*IntegrationTest*</automated>
    <fails_when>миграции не проходят (Flyway error) или RLS-тест на изоляцию падает</fails_when>
  </verify>
  <acceptance_criteria>
    - Flyway поднимает 4 таблицы + 2 seed-юзера + RLS-политики (mvn test с testcontainers или dev-БД зелёный).
    - pom.xml содержит spring-security, data-jdbc, jjwt, flyway, postgresql.
  </acceptance_criteria>
  <done>Схема БД + seed + RLS готовы; изоляция на чтение доказана.</done>
</task>

<task type="auto" tdd="true">
  <name>[Wave 1 · T2] Auth: Spring Security + jjwt — register/login + JwtFilter (Bearer → user_id → SET app.user_id)</name>
  <files>
    src/main/java/ru/janeforjane/timeline/security/JwtService.java
    src/main/java/ru/janeforjane/timeline/security/JwtFilter.java
    src/main/java/ru/janeforjane/timeline/security/SecurityConfig.java
    src/main/java/ru/janeforjane/timeline/controller/AuthController.java
    src/main/java/ru/janeforjane/timeline/controller/dto/AuthRequest.java
    src/main/java/ru/janeforjane/timeline/controller/dto/AuthResponse.java
    src/main/java/ru/janeforjane/timeline/repository/UserRepository.java
  </files>
  <read_first>
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-03..D-06.
    src/main/java/ru/janeforjane/timeline/llm/LlmProperties.java — образец @ConfigurationProperties для jwt-конфига.
    pom.xml — jjwt/spring-security зависимости из T1.
  </read_first>
  <behavior>
    - should_register_and_return_jwt_when_credentials_valid: POST /api/register {login,password} → 200 {token}, пароль в БД — BCrypt-хэш.
    - should_login_and_return_jwt_when_credentials_valid: POST /api/login → 200 {token}.
    - should_return_401_when_no_token_on_protected_endpoint: GET /api/decisions без Bearer → 401.
  </behavior>
  <action>
    JwtService: выпуск/валидация HS256 (jjwt), `user_id` в claims, короткий expiry из конфига. JwtFilter (OncePerRequestFilter): читать `Authorization: Bearer`, валидировать, класть user_id в SecurityContext, и устанавливать `app.user_id` для текущей транзакции (транзакционный `SET LOCAL`/`ConnectionCallback` — на усмотрение агента). SecurityConfig: permitAll на /api/register, /api/login; остальные /api/** аутентифицированы; CSRF off (stateless JWT), sessionCreationPolicy STATELESS. AuthController: register (сохранить user с BCrypt-хэшем, вернуть JWT), login (сверить BCrypt, вернуть JWT). Не логировать пароль/токен/секрет.
  </action>
  <verify>
    <automated>mvn test -Dtest=AuthControllerTest</automated>
    <fails_when>register/login не возвращают JWT, или защищённый эндпоинт не даёт 401 без токена</fails_when>
  </verify>
  <acceptance_criteria>
    - register/login → JWT; пароль хранится BCrypt-хэшем; /api/** без токена → 401.
    - JwtFilter устанавливает app.user_id для RLS.
  </acceptance_criteria>
  <done>Auth-слой готов: регистрация/вход через JWT, фильтр пробрасывает user_id в RLS.</done>
</task>

<task type="auto" tdd="true">
  <name>[Wave 2 · T3] Репозитории + сервис атомарного сохранения/загрузки дерева (Spring Data JDBC)</name>
  <files>
    src/main/java/ru/janeforjane/timeline/repository/DecisionRepository.java
    src/main/java/ru/janeforjane/timeline/repository/NodeRepository.java
    src/main/java/ru/janeforjane/timeline/repository/EdgeRepository.java
    src/main/java/ru/janeforjane/timeline/service/DecisionPersistenceService.java
  </files>
  <read_first>
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-09/D-10.
    src/main/java/ru/janeforjane/timeline/controller/dto/Branch.java, DecisionResponse.java — форма данных узлов.
  </read_first>
  <behavior>
    - should_save_tree_atomically_when_decision_saved: сохраняются decision + все nodes + edges + primary-путь в одной транзакции.
    - should_load_full_tree_when_decision_opened: по id возвращается корневой узел со всеми потомками и рёбрами.
  </behavior>
  <action>
    Репозитории Spring Data JDBC для 4 таблиц (Decision/Node/Edge/User) — entity-классы под схему D-01. DecisionPersistenceService: `save(decision, nodes, edges)` в `@Transactional` (сначала decision, потом nodes, потом edges; primary-путь через edge.is_primary), `load(decisionId)` собирает дерево из node (по parent_id) и edge. Всё — через репозитории; user_id берётся из SecurityContext (или RLS сам ограничивает видимость — D-07).
  </action>
  <verify>
    <automated>mvn test -Dtest=DecisionPersistenceServiceTest</automated>
    <fails_when>сохранение не атомарно или загрузка не восстанавливает дерево целиком</fails_when>
  </verify>
  <acceptance_criteria>
    - Дерево сохраняется и загружается целиком (PERS-01/02); primary-путь сохраняется.
    - Сохранение транзакционно.
  </acceptance_criteria>
  <done>Слой персистентности готов: дерево сохраняется/восстанавливается атомарно.</done>
</task>

<task type="auto">
  <name>[Wave 2 · T4] Контроллеры CRUD: POST/GET/GET{id} /api/decisions</name>
  <files>
    src/main/java/ru/janeforjane/timeline/controller/DecisionCrudController.java
    src/main/java/ru/janeforjane/timeline/controller/dto/SaveDecisionRequest.java
    src/main/java/ru/janeforjane/timeline/controller/dto/DecisionSummaryResponse.java
  </files>
  <read_first>
    src/main/java/ru/janeforjane/timeline/controller/DecisionController.java — образец контроллера (constructor injection, ResponseStatusException).
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-09.
  </read_first>
  <action>
    DecisionCrudController: `POST /api/decisions` (принять {title, nodes, edges} → сохранить через DecisionPersistenceService → 200 с id), `GET /api/decisions` (список своих: id/title/created_at), `GET /api/decisions/{id}` (полное дерево). Валидация: пустой title → 400. user_id — из SecurityContext (или полагаемся на RLS).
  </action>
  <verify>
    <automated>mvn test -Dtest=DecisionCrudControllerTest</automated>
    <fails_when>CRUD не отрабатывает (сохранение/список/загрузка) или пустой title не даёт 400</fails_when>
  </verify>
  <acceptance_criteria>
    - POST/GET/GET{id} работают; список — только свои решения.
  </acceptance_criteria>
  <done>CRUD-эндпоинты готовы.</done>
</task>

<task type="auto" tdd="true">
  <name>[Wave 3 · T5] Бизнес-сценарий (интеграционный): регистрация → вход → расчёт → сохранить → переоткрыть</name>
  <files>src/test/java/ru/janeforjane/timeline/integration/BusinessFlowIntegrationTest.java</files>
  <read_first>
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-11.
    src/main/java/ru/janeforjane/timeline/service/DecisionService.java — расчёт веток (переиспользуем).
  </read_first>
  <behavior>
    - should_register_login_calculate_save_and_reopen_when_full_flow: register → login (JWT) → POST /api/decision (расчёт) → POST /api/decisions (сохранить) → GET /api/decisions/{id} (переоткрыть) → дерево совпадает.
  </behavior>
  <action>
    Интеграционный тест (Spring Boot + тестовая БД/testcontainers): полный сценарий по D-11. LLM-вызов в сценарии — заглушка (как в Фазе 1 e2e, @MockBean LlmClient), чтобы не зависеть от сети. Ассерт: после переоткрытия дерево содержит те же узлы/рёбра, что и при сохранении.
  </action>
  <verify>
    <automated>mvn test -Dtest=BusinessFlowIntegrationTest</automated>
    <fails_when>сценарий падает на любом шаге или переоткрытое дерево не совпадает с сохранённым</fails_when>
  </verify>
  <acceptance_criteria>
    - Полный сценарий register→login→calc→save→reopen зелёный (PERS-01/02).
  </acceptance_criteria>
  <done>Сквозной бизнес-сценарий доказан интеграционным тестом.</done>
</task>

<task type="auto" tdd="true">
  <name>[Wave 3 · T6] Негативные RLS-тесты: юзер B не видит решения юзера A</name>
  <files>src/test/java/ru/janeforjane/timeline/integration/RlsIsolationIntegrationTest.java</files>
  <read_first>
    .planning/phases/03-persist-i-auth/03-CONTEXT.md — D-07/D-08/D-12.
    src/main/resources/db/migration/V3__rls_policies.sql — политики, которые тестируем.
  </read_first>
  <behavior>
    - should_not_list_foreign_decisions_when_user_b: юзер A сохранил решение; юзер B (seed-юзера) в GET /api/decisions видит пустой/без чужого списка.
    - should_return_404_when_foreign_decision_opened: юзер B в GET /api/decisions/{id} чужого решения → 404 (RLS не видит строку).
  </behavior>
  <action>
    Интеграционный тест с двумя засеянными юзерами (D-08): юзер A логинится и сохраняет дерево; юзер B логинится и (1) не видит это решение в GET /api/decisions, (2) получает 404/пустой ответ на GET /api/decisions/{id} чужого решения. Изоляция проверяется на уровне БД (RLS), а не только сервисной фильтрацией.
  </action>
  <verify>
    <automated>mvn test -Dtest=RlsIsolationIntegrationTest</automated>
    <fails_when>юзер B видит чужое решение в списке или по id</fails_when>
  </verify>
  <acceptance_criteria>
    - RLS-изоляция доказана: чужие decision/node/edge не видны (AUTH-02).
  </acceptance_criteria>
  <done>Негативные RLS-тесты зелёные: изоляция на уровне БД доказана.</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| Браузер → API | Непроверенный ввод (логин/пароль/title) через HTTP |
| Backend → PostgreSQL | RLS-политики ограничивают доступ по `app.user_id` |
| Config → Backend | `JWT_SECRET`/БД-пароль из env — секреты |

## STRIDE Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation Plan |
|-----------|----------|-----------|----------|-------------|-----------------|
| T-03-01 | Elevation / Spoofing | JWT (подделка/подмена) | high | mitigate | HS256 с секретом из env; валидация подписи + expiry в JwtFilter; секрет не логируется |
| T-03-02 | Information Disclosure | RLS (чужой доступ) | high | mitigate | PostgreSQL RLS-политики на decision/node/edge по `current_setting('app.user_id')`; проброс user_id из JWT |
| T-03-03 | Tampering | Пароль (хранение) | medium | mitigate | Только BCrypt-хэш (password_hash), без plaintext |
| T-03-04 | Injection | SQL (динамика) | low | mitigate | Spring Data JDBC (параметризованные запросы); `app.user_id` — не пользовательский литерал |
| T-03-SC | Tampering | npm/pip/cargo installs | high | accept | Maven-зависимости Spring Security/jjwt/Flyway/postgresql — стандартные, проверенные артефакты |

</threat_model>

<verification>
Полный прогон: `mvn test` (включая интеграционные T5/T6 на тестовой БД) + `mvn checkstyle:check` + `mvn spotless:check` зелёные.
</verification>

<success_criteria>
- Регистрация/вход через JWT работают; /api/** без токена → 401 (AUTH-01).
- Дерево сохраняется в PostgreSQL и переоткрывается (PERS-01/02).
- RLS-изоляция: юзер B не видит решения юзера A (AUTH-02).
- Бизнес-сценарий и негативные RLS-тесты зелёные.
</success_criteria>

<output>
Create `.planning/phases/03-persist-i-auth/03-01-SUMMARY.md` when done
</output>
