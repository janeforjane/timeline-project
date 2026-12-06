# Phase 1: LLM-слой и ввод решения - Pattern Map

**Mapped:** 2026-12-06
**Files analyzed:** 14 (9 main + 4 test + 1 config)
**Analogs found:** 11 / 14

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `src/main/java/ru/janeforjane/timeline/llm/LlmClient.java` | service (external I/O client) | request-response (HTTP) | `service/DecisionService.java` + сам `LlmClient.java` | exact |
| `src/main/java/ru/janeforjane/timeline/llm/LlmProperties.java` | config | config | — (нет `@ConfigurationProperties` в коде) | none |
| `src/main/java/ru/janeforjane/timeline/llm/dto/LlmBranchesResponse.java` (+ `LlmBranch`, `ChatCompletionResponse`, `Choice`, `Message`) | model (record) | transform (JSON-parse) | `controller/dto/DecisionResponse.java` | exact |
| `src/main/java/ru/janeforjane/timeline/service/DecisionService.java` | service | CRUD / orchestration | сам `DecisionService.java` | exact |
| `src/main/java/ru/janeforjane/timeline/controller/DecisionController.java` | controller | request-response | сам `DecisionController.java` + `HealthController.java` | exact |
| `src/main/java/ru/janeforjane/timeline/controller/dto/DecisionRequest.java` | model (record) | request-response (binding) | сам `DecisionRequest.java` | exact |
| `src/main/java/ru/janeforjane/timeline/controller/dto/DecisionResponse.java` | model (record) | request-response (serialization) | сам `DecisionResponse.java` | exact |
| `src/main/java/ru/janeforjane/timeline/controller/dto/Branch.java` | model (record) | request-response (serialization) | `controller/dto/DecisionRequest.java` | exact |
| `src/main/resources/application.yml` | config | config | — (нет ни одного yml/properties) | none |
| `src/main/resources/static/app.js` | front-end (component) | request-response (fetch) | сам `app.js` (`fetchBranches`) | exact |
| `src/test/java/ru/janeforjane/timeline/service/DecisionServiceTest.java` | test | CRUD | сам `DecisionServiceTest.java` + `HealthControllerTest.java` | exact |
| `src/test/java/ru/janeforjane/timeline/controller/DecisionControllerTest.java` | test | request-response | `HealthControllerTest.java` | exact |
| `src/test/java/ru/janeforjane/timeline/controller/DecisionPageE2eTest.java` | test | request-response (e2e) | сам `DecisionPageE2eTest.java` | exact |
| `src/test/java/ru/janeforjane/timeline/llm/LlmClientTest.java` (опц.) | test | request-response | `DecisionServiceTest.java` | role-match |

---

## Pattern Assignments

### `llm/LlmClient.java` (service / external I/O client, request-response) — ЗАМЕНА заглушки

**Analog:** `src/main/java/ru/janeforjane/timeline/service/DecisionService.java` (constructor injection + SLF4J) + текущий `LlmClient.java` (`@Component` + logger).

**Imports / component pattern** (DecisionService.java:1-12, LlmClient.java:1-11):
```java
package ru.janeforjane.timeline.service;         // → llm для LlmClient

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;      // → Component для LlmClient

@Service                                            // → @Component
public class DecisionService {                      // → class LlmClient

    private static final Logger log = LoggerFactory.getLogger(DecisionService.class);
```
Текущий `LlmClient` уже следует `@Component` + `private static final Logger log` (LlmClient.java:8-11) — сохранить.

**Constructor injection pattern** (DecisionService.java:14-18):
```java
    private final LlmClient llmClient;              // → private final RestClient restClient;
                                                    //   private final ObjectMapper objectMapper;
                                                    //   private final LlmProperties properties;

    public DecisionService(LlmClient llmClient) {   // → public LlmClient(RestClient restClient,
        this.llmClient = llmClient;                 //                  ObjectMapper objectMapper,
    }                                               //                  LlmProperties properties)
```
`RestClient`/`ObjectMapper` — Spring Boot auto-configured beans, инжектятся конструктором (исследование: `RestClient` входит в `spring-web`, `ObjectMapper` в `spring-boot-starter-web` — новые зависимости НЕ добавлять).

**Core pattern (тело `generate`)** — использует RESEARCH.md Pattern 1 (RestClient + таймаут) и Pattern 2 (двухэтапный парсинг). Скелет:
```java
// llm/LlmClient.java (схема; проверяется по javadoc Spring Framework 6.1 на исполнении)
SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
factory.setConnectTimeout(Duration.ofSeconds(5));
factory.setReadTimeout(properties.timeout());               // NEURALDEEP_TIMEOUT, напр. 30s
this.restClient = RestClient.builder()
        .baseUrl(properties.baseUrl())                      // https://api.neuraldeep.ru/v1
        .requestFactory(factory)
        .build();

// в generate(decision, level):
String raw = restClient.post()
        .uri("/chat/completions")
        .header("Authorization", "Bearer " + properties.apiKey())  // НЕ логировать ключ
        .contentType(MediaType.APPLICATION_JSON)
        .body(chatRequest)                                   // {model, messages, response_format}
        .retrieve()
        .body(String.class);                                 // RestClientException/ResourceAccessException
```

**Error handling pattern** — обернуть HTTP-вызов И `objectMapper.readValue(content, ...)` в один `try/catch` (Pitfall 4); любое исключение → доменное `LlmUnavailableException` (runtime) → перебрасывается в `service/` для fallback. SLF4J-логирование без ключа:
```java
try {
    ChatCompletionResponse envelope = objectMapper.readValue(raw, ChatCompletionResponse.class);
    String content = envelope.choices().get(0).message().content();
    LlmBranchesResponse parsed = objectMapper.readValue(content, LlmBranchesResponse.class);
    return parsed.branches();                                // List<LlmBranch> → List<Branch>
} catch (Exception e) {                                      // RestClientException + JsonProcessingException
    log.warn("LLM call failed: {}", e.getMessage());         // НЕ логировать apiKey/тело с ключом
    throw new LlmUnavailableException("LLM недоступна", e);
}
```

---

### `llm/LlmProperties.java` (config, config) — НОВЫЙ, БЕЗ АНАЛОГА

**Analog:** отсутствует — в проекте нет ни одного `@ConfigurationProperties`-класса и ни одного `application.yml`. Использовать RESEARCH.md Pattern 1 + Standard Stack (ключи из раздела «Рекомендуемые ключи конфигурации»).

**Рекомендуемая форма:**
```java
package ru.janeforjane.timeline.llm;

@ConfigurationProperties(prefix = "neuraldeep")
public record LlmProperties(
        String apiKey,          // ${NEURALDEEP_API_KEY} — обязателен (D-02)
        String baseUrl,         // default https://api.neuraldeep.ru/v1 (D-01)
        String model,           // default qwen3.6-35b-a3b (D-01)
        Duration timeout) {}    // default 30s (D-06)
```
Регистрация: `@ConfigurationPropertiesScan` на `TimelineApplication` (TimelineApplication.java:6 — сейчас только `@SpringBootApplication`) **либо** `@EnableConfigurationProperties(LlmProperties.class)` на `LlmClient`.

**Validation:** `apiKey` никогда не логируется (D-02); checkstyle запрещает `System.out/err` (checkstyle.xml:17-20), только SLF4J.

---

### `llm/dto/*` (model / record, transform) — НОВЫЙ

**Analog:** `src/main/java/ru/janeforjane/timeline/controller/dto/DecisionResponse.java` (record с `List`).

**Record DTO pattern** (DecisionResponse.java:1-5, DecisionRequest.java:1-3):
```java
package ru.janeforjane.timeline.controller.dto;   // → ru.janeforjane.timeline.llm.dto

import java.util.List;

public record DecisionResponse(List<String> branches) {}
```
Новые DTO следуют тому же стилю «короткий record», но с `@JsonProperty` для snake_case (Pitfall 3):
```java
// llm/dto — envelope (OpenAI-совместимый формат, [ASSUMED] A2)
public record ChatCompletionResponse(List<Choice> choices) {}
public record Choice(Message message) {}
public record Message(String content,
        @JsonProperty("reasoning_content") String reasoningContent) {}

// llm/dto — внутренний контракт LLM (D-05)
public record LlmBranchesResponse(
        List<LlmBranch> branches,
        @JsonProperty("final_summary") String finalSummary) {}
public record LlmBranch(
        String consequence,
        @JsonProperty("next_dilemma") String nextDilemma) {}
```

**Важно (checkstyle):** `WhitespaceAround` с `allowEmptyTypes` включён (checkstyle.xml:35-37) — пустые record-тела допустимы. `LineLength` 120 (checkstyle.xml:13-15) — длинные record-сигнатуры переносить.

---

### `service/DecisionService.java` (service, orchestration) — РАСШИРЕНИЕ

**Analog:** сам `DecisionService.java`.

**Constructor injection + SLF4J** (DecisionService.java:9-18):
```java
@Service
public class DecisionService {

    private static final Logger log = LoggerFactory.getLogger(DecisionService.class);

    private final LlmClient llmClient;

    public DecisionService(LlmClient llmClient) {
        this.llmClient = llmClient;
    }
```

**Core orchestration pattern** (DecisionService.java:20-23 — текущее тело, расширяется):
```java
    public List<String> generateBranches(String decision) {
        log.info("Generating branches for decision: {}", decision);
        return llmClient.generate(decision);
    }
```
Новая сигнатура: `generateBranches(String decision, int level) → DecisionResponse`. Внутри добавляются:
- **кэш**: `ConcurrentHashMap<CacheKey, List<Branch>>` (ключ = node+level, D-08/LLM-05), `computeIfAbsent` для атомарности (Pitfall 6);
- **лимит**: `AtomicInteger`-счётчик сессии + `incrementAndGet` атомарно (Pitfall 6), при превышении — понятное сообщение, НЕ 500 (D-09/LLM-06);
- **fallback**: `try { llmClient.generate(...) } catch (LlmUnavailableException e) { шаблонные ветки + template=true }` (D-07/LLM-04).

Fallback-тексты — детерминированные константы, семантически нейтральные (НЕ «про кота» — CONTEXT specifics).

---

### `controller/DecisionController.java` (controller, request-response) — РАСШИРЕНИЕ

**Analog:** сам `DecisionController.java` + `HealthController.java`.

**Controller / constructor injection pattern** (DecisionController.java:11-18):
```java
@RestController
public class DecisionController {

    private final DecisionService decisionService;

    public DecisionController(DecisionService decisionService) {
        this.decisionService = decisionService;
    }
```

**Endpoint + validation pattern** (DecisionController.java:20-24 + RESEARCH Pattern 3):
```java
    @PostMapping("/api/decision")
    public DecisionResponse decide(@RequestBody DecisionRequest request) {
        List<String> branches = decisionService.generateBranches(request.decision());
        return new DecisionResponse(branches);
    }
```
Добавить серверную валидацию blank → 400 (INP-02/D-12), без Bean Validation:
```java
    @PostMapping("/api/decision")
    public DecisionResponse decide(@RequestBody DecisionRequest request) {
        if (request.decision() == null || request.decision().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Решение не может быть пустым");            // 400 с понятным сообщением
        }
        int level = request.level() == null ? 0 : request.level();
        return decisionService.generateBranches(request.decision(), level);
    }
```
Контроллер НЕ вызывает LLM напрямую (D-15/`llm/AGENTS.md`) — только `service` (уже соблюдено).

**`@GetMapping` аналог для будущего `GET /v1/limits`** (HealthController.java:10-13):
```java
    @GetMapping("/api/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
```

---

### `controller/dto/DecisionRequest.java` (model / record, binding) — РАСШИРЕНИЕ (level)

**Analog:** сам `DecisionRequest.java` (DecisionRequest.java:1-3):
```java
package ru.janeforjane.timeline.controller.dto;

public record DecisionRequest(String decision) {}
```
Новая форма (обратно-совместимо — OQ-1, `level` необязателен):
```java
public record DecisionRequest(String decision, Integer level) {}
```

---

### `controller/dto/DecisionResponse.java` (model / record, serialization) — ЭВОЛЮЦИЯ

**Analog:** сам `DecisionResponse.java` (DecisionResponse.java:1-5):
```java
package ru.janeforjane.timeline.controller.dto;

import java.util.List;

public record DecisionResponse(List<String> branches) {}
```
Новая форма (D-13/D-14, LLM-01):
```java
public record DecisionResponse(List<Branch> branches, boolean template) {}
```

---

### `controller/dto/Branch.java` (model / record, serialization) — НОВЫЙ

**Analog:** `controller/dto/DecisionRequest.java` (record, короткая сигнатура):
```java
public record Branch(
        String consequence,
        @JsonProperty("next_dilemma") String nextDilemma,
        @JsonProperty("final_summary") String finalSummary) {}
```
Поля `nextDilemma`/`finalSummary` могут быть `null` (на уровне 3 — `final_summary` вместо `next_dilemma`, D-05). Jackson auto-config `FAIL_ON_UNKNOWN_PROPERTIES=false` — лишние поля провайдера не ломают парсинг (Pitfall 3).

---

### `src/main/resources/application.yml` (config, config) — НОВЫЙ, БЕЗ АНАЛОГА

**Analog:** отсутствует — в `src/main/resources/` нет ни одного конфиг-файла (только `static/`). Использовать ключи из RESEARCH.md («Рекомендуемые ключи конфигурации», Assumption A5).

**Рекомендуемое содержимое:**
```yaml
neuraldeep:
  api-key: ${NEURALDEEP_API_KEY}          # обязателен (D-02), из env, НЕ в репозиторий
  base-url: ${NEURALDEEP_BASE_URL:https://api.neuraldeep.ru/v1}   # D-01
  model: ${NEURALDEEP_MODEL:qwen3.6-35b-a3b}                      # D-01
  timeout: ${NEURALDEEP_TIMEOUT:30s}                              # D-06
```
`application-local.yml` и `.env` — gitignored, агентом НЕ читаются и НЕ создаются (AGENTS.md запрет, `.gitignore:41-42`). Тестовый профиль `application-test.yml` (короткий таймаут ~1s + `api-key: dummy`) — для e2e без сети (Pitfall 2).

---

### `src/main/resources/static/app.js` (front-end, request-response) — МИНИМАЛЬНАЯ АДАПТАЦИЯ

**Analog:** сам `app.js` (`fetchBranches`, `createRoot`).

**Текущий fetch-контракт** (app.js:69-82):
```javascript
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
**Адаптация (D-13, Pitfall 5):** слать `level`, мапить объекты в строки, читать `data.template`:
```javascript
    async function fetchBranches(decision, level) {
        try {
            const res = await fetch('/api/decision', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ decision, level }),
            });
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const data = await res.json();
            const branches = (data.branches || []).map((b) =>
                typeof b === 'string' ? b : b.consequence);
            return { branches, template: data.template || false };
        } catch (err) {
            return { branches: ['Шаблонная ветка A', 'Шаблонная ветка B'], template: true };
        }
    }
```

**Точки вызова, где подставить `level`** (сохранить `MAX_DEPTH=3` — app.js:4):
- `createRoot` (app.js:330-350): вызов `fetchBranches(text)` → `fetchBranches(text, 0)`.
- `onNodeClick` (app.js:272-287): вызов `fetchBranches(node.text)` → `fetchBranches(node.text, node.level)` (ключ кэша = уровень раскрываемого узла; `node.level` — глубина самого узла, см. `makeNode(text, node.level + 1, node)`).
- Оба уже читают `result.branches` как массив строк (app.js:279, app.js:341) — адаптация не меняет нижележащую модель дерева.
- `showNote()` (app.js:371-373) уже вызывается по `result.template` (app.js:284, app.js:346) — пометка «шаблонно» работает из коробки.

**XSS-правило (Pitfall / Anti-Patterns):** текст веток выводится только через `textContent` (app.js:228, `createNodeEl`), НЕ через `innerHTML` — при адаптации сохранить.

---

### `service/DecisionServiceTest.java` (test, CRUD) — ПЕРЕПИСАТЬ (Mockito)

**Analog:** сам `DecisionServiceTest.java` (стиль `should_..._when_...`, JUnit 5) + `HealthControllerTest.java` (Mockito-мок через Spring TestContext).

**Текущий тест (сломается — Pitfall 1)** (DecisionServiceTest.java:1-21):
```java
class DecisionServiceTest {

    @Test
    void should_return_non_empty_branches_when_decision_provided() {
        DecisionService decisionService = new DecisionService(new LlmClient());   // direct new — сломается

        List<String> branches = decisionService.generateBranches("Переехать в другой город");

        assertFalse(branches.isEmpty());
        assertEquals(2, branches.size());
    }
}
```
**Новая форма:** `@ExtendWith(MockitoExtension.class)` + `@Mock LlmClient llmClient` + `@InjectMocks DecisionService`. Тесты `should_return_cached_branches_when_same_node_and_level`, `should_return_fallback_when_llm_unavailable`, `should_throw_limit_message_when_limit_exceeded`. Конвенция имён `should_..._when_...` (AGENTS.md); MethodName допускает `_` (checkstyle.xml:49-51).

---

### `controller/DecisionControllerTest.java` (test, request-response) — НОВЫЙ

**Analog:** `HealthControllerTest.java` (`@WebMvcTest` + `MockMvc`).

**Full pattern** (HealthControllerTest.java:1-23):
```java
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void should_return_up_status_when_health_checked() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}"));
    }
}
```
**Для `DecisionControllerTest`:** `@WebMvcTest(DecisionController.class)` + `@MockBean DecisionService` (для `@WebMvcTest` — `@MockitoBean` в Boot 3.4+/`@MockBean` в 3.3.x). Тесты: `should_return_400_when_decision_blank`, `should_return_branches_when_decision_valid`. Использовать `MockMvcRequestBuilders.post("/api/decision")` + `contentType(MediaType.APPLICATION_JSON)` + `content("{\"decision\":\" \"}")`.

---

### `controller/DecisionPageE2eTest.java` (test, e2e) — ОБНОВИТЬ

**Analog:** сам `DecisionPageE2eTest.java`.

**E2e scaffold pattern** (DecisionPageE2eTest.java:1-33):
```java
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DecisionPageE2eTest {

    @LocalServerPort private int port;

    private static Playwright playwright;
    private static Browser browser;

    @BeforeAll
    static void setUpBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch();
    }

    @AfterAll
    static void tearDownBrowser() {
        browser.close();
        playwright.close();
    }
```
**Обновление (Pitfall 2):** e2e не должен зависеть от сети — добавить `@TestConfiguration` c `@Primary`-заглушкой `LlmClient` (детерминированные 2 ветки) **или** тестовый профиль `application-test.yml` (`neuraldeep.timeout: 1s`, `neuraldeep.api-key: dummy`) → fallback. Существующие ассерты (дерево растёт, узлы кликабельны — DecisionPageE2eTest.java:35-71) остаются валидными.

---

### `llm/LlmClientTest.java` (test, request-response) — НОВЫЙ (опционально)

**Analog:** `DecisionServiceTest.java` (стиль `should_..._when_...`). Мокировать `RestClient` через `RestClient.Builder`/`MockRestServiceServer` (в `spring-boot-starter-test`) для проверки парсинга envelope + DTO (LLM-03) и fallback при непарсируемом ответе (Pitfall 4).

---

## Shared Patterns

### Constructor Injection + SLF4J (все классы)
**Source:** `service/DecisionService.java:9-18`
**Apply to:** `LlmClient`, `DecisionService`, `DecisionController` (все Java-классы).
```java
    private static final Logger log = LoggerFactory.getLogger(DecisionService.class);

    private final LlmClient llmClient;

    public DecisionService(LlmClient llmClient) {
        this.llmClient = llmClient;
    }
```
Никаких `System.out.println` — только SLF4J (checkstyle.xml:17-20). Поля `final`, инициализация в конструкторе.

### Record DTO (все DTO)
**Source:** `controller/dto/DecisionRequest.java:1-3` + `DecisionResponse.java:1-5`
**Apply to:** `DecisionRequest`, `DecisionResponse`, `Branch`, `LlmBranchesResponse`, `LlmBranch`, `ChatCompletionResponse`, `Choice`, `Message`.
```java
public record DecisionRequest(String decision) {}
public record DecisionResponse(List<String> branches) {}
```
snake_case-поля (`next_dilemma`, `final_summary`, `reasoning_content`) требуют `@JsonProperty` (Pitfall 3). Пустые record-тела допустимы (`allowEmptyTypes`, checkstyle.xml:35-37).

### Package structure (слои `controller → service → llm`)
**Source:** AGENTS.md (корень) + RESEARCH Architectural Responsibility Map
**Apply to:** все Java-файлы. `controller/` — приём/валидация/ответ; `service/` — оркестрация/кэш/лимит/fallback; `llm/` — только внешний I/O + парсинг в DTO. LLM-вызовы НЕ из `controller/`. Кэш/лимит — в `service/`, НЕ в `llm/` (D-16).

### Error handling → fallback (не 500)
**Source:** RESEARCH Pattern 2 + Pitfall 4
**Apply to:** `LlmClient` (кидает `LlmUnavailableException`), `DecisionService` (ловит и подставляет шаблонные ветки + `template=true`).
```java
// llm/: обернуть HTTP-вызов И readValue в один try/catch
catch (Exception e) { throw new LlmUnavailableException("LLM недоступна", e); }

// service/: catch (LlmUnavailableException e) → шаблонные ветки + template=true
```

### Таймаут на внешний вызов (обязательно)
**Source:** `llm/AGENTS.md` + D-06/LLM-02
**Apply to:** `LlmClient` (каждый `RestClient`-вызов). `SimpleClientHttpRequestFactory.setReadTimeout`/`setConnectTimeout` (RESEARCH Pattern 1).

### Checkstyle/Spotless gate (перед коммитом)
**Source:** `pom.xml:51-98` + `config/checkstyle/checkstyle.xml`
**Apply to:** все файлы. `LineLength` 120 (checkstyle.xml:13-15), `MethodName` допускает `_` для `should_..._when_...` (checkstyle.xml:49-51), `IllegalImport` запрещает `lombok`/`sun` (checkstyle.xml:26-28). Spotless googleJavaFormat AOSP (pom.xml:83-89). Перед коммитом `mvn test` + `mvn checkstyle:check` зелёные.

---

## No Analog Found

Файлы без близкого аналога — планировщик должен опираться на паттерны RESEARCH.md:

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `llm/LlmProperties.java` | config | config | В кодовой базе нет ни одного `@ConfigurationProperties`-класса (проект только со скелетом controller/service/llm + заглушка). Использовать RESEARCH Pattern 1 (ключи `neuraldeep.*`). |
| `src/main/resources/application.yml` | config | config | В `src/main/resources/` нет ни одного конфиг-файла (только `static/`). Использовать ключи из RESEARCH «Рекомендуемые ключи конфигурации» (A5). |

Примечание: `llm/dto/*` (envelope-`record` `ChatCompletionResponse`/`Choice`/`Message`/`LlmBranchesResponse`) имеют аналог по *форме* (record DTO из `controller/dto/`), но по *семантике* (OpenAI-совместимый envelope) — только RESEARCH Pattern 2. Планировщику: форма — из `DecisionResponse.java`, поля — из Pattern 2.

---

## Metadata

**Analog search scope:** `src/main/java/ru/janeforjane/timeline/**`, `src/test/java/**`, `src/main/resources/`, `pom.xml`, `config/checkstyle/checkstyle.xml`
**Files scanned:** 16 (12 main + 4 test) + 2 config
**Pattern extraction date:** 2026-12-06
**Tracked-source gate:** все перечисленные аналоги проверены `git ls-files` — tracked (`controller/DecisionController.java`, `llm/LlmClient.java`, `service/DecisionService.java`, `static/app.js`). Зеркальных/gitignored путей нет (нет `capabilities/`-дерева, нет `repository/`).
