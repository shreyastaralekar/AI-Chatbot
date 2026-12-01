// ==========================================
// script.js - application bootstrap
// ==========================================

// Global state shared by the other scripts
let sessionId = generateSessionId();
let activeSessionId = null;
let lastUserMessage = '';
let activeConversationKey = null;

document.addEventListener('DOMContentLoaded', async () => {

    initializeSpeechStatusEvents();
    initializeUI();
    initializeChatEvents();
    initializeSearch();
    setupLogoutButton();
    setupAutoLogout(1500);

    showWelcome();
    setSendState(false);

    const user = await fetchCurrentUser();
    if (!user) {
        window.location.href = '/login.html';
        return;
    }

    const displayName = user.name || user.username;
    document.getElementById('userName').textContent = displayName;
    document.getElementById('userHandle').textContent = '@' + user.username;
    document.getElementById('userAvatar').textContent = displayName.trim().charAt(0).toUpperCase();

    activeConversationKey = 'mentor.conversation.' + user.username;
    const [sessions] = await Promise.all([loadSessions(), loadModelOptions()]);
    const previous = sessions?.find(item => item.sessionId === sessionStorage.getItem(activeConversationKey));
    if (previous) {
        setChatTitle(previous.title);
        await loadConversation(previous.sessionId);
    }
    document.getElementById('message').focus();
});


async function loadModelOptions() {
    try {
        const response = await apiFetch('/ai/models');
        if (!response.ok) return;
        const { models } = await response.json();
        const picker = document.getElementById('modelSelect');
        models.filter(model => model.available).forEach(model =>
            picker.add(new Option(model.name, model.id)));
    } catch {
        // Auto remains usable when model metadata cannot be loaded.
    }
}
