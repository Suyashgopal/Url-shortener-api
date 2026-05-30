const apiBase = window.location.protocol === "file:"
    ? "http://localhost:8080"
    : window.location.origin;

const form = document.querySelector("#shortenForm");
const urlInput = document.querySelector("#originalUrl");
const submitButton = document.querySelector("#submitButton");
const result = document.querySelector("#result");
const shortUrlInput = document.querySelector("#shortUrl");
const originalUrlResult = document.querySelector("#originalUrlResult");
const copyButton = document.querySelector("#copyButton");
const message = document.querySelector("#message");

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const url = urlInput.value.trim();
    if (!isHttpUrl(url)) {
        showMessage("Enter a valid http or https URL.", "error");
        return;
    }

    setLoading(true);
    result.hidden = true;

    try {
        const data = await requestShortUrl(url);
        shortUrlInput.value = data.shortUrl;
        originalUrlResult.textContent = data.originalUrl;
        result.hidden = false;
        form.reset();
        showMessage("Short URL created.", "success");
    } catch (error) {
        showMessage(error.message || "Could not shorten this URL.", "error");
    } finally {
        setLoading(false);
    }
});

copyButton.addEventListener("click", async () => {
    try {
        await copyText(shortUrlInput.value);
        showMessage("Copied.", "success");
    } catch {
        showMessage("Copy failed. Select the link manually.", "error");
    }
});

async function requestShortUrl(url) {
    const response = await fetch(`${apiBase}/api/shorten`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ url }),
    });

    if (!response.ok) {
        const error = await readError(response);
        throw new Error(error);
    }

    return response.json();
}

async function readError(response) {
    try {
        const data = await response.json();
        return data.error || "Request failed.";
    } catch {
        return "Request failed.";
    }
}

async function copyText(value) {
    if (navigator.clipboard && window.isSecureContext) {
        await navigator.clipboard.writeText(value);
        return;
    }

    shortUrlInput.select();
    document.execCommand("copy");
    window.getSelection().removeAllRanges();
}

function isHttpUrl(value) {
    try {
        const url = new URL(value);
        return url.protocol === "http:" || url.protocol === "https:";
    } catch {
        return false;
    }
}

function setLoading(isLoading) {
    submitButton.disabled = isLoading;
    submitButton.textContent = isLoading ? "Shortening..." : "Shorten";
}

function showMessage(text, type) {
    message.textContent = text;
    message.className = `message ${type}`;
}
