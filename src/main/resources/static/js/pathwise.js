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
})();
