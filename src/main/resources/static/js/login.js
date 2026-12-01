(function () {
    const { field, alertBox, setLoading, csrf } = Auth;
    const alert = alertBox('alert');
    const form = document.getElementById('loginForm');
    const user = field('username');
    const pass = field('password');

    const messages = {
        error: ['error', 'Incorrect username/email or password. Please try again.'],
        locked: ['error', 'Too many failed attempts. This account is locked for 15 minutes.'],
        registered: ['success', 'Account created successfully. Please sign in.'],
        reset: ['success', 'Password updated. Sign in with your new password.'],
        logout: ['info', 'You have been signed out.']
    };
    const params = new URLSearchParams(window.location.search);
    for (const key of Object.keys(messages)) {
        if (params.has(key)) {
            alert.show(...messages[key]);
            history.replaceState(null, '', window.location.pathname);   // keep the URL clean on refresh
            break;
        }
    }

    user.input.addEventListener('input', () => user.clear());
    pass.input.addEventListener('input', () => pass.clear());

    form.addEventListener('submit', event => {
        const okUser = user.error(user.value().trim() ? '' : 'Enter your username or email.');
        const okPass = pass.error(pass.value() ? '' : 'Enter your password.');
        if (!okUser || !okPass) {
            event.preventDefault();
            (okUser ? pass : user).input.focus();
            return;
        }
        document.getElementById('csrf').value = csrf();
        setLoading(document.getElementById('submitBtn'), true);
    });

    // Back/forward cache can restore the page with the button still disabled.
    window.addEventListener('pageshow', () => setLoading(document.getElementById('submitBtn'), false));
})();
