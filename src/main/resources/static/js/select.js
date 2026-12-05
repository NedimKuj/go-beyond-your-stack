// A custom dropdown that takes over every <select> on the page. The native select stays in the
// form, so submitting, validation and htmx triggers work as before, and pages without JavaScript
// still get a plain select. Long lists get a search box; groups, keyboard use and screen readers
// follow the WAI-ARIA combobox pattern.
(() => {
    const SEARCH_THRESHOLD = 12;
    let counter = 0;

    const labelFor = (select) => {
        if (select.getAttribute('aria-label')) {
            return select.getAttribute('aria-label');
        }
        const label = select.closest('label') ?? (select.id && document.querySelector(`label[for="${select.id}"]`));
        const text = label?.querySelector('.field__label, .sr-only')?.textContent ?? label?.textContent ?? '';
        return text.trim() || 'Choose an option';
    };

    const chevron = '<svg viewBox="0 0 16 16" aria-hidden="true"><path d="M4 6l4 4 4-4" fill="none" '
        + 'stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>';

    function enhance(select) {
        if (select.dataset.enhanced) {
            return;
        }
        select.dataset.enhanced = 'true';
        const id = `pw-select-${++counter}`;
        const placeholder = Array.from(select.options).find((option) => option.value === '');
        const searchable = select.options.length > SEARCH_THRESHOLD;

        const root = document.createElement('div');
        root.className = 'pw-select';
        select.before(root);
        root.append(select);
        select.classList.add('pw-select__native');
        select.tabIndex = -1;
        select.setAttribute('aria-hidden', 'true');

        const trigger = document.createElement('button');
        trigger.type = 'button';
        trigger.className = 'pw-select__trigger';
        trigger.setAttribute('role', 'combobox');
        trigger.setAttribute('aria-haspopup', 'listbox');
        trigger.setAttribute('aria-expanded', 'false');
        trigger.setAttribute('aria-controls', `${id}-list`);
        trigger.setAttribute('aria-label', labelFor(select));
        trigger.innerHTML = `<span class="pw-select__value"></span><span class="pw-select__chevron">${chevron}</span>`;

        const panel = document.createElement('div');
        panel.className = 'pw-select__panel';
        panel.hidden = true;

        let search = null;
        if (searchable) {
            search = document.createElement('input');
            search.type = 'search';
            search.className = 'pw-select__search';
            search.placeholder = 'Search…';
            search.setAttribute('role', 'combobox');
            search.setAttribute('aria-controls', `${id}-list`);
            search.setAttribute('aria-autocomplete', 'list');
            search.setAttribute('aria-label', `Search ${labelFor(select).toLowerCase()}`);
            search.autocomplete = 'off';
            panel.append(search);
        }

        const list = document.createElement('ul');
        list.className = 'pw-select__list';
        list.id = `${id}-list`;
        list.setAttribute('role', 'listbox');
        list.setAttribute('aria-label', labelFor(select));
        panel.append(list);

        const empty = document.createElement('li');
        empty.className = 'pw-select__empty';
        empty.textContent = 'Nothing matches';
        empty.hidden = true;

        const items = [];
        const addOption = (option) => {
            if (option.value === '') {
                return;
            }
            const item = document.createElement('li');
            item.id = `${id}-option-${items.length}`;
            item.className = 'pw-select__option';
            item.setAttribute('role', 'option');
            item.dataset.value = option.value;
            item.textContent = option.textContent.trim();
            if (option.disabled) {
                item.setAttribute('aria-disabled', 'true');
            }
            items.push(item);
            return item;
        };
        for (const child of select.children) {
            if (child.tagName === 'OPTGROUP') {
                const group = document.createElement('li');
                group.setAttribute('role', 'group');
                group.setAttribute('aria-label', child.label);
                group.className = 'pw-select__group';
                const heading = document.createElement('span');
                heading.className = 'pw-select__group-label';
                heading.textContent = child.label;
                heading.setAttribute('aria-hidden', 'true');
                const groupList = document.createElement('ul');
                groupList.setAttribute('role', 'presentation');
                for (const option of child.children) {
                    const item = addOption(option);
                    if (item) {
                        groupList.append(item);
                    }
                }
                group.append(heading, groupList);
                list.append(group);
            } else {
                const item = addOption(child);
                if (item) {
                    list.append(item);
                }
            }
        }
        list.append(empty);
        root.append(trigger, panel);

        let active = null;
        const focusTarget = () => search ?? trigger;
        const visibleItems = () => items.filter((item) => !item.hidden && item.getAttribute('aria-disabled') !== 'true');

        const render = () => {
            const selected = select.selectedOptions[0];
            const hasValue = selected && selected.value !== '';
            const value = trigger.querySelector('.pw-select__value');
            value.textContent = hasValue ? selected.textContent.trim() : (placeholder?.textContent.trim() ?? '');
            root.classList.toggle('is-placeholder', !hasValue);
            items.forEach((item) => item.setAttribute('aria-selected', String(hasValue && item.dataset.value === selected.value)));
        };

        const setActive = (item) => {
            active?.classList.remove('is-active');
            active = item;
            if (item) {
                item.classList.add('is-active');
                focusTarget().setAttribute('aria-activedescendant', item.id);
                item.scrollIntoView({ block: 'nearest' });
            } else {
                focusTarget().removeAttribute('aria-activedescendant');
            }
        };

        const filter = (query) => {
            const needle = query.trim().toLowerCase();
            items.forEach((item) => {
                item.hidden = needle !== '' && !item.textContent.toLowerCase().includes(needle);
            });
            list.querySelectorAll('.pw-select__group').forEach((group) => {
                group.hidden = !group.querySelector('.pw-select__option:not([hidden])');
            });
            empty.hidden = visibleItems().length > 0;
            setActive(visibleItems()[0] ?? null);
        };

        const isOpen = () => root.classList.contains('is-open');

        const open = () => {
            if (isOpen() || select.disabled) {
                return;
            }
            document.querySelectorAll('.pw-select.is-open').forEach((other) => other.dispatchEvent(new Event('pw-close')));
            const below = window.innerHeight - trigger.getBoundingClientRect().bottom;
            root.classList.toggle('is-up', below < 240 && trigger.getBoundingClientRect().top > below);
            panel.hidden = false;
            root.classList.add('is-open');
            trigger.setAttribute('aria-expanded', 'true');
            if (search) {
                search.value = '';
                filter('');
                search.focus();
            }
            setActive(items.find((item) => item.getAttribute('aria-selected') === 'true') ?? visibleItems()[0] ?? null);
        };

        const close = (returnFocus) => {
            if (!isOpen()) {
                return;
            }
            root.classList.remove('is-open');
            trigger.setAttribute('aria-expanded', 'false');
            setActive(null);
            panel.hidden = true;
            if (returnFocus) {
                trigger.focus();
            }
        };

        const choose = (item) => {
            if (!item || item.getAttribute('aria-disabled') === 'true') {
                return;
            }
            const changed = select.value !== item.dataset.value;
            select.value = item.dataset.value;
            render();
            root.classList.remove('is-invalid');
            close(true);
            if (changed) {
                select.dispatchEvent(new Event('input', { bubbles: true }));
                select.dispatchEvent(new Event('change', { bubbles: true }));
            }
        };

        const move = (step) => {
            const visible = visibleItems();
            if (visible.length === 0) {
                return;
            }
            const index = visible.indexOf(active);
            const next = index === -1 ? 0 : Math.min(Math.max(index + step, 0), visible.length - 1);
            setActive(visible[next]);
        };

        let typed = '';
        let typedAt = 0;
        const typeAhead = (key) => {
            const now = Date.now();
            typed = now - typedAt > 700 ? key : typed + key;
            typedAt = now;
            const match = visibleItems().find((item) => item.textContent.toLowerCase().startsWith(typed.toLowerCase()));
            if (match) {
                if (!isOpen()) {
                    open();
                }
                setActive(match);
            }
        };

        const onKey = (event) => {
            switch (event.key) {
                case 'ArrowDown':
                    event.preventDefault();
                    isOpen() ? move(1) : open();
                    break;
                case 'ArrowUp':
                    event.preventDefault();
                    isOpen() ? move(-1) : open();
                    break;
                case 'Home':
                case 'End':
                    if (isOpen()) {
                        event.preventDefault();
                        const visible = visibleItems();
                        setActive(event.key === 'Home' ? visible[0] : visible[visible.length - 1]);
                    }
                    break;
                case 'Enter':
                    event.preventDefault();
                    isOpen() ? choose(active) : open();
                    break;
                case ' ':
                    if (event.target === trigger) {
                        event.preventDefault();
                        isOpen() ? choose(active) : open();
                    }
                    break;
                case 'Escape':
                    if (isOpen()) {
                        event.preventDefault();
                        close(true);
                    }
                    break;
                case 'Tab':
                    close(false);
                    break;
                default:
                    if (event.target === trigger && event.key.length === 1 && !event.ctrlKey && !event.metaKey) {
                        typeAhead(event.key);
                    }
            }
        };

        trigger.addEventListener('click', () => (isOpen() ? close(true) : open()));
        trigger.addEventListener('keydown', onKey);
        search?.addEventListener('keydown', onKey);
        search?.addEventListener('input', () => filter(search.value));
        list.addEventListener('pointermove', (event) => {
            const item = event.target.closest('.pw-select__option');
            if (item && item !== active && !item.hidden) {
                setActive(item);
            }
        });
        // pointerdown keeps focus where it is until the choice is made.
        list.addEventListener('pointerdown', (event) => event.preventDefault());
        // Most selects sit inside a <label>. A click on an option would otherwise activate the label,
        // which forwards the click to the hidden native select and opens the browser's own picker.
        list.addEventListener('click', (event) => {
            event.preventDefault();
            choose(event.target.closest('.pw-select__option'));
        });
        root.addEventListener('pw-close', () => close(false));
        // Required selects still take part in form validation; show it on the custom control.
        select.addEventListener('invalid', () => {
            root.classList.add('is-invalid');
            trigger.focus();
        });
        select.addEventListener('change', render);

        render();
    }

    const enhanceAll = (scope) => {
        const selects = scope.matches?.('select') ? [scope] : scope.querySelectorAll('select');
        selects.forEach(enhance);
    };

    // A click anywhere outside an open dropdown closes it.
    document.addEventListener('pointerdown', (event) => {
        document.querySelectorAll('.pw-select.is-open').forEach((root) => {
            if (!root.contains(event.target)) {
                root.dispatchEvent(new Event('pw-close'));
            }
        });
    });

    // htmx fires htmx:load for the page and for every piece of content it swaps in.
    document.addEventListener('htmx:load', (event) => enhanceAll(event.detail.elt));
    document.addEventListener('DOMContentLoaded', () => enhanceAll(document));
})();
