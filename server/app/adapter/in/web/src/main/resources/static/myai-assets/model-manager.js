(() => {
    const section = document.querySelector('section.model-manager[data-source]');
    if (!section) {
        return;
    }
    let picked = null;
    let timer = null;
    const typing = () => section.contains(document.activeElement) && document.activeElement.matches('input[name="name"]');
    const show = html => {
        const input = section.querySelector('.model-install input[name="name"]');
        const typed = input ? input.value : '';
        const focused = typing();
        section.innerHTML = html;
        section.hidden = !section.querySelector('.model-manager-switch');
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
        if (section.querySelector('[data-live]')) {
            timer = setTimeout(() => typing() ? schedule() : load(section.dataset.source), 2000);
        }
    };
    section.addEventListener('click', event => {
        const item = event.target.closest('[data-pick]');
        if (item) {
            pick(picked === item.dataset.pick ? null : item.dataset.pick);
        }
        if (event.target.closest('[data-close-card]')) {
            pick(null);
        }
    });
    section.addEventListener('change', event => {
        if (event.target.matches('[data-submit-on-change]')) {
            event.target.form.requestSubmit();
        }
    });
    section.addEventListener('submit', async event => {
        event.preventDefault();
        const form = event.target;
        const switchingOff = form.matches('.model-manager-switch') && !form.elements.namedItem('on').checked;
        if (switchingOff && form.dataset.confirm && !confirm(form.dataset.confirm)) {
            form.elements.namedItem('on').checked = true;
            return;
        }
        const response = await fetch(form.action, {method: 'POST', body: new URLSearchParams(new FormData(form))});
        show(await response.text());
    });
    load(section.dataset.source + '?open=true');
})();
