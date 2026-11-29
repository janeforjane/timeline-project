# Phase 2: Дерево последствий — Research

**Researched:** 2026-11-29
**Domain:** Интерактивная визуализация дерева последствий (frontend, vanilla JS + SVG/HTML, TVA-эстетика)
**Confidence:** HIGH — источник истины — локальные файлы (прочитаны полностью в этой сессии), веб-поиск отключён по конфигурации.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### Раскладка и рендер дерева
- **D-01:** Tidy-раскладка дерева — уровни = колонки (`x = уровень × colGap`), листья равномерно по вертикали (`y = слот листа × rowGap`), внутренний узел = середина детей. Своя реализация на vanilla JS, без React/@tanstack/charts/d3.
- **D-02:** Рендер — SVG рисует только линии-связи; узлы — абсолютно позиционированные HTML-`div` (перенос текста, hover, клик, кнопки).
- **D-03:** Глубина/ширина дерева фиксированы: 3 уровня, 2 ветки на узел (корень → 2 → 4 → 8 финалов). Продуктовое ограничение (GRPH-01, PROJECT.md).
- **D-04:** Дерево раскрывается по клику (on-demand), а не целиком сразу: `partial` = часть веток раскрыта, ветки нельзя закрывать (DESIGN §6). Это уточняет формулировку ROADMAP «полное дерево» в пользу раскрытия по требованию.

#### Связи и стили узлов
- **D-05:** Связи — линии: основная «священная линия» золотая (path по первому ребёнку, при «сделать основной линией» — по выбранному пути), ветки голубые; свечение через `drop-shadow`/`box-shadow` только у линии, веток и заголовка.
- **D-06:** Узлы — текст последствий; обрезка до 4 строк (`-webkit-line-clamp`) с полным текстом в `title`-тултипе; текст по левому краю.
- **D-07:** Цвета и типографика — только CSS-переменные: фон `#231F17`, золото `#E27D1F`, рамка `#EE9835`, ветки `#58A1B1`, текст `#F0EDEB`; единый шрифт JetBrains Mono (Google Fonts). Один акцент (золото), градиенты запрещены.

#### Интерактив узлов
- **D-08:** Клик по узлу → `POST /api/decision` → добавляются 2 ветки (данные — заглушка). Узел с двумя детьми не кликабелен; на уровне 3 (макс) — финал, ветки дальше не строятся. **Расхождение с текстом GRPH-02 («открывает панель») разрешено в пользу DESIGN.md: клик строит ветки, отдельная панель не используется.**
- **D-09:** Hover на конечный узел → подсветка пути до корня + кнопка «Сделать основной линией событий» → остальные ветки «рассыпаются» (CSS transition) → кнопка «Вернуться к ветвлению» восстанавливает.

#### Состояния и AI-UX
- **D-10:** Состояния экрана визуально различимы: `ready` / `empty` / `loading` / `partial` / `error` / `success` / `collapsed` (DESIGN §6).
- **D-11:** Генерация веток = LLM-вызов (медленный). На клик по узлу — состояние загрузки («searching…» + ретро прогресс-бар) или optimistic-заглушка на узле; минимальная видимая пауза ~800 мс (заглушка отвечает мгновенно).
- **D-12:** Fallback: при недоступности LLM — шаблонные ветки + пометка «шаблонно» (не ошибка сервера).
- **D-13:** Кэш: повторный клик по тому же узлу не перегенерирует (не выполнять новый вызов). Собственно кэш/лимит вызовов — Фаза 1; здесь UI должен быть готов к этому.

#### Компоненты экрана
- **D-14:** Ретро-таблица-лог `events / date / time / line` — функциональная (реальные события ветвления), строки группируются по «линии» (dotted-путь `1.2.1`), заголовок sticky.
- **D-15:** HUD — текущая дата/время + IP (заглушка, декорация).
- **D-16:** Рамка экрана (янтарная) + угловые декоративные элементы + фоновая ретро-сетка (CSS background).
- **D-17:** ASCII-маскот Мисс Минутки в `<pre>` янтарным, реплики в speech-bubble при достижении финального узла; анимации sway/blink/pulse.

#### Motion и доступность
- **D-18:** Motion только через CSS `@keyframes`/`transition`: свечение/пульсация заголовка, мигающий курсор, fade/scale появления веток, dissolve при «сделать основной линией», моргание/покачивание маскота. Всё уважает `prefers-reduced-motion` (движение отключается).

#### Стек и ограничения
- **D-19:** Стек фронтенда — plain HTML + CSS + vanilla JS, существующий Spring Boot; **без** React/Tailwind/npm/сборки. — **Reversibility:** costly — переход на React/Tailwind потребует переписывания всего `static/`.
- **D-20:** Don'ts — без градиентов, без эмодзи и «нейрослопа», без изображений/логотипа Marvel (только ASCII-оммаж), свечение не повсюду.

#### Адаптив
- **D-21:** Адаптив — десктоп + мобайл. На `max-width: 720px` дерево вертикальное (слоты → ширина, уровни → высота) с перерисовкой по `matchMedia('change')`; маскот на мобайле скрыт.

### the agent's Discretion
- Точные значения отступов/интервалов (`--col-gap`, `--row-gap`, `--node-width`, `--node-height`, `--tree-pad`) агент выбирает сам; они уже подобраны в реализации, менять без необходимости не нужно.
- Реплики маскота (список строк) — на усмотрение агента (текущие 4 реплики уже есть).

### Deferred Ideas (OUT OF SCOPE)
None — обсуждение осталось в границах фазы. Замечание: формулировки ROADMAP/GRPH («панель», «полное дерево», `final_summary`) расходятся с DESIGN.md — разрешены в пользу DESIGN.md и зафиксированы в D-04 и D-08; сам `final_summary` относится к LLM-контракту Фазы 1.
</user_constraints>

## Project Constraints (from AGENTS.md)

Директивы, обязательные для планировщика и исполнителя (источник: корневой `AGENTS.md`, прочитан в этой сессии):

- **Стек:** Java 17, Spring Boot 3, Maven, PostgreSQL, Thymeleaf/HTMX (минимальный фронт). LLM — российский агрегатор (OpenAI-совместимый API), structured output.
- **Пакет:** `ru.janeforjane.timeline`. Слои: `controller/` → `service/` → `llm/`; LLM-вызовы — только через `service/` (не из контроллера); только SLF4J (без `System.out.println`).
- **Тесты:** JUnit 5, имена `should_..._when_...`. Перед коммитом — `mvn test` и `mvn checkstyle:check` зелёные.
- **Запрещено агенту:** читать/менять/коммитить `.env`, `application-local.yml`, `target/`, `.git/`; выполнять `rm -rf`, `git push --force`, `git reset --hard`; коммитить с падающими тестами/линтером.
- **Остановка приложения:** только по PID (`ss -ltnp | grep :8080` → `kill <PID>`); запрещён `pkill -f "spring-boot:run"` / `pkill -f "TimelineApplication"`.
- **UI-проверка:** e2e-тестом (Playwright Java, `mvn test`), НЕ через браузерный MCP (нет chrome-канала). PNG-скриншоты делает пользователь вручную.
- **Модульное правило `llm/AGENTS.md`** (актуально для Фазы 1, но фиксируется): вызовы LLM только в `llm/`, всегда с таймаутом, всегда fallback, парсинг через DTO (structured output).
- **Язык:** все артефакты/документация — на русском; структурные заголовки GSD не менять.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| GRPH-01 | Пользователь видит дерево глубиной 3 и шириной 2 (корень → 2 → 4 → 8 финалов) | D-01/D-02/D-03. Реализовано: tidy-раскладка + SVG-линии + HTML-узлы в `static/app.js` (`MAX_DEPTH = 3` `[VERIFIED: src/main/resources/static/app.js:4]`), раскрытие по клику (D-04). |
| GRPH-02 | Клик по узлу открывает панель с текстом последствия и кнопкой «Продолжить эту ветку» | D-08: расхождение с DESIGN.md разрешено — клик строит 2 ветки через `POST /api/decision`, отдельной панели нет. Реализовано: `onNodeClick` → `fetchBranches` → `renderTree`. Планировщик опирается на D-08, а не на буквальный текст GRPH-02. |
| GRPH-03 | На уровне 3 вместо следующей развилки отображается итог (`final_summary`) | D-08/D-11: финальный узел не кликабелен (клик → реплика маскота). Сам `final_summary` — LLM-контракт Фазы 1; UI уже готов к нему (узел уровня ≥ 3 помечен `.final`, не строит веток). |
</phase_requirements>

## Summary

Фаза 2 доставляет экран ветвления — интерактивное дерево последствий (глубина 3, ширина 2) в TVA-эстетике. Ключевой факт: **UI уже реализован и работает** в `src/main/resources/static/` (ДЗ#9, ветка `hw/09-ux`), а бэкенд — заглушка (`POST /api/decision → {branches}`). Дизайн-решения зафиксированы в `DESIGN.md` + `docs/research.md` и перенесены в CONTEXT.md (D-01…D-21).

Эта фаза — **верификация и фиксация** уже сделанного, а не сборка с нуля: планирование должно опираться на существующий код `static/index.html` + `static/app.js` + `static/styles.css`, а не переизобретать раскладку, цвета, состояния или motion. Реальный LLM-слой (таймаут, structured output, fallback, кэш, лимит) — **Фаза 1**, от которой Фаза 2 формально зависит (ROADMAP: `Depends on: Phase 1`), но UI уже работает против заглушки и не требует её для своей доставки.

Реализованный функционал (проверено чтением кода в этой сессии): 4 экрана (Ready?/Ввод/Загрузка/Ветвление), tidy-раскладка на SVG-линиях + HTML-узлах, клик по узлу → `POST /api/decision` → +2 ветки, hover→подсветка пути до корня→кнопка «Сделать основной линией событий»→dissolve (`.collapsed`), кнопка «Вернуться к ветвлению», лог-таблица `events/date/time/line` с sticky-заголовком, HUD (дата/время/IP), рамка с углами + ретро-сетка, ASCII-маскот с анимациями sway/blink/pulse, адаптив по `matchMedia('(max-width: 720px)')`, `prefers-reduced-motion`.

**Primary recommendation:** Планировать фазу как верификацию и фиксацию существующего frontend-кода (закрытие GRPH-01…03 с учётом разрешённых расхождений D-04/D-08) через JUnit 5 + Playwright Java e2e; новых библиотек не добавлять, бэкенд-логику LLM не трогать (это Фаза 1).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Рендер дерева (DOM-узлы) | Browser / Client | — | HTML-`div`-узлы создаются/позиционируются в `app.js` (`createNodeEl`); браузер владеет DOM и событиями клика/hover. |
| Отрисовка линий-связей | Browser / Client | — | SVG-`path` строится на клиенте (`drawEdge`), свечение — CSS `filter`/`stroke`. |
| Tidy-раскладка (алгоритм) | Browser / Client | — | Чистая клиентская функция `layout()`/`assignSlots` в `app.js`; зависит только от структуры дерева в памяти. |
| Машина состояний экранов | Browser / Client | — | `showScreen()` + CSS-классы `ready/input/loading/branch`; визуальные состояния `ready/empty/loading/partial/error/success/collapsed/final` (D-10). |
| Вызов `POST /api/decision` | API / Backend | Browser (fetch) | Контракт `{decision} → {branches}`; сейчас заглушка `DecisionController → DecisionService → LlmClient`. Реальный LLM — Фаза 1. |
| Fallback шаблонных веток | Browser (сейчас) / Backend (Фаза 1) | — | Сейчас catch-ветка в `app.js` (`fetchBranches`); по D-12 и правилам `llm/AGENTS.md` в Фазе 1 переносится в сервисный слой. |
| Лог-таблица / HUD | Browser / Client | — | Строки лога и HUD-часы формируются на клиенте (`addLog`, `tickClock`). |
| ASCII-маскот + реплики | Browser / Client | — | `<pre>`-контент загружается из `miss-minutes*.txt` через `fetch`, анимации — CSS `@keyframes`. |

## Standard Stack

Фаза не вводит новых библиотек. Используется **существующий** стек (D-19: plain HTML + CSS + vanilla JS поверх Spring Boot). Раздел `npm install` не применим — **нет внешних frontend-пакетов и сборки**.

### Core
| Компонент | Версия | Роль | Почему стандарт |
|-----------|--------|------|-----------------|
| Spring Boot | 3.3.5 `[VERIFIED: pom.xml:10]` | Отдаёт static-ресурсы + `POST /api/decision` | Существующий бэкенд проекта; статика кладётся в `src/main/resources/static/`. |
| Java | 17 `[VERIFIED: pom.xml:21]` | Рантайм | Зафиксировано в AGENTS.md/стеке проекта. |
| Vanilla JS (ES6) | — | Вся интерактивность дерева | D-19: без React/framework; единственный JS-файл `static/app.js`. |
| CSS (native, custom properties) | — | Тема, motion, адаптив | D-07: только CSS-переменные; без Tailwind/препроцессоров. |
| JetBrains Mono (Google Fonts) | — | Единый моноширинный шрифт | D-07; подключается `<link>` в `index.html`, fallback `'Consolas','Menlo',monospace`. |
| Maven | 3.x | Сборка | Единственный инструмент сборки проекта. |

### Supporting
| Компонент | Версия | Роль | Когда используется |
|-----------|--------|------|---------------------|
| JUnit 5 | (spring-boot-starter-test) | Unit/integration-тесты | Все тесты Java-слоя; имена `should_..._when_...`. |
| Playwright (Java) | 1.65.1 `[VERIFIED: pom.xml:24]` | e2e-проверка UI | `DecisionPageE2eTest` — единственный разрешённый способ проверки UI (не браузерный MCP). |
| Checkstyle | 10.17.0 `[VERIFIED: pom.xml:59]` | Линтер | `mvn checkstyle:check` перед коммитом. |
| Spotless (googleJavaFormat AOSP) | 2.43.0 `[VERIFIED: pom.xml:23]` | Форматирование | `mvn spotless:check` (quality gate). |

### Alternatives Considered
| Вместо | Можно было | Трейдофф |
|--------|-----------|----------|
| Vanilla tidy-раскладка | React + @tanstack/charts + d3 (`tidy-tree.md`) | Отвергнуто осознанно (docs/research.md): не наш стек, лишний нейрослоп. D-01 закрепляет vanilla. |
| Tailwind CSS | utility-классы | Отвергнуто: D-19/D-20, plain CSS-переменные достаточно для минимального экрана. |

**Проверка версий:** версии взяты из `pom.xml` (прочитан в этой сессии), а не из training data. Новых пакетов устанавливать не нужно — фаза не добавляет зависимостей.

## Package Legitimacy Audit

Не применимо: фаза **не устанавливает внешних пакетов** (frontend — plain HTML/CSS/JS; backend-зависимости уже присутствуют в `pom.xml`). Все используемые библиотеки (Spring Boot, Playwright, Checkstyle, Spotless) — уже в проекте и валидированы в предыдущих фазах.

## Architecture Patterns

### System Architecture Diagram

```
[Пользователь: Enter/клик] ──► [screen-ready] ──► [screen-input]
                                        │  ввод решения + «Создать ветвление»
                                        ▼
                              [screen-loading: searching… + прогресс-бар]
                                        │  createRoot() → fetchBranches(text)
                                        ▼
                        ┌───────────────────────────────────────────┐
                        │  POST /api/decision  {decision}           │
                        │  (Browser fetch)                          │
                        │      │                                    │
                        │      ▼ (API / Backend — заглушка)         │
                        │  DecisionController → DecisionService     │
                        │      → LlmClient.generate()               │
                        │      │  возвращает {branches:[a,b]}       │
                        │      ▼                                    │
                        └───────────────────────────────────────────┘
                                        │  onNodeClick(node) при клике по узлу
                                        ▼
                              [screen-branch: дерево]
                   ┌───────────────┬────────────────┬──────────────┐
                   │  tidy-раскладка│  SVG-линии     │  лог-таблица │
                   │  + HTML-узлы   │  (золото/ветки)│  + HUD       │
                   │  (клик→+2 ветки│  hover→путь     │              │
                   │   финал→реплика│  «основная      │              │
                   │   маскота)     │   линия»→collapse│             │
                   └───────────────┴────────────────┴──────────────┘
```

Внешние зависимости: Google Fonts (JetBrains Mono, деградирует к системному mono при отсутствии сети); `miss-minutes*.txt` (локальные static-ресурсы, грузятся `fetch`). Единственная серверная точка — `POST /api/decision`.

### Recommended Project Structure (уже существует)
```
src/main/resources/static/
├── index.html            # 4 секции-экрана (ready/input/loading/branch)
├── styles.css            # CSS-переменные темы, компоненты, motion, адаптив
├── app.js                # IIFE: машина состояний, tidy-раскладка, рендер, интерактив
├── miss-minutes.txt      # ASCII-маскот (открытые глаза)
└── miss-minutes-blink.txt# ASCII-маскот (кадр мигания)
src/main/java/ru/janeforjane/timeline/
├── controller/DecisionController.java   # POST /api/decision
├── controller/dto/…                     # DecisionRequest/DecisionResponse (records)
├── service/DecisionService.java         # бизнес-слой (заглушка)
└── llm/LlmClient.java                   # LLM-заглушка (реальный — Фаза 1)
src/test/java/ru/janeforjane/timeline/
├── controller/DecisionPageE2eTest.java  # Playwright e2e
└── service/DecisionServiceTest.java     # unit
```

### Pattern 1: Tidy-раскладка дерева (vanilla JS)
**Что:** уровни = колонки, листья равномерно по вертикали, внутренний узел = середина детей.
**Когда использовать:** вся раскладка дерева; без внешних библиотек (D-01).
**Пример (реальный код):**
```javascript
// Источник: src/main/resources/static/app.js:101-118
function layout(node) {
    const leaves = [];
    const collectLeaves = (n) => {
        if (n.children.length === 0) leaves.push(n);
        else n.children.forEach(collectLeaves);
    };
    collectLeaves(node);
    leaves.forEach((n, i) => (n.slot = i));

    const assignSlots = (n) => {
        n.children.forEach(assignSlots);
        if (n.children.length > 0) {
            const sum = n.children.reduce((acc, c) => acc + c.slot, 0);
            n.slot = sum / n.children.length;
        }
    };
    assignSlots(node);
}
```

### Pattern 2: SVG-линии + HTML-узлы
**Что:** SVG рисует только связи (`path`), узлы — абсолютно позиционированные HTML-`div` (D-02).
**Когда использовать:** весь рендер связей; HTML-узлы ради переноса текста/hover/клика.
**Пример (реальный код):**
```javascript
// Источник: src/main/resources/static/app.js:188-215 (сокращённо)
function drawEdge(svg, parent, child, coords) {
    // ... чтение --node-width / --node-height / matchMedia ...
    const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
    // горизонтальный вариант:
    // path.setAttribute('d', `M ${x1} ${p.y} H ${mx} V ${c.y} H ${x2}`);
    // вертикальный (мобайл, max-width:720px):
    // path.setAttribute('d', `M ${p.x} ${y1} V ${my} H ${c.x} V ${y2}`);
    group.appendChild(path);
    svg.appendChild(group);
}
```

### Pattern 3: Машина состояний экранов
**Что:** 4 DOM-секции переключаются через класс `.hidden`; визуальные состояния узлов — через классы `loading/final/clickable/highlight/main` и контейнер `.collapsed`.
**Когда использовать:** навигация Ready?→Ввод→Загрузка→Ветвление и состояния дерева (D-10).
**Пример (реальный код):**
```javascript
// Источник: src/main/resources/static/app.js:39-42
function showScreen(name) {
    Object.values(screens).forEach((s) => s.classList.add('hidden'));
    screens[name].classList.remove('hidden');
}
```

### Anti-Patterns to Avoid
- **`innerHTML` для пользовательских строк:** использовать только `textContent` (XSS). Код уже соблюдает это; `innerHTML = ''` применяется исключительно для очистки контейнера.
- **Перегенерация раскрытого узла:** `onNodeClick` возвращается рано при `node.children.length > 0` — не ломать это (D-13: без повторного вызова).
- **Градиенты/эмодзи/изображения Marvel:** запрещены D-20 — не вносить.
- **Внешние анимации вне `prefers-reduced-motion`:** все `@keyframes`/`transition` должны оставаться под глобальным reduce-блоком (styles.css:546-556).

## Don't Hand-Roll

| Проблема | Не строить самому | Использовать | Почему |
|----------|-------------------|--------------|--------|
| Раскладка дерева/графа | Новый layout-движок | Существующая tidy-функция `layout()` в `app.js` | D-01: vanilla-реализация уже есть; d3/React отвёргнуты. |
| XSS-безопасный вывод текста | Строковая конкатенация в HTML | `textContent`/`createElement` (уже используется) | Исключает инъекцию через пользовательский ввод. |
| UI-проверка | Браузерный MCP / ручной скрин | Playwright Java e2e (`DecisionPageE2eTest`) | В среде нет chrome-канала (AGENTS.md); e2e — единственный автоматический способ. |
| Fallback LLM | Самописные шаблоны в контроллере | Сервисный слой → `llm/` (Фаза 1) | Правило `llm/AGENTS.md`: fallback/таймаут/structured output только в `llm/`. |

**Key insight:** Дерево — это визуализация, а не персистентная структура: вся модель дерева живёт в памяти браузера (`root`/`nodeEls`/`edgeEls`), персистентность — отдельная Фаза 3. Не строить серверную модель дерева в этой фазе.

## Common Pitfalls

### Pitfall 1: Обрезка текста узла (line-clamp)
**Что идёт не так:** длинный текст последствия распирает узел или залезает на соседей.
**Почему:** фиксированная ширина узла + многострочный текст.
**Как избегать:** `display:-webkit-box; -webkit-line-clamp:4; overflow:hidden` + полный текст в `title`-тултипе — уже реализовано `[VERIFIED: src/main/resources/static/styles.css:323-326]` и `app.js:229` (`el.title = node.text`). Не убирать `line-clamp`.
**Признаки:** узлы разной высоты, наложение подписей, обрезанный без тултипа текст.

### Pitfall 2: Позиционирование маскота поверх лог-таблицы
**Что идёт не так:** маскот/пузырь перекрывают лог или вылезают за рамку при resize.
**Почему:** абсолютное позиционирование `right/bottom` в `px` внутри `.frame`.
**Как избегать:** держать `.mascot-wrap` и `.bubble` с `position:absolute` + `z-index` и `pointer-events:none`; на мобайле маскот скрыт (`display:none` в media-query) `[VERIFIED: src/main/resources/static/styles.css:446-453, 539-541]`. При правках проверять перекрытие на узких экранах.
**Признаки:** маскот перекрывает кнопку «Вернуться к ветвлению» или строки лога.

### Pitfall 3: `prefers-reduced-motion`
**Что идёт не так:** движение не отключается для пользователей с reduce-настройкой — нарушение доступности.
**Почему:** множество `@keyframes` (blink/pulse/progress/mascot-*).
**Как избегать:** глобальный reduce-блок уже есть (`animation-duration:0.001ms` + отключение `mascot-blink`) `[VERIFIED: src/main/resources/static/styles.css:546-556]`. Не добавлять анимации вне этого блока.
**Признаки:** анимации проигрываются при включённом «уменьшить движение» в ОС.

### Pitfall 4: Смена ориентации / resize (matchMedia)
**Что идёт не так:** при повороте телефона дерево остаётся горизонтальным или съезжает.
**Почему:** раскладка вычисляется один раз, без пересчёта на resize.
**Как избегать:** `window.matchMedia('(max-width: 720px)').addEventListener('change', () => { if (root) renderTree(); })` `[VERIFIED: src/main/resources/static/app.js:428-430]`; внутри `renderTree` ветвление на `vertical` по тому же `matchMedia`. Не удалять обработчик.
**Признаки:** при rotate координаты узлов/линий не совпадают.

### Pitfall 5: Fallback-логика в двух местах (текущее состояние)
**Что идёт не так:** сейчас шаблонные ветки возвращаются клиентом (`catch` в `fetchBranches` → `['Шаблонная ветка A','Шаблонная ветка B']`), а заглушка `LlmClient` возвращает success с `['тестовый вариант 1','тестовый вариант 2']` — пометка «шаблонно» (`#note`) сработает только при сетевой ошибке, а не при настоящем LLM-fallback.
**Почему:** бэкенд ещё не реализует D-12 (это Фаза 1).
**Как избегать:** не «чинить» fallback в этой фазе — это задача Фазы 1; UI уже готов принимать `{branches}` и показывать `#note`. Закрепить это как зависимость.
**Признаки:** при отключённом бэкенде показываются «Шаблонная ветка», при работающем — «тестовый вариант».

## Code Examples

Проверенные паттерны из реального кода проекта (источник истины — прочитанные файлы).

### Безопасный вывод пользовательского текста (anti-XSS)
```javascript
// Источник: src/main/resources/static/app.js:217-230 (фрагмент)
function createNodeEl(node, p) {
    const el = document.createElement('div');
    el.className = 'node';
    el.style.left = p.x + 'px';
    el.style.top = p.y + 'px';
    // ...
    el.textContent = node.text;   // НЕ innerHTML
    el.title = node.text;         // полный текст в тултипе (line-clamp → 4 строки)
}
```

### Валидация ввода перед отправкой
```javascript
// Источник: src/main/resources/static/app.js:330-336 (фрагмент)
async function createRoot() {
    const input = $('#decision');
    const text = input.value.trim();
    if (!text) {           // пустой/пробельный ввод не отправляется
        input.focus();
        return;
    }
    // ...
}
```

### Минимальная видимая пауза загрузки (~800 мс)
```javascript
// Источник: src/main/resources/static/app.js:48-54
async function withMinDelay(fn) {
    const started = Date.now();
    const result = await fn();
    const remain = MIN_LOAD_MS - (Date.now() - started);   // MIN_LOAD_MS = 800
    if (remain > 0) await sleep(remain);
    return result;
}
```

### Лог-таблица с группировкой по линии и sticky-заголовком
```javascript
// Источник: src/main/resources/static/app.js:376-399 (фрагмент)
function addLog(text, line) {
    // cells = [text, дата, время, line]; td.textContent = value
    // вставка с сортировкой по dotted-пути: row.dataset.line > line
    $('.log-wrap').scrollTop = $('.log-wrap').scrollHeight;
}
```
CSS sticky-заголовок: `[VERIFIED: src/main/resources/static/styles.css:423-432]`.

## State of the Art

| Старый подход | Текущий подход | Когда изменено | Эффект |
|---------------|----------------|----------------|--------|
| React + @tanstack/charts + d3 (`tidy-tree.md`) | Vanilla JS: ручная tidy-раскладка + SVG/HTML | Зафиксировано в DESIGN.md/docs-research (до ДЗ#9) | Нет npm-сборки, меньше зависимостей, полный контроль над TVA-темой. |
| «Полное дерево сразу» (формулировка ROADMAP) | Раскрытие по клику (on-demand, `partial`) | D-04 (CONTEXT) | Меньше LLM-вызовов, дерево строится инкрементально. |
| «Панель при клике по узлу» (GRPH-02) | Клик строит 2 ветки напрямую | D-08 (CONTEXT) | Проще UX, нет лишнего слоя-панели. |

**Устаревшее/отвергнутое:**
- React / Tailwind / d3 / @tanstack/charts — отвергнуты (D-19, docs/research.md); не возвращаться.
- Градиенты, эмодзи, изображения Marvel — запрещены (D-20).

## Assumptions Log

Все значимые утверждения в этом research прочитаны напрямую из локальных файлов в этой сессии и помечены `[VERIFIED: путь:строки]`. Веб-исследование не проводилось (отключено в `config.json`). Единственные допущения о **будущем** (не о текущем состоянии кода):

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Реальный LLM-слой, кэш, лимит и серверный fallback появятся в Фазе 1 и изменят только контракт/поведение `POST /api/decision`, не ломая текущий UI (D-12/D-13, ROADMAP `Depends on: Phase 1`). | Summary / Pitfall 5 | Низкий — UI уже работает против заглушки; при изменении формы ответа Фазы 1 потребуется правка `fetchBranches`. |
| A2 | Playwright Java скачает/использует собственный chromium при прогоне e2e (в среде агента браузерного chrome-канала нет — поэтому UI проверяется e2e, а не MCP). | Validation Architecture / Environment | Средний — если chromium недоступен на машине прогона, e2e не запустится (см. Environment Availability). |

Если таблица непустая — реальных `[ASSUMED]`-утверждений о коде нет: всё остальное верифицировано чтением файлов.

## Open Questions

1. **`final_summary` на уровне 3 (GRPH-03)**
   - Что знаем: финальный узел уже не кликабелен (клик → реплика маскота); сам итог — LLM-контракт Фазы 1 (D-08/D-11).
   - Что неясно: точный формат/поле ответа Фазы 1, который заменит текущую заглушку.
   - Рекомендация: `(RESOLVED)` для этой фазы — UI готов, итог-контракт отложен до Фазы 1.

2. **Точное поведение fallback-пометки «шаблонно»**
   - Что знаем: `#note` показывается при `result.template` (сейчас только при сетевой ошибке fetch).
   - Что неясно: когда бэкенд начнёт возвращать шаблонные ветки в штатном fallback (Фаза 1).
   - Рекомендация: `(RESOLVED)` — вне границ Фазы 2.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Java (JDK) | Spring Boot runtime/сборка | ✓ | 17 `[VERIFIED: pom.xml:21]` | — |
| Maven | Сборка/тесты | ✓ | — | — |
| Spring Boot | Статика + API | ✓ | 3.3.5 `[VERIFIED: pom.xml:10]` | — |
| Playwright chromium | `DecisionPageE2eTest` | ⚠ (см. A2) | 1.65.1 `[VERIFIED: pom.xml:24]` | Проверка вручную пользователем, если chromium недоступен на машине прогона. |
| Google Fonts (JetBrains Mono) | Тема/типографика | ⚠ (сеть) | — | Fallback `'Consolas','Menlo',monospace` `[VERIFIED: styles.css:7]` — экран остаётся читаемым офлайн. |
| PostgreSQL | — (не в этой фазе) | — | — | Персистентность — Фаза 3. |

**Missing dependencies with no fallback:** нет — стек проекта уже установлен.
**Missing dependencies with fallback:** Playwright chromium (fallback — ручная проверка UI пользователем); Google Fonts (fallback — системный mono).

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (через `spring-boot-starter-test`) + Playwright Java 1.65.1 для e2e |
| Config file | нет отдельного — Spring Boot auto-config; e2e через `@SpringBootTest(RANDOM_PORT)` |
| Quick run command | `mvn test -Dtest=DecisionServiceTest` |
| Full suite command | `mvn test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| GRPH-01 | Дерево рендерится (≥3 узла после создания корня) | e2e | `mvn test -Dtest=DecisionPageE2eTest#should_render_tree_when_decision_submitted` | ✅ `DecisionPageE2eTest.java:35-54` |
| GRPH-02 | Клик по узлу добавляет ветки (≥5 узлов после клика) | e2e | `mvn test -Dtest=DecisionPageE2eTest#should_add_branches_when_node_clicked` | ✅ `DecisionPageE2eTest.java:56-71` |
| GRPH-03 | Финальный узел не строит ветки (уровень ≥ 3) | e2e (Wave 0 gap) | `mvn test -Dtest=DecisionPageE2eTest` (новый тест) | ❌ Wave 0 — требуется новый e2e-тест |

**Примечание по формулировке тестов:** существующие e2e-тесты написаны в стиле `should_..._when_...` и проверяют счётчик узлов (`#tree .node`) — этого достаточно для GRPH-01/GRPH-02. Для GRPH-03 прямого e2e-теста «финал не кликабелен/не строит ветки» нет — это Wave 0 gap.

### Sampling Rate
- **Per task commit:** `mvn test -Dtest=DecisionPageE2eTest` (быстрый UI-смоук) + `mvn checkstyle:check`
- **Per wave merge:** `mvn test` (весь набор, включая Playwright)
- **Phase gate:** полный `mvn test` + `mvn checkstyle:check` зелёные перед `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `DecisionPageE2eTest` — новый тест на GRPH-03: после доведения ветки до уровня 3 финальный узел (`.node.final`) не добавляет новых узлов по клику, а показывает реплику маскота.
- [ ] Опционально: unit-тест `DecisionServiceTest` на заглушку возвращает ровно 2 ветки (существующий файл `DecisionServiceTest.java` — проверить покрытие).

## Security Domain

> `security_enforcement: true` (config.json), уровень ASVS 1.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V1 Architecture | да | Единая точка входа `POST /api/decision`; static-ресурсы отделены от API. |
| V5 Input Validation | да | Клиентская валидация пустого ввода (`trim`); серверная валидация — зона Фазы 1 (сейчас контроллер не валидирует `decision`). |
| V3 Session / V4 Access | нет | Single-user локальный инструмент; авторизация явно вне scope (REQUIREMENTS «Out of Scope»). |
| V6 Cryptography | нет | Криптография в фазе не используется. |

### Known Threat Patterns for {plain JS + Spring Boot stub}
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Stored/reflected XSS через текст последствия (узел/лог/реплика) | Tampering / Info Disclosure | Весь пользовательский текст выводится через `textContent`, а не `innerHTML` — `[VERIFIED: src/main/resources/static/app.js:228, 388, 33]`. Планировщик: не вводить `innerHTML` для данных. |
| Injection через `decision` в запрос | Tampering | Поле отправляется как JSON (`JSON.stringify({decision})`); клиентская проверка пустого ввода. Серверная валидация/лимит длины — Фаза 1. |
| Открытый redirect/подмена внешнего ресурса | Spoofing | Внешние ресурсы ограничены Google Fonts (шрифт) + локальные static; не подключать сторонние скрипты. |

## Sources

### Primary (HIGH confidence) — локальные файлы, прочитаны целиком в этой сессии
- `.planning/phases/02-derevo-posledstviy/02-CONTEXT.md` — решения D-01…D-21, canonical refs, code insights.
- `DESIGN.md` — дизайн-спека (§1 атмосфера … §10 don'ts).
- `docs/research.md` — продуктовый research (аналоги, оси взяли/отвергли).
- `design/references/README.md`, `tidy-tree.md`, `tva-theme.md` — референсы.
- `src/main/resources/static/index.html` — 4 экрана, компоненты, подключение шрифта/скриптов.
- `src/main/resources/static/app.js` — машина состояний, tidy-раскладка, рендер, интерактив, лог, HUD, маскот.
- `src/main/resources/static/styles.css` — CSS-переменные, компоненты, motion, адаптив, reduced-motion.
- `src/main/java/.../controller/DecisionController.java`, `service/DecisionService.java`, `llm/LlmClient.java`, `controller/dto/*` — бэкенд-заглушка.
- `src/test/java/.../DecisionPageE2eTest.java`, `service/DecisionServiceTest.java` — тесты.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` — GRPH-01…03, границы фаз.
- `.planning/config.json` — флаги (поиск выключен, nyquist_validation=true, security_enforcement=true).
- `pom.xml` — версии стека (Spring Boot 3.3.5, Playwright 1.65.1, Checkstyle 10.17.0, Spotless 2.43.0).
- `AGENTS.md` (корень) + `llm/AGENTS.md` — конвенции и запреты.

### Secondary (MEDIUM confidence)
- Отсутствуют — веб-поиск отключён (config.json: все search-флаги `false`).

### Tertiary (LOW confidence)
- Отсутствуют.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — версии из `pom.xml`, стек из D-19/AGENTS.md; новых пакетов нет.
- Architecture: HIGH — шаблоны прочитаны из реального `app.js`/`styles.css`.
- Pitfalls: HIGH — выведены из фактического кода (line-clamp, mascot positioning, reduced-motion, matchMedia, fallback).

**Research date:** 2026-11-29
**Valid until:** 2026-11-29 + 30 дней (стабильный проект, UI-код не меняется часто) — но при старте Фазы 1 перепроверить контракт `POST /api/decision`.
