/* ==========================================================
   auth-common.js
   Shared helpers for login / signup / forgot-password / profile pages.
   The validation rules mirror AuthValidator.java - the server is still
   the source of truth, this only gives instant feedback.
========================================================== */

// Apply the saved (or system) theme before the page paints.
(function () {
    const saved = localStorage.getItem('theme');
    const dark = saved ? saved === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches;
    document.documentElement.dataset.theme = dark ? 'dark' : 'light';
})();

const Auth = (() => {

    // ---------------------------------------------------------------- HTTP
    function csrf() {
        const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
        return match ? decodeURIComponent(match[1]) : '';
    }

    async function request(method, url, body) {
        const headers = { 'Accept': 'application/json' };
        if (body !== undefined) headers['Content-Type'] = 'application/json';
        if (method !== 'GET') headers['X-XSRF-TOKEN'] = csrf();
        try {
            const res = await fetch(url, {
                method, headers, credentials: 'same-origin',
                body: body === undefined ? undefined : JSON.stringify(body)
            });
            let data = {};
            try { data = await res.json(); } catch (e) { /* empty body */ }
            return { ok: res.ok, status: res.status, data };
        } catch (e) {
            return { ok: false, status: 0, data: { message: 'Network error. Please check your connection and try again.' } };
        }
    }

    // ---------------------------------------------------------- Validators
    const V = {
        name(raw) {
            const v = raw.trim().replace(/\s+/g, ' ');
            if (!v) return 'Full name is required.';
            if (v.length < 2) return 'Full name must be at least 2 characters.';
            if (v.length > 60) return 'Full name must be at most 60 characters.';
            if (!/^\p{L}[\p{L}\p{M}'’.\- ]*$/u.test(v)) return 'Use letters only (spaces, apostrophes, hyphens and dots are allowed).';
            return '';
        },
        email(raw) {
            const v = raw.trim().toLowerCase();
            if (!v) return 'Email address is required.';
            if (v.length > 150) return 'Email address is too long.';
            const re = /^[a-z0-9](?:[a-z0-9._%+\-]{0,62}[a-z0-9])?@(?:[a-z0-9](?:[a-z0-9\-]{0,61}[a-z0-9])?\.)+[a-z]{2,24}$/;
            if (v.includes('..') || !re.test(v)) return 'Enter a valid email address, for example name@example.com.';
            return '';
        },
        username(raw) {
            const v = raw.trim().toLowerCase();
            if (!v) return 'Username is required.';
            if (v.length < 3) return 'Username must be at least 3 characters.';
            if (v.length > 39) return 'Username must be at most 39 characters.';
            if (v.startsWith('-') || v.endsWith('-')) return 'Username cannot start or end with a hyphen.';
            if (v.includes('--')) return 'Username cannot contain consecutive hyphens.';
            if (!/^[a-z0-9-]+$/.test(v)) return 'Use only letters, numbers and single hyphens.';
            return '';
        },
        mobile(countryCode, rawNumber) {
            const digits = rawNumber.replace(/[\s\-().]/g, '');
            if (!digits) return 'Mobile number is required.';
            if (!/^\d+$/.test(digits)) return 'Mobile number can contain digits only.';
            if (countryCode === '+91') {
                if (!/^[6-9]\d{9}$/.test(digits)) return 'Indian mobile numbers have 10 digits and start with 6, 7, 8 or 9.';
                return '';
            }
            if (!/^\+[1-9]\d{7,14}$/.test(countryCode + digits)) return 'Enter a valid mobile number for the selected country.';
            return '';
        },
        passwordRules(pw, username = '', email = '') {
            const lower = pw.toLowerCase();
            const local = email.includes('@') ? email.split('@')[0].toLowerCase() : '';
            return [
                { id: 'len', label: '8-64 characters', ok: pw.length >= 8 && pw.length <= 64 },
                { id: 'upper', label: 'Uppercase letter', ok: /\p{Lu}/u.test(pw) },
                { id: 'lower', label: 'Lowercase letter', ok: /\p{Ll}/u.test(pw) },
                { id: 'digit', label: 'Number', ok: /\d/.test(pw) },
                { id: 'special', label: 'Special character', ok: /[^\p{L}\p{N}\s]/u.test(pw) },
                { id: 'clean', label: 'No spaces, username or email name',
                    ok: pw.length > 0 && !/\s/.test(pw)
                        && !(username.length >= 3 && lower.includes(username.toLowerCase()))
                        && !(local.length >= 4 && lower.includes(local)) }
            ];
        },
        password(pw, username = '', email = '') {
            if (!pw) return 'Password is required.';
            const failed = V.passwordRules(pw, username, email).find(r => !r.ok);
            if (failed) return 'Password needs: ' + failed.label.toLowerCase() + '.';
            return '';
        },
        answer(raw) {
            const v = raw.toLowerCase().replace(/[^\p{L}\p{N}\s]/gu, '').trim().replace(/\s+/g, ' ');
            if (!v) return 'Answer is required.';
            if (v.length < 3) return 'Answer must be at least 3 characters.';
            if (v.length > 60) return 'Answer must be at most 60 characters.';
            return '';
        }
    };

    // ------------------------------------------------------------ Field UI
    function field(id) {
        const input = document.getElementById(id);
        const root = input.closest('.field');
        const errorEl = root.querySelector('.error');
        const okEl = root.querySelector('.ok-text');
        return {
            input,
            value: () => input.value,
            error(message) {
                root.classList.remove('valid');
                root.classList.toggle('invalid', !!message);
                if (errorEl) errorEl.textContent = message || '';
                input.setAttribute('aria-invalid', message ? 'true' : 'false');
                return !message;
            },
            ok(message) {
                root.classList.remove('invalid');
                root.classList.add('valid');
                if (okEl && message) okEl.textContent = message;
            },
            clear() {
                root.classList.remove('invalid', 'valid');
                input.removeAttribute('aria-invalid');
            }
        };
    }

    function alertBox(id) {
        const el = document.getElementById(id);
        return {
            show(type, text) {
                el.className = 'alert show ' + type;
                el.textContent = text;
                el.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
            },
            hide() { el.className = 'alert'; el.textContent = ''; }
        };
    }

    function setLoading(button, loading) {
        button.disabled = loading;
        button.classList.toggle('loading', loading);
    }

    function wirePasswordToggles() {
        document.querySelectorAll('[data-toggle-password]').forEach(btn => {
            btn.addEventListener('click', () => {
                const input = document.getElementById(btn.dataset.togglePassword);
                const show = input.type === 'password';
                input.type = show ? 'text' : 'password';
                btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
                btn.style.color = show ? 'var(--accent)' : '';
            });
        });
    }

    /** Strength bar + rule checklist. Returns an object with update(). */
    function passwordMeter(inputId, meterId, labelId, rulesId, context = () => ({})) {
        const input = document.getElementById(inputId);
        const meter = document.getElementById(meterId);
        const label = document.getElementById(labelId);
        const rulesEl = document.getElementById(rulesId);
        const names = ['', 'Weak', 'Fair', 'Good', 'Strong'];
        function update() {
            const { username = '', email = '' } = context();
            const rules = V.passwordRules(input.value, username, email);
            const passed = rules.filter(r => r.ok).length;
            let level = 0;
            if (input.value) level = passed <= 2 ? 1 : passed <= 4 ? 2 : passed === 5 ? 3 : 4;
            if (input.value.length >= 12 && passed === rules.length) level = 4;
            if (level === 4 && input.value.length < 10) level = 3;
            meter.dataset.level = String(level);
            label.textContent = input.value ? 'Strength: ' + names[level] : '';
            rulesEl.innerHTML = '';
            rules.forEach(r => {
                const li = document.createElement('li');
                li.textContent = r.label;
                if (r.ok) li.className = 'ok';
                rulesEl.appendChild(li);
            });
        }
        input.addEventListener('input', update);
        update();
        return { update };
    }

    // ------------------------------------------------- Security questions
    async function loadQuestions() {
        const res = await request('GET', '/api/auth/security-questions');
        return res.ok && Array.isArray(res.data) ? res.data : [];
    }

    /** Builds three question/answer rows. Each question can only be picked once. */
    function questionPicker(container, questions) {
        container.innerHTML = '';
        const rows = [];
        for (let i = 1; i <= 3; i++) {
            const wrap = document.createElement('div');
            wrap.className = 'qa';
            wrap.innerHTML = `
                <p class="qa-title">Question ${i}</p>
                <div class="field">
                    <label for="question${i}" class="visually-hidden">Security question ${i}</label>
                    <select id="question${i}"></select>
                    <p class="error"></p>
                </div>
                <div class="field">
                    <label for="answer${i}" class="visually-hidden">Answer ${i}</label>
                    <input id="answer${i}" type="text" maxlength="60" autocomplete="off" placeholder="Your answer">
                    <p class="error"></p>
                </div>`;
            container.appendChild(wrap);
            rows.push({
                select: wrap.querySelector('select'),
                q: field('question' + i),
                a: field('answer' + i)
            });
        }
        const placeholder = '<option value="" disabled selected>Choose a question…</option>';
        rows.forEach(r => {
            r.select.innerHTML = placeholder + questions.map(q => `<option value="${q.key}">${q.text}</option>`).join('');
        });
        function refresh() {
            const chosen = rows.map(r => r.select.value);
            rows.forEach((r, idx) => {
                [...r.select.options].forEach(opt => {
                    if (!opt.value) return;
                    opt.disabled = chosen.some((c, j) => j !== idx && c === opt.value);
                });
            });
        }
        rows.forEach(r => {
            r.select.addEventListener('change', () => { refresh(); r.q.error(''); });
            r.a.input.addEventListener('input', () => { if (r.a.input.closest('.field').classList.contains('invalid')) r.a.error(V.answer(r.a.input.value)); });
            r.a.input.addEventListener('blur', () => { if (r.a.input.value) r.a.error(V.answer(r.a.input.value)); });
        });
        return {
            validate() {
                let ok = true;
                rows.forEach(r => {
                    if (!r.select.value) { r.q.error('Choose a question.'); ok = false; } else r.q.error('');
                    const msg = V.answer(r.a.input.value);
                    if (msg) { r.a.error(msg); ok = false; } else r.a.error('');
                });
                return ok;
            },
            values() {
                return rows.map(r => ({ questionKey: r.select.value, answer: r.a.input.value }));
            },
            showErrors(errors) {
                rows.forEach((r, idx) => {
                    const n = idx + 1;
                    if (errors['question' + n]) r.q.error(errors['question' + n]);
                    if (errors['answer' + n]) r.a.error(errors['answer' + n]);
                });
            },
            reset() { rows.forEach(r => { r.select.selectedIndex = 0; r.a.input.value = ''; r.q.clear(); r.a.clear(); }); refresh(); }
        };
    }

    function wireThemeButton() {
        const btn = document.getElementById('themeBtn');
        if (!btn) return;
        const paint = () => { btn.textContent = document.documentElement.dataset.theme === 'dark' ? '☀️' : '🌙'; };
        btn.addEventListener('click', () => {
            const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
            document.documentElement.dataset.theme = next;
            localStorage.setItem('theme', next);
            paint();
        });
        paint();
    }

    document.addEventListener('DOMContentLoaded', () => { wirePasswordToggles(); wireThemeButton(); });

    return { csrf, request, V, field, alertBox, setLoading, passwordMeter, loadQuestions, questionPicker };
})();
