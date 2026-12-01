// ==========================================
// auth.js - session helpers for the chat page
// ==========================================

async function fetchCurrentUser() {
    try {
        const response = await fetch('/api/auth/user', { credentials: 'same-origin' });
        return response.ok ? await response.json() : null;
    } catch (error) {
        return null;
    }
}

async function performLogout() {
    try {
        await fetch('/logout', {
            method: 'POST',
            credentials: 'same-origin',
            headers: { 'X-XSRF-TOKEN': csrfToken() }
        });
    } catch (error) { /* going to the login page anyway */ }
    window.location.href = '/login.html?logout';
}

function setupLogoutButton() {
    const button = document.getElementById('logoutButton');
    if (button) button.addEventListener('click', performLogout);
}

/** Signs the user out after a period of inactivity (the server session also expires after 30 minutes). */
function setupAutoLogout(timeoutSeconds = 1500) {
    let timer;
    function reset() {
        clearTimeout(timer);
        timer = setTimeout(performLogout, timeoutSeconds * 1000);
    }
    ['click', 'keydown', 'mousemove', 'touchstart', 'scroll'].forEach(name =>
        window.addEventListener(name, reset, { capture: true, passive: true }));
    reset();
}
