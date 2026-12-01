// ==========================================
// chat.js - sending, streaming, stopping, regenerating
// ==========================================

let streamController = null;
let isStreaming = false;
let latestTurnId = null;

function setSendState(streaming) {
    const button = document.getElementById('sendButton');
    button.classList.toggle('is-stop', streaming);
    button.title = streaming ? 'Stop generating' : 'Send';
    button.setAttribute('aria-label', streaming ? 'Stop generating' : 'Send message');
}

/**
 * Reads a Server-Sent-Events response and calls onEvent(object) for every event.
 * Handles events that are split across network packets and multi-byte characters.
 */
async function readEventStream(response, onEvent) {
    const reader = response.body.getReader();
    const decoder = new TextDecoder('utf-8');
    let buffer = '';

    while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });

        let match;
        while ((match = /\r?\n\r?\n/.exec(buffer)) !== null) {
            const rawEvent = buffer.slice(0, match.index);
            buffer = buffer.slice(match.index + match[0].length);

            const data = rawEvent.split(/\r?\n/)
                .filter(line => line.startsWith('data:'))
                .map(line => line.slice(5))
                .join('\n');

            if (!data.trim()) continue;
            let parsed;
            try { parsed = JSON.parse(data); } catch (e) { continue; }
            onEvent(parsed);
        }
    }
}

// ---------------------------------------------------------------- send
async function sendMessage(presetText) {
    if (isStreaming) return;

    const input = document.getElementById('message');
    const message = (typeof presetText === 'string' ? presetText : input.value).trim();
    if (!message) return;

    addMessage(message, 'user');
    lastUserMessage = message;

    input.value = '';
    autoResizeMessageBox();
    input.focus();

    latestTurnId = null;
    await streamAnswer(message, false);
}

async function streamAnswer(message, regenerate, requestId = generateSessionId(), turnId = latestTurnId, previousReply = null) {
    if (isStreaming) return;
    const conversation = sessionId;
    isStreaming = true;
    setSendState(true);
    setVoiceState(VoiceState.THINKING);

    const shell = createStreamingMessage();
    let aiText = '';
    let frame = null;

    streamController = new AbortController();

    try {
        const response = await apiFetch('/ai/chat/stream', {
            method: 'POST',
            signal: streamController.signal,
            headers: { 'Accept': 'text/event-stream', 'Content-Type': 'application/json' },
            body: JSON.stringify({
                message, sessionId: conversation, regenerate, requestId, turnId,
                model: document.getElementById('modelSelect').value
            })
        });
        if (!response.ok) {
            const message = response.status === 429 ? 'Too many messages. Try again in a minute.'
                : response.status === 409 ? 'This message is still processing or has changed.'
                : response.status === 404 ? 'This conversation is unavailable.'
                : `Could not start the reply (HTTP ${response.status}).`;
            throw new Error(message);
        }

        let committedTurn = null;
        // Re-render at most once per animation frame - keeps long answers smooth.
        const render = () => { frame = null; updateStreamingMessage(shell.content, aiText); };

        await readEventStream(response, event => {
            if (event.e) throw new Error(event.e);
            if (event.m) {
                shell.wrapper.dataset.model = event.m.name;
                shell.wrapper.querySelector('.avatar').title = event.m.name;
            }
            if (event.done) committedTurn = event.done;
            if (event.t) {
                aiText += event.t;
                if (frame === null) frame = requestAnimationFrame(render);
            }
        });

        if (frame !== null) cancelAnimationFrame(frame);
        if (!committedTurn || !aiText.trim()) throw new Error('The reply was interrupted before confirmation.');

        finalizeStreamingMessage(shell, aiText);
        scrollToBottom();

        if (sessionId !== conversation) return;
        previousReply?.remove();
        latestTurnId = committedTurn;
        activeSessionId = conversation;
        if (activeConversationKey) sessionStorage.setItem(activeConversationKey, conversation);

        if (isAutoSpeakEnabled()) {
            stopSpeaking();
            speakingWrapper = shell.wrapper;
            speak(aiText);
        }
    } catch (error) {
        if (frame !== null) cancelAnimationFrame(frame);

        if (error.name === 'AbortError') {
            if (aiText.trim()) {
                finalizeStreamingMessage(shell, aiText);
                const note = document.createElement('div');
                note.className = 'stopped-note';
                note.textContent = 'Response stopped. This partial answer is not saved.';
                shell.body.insertBefore(note, shell.body.querySelector('.ai-toolbar'));
            } else {
                shell.wrapper.remove();
            }
        } else {
            console.error('Streaming failed', error);
            if (aiText.trim()) {
                finalizeStreamingMessage(shell, aiText);
            } else {
                shell.content.innerHTML = '';
            }
            shell.content.appendChild(buildErrorCard(error.message, () => {
                if (isStreaming || sessionId !== conversation) return;
                shell.wrapper.remove();
                streamAnswer(message, regenerate, requestId, turnId, previousReply);
            }));
        }
    } finally {
        streamController = null;
        isStreaming = false;
        setSendState(false);
        if (!isSpeakingNow()) setVoiceState(VoiceState.READY);

        await loadSessions();
    }
}

function buildErrorCard(reason, onRetry) {
    const card = document.createElement('div');
    card.className = 'ai-error-card';
    const title = document.createElement('strong');
    title.textContent = 'Could not get a response';
    const why = document.createElement('p');
    why.textContent = reason || 'The AI service is currently unavailable.';
    const retry = document.createElement('button');
    retry.type = 'button';
    retry.className = 'retry-btn';
    retry.textContent = 'Try again';
    retry.addEventListener('click', onRetry);
    card.append(title, why, retry);
    return card;
}

function stopStreaming() {
    if (streamController) streamController.abort();
}

// ---------------------------------------------------------------- regenerate
async function regenerateResponse(wrapper) {
    if (isStreaming) return;
    if (!latestTurnId || !lastUserMessage) { showToast('No saved answer to regenerate.'); return; }
    await streamAnswer(lastUserMessage, true, undefined, latestTurnId, wrapper);
}

// ---------------------------------------------------------------- load an old conversation
async function loadConversation(selectedSessionId) {
    stopStreaming();
    stopSpeaking();

    try {
        sessionId = selectedSessionId;
        const response = await apiFetch(`/ai/history/${encodeURIComponent(sessionId)}`);
        if (!response.ok) throw new Error('Could not load the conversation.');
        if (sessionId !== selectedSessionId) return;
        activeSessionId = selectedSessionId;
        markActiveSession();
        if (activeConversationKey) sessionStorage.setItem(activeConversationKey, selectedSessionId);
        const chats = await response.json();

        const box = chatBoxEl();
        box.innerHTML = '';
        latestTurnId = null;
        lastUserMessage = '';

        if (chats.length === 0) {
            showWelcome();
            return;
        }
        chats.forEach(chat => {
            addMessage(chat.userMessage, 'user');
            if (chat.state === 'COMPLETED' || !chat.state) {
                addMessage(chat.aiResponse, 'ai');
            } else {
                const shell = createStreamingMessage();
                shell.content.replaceChildren(buildErrorCard(
                    chat.state === 'PENDING' ? 'No completed reply is available yet.' : 'This reply did not finish.',
                    () => {
                        if (isStreaming || sessionId !== selectedSessionId) return;
                        shell.wrapper.remove();
                        lastUserMessage = chat.userMessage;
                        streamAnswer(chat.userMessage, false, chat.requestId || undefined);
                    }));
            }
        });
        const latest = chats.at(-1);
        lastUserMessage = latest.userMessage;
        if (latest.state === 'COMPLETED' || !latest.state) latestTurnId = latest.id;
        scrollToBottom();
    } catch (error) {
        console.error('Unable to load conversation', error);
        showToast('Could not load that conversation.');
    }
}

// ---------------------------------------------------------------- events
function initializeChatEvents() {
    document.getElementById('sendButton').addEventListener('click', () => {
        if (isStreaming) stopStreaming(); else sendMessage();
    });

    document.getElementById('message').addEventListener('keydown', event => {
        if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
            event.preventDefault();
            if (!isStreaming) sendMessage();
        }
    });
}
