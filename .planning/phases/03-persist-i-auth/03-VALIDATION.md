---
phase: "3"
slug: "persist-i-auth"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-09"
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (spring-boot-starter-test) + Mockito + Playwright Java 1.65.1 (e2e) |
| **Config file** | none — `@ActiveProfiles("test")` + `application-test.yml` (DataSource `jdbc:postgresql://localhost:5432/timeline_test`); checkstyle `config/checkstyle/checkstyle.xml` |
| **Quick run command** | `mvn test -Dtest=AuthControllerTest,JwtServiceTest` |
| **Full suite command** | `mvn test` (+ `mvn checkstyle:check`, `mvn spotless:check`) |
| **Estimated runtime** | ~60 seconds (интеграционные тесты требуют поднятого PostgreSQL) |

---

## Sampling Rate

- **After every task commit:** `mvn test -Dtest=<task-specific-test>`
- **After every plan wave:** `mvn test` + `mvn checkstyle:check`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** ~60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 03-01-T1 | 03 | 1 | PERS-01 | T-03-04 | RLS-изоляция на чтение/запись | integration | `mvn test -Dtest=RlsIsolationIntegrationTest` | ✅ | ⬜ pending |
| 03-01-T2 | 03 | 1 | AUTH-01 | T-03-01/T-03-03 | JWT HS256 + BCrypt; /api/** без токена → 401 | unit | `mvn test -Dtest=AuthControllerTest,JwtServiceTest` | ✅ | ⬜ pending |
| 03-01-T3 | 03 | 2 | PERS-02 | T-03-04 | атомарное сохранение дерева | integration | `mvn test -Dtest=BusinessFlowIntegrationTest` | ✅ | ⬜ pending |
| 03-01-T4 | 03 | 2 | PERS-01 | T-03-04 | CRUD /api/decisions | integration | `mvn test -Dtest=BusinessFlowIntegrationTest` | ✅ | ⬜ pending |
| 03-01-T5 | 03 | 3 | PERS-01/02, AUTH-01 | T-03-02 | register→login→calc→save→reopen | integration | `mvn test -Dtest=BusinessFlowIntegrationTest#should_register_login_calculate_save_and_reopen_when_full_flow` | ✅ | ⬜ pending |
| 03-01-T6 | 03 | 3 | AUTH-02 | T-03-02 | юзер B не видит решения A | integration | `mvn test -Dtest=RlsIsolationIntegrationTest#should_not_see_foreign_decision_when_user_b` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

*Сквозные (не по задаче, но релевантные):* `DecisionPageE2eTest` (3: гейт логина + дерево + клик) — e2e; `AuthControllerTest` (3), `JwtServiceTest` (1).

---

## Wave 0 Requirements

- [ ] *Нет.* Существующая инфраструктура покрывает все требования фазы (тесты написаны в ходе Фазы 3).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Живой NeuralDeep-вызов с `NEURALDEEP_API_KEY` | LLM-01 (Фаза 1) | Требует действующий ключ из `.env` | Пользователь вводит решение и проверяет 2 живые ветки |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
