(() => {
    const suggesting = target => target instanceof HTMLInputElement && target.matches('input[list]');
    const restore = input => {
        if (!('value' in input.dataset)) {
            return;
        }
        if (!input.value) {
            input.value = input.dataset.value;
        }
        input.placeholder = input.dataset.placeholder;
        delete input.dataset.value;
        delete input.dataset.placeholder;
    };
    document.addEventListener('focusin', event => {
        const input = event.target;
        if (suggesting(input) && input.value) {
            input.dataset.value = input.value;
            input.dataset.placeholder = input.placeholder;
            input.placeholder = input.value;
            input.value = '';
        }
    });
    document.addEventListener('focusout', event => {
        if (suggesting(event.target)) {
            restore(event.target);
        }
    });
    document.addEventListener('submit', event => {
        event.target.querySelectorAll('input[list]').forEach(restore);
    }, true);
})();
