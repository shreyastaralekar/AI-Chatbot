// ==========================================
// messages.js - message rendering
// ==========================================

const chatBoxEl = () => document.getElementById('chat-box');

function isNearBottom() {
    const box = chatBoxEl();
    return box.scrollHeight - box.scrollTop - box.clientHeight < 140;
}

function scrollToBottom() {
    const box = chatBoxEl();
    box.scrollTop = box.scrollHeight;
}

// ---------------------------------------------------------------- welcome / empty state
function clearWelcome() {
    const welcome = chatBoxEl().querySelector('.welcome');
    if (welcome) welcome.remove();
}

function showWelcome() {
    const box = chatBoxEl();
    box.innerHTML = `
        <section class="welcome">
            <div class="brand-mark">AI</div>
            <h1>How can I help you today?</h1>
            <p>Ask about Java, Spring Boot, AI/ML, data structures or interview preparation.</p>
            <div class="chip-grid">
                <button type="button" class="chip" data-prompt="How does dependency injection work in Spring Boot? Explain with a small example.">
                    <strong>Explain a concept</strong><span>Dependency injection in Spring Boot</span>
                </button>
                <button type="button" class="chip" data-prompt="Why do I get a NullPointerException in Java and how do I debug and fix it?">
                    <strong>Debug my code</strong><span>Understand and fix a NullPointerException</span>
                </button>
                <button type="button" class="chip" data-prompt="Explain gradient descent with a simple numeric example.">
                    <strong>Learn AI / ML</strong><span>Gradient descent, step by step</span>
                </button>
                <button type="button" class="chip" data-prompt="Give me 5 common Java interview questions with concise answers.">
                    <strong>Prepare for interviews</strong><span>Java questions with answers</span>
                </button>
            </div>
        </section>`;
    box.querySelectorAll('.chip').forEach(chip =>
        chip.addEventListener('click', () => sendMessage(chip.dataset.prompt)));
}

// ---------------------------------------------------------------- message builders
function buildAIShell() {
    const wrapper = document.createElement('div');
    wrapper.className = 'ai-message';

    const avatar = document.createElement('div');
    avatar.className = 'avatar';
    avatar.textContent = 'AI';

    const body = document.createElement('div');
    body.className = 'msg-body';

    const content = document.createElement('div');
    content.className = 'message-content';

    body.appendChild(content);
    wrapper.append(avatar, body);
    return { wrapper, body, content };
}

function addMessage(text, sender) {
    clearWelcome();
    const box = chatBoxEl();

    if (sender === 'user') {
        const wrapper = document.createElement('div');
        wrapper.className = 'user-message';
        const content = document.createElement('div');
        content.className = 'message-content';
        content.textContent = text;           // never HTML
        wrapper.appendChild(content);
        box.appendChild(wrapper);
        scrollToBottom();
        return wrapper;
    }

    const shell = buildAIShell();
    shell.content.innerHTML = renderMarkdown(text);
    enhanceCodeBlocks(shell.content);
    addAIToolbar(shell.wrapper, shell.body, shell.content);
    box.appendChild(shell.wrapper);
    scrollToBottom();
    return shell.wrapper;
}

// ---------------------------------------------------------------- streaming message
function createStreamingMessage() {
    clearWelcome();
    const shell = buildAIShell();
    shell.content.innerHTML = '<div class="thinking-dots" aria-label="AI is thinking"><span></span><span></span><span></span></div>';
    chatBoxEl().appendChild(shell.wrapper);
    scrollToBottom();
    return shell;
}

function updateStreamingMessage(content, text) {
    const stick = isNearBottom();
    content.innerHTML = renderMarkdown(text);

    const cursor = document.createElement('span');
    cursor.className = 'typing-cursor';
    const last = content.lastElementChild;
    const host = last && !['PRE', 'TABLE', 'UL', 'OL'].includes(last.tagName) ? last : content;
    host.appendChild(cursor);

    if (stick) scrollToBottom();
}

function finalizeStreamingMessage(shell, text) {
    shell.content.innerHTML = renderMarkdown(text);
    enhanceCodeBlocks(shell.content);
    addAIToolbar(shell.wrapper, shell.body, shell.content);
}

// ---------------------------------------------------------------- AI toolbar
let speakingWrapper = null;

function addAIToolbar(wrapper, body, content) {
    // Only the newest answer can be regenerated.
    document.querySelectorAll('.regen-btn').forEach(button => button.remove());

    const toolbar = document.createElement('div');
    toolbar.className = 'ai-toolbar';
    toolbar.innerHTML = `
        <button type="button" class="tool-btn copy-btn" title="Copy" aria-label="Copy response">${icon('copy')}</button>
        <button type="button" class="tool-btn speak-btn" title="Read aloud" aria-label="Read aloud">${icon('speaker')}</button>
        <button type="button" class="tool-btn pause-btn" title="Pause" aria-label="Pause reading">${icon('pause')}</button>
        <button type="button" class="tool-btn regen-btn" title="Regenerate" aria-label="Regenerate response">${icon('refresh')}</button>
        <button type="button" class="tool-btn like-btn" title="Good response" aria-label="Good response">${icon('thumbUp')}</button>
        <button type="button" class="tool-btn dislike-btn" title="Bad response" aria-label="Bad response">${icon('thumbDown')}</button>`;

    const status = document.createElement('div');
    status.className = 'speech-status';
    status.textContent = 'Speaking…';

    body.append(toolbar, status);

    const copyBtn = toolbar.querySelector('.copy-btn');
    copyBtn.addEventListener('click', async () => {
        const ok = await copyToClipboard(content.innerText);
        copyBtn.innerHTML = icon(ok ? 'check' : 'x');
        copyBtn.classList.toggle('copied', ok);
        setTimeout(() => { copyBtn.innerHTML = icon('copy'); copyBtn.classList.remove('copied'); }, 1600);
    });

    const speakBtn = toolbar.querySelector('.speak-btn');
    const pauseBtn = toolbar.querySelector('.pause-btn');

    speakBtn.addEventListener('click', () => {
        if (!isSpeechSupported()) { showToast('Speech is not supported in this browser.'); return; }
        if (wrapper.classList.contains('is-speaking')) { stopSpeaking(); return; }
        stopSpeaking();
        speakingWrapper = wrapper;
        wrapper.classList.add('is-speaking');
        speakBtn.innerHTML = icon('stopSquare');
        speakBtn.title = 'Stop reading';
        setTimeout(() => speak(content.innerText), 80);
    });

    pauseBtn.addEventListener('click', () => {
        if (speechSynthesis.paused) resumeSpeaking(); else pauseSpeaking();
    });

    toolbar.querySelector('.regen-btn').addEventListener('click', () => regenerateResponse(wrapper));

    const likeBtn = toolbar.querySelector('.like-btn');
    const dislikeBtn = toolbar.querySelector('.dislike-btn');
    likeBtn.addEventListener('click', () => {
        likeBtn.classList.toggle('active');
        dislikeBtn.classList.remove('active');
    });
    dislikeBtn.addEventListener('click', () => {
        dislikeBtn.classList.toggle('active');
        likeBtn.classList.remove('active');
    });
}

function resetSpeakingUI() {
    document.querySelectorAll('.ai-message.is-speaking').forEach(wrapper => {
        wrapper.classList.remove('is-speaking');
        const speakBtn = wrapper.querySelector('.speak-btn');
        const pauseBtn = wrapper.querySelector('.pause-btn');
        if (speakBtn) { speakBtn.innerHTML = icon('speaker'); speakBtn.title = 'Read aloud'; }
        if (pauseBtn) { pauseBtn.innerHTML = icon('pause'); pauseBtn.title = 'Pause'; }
    });
}

function initializeSpeechStatusEvents() {
    document.addEventListener('speech-start', () => {
        if (speakingWrapper) {
            speakingWrapper.classList.add('is-speaking');
            const status = speakingWrapper.querySelector('.speech-status');
            if (status) status.textContent = 'Speaking…';
        }
    });
    document.addEventListener('speech-pause', () => {
        if (!speakingWrapper) return;
        const status = speakingWrapper.querySelector('.speech-status');
        const pauseBtn = speakingWrapper.querySelector('.pause-btn');
        if (status) status.textContent = 'Paused';
        if (pauseBtn) { pauseBtn.innerHTML = icon('play'); pauseBtn.title = 'Resume'; }
    });
    document.addEventListener('speech-resume', () => {
        if (!speakingWrapper) return;
        const status = speakingWrapper.querySelector('.speech-status');
        const pauseBtn = speakingWrapper.querySelector('.pause-btn');
        if (status) status.textContent = 'Speaking…';
        if (pauseBtn) { pauseBtn.innerHTML = icon('pause'); pauseBtn.title = 'Pause'; }
    });
    document.addEventListener('speech-end', () => resetSpeakingUI());
}
