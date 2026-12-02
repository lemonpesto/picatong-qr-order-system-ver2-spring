const ApiUtils = (() => {
    const safeJson = (str) => {
        try { return JSON.parse(str); } catch { return null; }
    };

    const readErrorMessage = async (res) => {
        const raw = await res.text().catch(() => '');
        if (!raw) return '';
        const parsed = safeJson(raw);
        if (parsed?.message) return String(parsed.message);
        return raw;
    };

    return {
        safeJson,
        readErrorMessage,
    };
})();

window.apiFetch = async (url, options = {}) => {
    const headers = new Headers(options.headers);
    headers.set('Accept', 'application/json');
    const token = document.querySelector('meta[name="_csrf"]')?.content;
    const header = document.querySelector('meta[name="_csrf_header"]')?.content;
    if (token && header) headers.set(header, token);
    const response = await fetch(url, {...options, headers});
    if (!response.ok) {
        const error = await response.json().catch(() => null);
        throw new Error(error?.message || `HTTP ${response.status}`);
    }
    return response;
};
