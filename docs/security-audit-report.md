# Security-аудит по OWASP Top 10
Область: src/main/java, src/main/resources/static. 
Секреты/конфиг (application*.yml) и миграции БД (RLS-политики) — вне области, отмечено отдельно.

## A01 — Broken Access Control (IDOR / RLS)
minor DecisionPersistenceService.java:135-145 — ownership enforced только через БД-уровень RLS (SET LOCAL ROLE app + SET LOCAL app.user_id). В load() (строка 96) и list() (строка 88) нет прикладной проверки владельца — findById(id) / findAllByOrderByCreatedAtDesc() полагаются целиком на RLS-политики в БД. Если политики не настроены или app-роль не ограничена, любой авторизованный пользователь читает чужие решения.
→ Исправить: добавить явную проверку владения (findByIdAndUserId(id, userId)) как второй слой, не полагаясь только на RLS. Проверить, что RLS-политики реально существуют (файлы миграций вне области аудита).
Замечание: findById при чужом id возвращает 404 (не 403) — утечки факта существования нет. Строковая конкатенация в SET LOCAL app.user_id = '...' безопасна, т.к. userId — Long из JWT-subject (не пользовательский ввод).

## A02 — Cryptographic Failures
Чисто по коду: BCrypt (BCryptPasswordEncoder с дефолтной стоимостью) для паролей; JWT подписан HS256 (по длине ключа), задан expiration. Секрет и срок жизни приходят из конфига (JwtProperties), в коде не хардкодятся.
minor JwtService.java:30 — алгоритм не закреплён явно (.signWith(key) выбирает HS* по длине ключа).
→ Исправить: явно указать SignatureAlgorithm.HS256 / Jwts.SIG.HS256, чтобы исключить неоднозначность. Прочность самого секрета — вне области (конфиг).

## A03 — Injection (SQL / XSS)
Чисто.
- SQL: только Spring Data JDBC (CrudRepository, derived queries) → prepared statements. Единственный сырой SQL — applyRlsContext, но параметр — Long, не строка.
- XSS: в app.js весь пользовательский/LLM-контент вставляется через textContent (td.textContent, el.textContent = node.text, tdTitle.textContent = item.title и т.д.). innerHTML используется только для очистки (tree.innerHTML = '', body.innerHTML = '') — без внешних данных. Stored-XSS через заголовки/тексты решений отсутствует.

## A05 — Security Misconfiguration
  minor SecurityConfig.java:25-42 — не настроены security-заголовки (http.headers(...): нет HSTS, X-Content-Type-Options, X-Frame-Options/CSP).
  → Исправить: включить http.headers(...) с HSTS + contentTypeOptions() и т.п.
  Примечания (не проблемы): csrf.disable() допустимо для stateless JWT без cookies; CORS не настроен (same-origin SPA — ок); секреты в коде/логах не найдены (apiKey из конфига, в логах не печатается).

## A07 — Authentication Failures
  Чисто по ядру: BCrypt для паролей, единое сообщение «Неверный логин или пароль» при login (нет перечисления), JWT с expiry, сравнение через matches().
  minor AuthService.java:26-28 — перечисление пользователей через регистрацию: 409 «Логин уже занят» раскрывает существование логина.
  → Исправить: не раскрывать, либо ввести rate-limit/капчу на регистрацию.
  minor AuthController.java:21-40 — нет rate-limiting/lockout на /api/login и /api/register (перебор паролей).
  → Исправить: добавить лимит попыток (например, Bucket4j или задержку).
  minor app.js:18-22 — JWT хранится в localStorage. При любом будущем XSS токен утекает; альтернатива — HttpOnly-cookie (но тогда нужен CSRF).
  → Исправить: рассмотреть HttpOnly/Secure cookie либо чётко задокументировать риск.

## A10 — SSRF
  Чисто. LlmClient.java:44-57 — внешний URL берётся из properties.baseUrl() (конфиг, не ввод). Пользовательский текст (decision) уходит только в тело запроса (prompt), не в URL. connectTimeout/readTimeout заданы.

## Итог: 
Критических уязвимостей (blocker) не найдено. Основные зоны риска — зависимость авторизации от БД-RLS (A01) и отсутствие rate-limiting/security-заголовков (A05/A07). Все находки уровня minor.
Не проверялось (вне области): реальное наличие RLS-политик и роль app в миграциях БД, прочность JWT-секрета в application*.yml — это ключевое допущение для вывода по A01/A02.