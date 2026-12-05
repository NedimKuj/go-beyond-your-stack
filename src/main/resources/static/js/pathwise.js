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

    // Toasts leave on their own after a few seconds.
    const dismissToasts = () => {
        document.querySelectorAll('.toast:not([data-timed])').forEach((toast) => {
            toast.dataset.timed = 'true';
            setTimeout(() => toast.classList.add('is-leaving'), 5200);
            setTimeout(() => toast.remove(), 5700);
        });
    };
    document.addEventListener('DOMContentLoaded', dismissToasts);
    document.addEventListener('htmx:afterSettle', dismissToasts);
})();
