(() => {
    'use strict';

    const MAX_DEPTH = 3;
    const MIN_LOAD_MS = 800;

    const $ = (sel) => document.querySelector(sel);

    const screens = {
        auth: $('#screen-auth'),
        ready: $('#screen-ready'),
        input: $('#screen-input'),
        loading: $('#screen-loading'),
        branch: $('#screen-branch'),
        history: $('#screen-history'),
    };

    const TOKEN_KEY = 'timeline_token';

    const token = () => localStorage.getItem(TOKEN_KEY);
    const setToken = (t) => localStorage.setItem(TOKEN_KEY, t);
    const clearToken = () => localStorage.removeItem(TOKEN_KEY);

    function showAuth() {
        clearToken();
        showScreen('auth');
    }

    async function apiFetch(path, options) {
        const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
        const t = token();
        if (t) headers['Authorization'] = 'Bearer ' + t;
        const res = await fetch(path, Object.assign({}, options, { headers }));
        if (res.status === 401) {
            showAuth();
            const err = new Error('unauthorized');
            err.auth = true;
            throw err;
        }
        return res;
    }

    function isAuthError(err) {
        return !!err && err.auth === true;
    }

    /* ---------- экран входа/регистрации ---------- */
    let authMode = 'login';

    function updateAuthMode() {
        $('#tab-login').classList.toggle('active', authMode === 'login');
        $('#tab-register').classList.toggle('active', authMode === 'register');
        $('#tab-login').setAttribute('aria-selected', String(authMode === 'login'));
        $('#tab-register').setAttribute('aria-selected', String(authMode === 'register'));
        $('#auth-submit').textContent = authMode === 'login' ? 'войти' : 'создать аккаунт';
    }

    function showAuthError(message) {
        const el = $('#auth-error');
        el.textContent = message;
        el.classList.remove('hidden');
    }

    function hideAuthError() {
        $('#auth-error').classList.add('hidden');
    }

    function authErrorMessage(status) {
        if (status === 401) return 'неверный логин или пароль';
        if (status === 409) return 'логин уже занят';
        if (status === 400) return 'логин и пароль обязательны';
        return 'ошибка (' + status + ')';
    }

    async function submitAuth(event) {
        event.preventDefault();
        hideAuthError();
        const login = $('#auth-login').value.trim();
        const password = $('#auth-password').value;
        if (!login || !password) {
            showAuthError('логин и пароль обязательны');
            return;
        }
        const path = authMode === 'login' ? '/api/login' : '/api/register';
        try {
            const res = await fetch(path, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ login, password }),
            });
            if (!res.ok) {
                showAuthError(authErrorMessage(res.status));
                return;
            }
            const data = await res.json();
            setToken(data.token);
            hideAuthError();
            $('#auth-form').reset();
            showScreen('ready');
        } catch (err) {
            showAuthError('сеть недоступна');
        }
    }

    $('#tab-login').addEventListener('click', () => {
        authMode = 'login';
        updateAuthMode();
    });
    $('#tab-register').addEventListener('click', () => {
        authMode = 'register';
        updateAuthMode();
    });
    $('#auth-form').addEventListener('submit', submitAuth);

    let root = null;
    let nextId = 1;
    const nodeEls = new Map();
    const edgeEls = new Map();

    const pad = (n, len) => String(n).padStart(len, '0');

    const BUBBLE_LINES = [
        'уже надо решать — хватит множить реальности',
        'эта линия дошла до конца',
        'дальше веток нет — это предел',
        'пора выбрать главную линию',
    ];
    let bubbleTimer = null;

    function showBubble(line) {
        const bubble = $('#bubble');
        bubble.textContent = line;
        bubble.classList.remove('hidden');
        if (bubbleTimer) clearTimeout(bubbleTimer);
        bubbleTimer = setTimeout(() => bubble.classList.add('hidden'), 3000);
    }

    function showScreen(name) {
        Object.values(screens).forEach((s) => s.classList.add('hidden'));
        screens[name].classList.remove('hidden');
    }

    function sleep(ms) {
        return new Promise((resolve) => setTimeout(resolve, ms));
    }

    async function withMinDelay(fn) {
        const started = Date.now();
        const result = await fn();
        const remain = MIN_LOAD_MS - (Date.now() - started);
        if (remain > 0) await sleep(remain);
        return result;
    }

    /* ---------- экран Ready? ---------- */
    document.addEventListener('keydown', (event) => {
        if (event.key === 'Enter' && !screens.ready.classList.contains('hidden')) {
            showScreen('input');
            $('#decision').focus();
        }
    });
    screens.ready.addEventListener('click', () => {
        showScreen('input');
        $('#decision').focus();
    });

    /* ---------- LLM (заглушка) ---------- */
    async function fetchBranches(decision, level) {
        try {
            const res = await apiFetch('/api/decision', {
                method: 'POST',
                body: JSON.stringify({ decision, level }),
            });
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const data = await res.json();
            const branches = (data.branches || []).map((b) =>
                typeof b === 'string' ? b : b.consequence
            );
            return { branches, template: data.template || false };
        } catch (err) {
            if (isAuthError(err)) throw err;
            return { branches: ['Шаблонная ветка A', 'Шаблонная ветка B'], template: true };
        }
    }

    /* ---------- модель дерева ---------- */
    function makeNode(text, level, parent) {
        const line = parent ? parent.line + '.' + (parent.children.length + 1) : '1';
        return { id: nextId++, text, level, parent: parent || null, children: [], slot: 0, line };
    }

    function pathToRoot(node) {
        const path = [];
        let cur = node;
        while (cur) {
            path.unshift(cur);
            cur = cur.parent;
        }
        return path;
    }

    /* ---------- tidy-раскладка ---------- */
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

    /* ---------- золотая основная линия (по первому ребёнку) ---------- */
    function markPrimarySpine(node) {
        const clear = (n) => {
            n.primary = false;
            n.children.forEach(clear);
        };
        clear(node);
        let cur = node;
        while (cur) {
            cur.primary = true;
            cur = cur.children[0];
        }
    }

    /* ---------- рендер ---------- */
    function renderTree() {
        const tree = $('#tree');
        tree.innerHTML = '';
        tree.classList.remove('collapsed');
        $('#back-btn').classList.add('hidden');
        nodeEls.clear();
        edgeEls.clear();

        if (!root) return;

        layout(root);
        markPrimarySpine(root);

        const css = getComputedStyle(document.documentElement);
        const colGap = parseFloat(css.getPropertyValue('--col-gap'));
        const rowGap = parseFloat(css.getPropertyValue('--row-gap'));
        const nodeW = parseFloat(css.getPropertyValue('--node-width'));
        const pad = parseFloat(css.getPropertyValue('--tree-pad'));
        const vertical = window.matchMedia('(max-width: 720px)').matches;

        const coords = new Map();
        let maxLevel = 0;
        let maxSlot = 0;
        const walk = (n) => {
            maxLevel = Math.max(maxLevel, n.level);
            maxSlot = Math.max(maxSlot, n.slot);
            const x = vertical ? pad + n.slot * rowGap : pad + n.level * colGap;
            const y = vertical ? pad + n.level * colGap : pad + n.slot * rowGap;
            coords.set(n.id, { x, y });
            n.children.forEach(walk);
        };
        walk(root);

        if (vertical) {
            tree.style.width = pad * 2 + maxSlot * rowGap + nodeW + 'px';
            tree.style.height = pad * 2 + maxLevel * colGap + rowGap + 'px';
        } else {
            tree.style.width = pad * 2 + maxLevel * colGap + nodeW + 'px';
            tree.style.height = pad * 2 + maxSlot * rowGap + rowGap + 'px';
        }

        const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('class', 'links');
        svg.setAttribute('width', tree.style.width);
        svg.setAttribute('height', tree.style.height);
        tree.appendChild(svg);

        const drawNode = (n) => {
            const p = coords.get(n.id);
            n.children.forEach((child) => drawEdge(svg, n, child, coords));
            const el = createNodeEl(n, p);
            tree.appendChild(el);
            nodeEls.set(n.id, el);
            n.children.forEach(drawNode);
        };
        drawNode(root);
    }

    function drawEdge(svg, parent, child, coords) {
        const p = coords.get(parent.id);
        const c = coords.get(child.id);
        const css = getComputedStyle(document.documentElement);
        const nodeW = parseFloat(css.getPropertyValue('--node-width'));
        const nodeH = parseFloat(css.getPropertyValue('--node-height'));
        const vertical = window.matchMedia('(max-width: 720px)').matches;

        const group = document.createElementNS('http://www.w3.org/2000/svg', 'g');
        group.setAttribute('class', 'edge');
        if (child.primary) group.classList.add('gold');

        const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
        if (vertical) {
            const y1 = p.y + nodeH / 2;
            const y2 = c.y - nodeH / 2;
            const my = (y1 + y2) / 2;
            path.setAttribute('d', `M ${p.x} ${y1} V ${my} H ${c.x} V ${y2}`);
        } else {
            const x1 = p.x + nodeW / 2;
            const x2 = c.x - nodeW / 2;
            const mx = (x1 + x2) / 2;
            path.setAttribute('d', `M ${x1} ${p.y} H ${mx} V ${c.y} H ${x2}`);
        }
        group.appendChild(path);
        svg.appendChild(group);
        edgeEls.set(child.id, group);
    }

    function createNodeEl(node, p) {
        const el = document.createElement('div');
        el.className = 'node';
        el.style.left = p.x + 'px';
        el.style.top = p.y + 'px';

        if (node.level === 0) el.classList.add('root');
        if (node.loading) {
            el.classList.add('loading');
            el.textContent = 'searching…';
        } else {
            el.textContent = node.text;
            el.title = node.text;
        }

        if (node.level >= MAX_DEPTH) {
            el.classList.add('final');
            el.addEventListener('click', () => {
                const line = BUBBLE_LINES[Math.floor(Math.random() * BUBBLE_LINES.length)];
                showBubble(line);
            });
        }

        if (!node.loading && node.level < MAX_DEPTH && node.children.length < 2) {
            el.classList.add('clickable');
            el.setAttribute('role', 'button');
            el.setAttribute('tabindex', '0');
            el.addEventListener('click', () => onNodeClick(node));
            el.addEventListener('keydown', (event) => {
                if (event.key === 'Enter' || event.key === ' ') {
                    event.preventDefault();
                    onNodeClick(node);
                }
            });
        }

        if (node.level > 0 && node.children.length === 0) {
            const action = document.createElement('button');
            action.type = 'button';
            action.className = 'node-action';
            action.textContent = 'Сделать основной линией событий';
            action.addEventListener('click', (event) => {
                event.stopPropagation();
                applyMainLine(node);
            });
            el.appendChild(action);

            el.addEventListener('mouseenter', () => highlightPath(node));
            el.addEventListener('mouseleave', clearHighlight);
        }

        return el;
    }

    /* ---------- интерактив ---------- */
    async function onNodeClick(node) {
        if (node.loading || node.children.length > 0 || node.level >= MAX_DEPTH) return;
        node.loading = true;
        renderTree();

        let result;
        try {
            result = await withMinDelay(() => fetchBranches(node.text, node.level));
        } catch (err) {
            node.loading = false;
            if (isAuthError(err)) return;
            throw err;
        }
        node.loading = false;
        result.branches.forEach((text) => {
            const child = makeNode(text, node.level + 1, node);
            node.children.push(child);
            addLog(text, child.line);
        });
        if (result.template) showNote();

        renderTree();
    }

    function highlightPath(node) {
        pathToRoot(node).forEach((n, i) => {
            const nodeEl = nodeEls.get(n.id);
            if (nodeEl) nodeEl.classList.add('highlight');
            if (i > 0) {
                const edgeEl = edgeEls.get(n.id);
                if (edgeEl) edgeEl.classList.add('highlight');
            }
        });
    }

    function clearHighlight() {
        nodeEls.forEach((el) => el.classList.remove('highlight'));
        edgeEls.forEach((el) => el.classList.remove('highlight'));
    }

    function applyMainLine(node) {
        clearHighlight();
        const clearPrimary = (n) => {
            n.primary = false;
            n.children.forEach(clearPrimary);
        };
        clearPrimary(root);
        const path = pathToRoot(node);
        path.forEach((n, i) => {
            n.primary = true;
            const nodeEl = nodeEls.get(n.id);
            if (nodeEl) nodeEl.classList.add('main');
            if (i > 0) {
                const edgeEl = edgeEls.get(n.id);
                if (edgeEl) edgeEl.classList.add('main');
            }
        });
        $('#tree').classList.add('collapsed');
        $('#back-btn').classList.remove('hidden');
    }

    $('#back-btn').addEventListener('click', () => {
        renderTree();
    });

    /* ---------- создание корня ---------- */
    $('#create-btn').addEventListener('click', createRoot);
    $('#decision').addEventListener('keydown', (event) => {
        if (event.key === 'Enter') createRoot();
    });
    $('#decision').addEventListener('input', hideInputError);

    function showInputError(message) {
        const el = $('#input-error');
        el.textContent = message;
        el.classList.remove('hidden');
    }

    function hideInputError() {
        $('#input-error').classList.add('hidden');
    }

    async function createRoot() {
        const input = $('#decision');
        const text = input.value.trim();
        if (!text) {
            input.focus();
            showInputError('введи решение — поле не может быть пустым');
            return;
        }
        hideInputError();

        let result;
        try {
            result = await runLoading(() => fetchBranches(text, 0));
        } catch (err) {
            if (isAuthError(err)) return;
            throw err;
        }
        root = makeNode(text, 0, null);
        addLog(text, root.line);
        result.branches.forEach((childText) => {
            const child = makeNode(childText, 1, root);
            root.children.push(child);
            addLog(childText, child.line);
        });
        if (result.template) showNote();

        renderTree();
        showScreen('branch');
    }

    async function runLoading(fn) {
        showScreen('loading');
        const status = $('#loading-status');
        const messages = ['searching', 'initializing', 'branching'];
        let i = 0;
        status.textContent = messages[0];
        const ticker = setInterval(() => {
            i = (i + 1) % messages.length;
            status.textContent = messages[i];
        }, 400);
        screens.loading.classList.add('active');
        try {
            return await withMinDelay(fn);
        } finally {
            clearInterval(ticker);
            screens.loading.classList.remove('active');
        }
    }

    function showNote() {
        $('#note').classList.remove('hidden');
    }

    /* ---------- лог ---------- */
    function addLog(text, line) {
        const now = new Date();
        const tr = document.createElement('tr');
        tr.dataset.line = line;
        const cells = [
            text,
            now.getFullYear() + '.' + pad(now.getMonth() + 1, 2) + '.' + pad(now.getDate(), 2),
            pad(now.getHours(), 2) + ':' + pad(now.getMinutes(), 2) + ':' + pad(now.getSeconds(), 2),
            line,
        ];
        cells.forEach((value) => {
            const td = document.createElement('td');
            td.textContent = value;
            tr.appendChild(td);
        });

        const tbody = $('#log-body');
        const rows = Array.from(tbody.children);
        const anchor = rows.find((row) => row.dataset.line > line);
        if (anchor) tbody.insertBefore(tr, anchor);
        else tbody.appendChild(tr);

        $('.log-wrap').scrollTop = $('.log-wrap').scrollHeight;
    }

    /* ---------- сохранение ---------- */
    function collectTree() {
        const nodes = [];
        const edges = [];
        const visit = (n) => {
            nodes.push({
                id: String(n.id),
                parentId: n.parent ? String(n.parent.id) : null,
                level: n.level,
                text: n.text,
                isFinal: n.level >= MAX_DEPTH,
                finalSummary: null,
            });
            n.children.forEach((child) => {
                edges.push({
                    parentId: String(n.id),
                    childId: String(child.id),
                    isPrimary: !!child.primary,
                });
                visit(child);
            });
        };
        visit(root);
        return { nodes, edges };
    }

    let saveStatusTimer = null;
    function showSaveStatus(message, ok) {
        const el = $('#save-status');
        el.textContent = message;
        el.classList.remove('hidden');
        el.classList.toggle('ok', ok);
        el.classList.toggle('error', !ok);
        if (saveStatusTimer) clearTimeout(saveStatusTimer);
        saveStatusTimer = setTimeout(() => el.classList.add('hidden'), 4000);
    }

    async function saveDecision() {
        if (!root) {
            showSaveStatus('нечего сохранять', false);
            return;
        }
        const tree = collectTree();
        try {
            const res = await apiFetch('/api/decisions', {
                method: 'POST',
                body: JSON.stringify({ title: root.text, nodes: tree.nodes, edges: tree.edges }),
            });
            if (!res.ok) {
                showSaveStatus('не удалось сохранить (' + res.status + ')', false);
                return;
            }
            showSaveStatus('сохранено', true);
        } catch (err) {
            if (isAuthError(err)) return;
            showSaveStatus('не удалось сохранить', false);
        }
    }

    $('#save-btn').addEventListener('click', saveDecision);

    /* ---------- история ---------- */
    function formatDate(iso) {
        if (!iso) return '—';
        const d = new Date(iso);
        if (Number.isNaN(d.getTime())) return String(iso);
        return (
            d.getFullYear() +
            '.' + pad(d.getMonth() + 1, 2) +
            '.' + pad(d.getDate(), 2) +
            ' ' + pad(d.getHours(), 2) +
            ':' + pad(d.getMinutes(), 2)
        );
    }

    function renderHistoryEmpty(message) {
        const body = $('#history-body');
        body.innerHTML = '';
        const tr = document.createElement('tr');
        const td = document.createElement('td');
        td.colSpan = 2;
        td.className = 'history-empty';
        td.textContent = message;
        tr.appendChild(td);
        body.appendChild(tr);
    }

    async function loadHistory() {
        try {
            const res = await apiFetch('/api/decisions', { method: 'GET' });
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const items = await res.json();
            const body = $('#history-body');
            body.innerHTML = '';
            if (items.length === 0) {
                renderHistoryEmpty('пока пусто — сохрани первый расчёт');
                return;
            }
            items.forEach((item) => {
                const tr = document.createElement('tr');
                tr.setAttribute('role', 'button');
                const tdTitle = document.createElement('td');
                tdTitle.textContent = item.title;
                const tdDate = document.createElement('td');
                tdDate.textContent = formatDate(item.createdAt);
                tr.appendChild(tdTitle);
                tr.appendChild(tdDate);
                tr.addEventListener('click', () => openDecision(item.id));
                body.appendChild(tr);
            });
        } catch (err) {
            if (isAuthError(err)) return;
            renderHistoryEmpty('не удалось загрузить историю');
        }
    }

    async function openDecision(id) {
        try {
            const res = await apiFetch('/api/decisions/' + id, { method: 'GET' });
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const detail = await res.json();
            rebuildTree(detail);
            showScreen('branch');
        } catch (err) {
            if (isAuthError(err)) return;
            showBubble('не удалось открыть линию');
        }
    }

    function rebuildTree(detail) {
        nextId = 1;
        const byBackendId = new Map();
        detail.nodes.forEach((nd) => {
            byBackendId.set(nd.id, {
                id: nextId++,
                text: nd.text,
                level: nd.level,
                parent: null,
                children: [],
                slot: 0,
                line: '',
                primary: false,
            });
        });
        detail.nodes.forEach((nd) => {
            const node = byBackendId.get(nd.id);
            if (nd.parentId != null) {
                const parent = byBackendId.get(nd.parentId);
                if (parent) {
                    node.parent = parent;
                    parent.children.push(node);
                }
            }
        });
        root = null;
        detail.nodes.forEach((nd) => {
            const node = byBackendId.get(nd.id);
            if (node.parent === null) root = node;
        });
        const setLines = (n, line) => {
            n.line = line;
            n.children.forEach((c, i) => setLines(c, line + '.' + (i + 1)));
        };
        if (root) setLines(root, '1');
        detail.edges.forEach((e) => {
            if (e.isPrimary) {
                const child = byBackendId.get(e.childNodeId);
                if (child) child.primary = true;
            }
        });
        if (root && !detail.edges.some((e) => e.isPrimary)) {
            markPrimarySpine(root);
        }
        $('#log-body').innerHTML = '';
        $('#note').classList.add('hidden');
        renderTree();
    }

    $('#history-btn').addEventListener('click', () => {
        showScreen('history');
        loadHistory();
    });

    $('#history-back-btn').addEventListener('click', () => {
        showScreen('branch');
    });

    $('#logout-btn').addEventListener('click', showAuth);

    /* ---------- HUD ---------- */
    function tickClock() {
        const now = new Date();
        $('#hud-date').textContent =
            now.getFullYear() + '.' + pad(now.getMonth() + 1, 2) + '.' + pad(now.getDate(), 2);
        $('#hud-time').textContent =
            pad(now.getHours(), 2) + ':' + pad(now.getMinutes(), 2) + ':' + pad(now.getSeconds(), 2);
    }

    /* ---------- маскот ---------- */
    fetch('miss-minutes.txt')
        .then((res) => res.text())
        .then((text) => {
            $('#mascot').textContent = text;
        })
        .catch(() => {});

    fetch('miss-minutes-blink.txt')
        .then((res) => res.text())
        .then((text) => {
            $('#mascot-blink').textContent = text;
        })
        .catch(() => {});

    if (!token()) showScreen('auth');

    tickClock();
    setInterval(tickClock, 1000);

    window.matchMedia('(max-width: 720px)').addEventListener('change', () => {
        if (root) renderTree();
    });
})();
