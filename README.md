# timeline — карта временной линии

![main-page-2.png](docs/screenshots/hw09/main-page-2.png)

Учебный проект курса «AI-агенты». Веб-приложение для визуализации дерева последствий
при принятии решений (эстетика TVA из «Локи»): пользователь вводит решение, LLM генерирует
ветки-последствия (до 3 уровней), в конце — «карта временной линии».

Стек: Java 17 · Spring Boot 3.3.5 · Maven · PostgreSQL (позже) · Thymeleaf/HTMX ·
JUnit 5 · Checkstyle · Spotless. Агент разработки: OpenCode 1.19.0 (DeepSeek).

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


## Модуль 5 — Backend (ДЗ#15)

Добавлен backend: PostgreSQL (Docker) + Flyway-миграции, JWT-авторизация (регистрация/вход),
row-level security (RLS), CRUD `/api/decisions` (сохранить/история/открыть), реальный LLM (NeuralDeep),
фронт (вход/сохранить/история), агент подключён к БД через Postgres MCP.

Запуск:
```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## Текущее состояние: Модуль 6 — Production-контур (ДЗ#18)

- CI/CD: GitHub Actions (`.github/workflows/ci.yml`) — тесты/spotless на каждый PR, мердж заблокирован при падении (branch protection).
- Независимые агенты: `reviewer` (code-ревью) + `security-auditor` (OWASP Top 10).
- Security: Dependabot (0 алертов) + OWASP Top 10 (0 blocker, 3 minor починены, 3 приняты как риск).
- 43 теста (error paths + e2e 3 сценария).
- Деплой: Amvera + managed PostgreSQL 16.8.

Прод: **https://timeline-janeforjane.msk1.amvera.tech/** · Health: `/api/health` → `{"status":"UP"}`.

- Мониторинг: `/api/health` пингуется UptimeRobot каждые 5 мин → уведомление на email при сбое.

Артефакты (прямые ссылки):
- [Скриншот зелёного CI](docs/screenshots/hw18/github-actions-success.png)
- [Отчёт security-аудита](docs/security-audit-result.md)
- [Мониторинг UptimeRobot](docs/screenshots/hw18/health-monitoring.png)