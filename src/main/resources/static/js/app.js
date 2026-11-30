/*
 * CodeLab's small amount of browser JavaScript. Every page works without it; this only makes
 * things nicer: line numbers and Tab in the editor, adding test rows without a page reload,
 * and refreshing the results page when grading finishes.
 *
 * There are no inline scripts in the HTML: the Content-Security-Policy forbids them, which
 * protects students from injected code.
 */
'use strict';

document.addEventListener('DOMContentLoaded', () => {
    initEditors();
    initFileLoaders();
    initTestRows();
    initStatusPolling();
    initConfirmations();
    initCopyButtons();
    initBars();
    initTableFilters();
});

/* ---------- Code editor ---------- */

function initEditors() {
    document.querySelectorAll('[data-editor]').forEach((wrap) => {
        const area = wrap.querySelector('textarea');
        const gutter = wrap.querySelector('.gutter');
        let lastCount = 0;
        let escapePressed = false;

        const renderNumbers = () => {
            const count = area.value.split('\n').length;
            if (count !== lastCount) {
                gutter.textContent = Array.from({length: count}, (_, i) => i + 1).join('\n');
                lastCount = count;
            }
            gutter.scrollTop = area.scrollTop;
        };

        const insert = (text) => {
            // execCommand keeps the browser's undo history working; setRangeText is the fallback.
            if (!document.execCommand || !document.execCommand('insertText', false, text)) {
                area.setRangeText(text, area.selectionStart, area.selectionEnd, 'end');
            }
            renderNumbers();
        };

        area.addEventListener('input', renderNumbers);
        area.addEventListener('scroll', () => { gutter.scrollTop = area.scrollTop; });
        area.addEventListener('keydown', (event) => {
            if (event.key === 'Escape') {
                escapePressed = true; // Esc, then Tab, moves focus out of the editor (keyboard users).
                return;
            }
            if (event.key === 'Tab' && !event.shiftKey && !escapePressed) {
                event.preventDefault();
                insert('    ');
            } else if (event.key === 'Enter' && (event.ctrlKey || event.metaKey)) {
                event.preventDefault();
                const shortcut = wrap.closest('form')?.querySelector('[data-shortcut]');
                if (shortcut) shortcut.click();
            } else if (event.key === 'Enter' && !event.shiftKey) {
                // Keep the indentation of the current line, plus one level after an opening brace.
                const before = area.value.slice(0, area.selectionStart);
                const line = before.slice(before.lastIndexOf('\n') + 1);
                const indent = line.match(/^\s*/)[0] + (line.trimEnd().endsWith('{') ? '    ' : '');
                event.preventDefault();
                insert('\n' + indent);
            }
            if (event.key !== 'Escape') escapePressed = false;
        });
        renderNumbers();
    });
}

/* "Load a .java file" button: reads the file in the browser and puts it in the editor. */
function initFileLoaders() {
    document.querySelectorAll('[data-load-file]').forEach((input) => {
        input.addEventListener('change', () => {
            const file = input.files[0];
            const target = document.getElementById(input.dataset.loadFile);
            if (!file || !target) return;
            if (file.size > 64 * 1024) {
                alert('That file is larger than 64 KB.');
                return;
            }
            file.text().then((text) => {
                target.value = text;
                target.dispatchEvent(new Event('input'));
                target.focus();
            });
            input.value = '';
        });
    });
}

/* ---------- Test rows on the assignment form ---------- */

function initTestRows() {
    const list = document.querySelector('[data-test-list]');
    const template = document.getElementById('test-row-template');
    const addButton = document.querySelector('[data-add-test]');
    if (!list || !template || !addButton) return;

    addButton.addEventListener('click', (event) => {
        event.preventDefault();
        const row = template.content.firstElementChild.cloneNode(true);
        list.appendChild(row);
        renumberTests(list);
        row.querySelector('input[type=text]').focus();
    });

    list.addEventListener('click', (event) => {
        const remove = event.target.closest('[data-remove-test]');
        if (!remove) return;
        event.preventDefault();
        if (list.querySelectorAll('[data-test-row]').length <= 1) {
            alert('An assignment needs at least one test.');
            return;
        }
        remove.closest('[data-test-row]').remove();
        renumberTests(list);
    });
}

/* Spring binds tests[0].name, tests[1].name, ... so the numbers must have no gaps. */
function renumberTests(list) {
    list.querySelectorAll('[data-test-row]').forEach((row, index) => {
        row.querySelector('[data-test-number]').textContent = '#' + (index + 1);
        row.querySelectorAll('[data-field]').forEach((element) => {
            const field = element.dataset.field;
            element.name = field.startsWith('_') ? `_tests[${index}].${field.slice(1)}` : `tests[${index}].${field}`;
            if (!field.startsWith('_')) element.id = `tests${index}.${field}`;
        });
        row.querySelectorAll('label[data-for]').forEach((label) => {
            label.htmlFor = `tests${index}.${label.dataset.for}`;
        });
    });
}

/* ---------- Results page: refresh when grading finishes ---------- */

function initStatusPolling() {
    const element = document.querySelector('[data-poll-status]');
    if (!element) return;
    let delay = 800;
    const check = async () => {
        try {
            const response = await fetch(element.dataset.pollStatus, {headers: {Accept: 'application/json'}});
            if (response.ok) {
                const data = await response.json();
                if (data.finished) {
                    window.location.reload();
                    return;
                }
            }
        } catch (ignored) {
            // A network blip: just try again a little later.
        }
        delay = Math.min(delay * 1.4, 5000);
        setTimeout(check, delay);
    };
    setTimeout(check, delay);
}

/* ---------- Small helpers ---------- */

/* <form data-confirm="Are you sure?"> asks before submitting. */
function initConfirmations() {
    document.querySelectorAll('form[data-confirm]').forEach((form) => {
        form.addEventListener('submit', (event) => {
            if (!window.confirm(form.dataset.confirm)) event.preventDefault();
        });
    });
}

function initCopyButtons() {
    document.querySelectorAll('[data-copy]').forEach((button) => {
        button.hidden = !navigator.clipboard;
        button.addEventListener('click', async () => {
            await navigator.clipboard.writeText(button.dataset.copy);
            const label = button.textContent;
            button.textContent = 'Copied';
            setTimeout(() => { button.textContent = label; }, 1500);
        });
    });
}

/* Bar widths come from data-width, because the security policy blocks inline style attributes. */
function initBars() {
    document.querySelectorAll('[data-width]').forEach((bar) => {
        const width = Math.max(0, Math.min(100, Number(bar.dataset.width) || 0));
        requestAnimationFrame(() => { bar.style.width = width + '%'; });
    });
}

/* <input data-filter-table="id"> hides table rows that do not contain the typed text. */
function initTableFilters() {
    document.querySelectorAll('[data-filter-table]').forEach((input) => {
        const table = document.getElementById(input.dataset.filterTable);
        if (!table) return;
        input.addEventListener('input', () => {
            const query = input.value.trim().toLowerCase();
            table.querySelectorAll('tbody tr').forEach((row) => {
                row.hidden = query !== '' && !row.textContent.toLowerCase().includes(query);
            });
        });
    });
}
