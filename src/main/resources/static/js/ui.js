// ==========================================
// ui.js - sidebar, theme, composer, voice popover
// ==========================================

// ---------------------------------------------------------------- sidebar (mobile drawer)
function openSidebar() {
    document.getElementById('sidebar').classList.add('show');
    document.getElementById('sidebarOverlay').classList.add('show');
    document.getElementById('sidebarClose').style.display = '';
}

function closeSidebar() {
    document.getElementById('sidebar').classList.remove('show');
    document.getElementById('sidebarOverlay').classList.remove('show');
    document.getElementById('sidebarClose').style.display = 'none';
}

// ---------------------------------------------------------------- new chat
function startNewChat() {
    stopStreaming();
    stopSpeaking();
    sessionId = generateSessionId();
    activeSessionId = null;
    lastUserMessage = '';
    latestTurnId = null;
    if (activeConversationKey) sessionStorage.removeItem(activeConversationKey);
    showWelcome();
    setChatTitle('AI Mentor');
    markActiveSession();
    closeSidebar();
    const input = document.getElementById('message');
    input.value = '';
    autoResizeMessageBox();
    input.focus();
}

// ---------------------------------------------------------------- composer
function autoResizeMessageBox() {
    const input = document.getElementById('message');
    input.style.height = 'auto';
    input.style.height = Math.min(input.scrollHeight, 200) + 'px';
}

// ---------------------------------------------------------------- theme
function paintThemeButton() {
    const button = document.getElementById('themeToggle');
    const dark = document.documentElement.dataset.theme === 'dark';
    button.innerHTML = icon(dark ? 'sun' : 'moon');
    button.title = dark ? 'Switch to light theme' : 'Switch to dark theme';
}

function toggleTheme() {
    const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = next;
    localStorage.setItem('theme', next);
    paintThemeButton();
}

// ---------------------------------------------------------------- voice popover
function setVoicePopup(open) {
    document.getElementById('voicePopup').classList.toggle('show', open);
    document.getElementById('voicePopupOverlay').classList.toggle('show', open);
}

function bindSlider(sliderId, valueId, getter, setter) {
    const slider = document.getElementById(sliderId);
    const label = document.getElementById(valueId);
    slider.value = getter();
    label.textContent = Number(slider.value).toFixed(1);
    slider.addEventListener('input', () => {
        label.textContent = Number(slider.value).toFixed(1);
        setter(slider.value);
    });
}

// ---------------------------------------------------------------- init
function initializeUI() {
    renderStaticIcons();

    // Sidebar
    document.getElementById('menuToggle').addEventListener('click', openSidebar);
    document.getElementById('sidebarClose').addEventListener('click', closeSidebar);
    document.getElementById('sidebarOverlay').addEventListener('click', closeSidebar);
    document.getElementById('newChatButton').addEventListener('click', startNewChat);
    document.getElementById('profileButton').addEventListener('click', () => { window.location.href = '/profile.html'; });

    // Theme
    paintThemeButton();
    document.getElementById('themeToggle').addEventListener('click', toggleTheme);

    // Composer
    document.getElementById('message').addEventListener('input', autoResizeMessageBox);

    // Voice settings
    loadSpeechSettings();

    const autoToggle = document.getElementById('autoSpeakToggle');
    autoToggle.checked = isAutoSpeakEnabled();
    autoToggle.addEventListener('change', () => setAutoSpeak(autoToggle.checked));

    const languageSelect = document.getElementById('languageSelect');
    languageSelect.value = localStorage.getItem('speechLanguage') || getRecognitionLanguage() || 'en-US';
    languageSelect.addEventListener('change', () => {
        setSpeechLanguage(languageSelect.value);
        setRecognitionLanguage(languageSelect.value);
        localStorage.setItem('speechLanguage', languageSelect.value);
    });

    document.getElementById('voiceSelect').addEventListener('change', event => setVoice(event.target.value));
    bindSlider('rateSlider', 'rateValue', getSpeechRate, setSpeechRate);
    bindSlider('pitchSlider', 'pitchValue', getSpeechPitch, setSpeechPitch);
    bindSlider('volumeSlider', 'volumeValue', getSpeechVolume, setSpeechVolume);

    document.getElementById('voiceSettingsBtn').addEventListener('click', event => {
        event.stopPropagation();
        setVoicePopup(!document.getElementById('voicePopup').classList.contains('show'));
    });
    document.getElementById('voicePopupOverlay').addEventListener('click', () => setVoicePopup(false));

    // Microphone
    const micButton = document.getElementById('micButton');
    micButton.addEventListener('click', () => {
        if (!isSpeechRecognitionSupported()) {
            showToast('Speech recognition is not supported in this browser.');
            return;
        }
        if (micButton.classList.contains('listening')) {
            stopListening();
            micButton.classList.remove('listening');
            micButton.innerHTML = '🎤';
        } else {
            startListening();
            micButton.classList.add('listening');
            micButton.innerHTML = '🔴';
        }
    });
    initializeSpeechRecognition();

    // Global dismissal
    document.addEventListener('click', closeMenus);
    document.addEventListener('keydown', event => {
        if (event.key === 'Escape') {
            closeMenus();
            setVoicePopup(false);
            closeSidebar();
        }
    });
    window.addEventListener('resize', closeMenus);
    document.getElementById('session-list').addEventListener('scroll', closeMenus);
}
