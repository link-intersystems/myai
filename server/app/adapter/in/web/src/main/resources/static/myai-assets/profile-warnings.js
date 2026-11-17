document.querySelectorAll('form.profile-form').forEach(form => {
    const list = form.querySelector('.profile-warnings');
    const refresh = async () => {
        const query = new URLSearchParams();
        form.querySelectorAll('input[name="service"]:checked').forEach(box => query.append('service', box.value));
        query.append('strategy', form.elements.namedItem('strategy').value);
        const response = await fetch(form.dataset.warnings + '?' + query, {headers: {Accept: 'application/json'}});
        if (!response.ok) {
            return;
        }
        const warnings = await response.json();
        list.replaceChildren(...warnings.map(warning => {
            const item = document.createElement('li');
            item.textContent = warning;
            return item;
        }));
    };
    form.addEventListener('change', event => {
        if (event.target.name === 'service' || event.target.name === 'strategy') {
            refresh();
        }
    });
});
