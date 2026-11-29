---
phase: "2"
slug: "derevo-posledstviy"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-11-29"
---

# Phase 2 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (spring-boot-starter-test) + Playwright Java 1.65.1 (e2e) |
| **Config file** | none — Maven Surefire default; checkstyle `config/checkstyle/checkstyle.xml` |
| **Quick run command** | `mvn test -Dtest=DecisionServiceTest` |
| **Full suite command** | `mvn test` (+ `mvn checkstyle:check`) |
| **Estimated runtime** | ~60 seconds |

---

## Sampling Rate

- **After every task commit:** Run `mvn test -Dtest=<task-specific-test>`
- **After every plan wave:** Run `mvn test` + `mvn checkstyle:check`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** ~60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 02-01-01 | 02-01 | 1 | GRPH-01 | T-02-01 | N/A | e2e | `mvn test -Dtest=DecisionPageE2eTest` | ✅ | ⬜ pending |
| 02-01-02 | 02-01 | 1 | GRPH-02 | T-02-01 | N/A | unit | `mvn test -Dtest=DecisionServiceTest` | ✅ | ⬜ pending |
| 02-02-01 | 02-02 | 2 | GRPH-03 | T-02-02 | N/A | e2e | `mvn test -Dtest=DecisionPageE2eTest#should_not_add_branches_when_final_node_clicked` | ❌ W0 | ⬜ pending |
| 02-02-02 | 02-02 | 2 | GRPH-03 | T-02-02 | N/A | source-assert | `grep` final-класс в `static/app.js` | ✅ | ⬜ pending |
| 02-03-01 | 02-03 | 2 | GRPH-01,02,03 | T-02-03 | audit XSS (`textContent`, не `innerHTML`) | source-assert | `grep` D-NN в `02-DECISION-AUDIT.md` | ❌ W0 | ⬜ pending |
| 02-03-02 | 02-03 | 2 | GRPH-01,02,03 | T-02-03 | audit `prefers-reduced-motion` | source-assert | `grep` motion/reduced-motion в `static/styles.css` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/java/ru/janeforjane/timeline/controller/DecisionPageE2eTest.java` — добавить `should_not_add_branches_when_final_node_clicked` (GRPH-03)
- [ ] `.planning/phases/02-derevo-posledstviy/02-DECISION-AUDIT.md` — создать сводную таблицу D-01..D-21 ↔ код `static/`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `prefers-reduced-motion` отключает анимации | GRPH-01 (эстетика) | CSS-состояние, e2e не покрывает media-query | Открыть в DevTools → эмулировать reduced motion → проверить отсутствие анимаций |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
