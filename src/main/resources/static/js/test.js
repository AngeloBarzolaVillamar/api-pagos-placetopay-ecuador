/**
 * PlacetoPay Payments — Test Page Logic
 *
 * Organized in sections:
 * 1. Constants & utilities
 * 2. API helpers (fetch wrappers)
 * 3. UI helpers (display, tabs, collapsibles)
 * 4. Endpoint handlers (one function per endpoint)
 * 5. Init / event binding
 */

// ─── 1. Constants & Utilities ──────────────────────────────────────

const API_BASE = '/api/v1/payments';

function $(id) { return document.getElementById(id); }
function val(id) { return $(id).value.trim(); }
function num(id) { return parseInt($(id).value, 10); }
function floatVal(id) { return parseFloat($(id).value); }

// ─── 2. API Helpers ────────────────────────────────────────────────

function getToken() { return $('jwtToken').value.trim(); }

function authHeaders() {
    const token = getToken();
    if (!token) {
        alert('Please enter a JWT token first.');
        return null;
    }
    return { 'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json' };
}

function publicHeaders() {
    return { 'Content-Type': 'application/json' };
}

async function apiCall(method, path, headers, body) {
    const opts = { method, headers };
    if (body !== undefined) opts.body = JSON.stringify(body);
    const res = await fetch(API_BASE + path, opts);
    const text = await res.text();
    return { status: res.status, body: text };
}

// ─── 3. UI Helpers ─────────────────────────────────────────────────

function showTab(name, triggerEl) {
    document.querySelectorAll('.tab-content').forEach(el => el.classList.remove('active'));
    document.querySelectorAll('.tab').forEach(el => el.classList.remove('active'));
    $('tab-' + name).classList.add('active');
    if (triggerEl) triggerEl.classList.add('active');
}

function displayResponse(elementId, status, body) {
    const el = $(elementId);
    const cls = status >= 200 && status < 300 ? 'status-2xx'
              : status >= 400 && status < 500 ? 'status-4xx'
              : 'status-5xx';
    let formatted;
    try {
        formatted = JSON.stringify(JSON.parse(body), null, 2);
    } catch {
        formatted = body;
    }
    el.innerHTML = `<span class="status-badge ${cls}">HTTP ${status}</span>\n${formatted}`;
    el.style.display = 'block';
}

function fillCrossReferences(data) {
    if (data.reference) {
        if ($('get-reference')) $('get-reference').value = data.reference;
        if ($('cancel-reference')) $('cancel-reference').value = data.reference;
        if ($('webhook-reference')) $('webhook-reference').value = data.reference;
        if ($('autopay-get-reference')) $('autopay-get-reference').value = data.reference;
        if ($('autopay-cancel-reference')) $('autopay-cancel-reference').value = data.reference;
    }
    if (data.requestId && $('webhook-requestId')) {
        $('webhook-requestId').value = data.requestId;
    }
}

function toggleCollapsible(headerEl) {
    const content = headerEl.nextElementSibling;
    headerEl.classList.toggle('collapsed');
    content.classList.toggle('collapsed');
}

// ─── 4. Endpoint Handlers ──────────────────────────────────────────

// --- Auth ---

async function login() {
    const username = val('login-username');
    const password = $('login-password').value;
    if (!username || !password) { alert('Enter username and password'); return; }
    try {
        const res = await fetch('/api/v1/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, password })
        });
        const text = await res.text();
        displayResponse('login-response', res.status, text);
        if (res.status === 200) {
            const data = JSON.parse(text);
            $('jwtToken').value = data.token;
        }
    } catch (err) {
        displayResponse('login-response', 0, 'Network error: ' + err.message);
    }
}

// --- Payment Sessions ---

async function createSession() {
    const headers = authHeaders();
    if (!headers) return;
    const body = {
        reference: val('create-reference'),
        currency: val('create-currency'),
        amount: floatVal('create-amount'),
        description: val('create-description'),
        returnUrl: val('create-returnUrl'),
        cancelUrl: val('create-cancelUrl') || undefined,
        ipAddress: val('create-ipAddress'),
        userAgent: val('create-userAgent'),
        locale: val('create-locale') || undefined
    };
    try {
        const r = await apiCall('POST', '/sessions', headers, body);
        displayResponse('create-response', r.status, r.body);
        if (r.status === 201) fillCrossReferences(JSON.parse(r.body));
    } catch (err) {
        displayResponse('create-response', 0, 'Network error: ' + err.message);
    }
}

async function getSession() {
    const headers = authHeaders();
    if (!headers) return;
    const reference = val('get-reference');
    if (!reference) { alert('Enter a reference'); return; }
    try {
        const r = await apiCall('GET', `/sessions/${encodeURIComponent(reference)}`, headers);
        displayResponse('get-response', r.status, r.body);
    } catch (err) {
        displayResponse('get-response', 0, 'Network error: ' + err.message);
    }
}

async function cancelSession() {
    const headers = authHeaders();
    if (!headers) return;
    const reference = val('cancel-reference');
    if (!reference) { alert('Enter a reference'); return; }
    try {
        const r = await apiCall('POST', `/sessions/${encodeURIComponent(reference)}/cancel`, headers);
        displayResponse('cancel-response', r.status, r.body);
    } catch (err) {
        displayResponse('cancel-response', 0, 'Network error: ' + err.message);
    }
}

// --- Transaction Actions ---

async function performTransactionAction() {
    const headers = authHeaders();
    if (!headers) return;
    const internalRef = val('tx-internalReference');
    const action = val('tx-action');
    if (!internalRef || !action) { alert('Enter internalReference and action'); return; }
    const needsAmount = action === 'checkout' || action === 'reauthorization';
    const body = needsAmount ? {
        amount: { currency: val('tx-currency'), total: floatVal('tx-amount') }
    } : undefined;
    try {
        const r = await apiCall('POST', `/transactions/${encodeURIComponent(internalRef)}/${action}`, headers, body);
        displayResponse('tx-response', r.status, r.body);
    } catch (err) {
        displayResponse('tx-response', 0, 'Network error: ' + err.message);
    }
}

// --- Webhook ---

async function simulateWebhook() {
    const requestId = num('webhook-requestId');
    const body = {
        status: {
            status: val('webhook-status'),
            reason: val('webhook-reason'),
            message: val('webhook-message'),
            date: val('webhook-date') || new Date().toISOString()
        },
        requestId: isNaN(requestId) ? null : requestId,
        reference: val('webhook-reference'),
        signature: val('webhook-signature') || undefined
    };
    try {
        const r = await apiCall('POST', '/webhooks/placetopay', publicHeaders(), body);
        displayResponse('webhook-response', r.status, r.body);
    } catch (err) {
        displayResponse('webhook-response', 0, 'Network error: ' + err.message);
    }
}

// --- Autopay Sessions ---

async function createAutopaySession() {
    const headers = authHeaders();
    if (!headers) return;
    const body = {
        reference: val('autopay-reference'),
        description: val('autopay-description'),
        action: val('autopay-action'),
        dueDay: val('autopay-dueDay') || undefined,
        recurring: {
            type: val('autopay-recurring-type'),
            periodicity: val('autopay-recurring-periodicity'),
            interval: num('autopay-recurring-interval'),
            maxPeriods: val('autopay-recurring-maxPeriods') ? num('autopay-recurring-maxPeriods') : undefined,
            startDate: val('autopay-recurring-startDate'),
            nextPayment: val('autopay-recurring-nextPayment') || undefined,
            dueDate: val('autopay-recurring-dueDate') || undefined,
            notificationUrl: val('autopay-recurring-notificationUrl') || undefined
        },
        currency: val('autopay-currency'),
        amount: floatVal('autopay-amount'),
        returnUrl: val('autopay-returnUrl'),
        cancelUrl: val('autopay-cancelUrl') || undefined,
        ipAddress: val('autopay-ipAddress'),
        userAgent: val('autopay-userAgent'),
        locale: val('autopay-locale') || undefined
    };
    try {
        const r = await apiCall('POST', '/autopays/sessions', headers, body);
        displayResponse('autopay-create-response', r.status, r.body);
        if (r.status === 201) {
            const data = JSON.parse(r.body);
            if (data.reference) {
                $('autopay-get-reference').value = data.reference;
                $('autopay-cancel-reference').value = data.reference;
            }
        }
    } catch (err) {
        displayResponse('autopay-create-response', 0, 'Network error: ' + err.message);
    }
}

// --- Autopay Queries ---

async function getAutopay() {
    const headers = authHeaders();
    if (!headers) return;
    const reference = val('autopay-get-reference');
    if (!reference) { alert('Enter a reference'); return; }
    try {
        const r = await apiCall('GET', `/autopays/${encodeURIComponent(reference)}`, headers);
        displayResponse('autopay-get-response', r.status, r.body);
    } catch (err) {
        displayResponse('autopay-get-response', 0, 'Network error: ' + err.message);
    }
}

async function listAutopays() {
    const headers = authHeaders();
    if (!headers) return;
    const params = new URLSearchParams();
    if (val('autopay-filter-status')) params.set('status', val('autopay-filter-status'));
    if (val('autopay-filter-reference')) params.set('reference', val('autopay-filter-reference'));
    if (val('autopay-filter-dateFrom')) params.set('dateFrom', val('autopay-filter-dateFrom'));
    if (val('autopay-filter-dateTo')) params.set('dateTo', val('autopay-filter-dateTo'));
    params.set('page', val('autopay-filter-page') || '0');
    params.set('size', val('autopay-filter-size') || '20');
    try {
        const r = await apiCall('GET', `/autopays?${params.toString()}`, headers);
        displayResponse('autopay-list-response', r.status, r.body);
    } catch (err) {
        displayResponse('autopay-list-response', 0, 'Network error: ' + err.message);
    }
}

// --- Autopay Cancel ---

async function cancelAutopay() {
    const headers = authHeaders();
    if (!headers) return;
    const reference = val('autopay-cancel-reference');
    if (!reference) { alert('Enter a reference'); return; }
    try {
        const r = await apiCall('POST', `/autopays/${encodeURIComponent(reference)}/cancel`, headers);
        displayResponse('autopay-cancel-response', r.status, r.body);
    } catch (err) {
        displayResponse('autopay-cancel-response', 0, 'Network error: ' + err.message);
    }
}

// --- Collect with Token ---

async function collectWithToken() {
    const headers = authHeaders();
    if (!headers) return;
    const body = {
        token: val('collect-token'),
        reference: val('collect-reference'),
        description: val('collect-description'),
        currency: val('collect-currency'),
        amount: floatVal('collect-amount'),
        payerName: val('collect-payerName') || undefined,
        payerSurname: val('collect-payerSurname') || undefined,
        payerEmail: val('collect-payerEmail') || undefined,
        payerMobile: val('collect-payerMobile') || undefined,
        payerDocument: val('collect-payerDocument') || undefined,
        payerDocumentType: val('collect-payerDocumentType') || undefined,
        expiration: val('collect-expiration') || undefined,
        returnUrl: val('collect-returnUrl') || undefined,
        ipAddress: val('collect-ipAddress'),
        userAgent: val('collect-userAgent'),
        locale: val('collect-locale') || undefined
    };
    try {
        const r = await apiCall('POST', '/collect', headers, body);
        displayResponse('collect-response', r.status, r.body);
    } catch (err) {
        displayResponse('collect-response', 0, 'Network error: ' + err.message);
    }
}

// --- Invalidate Token ---

async function invalidateToken() {
    const headers = authHeaders();
    if (!headers) return;
    const token = val('invalidate-token');
    if (!token) { alert('Enter a token'); return; }
    try {
        const r = await apiCall('POST', `/tokens/${encodeURIComponent(token)}/invalidate`, headers);
        displayResponse('invalidate-response', r.status, r.body);
    } catch (err) {
        displayResponse('invalidate-response', 0, 'Network error: ' + err.message);
    }
}

// ─── 5. Init ───────────────────────────────────────────────────────

document.addEventListener('DOMContentLoaded', () => {
    // Bind tab clicks
    document.querySelectorAll('.tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            const target = tab.dataset.tab;
            if (target) showTab(target, tab);
        });
    });

    // Bind collapsible headers
    document.querySelectorAll('.collapsible-header').forEach(header => {
        header.addEventListener('click', () => toggleCollapsible(header));
    });
});
