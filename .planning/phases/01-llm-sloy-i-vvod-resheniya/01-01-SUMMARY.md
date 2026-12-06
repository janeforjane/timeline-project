---
phase: 01-llm-sloy-i-vvod-resheniya
plan: 01
subsystem: api
tags: [spring-restclient, structured-output, neuraldeep, fallback, validation]

requires:
  - phase: null
    provides: [existing skeleton: DecisionController, DecisionService, LlmClient stub]
provides:
  - Real LlmClient (Spring RestClient + timeout + structured output)
  - DTO-слой Branch / DecisionRequest(level) / DecisionResponse(template)
  - Fallback-оркестрация в DecisionService
  - Серверная валидация blank→400, лимит→429
  - Конфиг neuraldeep.* из env
affects: [LLM-слой, ввод решения]

actuals:
  tokens: 18000
  tasks: 2
  commits: 3

tech-stack:
  added: []
  patterns: [RestClient + SimpleClientHttpRequestFactory, @ConfigurationPropertiesScan + record, двухэтапный парсинг structured output]

key-files:
  created: [llm/LlmClient.java, llm/LlmProperties.java, llm/LlmUnavailableException.java, llm/dto/, controller/dto/Branch.java, service/LimitExceededException.java, application.yml, application-test.yml, DecisionControllerTest.java, LlmClientTest.java]
  modified: [controller/dto/DecisionRequest.java, controller/dto/DecisionResponse.java, service/DecisionService.java, controller/DecisionController.java, TimelineApplication.java]

key-decisions:
  - "Spring RestClient (синхронный) + SimpleClientHttpRequestFactory с read/connect таймаутами"
  - "@ConfigurationPropertiesScan + record (без @Component) для конструкторного биндинга LlmProperties"

patterns-established:
  - "Pattern: двухэтапный парсинг envelope → choices[0].message.content → LlmBranchesResponse"
  - "Pattern: fallback через LlmUnavailableException → DecisionService подставляет шаблонные ветки (template=true)"

requirements-completed: [INP-01, INP-02, LLM-01, LLM-02, LLM-03, LLM-04]

coverage:
  - id: D1
    description: "POST /api/decision с валидным decision возвращает структурированный {branches:[{consequence,next_dilemma?}], template}"
    requirement: INP-01
    verification:
      - kind: unit
        ref: "DecisionControllerTest#should_return_structured_branches_when_valid_decision"
        status: pass
      - kind: e2e
        ref: "DecisionPageE2eTest#should_render_tree_when_decision_submitted"
        status: pass
    human_judgment: false
  - id: D2
    description: "Blank/пробельный decision → HTTP 400 без вызова LLM"
    requirement: INP-02
    verification:
      - kind: unit
        ref: "DecisionControllerTest#should_return_400_when_decision_blank"
        status: pass
    human_judgment: false
  - id: D3
    description: "Недоступная LLM (сеть/таймаут/непарс) → шаблонные ветки + template=true, не 500"
    requirement: LLM-04
    verification:
      - kind: unit
        ref: "DecisionServiceTest#should_return_fallback_branches_when_llm_unavailable"
        status: pass
    human_judgment: false
  - id: D4
    description: "Structured output парсится в DTO (snake_case → @JsonProperty), reasoning_content игнорируется"
    requirement: LLM-03
    verification:
      - kind: unit
        ref: "LlmClientTest#should_parse_branches_with_snake_case_when_content_valid"
        status: pass
    human_judgment: false
  - id: D5
    description: "Таймаут на внешний вызов сконфигурирован (read/connect > 0)"
    requirement: LLM-02
    verification:
      - kind: unit
        ref: "LlmClientTest#should_configure_timeouts_when_client_built"
        status: pass
    human_judgment: false
  - id: D6
    description: "Реальный вызов NeuralDeep (живой API) возвращает 2 ветки"
    requirement: LLM-01
    verification: []
    human_judgment: true
    rationale: "Требует действующего NEURALDEEP_API_KEY в .env — проверяется пользователем вручную"

duration: 30min
completed: 2026-12-06
status: complete
---

# Phase 1: LLM-слой и ввод решения — Plan 01 Summary

**Реальный LlmClient на Spring RestClient с таймаутом и structured output + DTO-слой + fallback + серверная валидация.**

## Performance
- **Tasks:** 2
- **Files modified:** 15

## Accomplishments
- Заглушка LlmClient заменена реальным OpenAI-совместимым вызовом к NeuralDeep (RestClient + таймаут + response_format json_object)
- Контракт ответа эволюционировал из `{branches:string[]}` в `{branches:[{consequence,next_dilemma?}], template}`
- Fallback на шаблонные ветки при недоступности/таймауте/непарсе
- Серверная валидация blank→400 и LimitExceededException→429

## Task Commits
1. **Task 1 (tracer)** — `ffbcfa7` (feat: real LLM layer)
2. **Task 2 (unit LlmClient)** — `c697cf6` (feat: LlmClient tests)
3. **fix (config binding)** — `85fc751` (fix: @ConfigurationPropertiesScan)

## Decisions Made
- `@ConfigurationPropertiesScan` вместо `@Component` для конструкторного биндинга record (см. Issues)

## Deviations from Plan
None — план исполнен по существу; единственное отклонение — способ регистрации `LlmProperties` (см. Issues).

## Issues Encountered
- `@Component @ConfigurationProperties` на record не связывает свойства (Spring пытается автовайрить конструкторные параметры) — исправлено на `@ConfigurationPropertiesScan` в `TimelineApplication`.

## User Setup Required
- `NEURALDEEP_API_KEY` в `.env` (заполняет пользователь; агент не читает). Без ключа — fallback-ветки.

## Next Phase Readiness
- Кэш/лимит (01-02) и фронт/e2e (01-03) реализованы следом.

---
*Phase: 01-llm-sloy-i-vvod-resheniya*
*Completed: 2026-12-06*
