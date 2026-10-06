(() => {
    const button = document.getElementById('refresh-button');
    const status = document.getElementById('refresh-status');
    const autoRefresh = document.getElementById('auto-refresh');
    const secondsInput = document.getElementById('refresh-seconds');

    let busy = false;
    let timer;
    let refreshFailed = false;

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
            const servers = html.getElementById('servers');

            if (!servers) throw new Error('Invalid dashboard response');

            document.getElementById('servers').replaceWith(servers);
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

    button.addEventListener('click', refresh);
    autoRefresh.addEventListener('change', schedule);
    secondsInput.addEventListener('input', schedule);

    formatTimes();
    schedule();
})();