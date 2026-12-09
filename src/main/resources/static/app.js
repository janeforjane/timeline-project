(() => {
    'use strict';

    const MAX_DEPTH = 3;
    const MIN_LOAD_MS = 800;

    const $ = (sel) => document.querySelector(sel);

    const screens = {
        ready: $('#screen-ready'),
        input: $('#screen-input'),
        loading: $('#screen-loading'),
        branch: $('#screen-branch'),
    };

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
            const headers = { 'Content-Type': 'application/json' };
            const token = localStorage.getItem('timeline_token');
            if (token) headers['Authorization'] = 'Bearer ' + token;
            const res = await fetch('/api/decision', {
                method: 'POST',
                headers,
                body: JSON.stringify({ decision, level }),
            });
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const data = await res.json();
            const branches = (data.branches || []).map((b) =>
                typeof b === 'string' ? b : b.consequence
            );
            return { branches, template: data.template || false };
        } catch (err) {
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

        const result = await withMinDelay(() => fetchBranches(node.text, node.level));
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
        const path = pathToRoot(node);
        path.forEach((n, i) => {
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

    async function createRoot() {
        const input = $('#decision');
        const text = input.value.trim();
        if (!text) {
            input.focus();
            return;
        }

        const result = await runLoading(() => fetchBranches(text, 0));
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

    tickClock();
    setInterval(tickClock, 1000);

    window.matchMedia('(max-width: 720px)').addEventListener('change', () => {
        if (root) renderTree();
    });
})();
