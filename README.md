# timeline — AI-дерево последствий решений

![главный экран](docs/screenshots/final/banner.png)

Веб-приложение для визуализации **дерева последствий** при принятии решений (эстетика TVA из «Локи»):
пользователь вводит решение, LLM генерирует ветки-последствия (3 уровня × 2 ветки: 1 → 2 → 4 → 8),
результат сохраняется как «карта временной линии».

## Функциональность

- **Ввод решения** → LLM строит дерево последствий.
- **«Священная линия»** — выбранный путь, остальные ветки «рассыпаются».
- **Сохранение + история** — расчёт сохраняется и открывается повторно.
- **Регистрация/вход (JWT)** + **row-level security (RLS)** — каждый видит только свои решения.
- **AI-фича** — NeuralDeep (российский OpenAI-совместимый), structured output, кэш/лимит/fallback.

## Стек

Java 17 · Spring Boot 3 · PostgreSQL 16 · Flyway · JWT+RLS · NeuralDeep (LLM) ·
plain HTML/CSS/JS (без React) · GitHub Actions (CI/CD) · Amvera (PaaS) · Playwright (e2e).

## Запуск (локально)

```bash
docker compose up -d                                      # PostgreSQL 16 (базы timeline + timeline_test)
mvn spring-boot:run -Dspring-boot.run.profiles=local     # http://localhost:8080
```

Тестовые пользователи: `alice` / `password1`, `bob` / `password2`. Тесты: `mvn test`.

## Прод

- **https://timeline-janeforjane.msk1.amvera.tech/**
- Health: `/api/health` → `{"status":"UP"}`

## Скриншоты

4 экрана: «Ready?» → ввод решения → searching → ветвление.

![ready](docs/screenshots/hw09/ui-screen-1.png)
![ввод](docs/screenshots/hw09/ui-screen-2.png)
![загрузка](docs/screenshots/hw09/ui-screen-3.png)
![ветвление](docs/screenshots/final/timeline-screen.png)

## Документация

- Дизайн — `DESIGN.md`
- Handoff-пакет (PRD / User Stories / acceptance criteria) — `docs/handoff.md`
- Описание проекта — `docs/project-description.md`
- Подробный отчёт по модулям — `docs/about.md`
- История этапов разработки — `docs/modules.md`

## Как разрабатывался проект

Проект собран кодинг-агентами (OpenCode + DeepSeek) по GSD-циклу (Discuss → Plan → Execute → Verify → Ship):
TDD (43 теста + e2e), независимые агенты `reviewer` и `security-auditor`, CI/CD с гейтом мерджа,
фоновая петля (ночной workflow). Подробности и кейсы «проблема → решение» — `docs/about.md`.
