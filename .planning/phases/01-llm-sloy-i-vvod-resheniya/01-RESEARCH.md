# Phase 1: LLM-слой и ввод решения — Research

**Researched:** 2026-12-06
**Domain:** Реальный LLM-слой (OpenAI-совместимый HTTP-клиент Spring RestClient + structured output + fallback + кэш + лимит) и серверная валидация ввода
**Confidence:** HIGH для фактов о коде (прочитаны локально в этой сессии); MEDIUM для паттернов Spring RestClient / OpenAI-API (training knowledge — веб-поиск отключён, см. Assumptions Log)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Провайдер и API (решения даны пользователем — не переспрашивать)
- **D-01:** Провайдер — **NeuralDeep**, OpenAI-совместимый API. Base URL `https://api.neuraldeep.ru/v1`, модель `qwen3.6-35b-a3b` (free-тариф, РФ, reasoning включён). Константы baseUrl/модель читаются из конфигурации (env-переменные), а не зашиваются в код.
- **D-02:** API-ключ `sk-...` берётся из env-переменной `NEURALDEEP_API_KEY` — НЕ хранится в репозитории, НЕ логируется. — Reversibility: reversible.
- **D-03:** HTTP-клиент — **Spring `RestClient`** (синхронный, без тяжёлых SDK вроде openai-java/spring-ai). — Reversibility: costly — замена на WebClient/OkHttp затронет весь `llm/`-слой.
- **D-04:** Structured output через `response_format {"type":"json_object"}` (допустима `json_schema` + `strict:true`). Ответ читается из `choices[0].message.content` (JSON-строка); поле `reasoning_content` — отдельное, игнорируется.
- **D-05:** Контракт ответа LLM: `{branches: [{consequence, next_dilemma?}], final_summary?}`. На уровне 3 — `final_summary` вместо `next_dilemma`. Ответ парсится в DTO-`record` (не в сырую JSON-строку) — LLM-03.
- **D-06:** Таймаут на каждый внешний вызов LLM обязателен (LLM-02).
- **D-07:** Fallback: при недоступности/таймауте/непарсируемом ответе LLM возвращаются шаблонные ветки по правилам (LLM-04). Пометка «шаблонно» доходит до UI (поле `template`/аналогичное в ответе).
- **D-08:** Кэш по хэшу (узел + уровень): повторный одинаковый запрос к тому же узлу и уровню не выполняет новый внешний вызов — возвращается кэшированный результат (LLM-05).
- **D-09:** Лимит LLM-вызовов на сессию + `GET /v1/limits` для контроля квоты. При превышении лимита — понятное сообщение вместо бесконечной генерации (LLM-06).
- **D-10:** Один LLM-вызов на узел (не «всё дерево сразу»); глубина 3 / ширина 2 — продуктовое ограничение (PROJECT.md).

#### Контракт API и вход
- **D-11:** INP-01 — ввод решения и запуск кнопкой: уже реализовано в UI (ДЗ#9); бэкенд-контракт `POST /api/decision` `{decision}` сохраняется.
- **D-12:** INP-02 — пустой/пробельный ввод не отправляется. Клиентская валидация (`trim` в `app.js`) уже есть; добавляется **серверная** валидация: blank → HTTP 400 с понятным сообщением.
- **D-13:** Ответ `POST /api/decision` эволюционирует из `{branches: string[]}` в структурированный `{branches: [{consequence, next_dilemma?}]}` (LLM-01, ROADMAP success-criterion 1). Существующий фронт (`app.js` читает `branches` как строки узла) должен остаться работоспособным: минимальная совместимая адаптация фронта (читать `consequence`) входит в фазу. — Reversibility: costly.
- **D-14:** DTO-слой: ввести `Branch` (record: `consequence`, `nextDilemma`/`finalSummary`) и обновить `DecisionResponse` на список `Branch`. Ответы парсятся через Jackson (уже в classpath от `spring-boot-starter-web`).

#### Границы фазы (явные)
- **D-15:** НЕ тянуть БД/auth (Фаза 3), НЕ менять раскладку/визуал дерева (Фаза 2/ДЗ#9). Контроллер не вызывает LLM напрямую — только `service → llm`.
- **D-16:** Структура пакетов: `controller/` (валидация, приём/ответ), `service/` (оркестрация, кэш, лимит, fallback-оркестрация), `llm/` (реальный вызов, таймаут, парсинг в DTO). Кэш/лимит — сервисный слой (не `llm/`), т.к. это бизнес-логика сессии.

### the agent's Discretion
- Точные имена env-переменных и ключей конфигурации (`NEURALDEEP_API_KEY`, `NEURALDEEP_BASE_URL`, `NEURALDEEP_MODEL`, `NEURALDEEP_TIMEOUT`) агент фиксирует сам; значения по умолчанию из D-01/D-06.
- Тексты шаблонных веток fallback и формулировка сообщения о превышении лимита — на усмотрение агента.
- Форма хранения лимита/счётчика сессии (in-memory, scope сессии) — агент выбирает; БД запрещена (D-15).
- Конкретный выбор `json_object` vs `json_schema+strict` — агент фиксирует; приоритет — `json_object` (проще), `json_schema` только если провайдер требует strict.

### Deferred Ideas (OUT OF SCOPE)
- Персистентность дерева/карты (PostgreSQL, таблицы `decision`/`node`/`edge`) — Фаза 3.
- Авторизация/многопользовательность — вне scope (single-user).
- Адаптация UI под `final_summary` (итог на уровне 3, GRPH-03) — Фаза 2; здесь только контракт `final_summary` в DTO.
- `GET /v1/limits` — читать и логировать/предупреждать при исчерпании квоты; полная интеграция метрик — за рамками.
</user_constraints>

## Project Constraints (from AGENTS.md)

Директивы, обязательные для планировщика и исполнителя (источники: корневой `AGENTS.md` и `llm/AGENTS.md`, прочитаны в этой сессии):

- **Стек:** Java 17, Spring Boot 3.3.5, Maven, PostgreSQL, Thymeleaf/HTMX или минимальный JS. LLM — российский агрегатор (OpenAI-совместимый API), structured output.
- **Пакет:** `ru.janeforjane.timeline`. Слои `controller/` → `service/` → `llm/` (+ planned `repository/`). LLM-вызовы — **только** через `service/` (не из контроллера); только SLF4J (без `System.out.println`).
- **Тесты:** JUnit 5, имена `should_..._when_...`. Перед коммитом — `mvn test` и `mvn checkstyle:check` зелёные.
- **Линтер:** Checkstyle 10.17.0 `[VERIFIED: pom.xml:59]` — `LineLength` 120 `[VERIFIED: config/checkstyle/checkstyle.xml:13-15]`, запрет `System.out/err` `[VERIFIED: config/checkstyle/checkstyle.xml:17-20]`, `MethodName` допускает `_` (паттерн `^[a-z][a-zA-Z0-9_]*$`) `[VERIFIED: config/checkstyle/checkstyle.xml:49-51]`, `allowEmptyTypes` для records `[VERIFIED: config/checkstyle/checkstyle.xml:35-37]`. Spotless googleJavaFormat AOSP `[VERIFIED: pom.xml:82-89]`.
- **Запрещено агенту:** читать/менять/коммитить `.env`, `application-local.yml`, `target/`, `.git/` `[VERIFIED: .gitignore:41-42]`; выполнять `rm -rf`, `git push --force`, `git reset --hard`; коммитить с падающими тестами/линтером; вызывать LLM напрямую из `controller/`.
- **Модульное правило `llm/AGENTS.md`:** вызовы LLM только в `llm/`, всегда таймаут, всегда fallback, парсинг в DTO (structured output) — `[VERIFIED: src/main/java/ru/janeforjane/timeline/llm/AGENTS.md:6-10]`.
- **Остановка приложения:** только по PID (`ss -ltnp | grep :8080` → `kill <PID>`); запрещён `pkill -f "spring-boot:run"` / `pkill -f "TimelineApplication"`.
- **UI-проверка:** e2e-тестом (Playwright Java, `mvn test`), НЕ через браузерный MCP. PNG-скриншоты делает пользователь вручную.
- **Язык:** все артефакты/документация — на русском; структурные заголовки GSD не менять.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| INP-01 | Пользователь вводит текст решения и запускает построение линии кнопкой | D-11: уже реализовано в UI. `POST /api/decision {decision}` сохраняется; фронт `createRoot()` → `fetchBranches(text)` `[VERIFIED: src/main/resources/static/app.js:330-350]`. Фаза не переписывает ввод — заменяет заглушку `LlmClient` на реальный вызов. |
| INP-02 | Пустой ввод валидируется и не отправляется | D-12: клиентская валидация (`trim` + ранний return) уже есть `[VERIFIED: src/main/resources/static/app.js:330-336]`. Добавляется серверная: blank → HTTP 400 с понятным сообщением (см. Pattern 3). |
| LLM-01 | LLM возвращает 2 ветки-последствия в `{branches: [{consequence, next_dilemma?}]}` | D-05/D-14: `Branch` record + `DecisionResponse(List<Branch>, boolean template)`; LLM-ответ парсится в DTO. Системный промпт требует ровно 2 ветки (ширина 2). |
| LLM-02 | Каждый внешний вызов LLM выполняется с таймаутом | D-06: `RestClient` с read/connect таймаутом (Pattern 1). Таймаут из конфига `NEURALDEEP_TIMEOUT`. |
| LLM-03 | Ответ LLM парсится в DTO через structured output, а не как сырая JSON-строка | D-04/D-05: `response_format json_object`; envelope-`record` для OpenAI-ответа + `ObjectMapper.readValue(content, ...)` во внутренний DTO (Pattern 2). |
| LLM-04 | При недоступности LLM используются шаблонные ветки по правилам (fallback) | D-07: сервисный слой ловит исключения `llm/` и возвращает шаблонные ветки + `template=true` (не 500). Тексты — семантически нейтральные, не «про кота». |
| LLM-05 | Вызовы LLM кэшируются по хэшу (узел + уровень) | D-08: `ConcurrentHashMap` в `DecisionService`, ключ = (текст узла, уровень). Требует `level` в запросе (см. Open Question OQ-1). |
| LLM-06 | Действует лимит LLM-вызовов на сессию | D-09: in-memory счётчик в сервисе + понятное сообщение при превышении; `GET /v1/limits` — best-effort чтение квоты + warn. |

Примечание по трассировке: GRPH-01…03 / PERS-01…02 / MAP-01…02 / HIST-01…02 относятся к Фазам 2–4 и в эту фазу не входят (REQUIREMENTS.md Traceability `[VERIFIED: REQUIREMENTS.md:74-90]`).
</phase_requirements>

## Summary

Фаза 1 заменяет заглушку LLM на **реальный OpenAI-совместимый вызов** к NeuralDeep и добавляет **серверную валидацию ввода**. Ключевой факт, подтверждённый чтением кода: бэкенд-скелет уже есть и корректен по слоям (`DecisionController → DecisionService → LlmClient`), но `LlmClient` — жёсткая заглушка, возвращающая `["тестовый вариант 1", "тестовый вариант 2"]` `[VERIFIED: src/main/java/ru/janeforjane/timeline/llm/LlmClient.java:13-16]`, а `DecisionResponse` — `List<String>` `[VERIFIED: DecisionResponse.java:5]`. Фронт (`app.js`) уже шлёт `{decision}` и читает `data.branches` как массив строк `[VERIFIED: app.js:69-82]`, поэтому эволюция ответа в `{branches:[{consequence,...}]}` требует **минимальной согласованной адаптации фронта** (D-13).

Второй ключевой факт: **текущий запрос `{decision}` не несёт `level`**, а требования LLM-05 (кэш по «узел + уровень») и D-05 (на уровне 3 — `final_summary` вместо `next_dilemma`) нуждаются в знании уровня на бэкенде. Это главный пробел, который планировщик обязан закрыть (см. Open Question OQ-1) — расширить `DecisionRequest` необязательным `level` (обратно-совместимо, контракт `{decision}` сохраняется по D-11).

**Фаза НЕ добавляет ни одной новой Maven-зависимости**: `RestClient` (Spring Framework 6.1, входит в `spring-boot-starter-web`), Jackson `ObjectMapper` (там же `[VERIFIED: pom.xml:29-31]`), таймауты через JDK `SimpleClientHttpRequestFactory`, валидация — ручная `isBlank()`. Это согласуется с D-03 («без тяжёлых SDK») и духом проекта (минимальный стек).

**Primary recommendation:** Реализовать `LlmClient` на `RestClient` (read-таймаут ~30s, `response_format json_object`, парсинг envelope + внутренний DTO) с fallback, а кэш/лимит/оркестрацию — в `DecisionService`; расширить `DecisionRequest` полем `level` и `DecisionResponse` полем `template`; обновить два существующих теста (они конструируют `LlmClient` напрямую и сломаются) и добавить unit-тесты на fallback/кэш/лимит/парсинг + серверную валидацию 400.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Приём `POST /api/decision`, биндинг DTO | API / Backend (`controller/`) | — | `DecisionController.decide()` — единственная точка HTTP-входа `[VERIFIED: DecisionController.java:20-24]`; без бизнес-логики. |
| Серверная валидация blank → 400 | API / Backend (`controller/`) | — | D-12/D-16: валидация в `controller/`; нет LLM-вызовов в контроллере. |
| Реальный LLM-вызов (HTTP, таймаут) | API / Backend (`llm/`) | — | D-16 + `llm/AGENTS.md`: единственная граница внешнего I/O `[VERIFIED: llm/AGENTS.md:6-10]`. |
| Structured-output парсинг в DTO | API / Backend (`llm/`) | — | D-05/LLM-03: `llm/` парсит `choices[0].message.content` в `record`; `service/` видит готовый `List<Branch>`. |
| Fallback-оркестрация | API / Backend (`service/`) | `llm/` (кидает исключение) | D-07/D-16: сервис ловит `RestClientException`/ошибку парсинга и подставляет шаблонные ветки. |
| Кэш по (узел + уровень) | API / Backend (`service/`) | — | D-08/D-16: бизнес-логика сессии, не внешний I/O — живёт в сервисе. |
| Лимит вызовов на сессию | API / Backend (`service/`) | — | D-09/D-16: счётчик — бизнес-логика сессии, не `llm/`. |
| Чтение квоты `GET /v1/limits` | API / Backend (`llm/`) | `service/` (логирование решения) | Внешний I/O — `llm/`; решение «что делать с квотой» — сервис. |
| Адаптация фронта (читать `consequence`) | Browser / Client | — | D-13: `fetchBranches` мапит `branch.consequence` в строку узла `[VERIFIED: app.js:69-82]`. |

## Standard Stack

Фаза **не добавляет внешних зависимостей в `pom.xml`**. Используется существующий стек + встроенные компоненты Spring.

### Core
| Компонент | Версия | Роль | Почему стандарт |
|-----------|--------|------|-----------------|
| Spring Boot | 3.3.5 `[VERIFIED: pom.xml:10]` | Рантайм, auto-config, встроенный Tomcat | Зафиксировано в AGENTS.md/`pom.xml`. |
| Java | 17 `[VERIFIED: pom.xml:21]` | Рантайм (компиляция `--release 17`, среда JDK 21) | PROJECT.md Constraint. |
| Spring `RestClient` | входит в Boot 3.3.5 (Framework 6.1.x) | HTTP-клиент к NeuralDeep | D-03: синхронный, без SDK; наследник `RestTemplate`. `[ASSUMED]` — встроен в `spring-web`, доступен без новых зависимостей. |
| Jackson `ObjectMapper` | входит в `spring-boot-starter-web` | Парсинг structured output | D-14 `[VERIFIED: pom.xml:29-31]` — `spring-boot-starter-web` уже в classpath. |
| `SimpleClientHttpRequestFactory` (JDK) | входит в `spring-web` | Connect/read таймауты без стороннего HTTP-клиента | Избегает добавления Apache HttpClient5; достаточно для синхронного вызова. `[ASSUMED]` |
| SLF4J + Logback | входит в Spring Boot | Логирование (запрет `System.out`) | AGENTS.md; паттерн уже в коде `[VERIFIED: DecisionService.java:12]`. |
| Maven | 3.8.7 (среда) | Сборка | Единственный инструмент сборки проекта. |

### Supporting
| Компонент | Версия | Роль | Когда используется |
|-----------|--------|------|---------------------|
| JUnit 5 | (`spring-boot-starter-test`) `[VERIFIED: pom.xml:34-36]` | Unit-тесты | Новые unit-тесты `should_..._when_...` (fallback/кэш/лимит/парсинг). |
| Mockito | (входит в starter-test) | Мок `LlmClient`/`RestClient` в тестах | Изоляция сервиса от сети. `[ASSUMED]` — `spring-boot-starter-test` включает Mockito. |
| Playwright (Java) | 1.65.1 `[VERIFIED: pom.xml:24]` | e2e-проверка UI | `DecisionPageE2eTest` — единственный способ проверки UI. |
| Checkstyle | 10.17.0 `[VERIFIED: pom.xml:59]` | Линтер | `mvn checkstyle:check` перед коммитом. |
| Spotless | 2.43.0 `[VERIFIED: pom.xml:23]` | Форматирование | `mvn spotless:check` (quality gate). |

### Alternatives Considered
| Вместо | Можно было | Трейдофф |
|--------|-----------|----------|
| `RestClient` (выбрано, D-03) | `WebClient` (реактивный) / OkHttp / openai-java / spring-ai | Отвергнуто: реактивность/тяжёлые SDK не нужны для одного синхронного вызова; D-03 закрепляет `RestClient`. |
| JDK `SimpleClientHttpRequestFactory` (выбрано) | Apache `HttpClient5` (`HttpComponentsClientHttpRequestFactory`) | HttpClient5 даёт тонкую настройку, но требует новой зависимости; JDK-фабрики достаточно для connect/read таймаутов. |
| Ручная валидация `isBlank()` (рекомендовано) | `spring-boot-starter-validation` + `@NotBlank` | Bean Validation даёт декларативность, но тянет новую зависимость; для одного поля ручная проверка + `ResponseStatusException(400)` проще и согласуется с «минимальным стеком». |
| `response_format json_object` (выбрано) | `json_schema` + `strict:true` | `json_object` проще (D-04); `json_schema` — только если NeuralDeep потребует strict (дискреция агента). |

**Проверка версий:** версии фреймворков взяты из `pom.xml` (прочитан в этой сессии). Новых пакетов устанавливать не нужно. Среда: JDK 21.0.13 (компиляция `--release 17`), Maven 3.8.7 — проверено командой `java -version`/`mvn -version` в этой сессии.

**Рекомендуемые ключи конфигурации (дискреция агента, см. Assumptions Log A5):**
```
NEURALDEEP_API_KEY   (обязателен, D-02)
NEURALDEEP_BASE_URL  = https://api.neuraldeep.ru/v1
NEURALDEEP_MODEL     = qwen3.6-35b-a3b
NEURALDEEP_TIMEOUT   = 30s (read-таймаут)
```
В `src/main/resources/` сейчас **нет** `application.yml`/`application.properties` `[VERIFIED: ARCHITECTURE.md:142]` + `find` по `src` не нашёл конфиг-файлов — их необходимо создать (D-01: не зашивать в код). `application-local.yml` — gitignored, агентом не читается `[VERIFIED: .gitignore:42]`.

## Package Legitimacy Audit

**Не применимо — фаза не устанавливает внешних пакетов.** `RestClient`, Jackson `ObjectMapper`, `SimpleClientHttpRequestFactory` — встроены в `spring-boot-starter-web` (уже в `pom.xml` `[VERIFIED: pom.xml:29-31]`). Единственный потенциально новый пакет — `spring-boot-starter-validation` — **не рекомендуется** (см. Alternatives Considered: ручная валидация). Пакетов, обнаруженных через WebSearch, нет (веб-поиск отключён `[VERIFIED: config.json:6-12]`), поэтому слоп-рисков нет.

**Packages removed due to [SLOP] verdict:** none
**Packages flagged as suspicious [SUS]:** none

## Architecture Patterns

### System Architecture Diagram

```
[Браузер: ввод решения + Enter/клик]
        │  fetchBranches(decision, level) → POST /api/decision {decision, level}
        ▼
┌─────────────────────────────────────────────────────────────┐
│  DecisionController.decide()   (API / Backend)              │
│    • bind DecisionRequest(decision, level)                  │
│    • валидация: blank → 400 (ResponseStatusException)       │
│    • delegate → decisionService.generateBranches(...)       │
└──────────────────────────────┬──────────────────────────────┘
                               ▼
┌─────────────────────────────────────────────────────────────┐
│  DecisionService.generateBranches(decision, level)          │
│    • кэш: ConcurrentHashMap<CacheKey(node,level), List>     │
│        hit? → вернуть кэш (без внешнего вызова)             │
│    • лимит: счётчик сессии; превышен → сообщение (не 500)   │
│    • вызов llmClient.generate(...)                          │
│    • catch Exception → fallback-ветки + template=true       │
└──────────────────────────────┬──────────────────────────────┘
                               ▼
┌─────────────────────────────────────────────────────────────┐
│  LlmClient.generate(decision, level)   (llm/)               │
│    • RestClient POST {baseUrl}/chat/completions             │
│      headers: Authorization: Bearer $NEURALDEEP_API_KEY     │
│      body: {model, messages[{system,user}],                 │
│              response_format:{type:json_object}}            │
│    • read/connect timeout (NEURALDEEP_TIMEOUT)              │
│    • parse envelope → choices[0].message.content (JSON str) │
│    • ObjectMapper → LlmBranchesResponse{branches[], ...}    │
│    • throw on timeout/4xx/5xx/parse-error → service fallback│
└──────────────────────────────┬──────────────────────────────┘
                               ▼
        [NeuralDeep: https://api.neuraldeep.ru/v1]
        (внешняя граница; недоступна → исключение → fallback)
```

Обратный путь: `LlmClient` возвращает `List<Branch>` → сервис собирает `DecisionResponse(List<Branch>, boolean template)` → Jackson сериализует `{branches:[{consequence,nextDilemma?}], template:bool}` → `app.js` мапит `branch.consequence` в строку узла.

### Recommended Project Structure
```
src/main/java/ru/janeforjane/timeline/
├── controller/
│   ├── DecisionController.java        # POST /api/decision + blank→400
│   └── dto/
│       ├── DecisionRequest.java       # record(String decision, Integer level)
│       ├── DecisionResponse.java      # record(List<Branch> branches, boolean template)
│       └── Branch.java                # record(String consequence, String nextDilemma, String finalSummary)
├── service/
│   └── DecisionService.java           # кэш (ConcurrentHashMap) + лимит + fallback-оркестрация
├── llm/
│   ├── LlmClient.java                 # RestClient + таймаут + парсинг structured output
│   ├── LlmProperties.java             # @ConfigurationProperties(prefix="neuraldeep")
│   └── dto/                           # (опц.) LlmBranchesResponse / ChatCompletionResponse records
├── TimelineApplication.java           # + @ConfigurationPropertiesScan (или @EnableConfigurationProperties)
└── (repository/ — НЕ в этой фазе, D-15)

src/main/resources/
├── application.yml                    # СОЗДАТЬ: neuraldeep.* настройки, ${NEURALDEEP_*} env
└── static/app.js                      # минимальная правка: слать level, читать consequence

src/test/java/ru/janeforjane/timeline/
├── service/DecisionServiceTest.java   # переписать (мок LlmClient): fallback/кэш/лимит
├── controller/DecisionControllerTest.java  # НОВЫЙ: @WebMvcTest blank→400
└── controller/DecisionPageE2eTest.java     # обновить (см. Validation Architecture)
```

### Pattern 1: RestClient с таймаутом (синхронный, без SDK)
**Что:** один сконфигурированный `RestClient`-бин, JDK-фабрика с connect/read таймаутами, base URL из конфига.
**Когда использовать:** единственный способ внешнего LLM-I/O (D-03/D-06); инжектится в `LlmClient`.
**Пример (скелет, проверить по javadoc Spring Framework 6.1 на исполнении):**
```java
// llm/LlmClient.java (схема; [ASSUMED] — API RestClient/SimpleClientHttpRequestFactory)
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

// в конструкторе или @Bean:
SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
factory.setConnectTimeout(Duration.ofSeconds(5));
factory.setReadTimeout(props.timeout());            // NEURALDEEP_TIMEOUT (напр. 30s)
this.restClient = RestClient.builder()
        .baseUrl(props.baseUrl())                    // https://api.neuraldeep.ru/v1
        .requestFactory(factory)
        .build();

// в generate():
String raw = restClient.post()
        .uri("/chat/completions")
        .header("Authorization", "Bearer " + props.apiKey())  // НЕ логировать
        .contentType(MediaType.APPLICATION_JSON)
        .body(chatRequest)                          // {model, messages, response_format}
        .retrieve()
        .body(String.class);                        // throw RestClientException/ResourceAccessException
```
**Ключ к fallback:** обернуть вызов в `try/catch` (ловя `RestClientException` и `Exception` широко) и перебрасывать вверх как доменное исключение → сервис подставляет шаблонные ветки. Таймаут порождает `ResourceAccessException` (обёртка `SocketTimeoutException`). `[ASSUMED]`

### Pattern 2: Structured output — двухэтапный парсинг в DTO
**Что:** (1) распарсить envelope OpenAI-ответа в `record`; (2) взять `choices[0].message.content` (JSON-строку) и `ObjectMapper.readValue` во внутренний DTO. `reasoning_content` — отдельное поле, игнорируется (D-04).
**Когда использовать:** LLM-03/D-05 — не работать с сырой JSON-строкой в сервисе.
**Пример (скелет):**
```java
// Envelope (OpenAI-совместимый формат) — [ASSUMED]
record ChatCompletionResponse(List<Choice> choices) {}
record Choice(Message message) {}
record Message(String content, @JsonProperty("reasoning_content") String reasoningContent) {}

// Внутренний контракт LLM (D-05) — поля snake_case → @JsonProperty обязателен
record LlmBranchesResponse(
        List<LlmBranch> branches,
        @JsonProperty("final_summary") String finalSummary) {}
record LlmBranch(
        String consequence,
        @JsonProperty("next_dilemma") String nextDilemma) {}

// парсинг:
ChatCompletionResponse envelope = objectMapper.readValue(raw, ChatCompletionResponse.class);
String content = envelope.choices().get(0).message().content();  // JSON-строка
LlmBranchesResponse parsed = objectMapper.readValue(content, LlmBranchesResponse.class);
return parsed.branches();   // List<LlmBranch> → List<Branch> (public DTO)
```
**Важно (Jackson):** по умолчанию Jackson НЕ мапит `next_dilemma`/`final_summary` в `nextDilemma`/`finalSummary` — нужны `@JsonProperty`. Spring Boot auto-config `ObjectMapper` имеет `FAIL_ON_UNKNOWN_PROPERTIES=false`, поэтому лишние поля (`reasoning_content` внутри content) не ломают парсинг. `[ASSUMED]`

### Pattern 3: Серверная валидация blank → 400 (без Bean Validation)
**Что:** ручная проверка `decision` в контроллере; пустой/пробельный → `ResponseStatusException(400)`.
**Когда использовать:** INP-02/D-12; избегает добавления `spring-boot-starter-validation`.
**Пример (схема):**
```java
@PostMapping("/api/decision")
public DecisionResponse decide(@RequestBody DecisionRequest request) {
    if (request.decision() == null || request.decision().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Решение не может быть пустым");          // 400 с понятным сообщением
    }
    int level = request.level() == null ? 0 : request.level();
    return decisionService.generateBranches(request.decision(), level);
}
```
**Альтернатива:** `@NotBlank` + `@Valid` (требует `spring-boot-starter-validation`) — см. Alternatives Considered. `[ASSUMED]`

### Anti-Patterns to Avoid
- **Вызов LLM из `controller/`:** прямое использование `LlmClient` в `DecisionController` нарушает `llm/AGENTS.md` и D-16 (только `service → llm`). Существующий контроллер уже корректен `[VERIFIED: DecisionController.java:14-24]`.
- **Логирование API-ключа:** `Authorization: Bearer sk-...` и `NEURALDEEP_API_KEY` не должны попадать в логи (D-02). Использовать только SLF4J с маскировкой ключа; checkstyle запрещает `System.out` `[VERIFIED: checkstyle.xml:17-20]`.
- **`innerHTML` для LLM-текста:** весь текст веток (контролируемый LLM, потенциально вредоносный) выводится через `textContent` в `app.js` `[VERIFIED: app.js:228]` — не вводить `innerHTML` для данных (XSS).
- **Блокирующий вызов без таймаута:** `RestClient` без read-таймаута при зависшем NeuralDeep заблокирует поток запроса (нарушение D-06 / `llm/AGENTS.md`).
- **Кэш в `llm/`:** переносить `ConcurrentHashMap` в `LlmClient` — неверно (D-16: кэш/лимит — бизнес-логика сессии, живёт в `service/`).
- **Возврат `final_summary` как `next_dilemma`:** на уровне 3 контракт меняется (D-05); не путать поля — `Branch.finalSummary` против `Branch.nextDilemma`.

## Don't Hand-Roll

| Проблема | Не строить самому | Использовать | Почему |
|----------|-------------------|--------------|--------|
| HTTP-клиент к OpenAI-API | Свой HTTP-клиент на `HttpURLConnection` | Spring `RestClient` (D-03) | Обработка заголовков/кодов/ошибок/ретраев — готовая; свой клиент = лишние баги и нестабильность. |
| Таймауты | Ручной `Thread`/`Future` с таймером | `SimpleClientHttpRequestFactory.setReadTimeout/setConnectTimeout` | Встроено в Spring; D-06. |
| JSON-парсинг | Ручной разбор `String`/`regex` | Jackson `ObjectMapper` + DTO-`record` (D-14) | Regex по JSON = хрупко; Jackson уже в classpath `[VERIFIED: pom.xml:29-31]`. |
| Structured output | Свободный текст + ручное «угадывание» полей | `response_format json_object` + `@JsonProperty` DTO | D-04/LLM-03; гарантия формы ответа на стороне провайдера. |
| Валидация ввода | Самописный validator-фреймворк | Ручной `isBlank()` + `ResponseStatusException(400)` | Для одного поля Bean Validation — избыток (см. Alternatives). |
| Кэш/лимит | Кастомный cache-фреймворк / Redis | `ConcurrentHashMap` + `AtomicInteger` (in-memory) | D-15/D-16: single-user, БД запрещена; in-memory достаточно на v1. |
| Fallback-тексты | Генерация «на лету» в контроллере | Константы шаблонных веток в сервисе | D-07: детерминированные, семантически нейтральные, помеченные `template=true`. |

**Key insight:** Внешний I/O и бизнес-правила разделены жёстко: `llm/` отвечает только за «поговорить с NeuralDeep и вернуть распарсенные ветки (или кинуть исключение)», а `service/` — за «когда кэшировать, когда лимитить, когда подставлять шаблон». Это прямое следствие D-16 и `llm/AGENTS.md`; смешение этих обязанностей — главный источник багов в этой фазе.

## Runtime State Inventory

> Раздел обязателен только для rename/refactor/migration фаз. **Эта фаза — зелёное поле (greenfield) с заменой одной заглушки**, не rename/refactor: кода, который переезжает/переименовывается с затронутым рантайм-состоянием, нет.

| Category | Items Found | Action Required |
|----------|-------------|------------------|
| Stored data | None — БД отсутствует (PostgreSQL — Фаза 3, D-15). | — |
| Live service config | None — внешних сервисов с конфигом в UI/БД нет. | — |
| OS-registered state | None — systemd/pm2/Task Scheduler не используются. | — |
| Secrets/env vars | `NEURALDEEP_API_KEY` — новый, читается из env; `.env`/`application-local.yml` gitignored, агентом не читаются `[VERIFIED: .gitignore:41-42]`. | Создать/задокументировать `.env` пользователем (агент его не создаёт). |
| Build artifacts | None — заменяется только исходник `LlmClient`; `target/` пересобирается `mvn clean install`. | — |

**Итог:** рантайм-состояние, требующее миграции, отсутствует — фаза не вносит персистентное состояние.

## Common Pitfalls

### Pitfall 1: Существующие тесты ломаются от новой сигнатуры `LlmClient`
**Что идёт не так:** `DecisionServiceTest` конструирует `new LlmClient()` напрямую `[VERIFIED: DecisionServiceTest.java:14]`, а `DecisionPageE2eTest` запускает полный контекст `[VERIFIED: DecisionPageE2eTest.java:15]`. После добавления конструкторных зависимостей (`RestClient`, `ObjectMapper`, `LlmProperties`) оба сломаются на компиляции/инжекции.
**Почему:** `LlmClient` превращается из компонента без зависимостей в компонент с конструктором, требующим бины/конфиг.
**Как избегать:** переписать `DecisionServiceTest` на Mockito-мок `LlmClient`; e2e — запускать против fallback (нет API-ключа → быстрый fallback) или подменить `LlmClient` тест-конфигурацией (см. Validation Architecture, Wave 0).
**Признаки:** `NoSuchBeanDefinitionException` / `UnsatisfiedDependencyException` при `mvn test`.

### Pitfall 2: Медленный e2e из-за реального таймаута LLM в тестах
**Что идёт не так:** e2e-тест (`@SpringBootTest RANDOM_PORT`) поднимет настоящий `LlmClient`; без `NEURALDEEP_API_KEY` вызов либо упадёт на 401, либо будет ждать read-таймаут (~30s) — e2e растянется или повиснет.
**Почему:** fallback срабатывает только после исключения; таймаут длинный по дефолту.
**Как избегать:** тестовый профиль с коротким таймаутом (например `application-test.yml` c `neuraldeep.timeout: 1s` и `neuraldeep.api-key: dummy`) ИЛИ `@TestConfiguration` с `@Primary`-заглушкой `LlmClient`, возвращающей детерминированные 2 ветки. e2e не должен зависеть от сети.
**Признаки:** e2e занимает десятки секунд; таймаут-исключения в логе теста.

### Pitfall 3: Jackson не мапит snake_case (`next_dilemma`)
**Что идёт не так:** поле `next_dilemma` в JSON не заполняет `nextDilemma` в record → `null` в ответе, либо (с `FAIL_ON_UNKNOWN_PROPERTIES=true`) исключение.
**Почему:** Jackson по умолчанию ищет точное совпадение имён; `snake_case` ≠ `camelCase`.
**Как избегать:** `@JsonProperty("next_dilemma")` / `@JsonProperty("final_summary")` на полях DTO; Spring Boot по умолчанию `FAIL_ON_UNKNOWN_PROPERTIES=false`, поэтому лишние поля провайдера не ломают парсинг.
**Признаки:** `nextDilemma == null` при живом ответе LLM; ошибка `UnrecognizedPropertyException` (если кто-то включил fail-on-unknown).

### Pitfall 4: Fallback при непарсируемом ответе (а не только при сетевой ошибке)
**Что идёт не так:** fallback реализуется только как `catch` вокруг HTTP-вызова; если ответ 200, но `content` не парсится в `LlmBranchesResponse` (LLM вернул мусор), сервис падает 500.
**Почему:** D-07 требует fallback при «непарсируемом ответе», не только при таймауте/5xx.
**Как избегать:** обернуть и HTTP-вызов, и `objectMapper.readValue(content, ...)` в один `try/catch` в `llm/`; любое исключение → доменное `LlmUnavailableException` → сервис подставляет шаблон.
**Признаки:** 500 на малформальном ответе LLM, отсутствие `template=true` в ответе.

### Pitfall 5: `template`-пометка не доходит до UI
**Что идёт не так:** бэкенд возвращает шаблонные ветки, но фронт не показывает пометку «шаблонно» (сейчас `template:false` всегда, кроме сетевой ошибки fetch `[VERIFIED: app.js:78-80]`).
**Почему:** D-07 требует пометку в ответе; текущий `fetchBranches` не читает `data.template`.
**Как избегать:** `DecisionResponse` получает поле `template`; фронт адаптируется: `template: data.template || false`, `branches: (data.branches||[]).map(b => typeof b === 'string' ? b : b.consequence)`.
**Признаки:** при штатном fallback `#note` («LLM недоступна — показаны шаблонные ветки» `[VERIFIED: index.html:46]`) не показывается.

### Pitfall 6: Кэш/лимит «протекают» в многопоточность
**Что идёт не так:** `ConcurrentHashMap` для кэша есть, но счётчик лимита — обычный `int` с `++` → гонка данных.
**Почему:** Tomcat — поток на запрос (ARCHITECTURE.md:139); счётчик без синхронизации не потокобезопасен.
**Как избегать:** `AtomicInteger` (или `ConcurrentHashMap.computeIfAbsent` для кэша); операции «проверить лимит → инкремент» делать атомарно (`incrementAndGet`).
**Признаки:** редкие переполнения лимита под нагрузкой, нестабильные тесты.

## Code Examples

Проверенные паттерны из реального кода проекта (источник истины — прочитанные файлы).

### Текущая заглушка, которую заменяем
```java
// Источник: src/main/java/ru/janeforjane/timeline/llm/LlmClient.java:13-16
public List<String> generate(String decision) {
    log.info("LLM stub: generating branches for decision '{}'", decision);
    return List.of("тестовый вариант 1", "тестовый вариант 2");
}
```
Меняется на: `generate(String decision, int level) → List<Branch>` с реальным `RestClient`-вызовом + таймаутом + парсингом.

### Текущий сервис-оркестратор (расширяется кэшем/лимитом/fallback)
```java
// Источник: src/main/java/ru/janeforjane/timeline/service/DecisionService.java:20-23
public List<String> generateBranches(String decision) {
    log.info("Generating branches for decision: {}", decision);
    return llmClient.generate(decision);
}
```

### Текущий контракт DTO (эволюционирует по D-13/D-14)
```java
// Источник: src/main/java/ru/janeforjane/timeline/controller/dto/DecisionRequest.java:3
public record DecisionRequest(String decision) {}

// Источник: src/main/java/ru/janeforjane/timeline/controller/dto/DecisionResponse.java:5
public record DecisionResponse(List<String> branches) {}
```

### Фронт-контракт, требующий минимальной адаптации
```javascript
// Источник: src/main/resources/static/app.js:69-82 (текущее состояние)
async function fetchBranches(decision) {
    try {
        const res = await fetch('/api/decision', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ decision }),
        });
        if (!res.ok) throw new Error('HTTP ' + res.status);
        const data = await res.json();
        return { branches: data.branches || [], template: false };   // branches = массив СТРОК
    } catch (err) {
        return { branches: ['Шаблонная ветка A', 'Шаблонная ветка B'], template: true };
    }
}
```
Адаптация (D-13): слать `level` (`body: {decision, level}`), мапить объекты в строки (`b.consequence`), читать `data.template`.

### Клиентская валидация ввода (уже есть, D-12 — добавить серверную)
```javascript
// Источник: src/main/resources/static/app.js:330-336 (фрагмент)
async function createRoot() {
    const input = $('#decision');
    const text = input.value.trim();
    if (!text) { input.focus(); return; }   // пустой/пробельный не отправляется
    // ...
}
```

## State of the Art

| Старый подход | Текущий подход | Когда изменено | Эффект |
|---------------|----------------|----------------|--------|
| `RestTemplate` (устаревший клиент Spring) | `RestClient` (Spring Framework 6.1, Boot 3.2+) | D-03 (CONTEXT) | Современный fluent-API, лучше обработка ошибок; закреплён решением. |
| openai-java / spring-ai SDK | Прямой OpenAI-совместимый вызов через `RestClient` | D-03 | Без лишних зависимостей, полный контроль над запросом/таймаутом. |
| Ручной разбор ответа как строки | `response_format json_object` + Jackson DTO-`record` | D-04/LLM-03 | Гарантированная форма ответа, типизация на бэкенде. |
| Клиентский fallback (catch в `app.js`) | Серверный fallback в `service/` + `template=true` | D-07/LLM-04 | Единая точка fallback, пометка доходит до UI; клиент больше не дублирует логику. |

**Устаревшее/отвергнутое:**
- `RestTemplate` — legacy, не использовать (в Spring 6.1 в maintenance-режиме); выбран `RestClient` (D-03).
- Тяжёлые LLM-SDK (openai-java, spring-ai) — отвергнуты D-03.
- Демо-ветки «про кота» в `LlmClient` — заменяются реальным вызовом; fallback-тексты — семантически нейтральные (CONTEXT specifics).

## Assumptions Log

Все утверждения о текущем коде прочитаны из локальных файлов и помечены `[VERIFIED: путь:строки]`. Веб-поиск отключён (`config.json` все search-флаги `false` `[VERIFIED: config.json:6-12]`), поэтому паттерны фреймворков — training knowledge, помечены `[ASSUMED]` (проверить по javadoc/докам на исполнении):

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `RestClient` доступен в Spring Boot 3.3.5 (Spring Framework 6.1.x) без новых зависимостей; API `.builder().baseUrl().requestFactory().build()` + `.post().retrieve().body()`. | Standard Stack / Pattern 1 | Низкий — `RestClient` входит в `spring-web` с Framework 6.1; Boot 3.3.5 его гарантированно содержит. |
| A2 | OpenAI-совместимый формат: `POST {base}/chat/completions`, тело `{model, messages[{role,content}], response_format:{type:"json_object"}}`; ответ `choices[0].message.content` (JSON-строка) + отдельное `reasoning_content`. | Pattern 1/2 | Низкий — D-04 фиксирует `response_format` и чтение `choices[0].message.content`; точная форма тела уточняется по докам NeuralDeep. |
| A3 | `SimpleClientHttpRequestFactory` поддерживает `setConnectTimeout/setReadTimeout(Duration)` и используется как `requestFactory` для `RestClient`. | Pattern 1 | Низкий — стандартный JDK-фабрик, встроен в `spring-web`. |
| A4 | Jackson по умолчанию НЕ мапит snake_case→camelCase, нужен `@JsonProperty`; Spring Boot auto-config ставит `FAIL_ON_UNKNOWN_PROPERTIES=false`. | Pattern 2 / Pitfall 3 | Низкий — задокументированное поведение Jackson/Spring Boot. |
| A5 | Рекомендуемые имена env/конфиг: `NEURALDEEP_API_KEY`/`NEURALDEEP_BASE_URL`/`NEURALDEEP_MODEL`/`NEURALDEEP_TIMEOUT` (дискреция агента; `NEURALDEEP_API_KEY` зафиксирован D-02). | Standard Stack | Низкий — имена не зафиксированы как locked, агент вправе выбрать; согласовать с `.env`, который заполняет пользователь. |
| A6 | Таймаут по умолчанию ~30s read (генерация медленная); connect ~5s. | Standard Stack / Pattern 1 | Средний — значение дискреционно (D-06 фиксирует только обязательность таймаута); при слишком коротком таймауте реальные ответы будут падать в fallback. |
| A7 | Семантика «сессии» для лимита — глобальный in-memory счётчик (single-user), сброс при рестарте; БД запрещена (D-15). | Architecture / Open Questions | Средний — если «сессия» должна значить «на HTTP-сессию браузера», потребуется JSESSIONID; MVP-интерпретация — глобальный счётчик. |
| A8 | Точный путь/форма ответа `GET /v1/limits` (квота NeuralDeep) — provider-specific, не проверяем (веб выключен); читать best-effort и логировать. | Architecture / Standard Stack | Средний — деплой-зависимо; полная интеграция метрик отложена (Deferred). |

Если таблица непустая — реальных неопределённостей о коде нет (всё прочитано); `[ASSUMED]` касаются только API-деталей фреймворков/провайдера, проверяемых на исполнении.

## Open Questions (RESOLVED)

1. **OQ-1 (RESOLVED — требуется расширение запроса): Как бэкенд узнаёт `level` для кэша (узел+уровень) и `final_summary` на уровне 3?**
   - Что знаем: LLM-05 требует кэш по «узел + уровень», D-05 требует `final_summary` вместо `next_dilemma` на уровне 3; текущий запрос — `{decision}` без уровня `[VERIFIED: DecisionRequest.java:3]`, фронт шлёт только `{decision}` `[VERIFIED: app.js:74]`.
   - Что неясно: буквально ли «контракт `{decision}` сохраняется» (D-11) запрещает добавить поле.
   - Рекомендация: `(RESOLVED)` — расширить `DecisionRequest` необязательным `Integer level` (null → 0) и добавить `level` в тело `fetchBranches`; это обратно-совместимо (`{decision}` продолжит работать). Планировщик обязан включить это изменение; без него LLM-05 и D-05 не реализуемы.

2. **OQ-2 (RESOLVED — выбор за планировщиком): `json_object` vs `json_schema + strict`.**
   - Что знаем: D-04 допускает оба, приоритет `json_object` (дискреция агента).
   - Рекомендация: `json_object` (проще, без JSON Schema boilerplate); переключиться на `json_schema+strict` только если NeuralDeep не отдаёт валидный `json_object`.

3. **OQ-3 (RESOLVED — MVP-интерпретация): что считать «сессией» для лимита вызовов?**
   - Что знаем: single-user, без БД (D-15), форма хранения — дискреция агента (D-09).
   - Рекомендация: глобальный `AtomicInteger` в `DecisionService` с конфигурируемым лимитом (напр. `neuraldeep.session-limit`), сброс при рестарте; сообщение о превышении — HTTP 429 с понятным текстом (или 200 с флагом `limitReached`). Более точная per-session семантика — вне MVP.

4. **OQ-4 (RESOLVED — дискреция агента): точный текст сообщения о превышении лимита и fallback-веток.**
   - Что знаем: тексты — дискреция агента (D-07/D-09); fallback семантически нейтрален, не «про кота».
   - Резолюция: `(RESOLVED)` — зафиксировать в плане константы (напр. «Вариант A: действовать», «Вариант B: не действовать» в форме последствий) и сообщение «Лимит запросов исчерпан — попробуйте позже». Не блокирует планирование; уточнение пользователем не требуется.

5. **OQ-5 (RESOLVED — best-effort): фактический формат ошибок/квоты NeuralDeep.**
   - Что знаем: OpenAI-совместимость (D-01); `GET /v1/limits` читается best-effort.
   - Резолюция: `(RESOLVED)` — не проектировать под конкретный формат; любой сбой `GET /v1/limits` — тихо в warn-лог, не влияет на основной поток.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Java (JDK) | Spring Boot сборка/рантайм | ✓ | 21.0.13 (компиляция `--release 17` `[VERIFIED: pom.xml:21]`) | — |
| Maven | Сборка/тесты | ✓ | 3.8.7 | — |
| Spring Boot | Рантайм | ✓ | 3.3.5 `[VERIFIED: pom.xml:10]` | — |
| `spring-boot-starter-web` (RestClient + Jackson) | HTTP-клиент + парсинг | ✓ | входит в Boot 3.3.5 | — |
| NeuralDeep API (внешний) | Реальный LLM-вызов | ⚠ (нужен `NEURALDEEP_API_KEY`) | — | Fallback-ветки (D-07); при отсутствии ключа/сети — шаблонные ветки. |
| `NEURALDEEP_API_KEY` | Аутентификация LLM | ⚠ (заполняет пользователь в `.env`) | — | Fallback-ветки; без ключа LLM недоступен. |
| Playwright chromium | `DecisionPageE2eTest` | ⚠ (см. memory.md: браузеры ставятся отдельно) | 1.65.1 `[VERIFIED: pom.xml:24]` | Ручная проверка UI пользователем, если chromium не установлен. |
| PostgreSQL | — (НЕ в этой фазе, D-15) | — | — | Персистентность — Фаза 3. |

**Missing dependencies with no fallback:** нет — стек проекта установлен; единственный внешний сервис (NeuralDeep) имеет обязательный fallback (D-07).
**Missing dependencies with fallback:** NeuralDeep API + `NEURALDEEP_API_KEY` (fallback — шаблонные ветки); Playwright chromium (fallback — ручная проверка UI).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (через `spring-boot-starter-test`) + Mockito (моки) + Playwright Java 1.65.1 (e2e) |
| Config file | нет отдельного — Spring Boot auto-config; e2e через `@SpringBootTest(RANDOM_PORT)` `[VERIFIED: DecisionPageE2eTest.java:15]`; опц. `application-test.yml` для короткого таймаута |
| Quick run command | `mvn test -Dtest=DecisionServiceTest` |
| Full suite command | `mvn test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| INP-01 | Решение вводится, приложение возвращает 2 ветки | e2e | `mvn test -Dtest=DecisionPageE2eTest` | ✅ (существующий, обновить под новый ответ) |
| INP-02 | Blank `decision` → HTTP 400 с сообщением | unit (`@WebMvcTest` + MockMvc) | `mvn test -Dtest=DecisionControllerTest` | ❌ Wave 0 — новый тест |
| LLM-01 | Ответ содержит 2 `Branch` (`consequence`, `nextDilemma?`) | unit (мок `LlmClient`) | `mvn test -Dtest=DecisionServiceTest` | ❌ Wave 0 (переписать существующий) |
| LLM-02 | Таймаут настроен (read/connect > 0) | unit (проверка конфига/фабрики) | `mvn test -Dtest=LlmClientTest` | ❌ Wave 0 — новый тест |
| LLM-03 | `content`-JSON парсится в DTO (snake_case) | unit (сериализация/десериализация) | `mvn test -Dtest=LlmClientTest` | ❌ Wave 0 — новый тест |
| LLM-04 | Недоступный/непарсируемый LLM → шаблонные ветки + `template=true` | unit (мок `LlmClient` кидает) | `mvn test -Dtest=DecisionServiceTest` | ❌ Wave 0 — новый тест |
| LLM-05 | Повторный (узел, уровень) → кэш (без повторного вызова) | unit (мок, подсчёт вызовов) | `mvn test -Dtest=DecisionServiceTest` | ❌ Wave 0 — новый тест |
| LLM-06 | Превышение лимита → понятное сообщение | unit | `mvn test -Dtest=DecisionServiceTest` | ❌ Wave 0 — новый тест |

**Примечание по формулировке тестов:** имена — `should_..._when_...` (checkstyle `MethodName` допускает `_` `[VERIFIED: checkstyle.xml:49-51]`). Существующий `DecisionServiceTest` проверяет только `size==2` на живой заглушке `[VERIFIED: DecisionServiceTest.java:12-20]` — переписать на мок-подход (проверка контракта, а не текста — см. memory.md Ловушки).

### Sampling Rate
- **Per task commit:** `mvn test -Dtest=DecisionServiceTest,DecisionControllerTest,LlmClientTest` + `mvn checkstyle:check`
- **Per wave merge:** `mvn test` (весь набор, включая Playwright e2e)
- **Phase gate:** полный `mvn test` + `mvn checkstyle:check` зелёные перед `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `DecisionControllerTest` (новый, `@WebMvcTest`) — INP-02: `POST /api/decision` с blank `decision` → 400.
- [ ] `DecisionServiceTest` (переписать) — мок `LlmClient`: fallback→шаблон+template; кэш-hit без повторного вызова; лимит превышен.
- [ ] `LlmClientTest` (новый) — LLM-02/LLM-03: парсинг `choices[0].message.content` (включая `next_dilemma`/`final_summary`) и конфиг таймаута.
- [ ] `DecisionPageE2eTest` (обновить) — не зависеть от сети: тестовый профиль с коротким таймаутом ИЛИ `@TestConfiguration` `@Primary`-заглушка `LlmClient` (см. Pitfall 2).
- [ ] `src/main/resources/application.yml` — создать (D-01: конфиг через env, не в коде).

## Security Domain

> `security_enforcement: true`, `security_asvs_level: 1` `[VERIFIED: config.json:50-51]`.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V1 Architecture | да | Слои `controller → service → llm`; секреты из env, не в коде; единая точка входа `POST /api/decision`. |
| V5 Input Validation | да | Серверная валидация blank → 400 (D-12); ограничение длины `decision`; валидация `level` (0..3). |
| V3 Session Management | нет | Single-user локальный инструмент; авторизация явно вне scope (REQUIREMENTS «Out of Scope» `[VERIFIED: REQUIREMENTS.md:61-66]`). |
| V4 Access Control | нет | Single-user; нет ролей/доступа. |
| V6 Cryptography | нет | Криптография не используется; API-ключ — секрет в env (TLS обеспечивает провайдер). |

### Known Threat Patterns for {Spring Boot + OpenAI-compatible API}
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Prompt injection через `decision` | Tampering / Elevation | Жёсткий system-промпт (фикс. роль «генерируй JSON-ветки»); вывод LLM трактуется как ненадёжные данные, строгий парсинг + fallback; ограничение длины ввода. |
| Утечка API-ключа в логи | Info Disclosure | Ключ читается из env, никогда не логируется; `Authorization`-заголовок не логируется (D-02). |
| XSS через текст веток LLM | Tampering | Весь текст выводится через `textContent`, не `innerHTML` `[VERIFIED: app.js:228]`. |
| SSRF через `baseUrl` | Spoofing | `baseUrl` — конфиг (env), контролируется владельцем, не пользовательским вводом. |
| Ресурсное истощение (бесконечные LLM-вызовы) | DoS | Таймаут (D-06) + лимит вызовов (D-09) + кэш (D-08). |
| Injection через `level` | Tampering | Валидация `level` в диапазоне 0..3; значение вне диапазона → 400/дефолт. |

## Sources

### Primary (HIGH confidence) — локальные файлы, прочитаны целиком в этой сессии
- `.planning/phases/01-llm-sloy-i-vvod-resheniya/01-CONTEXT.md` — locked decisions D-01…D-16, canonical refs, code insights.
- `.planning/REQUIREMENTS.md` — INP-01/02, LLM-01…06, traceability.
- `.planning/ROADMAP.md` — Phase 1 goal + 5 success criteria, `Depends on: Nothing`.
- `.planning/PROJECT.md` — core value, constraints, key decisions.
- `.planning/STATE.md`, `.planning/config.json` — состояние, флаги (поиск выключен, nyquist_validation=true, security_enforcement=true, asvs_level=1).
- `AGENTS.md` (корень) + `src/main/java/ru/janeforjane/timeline/llm/AGENTS.md` — конвенции, запреты, модульное правило llm.
- `pom.xml` — версии (Spring Boot 3.3.5, Java 17, Playwright 1.65.1, Checkstyle 10.17.0, Spotless 2.43.0), зависимости.
- `src/main/java/.../llm/LlmClient.java`, `service/DecisionService.java`, `controller/DecisionController.java`, `controller/HealthController.java`, `controller/dto/DecisionRequest.java`, `controller/dto/DecisionResponse.java` — текущая заглушка/скелет.
- `src/main/resources/static/app.js`, `index.html` — фронт-контракт (`fetchBranches`, `createRoot`, `#note`).
- `src/test/java/.../DecisionServiceTest.java`, `DecisionPageE2eTest.java`, `HealthControllerTest.java` — существующие тесты.
- `config/checkstyle/checkstyle.xml` — правила линтера.
- `.gitignore` — `.env`/`application-local.yml`/`target/` исключены.
- `.planning/codebase/ARCHITECTURE.md`, `STRUCTURE.md` — скелет слоёв, отсутствие `application.yml`.
- `docs/memory.md` — ловушки (checkstyle/records, JDK21 vs release17, Playwright chromium, stop-by-PID, демо-ветки «про кота»).

### Secondary (MEDIUM confidence)
- Отсутствуют — веб-поиск отключён (`config.json`: все search-флаги `false`).

### Tertiary (LOW confidence)
- Отсутствуют. Паттерны `RestClient`/OpenAI-API/Jackson — training knowledge, помечены `[ASSUMED]` (см. Assumptions Log); на исполнении сверяться с javadoc Spring Framework 6.1.x и доками NeuralDeep.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — версии из `pom.xml`; новых пакетов нет; `RestClient`/Jackson встроены.
- Architecture: HIGH для каркаса (прочитан код), MEDIUM для точных API `RestClient`/OpenAI-формата (training knowledge).
- Pitfalls: HIGH — выведены из фактического кода (сигнатуры тестов, `app.js`, `checkstyle.xml`, `pom.xml`).

**Research date:** 2026-12-06
**Valid until:** 2026-12-06 + 30 дней (стабильный проект; при старте исполнения перепроверить точный формат запроса/ответа NeuralDeep).
