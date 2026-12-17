# Security-аудит (ДЗ#18, п.2)

> Проведён агентом `security-auditor` (OWASP Top 10) + Dependabot (зависимости). 2026-12-16.
> Область: `src/main/java` + `src/main/resources/static`.

## 1. Аудит зависимостей (Dependabot)
Результат: **0 открытых алертов**. Скрин — `docs/screenshots/hw18/no-open-alerts-dependabot.png`.

## 2. OWASP Top 10 (агент security-auditor)

| Пункт | Результат |
|---|---|
| A01 Broken Access Control | minor — ownership только через RLS (нет прикладной проверки) |
| A02 Cryptographic Failures | minor — HS256 не закреплён явно |
| A03 Injection (SQL/XSS) | чисто (prepared statements + textContent) |
| A05 Misconfiguration | minor — нет security-заголовков |
| A07 Authentication Failures | minor ×3 (rate-limit, перечисление логина, localStorage-JWT) |
| A10 SSRF | чисто (URL из конфига, не из ввода) |

**Итог: 0 blocker, 6 minor.**

## 3. Решения (с аргументами)

**Починено (3):**
- A01 — прикладная проверка владельца (второй слой к RLS) — defense-in-depth.
- A02 — HS256 закреплён явно — убираем неоднозначность.
- A05 — security-заголовки (X-Content-Type-Options, X-Frame-Options) — дёшево, польза.

**Принято как осознанный риск (3):**
- A07 rate-limit на login/register — оверкилл для single-user учебного проекта.
- A07 «Логин уже занят» — осознанный UX-выбор.
- A07 JWT в localStorage — стандартный компромисс stateless SPA (без кук/CSRF).

## 4. Вне области (проверено ранее)
- RLS-политики и роль `app` — проверены в ДЗ#15 через Postgres MCP.
- Прочность JWT-секрета — в env-конфиге, в коде не хардкодится.