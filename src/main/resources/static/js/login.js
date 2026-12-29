// Signs in through POST /api/auth/session. Without JavaScript the form still posts to /login.
(function () {
    'use strict';
    const form = document.getElementById('loginForm');
    if (!form || !window.fetch) return;
    const box = document.getElementById('loginError');
    const button = form.querySelector('button[type="submit"]');
    const label = button.innerHTML;
    let busy = false;

    function show(message) {
        document.querySelectorAll('[data-old-message]').forEach(el => el.remove());
        box.textContent = message;
        box.hidden = !message;
    }

    function wait(on) {
        busy = on;
        button.disabled = on;
        if (on) { button.textContent = button.dataset.loadingText; } else { button.innerHTML = label; }
    }

    form.addEventListener('submit', async e => {
        e.preventDefault();
        if (busy) return;
        const field = name => form.elements[name];
        const empty = ['school', 'username', 'password'].map(field).find(el => el && !el.value.trim());
        if (empty) {
            show('Fill in all the fields.');
            empty.focus();
            return;
        }
        show('');
        wait(true);
        const headers = { 'Content-Type': 'application/json', 'Accept': 'application/json' };
        headers[form.dataset.csrfHeader] = field(form.dataset.csrfName).value;
        if (field('school')) headers['X-School-Code'] = field('school').value.trim().replace(/[^\x20-\x7e]/g, '?');
        try {
            const response = await fetch(form.dataset.api, {
                method: 'POST', headers: headers, credentials: 'same-origin',
                body: JSON.stringify({ username: field('username').value, password: field('password').value })
            });
            const answer = await response.json().catch(() => ({}));
            if (response.ok && answer.redirect) {
                window.location.assign(answer.redirect);
                return;   // stays disabled until the next page opens
            }
            if (answer.code === 'OPEN_PAGE') {
                window.location.assign(answer.redirect);
                return;
            }
            if (answer.code === 'PAGE_EXPIRED') {
                window.location.assign(form.dataset.expired);
                return;
            }
            show(answer.message || 'Sign-in failed. Please try again.');
            field('password').value = '';
            field('password').focus();
        } catch (error) {
            show('The server could not be reached. Check your connection and try again.');
        }
        wait(false);
    });

    // Back button: the browser may show the page as it was left.
    window.addEventListener('pageshow', e => { if (e.persisted) wait(false); });
})();
