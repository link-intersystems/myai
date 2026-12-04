document.addEventListener('click', event => {
    const button = event.target.closest('button[data-derive]');
    if (!button) {
        return;
    }
    const field = button.form.elements.namedItem(button.dataset.derive);
    field.value = derivedName(button);
    field.focus();
});

function derivedName(button) {
    const parts = (button.dataset.parts ?? '').split(' ').filter(Boolean);
    const values = parts.map(part => partValue(button.form, part)).filter(Boolean);
    return [button.dataset.base, ...values].join('-');
}

function partValue(form, part) {
    const [fieldName, prefix = ''] = part.split(':');
    const value = form.elements.namedItem(fieldName)?.value.trim() ?? '';
    return value === '' ? '' : prefix + shortNumber(value);
}

function shortNumber(value) {
    return /^\d+$/.test(value) && Number(value) % 1024 === 0 ? `${Number(value) / 1024}k` : value;
}
