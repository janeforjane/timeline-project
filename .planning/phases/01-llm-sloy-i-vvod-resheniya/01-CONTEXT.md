# Phase 1: LLM-слой и ввод решения - Context

**Gathered:** 2026-12-06
**Status:** Ready for planning

<domain>
## Phase Boundary

Фаза доставляет **реальный LLM-слой** в пакете `llm/` и **валидацию ввода решения**. Пользователь вводит текст решения, бэкенд вызывает реальный OpenAI-совместимый API (NeuralDeep) и возвращает две настоящие LLM-сгенерированные ветки-последствия в структурированном виде; при недоступности/таймауте LLM — шаблонные ветки по правилам (не ошибка сервера). Плюс: кэш вызовов по хэшу (узел + уровень) и лимит вызовов на сессию. Бэкенд остаётся одноэндпоинтовым (`POST /api/decision`); UI-дерево (ДЗ#9) не переписывается — контракт ответа расширяется совместимо.

Заглушка `LlmClient` (демо-ветки про кота) заменяется на реальный вызов. БД/auth в эту фазу НЕ входят (это Фаза 3).

</domain>

<decisions>
## Implementation Decisions

### Провайдер и API (все решения даны пользователем — не переспрашивать)
- **D-01:** Провайдер — **NeuralDeep**, OpenAI-совместимый API. Base URL `https://api.neuraldeep.ru/v1`, модель `qwen3.6-35b-a3b` (free-тариф, РФ, reasoning включён). Константы baseUrl/модель читаются из конфигурации (env-переменные), а не зашиваются в код.
- **D-02:** API-ключ `sk-...` берётся из env-переменной `NEURALDEEP_API_KEY` — НЕ хранится в репозитории, НЕ логируется. — **Reversibility:** reversible.
- **D-03:** HTTP-клиент — **Spring `RestClient`** (синхронный, без тяжёлых SDK вроде openai-java/spring-ai). — **Reversibility:** costly — замена на `WebClient`/OkHttp затронет весь `llm/`-слой.
- **D-04:** Structured output через `response_format {"type":"json_object"}` (допустима `json_schema` + `strict:true`). Ответ читается из `choices[0].message.content` (JSON-строка); поле `reasoning_content` — отдельное, игнорируется.
- **D-05:** Контракт ответа LLM: `{branches: [{consequence, next_dilemma?}], final_summary?}`. На уровне 3 — `final_summary` вместо `next_dilemma`. Ответ парсится в DTO-`record` (не в сырую JSON-строку) — LLM-03.
- **D-06:** Таймаут на каждый внешний вызов LLM обязателен (LLM-02).
- **D-07:** Fallback: при недоступности/таймауте/непарсируемом ответе LLM возвращаются шаблонные ветки по правилам (LLM-04). Пометка «шаблонно» доходит до UI (поле `template`/аналогичное в ответе).
- **D-08:** Кэш по хэшу (узел + уровень): повторный одинаковый запрос к тому же узлу и уровню не выполняет новый внешний вызов — возвращается кэшированный результат (LLM-05).
- **D-09:** Лимит LLM-вызовов на сессию + `GET /v1/limits` для контроля квоты. При превышении лимита — понятное сообщение вместо бесконечной генерации (LLM-06).
- **D-10:** Один LLM-вызов на узел (не «всё дерево сразу»); глубина 3 / ширина 2 — продуктовое ограничение, зафиксировано в PROJECT.md.

### Контракт API и вход
- **D-11:** INP-01 — ввод решения и запуск кнопкой: уже реализовано в UI (ДЗ#9); бэкенд-контракт `POST /api/decision` `{decision}` сохраняется.
- **D-12:** INP-02 — пустой/пробельный ввод не отправляется. Клиентская валидация (`trim` в `app.js`) уже есть; добавляется **серверная** валидация: blank → HTTP 400 с понятным сообщением.
- **D-13:** Ответ `POST /api/decision` эволюционирует из `{branches: string[]}` в структурированный `{branches: [{consequence, next_dilemma?}]}` (LLM-01, ROADMAP success-criterion 1). Существующий фронт (`app.js` читает `branches` как строки узла) должен остаться работоспособным: минимальная совместимая адаптация фронта (читать `consequence`) входит в фазу; координация с ДЗ#9-фронтом обязательна. — **Reversibility:** costly — изменение формы ответа задевает опубликованный клиентский контракт (`fetchBranches` в `app.js`); правка малая, но согласованная.
- **D-14:** DTO-слой: ввести `Branch` (record: `consequence`, `nextDilemma`/`finalSummary`) и обновить `DecisionResponse` на список `Branch`. Ответы парсятся через Jackson (уже в classpath от `spring-boot-starter-web`).

### Границы фазы (явные)
- **D-15:** НЕ тянуть БД/auth (Фаза 3), НЕ менять раскладку/визуал дерева (Фаза 2/ДЗ#9). Контроллер не вызывает LLM напрямую — только `service → llm`.
- **D-16:** Структура пакетов: `controller/` (валидация, приём/ответ), `service/` (оркестрация, кэш, лимит, fallback-оркестрация), `llm/` (реальный вызов, таймаут, парсинг в DTO). Кэш/лимит — сервисный слой (не `llm/`), т.к. это бизнес-логика сессии.

### the agent's Discretion
- Точные имена env-переменных и ключей конфигурации (`NEURALDEEP_API_KEY`, `NEURALDEEP_BASE_URL`, `NEURALDEEP_MODEL`, `NEURALDEEP_TIMEOUT`) агент фиксирует сам; значения по умолчанию из D-01/D-06.
- Тексты шаблонных веток fallback и формулировка сообщения о превышении лимита — на усмотрение агента.
- Форма хранения лимита/счётчика сессии (in-memory, scope сессии) — агент выбирает; БД запрещена (D-15).
- Конкретный выбор `json_object` vs `json_schema+strict` — агент фиксирует; приоритет — `json_object` (проще), `json_schema` только если провайдер требует strict.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Требования и роадмап
- `.planning/ROADMAP.md` — Phase 1 goal, success criteria (5 пунктов), `Depends on: Nothing`.
- `.planning/REQUIREMENTS.md` — INP-01, INP-02, LLM-01…LLM-06 (тексты требований).
- `.planning/PROJECT.md` — core value, constraints, key decisions.

### Конвенции и правила модуля
- `AGENTS.md` (корень) — стек, пакеты, слои `controller → service → llm`, тесты `should_..._when_...`, SLF4J-only, запреты.
- `src/main/java/ru/janeforjane/timeline/llm/AGENTS.md` — правила модуля `llm/`: вызовы только здесь, всегда таймаут, всегда fallback, парсинг в DTO (structured output).

### Текущий код (заглушка, которую заменяем)
- `src/main/java/ru/janeforjane/timeline/llm/LlmClient.java` — заглушка (демо-ветки), заменяется на реальный вызов.
- `src/main/java/ru/janeforjane/timeline/service/DecisionService.java` — оркестрация, вызывает `llmClient.generate(decision)`.
- `src/main/java/ru/janeforjane/timeline/controller/DecisionController.java` — `POST /api/decision`, binding `DecisionRequest`.
- `src/main/java/ru/janeforjane/timeline/controller/dto/DecisionRequest.java`, `DecisionResponse.java` — records.
- `src/main/resources/static/app.js` — фронт-контракт: `fetchBranches` шлёт `{decision}`, читает `data.branches` как массив строк; catch → локальный fallback + `template:true`.

### Память и карта кода
- `docs/memory.md` — ловушки (checkstyle/records, JDK21 vs release17, Playwright chromium, stop-by-PID).
- `.planning/codebase/ARCHITECTURE.md`, `.planning/codebase/STRUCTURE.md` — скелет слоёв.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `LlmClient` (`llm/LlmClient.java`): `@Component`, метод `generate(String) → List<String>` — точка замены на реальный вызов; сигнатура может расшириться, но слой `llm/` остаётся единственной границей внешнего I/O.
- `DecisionService` (`service/DecisionService.java`): constructor injection `LlmClient`, `generateBranches(String) → List<String>` — место оркестрации кэша/лимита/fallback.
- `DecisionController` + `controller/dto/*`: `record DecisionRequest(String decision)`, `record DecisionResponse(List<String> branches)` — обновить под D-13/D-14.
- Jackson (`ObjectMapper`) уже в classpath (spring-boot-starter-web) — для парсинга structured output.

### Established Patterns
- Слои `controller → service → llm`; LLM-вызовы только через `service`; constructor injection; DTO как `record`; только SLF4J (без `System.out`); checkstyle + spotless (AOSP, 120-символов, `allowEmptyTypes` для records).
- Тесты JUnit 5 `should_..._when_...`; Playwright e2e — единственный способ проверки UI (не браузерный MCP).

### Integration Points
- `POST /api/decision` — единственный эндпоинт, который дёргает фронт; ответ `{branches}` читается в `app.js` (`fetchBranches`).
- Секреты/конфиг читаются из env (`application.yml`/`application.properties` в `src/main/resources/` — сейчас отсутствуют, создать); `.env` и `application-local.yml` — gitignored, агентом не читаются.

</code_context>

<specifics>
## Specific Ideas

- Эстетика TVA не меняется в этой фазе (бэкенд); палитра/шрифт/ASCII — из DESIGN.md, не трогать.
- Fallback-ветки должны быть семантически нейтральными и не «про кота» (замена демо-заглушки); помечаться как шаблонные.

</specifics>

<deferred>
## Deferred Ideas

- Персистентность дерева/карты (PostgreSQL, таблицы `decision`/`node`/`edge`) — Фаза 3.
- Авторизация/многопользовательность — вне scope (single-user).
- Адаптация UI под `final_summary` (итог на уровне 3, GRPH-03) — Фаза 2; здесь только контракт `final_summary` в DTO.
- `GET /v1/limits` — читать и логировать/предупреждать при исчерпании квоты; полная интеграция метрик — за рамками.

</deferred>

---

*Phase: 1-LLM-слой и ввод решения*
*Context gathered: 2026-12-06*
