const API_BASE = '';

const form = document.getElementById('shorten-form');
const urlInput = document.getElementById('url-input');
const aliasInput = document.getElementById('alias-input');
const submitBtn = document.getElementById('submit-btn');
const resultSection = document.getElementById('result-section');
const shortUrlOutput = document.getElementById('short-url-output');
const originalUrlOutput = document.getElementById('original-url-output');
const copyBtn = document.getElementById('copy-btn');
const toast = document.getElementById('toast');

let toastTimer = null;

form.addEventListener('submit', async (e) => {
    e.preventDefault();

    const url = urlInput.value.trim();
    const alias = aliasInput.value.trim();

    if (!url) return;

    submitBtn.disabled = true;
    submitBtn.textContent = 'Shortening...';

    try {
        const body = { url };
        if (alias) body.alias = alias;

        const res = await fetch(`${API_BASE}/shorten`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(body),
        });

        const data = await res.json();

        if (!res.ok) {
            const msg = data.message || data.error || `Error ${res.status}`;
            showToast(msg, 'error');
            return;
        }

        shortUrlOutput.value = data.shortUrl;
        originalUrlOutput.textContent = data.originalUrl;
        resultSection.classList.remove('hidden');
        showToast('URL shortened successfully!', 'success');
    } catch (err) {
        showToast('Network error. Please try again.', 'error');
    } finally {
        submitBtn.disabled = false;
        submitBtn.textContent = 'Shorten';
    }
});

copyBtn.addEventListener('click', async () => {
    const text = shortUrlOutput.value;
    if (!text) return;

    try {
        await navigator.clipboard.writeText(text);
        copyBtn.textContent = 'Copied!';
        showToast('Copied to clipboard!', 'success');
        setTimeout(() => { copyBtn.textContent = 'Copy'; }, 2000);
    } catch {
        // Fallback for older browsers
        shortUrlOutput.select();
        document.execCommand('copy');
        copyBtn.textContent = 'Copied!';
        setTimeout(() => { copyBtn.textContent = 'Copy'; }, 2000);
    }
});

function showToast(message, type) {
    if (toastTimer) clearTimeout(toastTimer);
    toast.textContent = message;
    toast.className = `toast ${type}`;
    toastTimer = setTimeout(() => {
        toast.classList.add('hidden');
    }, 3500);
}
