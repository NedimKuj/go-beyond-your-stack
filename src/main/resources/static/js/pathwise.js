// Small progressive enhancements on top of htmx. Every page works without this file.
(() => {
    // Live value next to range sliders: <input type="range" data-output="id-of-output">.
    document.addEventListener('input', (event) => {
        const target = event.target;
        if (target.matches('input[type="range"][data-output]')) {
            const output = document.getElementById(target.dataset.output);
            if (output) {
                output.textContent = target.value;
            }
        }
    });

    // Entrance animations play on page loads, but not when an action swaps part of the page in place.
    document.addEventListener('htmx:beforeSwap', (event) => {
        const verb = event.detail.requestConfig?.verb ?? 'get';
        document.body.classList.toggle('calm', verb !== 'get' && event.detail.target !== document.body);
    });

    // Toasts leave on their own after a few seconds; one with an Undo button stays longer. The clock
    // stops while the pointer or keyboard focus is on the toast, so Undo can't vanish under the cursor.
    const dismissToasts = () => {
        document.querySelectorAll('.toast:not([data-timed])').forEach((toast) => {
            toast.dataset.timed = 'true';
            const lifetime = Number(toast.dataset.lifetime ?? 5200);
            toast.style.setProperty('--lifetime', `${lifetime}ms`);
            let left = lifetime;
            let startedAt = 0;
            let timer = null;
            const leave = () => {
                toast.classList.add('is-leaving');
                setTimeout(() => toast.remove(), 500);
            };
            const run = () => {
                startedAt = Date.now();
                timer = setTimeout(leave, left);
                toast.classList.remove('is-paused');
            };
            const pause = () => {
                if (timer === null) {
                    return;
                }
                clearTimeout(timer);
                timer = null;
                left = Math.max(left - (Date.now() - startedAt), 1500);
                toast.classList.add('is-paused');
            };
            const resume = () => {
                if (timer === null && !toast.matches(':hover, :focus-within')) {
                    run();
                }
            };
            toast.addEventListener('pointerenter', pause);
            toast.addEventListener('pointerleave', resume);
            toast.addEventListener('focusin', pause);
            toast.addEventListener('focusout', () => setTimeout(resume));
            run();
        });
    };
    document.addEventListener('DOMContentLoaded', dismissToasts);
    document.addEventListener('htmx:afterSettle', dismissToasts);

    // A styled confirm step for any element with hx-confirm, in place of the browser's own confirm().
    // Optional data-confirm-detail adds a line under the question, data-confirm-label names the button.
    // Without JavaScript the form posts straight away, and Undo on the toast still takes it back.
    let confirmDialog = null;
    const buildConfirmDialog = () => {
        const dialog = document.createElement('dialog');
        dialog.className = 'confirm';
        dialog.setAttribute('aria-labelledby', 'confirm-title');
        dialog.setAttribute('aria-describedby', 'confirm-detail');
        dialog.innerHTML = `
            <form method="dialog">
                <div class="confirm__body">
                    <span class="confirm__icon" aria-hidden="true">!</span>
                    <h2 class="confirm__title" id="confirm-title"></h2>
                    <p class="confirm__detail" id="confirm-detail"></p>
                </div>
                <div class="confirm__actions">
                    <button class="button button--small button--ghost" value="cancel" autofocus>Cancel</button>
                    <button class="button button--small button--danger" value="confirm"></button>
                </div>
            </form>`;
        document.body.append(dialog);
        return dialog;
    };
    const askToConfirm = (question, detail, label) => new Promise((resolve) => {
        confirmDialog ??= buildConfirmDialog();
        const dialog = confirmDialog;
        dialog.querySelector('.confirm__title').textContent = question;
        const detailLine = dialog.querySelector('.confirm__detail');
        detailLine.textContent = detail ?? '';
        detailLine.hidden = !detail;
        dialog.querySelector('[value="confirm"]').textContent = label ?? 'Confirm';
        dialog.returnValue = '';
        dialog.classList.remove('is-closing');
        dialog.addEventListener('close', () => resolve(dialog.returnValue === 'confirm'), { once: true });
        dialog.showModal();
    });
    // Let the dialog play its exit animation before it closes.
    document.addEventListener('submit', (event) => {
        const dialog = event.target.closest('dialog.confirm');
        if (!dialog || dialog.classList.contains('is-closing')) {
            return;
        }
        event.preventDefault();
        dialog.classList.add('is-closing');
        setTimeout(() => dialog.close(event.submitter?.value ?? 'cancel'), 180);
    });
    // A click on the dimmed backdrop counts as Cancel.
    document.addEventListener('click', (event) => {
        if (event.target.matches?.('dialog.confirm[open]')) {
            event.target.close('cancel');
        }
    });
    document.addEventListener('htmx:confirm', (event) => {
        if (!event.detail.question) {
            return;
        }
        event.preventDefault();
        const source = event.detail.elt;
        askToConfirm(event.detail.question, source.dataset.confirmDetail, source.dataset.confirmLabel)
            .then((confirmed) => {
                if (confirmed) {
                    event.detail.issueRequest(true);
                }
            });
    });

    // Today's bite: a countdown for the day's minutes. Without JavaScript the page shows the length only.
    const setUpTimers = () => {
        document.querySelectorAll('.timer[data-minutes]:not([data-ready])').forEach((timer) => {
            timer.dataset.ready = 'true';
            const total = Number(timer.dataset.minutes) * 60;
            const time = timer.querySelector('.timer__time');
            const toggle = timer.querySelector('.timer__toggle');
            let left = total;
            let ticking = null;
            const show = () => {
                const minutes = Math.floor(left / 60);
                const seconds = String(left % 60).padStart(2, '0');
                time.textContent = `${minutes}:${seconds}`;
                timer.style.setProperty('--p', String(((total - left) / total) * 100));
            };
            const stop = () => {
                clearInterval(ticking);
                ticking = null;
                timer.classList.remove('is-running');
            };
            toggle.hidden = false;
            toggle.addEventListener('click', () => {
                if (ticking) {
                    stop();
                    toggle.textContent = 'Resume';
                    return;
                }
                if (left === 0) {
                    left = total;
                    timer.classList.remove('is-over');
                }
                timer.classList.add('is-running');
                toggle.textContent = 'Pause';
                ticking = setInterval(() => {
                    left -= 1;
                    show();
                    if (left === 0) {
                        stop();
                        timer.classList.add('is-over');
                        toggle.textContent = 'Again';
                    }
                }, 1000);
            });
        });
    };
    document.addEventListener('DOMContentLoaded', setUpTimers);
    document.addEventListener('htmx:afterSettle', setUpTimers);
    // The coach palette: Ctrl+K (Cmd+K on a Mac), the floating button or the sidebar card opens it. The
    // input stays at the top, so after each answer the next question is one keystroke away.
    const platform = navigator.userAgentData?.platform || navigator.platform || navigator.userAgent;
    const isMac = /mac|iphone|ipad/i.test(platform);
    const palette = () => document.getElementById('coach-palette');
    const paletteInput = () => palette()?.querySelector('textarea[name="question"]');
    const showShortcuts = () => {
        document.querySelectorAll('[data-shortcut]').forEach((key) => {
            key.textContent = isMac ? '⌘ K' : 'Ctrl K';
        });
    };
    const openPalette = (question) => {
        const dialog = palette();
        if (!dialog) {
            return;
        }
        if (!dialog.open) {
            dialog.classList.remove('is-closing');
            dialog.showModal();
        }
        const input = paletteInput();
        if (question) {
            input.value = question;
            dialog.querySelector('form').requestSubmit();
        } else {
            input.focus();
            input.select();
        }
    };
    const closePalette = () => {
        const dialog = palette();
        if (!dialog?.open || dialog.classList.contains('is-closing')) {
            return;
        }
        dialog.classList.add('is-closing');
        setTimeout(() => dialog.close(), 160);
    };
    document.addEventListener('keydown', (event) => {
        // KeyK is the physical key, so the shortcut also works on keyboard layouts where it types another letter.
        const isK = event.code === 'KeyK' || event.key?.toLowerCase() === 'k';
        if (isK && (event.metaKey || event.ctrlKey) && !event.altKey && !event.shiftKey) {
            if (!palette()) {
                return;
            }
            event.preventDefault();
            palette().open ? closePalette() : openPalette();
            return;
        }
        // Enter asks, Shift+Enter starts a new line.
        if (event.key === 'Enter' && !event.shiftKey && !event.isComposing
                && event.target === paletteInput() && event.target.value.trim() !== '') {
            event.preventDefault();
            event.target.form.requestSubmit();
        }
    });
    document.addEventListener('click', (event) => {
        const opener = event.target.closest?.('[data-coach-open]');
        if (opener) {
            openPalette();
            return;
        }
        const suggestion = event.target.closest?.('[data-ask]');
        if (suggestion) {
            openPalette(suggestion.dataset.ask);
            return;
        }
        if (event.target.closest?.('[data-coach-close]') || event.target.matches?.('dialog.palette[open]')) {
            closePalette();
        }
    });
    // Esc closes with the same exit animation as the close button.
    document.addEventListener('cancel', (event) => {
        if (event.target.matches?.('dialog.palette')) {
            event.preventDefault();
            closePalette();
        }
    }, true);
    // A new answer lands under the input: fold the earlier ones, clear the input and keep the focus there.
    document.addEventListener('htmx:afterSwap', (event) => {
        if (event.detail.target?.id !== 'coach-thread') {
            return;
        }
        const thread = event.detail.target;
        thread.querySelectorAll('.exchange details[open]').forEach((details, index) => {
            details.open = index === 0;
        });
        thread.scrollTop = 0;
        palette().querySelector('.palette__empty')?.remove();
        const input = paletteInput();
        input.value = '';
        input.focus();
    });
    document.addEventListener('DOMContentLoaded', showShortcuts);
    document.addEventListener('htmx:afterSettle', showShortcuts);

    // A request that fails never leaves a spinner turning. A coach card still loading (today's plan,
    // the skip notes) turns into a retry card in place; any other request shows an error toast. The
    // reason comes from the response: the rate limit says when to ask again, a timeout or a dropped
    // connection says so, and anything else is our fault.
    const failureMessage = (event) => {
        const xhr = event.detail.xhr;
        if (event.type === 'htmx:timeout') {
            return ['That took too long', 'The page gave up waiting. Try again in a moment.'];
        }
        if (event.type === 'htmx:sendError' || !xhr || xhr.status === 0) {
            return ['Pathwise could not be reached', 'Check your connection and try again.'];
        }
        if (xhr.status === 429) {
            const wait = Number(xhr.getResponseHeader('Retry-After') ?? 60);
            return ['One moment', `The AI coach takes a limited number of questions a minute. Try again in ${wait} s.`];
        }
        return ['Something went wrong', `Pathwise answered ${xhr.status}. Try again; the built-in rules still work.`];
    };

    const showErrorToast = (title, message) => {
        const region = document.getElementById('toast');
        if (!region) {
            return;
        }
        const toast = document.createElement('div');
        toast.className = 'toast toast--error';
        toast.setAttribute('role', 'alert');
        const icon = document.createElement('span');
        icon.className = 'toast__icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.textContent = '!';
        const body = document.createElement('div');
        const heading = document.createElement('strong');
        heading.textContent = title;
        const text = document.createElement('p');
        text.textContent = message;
        body.append(heading, text);
        toast.append(icon, body);
        region.replaceChildren(toast);
        dismissToasts();
    };

    const showRetryCard = (card, title, message, verb, path) => {
        card.classList.remove('is-loading');
        card.classList.add('is-failed');
        card.removeAttribute('hx-trigger');
        const header = card.querySelector('.card__header');
        header?.querySelectorAll('.badge--pending').forEach((badge) => badge.remove());
        const notice = document.createElement('div');
        notice.className = 'coach-retry';
        notice.setAttribute('role', 'alert');
        const heading = document.createElement('strong');
        heading.textContent = title;
        const text = document.createElement('p');
        text.className = 'small muted';
        text.textContent = message;
        const retry = document.createElement('button');
        retry.type = 'button';
        retry.className = 'button button--ghost';
        retry.textContent = 'Try again';
        retry.addEventListener('click', () => {
            card.classList.add('is-loading');
            card.classList.remove('is-failed');
            notice.remove();
            htmx.ajax(verb, path, { source: card, target: card, swap: 'outerHTML', select: card.getAttribute('hx-select') });
        });
        notice.append(heading, text, retry);
        card.replaceChildren(...(header ? [header] : []), notice);
    };

    const onFailure = (event) => {
        const [title, message] = failureMessage(event);
        const source = event.detail.elt;
        const card = source?.closest?.('.card.is-loading');
        const config = event.detail.requestConfig;
        if (card && config) {
            showRetryCard(card, title, message, config.verb.toUpperCase(), config.path);
        } else {
            showErrorToast(title, message);
        }
    };
    document.addEventListener('htmx:responseError', onFailure);
    document.addEventListener('htmx:sendError', onFailure);
    document.addEventListener('htmx:timeout', onFailure);
})();
