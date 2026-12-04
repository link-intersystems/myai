(() => {
    const panel = document.querySelector('section.panel[data-source]');
    if (!panel) {
        return;
    }
    const live = () => panel.querySelector('[data-live]');
    const editing = () => document.querySelector('.suggestions:popover-open') || document.querySelector('dialog[open]')
        || panel.contains(document.activeElement) && document.activeElement.matches('input, select, textarea');
    const refresh = async () => {
        try {
            const response = await fetch(panel.dataset.source, {cache: 'no-store'});
            if (response.ok && !editing()) {
                panel.innerHTML = await response.text();
            }
        } finally {
            if (live()) {
                setTimeout(refresh, 2000);
            }
        }
    };
    if (live()) {
        setTimeout(refresh, 2000);
    }
})();
