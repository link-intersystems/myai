document.addEventListener('click', event => {
    const opener = event.target.closest('[data-dialog]');
    if (opener) {
        event.preventDefault();
        document.getElementById(opener.dataset.dialog)?.showModal();
    }
});
