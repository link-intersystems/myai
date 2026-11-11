(() => {
    const form = document.getElementById('router-form');
    const routes = document.getElementById('routes');
    const list = document.getElementById('route-list');
    const classifier = document.getElementById('classifier-panel');
    const template = document.getElementById('route-template');
    const status = document.getElementById('router-status');
    const url = document.body.dataset.configUrl;
    const stateUrl = document.body.dataset.stateUrl;
    const mode = document.getElementById('router-mode');

    const field = (panel, name) => panel.querySelector(`[name=${name}]`);
    const modelsByServer = JSON.parse(document.getElementById('models-by-server').textContent);
    const rows = () => [...routes.querySelectorAll('.route')];

    // The panel shown on the right; the list on the left mirrors the panels.
    let active = rows()[0] || classifier;

    function entry(panel, title, subtitle, isDefault) {
        const button = document.createElement('button');
        const mark = document.createElement('span');
        const name = document.createElement('strong');
        const detail = document.createElement('span');

        button.type = 'button';
        if (panel !== classifier && !isDefault) button.classList.add('inactive-route');
        if (panel === active) button.setAttribute('aria-current', 'true');
        mark.className = 'default-mark';
        mark.textContent = isDefault ? '● default' : '';
        name.textContent = title;
        detail.textContent = subtitle;
        button.append(mark, name, detail);
        button.addEventListener('click', () => show(panel));
        list.append(button);
    }

    function render() {
        if (active !== classifier && !rows().includes(active)) active = rows()[0] || classifier;

        list.replaceChildren();
        entry(classifier, 'Classifier', form.routerModel.value);
        rows().forEach(row => entry(
            row,
            field(row, 'name').value.trim() || '(new route)',
            `→ ${field(row, 'model').value || 'no model'} @ ${field(row, 'server').value}`,
            field(row, 'defaultRoute').checked
        ));
        [classifier, ...rows()].forEach(panel => panel.classList.toggle('active', panel === active));
        rows().forEach(row => row.classList.toggle('inactive-route', !field(row, 'defaultRoute').checked));
    }

    function show(panel) {
        active = panel;
        render();
    }

    function collect() {
        const selected = rows().find(row => field(row, 'defaultRoute').checked);

        return {
            routerModel: form.routerModel.value.trim(),
            instructions: form.instructions.value.trim(),
            defaultRoute: selected ? field(selected, 'name').value.trim() : '',
            routes: rows().map(row => ({
                name: field(row, 'name').value.trim(),
                model: field(row, 'model').value.trim(),
                condition: field(row, 'condition').value.trim(),
                server: field(row, 'server').value
            }))
        };
    }

    // Shows what the endpoint answers right now, fetched whenever the section is open.
    const endpoint = document.getElementById('endpoint');

    async function showEndpoint() {
        if (!endpoint.open) return;

        const endpointStatus = document.getElementById('endpoint-status');
        const body = document.getElementById('endpoint-body');

        try {
            const response = await fetch(url, { cache: 'no-store' });
            const text = await response.text();

            endpointStatus.textContent = response.status === 404
                ? 'HTTP 404 · nothing saved, the router uses its built-in defaults'
                : `HTTP ${response.status}`;
            try {
                body.textContent = text ? JSON.stringify(JSON.parse(text), null, 2) : '';
            } catch {
                body.textContent = text;
            }
        } catch (e) {
            endpointStatus.textContent = `Request failed: ${e.message}`;
            body.textContent = '';
        }
    }

    endpoint.addEventListener('toggle', showEndpoint);

    // Saved on its own, independently of Save: it does not touch the routes.
    let savedMode = new FormData(form).get('mode');
    let savedServer = form.bypassServer.value;
    let savedModel = form.bypassModel.value;

    // The bypass model: CLIENT (empty, the client's choice) or one of the target server's models.
    function bypassModelField(installed) {
        if (!installed) {
            const input = document.createElement('input');
            Object.assign(input, { name: 'bypassModel', maxLength: 200, placeholder: 'CLIENT' });
            input.setAttribute('aria-label', 'Model (empty: CLIENT)');
            return input;
        }
        const select = document.createElement('select');
        select.name = 'bypassModel';
        select.append(new Option('CLIENT', '', true, true));
        installed.forEach(m => select.append(new Option(m, m)));
        return select;
    }

    mode.addEventListener('change', async event => {
        event.stopPropagation();
        // Another server has other models: start over with CLIENT.
        if (event.target.name === 'bypassServer') {
            form.bypassModel.replaceWith(bypassModelField(modelsByServer[form.bypassServer.value]));
        }
        const state = {
            mode: new FormData(form).get('mode'),
            bypassServer: form.bypassServer.value,
            bypassModel: form.bypassModel.value.trim() || null
        };

        try {
            const response = await fetch(stateUrl, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'fetch' },
                body: JSON.stringify(state)
            });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            form.classList.remove(`router-${savedMode}`);
            form.classList.add(`router-${state.mode}`);
            modelForm.hidden = state.mode !== 'model';
            savedMode = state.mode;
            savedServer = state.bypassServer;
            savedModel = form.bypassModel.value;
            status.textContent = state.mode === 'bypassed'
                ? `Router bypassed to ${state.bypassServer}, model ${state.bypassModel || 'CLIENT'}`
                : { enabled: 'Router content-based', model: 'Router model-based' }[state.mode] || `Router ${state.mode}`;
            showEndpoint();
        } catch (e) {
            form.querySelector(`[name=mode][value=${savedMode}]`).checked = true;
            if (form.bypassServer.value !== savedServer) {
                form.bypassServer.value = savedServer;
                form.bypassModel.replaceWith(bypassModelField(modelsByServer[savedServer]));
            }
            form.bypassModel.value = savedModel;
            status.textContent = `Switching failed: ${e.message}`;
        }
    });

    // Like the page's modelField fragment: a dropdown of the server's models, free text when they are unknown.
    function modelField(value, installed) {
        if (!installed) {
            const input = document.createElement('input');
            Object.assign(input, { name: 'model', required: true, maxLength: 200, value: value || '' });
            return input;
        }
        const select = document.createElement('select');
        Object.assign(select, { name: 'model', required: true });
        const keep = installed.includes(value) ? value : '';
        select.append(new Option('Choose a model…', '', !keep, !keep));
        installed.forEach(m => select.append(new Option(m, m, m === keep, m === keep)));
        return select;
    }

    routes.addEventListener('change', event => {
        if (event.target.name !== 'server') return;
        const model = field(event.target.closest('.route'), 'model');
        model.replaceWith(modelField(model.value, modelsByServer[event.target.value]));
    });

    form.addEventListener('input', render);
    form.addEventListener('change', render);

    document.getElementById('add-route').addEventListener('click', () => {
        routes.append(template.content.cloneNode(true));
        show(routes.lastElementChild);
        field(active, 'name').focus();
    });

    routes.addEventListener('click', event => {
        const remove = event.target.closest('.remove-route');
        if (!remove) return;
        remove.closest('.route').remove();
        render();
    });

    form.addEventListener('submit', async event => {
        event.preventDefault();

        // Bring the first incomplete field into view; its panel may be hidden.
        const invalid = form.querySelector(':invalid');
        if (invalid) {
            show(invalid.closest('.router-panel'));
            invalid.reportValidity();
            return;
        }

        const config = collect();

        if (!config.defaultRoute) {
            status.textContent = 'Choose a default route';
            return;
        }

        try {
            const response = await fetch(url, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'fetch' },
                body: JSON.stringify(config)
            });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            status.textContent = 'Saved';
            showEndpoint();
            document.getElementById('router-source').textContent = 'Saved configuration, used by the router.';
        } catch (e) {
            status.textContent = `Save failed: ${e.message}`;
        }
    });

    document.getElementById('reset-config').addEventListener('click', async () => {
        if (!confirm('Delete the saved configuration? The router then uses its built-in defaults.')) return;

        try {
            const response = await fetch(url, { method: 'DELETE', headers: { 'X-Requested-With': 'fetch' } });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            location.reload();
        } catch (e) {
            status.textContent = `Reset failed: ${e.message}`;
        }
    });

    // Model routes: a form of their own, saved independently of the content routes.
    const modelForm = document.getElementById('model-routes-form');
    const modelRows = document.getElementById('model-route-rows');
    const modelStatus = document.getElementById('model-routes-status');
    const modelUrl = document.body.dataset.modelRoutesUrl;

    // A route's target model: CLIENT (empty, the requested model) or one of the server's models.
    function targetModelField(value, installed) {
        if (!installed) {
            const input = document.createElement('input');
            Object.assign(input, { name: 'model', maxLength: 200, placeholder: 'CLIENT', value: value || '' });
            input.setAttribute('aria-label', 'Target model (empty: CLIENT)');
            return input;
        }
        const select = document.createElement('select');
        select.name = 'model';
        select.setAttribute('aria-label', 'Target model');
        const keep = installed.includes(value) ? value : '';
        select.append(new Option('CLIENT', '', !keep, !keep));
        installed.forEach(m => select.append(new Option(m, m, m === keep, m === keep)));
        return select;
    }

    modelForm.addEventListener('change', event => {
        if (event.target.name !== 'server') return;
        const model = field(event.target.closest('.model-route'), 'model');
        model.replaceWith(targetModelField(model.value, modelsByServer[event.target.value]));
    });

    document.getElementById('add-model-route').addEventListener('click', () => {
        modelRows.append(document.getElementById('model-route-template').content.cloneNode(true));
        field(modelRows.lastElementChild, 'name').focus();
    });

    modelForm.addEventListener('click', event => {
        const remove = event.target.closest('.remove-model-route');
        if (remove) remove.closest('.model-route').remove();
    });

    const target = row => ({
        server: field(row, 'server').value,
        model: field(row, 'model').value.trim() || null
    });

    modelForm.addEventListener('submit', async event => {
        event.preventDefault();

        const invalid = modelForm.querySelector(':invalid');
        if (invalid) {
            invalid.reportValidity();
            return;
        }

        const routes = {
            defaultRoute: target(modelForm.querySelector('.default-model-route')),
            routes: [...modelRows.querySelectorAll('.model-route')]
                .map(row => ({ name: field(row, 'name').value.trim(), ...target(row) }))
        };

        try {
            const response = await fetch(modelUrl, {
                method: 'PUT',
                headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'fetch' },
                body: JSON.stringify(routes)
            });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            modelStatus.textContent = 'Saved';
            showEndpoint();
        } catch (e) {
            modelStatus.textContent = `Save failed: ${e.message}`;
        }
    });

    render();
})();
