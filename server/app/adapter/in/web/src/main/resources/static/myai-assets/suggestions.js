(() => {
    const overlay = document.createElement('div');
    overlay.className = 'suggestions';
    overlay.popover = 'auto';
    let field = null;
    const label = value => Number(value) % 1024 === 0 ? `${Number(value) / 1024}k` : value;
    const open = button => {
        field = button.form.elements.namedItem(button.dataset.suggest);
        overlay.replaceChildren(...button.dataset.values.split(' ').map(value => {
            const choice = document.createElement('button');
            choice.type = 'button';
            choice.value = value;
            choice.textContent = label(value);
            choice.title = value;
            return choice;
        }));
        (button.closest('dialog') ?? document.body).append(overlay);
        const anchor = button.getBoundingClientRect();
        overlay.style.cssText = `position: fixed; inset: auto; top: ${anchor.bottom + 4}px; left: ${anchor.left}px;`;
        overlay.showPopover();
    };
    overlay.addEventListener('click', event => {
        const choice = event.target.closest('button');
        if (choice && field) {
            field.value = choice.value;
            overlay.hidePopover();
            field.focus();
        }
    });
    document.addEventListener('click', event => {
        const button = event.target.closest('button[data-suggest]');
        if (button) {
            open(button);
        }
    });
    document.addEventListener('DOMContentLoaded', () => document.body.append(overlay));
})();
