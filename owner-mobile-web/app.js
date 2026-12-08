const STORAGE_TOKEN = 'pm_owner_jwt';
const STORAGE_USER = 'pm_owner_user';
const STORAGE_API = 'pm_api_base_url';

const el = (id) => document.getElementById(id);

const ICONS = {
    arrowRight: `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align: -2px; margin: 0 4px;" aria-hidden="true"><path d="M5 12h14"/><path d="m12 5 7 7-7 7"/></svg>`,
    checkCircle: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="10"/><path d="m9 12 2 2 4-4"/></svg>`,
    clock: `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align: -2px; margin-right: 4px;" aria-hidden="true"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>`,
    user: `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align: -2px; margin-right: 4px;" aria-hidden="true"><path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>`,
    wrench: `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align: -2px; margin-right: 4px;" aria-hidden="true"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg>`,
    packageBox: `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" style="vertical-align: -2px; margin-right: 4px;" aria-hidden="true"><path d="m7.5 4.27 9 5.15"/><path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/><path d="m3.3 7 8.7 5 8.7-5"/><path d="M12 22V12"/></svg>`
};

const formatRp = (val) => {
    const num = Number(val || 0);
    return 'Rp ' + Math.round(num).toLocaleString('id-ID');
};

function computeInitials(fullName) {
    const clean = String(fullName || 'Ananda Dewa Pratama').trim();
    const parts = clean.split(/\s+/).map((w) => w.replace(/[^A-Za-z]/g, '')).filter(Boolean);
    if (parts.length === 0) return 'AD';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[1][0]).toUpperCase();
}

function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function defaultApiUrl() {
    const saved = localStorage.getItem(STORAGE_API);
    if (saved) return saved;
    const host = window.location.hostname || 'localhost';
    return `http://${host}:8080`;
}

function getApiUrl() {
    return (el('apiBaseUrl').value || defaultApiUrl()).replace(/\/+$/, '');
}

async function apiFetch(path, options = {}) {
    const token = localStorage.getItem(STORAGE_TOKEN);
    const headers = {
        'Accept': 'application/json',
        'Content-Type': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        ...(options.headers || {})
    };
    const res = await fetch(`${getApiUrl()}${path}`, { ...options, headers });
    const body = await res.json();
    if (!res.ok || !body.success) {
        throw new Error(body.message || `HTTP ${res.status}`);
    }
    return body.data;
}

function showError(msg) {
    const errEl = el('loginError');
    errEl.textContent = msg;
    errEl.classList.remove('hidden');
}

function clearError() {
    el('loginError').classList.add('hidden');
}

function localIsoDate(d = new Date()) {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
}

function initDates() {
    const now = new Date();
    const first = new Date(now.getFullYear(), now.getMonth(), 1);
    el('fromDate').value = localIsoDate(first);
    el('toDate').value = localIsoDate(now);
}

function showApp(user) {
    el('loginScreen').classList.add('hidden');
    el('appScreen').classList.remove('hidden');
    const ownerName = user.fullName || 'Ananda Dewa Pratama';
    el('ownerGreeting').textContent = ownerName;
    el('ownerAvatar').textContent = computeInitials(ownerName);
    refreshAllData();
}

function showLogin() {
    localStorage.removeItem(STORAGE_TOKEN);
    localStorage.removeItem(STORAGE_USER);
    el('appScreen').classList.add('hidden');
    el('loginScreen').classList.remove('hidden');
}

async function handleLogin() {
    clearError();
    const username = el('username').value.trim();
    const password = el('password').value;
    const apiBase = getApiUrl();
    if (!username || !password) {
        showError('Username dan password wajib diisi.');
        return;
    }

    localStorage.setItem(STORAGE_API, apiBase);
    el('btnLogin').disabled = true;
    const btnText = el('btnLogin').querySelector('span');
    if (btnText) btnText.textContent = 'Memverifikasi...';

    try {
        const data = await apiFetch('/api/v1/auth/login', {
            method: 'POST',
            body: JSON.stringify({ username, password })
        });

        if (data.user.role !== 'ADMIN') {
            throw new Error(`Akses ditolak: Aplikasi mobile ini khusus Owner (ADMIN). Akun Anda berperan ${data.user.role}.`);
        }

        localStorage.setItem(STORAGE_TOKEN, data.token);
        localStorage.setItem(STORAGE_USER, JSON.stringify(data.user));
        showApp(data.user);
    } catch (err) {
        showError(err.message);
    } finally {
        el('btnLogin').disabled = false;
        if (btnText) btnText.textContent = 'Masuk Dashboard Owner';
    }
}

async function refreshAllData() {
    try {
        const fromDate = el('fromDate').value;
        const toDate = el('toDate').value;
        const today = localIsoDate();

        const [summary, finance, hppHistory, todayTx] = await Promise.all([
            apiFetch('/api/v1/dashboard/summary'),
            apiFetch(`/api/v1/finance/report?fromDate=${fromDate}&toDate=${toDate}`),
            apiFetch('/api/v1/hpp-history?unacknowledgedOnly=false'),
            apiFetch(`/api/v1/pos/transactions?fromDate=${today}&toDate=${today}&limit=25`)
        ]);

        renderDashboard(summary, finance, hppHistory, todayTx);
        const nowStr = new Date().toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
        el('lastUpdated').textContent = `Diperbarui pukul ${nowStr}`;
    } catch (err) {
        el('lastUpdated').textContent = `Gagal memuat: ${err.message}`;
        if (err.message.toLowerCase().includes('sesi') || err.message.includes('401')) {
            showLogin();
        }
    }
}

async function acknowledgeHpp(historyId) {
    try {
        await apiFetch(`/api/v1/hpp-history/${historyId}/acknowledge`, { method: 'PATCH' });
        await refreshAllData();
    } catch (err) {
        alert('Gagal verifikasi HPP: ' + err.message);
    }
}

window.acknowledgeHpp = acknowledgeHpp;

function txStatusBadgeClass(status) {
    switch ((status || '').toUpperCase()) {
        case 'LUNAS': return 'badge-ocean';
        case 'BELUM_LUNAS': return 'badge-navy';
        default: return 'badge-cyan';
    }
}

function renderHppCardHtml(h) {
    const diff = Number(h.selisihHpp || 0);
    const sign = diff > 0 ? '+' : '';
    const pct = Number(h.selisihPersen || 0).toFixed(1);
    const statusBadge = h.acknowledgedByOwner
        ? '<span class="badge-ocean">SUDAH DICEK</span>'
        : '<span class="badge-navy">PERLU CEK</span>';
    const ackBtn = h.acknowledgedByOwner
        ? ''
        : `<button class="btn-ack btn-with-icon" type="button" onclick="acknowledgeHpp(${h.historyId})">${ICONS.checkCircle}<span>Tandai Sudah Dicek</span></button>`;

    return `
        <div class="list-item">
            <div class="list-item-top">
                <span class="list-item-title">${escapeHtml(h.partCode)} - ${escapeHtml(h.partName)}</span>
                ${statusBadge}
            </div>
            <div class="list-item-meta">
                HPP: ${formatRp(h.oldHpp)} ${ICONS.arrowRight} <strong>${formatRp(h.newHpp)}</strong>
                (${sign}${formatRp(h.selisihHpp)} / ${sign}${pct}%)
            </div>
            <div class="list-item-meta">${ICONS.user}${escapeHtml(h.changedBy || '-')} | Supplier: ${escapeHtml(h.supplierNote || '-')}</div>
            ${ackBtn}
        </div>
    `;
}

function renderDashboard(summary, finance, hppHistory, todayTx) {
    const txs = todayTx || [];

    el('kpiOmzetToday').textContent = formatRp(summary.omzetHariIni);
    el('kpiTxPeriod').textContent = `${summary.notaHariIniCount ?? txs.length} nota kasir & servis hari ini`;
    el('kpiLabaBersih').textContent = formatRp(finance.labaKotorBersih);
    el('kpiLabaToday').textContent = `Hari ini: ${formatRp(summary.labaKotorHariIni)}`;
    el('kpiPiutang').textContent = formatRp(finance.piutangTempoAktif);
    el('kpiMekanik').textContent = `${summary.mekanikHadirCount} / ${summary.totalMekanikAktif}`;
    el('kpiStokAlertCount').textContent = `${summary.stokMenipisCount} sparepart stok menipis`;

    el('finOmzet').textContent = formatRp(finance.totalOmzet);
    el('finHpp').textContent = formatRp(finance.totalHppSparepart);
    el('finKomisi').textContent = formatRp(finance.totalKomisiMekanik);
    el('finNet').textContent = formatRp(finance.labaKotorBersih);

    // Alert Perubahan HPP Terbaru (/api/v1/hpp-history)
    const allHpp = hppHistory || [];
    const unackAlerts = allHpp.filter((h) => !h.acknowledgedByOwner);
    const banner = el('hppSummaryBanner');
    if (unackAlerts.length > 0) {
        banner.classList.remove('hidden');
        el('hppAlertCountBadge').textContent = `${unackAlerts.length} Baru`;
        el('hppAlertPreviewList').innerHTML = unackAlerts.map(renderHppCardHtml).join('');
    } else {
        banner.classList.add('hidden');
    }

    el('hppTabBadge').textContent = `${allHpp.length} Item`;
    el('hppFullList').innerHTML = allHpp.length === 0
        ? '<p class="muted">Belum ada perubahan harga beli (HPP) sparepart.</p>'
        : allHpp.map(renderHppCardHtml).join('');

    // Transaksi Kasir & Servis Hari Ini
    el('todayTxBadge').textContent = `${txs.length} Nota`;
    el('todayTxList').innerHTML = txs.length === 0
        ? '<p class="muted">Belum ada transaksi Kasir &amp; Servis hari ini.</p>'
        : txs.map((tx) => {
            const plate = tx.plateNumber || tx.customerName || 'UMUM';
            const timeStr = tx.transactionDate
                ? new Date(tx.transactionDate).toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' })
                : '-';
            const mechInfo = tx.mechanicName ? ` | Mekanik: ${escapeHtml(tx.mechanicName)}` : '';
            return `
                <div class="list-item">
                    <div class="list-item-top">
                        <span class="list-item-title">${escapeHtml(tx.invoiceNumber)} - ${escapeHtml(plate)}</span>
                        <span class="${txStatusBadgeClass(tx.paymentStatus)}">${escapeHtml(tx.paymentMethod)} / ${escapeHtml(tx.paymentStatus)}</span>
                    </div>
                    <div class="list-item-top">
                        <span class="list-item-meta">${ICONS.clock}${timeStr} | Kasir: ${escapeHtml(tx.cashierName)}${mechInfo}</span>
                        <strong>${formatRp(tx.grandTotal)}</strong>
                    </div>
                </div>
            `;
        }).join('');

    // Komisi Mekanik
    const comms = finance.mechanicCommissions || [];
    el('mechanicCommissionList').innerHTML = comms.length === 0
        ? '<p class="muted">Belum ada data komisi mekanik pada periode ini.</p>'
        : comms.map((m) => `
            <div class="list-item">
                <div class="list-item-top">
                    <span class="list-item-title">${escapeHtml(m.mechanicCode)} - ${escapeHtml(m.mechanicName)}</span>
                    <span class="badge-ocean">${formatRp(m.totalCommissionAmount)}</span>
                </div>
                <div class="list-item-meta">${ICONS.wrench}${m.totalSpkCount} Transaksi Jasa | Total Jasa: ${formatRp(m.totalLaborRevenue)}</div>
            </div>
        `).join('');

    // Peringatan Stok Kritis
    const lowStock = summary.lowStockAlerts || [];
    el('lowStockBadge').textContent = `${lowStock.length} Item`;
    el('lowStockList').innerHTML = lowStock.length === 0
        ? '<p class="muted">Semua stok sparepart dalam kondisi aman.</p>'
        : lowStock.map((p) => `
            <div class="list-item">
                <div class="list-item-top">
                    <span class="list-item-title">${escapeHtml(p.partName)}</span>
                    <span class="badge-navy">Sisa ${p.stockQty} / Min ${p.minStockQty}</span>
                </div>
                <div class="list-item-meta">${ICONS.packageBox}SKU: ${escapeHtml(p.sku)} | Merek: ${escapeHtml(p.brand)} | Rak: ${escapeHtml(p.rackLocation)}</div>
            </div>
        `).join('');
}

function initTabs() {
    document.querySelectorAll('.bnav-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.bnav-btn').forEach((b) => b.classList.remove('active'));
            document.querySelectorAll('.tab-panel').forEach((p) => p.classList.add('hidden'));
            btn.classList.add('active');
            el(btn.dataset.tab).classList.remove('hidden');
        });
    });
}

document.addEventListener('DOMContentLoaded', () => {
    el('apiBaseUrl').value = defaultApiUrl();
    initDates();
    initTabs();

    el('btnLogin').addEventListener('click', handleLogin);
    el('password').addEventListener('keydown', (e) => { if (e.key === 'Enter') handleLogin(); });
    el('btnRefresh').addEventListener('click', refreshAllData);
    el('btnApplyFilter').addEventListener('click', refreshAllData);
    el('btnLogout').addEventListener('click', showLogin);

    if ('serviceWorker' in navigator) {
        navigator.serviceWorker.register('./sw.js').catch(() => {});
    }

    const token = localStorage.getItem(STORAGE_TOKEN);
    const savedUser = localStorage.getItem(STORAGE_USER);
    if (token && savedUser) {
        try {
            const user = JSON.parse(savedUser);
            if (user.role === 'ADMIN') {
                showApp(user);
            }
        } catch {
            showLogin();
        }
    }
});
