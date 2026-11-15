(() => {
    const button = document.getElementById('browse-versions');
    const dialog = document.getElementById('image-versions');
    if (!button || !dialog) {
        return;
    }
    const part = role => dialog.querySelector(`[data-role="${role}"]`);
    const picked = document.getElementById('picked-image');
    const note = document.getElementById('picked-note');
    placeBesideTheImageField();
    const state = { view: null, showAll: false, sort: { key: 'rank', direction: 1 }, selected: null, loading: false, failure: null };

    function placeBesideTheImageField() {
        const field = button.form?.elements.namedItem(button.dataset.imageField || 'image');
        const row = field instanceof HTMLInputElement ? field.closest('p') : null;
        if (!row) {
            return;
        }
        const fallbackRow = document.getElementById('browse-versions-row');
        row.append(' ', button, picked);
        row.after(note);
        fallbackRow?.remove();
    }

    const dateOf = iso => iso ? iso.slice(0, 10) : '—';
    const timeOf = iso => iso ? new Date(iso).toLocaleString() : '';

    function visibleTags() {
        const tags = state.view ? state.view.tags.filter(tag => state.showAll || tag.shownByDefault) : [];
        const { key, direction } = state.sort;
        const compare = {
            rank: (a, b) => a.rank - b.rank,
            tag: (a, b) => a.tag.localeCompare(b.tag),
            published: (a, b) => (a.published ?? '').localeCompare(b.published ?? ''),
        }[key];
        return [...tags].sort((a, b) => direction * compare(a, b));
    }

    function row(tag) {
        const tr = document.createElement('tr');
        tr.dataset.tag = tag.tag;
        tr.classList.toggle('current', tag.current);
        tr.classList.toggle('selected', tag.tag === state.selected);
        const name = document.createElement('td');
        const code = document.createElement('code');
        code.textContent = tag.tag;
        name.append(code);
        const label = tag.current ? 'current' : tag.kind === 'versioned' ? '' : tag.kind;
        if (label) {
            const span = document.createElement('span');
            span.className = 'tag-label';
            span.textContent = label;
            name.append(span);
        }
        const published = document.createElement('td');
        published.textContent = dateOf(tag.published);
        if (!tag.published) {
            published.className = 'muted';
            published.title = 'The registry does not tell when this tag was published';
        }
        tr.append(name, published);
        return tr;
    }

    function renderSummary() {
        const view = state.view;
        if (!view) {
            part('summary').textContent = '';
            return;
        }
        const variant = view.floating ? 'floating tag, pick a version to pin it'
            : view.variant !== null ? `variant ${view.variant || '(none)'}` : '';
        part('summary').textContent = [view.repository, variant].filter(Boolean).join(' · ');
        part('show-all-label').hidden = !view.pickable;
        part('no-variants').hidden = view.pickable;
        part('fetched').textContent = view.checkedAt ? `checked ${timeOf(view.checkedAt)}` : '';
    }

    function renderRows() {
        const rows = part('rows');
        rows.replaceChildren(...visibleTags().map(row));
        if (!rows.children.length && state.view) {
            const empty = document.createElement('tr');
            const cell = document.createElement('td');
            cell.colSpan = 2;
            cell.className = 'muted';
            cell.textContent = 'No tags of this variant. Switch on "show all tags".';
            empty.append(cell);
            rows.append(empty);
        }
        dialog.querySelectorAll('th[data-sort]').forEach(th => {
            th.setAttribute('aria-sort', th.dataset.sort === state.sort.key ? (state.sort.direction < 0 ? 'descending' : 'ascending') : 'none');
        });
    }

    function renderStatus() {
        part('loading').hidden = !state.loading;
        part('refresh').disabled = state.loading;
        part('newest-first').disabled = state.sort.key === 'rank';
        const error = state.failure ?? state.view?.error;
        part('error').hidden = !error;
        part('error').textContent = error ? errorText(error) : '';
    }

    function errorText(error) {
        const retry = state.view?.retryAt ? ` Try again after ${timeOf(state.view.retryAt)}.` : '';
        const kept = state.view?.tags.length ? ' Showing the tags from the last check.' : '';
        return `${error}.${retry}${kept}`;
    }

    function renderDetail() {
        const tag = state.view?.tags.find(found => found.tag === state.selected);
        part('detail').hidden = !tag;
        if (!tag) {
            return;
        }
        part('detail-image').textContent = tag.image;
        part('detail-published').textContent = dateOf(tag.published);
        part('detail-current').textContent = state.view.currentTag ?? '—';
        part('use').hidden = !state.view.pickable;
        loadDigest(tag.tag);
    }

    function render() {
        renderSummary();
        renderStatus();
        renderRows();
        renderDetail();
    }

    async function loadDigest(tag) {
        const target = part('detail-digest');
        target.textContent = '…';
        try {
            const response = await fetch(`${button.dataset.digest}?tag=${encodeURIComponent(tag)}`, { headers: { Accept: 'application/json' } });
            const body = await response.json();
            if (state.selected === tag) {
                target.textContent = body.digest ?? body.error ?? '—';
            }
        } catch (e) {
            if (state.selected === tag) {
                target.textContent = '—';
            }
        }
    }

    async function load() {
        state.loading = true;
        state.failure = null;
        render();
        try {
            const response = await fetch(button.dataset.source, { headers: { Accept: 'application/json' } });
            const body = await response.json();
            if (response.ok) {
                state.view = body;
            } else {
                state.failure = body.error ?? `The image versions could not be loaded (status ${response.status})`;
            }
        } catch (e) {
            state.failure = 'The image versions could not be loaded';
        } finally {
            state.loading = false;
            render();
        }
    }

    function use() {
        const tag = state.view.tags.find(found => found.tag === state.selected);
        picked.value = tag.image;
        const field = button.form?.elements.namedItem(button.dataset.imageField || 'image');
        if (field instanceof HTMLInputElement) {
            field.value = tag.image;
        }
        note.hidden = false;
        note.textContent = `Unsaved: image ${state.view.currentTag ?? state.view.repository} → ${tag.tag}. Save to apply; the service then needs a restart.`;
        dialog.close();
    }

    button.addEventListener('click', () => {
        state.selected = null;
        dialog.showModal();
        load();
    });
    dialog.addEventListener('click', event => {
        const target = event.target;
        const header = target.closest('th[data-sort]');
        const tableRow = target.closest('tbody tr[data-tag]');
        if (target.closest('[data-role="close"]')) {
            dialog.close();
        } else if (target.closest('[data-role="refresh"]')) {
            load();
        } else if (target.closest('[data-role="newest-first"]')) {
            state.sort = { key: 'rank', direction: 1 };
            renderStatus();
            renderRows();
        } else if (target.closest('[data-role="use"]')) {
            use();
        } else if (header) {
            const key = header.dataset.sort;
            state.sort = { key, direction: state.sort.key === key ? -state.sort.direction : (key === 'published' ? -1 : 1) };
            renderStatus();
            renderRows();
        } else if (tableRow && !tableRow.classList.contains('current')) {
            state.selected = tableRow.dataset.tag;
            renderRows();
            renderDetail();
        }
    });
    part('show-all').addEventListener('change', event => {
        state.showAll = event.target.checked;
        renderRows();
    });
})();
