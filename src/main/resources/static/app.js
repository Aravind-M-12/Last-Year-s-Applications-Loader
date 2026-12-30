const uploadForm = document.getElementById('uploadForm');
const csvFileInput = document.getElementById('csvFileInput');
const loadSampleBtn = document.getElementById('loadSampleBtn');
const refreshAppsBtn = document.getElementById('refreshAppsBtn');
const jobAlert = document.getElementById('jobAlert');

const jobStateBadge = document.getElementById('jobStateBadge');
const jobIdText = document.getElementById('jobIdText');
const jobFileText = document.getElementById('jobFileText');
const statTotal = document.getElementById('statTotal');
const statLoaded = document.getElementById('statLoaded');
const statSkipped = document.getElementById('statSkipped');
const statFailed = document.getElementById('statFailed');
const dbRecordCount = document.getElementById('dbRecordCount');
const rowReportBody = document.getElementById('rowReportBody');
const applicationsBody = document.getElementById('applicationsBody');

let currentReport = null;
let currentFilter = 'ALL';
let pollTimer = null;

function showAlert(message, type) {
    jobAlert.textContent = message;
    jobAlert.className = `alert alert-${type} mt-3`;
}

function escapeHtml(text) {
    if (text === null || text === undefined) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function badgeForJobState(state) {
    switch (state) {
        case 'COMPLETED': return 'text-bg-success';
        case 'RUNNING': return 'text-bg-info';
        case 'QUEUED': return 'text-bg-secondary';
        case 'FAILED': return 'text-bg-danger';
        default: return 'text-bg-secondary';
    }
}

function badgeForRowResult(result) {
    switch (result) {
        case 'LOADED': return 'text-bg-success';
        case 'SKIPPED': return 'text-bg-warning';
        case 'FAILED': return 'text-bg-danger';
        default: return 'text-bg-secondary';
    }
}

function renderReport(report) {
    currentReport = report;
    jobIdText.textContent = report.jobId || '-';
    jobFileText.textContent = report.fileName || '-';
    jobStateBadge.textContent = report.state;
    jobStateBadge.className = `badge ${badgeForJobState(report.state)}`;

    statTotal.textContent = report.totalRows ?? 0;
    statLoaded.textContent = report.loadedCount ?? 0;
    statSkipped.textContent = report.skippedCount ?? 0;
    statFailed.textContent = report.failedCount ?? 0;

    if (report.databaseRecordCount !== undefined && report.databaseRecordCount !== null) {
        dbRecordCount.textContent = report.databaseRecordCount;
    }

    if (report.state === 'FAILED' && report.errorMessage) {
        showAlert(report.errorMessage, 'danger');
    }

    const rows = (report.rows || []).filter(r => currentFilter === 'ALL' || r.result === currentFilter);
    if (rows.length === 0) {
        rowReportBody.innerHTML = '<tr><td colspan="5" class="text-center text-muted py-4">No matching rows.</td></tr>';
        return;
    }

    rowReportBody.innerHTML = rows.map(r => `
        <tr>
            <td>${r.rowNumber}</td>
            <td><code>${escapeHtml(r.externalApplicationId || '-')}</code></td>
            <td>${escapeHtml(r.applicantName || '-')}</td>
            <td><span class="badge ${badgeForRowResult(r.result)}">${escapeHtml(r.result)}</span></td>
            <td>${escapeHtml(r.reason)}</td>
        </tr>
    `).join('');
}

async function pollJob(jobId) {
    if (pollTimer) {
        clearInterval(pollTimer);
    }

    const check = async () => {
        const res = await fetch(`/api/jobs/${encodeURIComponent(jobId)}`);
        if (!res.ok) return;
        const report = await res.json();
        renderReport(report);

        if (report.state === 'COMPLETED' || report.state === 'FAILED') {
            clearInterval(pollTimer);
            pollTimer = null;
            await loadApplications();
            if (report.state === 'COMPLETED') {
                showAlert(`Job completed: ${report.loadedCount} loaded, ${report.skippedCount} skipped, ${report.failedCount} failed.`, 'success');
            }
        }
    };

    await check();
    pollTimer = setInterval(check, 400);
}

async function loadApplications() {
    const res = await fetch('/api/applications');
    if (!res.ok) return;
    const data = await res.json();
    dbRecordCount.textContent = data.count ?? 0;

    const apps = data.applications || [];
    if (apps.length === 0) {
        applicationsBody.innerHTML = '<tr><td colspan="8" class="text-center text-muted py-4">No applications loaded yet.</td></tr>';
        return;
    }

    applicationsBody.innerHTML = apps.map(a => `
        <tr>
            <td>${a.id}</td>
            <td><code>${escapeHtml(a.externalApplicationId)}</code></td>
            <td>${escapeHtml(a.applicantName)}</td>
            <td>${escapeHtml(a.applicantEmail)}</td>
            <td>${escapeHtml(a.programName)}</td>
            <td>${a.gpa !== null && a.gpa !== undefined ? a.gpa : '-'}</td>
            <td>${escapeHtml(a.submittedDate)}</td>
            <td><span class="badge text-bg-light border">${escapeHtml(a.status)}</span></td>
        </tr>
    `).join('');
}

uploadForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const file = csvFileInput.files[0];
    if (!file) {
        showAlert('Please select a CSV file.', 'warning');
        return;
    }

    const formData = new FormData();
    formData.append('file', file);

    showAlert('Starting background load job...', 'info');
    const res = await fetch('/api/jobs/load', { method: 'POST', body: formData });
    const data = await res.json();
    if (!res.ok) {
        showAlert(data.error || 'Failed to start job.', 'danger');
        return;
    }
    await pollJob(data.jobId);
});

loadSampleBtn.addEventListener('click', async () => {
    showAlert('Starting background load job for default file...', 'info');
    const res = await fetch('/api/jobs/load-default', { method: 'POST' });
    const data = await res.json();
    if (!res.ok) {
        showAlert(data.error || 'Failed to start default job.', 'danger');
        return;
    }
    await pollJob(data.jobId);
});

refreshAppsBtn.addEventListener('click', loadApplications);

document.querySelectorAll('[data-filter]').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('[data-filter]').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        currentFilter = btn.getAttribute('data-filter');
        if (currentReport) {
            renderReport(currentReport);
        }
    });
});

loadApplications();
