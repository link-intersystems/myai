(() => {
    const button = document.getElementById('refresh-button');
    const status = document.getElementById('refresh-status');
    const autoRefresh = document.getElementById('auto-refresh');
    const secondsInput = document.getElementById('refresh-seconds');

    let busy = false;
    let timer;
    let refreshFailed = false;

    // Server cards are collapsed until expanded; the expanded ones are remembered in this browser only
    // (storage may be unavailable: then every page load starts collapsed again).
    const EXPANDED_KEY = 'myai.expandedServers';

    function expandedServers() {
        try {
            return new Set(JSON.parse(localStorage.getItem(EXPANDED_KEY) || '[]'));
        } catch {
            return new Set();
        }
    }

    const expanded = expandedServers();

    function saveExpanded() {
        try {
            localStorage.setItem(EXPANDED_KEY, JSON.stringify([...expanded]));
        } catch {
            // Not remembered, but kept until the page is reloaded.
        }
    }

    function applyCollapsed(root) {
        root.querySelectorAll('section.server[data-server]').forEach(section => {
            const isCollapsed = !expanded.has(section.dataset.server);
            section.classList.toggle('collapsed', isCollapsed);
            const toggle = section.querySelector('.collapse-toggle');
            if (!toggle) return;
            toggle.setAttribute('aria-expanded', String(!isCollapsed));
            toggle.setAttribute('aria-label', `${isCollapsed ? 'Expand' : 'Collapse'} ${section.dataset.server}`);
        });
    }

    document.addEventListener('click', event => {
        const toggle = event.target.closest('.collapse-toggle');
        if (!toggle) return;
        const server = toggle.closest('section.server').dataset.server;
        if (!expanded.delete(server)) expanded.add(server);
        saveExpanded();
        applyCollapsed(document);
    });

    // Only on the dashboard: the other pages that use this script have no server cards.
    document.getElementById('expand-all')?.addEventListener('click', () => {
        document.querySelectorAll('section.server[data-server]').forEach(s => expanded.add(s.dataset.server));
        saveExpanded();
        applyCollapsed(document);
    });

    document.getElementById('collapse-all')?.addEventListener('click', () => {
        expanded.clear();
        saveExpanded();
        applyCollapsed(document);
    });

    function interval() {
        return secondsInput.checkValidity()
            ? secondsInput.valueAsNumber * 1000
            : null;
    }

    function updateStatus() {
        const message = !autoRefresh.checked
            ? 'Auto-refresh paused'
            : interval() === null
                ? 'Enter whole seconds between 1 and 3600'
                : `Auto-refresh · ${secondsInput.valueAsNumber}s`;

        status.textContent = refreshFailed
            ? `Refresh failed · showing previous results · ${message}`
            : message;
    }

    function schedule() {
        clearTimeout(timer);
        updateStatus();

        const delay = interval();
        if (autoRefresh.checked && delay !== null && !busy) {
            timer = setTimeout(refresh, delay);
        }
    }

    function formatTimes() {
        document.querySelectorAll('time[datetime]').forEach(el => {
            const date = new Date(el.dateTime);
            if (!Number.isNaN(date.valueOf())) {
                el.textContent = date.toLocaleString();
                el.title = el.dateTime;
            }
        });
    }

    async function refresh() {
        if (busy) return;

        clearTimeout(timer);
        busy = true;
        button.disabled = true;

        const controller = new AbortController();
        const timeout = setTimeout(() => controller.abort(), 65000);

        try {
            const response = await fetch(
                document.body.dataset.refreshUrl,
                { cache: 'no-store', signal: controller.signal }
            );

            if (!response.ok) throw new Error('Refresh failed');

            const html = new DOMParser().parseFromString(
                await response.text(),
                'text/html'
            );
            // The page's refreshed part: the server cards, or what data-refresh-target names (the GPUs tab).
            const target = document.body.dataset.refreshTarget || 'servers';
            const servers = html.getElementById(target);

            if (!servers) throw new Error('Invalid dashboard response');

            applyCollapsed(servers);
            // Keep expanded "Available models" sections open across refreshes.
            const open = new Set([...document.querySelectorAll('details.available[open]')]
                .map(el => el.dataset.server));
            servers.querySelectorAll('details.available').forEach(el => {
                el.open = open.has(el.dataset.server);
            });
            // Keep typed model names, pull messages and focus across refreshes.
            const focused = document.activeElement?.closest('.pull-form')?.dataset.server;
            document.querySelectorAll('.pull-form').forEach(form => {
                const fresh = [...servers.querySelectorAll('.pull-form')]
                    .find(el => el.dataset.server === form.dataset.server);
                if (!fresh) return;
                fresh.model.value = form.model.value;
                fresh.querySelector('.pull-status').textContent = form.querySelector('.pull-status').textContent;
            });
            // Keep container settings that are being edited.
            const editing = document.activeElement?.closest('.container-settings')?.dataset.server;
            const editingField = document.activeElement?.name;
            document.querySelectorAll('.container-settings').forEach(form => {
                const fresh = [...servers.querySelectorAll('.container-settings')]
                    .find(el => el.dataset.server === form.dataset.server);
                if (!fresh) return;
                form.querySelectorAll('select').forEach(select => {
                    const saved = [...select.options].find(option => option.defaultSelected)?.value ?? '';
                    if (select.value !== saved) fresh.elements[select.name].value = select.value;
                });
                form.querySelectorAll('input[type=checkbox]').forEach(box => {
                    if (box.checked !== box.defaultChecked) fresh.elements[box.name].checked = box.checked;
                });
            });
            // Move open logs into the new cards: the stream, its lines and the scroll position stay.
            const openLogs = [...document.querySelectorAll('details.logs[open]')]
                .map(details => [details, details.querySelector('.log-output').scrollTop]);
            openLogs.forEach(([details]) => {
                const fresh = [...servers.querySelectorAll('details.logs')]
                    .find(el => el.dataset.url === details.dataset.url);
                if (fresh) {
                    fresh.replaceWith(details);
                } else {
                    logSources.get(details)?.close();
                    logSources.delete(details);
                }
            });
            document.getElementById(target).replaceWith(servers);
            openLogs.forEach(([details, scrollTop]) => {
                details.querySelector('.log-output').scrollTop = scrollTop;
            });
            if (focused) {
                [...servers.querySelectorAll('.pull-form')]
                    .find(el => el.dataset.server === focused)?.model.focus();
            }
            if (editing && editingField) {
                [...servers.querySelectorAll('.container-settings')]
                    .find(el => el.dataset.server === editing)?.elements[editingField]?.focus();
            }
            formatTimes();
            refreshFailed = false;
        } catch {
            refreshFailed = true;
        } finally {
            clearTimeout(timeout);
            busy = false;
            button.disabled = false;
            schedule();
        }
    }

    async function send(method, server, model, path) {
        const url = `${document.body.dataset.refreshUrl}/${encodeURIComponent(server)}/${path}`
            + `?model=${encodeURIComponent(model)}`;
        const response = await fetch(url, { method, headers: { 'X-Requested-With': 'fetch' } });
        if (!response.ok) {
            throw new Error((await response.text()) || `HTTP ${response.status}`);
        }
    }

    document.addEventListener('submit', async event => {
        const form = event.target.closest('.pull-form');
        if (!form) return;
        event.preventDefault();
        const status = form.querySelector('.pull-status');
        const model = form.model.value.trim();
        try {
            await send('POST', form.dataset.server, model, 'pull');
            status.textContent = `Pull of ${model} started`;
            form.reset();
        } catch (e) {
            status.textContent = `Pull failed: ${e.message}`;
        }
        refresh();
    });

    document.addEventListener('click', async event => {
        const trash = event.target.closest('.delete-model');
        if (!trash) return;
        const { server, model } = trash.dataset;
        if (!confirm(`Do you really want to remove ${model}?`)) return;
        trash.disabled = true;
        try {
            await send('DELETE', server, model, 'models');
        } catch (e) {
            alert(`Removing ${model} failed: ${e.message}`);
        }
        refresh();
    });

    document.addEventListener('click', async event => {
        const stop = event.target.closest('.stop-model');
        if (!stop) return;
        const { server, model } = stop.dataset;
        stop.disabled = true;
        try {
            await send('POST', server, model, 'stop');
        } catch (e) {
            alert(`Stopping ${model} failed: ${e.message}`);
        }
        refresh();
    });

    document.addEventListener('click', async event => {
        const load = event.target.closest('.load-model');
        if (!load) return;
        const { server, model } = load.dataset;
        load.disabled = true;
        try {
            await send('POST', server, model, 'load');
        } catch (e) {
            alert(`Loading ${model} failed: ${e.message}`);
        }
        refresh();
    });

    document.addEventListener('click', async event => {
        const action = event.target.closest('.container-action');
        if (!action) return;
        const { server, container } = action.dataset;
        const verb = action.dataset.action;
        if (verb === 'stop' && !confirm(`Stop ${container}? ${server} is unavailable until it is started again.`)) return;
        action.disabled = true;
        try {
            const url = `${document.body.dataset.refreshUrl}/${encodeURIComponent(server)}/container/${verb}`;
            const response = await fetch(url, { method: 'POST', headers: { 'X-Requested-With': 'fetch' } });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
        } catch (e) {
            alert(`${verb === 'stop' ? 'Stopping' : 'Starting'} ${container} failed: ${e.message}`);
        }
        refresh();
    });

    // CPU only and GPUs exclude each other.
    document.addEventListener('change', event => {
        const box = event.target.closest('.container-settings input.device');
        if (!box?.checked) return;
        box.form.querySelectorAll('input.device').forEach(other => {
            if (other !== box && (box.value === 'cpu' || other.value === 'cpu')) other.checked = false;
        });
    });

    document.addEventListener('submit', async event => {
        const form = event.target.closest('.container-settings');
        if (!form) return;
        event.preventDefault();
        const { server, container, running } = form.dataset;
        const params = new URLSearchParams();
        const changes = [];
        // An Ollama container: CPU only, or the checked GPUs.
        const devices = [...form.querySelectorAll('input.device')];
        if (devices.length) {
            const checked = devices.filter(box => box.checked).map(box => box.value);
            if (!checked.length) {
                // Nothing ticked: back to the compose file's setting, if devices are saved.
                if (!devices.some(box => box.defaultChecked)) {
                    alert('Choose CPU only or at least one GPU.');
                    return;
                }
                params.set('reset', 'devices');
                changes.push('the devices as in compose');
            } else {
                const value = checked.includes('cpu') ? 'cpu' : checked.join(',');
                params.set('devices', value);
                changes.push(value === 'cpu' ? 'the CPU only' : `GPU ${value}`);
            }
        } else {
            const { model, tokens, parallel } = form.elements;
            // "as in .env" chosen for a setting that is saved: delete it, so .env applies again.
            const isEnv = option => option?.classList.contains('env');
            const backToEnv = select => isEnv(select.selectedOptions[0])
                && ![...select.options].some(option => option.defaultSelected && isEnv(option));
            [[model, 'model', 'the model'], [tokens, 'context', 'the context'], [parallel, 'parallel', 'parallel requests']]
                .forEach(([select, setting, label]) => {
                    if (backToEnv(select)) { params.append('reset', setting); changes.push(`${label} as in .env`); }
                });
            if (model.value) { params.set('model', model.value); changes.push(`model ${model.selectedOptions[0].text}`); }
            if (tokens.value) { params.set('tokens', tokens.value); changes.push(`a ${tokens.value}-token context`); }
            if (parallel.value) { params.set('parallel', parallel.value); changes.push(parallel.value === '0' ? 'one request at a time' : `${parallel.value} extra parallel requests`); }
            // Cards still "as in .env" count as unused once any card has a role.
            const roles = [...form.querySelectorAll('select.gpu-role')]
                .filter(s => s.value && s.value !== 'off').map(s => `${s.dataset.gpu}=${s.value}`).join(',');
            if (roles && (roles.match(/=main/g) || []).length !== 1) {
                alert('Make exactly one GPU main.');
                return;
            }
            const roleSelects = [...form.querySelectorAll('select.gpu-role')];
            if (roles) { params.set('gpu-roles', roles); changes.push(`GPU roles ${roles}`); }
            else if (roleSelects.every(s => isEnv(s.selectedOptions[0])) && roleSelects.some(backToEnv)) {
                params.append('reset', 'gpu-roles');
                changes.push('the GPU roles as in .env');
            }
            else if (roleSelects.some(s => s.value === 'off')) {
                alert('Give at least one GPU a role.');
                return;
            }
        }
        if (!changes.length) return;
        const download = form.elements.model?.value ? ' A model it does not have yet is downloaded first (about 70 GB).' : '';
        if (running === 'true' && !confirm(`Restart ${container} with ${changes.join(', ')}? ${server} is unavailable until it has loaded again.${download}`)) return;
        const submit = form.querySelector('button');
        submit.disabled = true;
        try {
            const url = `${document.body.dataset.refreshUrl}/${encodeURIComponent(server)}/container/settings?${params}`;
            const response = await fetch(url, { method: 'PUT', headers: { 'X-Requested-With': 'fetch' } });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
        } catch (e) {
            alert(`Changing the settings of ${container} failed: ${e.message}`);
        }
        refresh();
    });

    // A log streams while its section is open. EventSource reconnects by itself when the stream ends (the container
    // stopped or restarted) and sends the last line's id, so the server continues after it. toggle does not bubble,
    // so it is caught on the way down.
    const MAX_LOG_LINES = 2000;
    const logSources = new WeakMap();
    document.addEventListener('toggle', event => {
        const details = event.target;
        if (!details.matches?.('details.logs')) return;
        const output = details.querySelector('.log-output');
        const status = details.querySelector('.log-status');
        const append = (text, className) => {
            const atBottom = output.scrollHeight - output.scrollTop - output.clientHeight < 24;
            const line = document.createElement('div');
            line.textContent = text;
            if (className) line.className = className;
            output.append(line);
            while (output.childElementCount > MAX_LOG_LINES) output.firstElementChild.remove();
            if (atBottom) output.scrollTop = output.scrollHeight;
        };
        if (details.open && !logSources.has(details)) {
            output.replaceChildren();
            const source = new EventSource(details.dataset.url);
            source.onopen = () => { status.textContent = 'live'; };
            source.onmessage = event => append(event.data);
            source.addEventListener('problem', event => append(event.data, 'problem'));
            source.onerror = () => { status.textContent = 'reconnecting…'; };
            logSources.set(details, source);
        } else if (!details.open && logSources.has(details)) {
            logSources.get(details).close();
            logSources.delete(details);
            status.textContent = '';
        }
    }, true);

    button.addEventListener('click', refresh);
    autoRefresh.addEventListener('change', schedule);
    secondsInput.addEventListener('input', schedule);

    applyCollapsed(document);
    formatTimes();
    schedule();
})();