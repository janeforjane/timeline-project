---
phase: 01-llm-sloy-i-vvod-resheniya
plan: 02
subsystem: api
tags: [cache, rate-limit, quota, concurrent-hashmap]

requires:
  - phase: 01
    provides: [LlmClient.generate(decision,level), LlmProperties, LimitExceededException]
provides:
  - Кэш по (узел + уровень) в DecisionService
  - Лимит вызовов на сессию (AtomicInteger + sessionLimit)
  - getRemainingQuota() (best-effort GET /v1/limits)
affects: [LLM-слой, кэш, лимит]

actuals:
  tokens: 6000
  tasks: 2
  commits: 2

tech-stack:
  added: []
  patterns: [ConcurrentHashMap cache key record, AtomicInteger session counter]

key-files:
  created: []
  modified: [service/DecisionService.java, llm/LlmClient.java, DecisionServiceTest.java]

key-decisions:
  - "Кэш/лимит в service/ (не в llm/) — бизнес-логика сессии (D-16)"
  - "Счётчик лимита — глобальный in-memory AtomicInteger (single-user), сброс при рестарте (OQ-3)"

patterns-established:
  - "Pattern: cache-miss → incrementAndGet > sessionLimit → LimitExceededException → 429"

requirements-completed: [LLM-05, LLM-06]

coverage:
  - id: D1
    description: "Повторный (узел, уровень) не делает внешний вызов — кэш"
    requirement: LLM-05
    verification:
      - kind: unit
        ref: "DecisionServiceTest#should_return_cached_branches_when_same_node_and_level"
        status: pass
    human_judgment: false
  - id: D2
    description: "Превышение лимита сессии → LimitExceededException (→ 429)"
    requirement: LLM-06
    verification:
      - kind: unit
        ref: "DecisionServiceTest#should_throw_limit_exceeded_when_session_limit_reached"
        status: pass
    human_judgment: false
  - id: D3
    description: "Квота GET /v1/limits читается best-effort, сбой не роняет поток"
    requirement: LLM-06
    verification:
      - kind: unit
        ref: "DecisionServiceTest#should_invoke_quota_check_on_generate"
        status: pass
    human_judgment: false

duration: 15min
completed: 2026-12-06
status: complete
---

# Phase 1: LLM-слой и ввод решения — Plan 02 Summary

**Кэш по (узел+уровень) + лимит вызовов на сессию + best-effort проверка квоты.**

## Performance
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- `ConcurrentHashMap<CacheKey, List<Branch>>` кэш в DecisionService
- `AtomicInteger` счётчик + `sessionLimit` из LlmProperties
- `LlmClient.getRemainingQuota()` best-effort GET /v1/limits

## Task Commits
1. **Task 1 (cache)** — `5a17ea1` (feat: cache by node+level)
2. **Task 2 (limit+quota)** — `331738e` (feat: session limit + quota)

## Decisions Made
- None - followed plan as specified.

## Deviations from Plan
None - plan executed as written.

## Issues Encountered
None.

## User Setup Required
None.

## Next Phase Readiness
- Frontend + e2e (01-03) готовы.

---
*Phase: 01-llm-sloy-i-vvod-resheniya*
*Completed: 2026-12-06*
