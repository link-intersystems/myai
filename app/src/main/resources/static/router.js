(() => {
    const form = document.getElementById('router-form');
    const routes = document.getElementById('routes');
    const list = document.getElementById('route-list');
    const classifier = document.getElementById('classifier-panel');
    const template = document.getElementById('route-template');
    const status = document.getElementById('router-status');
    const url = document.body.dataset.configUrl;

    const field = (panel, name) => panel.querySelector(`[name=${name}]`);
    const rows = () => [...routes.querySelectorAll('.route')];

    // The panel shown on the right; the list on the left mirrors the panels.
    let active = rows()[0] || classifier;

    function entry(panel, title, subtitle, isDefault) {
        const button = document.createElement('button');
        const mark = document.createElement('span');
        const name = document.createElement('strong');
        const detail = document.createElement('span');

        button.type = 'button';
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
            `→ ${field(row, 'model').value || 'no model'}`,
            field(row, 'defaultRoute').checked
        ));
        [classifier, ...rows()].forEach(panel => panel.classList.toggle('active', panel === active));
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
                condition: field(row, 'condition').value.trim()
            }))
        };
    }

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
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify(config)
            });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            status.textContent = 'Saved';
            document.getElementById('router-source').textContent = 'Saved configuration, used by the router.';
        } catch (e) {
            status.textContent = `Save failed: ${e.message}`;
        }
    });

    document.getElementById('reset-config').addEventListener('click', async () => {
        if (!confirm('Delete the saved configuration? The router then uses its built-in defaults.')) return;

        try {
            const response = await fetch(url, { method: 'DELETE' });
            if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
            location.reload();
        } catch (e) {
            status.textContent = `Reset failed: ${e.message}`;
        }
    });

    render();
})();
