// "Use 3D background": sends the two built-in 3D pictures to the image API (POST /api/media).
(function () {
    'use strict';
    const button = document.getElementById('use3dBackground');
    if (!button) return;
    const message = document.getElementById('background3dMessage');
    const api = button.dataset.api;
    const csrf = {};
    csrf[document.querySelector('meta[name="_csrf_header"]').content] = document.querySelector('meta[name="_csrf"]').content;

    async function call(url, options) {
        const response = await fetch(url, Object.assign({ credentials: 'same-origin' }, options));
        if (!response.ok) {
            const answer = await response.json().catch(() => ({}));
            throw new Error(answer.message || 'The picture could not be added. Reload the page and try again.');
        }
        return response;
    }

    async function use(slot, source) {
        const name = source.split('/').pop().split(/[?;]/)[0];
        const images = await (await call(api + '?slot=' + slot)).json();
        const existing = images.find(i => i.originalName === name);
        if (existing) {   // uploaded before: show it again instead of storing a copy
            if (!existing.active) {
                await call(api + '/' + existing.id, {
                    method: 'PATCH', headers: Object.assign({ 'Content-Type': 'application/json' }, csrf),
                    body: JSON.stringify({ active: true })
                });
            }
            return;
        }
        const data = new FormData();
        data.append('slot', slot);
        data.append('altText', '3D school building');
        data.append('file', await (await call(source)).blob(), name);
        await call(api, { method: 'POST', headers: csrf, body: data });
    }

    button.addEventListener('click', async () => {
        button.disabled = true;
        message.textContent = 'Adding the 3D pictures...';
        try {
            await use('LOGIN_BACKGROUND', button.dataset.login);
            await use('DASHBOARD_BACKGROUND', button.dataset.dashboard);
            window.location.reload();
        } catch (e) {
            message.textContent = e.message;
            button.disabled = false;
        }
    });
})();

// Colours: this page shows them while they are chosen. The server turns them into CSS, exactly as for the real pages.
(function () {
    'use strict';
    const form = document.getElementById('themeForm');
    const style = document.getElementById('ssTheme');
    if (!form || !style) return;
    const message = document.getElementById('themeMessage');
    const pickers = Array.from(form.querySelectorAll('[data-color-for]'));
    const field = picker => form.elements[picker.dataset.colorFor];
    let timer;
    let request = 0;

    async function preview() {
        const colours = new URLSearchParams();
        for (const picker of pickers) {
            const value = field(picker).value.trim();
            if (value && !/^#[0-9a-f]{6}$/i.test(value)) {
                message.textContent = 'Write colours like #1a2b3c.';
                return;
            }
            colours.set(picker.dataset.colorFor, value);
        }
        const mine = ++request;
        try {
            const response = await fetch(form.dataset.previewApi + '?' + colours, { credentials: 'same-origin' });
            if (!response.ok) throw new Error();
            const answer = await response.json();
            if (mine !== request) return;   // a newer choice is on its way
            style.textContent = answer.css;
            message.textContent = 'Preview. Save to use these colours for everybody.';
        } catch (e) {
            message.textContent = 'The preview could not be loaded.';
        }
    }

    function later() {
        window.clearTimeout(timer);
        timer = window.setTimeout(preview, 200);
    }

    pickers.forEach(picker => {
        picker.addEventListener('input', () => { field(picker).value = picker.value; later(); });
        field(picker).addEventListener('input', () => {
            if (/^#[0-9a-f]{6}$/i.test(field(picker).value)) picker.value = field(picker).value;
            later();
        });
    });
    document.getElementById('themeReset').addEventListener('click', () => {
        pickers.forEach(picker => { field(picker).value = ''; });
        later();
    });
})();
