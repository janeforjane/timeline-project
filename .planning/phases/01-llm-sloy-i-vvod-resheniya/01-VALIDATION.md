---
phase: "1"
slug: "llm-sloy-i-vvod-resheniya"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-06"
---

# Phase 1 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (spring-boot-starter-test) + Mockito + Playwright Java 1.65.1 (e2e) |
| **Config file** | none — Spring Boot auto-config; e2e `@SpringBootTest(RANDOM_PORT)`; checkstyle `config/checkstyle/checkstyle.xml` |
| **Quick run command** | `mvn test -Dtest=DecisionServiceTest,DecisionControllerTest,LlmClientTest` |
| **Full suite command** | `mvn test` (+ `mvn checkstyle:check`) |
| **Estimated runtime** | ~60 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn test -Dtest=DecisionServiceTest,DecisionControllerTest,LlmClientTest`
- **After every plan wave:** Run `mvn test` + `mvn checkstyle:check`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** ~60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-01 | 01-01 | 1 | INP-01, INP-02, LLM-01, LLM-04 | T-01-02/T-01-06 | blank→400; valid→структурированный 200; fallback→template; лимит→429 | tdd/unit | `mvn test -Dtest=DecisionControllerTest` | ❌ W0 | ⬜ pending |
| 01-01-02 | 01-01 | 1 | LLM-02, LLM-03 | T-01-01 | таймаут > 0; парсинг envelope + snake_case в DTO | tdd/unit | `mvn test -Dtest=LlmClientTest` | ❌ W0 | ⬜ pending |
| 01-02-01 | 01-02 | 2 | LLM-05 | T-01-07 | повторный (узел,уровень) → кэш, без вызова | tdd/unit | `mvn test -Dtest=DecisionServiceTest` | ❌ W0 | ⬜ pending |
| 01-02-02 | 01-02 | 2 | LLM-06 | T-01-07 | превышение лимита → понятное сообщение | tdd/unit | `mvn test -Dtest=DecisionServiceTest` | ❌ W0 | ⬜ pending |
| 01-03-01 | 01-03 | 2 | INP-01, LLM-01 | T-01-03 | текст через textContent (XSS) | e2e | `mvn test -Dtest=DecisionPageE2eTest` | ✅ | ⬜ pending |
| 01-03-02 | 01-03 | 2 | LLM-04 | T-01-03 | фронт читает `consequence` + `template` | source-assert | grep `consequence` в `static/app.js` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/ru/janeforjane/timeline/controller/DecisionControllerTest.java` — новый `@WebMvcTest`: INP-02 blank → 400.
- [ ] `src/test/java/ru/janeforjane/timeline/service/DecisionServiceTest.java` — переписать на Mockito-мок `LlmClient`: LLM-04 fallback→шаблон+template; LLM-05 кэш-hit; LLM-06 лимит.
- [ ] `src/test/java/ru/janeforjane/timeline/llm/LlmClientTest.java` — новый: LLM-02 таймаут, LLM-03 парсинг `choices[0].message.content` (+ `next_dilemma`/`final_summary`).
- [ ] `src/test/java/ru/janeforjane/timeline/controller/DecisionPageE2eTest.java` — обновить: не зависеть от сети (`@TestConfiguration` `@Primary`-заглушка `LlmClient` или короткий таймаут).
- [ ] `src/main/resources/application.yml` — создать (конфиг NeuralDeep через env).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Реальный вызов NeuralDeep с ключом из `.env` | LLM-01/LLM-03 | Требует действующего `NEURALDEEP_API_KEY` (не в репо, агент не читает) | Пользователь вводит решение, проверяет 2 живые ветки; при пустом ключе — шаблонные ветки + пометка |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
