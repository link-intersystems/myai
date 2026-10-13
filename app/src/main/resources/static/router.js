(() => {
    const form = document.getElementById('router-form');
    const routes = document.getElementById('routes');
    const template = document.getElementById('route-template');
    const status = document.getElementById('router-status');
    const url = document.body.dataset.configUrl;

    function collect() {
        const rows = [...routes.querySelectorAll('.route')];
        const selected = rows.find(row => row.querySelector('[name=defaultRoute]').checked);

        return {
            routerModel: form.routerModel.value.trim(),
            instructions: form.instructions.value.trim(),
            defaultRoute: selected ? selected.querySelector('[name=name]').value.trim() : '',
            routes: rows.map(row => ({
                name: row.querySelector('[name=name]').value.trim(),
                model: row.querySelector('[name=model]').value.trim(),
                condition: row.querySelector('[name=condition]').value.trim()
            }))
        };
    }

    document.getElementById('add-route').addEventListener('click', () => {
        routes.append(template.content.cloneNode(true));
        routes.lastElementChild.querySelector('[name=name]').focus();
    });

    routes.addEventListener('click', event => {
        const remove = event.target.closest('.remove-route');
        if (remove) remove.closest('.route').remove();
    });

    form.addEventListener('submit', async event => {
        event.preventDefault();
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
})();
