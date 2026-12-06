# Phase 1: LLM-слой и ввод решения — API Coverage Matrix

**Provider:** NeuralDeep (OpenAI-совместимый API)
**Base URL:** `https://api.neuraldeep.ru/v1` (env `NEURALDEEP_BASE_URL`, D-01)
**Model:** `qwen3.6-35b-a3b` (env `NEURALDEEP_MODEL`, D-01)

> Цель: зафиксировать решение по каждому элементу capability-поверхности NeuralDeep. По умолчанию — INTEGRATE; каждый OPT-OUT обязан иметь причину в одну строку.

## Capability Surface

| # | Capability | Method + Path | INTEGRATE / OPT-OUT | Reason / Plan |
|---|-----------|---------------|---------------------|---------------|
| 1 | Chat completion (генерация веток) | `POST /v1/chat/completions` | **INTEGRATE** | Ядро фазы (LLM-01..LLM-04). Реализуется в `llm/LlmClient.generate(decision, level)` через Spring `RestClient` (D-03), `response_format {"type":"json_object"}` (D-04), таймаут (D-06). |
| 2 | Квота / лимиты аккаунта | `GET /v1/limits` | **INTEGRATE** | Best-effort чтение остатка квоты (LLM-06, D-09). Реализуется в `llm/LlmClient.getRemainingQuota()` → `OptionalInt`; при сбое — warn-лог и продолжение, не влияет на основной поток (OQ-5, Deferred). Полная интеграция метрик — отложена. |
| 3 | Список доступных моделей | `GET /v1/models` | **OPT-OUT** | Модель зафиксирована в конфиге `qwen3.6-35b-a3b` (D-01); динамический выбор модели в MVP не требуется. |
| 4 | Embeddings | `POST /v1/embeddings` | **OPT-OUT** | Семантический поиск/векторизация не используются в продукте (сгенерированный текст — следствия решений, не корпус для поиска). |
| 5 | Streaming (SSE) | `POST /v1/chat/completions` (`stream:true`) | **OPT-OUT** | Синхронный `RestClient` (D-03) без стриминга; ответ приходит одним JSON. Стриминг не нужен для генерации 2 веток. |
| 6 | Function calling / tools | `tools` в теле запроса | **OPT-OUT** | Structured output достигается через `response_format json_object` (D-04), вызовы инструментов не требуются. |

## Coverage Summary

- **INTEGRATE:** 2 (chat/completions — ядро; limits — best-effort квота).
- **OPT-OUT:** 4 (models, embeddings, streaming, tools) — все с причиной, зафиксированной выше.
- **Full coverage by default:** ✅ каждый элемент перечислен, каждый OPT-OUT обоснован.

## Notes

- Все секреты (`NEURALDEEP_API_KEY`) — из env, никогда в репозитории и логах (D-02).
- Фактический формат ответа `GET /v1/limits` — provider-specific (веб-поиск отключён, Assumptions Log A8); читается best-effort, сбой тихо в warn-лог (OQ-5).
