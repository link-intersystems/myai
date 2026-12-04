document.addEventListener('click', async event => {
    const button = event.target.closest('button[data-copy]');
    if (!button) {
        return;
    }
    event.preventDefault();
    const copied = await copyText(button.dataset.copy);
    const title = button.title;
    button.title = copied ? 'Copied' : 'Copying failed';
    button.classList.add(copied ? 'copied' : 'copy-failed');
    setTimeout(() => {
        button.title = title;
        button.classList.remove('copied', 'copy-failed');
    }, 1500);
});

async function copyText(text) {
    if (navigator.clipboard && window.isSecureContext) {
        try {
            await navigator.clipboard.writeText(text);
            return true;
        } catch (e) {
            return false;
        }
    }
    const field = document.createElement('textarea');
    field.value = text;
    field.setAttribute('readonly', '');
    field.style.cssText = 'position: fixed; opacity: 0;';
    document.body.append(field);
    field.select();
    const copied = document.execCommand('copy');
    field.remove();
    return copied;
}
