# Phase 1: LLM-слой и ввод решения — Discussion Log

**Gathered:** 2026-12-06

> Лог обсуждения для аудита. Не потребляется downstream-агентами (researcher/planner/executor).
> Решения по этой фазе даны пользователем заранее — интерактивного опроса не было (пользователь явно просил не переспрашивать).

## Источники решений

- Задание ДЗ#15 (контекст сессии): провайдер NeuralDeep, base URL, модель, structured output, формат ответа, таймаут/парсинг/fallback/кэш/лимит, RestClient, «не тянуть БД/auth».
- `.planning/REQUIREMENTS.md`: INP-01/02, LLM-01…06.
- `.planning/ROADMAP.md`: Phase 1 goal + 5 success criteria.
- `.planning/PROJECT.md`: constraints, key decisions.
- `src/main/java/ru/janeforjane/timeline/llm/AGENTS.md`: правила модуля llm.

## Решения (D-01…D-16)

| ID | Решение |
|----|---------|
| D-01 | NeuralDeep, base `https://api.neuraldeep.ru/v1`, модель `qwen3.6-35b-a3b` |
| D-02 | Ключ `NEURALDEEP_API_KEY` из env, не в репо, не логируется |
| D-03 | Spring `RestClient` (синхронный) |
| D-04 | `response_format {"type":"json_object"}`; ответ из `choices[0].message.content`; `reasoning_content` игнорируется |
| D-05 | Контракт `{branches:[{consequence,next_dilemma?}], final_summary?}`; парсинг в DTO |
| D-06 | Таймаут обязателен |
| D-07 | Fallback — шаблонные ветки по правилам |
| D-08 | Кэш по хэшу (узел + уровень) |
| D-09 | Лимит вызовов на сессию + `GET /v1/limits` |
| D-10 | Один вызов на узел; глубина 3 / ширина 2 |
| D-11 | INP-01: ввод + кнопка (уже есть), контракт сохраняется |
| D-12 | INP-02: серверная валидация blank → 400 |
| D-13 | Ответ API → структурированный `{branches:[{consequence,next_dilemma?}]}`; фронт совместимо адаптировать |
| D-14 | DTO `Branch` + `DecisionResponse` на список `Branch` |
| D-15 | Без БД/auth; LLM только через `service → llm` |
| D-16 | Кэш/лимит — в `service/`, не в `llm/` |

## the agent's Discretion

Имена env-ключей/конфига; тексты fallback; форма счётчика сессии (in-memory); выбор `json_object` vs `json_schema`.

## Deferred

- БД (Фаза 3), auth, адаптация UI под `final_summary` (Фаза 2), полная интеграция метрик `/v1/limits`.
