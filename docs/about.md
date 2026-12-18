# ДЗ#3 «Настройка AI-ориентированной среды»

## Стек и суть
Веб-приложение для визуализации дерева последствий решений (эстетика TVA из «Локи»).
Стек: Java 17 · Spring Boot 3.3.5 · Maven · PostgreSQL (позже) · Thymeleaf/HTMX ·
JUnit 5 · Checkstyle · Spotless. Агент: OpenCode 1.19.0 на DeepSeek.

## Старт

Настройка окружения проведена. Начинаем с формирования простого Maven-проекта и скелета приложения

```md
Создай минимальный Maven-проект Spring Boot 3 (Java 17) в корне репозитория.

Требования:
- pom.xml: spring-boot-starter-web, spring-boot-starter-test, maven-checkstyle-plugin,
  spotless-maven-plugin, JUnit 5.
- Пакет ru.janeforjane.timeline.
- DecisionController: GET / — отдаёт статический index.html; POST /api/decision — принимает JSON
  {decision}, возвращает заглушку {branches: []}.
- DecisionService — заглушка бизнес-логики (пока без LLM, просто возвращает фиксированный ответ).
- Один JUnit 5 тест на DecisionService (имя should_..._when_...).
- src/main/resources/static/index.html — простая форма «введи решение → кнопка → показать заглушку».

Правила:
- Только SLF4J, никаких System.out.println.
- LLM-вызовы — только через service-слой (пока их нет, но не клади ничего LLM-шного в controller).
- Перед финишем запусти mvn test и mvn checkstyle:check, чтобы были зелёными.
- По завершении обнови docs/memory.md (сделано / решение / дальше / ловушки) и отметь чекбоксы в docs/plan.md.
```

![todo.png](screenshots/hw03/todo.png)

## Правило по путям + как проверили
Вложенный `src/main/java/ru/janeforjane/timeline/llm/AGENTS.md` действует только в модуле `llm/`.
Проверка: задача в `llm/` → агент сослался на `llm/AGENTS.md` (таймаут, fallback, structured output);
задача в `controller/` → этих правил не видел, руководствовался только глобальным `AGENTS.md`
(и отказался класть бизнес-логику в контроллер).
Скрины: `screenshots/hw03/embedded-agents-1.png`, `embedded-agents-2.png`, `embedded-agents-3.png`.

![embedded-agents-1.png](screenshots/hw03/embedded-agents-1.png)

![embedded-agents-2.png](screenshots/hw03/embedded-agents-2.png)

![embedded-agents-3.png](screenshots/hw03/embedded-agents-3.png)

## Навыки (по одной строке)
- `write-tests` (скилл, авто) — процедура написания JUnit-тестов по конвенции `should_..._when_...`.
- `/wrong-branch` (команда, ручная) — перенос незакоммиченных изменений с текущей ветки в новую.

## Скриншоты

Скрины этого ДЗ — docs/screenshots/hw03/.

1. Блокировка `.env` — `screenshots/hw03/permission-env-deny-1.png`, `permission-env-deny-2.png`.

![permission-env-deny-1.png](screenshots/hw03/permission-env-deny-1.png)

![permission-env-deny-2.png](screenshots/hw03/permission-env-deny-2.png)

2. Срабатывание линтера — `screenshots/hw03/linter-hook-works-1.png`, `linter-hook-works-2.png`.

![linter-hook-works-1.png](screenshots/hw03/linter-hook-works-1.png)

![linter-hook-works-2.png](screenshots/hw03/linter-hook-works-2.png)

3. Продолжение по памяти — `screenshots/hw03/mem-1.png`.

![mem-1.png](screenshots/hw03/mem-1.png)

4. Зелёный e2e-тест — `screenshots/hw03/e2e-green-1.png`, `screenshots/hw03/e2e-green-2.png`.

![playwright-todo.png](screenshots/hw03/playwright-todo.png)

![e2e-green-1.png](screenshots/hw03/e2e-green-1.png)

![e2e-green-2.png](screenshots/hw03/e2e-green-2.png)


---

# ДЗ#6 — агентно-ориентированный пайплайн (GSD)

## Что сделано (по 5 требованиям)

1. **GSD + документы проекта** — установлен `@opengsd/gsd-core` (локально, `--opencode`), проект инициализирован.
2. **Память** — `STATE.md` (GSD) + handoff `docs/plan.md` / `docs/memory.md`.
3. **Команды + hooks** — `/gsd-*`, плагин `gsd-core.js`, хуки GSD (+ свой `project-guard.ts`).
4. **Управление контекстом** — compaction + usage до/после.
5. **Discovery пройден** — требования и roadmap (`.planning/`).

## 1. GSD: установка и Discovery

**Шаг 0 — установка.** Из корня проекта:
```bash
npx @opengsd/gsd-core@latest --opencode --local
```
Перезапустить opencode → /gsd-help (появились команды /gsd-*).
команды /gsd-*

**Шаг 1 — карта кода.** /gsd-map-codebase → .planning/codebase/ (7 файлов: STACK, ARCHITECTURE, STRUCTURE, CONVENTIONS, TESTING, INTEGRATIONS, CONCERNS).
codebase map
![gsd-codebase-map.png](screenshots/hw06/gsd-codebase-map.png)

**Шаг 2 — настройка.** /gsd-settings → профиль моделей inherit (DeepSeek), TDD On, Auto-Advance Off, коммит .planning/ On, остальное дефолт.
настройки GSD
![gsd-settings.png](screenshots/hw06/gsd-settings.png)

**Шаг 3 — инициализация проекта.** /gsd-new-project → вопросы (Полный MVP, PostgreSQL сразу, вертикальный MVP) → созданы PROJECT.md, REQUIREMENTS.md (16 требований v1), ROADMAP.md (4 фазы), STATE.md.
артефакты / ROADMAP
![gsd-roadmap.png](screenshots/hw06/gsd-roadmap.png)

**Проверка результата.** 
mvn test и mvn checkstyle:check зелёные; 
.planning/config.json — inherit, auto_advance: false, tdd: true.

**Ключевые решения Discovery:**
- Объём v1 — **Полный MVP** (ввод → дерево → карта + история).
- **PostgreSQL сразу в v1** — история требует персистенции (таблицы `decision`, `node`, `edge`).
- Структура — **вертикальный MVP** (каждая фаза даёт сквозную возможность).
- Core Value — LLM-генерация и TVA-визуализация **равнозначны**.

## 2. Память + чекпойнты

Память агента реализована файлами, два механизма.

    Основной источник состояния GSD-фаз — STATE.md (пишет движок). 
    docs/memory.md/docs/plan.md — handoff для не-GSD задач и заметок.

### Механизм 1 — память GSD (детерминированная)
- Файлы: `.planning/STATE.md`, `ROADMAP.md`, `PROJECT.md`.
- Пишет: движок GSD (`gsd-tools`), НЕ модель.
- Триггер: запуск `/gsd-*` команд + хуки на события сессии (SessionStart, phase-boundary, graphify).


### Механизм 2 — handoff (по правилу AGENTS.md)
- Файлы: `docs/plan.md`, `docs/memory.md` (из ДЗ#3).
- Пишет: сама модель (LLM).
- Триггер: правило в `AGENTS.md` — «после каждой завершённой задачи отметь чекбокс и допиши memory.md».
- Наблюдение: за ДЗ#6 эти файлы не менялись — GSD пишет в свой `STATE.md`, а не сюда; 
   чтобы handoff обновился, агента нужно попросить явно:

    ![forced-memory-1.png](screenshots/hw06/forced-memory-1.png)

    ![forced-memory-2.png](screenshots/hw06/forced-memory-2.png)

### Демонстрация «сохранение → извлечение»
1. `/gsd-pause-work` — сохраняет состояние (чекпойнт).

    ![gsd-pause-work.png](screenshots/hw06/gsd-pause-work.png)

2. Новая сессия → `/gsd-resume-work` — восстанавливается с того же места.

   ![gsd-resume.png](screenshots/hw06/gsd-resume.png)


## 3. Быстрые команды + hooks

- Команды `/gsd-*` (установлены) + своя `/wrong-branch` (из ДЗ#3).
- Hooks: хуки GSD + свой плагин `project-guard.ts`.

## 4. Управление контекстом — автосжатие

- **Автосжатие** — встроенный compaction в opencode, включён по умолчанию.
  срабатывает автоматически, при приближении к лимиту.
  ![compaction-default-settings.png](screenshots/hw06/compaction-default-settings.png)
- **Принудительное сжатие (слэш-команда)** - встроенная команда compaction в opencode. 
   Инициирует сжатие контекста.
  
 Usage до и после compaction:

  ![usage-before-compact.png](screenshots/hw06/usage-before-compact.png)

![compaction.png](screenshots/hw06/compaction.png)

  ![usage-after-compact.png](screenshots/hw06/usage-after-compact.png)

Скрины этого ДЗ — docs/screenshots/hw06/.

---

# ДЗ#9 — проектирование UX, сборка design.md и экрана

## Что сделано

1. **DESIGN.md** (10 секций) в корне — атмосфера TVA, палитра, типографика, компоненты,
   5 состояний, AI UX, motion, референсы, запреты.
2. **Палитра и шрифты с источниками** — TVA-тема (github VanhGer/arch_TVA_theme):
   фон `#231F17`, золото `#E27D1F`, рамка `#EE9835`, ветки `#58A1B1`; шрифт JetBrains Mono.
3. **Референсы** (`design/references/`) — 21st.dev «Tidy Hierarchy Tree» (концепция раскладки,
   не код), TVA-тема, ASCII Мисс Минутки, TVA-скрины.
4. **Экран, собранный агентом по DESIGN.md** — single-page, plain HTML/CSS/JS (без React/Tailwind):
   4 экрана (Ready? → ввод → загрузка → ветвление), tidy-дерево (SVG-линии + HTML-узлы),
   лог-таблица с группировкой по «линии», HUD, рамка, фон-сетка, ASCII-маскот с анимацией.

## Ключевые решения

- Минимализм: без Firecrawl/Stitch/дизайн-критиков — палитру и референсы собрали вручную.
- 21st.dev → взяли **концепцию** (tidy-раскладка: x=уровень, y=лист), а не код (React/@tanstack/d3 — не наш стек).
- Дерево: горизонтально на ≥720px, **вертикально на <720px** (мобайл — естественный вертикальный скролл).
- AI UX: экран загрузки («searching» + прогресс-бар) закрывает задержку LLM; fallback-ветки при недоступности.

Техническое устройство фронтенда — `docs/frontend.md`

## GSD-процесс (discuss + plan)

UI-фаза прогнана через GSD-цикл (Фаза 2 «Дерево последствий»):
- `/gsd-discuss-phase 2` → `.planning/phases/02-derevo-posledstviy/02-CONTEXT.md` (решения D-01…D-21);
- `/gsd-plan-phase 2 --research` → `02-RESEARCH.md` + `02-01/02/03-PLAN.md` (3 плана, 6 задач) + `02-VALIDATION.md` (верификация PASSED);
- `STATE.md` / `ROADMAP.md` / `docs/plan.md` синхронизированы (Фаза 2: 3/3 плана, «Planned»).

## Продуктовый research

`docs/research.md` — 3 аналога (Tidy Hierarchy Tree, TVA-интерфейс, ASCII Мисс Минутки)
с осями «features / UX / UI» и явным «взяли / отвергли». Этот контекст ушёл агенту до сборки экрана.

## Скриншоты

Скрины этого ДЗ — docs/screenshots/hw09/.

UX-скрины — только ui-screen-*.png; скрины GSD/e2e из ДЗ#3/6 лежат в docs/screenshots/hw03/ и hw06/ и к этой секции не относятся.

- экран «Ready?» (десктоп)

![ui-screen-1.png](screenshots/hw09/ui-screen-1.png)

- экран «Ввод решения» (десктоп)

![ui-screen-2.png](screenshots/hw09/ui-screen-2.png)

- экран «Progress» (десктоп)

![ui-screen-3.png](screenshots/hw09/ui-screen-3.png)

- экран ветвления (десктоп)

![ui-screen-4.png](screenshots/hw09/ui-screen-4.png)

- экран «Ready?» (mobile)

![ui-screen-1-mobile.png](screenshots/hw09/ui-screen-1-mobile.png)

- экран «Ввод решения» (mobile)

![ui-screen-2-mobile.png](screenshots/hw09/ui-screen-2-mobile.png)

- экран «Progress» (mobile)

![ui-screen-3-mobile.png](screenshots/hw09/ui-screen-3-mobile.png)

- экран ветвления (mobile)

![ui-screen-4-mobile.png](screenshots/hw09/ui-screen-4-mobile.png)


## Вердикт (ручной чек экрана против DESIGN.md)

design-loop (субагент-критик) пропущен осознанно — вместо него ручная сверка:

- [x] палитра/шрифт совпадают (фон #231F17, золото #E27D1F, рамка #EE9835, ветки #58A1B1, JetBrains Mono)
- [x] рамка, фон-сетка, HUD, лог-таблица с группировкой по линии
- [x] маскот + движение + реплика на последний узел
- [x] состояния: ready / empty / loading / partial / error / success
- [x] AI UX: экран загрузки + fallback
- [x] дерево: tidy-раскладка, hover-подсветка, «сделать основной линией» → collapse
- [x] адаптив: горизонталь (десктоп) / вертикаль (мобайл)

## Как запустить и повторить проверку

```bash
mvn spring-boot:run    # http://localhost:8080
```
Флоу: Ready? → Enter → ввести решение → «Создать ветвление» → (загрузка) → дерево.
Дальше: клик по узлу строит 2 ветки; hover на конечный узел → «Сделать основной линией событий»;
клик на последний узел (глубина достигнута) → реплика маскота.

Проверки: 
```bash
mvn test #(e2e-тест проходит флоу)
mvn checkstyle:check # зелёные.
```

---

# ДЗ#12 — прототип → MVP, деплой на Amvera

## Что сделано

1. **MVP-фронт** — собран ранее (ДЗ#9): 4 экрана, tidy-дерево, лог-таблица, HUD, маскот, адаптив. По критерию «собран фронт MVP» закрыт.
2. **Health-эндпоинт** — `GET /api/health` → `{"status":"UP"}` (проверка живости, заготовка под health-check в ДЗ#18).
3. **Деплой на Amvera** — российский PaaS для JVM (прод-адрес ниже).
4. `amvera.yml` — конфиг сборки/запуска (JVM Maven 17, `clean package -DskipTests`, jarName, порт 8080).

## Почему не Vercel / shadcn

- Vercel — хостинг статики/JS (React/Next.js), а проект — **Java Spring Boot** (монолит: UI раздаёт тот же сервлет).
- Библиотеки быстрого прототипирования (shadcn/Tailwind) — не наш стек: осознанно **plain HTML/CSS/JS** (зафиксировано в ДЗ#9).
- Поэтому «захостить» реализовано на **Amvera** — это JVM-аналог Vercel.

## Как работает деплой

`git push amvera master` → Amvera собирает (Maven) и запускает (`java -jar`). Статика (`src/main/resources/static`) раздаётся из JAR автоматически. Секреты — во вкладке «Переменные» Amvera.

## Скриншоты

Скрины этого ДЗ — `docs/screenshots/hw12/`.

![deploy-main-screen.png](screenshots/hw12/deploy-main-screen.png)


## Прод

- **https://timeline-janeforjane.msk1.amvera.tech/** → экран Ready?
- `https://timeline-janeforjane.msk1.amvera.tech/api/health` → `{"status":"UP"}`

---

# ДЗ#15 — Backend: БД, auth/RLS, API, AI-фича

## Что сделано

1. **Схема данных** — 4 таблицы (`users`, `decision`, `node`, `edge`) + RLS; описана в `.planning/codebase/ARCHITECTURE.md`.
2. **PostgreSQL (Docker) + Flyway** — `docker-compose.yml` + миграции V1–V4 (схема, seed 2 юзеров, RLS, роль `app`).
3. **Auth + RLS** — JWT (HS256, stateless) + регистрация/вход; RLS-политики по `user_id` (fail-closed); негативный тест «B не видит A».
4. **CRUD API (TDD)** — `POST/GET /api/decisions` + бизнес-сценарий «регистрация → вход → расчёт → сохранить → переоткрыть».
5. **Фронт на живых данных** — экраны входа/регистрации, кнопка «Сохранить», «История»; реальный LLM (NeuralDeep).
6. **MCP** — агент подключён к БД через Postgres MCP (инспекция схемы/RLS).

## Ключевые решения

- **Auth**: JWT token-based (stateless) — без сессий/кук; пароль BCrypt, секрет в env.
- **RLS**: `FORCE ROW LEVEL SECURITY` + непривилегированная роль `app` (владелец-суперпользователь обходит RLS — обойдено).
- **LLM**: NeuralDeep (российский OpenAI-совместимый), `qwen3.6-35b-a3b`, structured output.
- **GSD**: пройден цикл discuss → plan → execute для Фаз 1 и 3 (артефакты в `.planning/phases/`).

## Скриншоты

Скрины этого ДЗ — `docs/screenshots/hw15/`.

Вход\регистрация вынесен на первую страницу:

![scenario-1.png](screenshots/hw15/scenario-1.png)

На экране ветвления добавлена возможность сохранить сценарий, посмотреть историю.
Ветки реально генерируют варианты (если есть доступ к провайдеру)

![scenario-2.png](screenshots/hw15/scenario-2.png)

Экран истории генераций пользователя

![scenario-3.png](screenshots/hw15/scenario-3.png)

## Как запустить и проверить

```bash
docker compose up -d                                   # PostgreSQL 16 (timeline + timeline_test)
mvn spring-boot:run -Dspring-boot.run.profiles=local   # http://localhost:8080
```
Флоу: вход (alice/password1) → ввод решения → дерево → «Сохранить расчёт» → «История».
Проверки: mvn test (25 зелёных), mvn checkstyle:check, mvn spotless:check.

---

# ДЗ#18 — Production-контур: CI/CD, качество, деплой

## Что сделано

1. **CI/CD** (п.5) — `.github/workflows/ci.yml`: Maven + JDK 17 + PostgreSQL-сервис + `mvn test`/`spotless:check`; branch protection (require PR + require status check `build`) — **мердж заблокирован при красном CI**.
2. **Review-агент** (п.1) — агент `reviewer` (`.opencode/agents/reviewer.md`) отревьюил PR: 1 blocker (браузер Playwright в CI) + 3 minor → blocker починен, PR прошёл ревью.
3. **Security-аудит** (п.2) — Dependabot (0 алертов) + агент `security-auditor` (OWASP Top 10): 0 blocker, 6 minor → 3 починены (ownership check, HS256, security-заголовки), 3 приняты как риск. Артефакты: `docs/security-audit-report.md` + `docs/security-audit-result.md`.
4. **Тесты error paths** (п.3) — 43 теста: JWT (invalid/expired/missing→401), 404, граница `final_summary`; вскрыты и починены 3 реальных бага (403→401, ложная проверка, сообщение при пустом вводе).
5. **e2e** (п.4) — Playwright, 3 сценария (happy path регистрация→дерево→сохранить→история→переоткрыть, неверный пароль, пустой ввод).
6. **Деплой + мониторинг** (п.6) — Amvera + managed PostgreSQL 16.8 (Superuser для RLS) + env-секреты (`JWT_SECRET`, `NEURALDEEP_API_KEY`, `DB_*`); Flyway-миграции; `/api/health`; мониторинг UptimeRobot (пинг каждые 5 мин → email при сбое).



## Ключевые решения

- **PR-флоу** вместо direct merge: `hw` → PR → CI → merge (гейт).
- **RLS на проде**: приложение ходит суперпользователем `postgres` (для `CREATE ROLE app` + `SET LOCAL ROLE app`), запросы к данным — под ролью `app` (RLS enforced).

## Скриншоты

Скрины этого ДЗ — `docs/screenshots/hw18/`.

![CI](screenshots/hw18/github-actions-success.png)
![merge blocked](screenshots/hw18/blocked-merge.png)
![review](screenshots/hw18/reviewer-report.png)
![dependabot](screenshots/hw18/no-open-alerts-dependabot.png)
![prod](screenshots/hw18/amwera-working-prod.png)
![health](screenshots/hw18/amwera-health.png)
![monitoring](screenshots/hw18/health-monitoring.png)

## Прод

- **https://timeline-janeforjane.msk1.amvera.tech/** → вход/регистрация → дерево → сохранить → история.
- `https://timeline-janeforjane.msk1.amvera.tech/api/health` → `{"status":"UP"}`.