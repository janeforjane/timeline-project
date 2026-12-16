# План работы (ведёт worker)

> Читай в начале сессии, отмечай чекбоксы по ходу.

## Сделано: скелет проекта (ДЗ#3)
- [x] pom.xml (Spring Boot 3, Java 17, checkstyle + spotless + JUnit 5)
- [x] DecisionController (GET /, POST /api/decision)
- [x] DecisionService (заглушка)
- [x] один JUnit 5 тест
- [x] static/index.html (форма ввода решения)
- [x] `mvn test` и `mvn checkstyle:check` зелёные
- [x] e2e-тест (Playwright)

## Сделано: GSD-пайплайн (ДЗ#6)
- [x] /gsd-map-codebase — карта кода (.planning/codebase/, 7 файлов)
- [x] /gsd-settings — конфиг (.planning/config.json: inherit, TDD on, commit_docs on)
- [x] /gsd-new-project — PROJECT.md, REQUIREMENTS.md (16 v1), ROADMAP.md (4 фазы), STATE.md
- [x] /gsd-pause-work — handoff (.planning/.continue-here.md, HANDOFF.json)

## Сделано: Фаза 1 — LLM-слой и ввод решения (ДЗ#15, hw/15-backend)
- [x] /gsd-discuss-phase 1 + /gsd-plan-phase 1 (артефакты `.planning/phases/01-llm-sloy-i-vvod-resheniya/`: 01-CONTEXT D-01..D-16, 01-RESEARCH, 3 плана / 6 задач; верификация plan-checker: 0 blocker)
- [x] реальный LLM-слой в `llm/` (NeuralDeep OpenAI-совместимый, Spring RestClient + таймаут, structured output json_object, парсинг в DTO)
- [x] fallback на шаблонные ветки (template=true) при недоступности/таймауте/непарсе
- [x] кэш по хэшу (узел + уровень), лимит вызовов на сессию + GET /v1/limits best-effort
- [x] валидация пустого ввода (blank → 400) + лимит → 429
- [x] фронт адаптирован: `fetchBranches(decision, level)` + чтение `consequence`/`template`; e2e на `@MockBean`-заглушке (без сети)
- [x] `mvn test` (18) и `mvn checkstyle:check` зелёные

## Дальше: Фаза 1 — LLM-слой и ввод решения (выполнена)
- [x] /gsd-discuss-phase 1 (или /gsd-plan-phase 1)
- [x] реальный LLM-слой в llm/ (OpenAI-совместимый, таймаут, structured output, fallback)
- [x] кэш по хэшу (узел + уровень), лимит вызовов на сессию
- [x] валидация пустого ввода

## Сделано: Фаза 5 — сборка экрана по DESIGN.md (ДЗ#9, hw/09-ux)
> Single-page (plain HTML + CSS + vanilla JS), без изменения бэкенда.

- [x] Разбить фронт: `static/index.html` + `static/app.js` + `static/styles.css`
- [x] 4 экрана: Ready? → Ввод → Загрузка → Ветвление (переключение на JS)
- [x] Терминал ввода (мигающий курсор + бледная подсказка) + кнопка «Создать ветвление»
- [x] Экран загрузки: «searching/initializing» + ретро прогресс-бар (мин. ~800 мс)
- [x] Tidy-дерево: уровни=колонки(x), листья равномерно(y), узел=середина детей; SVG-линии + HTML-узлы
- [x] Клик по узлу → POST /api/decision → +2 ветки (заглушка)
- [x] hover на лист → подсветка пути + «Сделать основной линией событий» → dissolve → «Вернуться к ветвлению»
- [x] Лог-таблица events/date/time/location (реальные события кликов) + HUD (дата/время/IP-заглушка)
- [x] Рамка + фон-сетка + ASCII Мисс Минутки в `<pre>`
- [x] Motion (@keyframes/transition) + prefers-reduced-motion; состояния ready/empty/loading/partial/error/success/collapsed; адаптив
- [x] Обновить `DecisionPageE2eTest` под новый флоу (2 теста: дерево + клик по узлу)
- [x] `mvn test` и `mvn checkstyle:check` зелёные

### Доработки Фазы 5 (по ревью, всё сделано)
- [x] Корень не обрезается: `--tree-pad` 130px / моб 85px (≥ половины ширины узла)
- [x] Узлы: обрезка до 4 строк (`-webkit-line-clamp` + `title`-тултип), текст по левому краю, `--row-gap` 120px/104px
- [x] Лог-таблица: группировка по `line` (dotted-путь `1.2.1`), вставка по возрастанию `dataset.line`, шапка `location`→`line`, sticky-заголовок
- [x] Маскот: персонаж на верхней границе таблицы (z-index 10, opacity 1 + свечение), speech-bubble слева сверху
- [x] Маскот оживлён: sway (±2px/4s), blink (закрытые глаза ~0.16s/4s, кадры меняются местами, а не накладываются), pulse (drop-shadow 3↔9px/3s); prefers-reduced-motion
- [x] Мобильный (`<720px`): вертикальное дерево (слоты→ширина, уровни→высота) + перерисовка по `matchMedia change`; маскот скрыт
- [x] `LlmClient` (вручную изменён на demo-ветки): разбил длинные строки под checkstyle, тесты переведены на контракт (size==2 / node-count)

## Сделано: GSD discuss+plan Фазы 2 (ДЗ#9)
- [x] /gsd-discuss-phase 2 + /gsd-plan-phase 2 — UI-фаза «Дерево последствий»
  (артефакты `.planning/phases/02-derevo-posledstviy/`: 02-CONTEXT, 02-RESEARCH, 02-01..03-PLAN, 02-VALIDATION; верификация PASSED)

## Сделано: health-эндпоинт (ДЗ#12, hw/12-mvp)
- [x] `GET /api/health` → 200 OK, тело `{"status":"UP"}` (`HealthController`, без БД/LLM/авторизации)
- [x] юнит-тест `HealthControllerTest` (`@WebMvcTest` + MockMvc)
- [x] `mvn test` и `mvn checkstyle:check` зелёные

## Сделано: Фаза 3 — Персистентность и авторизация (RLS) (ДЗ#15, hw/15-backend)
- [x] PostgreSQL 16 (docker-compose, база `timeline` + тестовая `timeline_test`) + Flyway-миграции V1-V4 (users/decision/node/edge + seed 2 юзеров + RLS-политики + роль `app`)
- [x] JWT HS256 (jjwt 0.12.6 + Spring Security): `POST /api/register` (BCrypt) и `POST /api/login` → JWT; `JwtFilter` (Bearer → user_id → SecurityContext)
- [x] Row-level security: политики на decision/node/edge по `current_setting('app.user_id', true)`; проброс через `SET LOCAL ROLE app` + `SET LOCAL app.user_id` в транзакции (суперпользователь обходит RLS)
- [x] CRUD: `POST /api/decisions` (атомарно дерево + primary-путь), `GET /api/decisions`, `GET /api/decisions/{id}` (Spring Data JDBC)
- [x] фронт: `fetchBranches` шлёт JWT из `localStorage.timeline_token`
- [x] тесты 24: business-сценарий (register→login→calc→save→reopen) + негативные RLS (юзер B не видит решения A); `mvn test`/`mvn checkstyle:check`/`mvn spotless:check` зелёные

## Сделано: ДЗ#18 — error paths + e2e (hw/18-deploy, пункты 3+4)
- [x] JwtFilter: unit-тесты (валидный/невалидный/истёкший/пустой токен) + интеграция 401 (invalid/expired/missing)
- [x] SecurityConfig: `authenticationEntryPoint` → 401 (было 403 — реальный баг, ломал ре-аут фронта по `status===401`)
- [x] GET /api/decisions/{id}: несуществующий id → 404
- [x] граница уровня: LlmClientTest — final_summary (level 3) vs next_dilemma (level <3)
- [x] e2e (3 сценария): happy path (регистрация→дерево→клик→сохранить→история→переоткрыть), ошибка входа (неверный пароль), пустой ввод
- [x] фронт: сообщение при пустом вводе решения (`#input-error`)
- [x] чинка ложной проверки в LlmClientTest (наследие коммита «bad test attempt»)
- [x] `mvn test` (37) / `mvn checkstyle:check` / `mvn spotless:check` зелёные

## Сделано: ДЗ#18 — security-фиксы (hw/18-deploy, по docs/security-audit-report.md)
- [x] A02: `JwtService` — `.signWith(key, Jwts.SIG.HS256)` (алгоритм закреплён явно) + тест `JwtServiceTest` (header alg=HS256)
- [x] A05: `SecurityConfig` — `http.headers(contentTypeOptions + frameOptions deny)` + `SecurityHeadersIntegrationTest` (2 заголовка)
- [x] A01: `DecisionPersistenceService` — прикладная проверка владельца в `load()`/`list()` (`findByIdAndUserId` / `findAllByUserIdOrderByCreatedAtDesc`), чужой id → 404 + `DecisionPersistenceServiceTest` (3)
- [x] A07 не трогали — принят как риск
- [x] `mvn test` (43) / `mvn checkstyle:check` / `mvn spotless:check` зелёные; коммиты по задачам, не пушили
