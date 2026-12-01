// ==========================================
// sessions.js - sidebar conversation list
// ==========================================

let openMenuEl = null;

function setChatTitle(title) {
    document.getElementById('chatTitle').textContent = title || 'AI Mentor';
    document.title = title && title !== 'AI Mentor' ? `${title} · AI Mentor` : 'AI Mentor';
}

function markActiveSession() {
    document.querySelectorAll('.session-item').forEach(item =>
        item.classList.toggle('active', !!activeSessionId && item.dataset.sessionId === activeSessionId));
}

// ---------------------------------------------------------------- load + render
async function loadSessions() {
    try {
        const response = await apiFetch('/ai/sessions');
        if (!response.ok) throw new Error('Unable to fetch sessions.');
        const sessions = await response.json();

        const list = document.getElementById('session-list');
        list.innerHTML = '';

        if (sessions.length === 0) {
            list.innerHTML = '<div class="empty-session">No conversations yet.<br>Start a new chat to begin.</div>';
            return sessions;
        }

        const today = new Date(); today.setHours(0, 0, 0, 0);
        const yesterday = new Date(today); yesterday.setDate(today.getDate() - 1);
        const week = new Date(today); week.setDate(today.getDate() - 7);

        const groups = { 'Pinned': [], 'Today': [], 'Yesterday': [], 'Previous 7 days': [], 'Older': [] };

        sessions.forEach(session => {
            if (session.pinned) { groups['Pinned'].push(session); return; }
            if (!session.createdAt) { groups['Older'].push(session); return; }
            const created = new Date(session.createdAt); created.setHours(0, 0, 0, 0);
            if (created.getTime() === today.getTime()) groups['Today'].push(session);
            else if (created.getTime() === yesterday.getTime()) groups['Yesterday'].push(session);
            else if (created >= week) groups['Previous 7 days'].push(session);
            else groups['Older'].push(session);
        });

        Object.entries(groups).forEach(([label, items]) => {
            if (items.length === 0) return;
            const heading = document.createElement('div');
            heading.className = 'session-group';
            heading.textContent = label;
            list.appendChild(heading);
            items.forEach(session => list.appendChild(createSessionItem(session)));
        });

        markActiveSession();
        return sessions;
        const query = document.getElementById('searchChat').value;
        if (query) filterChats(query);
    } catch (error) {
        console.error('Unable to load sessions', error);
    }
}

function createSessionItem(session) {
    const item = document.createElement('div');
    item.className = 'session-item' + (session.pinned ? ' pinned' : '');
    item.dataset.sessionId = session.sessionId;
    item.dataset.title = (session.title || '').toLowerCase();
    item.tabIndex = 0;
    item.setAttribute('role', 'button');

    const title = document.createElement('span');
    title.className = 'chat-title';
    title.textContent = session.title;          // textContent: titles are AI generated, never trust them as HTML
    title.title = session.title;

    const menuButton = document.createElement('button');
    menuButton.type = 'button';
    menuButton.className = 'menu-btn';
    menuButton.setAttribute('aria-label', 'Chat options');
    menuButton.setAttribute('aria-haspopup', 'menu');
    menuButton.setAttribute('aria-expanded', 'false');
    menuButton.innerHTML = icon('kebab');

    item.append(title, menuButton);

    menuButton.addEventListener('click', event => {
        event.stopPropagation();
        const wasOpen = menuButton.getAttribute('aria-expanded') === 'true';
        closeMenus();
        if (!wasOpen) openSessionMenu(menuButton, session, item);
    });

    const open = async () => {
        closeMenus();
        stopStreaming();
        activeSessionId = session.sessionId;
        markActiveSession();
        setChatTitle(session.title);
        closeSidebar();
        await loadConversation(session.sessionId);
    };
    item.addEventListener('click', open);
    item.addEventListener('keydown', event => {
        if (event.target === item && (event.key === 'Enter' || event.key === ' ')) {
            event.preventDefault();
            open();
        }
    });

    return item;
}

// ---------------------------------------------------------------- dropdown menu
function closeMenus() {
    if (openMenuEl) { openMenuEl.remove(); openMenuEl = null; }
    document.querySelectorAll('.menu-btn[aria-expanded="true"]').forEach(button =>
        button.setAttribute('aria-expanded', 'false'));
}

function openSessionMenu(button, session, item) {
    const entries = [
        { icon: 'pencil', label: 'Rename', run: () => startRename(item, session) },
        { icon: 'pin', label: session.pinned ? 'Unpin' : 'Pin chat', run: () => togglePin(session) },
        { icon: 'fileText', label: 'Export as text', run: () => exportSession(session, 'export', 'txt', 'text/plain') },
        { icon: 'download', label: 'Export as Markdown', run: () => exportSession(session, 'export/markdown', 'md', 'text/markdown') },
        'divider',
        { icon: 'trash', label: 'Delete', danger: true, run: () => deleteSession(session) }
    ];

    const menu = document.createElement('div');
    menu.className = 'dropdown-menu';
    menu.setAttribute('role', 'menu');

    entries.forEach(entry => {
        if (entry === 'divider') { menu.appendChild(document.createElement('hr')); return; }
        const row = document.createElement('button');
        row.type = 'button';
        row.setAttribute('role', 'menuitem');
        if (entry.danger) row.className = 'danger';
        row.innerHTML = icon(entry.icon) + '<span></span>';
        row.querySelector('span').textContent = entry.label;
        row.addEventListener('click', event => {
            event.stopPropagation();
            closeMenus();
            entry.run();
        });
        menu.appendChild(row);
    });

    document.body.appendChild(menu);
    openMenuEl = menu;
    button.setAttribute('aria-expanded', 'true');

    const rect = button.getBoundingClientRect();
    const width = menu.offsetWidth;
    const height = menu.offsetHeight;
    let left = Math.max(8, Math.min(rect.right - width, window.innerWidth - width - 8));
    let top = rect.bottom + 4;
    if (top + height > window.innerHeight - 8) top = Math.max(8, rect.top - height - 4);
    menu.style.left = left + 'px';
    menu.style.top = top + 'px';
}

// ---------------------------------------------------------------- actions
function startRename(item, session) {
    const title = item.querySelector('.chat-title');
    if (!title) return;

    const input = document.createElement('input');
    input.className = 'rename-input';
    input.value = session.title;
    input.maxLength = 100;
    input.setAttribute('aria-label', 'Chat title');
    title.replaceWith(input);
    input.focus();
    input.select();

    let finished = false;
    const finish = async save => {
        if (finished) return;
        finished = true;
        const value = input.value.trim();
        if (save && value && value !== session.title) {
            const response = await apiFetch(`/ai/session/${encodeURIComponent(session.sessionId)}?title=${encodeURIComponent(value)}`, { method: 'PUT' });
            if (!response.ok) showToast('Could not rename the chat.');
            else if (activeSessionId === session.sessionId) setChatTitle(value);
        }
        await loadSessions();
    };

    input.addEventListener('keydown', event => {
        event.stopPropagation();
        if (event.key === 'Enter') { event.preventDefault(); finish(true); }
        else if (event.key === 'Escape') finish(false);
    });
    input.addEventListener('blur', () => finish(true));
    input.addEventListener('click', event => event.stopPropagation());
}

async function togglePin(session) {
    const response = await apiFetch(`/ai/session/${encodeURIComponent(session.sessionId)}/pin`, { method: 'PUT' });
    if (!response.ok) showToast('Unable to update pin.');
    await loadSessions();
}

async function exportSession(session, path, extension, mime) {
    try {
        const response = await apiFetch(`/ai/session/${encodeURIComponent(session.sessionId)}/${path}`);
        if (!response.ok) throw new Error('Export failed');
        downloadFile(await response.text(), `${session.title}.${extension}`, mime);
    } catch (error) {
        console.error(error);
        showToast('Export failed.');
    }
}

async function deleteSession(session) {
    if (!confirm(`Delete "${session.title}"? This cannot be undone.`)) return;
    const response = await apiFetch(`/ai/session/${encodeURIComponent(session.sessionId)}`, { method: 'DELETE' });
    if (!response.ok) { showToast('Could not delete the chat.'); return; }
    if (activeSessionId === session.sessionId) startNewChat();
    await loadSessions();
}
