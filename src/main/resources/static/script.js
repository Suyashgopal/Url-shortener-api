class URLShortener {
    constructor() {
        this.apiBase = '';
        this.form = document.getElementById('shorten-form');
        this.submitBtn = document.getElementById('submit-btn');
        this.urlInput = document.getElementById('url-input');
        this.aliasInput = document.getElementById('alias-input');
        this.resultSection = document.getElementById('result-section');
        this.shortUrlInput = document.getElementById('short-url');
        this.originalUrlText = document.getElementById('original-url');
        this.copyBtn = document.getElementById('copy-btn');
        this.toast = document.getElementById('toast');
        
        this.init();
    }
    
    init() {
        this.form.addEventListener('submit', (e) => this.handleSubmit(e));
        this.copyBtn.addEventListener('click', () => this.copyToClipboard());
    }
    
    async handleSubmit(e) {
        e.preventDefault();
        
        const url = this.urlInput.value.trim();
        const alias = this.aliasInput.value.trim();
        
        // Validation
        if (!url) {
            this.showToast('Please enter a URL', 'error');
            return;
        }
        
        if (!this.isValidUrl(url)) {
            this.showToast('Please enter a valid URL starting with http:// or https://', 'error');
            return;
        }
        
        if (url.length > 2048) {
            this.showToast('URL must not exceed 2048 characters', 'error');
            return;
        }
        
        if (alias && !alias.match(/^[a-zA-Z0-9]{4,20}$/)) {
            this.showToast('Alias must be 4-20 alphanumeric characters', 'error');
            return;
        }
        
        // Disable submit button
        this.submitBtn.disabled = true;
        this.submitBtn.textContent = 'Shortening...';
        
        try {
            const requestBody = { url };
            if (alias) {
                requestBody.alias = alias;
            }
            
            const response = await fetch(`${this.apiBase}/shorten`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify(requestBody)
            });
            
            const data = await response.json();
            
            if (response.ok) {
                this.showResult(data.shortUrl, data.originalUrl);
                this.showToast('URL shortened successfully!', 'success');
                this.form.reset();
            } else {
                this.showToast(data.error || 'Failed to shorten URL', 'error');
            }
        } catch (error) {
            console.error('Error:', error);
            this.showToast('Network error. Please try again.', 'error');
        } finally {
            // Re-enable submit button
            this.submitBtn.disabled = false;
            this.submitBtn.textContent = 'Shorten URL';
        }
    }
    
    showResult(shortUrl, originalUrl) {
        this.shortUrlInput.value = shortUrl;
        this.originalUrlText.textContent = originalUrl;
        this.resultSection.classList.remove('hidden');
        
        // Scroll to result
        this.resultSection.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
    
    async copyToClipboard() {
        try {
            await navigator.clipboard.writeText(this.shortUrlInput.value);
            this.showToast('Copied to clipboard!', 'success');
        } catch (error) {
            console.error('Failed to copy:', error);
            this.showToast('Failed to copy to clipboard', 'error');
        }
    }
    
    showToast(message, type = 'success') {
        this.toast.textContent = message;
        this.toast.className = `toast ${type}`;
        
        setTimeout(() => {
            this.toast.classList.add('hidden');
        }, 3000);
    }
    
    isValidUrl(string) {
        try {
            const url = new URL(string);
            return url.protocol === 'http:' || url.protocol === 'https:';
        } catch (_) {
            return false;
        }
    }
}

// Initialize the application
document.addEventListener('DOMContentLoaded', () => {
    new URLShortener();
});
