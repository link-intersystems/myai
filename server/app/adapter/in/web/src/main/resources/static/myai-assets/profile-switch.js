document.querySelectorAll('select[data-switch-profile]').forEach(select => {
    select.addEventListener('change', () => select.form.requestSubmit());
});

const POLL_INTERVAL_MS = 1000;

const enableSwitchControls = () => {
    document.querySelectorAll('[data-switch-control]').forEach(control => {
        control.disabled = false;
    });
};

const pollSwitchBanner = banner => {
    if (!banner || banner.dataset.running !== 'true' || !banner.dataset.poll) {
        return;
    }
    setTimeout(async () => {
        const response = await fetch(banner.dataset.poll, {headers: {Accept: 'text/html'}});
        if (!response.ok || response.redirected) {
            return;
        }
        const template = document.createElement('template');
        template.innerHTML = (await response.text()).trim();
        const next = template.content.firstElementChild || Object.assign(document.createElement('div'), {id: banner.id});
        banner.replaceWith(next);
        if (next.dataset.running === 'true') {
            pollSwitchBanner(next);
        } else if (banner.dataset.other === 'true') {
            window.location.reload();
        } else {
            enableSwitchControls();
        }
    }, POLL_INTERVAL_MS);
};

pollSwitchBanner(document.getElementById('profile-switch-banner'));
