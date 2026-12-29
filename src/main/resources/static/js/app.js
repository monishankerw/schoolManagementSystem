/* Client behaviour. No inline scripts are used (strict Content-Security-Policy). */
(function () {
    'use strict';

    const body = document.body;

    // ---------- Modals must be direct children of <body> ----------
    // The page content is animated (transform), which creates a stacking context: a modal left inside it renders
    // underneath Bootstrap's backdrop (dimmed and unusable). Moving every modal to <body> fixes this everywhere.
    document.querySelectorAll('.modal').forEach(m => {
        if (m.parentElement !== body) body.appendChild(m);
    });

    // ---------- Sidebar ----------
    if (document.documentElement.classList.contains('ss-pre-collapsed')) {
        body.classList.add('ss-collapsed');
    }
    document.querySelectorAll('[data-ss-toggle="sidebar"]').forEach(btn => btn.addEventListener('click', () => {
        if (window.innerWidth < 992) {
            body.classList.toggle('ss-mobile-open');
        } else {
            body.classList.toggle('ss-collapsed');
            localStorage.setItem('ss-sidebar', body.classList.contains('ss-collapsed') ? 'collapsed' : 'expanded');
        }
    }));
    document.querySelectorAll('.ss-backdrop').forEach(b => b.addEventListener('click', () => body.classList.remove('ss-mobile-open')));

    // ---------- Dark mode ----------
    const themeBtn = document.querySelector('[data-ss-toggle="theme"]');
    function syncThemeIcon() {
        if (!themeBtn) return;
        const dark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
        themeBtn.innerHTML = dark ? '<i class="bi bi-sun"></i>' : '<i class="bi bi-moon-stars"></i>';
    }
    if (themeBtn) {
        syncThemeIcon();
        themeBtn.addEventListener('click', () => {
            const next = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
            document.documentElement.setAttribute('data-bs-theme', next);
            localStorage.setItem('ss-theme', next);
            syncThemeIcon();
            document.dispatchEvent(new CustomEvent('ss:theme'));
        });
    }

    // ---------- Toast notifications from flash messages ----------
    document.querySelectorAll('.toast').forEach(el => bootstrap.Toast.getOrCreateInstance(el, { delay: 6000 }).show());

    // ---------- Confirmation dialog for destructive actions ----------
    const modalEl = document.getElementById('ssConfirmModal');
    let confirmCallback = null;
    if (modalEl) {
        const modal = new bootstrap.Modal(modalEl);
        let pendingForm = null;
        modalEl.addEventListener('hidden.bs.modal', () => {
            if (confirmCallback) { confirmCallback(false); confirmCallback = null; }
        });
        window.SS = window.SS || {};
        /** Promise-based confirm using the shared dialog: SS.confirm('Delete?').then(ok => ...) */
        window.SS.confirm = message => new Promise(resolve => {
            pendingForm = null;
            confirmCallback = resolve;
            modalEl.querySelector('.ss-confirm-text').textContent = message;
            modal.show();
        });
        document.addEventListener('submit', e => {
            const form = e.target;
            if (form.dataset.confirm && !form.dataset.confirmed) {
                e.preventDefault();
                pendingForm = form;
                modalEl.querySelector('.ss-confirm-text').textContent = form.dataset.confirm;
                modal.show();
            }
        }, true);
        modalEl.querySelector('.ss-confirm-ok').addEventListener('click', () => {
            if (confirmCallback) {
                const cb = confirmCallback;
                confirmCallback = null;
                modal.hide();
                cb(true);
                return;
            }
            if (pendingForm) {
                pendingForm.dataset.confirmed = 'true';
                modal.hide();
                if (pendingForm.requestSubmit) { pendingForm.requestSubmit(); } else { pendingForm.submit(); }
            }
        });
    }

    // ---------- JSON API helper (same-origin, session cookie + CSRF header) ----------
    const SS = window.SS = window.SS || {};
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content || 'X-CSRF-TOKEN';
    const ctx = document.querySelector('meta[name="ctx"]')?.content || '';

    /** Error carrying the HTTP status, the server's message ("detail") and field errors ({field: message}). */
    class ApiError extends Error {
        constructor(status, detail, errors) {
            super(detail || ('Request failed (' + status + ')'));
            this.status = status;
            this.errors = errors || {};
        }
    }
    SS.ApiError = ApiError;

    /** SS.api('POST', '/api/academics/classes', {name: 'Class 9'}) -> Promise of the JSON response (null for 204). */
    SS.api = async function (method, url, data) {
        const headers = { 'Accept': 'application/json' };
        if (data !== undefined) headers['Content-Type'] = 'application/json';
        if (csrfToken && method !== 'GET') headers[csrfHeader] = csrfToken;
        let response;
        try {
            response = await fetch(ctx + url, {
                method: method, headers: headers, credentials: 'same-origin',
                body: data !== undefined ? JSON.stringify(data) : undefined
            });
        } catch (e) {
            throw new ApiError(0, 'Network error. Check your connection and try again.');
        }
        if (response.status === 401) {
            window.location.href = ctx + '/login?expired';
            throw new ApiError(401, 'Your session has expired.');
        }
        if (response.status === 204) return null;
        const text = await response.text();
        let json = null;
        try { json = text ? JSON.parse(text) : null; } catch (e) { /* not JSON */ }
        if (!response.ok) {
            if (response.status === 403) throw new ApiError(403, (json && (json.detail || json.message)) || 'You do not have permission to do this.');
            throw new ApiError(response.status, json && (json.detail || json.message), json && json.errors);
        }
        return json;
    };

    /** Bootstrap toast in the shared container. */
    SS.toast = function (message, type) {
        const container = document.querySelector('.toast-container');
        if (!container) { alert(message); return; }
        const el = document.createElement('div');
        el.className = 'toast align-items-center border-0 text-bg-' + (type === 'error' ? 'danger' : 'success');
        el.setAttribute('role', type === 'error' ? 'alert' : 'status');
        const wrap = document.createElement('div');
        wrap.className = 'd-flex';
        const bodyEl = document.createElement('div');
        bodyEl.className = 'toast-body';
        bodyEl.textContent = message;
        const close = document.createElement('button');
        close.type = 'button';
        close.className = 'btn-close btn-close-white me-2 m-auto';
        close.setAttribute('data-bs-dismiss', 'toast');
        close.setAttribute('aria-label', 'Close');
        wrap.append(bodyEl, close);
        el.appendChild(wrap);
        container.appendChild(el);
        el.addEventListener('hidden.bs.toast', () => el.remove());
        bootstrap.Toast.getOrCreateInstance(el, { delay: 5000 }).show();
    };

    /** Clears and shows validation errors on a form whose inputs have name="field". */
    SS.formErrors = function (form, error) {
        form.querySelectorAll('.is-invalid').forEach(el => el.classList.remove('is-invalid'));
        form.querySelectorAll('[data-error-for]').forEach(el => { el.textContent = ''; });
        const alertBox = form.querySelector('[data-form-alert]');
        if (alertBox) { alertBox.hidden = true; alertBox.textContent = ''; }
        if (!error) return;
        let shown = false;
        Object.entries(error.errors || {}).forEach(([field, message]) => {
            const input = form.querySelector('[name="' + CSS.escape(field) + '"]');
            const slot = form.querySelector('[data-error-for="' + CSS.escape(field) + '"]');
            if (input) input.classList.add('is-invalid');
            if (slot) { slot.textContent = message; shown = true; }
        });
        if (!shown && alertBox) { alertBox.textContent = error.message; alertBox.hidden = false; }
        const first = form.querySelector('.is-invalid');
        if (first) first.focus();
    };

    /** Form fields to a plain object; empty strings become null; data-type="number" fields become numbers. */
    SS.formData = function (form) {
        const data = {};
        form.querySelectorAll('input[name], select[name], textarea[name]').forEach(el => {
            let v = el.type === 'checkbox' ? el.checked : el.value.trim();
            if (v === '') v = null;
            else if (el.dataset.type === 'number' && v !== null) v = Number(v);
            data[el.name] = v;
        });
        return data;
    };

    // ---------- Prevent double submission ----------
    document.addEventListener('submit', e => {
        const form = e.target;
        if (e.defaultPrevented || form.dataset.allowResubmit) return;
        if (form.dataset.submitting) { e.preventDefault(); return; }
        form.dataset.submitting = 'true';
        form.querySelectorAll('button[type="submit"]').forEach(b => {
            b.disabled = true;
            if (b.dataset.loadingText) b.textContent = b.dataset.loadingText;
        });
        // Re-enable if the browser restores the page from cache (back button) or a download response keeps us here.
        setTimeout(() => { delete form.dataset.submitting; form.querySelectorAll('button[type="submit"]').forEach(b => b.disabled = false); }, 8000);
    });

    // ---------- Auto-submit filters ----------
    document.querySelectorAll('[data-autosubmit]').forEach(el => el.addEventListener('change', () => el.form.submit()));

    // ---------- Dependent selects: class -> section / subject ----------
    document.querySelectorAll('select[data-filter-source]').forEach(target => {
        const source = document.getElementById(target.dataset.filterSource);
        if (!source) return;
        const all = Array.from(target.querySelectorAll('option[data-parent]'));
        function apply() {
            const v = source.value;
            all.forEach(o => {
                const show = !v || o.dataset.parent === v;
                o.hidden = !show;
                o.disabled = !show;
            });
            const sel = target.selectedOptions[0];
            if (sel && sel.disabled) target.value = '';
        }
        source.addEventListener('change', apply);
        apply();
    });

    // ---------- Radio groups mirror their value into a hidden field (used by data-show-when) ----------
    document.querySelectorAll('input[type="radio"][data-sync]').forEach(radio => radio.addEventListener('change', () => {
        const target = document.getElementById(radio.dataset.sync);
        if (target && radio.checked) {
            target.value = radio.value;
            target.dispatchEvent(new Event('change'));
        }
    }));

    // ---------- Show/hide fields based on another field's value ----------
    document.querySelectorAll('[data-show-when]').forEach(el => {
        const [id, values] = el.dataset.showWhen.split('=');
        const ctl = document.getElementById(id);
        if (!ctl) return;
        const allowed = values.split('|');
        const apply = () => { el.hidden = !allowed.includes(ctl.value); };
        ctl.addEventListener('change', apply);
        apply();
    });

    // ---------- Fill amount from selected fee option ----------
    document.querySelectorAll('select[data-amount-target]').forEach(sel => {
        const target = document.getElementById(sel.dataset.amountTarget);
        sel.addEventListener('change', () => {
            const opt = sel.selectedOptions[0];
            if (opt && opt.dataset.balance && target) target.value = opt.dataset.balance;
        });
    });

    // ---------- Attendance: mark all ----------
    document.querySelectorAll('[data-mark-all]').forEach(btn => btn.addEventListener('click', () => {
        const value = btn.dataset.markAll;
        document.querySelectorAll('input[type="radio"][value="' + value + '"]').forEach(r => { r.checked = true; });
    }));

    // ---------- Rotating background images ----------
    // <div class="ss-bg" data-bg-images='["/a.jpg","/b.webp"]' data-bg-interval="8"> with a first .ss-bg-layer
    document.querySelectorAll('.ss-bg[data-bg-images]').forEach(box => {
        let images;
        try { images = JSON.parse(box.dataset.bgImages); } catch (e) { return; }
        const base = box.dataset.bgBase || '';
        const seconds = parseInt(box.dataset.bgInterval, 10) || 0;
        if (!Array.isArray(images) || images.length < 2 || seconds <= 0) return;
        const urls = images.map(u => (u.startsWith('/') ? base + u : u));
        const first = box.querySelector('.ss-bg-layer');
        const second = document.createElement('div');
        second.className = 'ss-bg-layer';
        box.insertBefore(second, first.nextSibling);
        const layers = [first, second];
        let current = 0, shown = 0, timer = null;

        const dots = document.createElement('div');
        dots.className = 'ss-bg-dots ss-no-print';
        urls.forEach((_, i) => {
            const b = document.createElement('button');
            b.type = 'button';
            b.setAttribute('aria-label', 'Show background ' + (i + 1));
            b.addEventListener('click', () => { show(i); restart(); });
            dots.appendChild(b);
        });
        box.appendChild(dots);
        const markDot = () => dots.querySelectorAll('button').forEach((b, i) => b.classList.toggle('active', i === current));
        markDot();

        function show(index) {
            if (index === current) return;
            const url = urls[index];
            const img = new Image();
            img.onload = () => {   // swap only once the next image is loaded, so there is never a blank frame
                const next = layers[1 - shown];
                next.style.backgroundImage = 'url("' + url.replace(/"/g, '%22') + '")';
                next.classList.add('is-visible');
                layers[shown].classList.remove('is-visible');
                shown = 1 - shown;
                current = index;
                markDot();
            };
            img.src = url;
        }
        function restart() {
            clearInterval(timer);
            timer = setInterval(() => { if (!document.hidden) show((current + 1) % urls.length); }, seconds * 1000);
        }
        restart();
    });

    // ---------- Print ----------
    document.querySelectorAll('[data-print]').forEach(b => b.addEventListener('click', () => window.print()));

    // ---------- Charts (data supplied as JSON in <script type="application/json">) ----------
    const charts = [];
    function cssVar(name) { return getComputedStyle(document.documentElement).getPropertyValue(name).trim(); }
    function renderCharts() {
        if (typeof Chart === 'undefined') return;
        charts.forEach(c => c.destroy());
        charts.length = 0;
        const dark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
        Chart.defaults.color = dark ? '#cbd5e1' : '#475569';
        Chart.defaults.borderColor = dark ? 'rgba(148,163,184,.15)' : 'rgba(148,163,184,.25)';
        Chart.defaults.font.family = cssVar('--bs-body-font-family');
        const palette = [cssVar('--ss-primary') || '#5046e5', '#16a34a', '#f59e0b', '#7c3aed', '#0ea5e9', '#dc2626', '#14b8a6', '#e11d48', '#84cc16', '#6366f1', '#f97316', '#06b6d4', '#a855f7'];
        document.querySelectorAll('canvas[data-chart]').forEach(canvas => {
            const dataEl = document.getElementById(canvas.dataset.chart);
            if (!dataEl) return;
            const cfg = JSON.parse(dataEl.textContent);
            const type = cfg.type || 'bar';
            const datasets = cfg.datasets.map((d, i) => Object.assign({
                borderWidth: type === 'line' ? 3 : 0,
                borderRadius: type === 'bar' ? 8 : 0,
                tension: .35,
                fill: type === 'line',
                backgroundColor: (type === 'doughnut' || type === 'pie') ? palette : (type === 'line' ? 'rgba(37,99,235,.12)' : palette[i % palette.length]),
                borderColor: type === 'line' ? palette[i % palette.length] : undefined,
                pointRadius: type === 'line' ? 3 : undefined
            }, d));
            charts.push(new Chart(canvas, {
                type: type,
                data: { labels: cfg.labels, datasets: datasets },
                options: {
                    responsive: true, maintainAspectRatio: false,
                    plugins: { legend: { display: datasets.length > 1 || type === 'doughnut' || type === 'pie', position: 'bottom' } },
                    scales: (type === 'doughnut' || type === 'pie') ? {} : {
                        y: { beginAtZero: true, max: cfg.max || undefined, grid: { drawBorder: false } },
                        x: { grid: { display: false } }
                    },
                    cutout: type === 'doughnut' ? '68%' : undefined
                }
            }));
        });
    }
    renderCharts();
    document.addEventListener('ss:theme', renderCharts);
})();

// Picture chosen for upload: check the size and show it before it is sent.
(function () {
    'use strict';
    document.querySelectorAll('input[type="file"][data-preview]').forEach(input => {
        input.addEventListener('change', () => {
            const image = document.getElementById(input.dataset.preview);
            const file = input.files[0];
            const max = Number(input.dataset.maxBytes);
            input.setCustomValidity(file && max && file.size > max ? 'This picture is larger than ' + Math.round(max / 1024) + ' KB.' : '');
            if (file && !input.reportValidity()) return;
            if (!file || !image) return;
            const reader = new FileReader();
            reader.onload = () => {
                image.src = reader.result;
                image.hidden = false;
                const box = image.closest('[data-preview-box]');
                if (box) box.hidden = false;
                document.querySelectorAll('[data-preview-fallback]').forEach(el => { el.hidden = true; });
            };
            reader.readAsDataURL(file);
        });
    });

    // "Send a new code" is possible again after a minute.
    document.querySelectorAll('[data-countdown]').forEach(button => {
        let left = Number(button.dataset.countdown);
        if (!left) return;
        const label = button.textContent;
        const tick = () => {
            button.disabled = left > 0;
            button.textContent = left > 0 ? label + ' (' + left + ' s)' : label;
            if (left-- > 0) window.setTimeout(tick, 1000);
        };
        tick();
    });
})();

// The subject list shows only subjects of the chosen section's class.
(function () {
    'use strict';
    document.querySelectorAll('select[data-filters]').forEach(parent => {
        const child = document.getElementById(parent.dataset.filters);
        const update = () => {
            const group = parent.selectedOptions[0] ? parent.selectedOptions[0].dataset.group : '';
            Array.from(child.options).forEach(o => { o.hidden = o.disabled = Boolean(o.value) && o.dataset.group !== group; });
            if (child.selectedOptions[0] && child.selectedOptions[0].disabled) child.value = '';
        };
        parent.addEventListener('change', update);
        update();
    });
})();
