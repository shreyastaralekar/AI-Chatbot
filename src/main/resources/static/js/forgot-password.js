(function () {
    const { V, field, alertBox, setLoading, request, passwordMeter } = Auth;

    const alert = alertBox('alert');
    const sections = [...document.querySelectorAll('.step')];
    const bars = [...document.querySelectorAll('#steps li')];
    const state = { identifier: '', challenge: '', resetToken: '' };

    const identifier = field('identifier');
    const answer = field('answer');
    const newPassword = field('newPassword');
    const confirm = field('confirmPassword');
    passwordMeter('newPassword', 'meter', 'meterLabel', 'rules');

    function go(step, focusId) {
        sections.forEach(s => s.classList.toggle('active', Number(s.dataset.step) === step));
        bars.forEach((b, i) => {
            b.className = i + 1 < step ? 'done' : i + 1 === step ? 'current' : '';
        });
        document.getElementById('steps').style.display = step === 4 ? 'none' : 'flex';
        if (focusId) document.getElementById(focusId).focus();
    }

    function submitButton(form) { return form.querySelector('button[type="submit"]'); }

    async function startReset() {
        const res = await request('POST', '/api/auth/forgot/start', { identifier: state.identifier });
        if (res.status === 503) return { ok: false, message: 'Password recovery is disabled. Contact your administrator.' };
        if (res.ok) {
            state.challenge = res.data.challenge;
            document.getElementById('questionText').textContent = res.data.question;
            answer.input.value = '';
            answer.clear();
            return { ok: true };
        }
        return { ok: false, message: (res.data.errors && (res.data.errors.identifier || res.data.errors.answer)) || res.data.message || 'Something went wrong. Please try again.' };
    }

    // ---- Step 1
    document.getElementById('form1').addEventListener('submit', async e => {
        e.preventDefault();
        alert.hide();
        const value = identifier.value().trim();
        if (!identifier.error(value ? '' : 'Enter your username or email.')) return;

        state.identifier = value;
        const btn = submitButton(e.target);
        setLoading(btn, true);
        const result = await startReset();
        setLoading(btn, false);
        if (!result.ok) { identifier.error(result.message); return; }
        go(2, 'answer');
    });
    identifier.input.addEventListener('input', () => identifier.clear());

    // ---- Step 2
    document.getElementById('form2').addEventListener('submit', async e => {
        e.preventDefault();
        alert.hide();
        if (!answer.error(answer.value().trim() ? '' : 'Please enter your answer.')) return;

        const btn = submitButton(e.target);
        setLoading(btn, true);
        const res = await request('POST', '/api/auth/forgot/verify', { challenge: state.challenge, answer: answer.value() });
        setLoading(btn, false);

        if (res.ok) {
            state.resetToken = res.data.resetToken;
            go(3, 'newPassword');
            return;
        }
        const errors = res.data.errors || {};
        if (errors.challenge) {
            go(1, 'identifier');
            alert.show('error', errors.challenge);
            return;
        }
        answer.error(errors.answer || res.data.message || 'Could not verify your answer.');
        answer.input.select();
    });
    answer.input.addEventListener('input', () => answer.clear());

    document.getElementById('otherQuestion').addEventListener('click', async e => {
        e.preventDefault();
        alert.hide();
        const result = await startReset();
        if (!result.ok) alert.show('error', result.message);
    });
    document.getElementById('restart').addEventListener('click', e => {
        e.preventDefault();
        alert.hide();
        state.challenge = state.resetToken = '';
        go(1, 'identifier');
    });

    // ---- Step 3
    document.getElementById('form3').addEventListener('submit', async e => {
        e.preventDefault();
        alert.hide();
        const okPw = newPassword.error(V.password(newPassword.value()));
        const okConfirm = confirm.error(confirm.value() === newPassword.value() && confirm.value() ? '' : 'Passwords do not match.');
        if (!okPw || !okConfirm) return;

        const btn = submitButton(e.target);
        setLoading(btn, true);
        const res = await request('POST', '/api/auth/forgot/reset', {
            resetToken: state.resetToken,
            newPassword: newPassword.value(),
            confirmPassword: confirm.value()
        });
        setLoading(btn, false);

        if (res.ok) { state.resetToken = ''; go(4); return; }
        const errors = res.data.errors || {};
        if (errors.token) { go(1, 'identifier'); alert.show('error', errors.token); return; }
        if (errors.newPassword) newPassword.error(errors.newPassword);
        if (errors.confirmPassword) confirm.error(errors.confirmPassword);
        if (!errors.newPassword && !errors.confirmPassword) alert.show('error', res.data.message || 'Could not reset the password.');
    });
    newPassword.input.addEventListener('input', () => { if (confirm.value()) confirm.error(confirm.value() === newPassword.value() ? '' : 'Passwords do not match.'); });
    confirm.input.addEventListener('input', () => confirm.clear());

    go(1);
})();
