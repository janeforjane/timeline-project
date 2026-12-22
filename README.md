# timeline — карта временной линии

![main-page-2.png](docs/screenshots/hw09/main-page-2.png)

Учебный проект курса «AI-агенты». Веб-приложение для визуализации дерева последствий
при принятии решений (эстетика TVA из «Локи»): пользователь вводит решение, LLM генерирует
ветки-последствия (до 3 уровней), в конце — «карта временной линии».

Стек: Java 17 · Spring Boot 3.3.5 · Maven · PostgreSQL 16 · plain HTML/CSS/JS (без React) ·
JUnit 5 · Checkstyle · Spotless · JWT+RLS · NeuralDeep (LLM) · GitHub Actions · Amvera.
Агент разработки: OpenCode 1.19.0 (DeepSeek).

Полное описание проекта — `docs/project-description.md`.
Настройка AI-среды и скриншоты — `docs/about.md`.

## Как ориентироваться в репозитории

- `AGENTS.md` — инструкции для агента (стек, команды, конвенции, запреты).
- `src/main/java/ru/janeforjane/timeline/llm/AGENTS.md` — правило, действующее только на модуль `llm/`.
- `DESIGN.md` — дизайн-спека экрана (атмосфера, цвета, типографика, компоненты, состояния, motion).
- `design/references/` — референсы дизайна (TVA-тема, tidy-tree, ASCII Мисс Минутки).
- `src/main/resources/static/` — фронт (single-page `index.html` + `styles.css` + `app.js` + ASCII-маскот).
- `.opencode/` — скилл `write-tests`, команда `/wrong-branch`, плагин-hooks `project-guard.ts`,
  конфиг прав `opencode.json`.
- `docs/plan.md` + `docs/memory.md` — память агента между сессиями (handoff).
- `docs/about.md` — подробно о настройке среды + скриншоты.

## Запуск

```bash
mvn spring-boot:run    # http://localhost:8080
```

## Модуль 2 — GSD

В проект внедрён GSD-пайплайн (Git. Ship. Done): фазы Discuss → Plan → Execute → Verify → Ship,
артефакты в `.planning/` (PROJECT / REQUIREMENTS / ROADMAP / STATE), память между сессиями.

- Установка GSD : `npx @opengsd/gsd-core@latest --opencode --local`
- Команды: `/gsd-help`, `/gsd-progress`, `/gsd-new-project`, `/gsd-onboard`, `/gsd-discuss-phase`, `/gsd-plan-phase`, `/gsd-execute-phase`, `/gsd-verify-work`
- Roadmap проекта — 4 фазы (LLM+ввод → Дерево → Персистентность → Карта+история): `.planning/ROADMAP.md`
- Память — `STATE.md` / `CONTEXT.md` + handoff (`docs/plan.md`, `docs/memory.md`); чекпойнты — `/gsd-pause-work` / `/gsd-resume-work`
- Hooks — хуки GSD + свой `project-guard.ts`
- Управление контекстом — встроенное автосжатие opencode (compaction);

Подробный отчёт по ДЗ и инструкция «как повторить проверку» — `docs/about.md`.

## Модуль 3 — UX, ДЗ#9

Фронтенд переработан под `DESIGN.md`: single-page без React/Tailwind/npm (plain HTML + CSS + vanilla JS).

- 4 экрана: «Ready?» (Enter → дальше) → «Ввод» (терминал + «Создать ветвление») → «Загрузка»
  (ретро прогресс-бар) → «Ветвление» (дерево + лог-таблица + HUD + рамка + сетка + маскот).
- Дерево: tidy-раскладка (уровни = колонки, листья равномерно), SVG-линии + HTML-узлы;
  клик по узлу → `POST /api/decision` → +2 ветки (данные — заглушка); hover на лист → подсветка
  пути → «Сделать основной линией событий» (dissolve) → «Вернуться к ветвлению».
- Лог-таблица группируется по «линии» (dotted-путь), sticky-заголовок; HUD (дата/время/IP-заглушка).
- ASCII-маскот Мисс Минутки с анимациями (sway/blink/pulse), speech-bubble с репликами.
- Адаптив: на мобильном (`<720px`) дерево становится вертикальным, маскот скрыт;
  уважает `prefers-reduced-motion`.
- Бэкенд — заглушка (`DecisionService` → `LlmClient`), `POST /api/decision → {branches}`.
- Проверка: `mvn test` (unit + e2e Playwright) и `mvn checkstyle:check` зелёные.

## Модуль 4 — MVP и деплой (ДЗ#12)

Приложение задеплоено на Amvera (российский PaaS для JVM):

- Прод: **https://timeline-janeforjane.msk1.amvera.tech/**
- Health: `/api/health` → `{"status":"UP"}`

Деплой — `git push amvera master` (Amvera собирает Maven и запускает `java -jar`).
Конфиг — `amvera.yml`; статика раздаётся из JAR; секреты — во вкладке «Переменные» Amvera.


## Текущее состояние: Модуль 5 — Backend (ДЗ#15)

Добавлен backend: PostgreSQL (Docker) + Flyway-миграции, JWT-авторизация (регистрация/вход),
row-level security (RLS), CRUD `/api/decisions` (сохранить/история/открыть), реальный LLM (NeuralDeep),
фронт (вход/сохранить/история), агент подключён к БД через Postgres MCP.

Запуск:
```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## Модуль 6 — Production-контур (ДЗ#18)

- CI/CD: GitHub Actions (`.github/workflows/ci.yml`) — тесты/spotless на каждый PR, branch protection (мердж заблокирован при красном CI).
- Независимые агенты: `reviewer` (code-ревью) + `security-auditor` (OWASP Top 10).
- Security: Dependabot (0 алертов) + OWASP Top 10 (0 blocker, 3 minor починены, 3 приняты как риск).
- 43 теста (unit + error paths + RLS-негатив) + e2e Playwright (3 сценария).
- Деплой: Amvera + managed PostgreSQL 16.8. Мониторинг: UptimeRobot (пинг `/api/health` каждые 5 мин → email).

Прод: **https://timeline-janeforjane.msk1.amvera.tech/** · Health: `/api/health` → `{"status":"UP"}`.

## Модуль 7 — Фоновая петля и агентный процесс (ДЗ#21)

### Фоновая петля (ночной workflow)

- `.github/workflows/ci.yml` запускается по `schedule` (ежедневно 02:00 UTC) и вручную (`workflow_dispatch`).
- По расписанию выполняется: `mvn test` (unit + error paths + RLS-негатив) + spotless + установка Playwright chromium.
- Аудит CVE-зависимостей — отдельно через Dependabot (GitHub → Security).
- Где смотреть результаты: GitHub → вкладка **Actions** → workflow «CI».
- Успешный запуск: https://github.com/janeforjane/timeline-project/actions/runs/51045652204 ([скрин](docs/screenshots/final/ci-succeed.png))

### Агентный процесс (несколько агентов → одна задача)

Доработка из модуля качества (ДЗ#18): независимые агенты дали замечания, агент-исполнитель
их исправил, повторная проверка пройдена:

- `reviewer` — 1 blocker (не установлен браузер Playwright в CI) + 3 minor → blocker + 1 minor починены;
- `security-auditor` (OWASP Top 10) — 6 minor → 3 починены (проверка владельца, pin HS256, security-заголовки), 3 приняты как риск;
- агент-исполнитель внёс исправления → `mvn test` (43) / checkstyle / spotless зелёные → повторно прошёл.

Артефакты: `docs/security-audit-report.md`, `docs/security-audit-result.md`, `.opencode/agents/reviewer.md`, `.opencode/agents/security-auditor.md`.
