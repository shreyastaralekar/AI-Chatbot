// ==========================================
// search.js - filter the conversation list
// ==========================================

function filterChats(keyword) {
    const query = (keyword || '').trim().toLowerCase();
    const list = document.getElementById('session-list');
    const items = [...list.querySelectorAll('.session-item')];
    const groups = [...list.querySelectorAll('.session-group')];

    items.forEach(item => {
        item.style.display = !query || item.dataset.title.includes(query) ? '' : 'none';
    });

    // Hide group headings that have no visible chats.
    groups.forEach(group => {
        let next = group.nextElementSibling;
        let hasVisible = false;
        while (next && !next.classList.contains('session-group')) {
            if (next.classList.contains('session-item') && next.style.display !== 'none') { hasVisible = true; break; }
            next = next.nextElementSibling;
        }
        group.style.display = hasVisible ? '' : 'none';
    });

    let empty = list.querySelector('.no-results');
    const anyVisible = items.some(item => item.style.display !== 'none');
    if (query && items.length && !anyVisible) {
        if (!empty) {
            empty = document.createElement('div');
            empty.className = 'empty-session no-results';
            list.appendChild(empty);
        }
        empty.textContent = 'No chats match your search.';
    } else if (empty) {
        empty.remove();
    }
}

function initializeSearch() {
    const input = document.getElementById('searchChat');
    if (!input) return;
    input.addEventListener('input', debounce(() => filterChats(input.value), 150));
}
