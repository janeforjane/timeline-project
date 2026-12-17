# Память между сессиями (ведёт worker)

> Читай в начале сессии, дописывай после каждой завершённой задачи.

## Сделано
- Скелет Maven-проекта Spring Boot 3.3.5 (Java 17), пакет `ru.janeforjane.timeline`.
- `TimelineApplication`, `DecisionController` (POST `/api/decision` → `{branches: []}`), DTO `DecisionRequest`/`DecisionResponse` (records).
- `DecisionService` подключил `LlmClient` (constructor injection) — теперь возвращает fallback-ветки `["Шаблонная ветка A", "Шаблонная ветка B"]` вместо пустого списка.
- `src/main/resources/static/index.html` — форма «введи решение → построить линию → показать заглушку» (fetch на `/api/decision`).
- e2e-тест `DecisionPageE2eTest` (Playwright Java 1.65.1, `@SpringBootTest` RANDOM_PORT): открывает `/`, заполняет `#decision`, кликает submit, парсит `#result` и проверяет непустой `branches`.
- `mvn test`, `mvn checkstyle:check` — зелёные (2 теста).
- GSD-пайплайн установлен, проект инициализирован: `.planning/PROJECT.md`, `REQUIREMENTS.md` (16 v1-требований), `ROADMAP.md` (4 фазы, режим MVP), `STATE.md`.
- Конфиг GSD (`/gsd-settings`): `model_profile=inherit`, TDD on, commit_docs on, branching none, worktrees off.
- `/gsd-pause-work` — handoff `.planning/.continue-here.md` + `.planning/HANDOFF.json`.
- ДЗ#9 (hw/09-ux): переработан фронт под DESIGN.md — single-page (`static/index.html` + `app.js` + `styles.css`), 4 экрана (Ready?/Ввод/Загрузка/Ветвление), tidy-дерево на SVG-линиях + HTML-узлах, клик по узлу → +2 ветки, hover→подсветка пути→«сделать основной линией»→dissolve, лог-таблица, HUD, рамка, сетка, ASCII Мисс Минутки, prefers-reduced-motion, адаптив. Бэкенд не тронут. e2e-тест обновлён (2 теста), `mvn test` + `mvn checkstyle:check` зелёные.
- Доработки фронта: `--tree-pad` поднят (десктоп 130px / моб 85px) чтобы корень не обрезался; узлы обрезаны до 4 строк (`-webkit-line-clamp`) с `title`-тултипом, текст выровнен влево; `--row-gap` 120px/104px. Лог-таблица группируется по «линии» (`line` = dotted-путь от корня `1.2.1`, поле в `makeNode`, сортировка вставкой по `dataset.line`, шапка `location`→`line`). Маскот — персонаж в правом нижнем углу, стоит на верхней границе лог-таблицы (`bottom:172px`, z-index 10, opacity 1 + text-shadow-свечение, font 5px; `.log-wrap` получила фикс. `height:150px` чтобы край таблицы был детерминирован); speech-bubble `#bubble` — слева сверху от маскота (`right:330/bottom:400`), хвостик `::after` вниз к маскоту, реплика при клике на финальный узел, автоскрытие ~3с.
- Маскот «оживлён»: обёртка `.mascot-wrap` (absolute) + два `<pre>` (базовый `miss-minutes.txt` и blink-кадр `miss-minutes-blink.txt` поверх, top/left 0). Анимации: sway `translateY ±2px/4s`, blink (opacity 0→1 на ~0.16s каждые ~4s), pulse (drop-shadow 3px↔9px/3s). `prefers-reduced-motion` отключает всё + `display:none` для blink-кадра. На мобильном маскот скрыт (`.mascot-wrap display:none`).
- Моргание не срабатывало: blink-кадр накладывался поверх базового, но базовый оставался видимым (opacity 1), поэтому тонкие `-` (закрытые глаза) не перекрывали `@`-глаза. Фикс: базовый кадр тоже анимируется (`mascot-blink-hide`, opacity→0 в окно моргания) — кадры меняются местами, а не накладываются.
- Дерево адаптивное: на `max-width: 720px` — вертикальная ориентация (`vertical = matchMedia(...).matches` в `renderTree`/`drawEdge`; в vertical x=слоты×rowGap, y=уровни×colGap; SVG-локоть `M p.x y1 V my H c.x V y2` с отступом `--node-height/2`). Перерисовка при переключении брейкпоинта через `matchMedia(...).addEventListener('change', ...)`. Маскот на мобайле скрыт (`display:none` для `.mascot`/`.mascot-blink`). Проверено Playwright-пробой: desktop root→child по горизонтали, mobile/resize root→child по вертикали (RESIZED == MOBILE).
- ДЗ#12 (hw/12-mvp): health-эндпоинт для Amvera — `HealthController` `GET /api/health` → 200 `{"status":"UP"}` (Map, без БД/LLM/авторизации) + юнит-тест `HealthControllerTest` (`@WebMvcTest` + MockMvc).
- ДЗ#15 (hw/15-backend), Фаза 1 — реальный LLM-слой: `LlmClient` на Spring `RestClient` (синхронный, `SimpleClientHttpRequestFactory` с read/connect таймаутами) к NeuralDeep (`https://api.neuraldeep.ru/v1`, модель `qwen3.6-35b-a3b`, `response_format json_object`). Двухэтапный парсинг structured output: envelope `ChatCompletionResponse` → `choices[0].message.content` → `LlmBranchesResponse` (`@JsonProperty` для `next_dilemma`/`final_summary`). Контракт ответа: `{branches:[{consequence,next_dilemma?}], template}`; `DecisionRequest(decision, level)`. Fallback на шаблонные ветки (`template=true`) при `LlmUnavailableException`. Кэш `ConcurrentHashMap<CacheKey(node,level)>` + лимит `AtomicInteger` (sessionLimit) + `getRemainingQuota()` best-effort — всё в `service/`, не в `llm/`. Валидация blank→400, лимит→429. Фронт `fetchBranches(decision, level)` мапит `consequence`. Тесты: 18 (DecisionControllerTest 4, LlmClientTest 4, DecisionServiceTest 7, HealthControllerTest 1, e2e 2 на `@MockBean`-заглушке). `mvn test` + `mvn checkstyle:check` + `mvn spotless:check` зелёные.
- ДЗ#15 (hw/15-backend), Фаза 3 — персистентность + auth/RLS: PostgreSQL 16 (docker-compose `timeline` + `timeline_test`), Flyway V1-V4 (users/decision/node/edge + seed alice/bob + RLS-политики + роль `app`). JWT HS256 (jjwt 0.12.6 + Spring Security): register/login + `JwtFilter` (Bearer → user_id). RLS через `SET LOCAL ROLE app` + `SET LOCAL app.user_id` в транзакции (`ConnectionCallback`) — приложение подключается суперпользователем `timeline`, но перед запросами переключается на непривилегированную роль `app`, чтобы RLS применялась. CRUD `/api/decisions` (Spring Data JDBC). Тесты 24 (auth 3, persistence через business-flow + RLS-изоляцию, e2e). `mvn test`/`checkstyle`/`spotless` зелёные.
- ДЗ#18 (hw/18-deploy), тесты (пункты 3+4): дожаты error paths/границы + e2e. Добавлено: `JwtFilterTest` (unit: валидный/невалидный/истёкший/пустой), `SecurityErrorPathIntegrationTest` (401 invalid/expired/missing + 404 несуществующий id), `LlmClientTest` граница уровня (final_summary на level 3 vs next_dilemma на level<3), 3 e2e в `DecisionPageE2eTest` (happy path с регистрацией, ошибка входа, пустой ввод). Фронт: `#input-error` — сообщение при пустом вводе решения. Итог 37 тестов, `mvn test`/`checkstyle`/`spotless` зелёные.
- ДЗ#18 (hw/18-deploy), security-фиксы по docs/security-audit-report.md (3 minor): A02 `JwtService.signWith(key, Jwts.SIG.HS256)` (алгоритм закреплён явно); A05 `SecurityConfig.http.headers` → `contentTypeOptions()` + `frameOptions(deny)` (X-Content-Type-Options/X-Frame-Options); A01 прикладная проверка владельца в `DecisionPersistenceService` — `findAllByUserIdOrderByCreatedAtDesc(userId)` и `findByIdAndUserId(id, userId)` (чужой id → 404), второй слой поверх RLS. A07 не трогали (принят как риск). Тесты +6: `JwtServiceTest` (header alg=HS256), `SecurityHeadersIntegrationTest` (2 заголовка), `DecisionPersistenceServiceTest` (unit: свой/чужой/list). Итог 43 теста, `mvn test`/`checkstyle`/`spotless` зелёные.

## Решения
- Спринг 3.3.5 как стабильная ветка 3.x; компиляция под Java 17 (`java.version=17`), в среде установлен JDK 21 — работает через `release`.
- Checkstyle: свой конфиг `config/checkstyle/checkstyle.xml`; версия checkstyle поднята до 10.17.0 (иначе `WhitespaceAround` ломается на records). Разрешены `_` в именах методов (`^[a-z][a-zA-Z0-9_]*$`) под конвенцию `should_..._when_...`.
- `allowEmptyTypes=true` в `WhitespaceAround`, чтобы пустые тела records `{}` не ругались.
- Spotless: googleJavaFormat AOSP + removeUnusedImports.
- GET `/` отдаёт static `index.html` автоматически через Spring Boot (welcome page), явный маппинг в контроллере не нужен.
- SLF4J-логгер только в сервисе; в контроллере LLM-логики нет.
- Playwright Java добавлен как test-зависимость (`com.microsoft.playwright:playwright`), браузеры ставятся через `mvn org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install chromium"`.
- e2e-тест парсит ответ через Jackson `ObjectMapper` (Jackson уже в classpath от spring-boot-starter-web).
- Объём v1 — полный MVP (ввод → дерево → карта + история), PostgreSQL сразу в v1.
- Core Value: LLM-генерация и TVA-визуализация равнозначны.
- `model_profile=inherit` — сессия opencode/DeepSeek, тиры Anthropic не применимы.
- Деплой — российский PaaS для JVM (Amvera или аналог), fat jar без Docker (вместо TimeWeb Cloud).
- Структура фаз — Vertical MVP (вертикальные срезы).
- Health-эндпоинт вынесен в отдельный `HealthController` (не в `DecisionController`), чтобы `@WebMvcTest(HealthController.class)` не тянул `DecisionService`; тело — `Map.of("status","UP")` вместо record/DTO (эндпоинт разовый, тривиальный).

## Дальше
- Фаза 1 (GSD): реальный LLM-слой в `llm/` (OpenAI-совместимый вызов с таймаутом + structured output + fallback по правилам из `llm/AGENTS.md`) + валидация ввода.
- Фаза 2: дерево последствий 3×2 (TVA-эстетика).
- Фаза 3: PostgreSQL (таблицы `decision`/`node`/`edge`).
- Фаза 4: карта линии + история.
- ДЗ#12: деплой на Amvera — залить fat jar, проверить `GET /api/health` (200, `{"status":"UP"}`) как liveness-чек.

## Решения по Фазе 5 (ДЗ#9, hw/09-ux)
- Фронт разбит на три файла: `static/index.html` + `static/app.js` + `static/styles.css` (plain, без React/Tailwind/npm).
- HUD IP — фейковый фикс-адрес (декорация), бэкенд не меняем и внешние API не дёргаем.
- Экран загрузки — искусственная минимальная пауза ~800 мс, чтобы ретро прогресс-бар был видим (заглушка отвечает мгновенно).
- Бэкенд остаётся заглушкой: `POST /api/decision → {branches}`. `LlmClient` пользователь вручную заменил на hardcoded demo-ветки (про кота) — длинные строки ломали checkstyle, а тесты на текст «Шаблонная ветка A/B» падали (см. Ловушки).
- Дерево: tidy-раскладка на vanilla JS (x=уровень, y=слот листа, внутренний узел=середина детей); SVG рисует только линии, узлы — абсолютные HTML-div (проще перенос текста/hover/клик).
- Лог-таблица формируется на клиенте из событий кликов (последствие + реальное время + line-путь ветвления).

## Ловушки
- Checkstyle 9.3 (дефолт maven-checkstyle-plugin 3.5.0) не понимает records — `WhitespaceAround` падает на `{}`; фикс — checkstyle 10.x + `allowEmptyTypes`.
- `LineLength`, `FileTabCharacter`, `RegexpSingleline` (System.out) живут под `Checker`, а не `TreeWalker`.
- Тестовый метод с `_` не проходит стандартный паттерн `MethodName` — нужен свой format.
- В среде JDK 21, а не 17 — держать `java.version=17` в pom и не завязываться на 21-фичи.
- Playwright Java при первом `Playwright.create()` качает НЕ только chromium, а Firefox и WebKit тоже — первый прогон `mvn test` занял ~9 мин. После кэширования браузеров — секунды. В чистом CI нужно явно ставить только `install chromium` заранее.
- Playwright MCP (opencode) по умолчанию ищет канал `chrome` (`/opt/google/chrome/chrome`), которого нет — для скриншотов через MCP нужен `install chrome` или `--browser chromium`; e2e-тест на Java этот момент не затрагивает.
- `~/.gsd/defaults.json` (глобальные дефолты GSD) не сохраняются — opencode запрещает доступ к внешним директориям (`external_directory` deny). Фикс: разрешить `~/.gsd/**` в `.opencode/opencode.json`.
- pkill -f по шаблону имени совпадает с собственной shell-командой → вешает; гасить процессы по PID.
- Playwright MCP не запускает браузер (нужен chrome-канал) — скрины делает пользователь вручную;
    агент проверяет UI только через Playwright Java e2e.
- `LlmClient` вручную изменён пользователем на hardcoded demo-ветки (про кота) с длинными строками →
    checkstyle `LineLength` падает, а тесты, завязанные на конкретный текст «Шаблонная ветка A/B», ломаются.
    Фикс: разбил длинные строки (содержимое сохранено), тесты перевёл на контракт (size==2 / node-count), а не на текст.
- `@Component @ConfigurationProperties` на record не связывает свойства — Spring пытается автовайрить
    конструкторные параметры record как бины (`NoSuchBeanDefinitionException: String apiKey`).
    Фикс: убрать `@Component`, добавить `@ConfigurationPropertiesScan` на `TimelineApplication`
    (конструкторный биндинг record). `SimpleClientHttpRequestFactory` НЕ имеет геттеров таймаутов —
    для проверки «таймаут > 0» читать приватные поля `readTimeout`/`connectTimeout` (int мс) через reflection.
- RLS не срабатывает, если приложение подключается суперпользователем (postgres-образ создаёт
    POSTGRES_USER как bootstrap-superuser → обходит RLS даже с `FORCE ROW LEVEL SECURITY`; демотировать
    bootstrap-юзер нельзя — «permission denied to alter role ... bootstrap user must have SUPERUSER»).
    Фикс: непривилегированная роль `app` (миграция V4: `CREATE ROLE app NOLOGIN` + GRANT) и
    `SET LOCAL ROLE app` + `SET LOCAL app.user_id` в транзакции перед запросом.
- `current_setting('app.user_id')` без `missing_ok` бросает «unrecognized configuration parameter»,
    когда GUC не установлен — в RLS-политике использовать `current_setting('app.user_id', true)` (fail-closed).
- Testcontainers против Docker 29: «client version 1.32 is too old. Minimum supported API version is 1.44» —
    testcontainers 1.19/1.20 слал старый API. Фикс (по решению пользователя): отказаться от Testcontainers,
    подключаться к локальному PG из docker-compose (отдельная тест-база `timeline_test`).
- Spring Security 6 (stateless JWT, без httpBasic/formLogin) по умолчанию отдаёт **403** на запрос
    к `authenticated()` эндпоинту без валидного токена, а не 401. Фронт `apiFetch` редиректит на экран
    входа только по `status===401` — при истёкшем токене ре-аут не срабатывал. Фикс: в `SecurityConfig`
    явный `exceptionHandling(authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))`.
- Пустой лямбда-блок `(req, res) -> {}` падает по checkstyle (`WhitespaceAround` + `EmptyBlock`).
    В тестах фильтра использовать `org.springframework.mock.web.MockFilterChain` вместо пустой лямбды.