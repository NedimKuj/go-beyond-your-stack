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
