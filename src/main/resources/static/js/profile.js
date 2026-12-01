(async function () {
    const { V, field, alertBox, setLoading, request, passwordMeter, loadQuestions, questionPicker, csrf } = Auth;

    const alert = alertBox('alert');

    const me = await request('GET', '/api/auth/user');
    if (me.status === 401 || !me.ok) { window.location.href = '/login.html'; return; }

    const info = me.data;
    document.getElementById('username').value = info.username;
    document.getElementById('email').value = info.email;
    document.getElementById('mobile').value = info.mobile || 'Not provided';
    const name = field('name');
    name.input.value = info.name;

    const badge = document.getElementById('qBadge');
    function paintBadge(configured) {
        badge.textContent = configured ? 'Configured' : 'Not set';
        badge.className = 'badge ' + (configured ? 'ok' : 'warn');
    }
    paintBadge(info.hasSecurityQuestions);

    // ---------------------------------------------------- profile + password
    const current = field('currentPassword');
    const pw = field('newPassword');
    const confirm = field('confirmPassword');
    passwordMeter('newPassword', 'meter', 'meterLabel', 'rules', () => ({ username: info.username, email: info.email }));

    document.getElementById('profileForm').addEventListener('submit', async e => {
        e.preventDefault();
        alert.hide();

        const changingPassword = !!(current.value() || pw.value() || confirm.value());
        const checks = [name.error(V.name(name.value()))];
        if (changingPassword) {
            checks.push(current.error(current.value() ? '' : 'Enter your current password.'));
            checks.push(pw.error(V.password(pw.value(), info.username, info.email)));
            checks.push(confirm.error(confirm.value() === pw.value() && confirm.value() ? '' : 'Passwords do not match.'));
        }
        if (checks.includes(false)) return;

        const btn = document.getElementById('saveProfile');
        setLoading(btn, true);
        const res = await request('POST', '/api/auth/profile', {
            name: name.value(),
            currentPassword: current.value(),
            newPassword: pw.value(),
            confirmPassword: confirm.value()
        });
        setLoading(btn, false);

        if (res.ok) {
            alert.show('success', 'Your changes have been saved.');
            current.input.value = pw.input.value = confirm.input.value = '';
            pw.input.dispatchEvent(new Event('input'));
            [current, pw, confirm].forEach(f => f.clear());
            return;
        }
        const errors = res.data.errors || {};
        if (errors.name) name.error(errors.name);
        if (errors.currentPassword) current.error(errors.currentPassword);
        if (errors.newPassword) pw.error(errors.newPassword);
        if (errors.confirmPassword) confirm.error(errors.confirmPassword);
        alert.show('error', res.data.message || 'Could not save your changes.');
    });
    [name, current, pw, confirm].forEach(f => f.input.addEventListener('input', () => f.clear()));

    // ------------------------------------------------------ security questions
    const picker = questionPicker(document.getElementById('questions'), await loadQuestions());
    const qPassword = field('qPassword');
    qPassword.input.addEventListener('input', () => qPassword.clear());

    document.getElementById('questionsForm').addEventListener('submit', async e => {
        e.preventDefault();
        alert.hide();
        const okQuestions = picker.validate();
        const okPassword = qPassword.error(qPassword.value() ? '' : 'Enter your current password to confirm.');
        if (!okQuestions || !okPassword) return;

        const btn = document.getElementById('saveQuestions');
        setLoading(btn, true);
        const res = await request('POST', '/api/auth/profile/security-questions', {
            currentPassword: qPassword.value(),
            securityAnswers: picker.values()
        });
        setLoading(btn, false);

        if (res.ok) {
            alert.show('success', 'Security questions saved.');
            paintBadge(true);
            picker.reset();
            qPassword.input.value = '';
            qPassword.clear();
            return;
        }
        const errors = res.data.errors || {};
        if (errors.currentPassword) qPassword.error(errors.currentPassword);
        picker.showErrors(errors);
        alert.show('error', errors.questions || res.data.message || 'Could not save the security questions.');
    });

    document.getElementById('deleteChats').addEventListener('click', async event => {
        if (!window.confirm('Permanently delete all of your conversations?')) return;
        const button = event.currentTarget;
        button.disabled = true;
        const result = await request('DELETE', '/api/privacy/chats');
        button.disabled = false;
        alert.show(result.ok ? 'success' : 'error',
            result.ok ? 'All conversations deleted.' : 'Could not delete your conversations.');
        window.scrollTo(0, 0);
    });

    // ----------------------------------------------------------------- logout
    document.getElementById('logoutBtn').addEventListener('click', async () => {
        await fetch('/logout', { method: 'POST', credentials: 'same-origin', headers: { 'X-XSRF-TOKEN': csrf() } });
        window.location.href = '/login.html?logout';
    });
})();
