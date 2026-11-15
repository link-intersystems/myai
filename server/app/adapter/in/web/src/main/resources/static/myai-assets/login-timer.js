(() => {
    const format = millis => {
        const minutes = Math.max(0, Math.floor(millis / 60000));
        const days = Math.floor(minutes / 1440);
        const hours = Math.floor(minutes % 1440 / 60);
        return [days ? `${days}d` : '', hours ? `${hours}h` : '', `${minutes % 60}m`].filter(Boolean).join(' ');
    };
    const tick = () => document.querySelectorAll('[data-login-expires]').forEach(timer => {
        const expires = Number(timer.dataset.loginExpires);
        timer.textContent = `(${format(expires - Date.now())})`;
        timer.title = `Your login is valid until ${new Date(expires).toLocaleString()}; then you have to log in again.`;
    });
    document.addEventListener('DOMContentLoaded', () => {
        tick();
        setInterval(tick, 15000);
    });
})();
