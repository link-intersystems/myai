(() => {
    const SEARCHABLE_FROM = 13;
    const overlay = document.createElement('div');
    overlay.className = 'suggestions';
    overlay.popover = 'auto';
    const search = document.createElement('input');
    search.type = 'search';
    search.placeholder = 'Search';
    search.setAttribute('aria-label', 'Search');
    const choices = document.createElement('div');
    choices.className = 'suggestion-choices';
    overlay.append(search, choices);
    let field = null;
    let marked = new Set();
    const label = value => Number(value) % 1024 === 0 ? `${Number(value) / 1024}k` : value;
    const choiceFor = value => {
        const choice = document.createElement('button');
        choice.type = 'button';
        choice.value = value;
        choice.textContent = marked.has(value) ? `${label(value)} ✓ installed` : label(value);
        choice.title = value;
        return choice;
    };
    const visibleChoices = () => [...choices.children].filter(choice => !choice.hidden);
    const filter = () => {
        const words = search.value.toLowerCase().split(/\s+/).filter(word => word);
        for (const choice of choices.children) {
            choice.hidden = !words.every(word => choice.value.toLowerCase().includes(word));
        }
    };
    const pick = choice => {
        field.value = choice.value;
        overlay.hidePopover();
        field.focus();
    };
    const open = button => {
        field = button.form.elements.namedItem(button.dataset.suggest);
        const values = button.dataset.values.split(' ');
        marked = new Set((button.dataset.marked ?? '').split(' ').filter(value => value));
        choices.replaceChildren(...values.map(choiceFor));
        search.value = '';
        search.hidden = values.length < SEARCHABLE_FROM;
        (button.closest('dialog') ?? document.body).append(overlay);
        const anchor = button.getBoundingClientRect();
        const top = anchor.bottom + 4;
        overlay.style.cssText = `position: fixed; inset: auto; top: ${top}px; left: ${anchor.left}px; max-height: ${Math.max(window.innerHeight - top - 8, 160)}px;`;
        overlay.showPopover();
        if (!search.hidden) {
            search.focus();
        }
    };
    search.addEventListener('input', filter);
    search.addEventListener('keydown', event => {
        const first = visibleChoices()[0];
        if (event.key === 'Enter' && first) {
            event.preventDefault();
            pick(first);
        }
    });
    choices.addEventListener('click', event => {
        const choice = event.target.closest('button');
        if (choice && field) {
            pick(choice);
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
