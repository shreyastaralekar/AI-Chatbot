(async function () {
    const { V, field, alertBox, setLoading, request, passwordMeter, loadQuestions, questionPicker } = Auth;

    const alert = alertBox('alert');
    const form = document.getElementById('signupForm');
    const submitBtn = document.getElementById('submitBtn');
    const countryCode = document.getElementById('countryCode');

    const f = {
        name: field('name'),
        username: field('username'),
        email: field('email'),
        mobile: field('mobile'),
        password: field('password'),
        confirm: field('confirmPassword')
    };
    const questionsField = field_noInput(document.getElementById('questionsField'));
    function field_noInput(root) {
        const el = root.querySelector('.error');
        return { error(msg) { root.classList.toggle('invalid', !!msg); el.textContent = msg || ''; } };
    }

    const context = () => ({ username: f.username.value().trim().toLowerCase(), email: f.email.value().trim().toLowerCase() });
    const meter = passwordMeter('password', 'meter', 'meterLabel', 'rules', context);
    const picker = questionPicker(document.getElementById('questions'), await loadQuestions());

    // ------------------------------------------------------------ validators
    const check = {
        name: () => f.name.error(V.name(f.name.value())),
        email: () => f.email.error(V.email(f.email.value())),
        mobile: () => f.mobile.error(V.mobile(countryCode.value, f.mobile.value())),
        password: () => f.password.error(V.password(f.password.value(), ...Object.values(context()))),
        confirm: () => f.confirm.error(
            !f.confirm.value() ? 'Please confirm your password.'
                : f.confirm.value() !== f.password.value() ? 'Passwords do not match.' : '')
    };

    // Live-validate: on blur always, on typing only once a field is already showing an error.
    const wires = { name: 'name', email: 'email', mobile: 'mobile', password: 'password', confirm: 'confirm' };
    Object.entries(wires).forEach(([key, checkName]) => {
        const input = f[key].input;
        input.addEventListener('blur', () => { if (input.value) check[checkName](); });
        input.addEventListener('input', () => {
            if (input.closest('.field').classList.contains('invalid')) check[checkName]();
        });
    });
    countryCode.addEventListener('change', () => { if (f.mobile.value()) check.mobile(); });
    f.password.input.addEventListener('input', () => {
        if (f.confirm.value()) check.confirm();
    });
    f.mobile.input.addEventListener('input', () => { f.mobile.input.value = f.mobile.input.value.replace(/[^\d\s\-]/g, ''); });

    // ------------------------------------------------- username availability
    let seq = 0;
    let availability = null;          // { value, ok }
    let timer = null;

    async function checkUsername() {
        const value = f.username.value().trim().toLowerCase();
        const message = V.username(value);
        if (message) { availability = null; return f.username.error(message); }

        const mine = ++seq;
        const res = await request('GET', '/api/auth/username-available?username=' + encodeURIComponent(value));
        if (mine !== seq) return availability ? availability.ok : false;   // a newer check superseded this one

        if (res.ok && res.data.available) {
            availability = { value, ok: true };
            f.username.ok('✓ ' + res.data.message);
            return true;
        }
        availability = { value, ok: false };
        f.username.error(res.data.message || 'Could not check the username right now.');
        return false;
    }

    f.username.input.addEventListener('input', () => {
        f.username.input.value = f.username.input.value.toLowerCase().replace(/\s/g, '');
        availability = null;
        f.username.clear();
        clearTimeout(timer);
        if (f.username.value().length >= 3) timer = setTimeout(checkUsername, 450);
    });
    f.username.input.addEventListener('blur', () => {
        clearTimeout(timer);
        if (f.username.value()) checkUsername();
    });

    // ----------------------------------------------------------------- submit
    form.addEventListener('submit', async event => {
        event.preventDefault();
        alert.hide();

        const results = [check.name(), check.email(), check.mobile(), check.password(), check.confirm(), picker.validate()];
        const usernameOk = (availability && availability.value === f.username.value().trim().toLowerCase())
            ? availability.ok : await checkUsername();
        if (!usernameOk || results.includes(false)) {
            const firstBad = document.querySelector('.field.invalid input, .field.invalid select');
            if (firstBad) firstBad.focus();
            return;
        }

        const payload = {
            name: f.name.value(),
            email: f.email.value(),
            username: f.username.value(),
            mobile: countryCode.value + f.mobile.value().replace(/[\s\-]/g, ''),
            password: f.password.value(),
            confirmPassword: f.confirm.value(),
            securityAnswers: picker.values()
        };

        setLoading(submitBtn, true);
        const res = await request('POST', '/api/auth/signup', payload);
        setLoading(submitBtn, false);

        if (res.ok) {
            window.location.href = '/login.html?registered';
            return;
        }

        const errors = res.data.errors || {};
        if (errors.name) f.name.error(errors.name);
        if (errors.email) f.email.error(errors.email);
        if (errors.username) f.username.error(errors.username);
        if (errors.mobile) f.mobile.error(errors.mobile);
        if (errors.password) f.password.error(errors.password);
        if (errors.confirmPassword) f.confirm.error(errors.confirmPassword);
        if (errors.questions) questionsField.error(errors.questions);
        picker.showErrors(errors);
        alert.show('error', res.status === 403
            ? 'Your session expired. Please refresh the page and try again.'
            : (res.data.message || 'Could not create your account. Please try again.'));
        const firstBad = document.querySelector('.field.invalid input, .field.invalid select');
        if (firstBad) firstBad.focus();
    });
})();
