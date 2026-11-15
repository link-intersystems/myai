(() => {
    const live = document.querySelector('main[data-refresh]');
    if (!live) {
        return;
    }
    const editing = () => document.querySelector('.suggestions:popover-open') || live.querySelector('dialog[open]')
        || document.querySelector('dialog[open]')
        || live.contains(document.activeElement) && document.activeElement.matches('input, select, textarea');
    const showLoginExpiry = response => {
        const loginExpires = response.headers.get('X-Myai-Login-Expires');
        if (loginExpires) {
            document.querySelectorAll('[data-login-expires]').forEach(timer => timer.dataset.loginExpires = loginExpires);
        }
    };
    const refresh = async () => {
        try {
            const response = await fetch(live.dataset.refresh, {cache: 'no-store'});
            showLoginExpiry(response);
            if (response.ok && !editing()) {
                live.innerHTML = await response.text();
                live.dispatchEvent(new CustomEvent('cards-refreshed'));
            }
        } finally {
            setTimeout(refresh, 5000);
        }
    };
    setTimeout(refresh, 5000);
})();
