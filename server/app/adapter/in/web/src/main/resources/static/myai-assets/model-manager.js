(() => {
    const section = document.querySelector('section.model-manager[data-source]');
    const panel = section && section.closest('details.model-manager-panel');
    if (!panel) {
        return;
    }
    const remembered = 'myai-models-open:' + section.dataset.source;
    let picked = null;
    let timer = null;
    const typing = () => section.contains(document.activeElement) && document.activeElement.matches('input[name="name"]');
    const show = html => {
        const input = section.querySelector('.model-install input[name="name"]');
        const typed = input ? input.value : '';
        const focused = typing();
        section.innerHTML = html;
        panel.hidden = !section.querySelector('[data-supported]');
        const fresh = section.querySelector('.model-install input[name="name"]');
        if (fresh && typed) {
            fresh.value = typed;
        }
        if (fresh && focused) {
            fresh.focus();
        }
        const confirming = section.querySelector('[data-card]:not([hidden])');
        if (confirming) {
            picked = confirming.dataset.card;
        }
        pick(picked);
        schedule();
    };
    const pick = name => {
        picked = name;
        section.querySelectorAll('[data-card]').forEach(card => card.hidden = card.dataset.card !== name);
        section.querySelectorAll('[data-pick]').forEach(item => item.classList.toggle('picked', item.dataset.pick === name));
    };
    const load = async url => {
        const response = await fetch(url, {cache: 'no-store'});
        if (response.ok || response.status === 409) {
            show(await response.text());
        }
    };
    const schedule = () => {
        clearTimeout(timer);
        if (panel.open && section.querySelector('[data-live]')) {
            timer = setTimeout(() => typing() ? schedule() : load(section.dataset.source), 2000);
        }
    };
    panel.addEventListener('toggle', () => {
        sessionStorage.setItem(remembered, panel.open ? 'true' : 'false');
        if (panel.open) {
            load(section.dataset.source + '?open=true');
        } else {
            clearTimeout(timer);
        }
    });
    section.addEventListener('click', event => {
        const item = event.target.closest('[data-pick]');
        if (item) {
            pick(picked === item.dataset.pick ? null : item.dataset.pick);
        }
        if (event.target.closest('[data-close-card]')) {
            pick(null);
        }
    });
    section.addEventListener('submit', async event => {
        event.preventDefault();
        const form = event.target;
        const response = await fetch(form.action, {method: 'POST', body: new URLSearchParams(new FormData(form))});
        show(await response.text());
    });
    load(section.dataset.source);
    if (location.hash === '#models' || sessionStorage.getItem(remembered) === 'true') {
        panel.open = true;
    }
})();
