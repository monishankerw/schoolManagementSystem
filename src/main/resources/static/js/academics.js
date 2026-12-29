/*
 * Classes, sections and subjects pages. Add/edit open in a Bootstrap modal and are saved through the REST API
 * (/api/academics/...) with fetch; validation errors appear next to the fields; tables refresh without reloading.
 * All server text is inserted with textContent (never innerHTML), so names cannot inject markup.
 */
(function () {
    'use strict';
    const SS = window.SS;
    const page = document.getElementById('academicsPage');
    if (!page || !SS || !SS.api) return;
    const canEdit = page.dataset.canEdit === 'true';
    const ctx = document.querySelector('meta[name="ctx"]')?.content || '';

    // ---------- small DOM helpers ----------
    function el(tag, opts, children) {
        const e = document.createElement(tag);
        if (opts) {
            if (opts.cls) e.className = opts.cls;
            if (opts.text !== undefined && opts.text !== null) e.textContent = opts.text;
            if (opts.attrs) Object.entries(opts.attrs).forEach(([k, v]) => e.setAttribute(k, v));
        }
        (children || []).forEach(c => c && e.appendChild(c));
        return e;
    }
    function icon(name) { return el('i', { cls: 'bi ' + name }); }
    function actionButtons(kind, id, label) {
        if (!canEdit) return el('td');
        return el('td', { cls: 'text-end text-nowrap' }, [
            el('button', { cls: 'btn btn-sm btn-light', attrs: { type: 'button', 'data-edit': kind, 'data-id': id, title: 'Edit ' + label } }, [icon('bi-pencil')]),
            el('button', { cls: 'btn btn-sm btn-light text-danger ms-1', attrs: { type: 'button', 'data-delete': kind, 'data-id': id, 'data-label': label, title: 'Delete ' + label } }, [icon('bi-trash')])
        ]);
    }
    function emptyRow(tbody, cols, message) {
        tbody.replaceChildren(el('tr', null, [el('td', { cls: 'ss-empty', text: message, attrs: { colspan: cols } })]));
    }
    function fillSelect(select, items, valueKey, labelKey, placeholder) {
        const keep = select.value;
        select.replaceChildren(el('option', { text: placeholder, attrs: { value: '' } }));
        items.forEach(i => select.appendChild(el('option', { text: i[labelKey], attrs: { value: i[valueKey] } })));
        select.value = keep;
    }

    // ---------- generic modal form: create (POST) or edit (PUT) ----------
    function setupModalForm(modalId, opts) {
        const modalEl = document.getElementById(modalId);
        if (!modalEl) return null;
        const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
        const form = modalEl.querySelector('form');
        const title = modalEl.querySelector('.modal-title');
        const submit = form.querySelector('button[type="submit"]');
        let editingId = null;

        modalEl.addEventListener('shown.bs.modal', () => {
            const first = form.querySelector('input:not([type=hidden]), select');
            if (first) first.focus();
        });

        form.addEventListener('submit', async e => {
            e.preventDefault();
            SS.formErrors(form, null);
            submit.disabled = true;
            try {
                const data = SS.formData(form);
                const saved = editingId
                    ? await SS.api('PUT', opts.url + '/' + editingId, data)
                    : await SS.api('POST', opts.url, data);
                modal.hide();
                SS.toast(opts.noun + ' "' + (saved.displayName || saved.name) + '" ' + (editingId ? 'updated.' : 'created.'));
                await opts.onSaved();
            } catch (err) {
                SS.formErrors(form, err);
            } finally {
                submit.disabled = false;
            }
        });

        return {
            create(defaults) {
                editingId = null;
                form.reset();
                SS.formErrors(form, null);
                Object.entries(Object.assign({}, opts.defaults || {}, defaults || {})).forEach(([k, v]) => {
                    const input = form.querySelector('[name="' + k + '"]');
                    if (input) input.value = v;
                });
                title.textContent = 'Add ' + opts.noun.toLowerCase();
                modal.show();
            },
            async edit(id) {
                try {
                    const item = await SS.api('GET', opts.url + '/' + id);
                    editingId = id;
                    form.reset();
                    SS.formErrors(form, null);
                    form.querySelectorAll('[name]').forEach(input => {
                        const v = item[input.name];
                        input.value = v === null || v === undefined ? '' : v;
                    });
                    title.textContent = 'Edit ' + opts.noun.toLowerCase();
                    modal.show();
                } catch (err) {
                    SS.toast(err.message, 'error');
                }
            }
        };
    }

    async function confirmDelete(url, label, noun, refresh) {
        const ok = await SS.confirm('Delete ' + noun.toLowerCase() + ' "' + label + '"? This cannot be undone.');
        if (!ok) return;
        try {
            await SS.api('DELETE', url);
            SS.toast(noun + ' "' + label + '" deleted.');
            await refresh();
        } catch (err) {
            SS.toast(err.message, 'error');
        }
    }

    // =====================================================================
    // Classes & sections page
    // =====================================================================
    const classRows = document.getElementById('classRows');
    const sectionRows = document.getElementById('sectionRows');
    if (classRows && sectionRows) {
        // The words of this place: class/section, or course/batch.
        const words = document.getElementById('academicsPage').dataset;
        const sectionClassSelect = document.querySelector('#sectionModal select[name="classId"]');

        async function loadClasses() {
            try {
                const classes = await SS.api('GET', '/api/academics/classes');
                if (classes.length === 0) emptyRow(classRows, 4, 'No ' + words.units.toLowerCase() + ' yet.');
                else classRows.replaceChildren(...classes.map(c => el('tr', null, [
                    el('td', { text: c.numericLevel }),
                    el('td', { cls: 'fw-semibold', text: c.name }),
                    el('td', { cls: 'text-secondary', text: c.description || '' }),
                    actionButtons('class', c.id, c.name)
                ])));
                if (sectionClassSelect) fillSelect(sectionClassSelect, classes, 'id', 'name', 'Select');
            } catch (err) {
                emptyRow(classRows, 4, err.message);
            }
        }

        async function loadSections() {
            try {
                const sections = await SS.api('GET', '/api/academics/sections');
                if (sections.length === 0) emptyRow(sectionRows, 5, 'No ' + words.sections.toLowerCase() + ' yet.');
                else sectionRows.replaceChildren(...sections.map(s => el('tr', null, [
                    el('td', { cls: 'fw-semibold' }, [el('a', { cls: 'text-decoration-none', text: s.displayName,
                        attrs: { href: ctx + '/students?classId=' + s.classId + '&sectionId=' + s.id } })]),
                    el('td', { text: s.classTeacherName || '-' }),
                    el('td', { text: s.roomNo || '' }),
                    el('td', { text: s.capacity }),
                    actionButtons('section', s.id, s.displayName)
                ])));
            } catch (err) {
                emptyRow(sectionRows, 5, err.message);
            }
        }

        const classForm = setupModalForm('classModal', {
            url: '/api/academics/classes', noun: words.unit,
            onSaved: async () => { await loadClasses(); await loadSections(); }
        });
        const sectionForm = setupModalForm('sectionModal', {
            url: '/api/academics/sections', noun: words.section, defaults: { capacity: 40 },
            onSaved: loadSections
        });

        document.addEventListener('click', e => {
            const open = e.target.closest('[data-open-form]');
            if (open) {
                (open.dataset.openForm === 'class' ? classForm : sectionForm).create();
                return;
            }
            const edit = e.target.closest('[data-edit]');
            if (edit) {
                (edit.dataset.edit === 'class' ? classForm : sectionForm).edit(edit.dataset.id);
                return;
            }
            const del = e.target.closest('[data-delete]');
            if (del) {
                const isClass = del.dataset.delete === 'class';
                confirmDelete('/api/academics/' + (isClass ? 'classes/' : 'sections/') + del.dataset.id, del.dataset.label,
                    isClass ? words.unit : words.section, isClass ? loadClasses : loadSections);
            }
        });

        loadClasses();
        loadSections();
    }

    // =====================================================================
    // Subjects page
    // =====================================================================
    const subjectRows = document.getElementById('subjectRows');
    if (subjectRows) {
        const filter = document.getElementById('subjectClassFilter');

        async function loadSubjects() {
            const classId = filter.value;
            const url = '/api/academics/subjects' + (classId ? '?classId=' + encodeURIComponent(classId) : '');
            try {
                const subjects = await SS.api('GET', url);
                if (subjects.length === 0) emptyRow(subjectRows, 6, 'No subjects.');
                else subjectRows.replaceChildren(...subjects.map(s => el('tr', null, [
                    el('td', { text: s.className }),
                    el('td', null, [el('span', { cls: 'badge text-bg-light border', text: s.code })]),
                    el('td', { cls: 'fw-semibold', text: s.name }),
                    el('td', { text: Number(s.maxMarks) }),
                    el('td', { text: Number(s.passMarks) }),
                    actionButtons('subject', s.id, s.name)
                ])));
            } catch (err) {
                emptyRow(subjectRows, 6, err.message);
            }
            const params = new URLSearchParams(window.location.search);
            if (classId) params.set('classId', classId); else params.delete('classId');
            history.replaceState(null, '', window.location.pathname + (params.toString() ? '?' + params : ''));
        }

        const subjectForm = setupModalForm('subjectModal', {
            url: '/api/academics/subjects', noun: 'Subject', defaults: { maxMarks: 100, passMarks: 33 },
            onSaved: loadSubjects
        });

        filter.addEventListener('change', loadSubjects);
        document.addEventListener('click', e => {
            if (e.target.closest('[data-open-form="subject"]')) {
                subjectForm.create({ classId: filter.value || '' });
                return;
            }
            const edit = e.target.closest('[data-edit="subject"]');
            if (edit) { subjectForm.edit(edit.dataset.id); return; }
            const del = e.target.closest('[data-delete="subject"]');
            if (del) confirmDelete('/api/academics/subjects/' + del.dataset.id, del.dataset.label, 'Subject', loadSubjects);
        });
        loadSubjects();
    }
})();
