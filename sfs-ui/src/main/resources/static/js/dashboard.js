'use strict';

const credential = () => document.getElementById('credential').value;

function output(id) {
    return document.getElementById(id);
}

function show(id, html, kind) {
    const box = output(id);
    box.innerHTML = html;
    box.classList.add('visible');
    if (kind === 'err') {
        box.classList.add('err');
    }
}

function esc(value) {
    const div = document.createElement('div');
    div.textContent = value == null ? '' : String(value);
    return div.innerHTML;
}

async function api(method, path, body, raw) {
    const headers = {'X-SFS-Credential': credential()};
    if (body !== undefined && body !== null && !raw) {
        headers['Content-Type'] = 'application/json';
    }
    const response = await fetch(path, {
        method,
        headers,
        body: body === undefined || body === null ? undefined
            : (raw ? body : JSON.stringify(body)),
    });
    const text = await response.text();
    let parsed = null;
    try {
        parsed = text ? JSON.parse(text) : null;
    } catch (ignored) {
        parsed = {raw: text};
    }
    return {status: response.status, body: parsed, text};
}

function badge(status) {
    const good = ['ANALYZED', 'MEMORY_COMMITTED', 'COMPLETED', 'MEMORIZED', 'AVAILABLE'];
    const warn = ['ANALYZING', 'REGISTERED', 'MEMORIZABLE', 'QUEUED', 'RUNNING'];
    const bad = ['SOFT_DELETED', 'REJECTED', 'FAILED', 'REFUSED', 'ORIGINAL_UNAVAILABLE'];
    const cls = good.includes(status) ? 'good' : (bad.includes(status) ? 'bad'
        : (warn.includes(status) ? 'warn' : ''));
    return `<span class="badge ${cls}">${esc(status)}</span>`;
}

async function loadVersion() {
    try {
        const {body} = await api('GET', '/api/v1/version');
        document.getElementById('version-pill').textContent = body.milestone || 'V2.0';
        document.getElementById('footer-version').textContent =
            `${body.milestone || 'SFS'} · schema ${body.dnaSchemaVersion || '?'}`;
    } catch (ignored) {
        document.getElementById('version-pill').textContent = 'V2.0';
    }
}

async function doImport() {
    const content = output('import-content').value;
    const name = output('import-name').value.trim() || 'imported.txt';
    if (!content.trim()) {
        show('import-output', '<span class="err">nothing to import: paste text or load a file first</span>', 'err');
        return;
    }
    show('import-output', '<span class="dim">importing… the pipeline will register, analyze, memorize, reconstruct and evaluate automatically</span>');
    const isSemanticFile = content.trim().startsWith('{') && content.includes('sfs-semantic-file/');
    const {status, body} = await api('POST', '/api/v1/files',
        isSemanticFile ? JSON.parse(content)
            : {fileName: name, content, contentType: 'text/plain'});
    if (status !== 201) {
        show('import-output', `<span class="err">import refused (${status}): ${esc(body.message || JSON.stringify(body))}</span>`, 'err');
        return;
    }
    const objectId = body.objectId;
    show('import-output',
        `<span class="ok">imported as ${esc(objectId)}</span>\n<span class="dim">auto pipeline running: analyze → memorize → reconstruct → evaluate</span>`);
    output('object-id').value = objectId;
    await pollStatus(objectId, 'import-output');
}

async function pollStatus(objectId, boxId) {
    for (let i = 0; i < 300; i++) {
        const {body} = await api('GET', '/api/v1/files/' + encodeURIComponent(objectId));
        if (body && body.status) {
            show(boxId,
                `<span class="ok">${esc(objectId)}</span> ${badge(body.status)}`
                + `\n<span class="dim">raw removed: ${body.rawDataRemoved} · allows purge: ${body.allowsPurge}</span>`);
            if (['MEMORY_COMMITTED', 'ANALYZED', 'FAILED', 'SOFT_DELETED'].includes(body.status)) {
                return;
            }
        }
        await new Promise(resolve => setTimeout(resolve, 300));
    }
}

async function doSearch() {
    const text = output('search-text').value.trim();
    if (!text) {
        show('search-output', '<span class="err">type a query or an object id</span>', 'err');
        return;
    }
    show('search-output', '<span class="dim">searching…</span>');
    const {status, body} = await api('POST', '/api/v1/search', {text, maxResults: 10});
    if (status !== 200) {
        show('search-output', `<span class="err">search failed (${status}): ${esc(body.message || '')}</span>`, 'err');
        return;
    }
    if (!body.results || body.results.length === 0) {
        show('search-output', `<span class="dim">no results · mode ${esc(body.retrievalMode)}</span>`);
        return;
    }
    const rows = body.results.map(r =>
        `<tr><td>${esc(r.objectId)}</td><td>${esc(r.fileName)}</td><td>${badge(r.status)}</td>`
        + `<td>${Number(r.relevance).toFixed(3)}</td>`
        + `<td><button data-reconstruct="${esc(r.objectId)}">reconstruct</button></td></tr>`);
    show('search-output',
        `<span class="dim">mode ${esc(body.retrievalMode)} · ${body.totalResults} result(s) · ${body.elapsedMillis} ms</span>\n`
        + `<table><thead><tr><th>object</th><th>file</th><th>status</th><th>relevance</th><th></th></tr></thead>`
        + `<tbody>${rows.join('')}</tbody></table>`);
    output('search-output').querySelectorAll('button[data-reconstruct]').forEach(button => {
        button.addEventListener('click', () => {
            output('reconstruct-id').value = button.dataset.reconstruct;
            doReconstruct();
        });
    });
}

async function pollJob(jobId, boxId) {
    for (let i = 0; i < 300; i++) {
        const {status, body} = await api('GET', '/api/v1/reconstructions/'
            + encodeURIComponent(jobId));
        if (status !== 200) {
            show(boxId, `<span class="err">job ${esc(jobId)}: ${esc(body.message || status)}</span>`, 'err');
            return;
        }
        if (['COMPLETED', 'REJECTED', 'FAILED'].includes(body.status)) {
            await renderJob(jobId, body, boxId);
            return;
        }
        show(boxId, `<span class="dim">job ${esc(jobId)} ${esc(body.status)}…</span>`);
        await new Promise(resolve => setTimeout(resolve, 300));
    }
}

async function renderJob(jobId, job, boxId) {
    let lines = `<span class="ok">job ${esc(jobId)}</span> ${badge(job.status)}`;
    lines += `\n<span class="dim">object ${esc(job.objectId)} · model ${esc((job.provenance && job.provenance.modelVersion) || 'n/a')}</span>`;
    if (job.findings && job.findings.length) {
        for (const finding of job.findings) {
            lines += `\n${badge(finding.severity)} ${esc(finding.detail || finding.constraint || '')}`;
        }
    }
    if (job.hasArtifact) {
        lines += `\n<a href="/api/v1/reconstructions/${encodeURIComponent(jobId)}/artifact" download>download artifact</a>`;
    }
    show(boxId, lines);
    if (job.status === 'COMPLETED') {
        output('evaluate-job').value = jobId;
        await doEvaluate();
    }
}

async function doReconstruct() {
    const objectId = output('reconstruct-id').value.trim();
    if (!objectId) {
        show('reconstruct-output', '<span class="err">enter an object id</span>', 'err');
        return;
    }
    show('reconstruct-output', '<span class="dim">requesting reconstruction…</span>');
    const {status, body} = await api('POST', '/api/v1/reconstructions', {objectId});
    if (status !== 201) {
        show('reconstruct-output', `<span class="err">refused (${status}): ${esc(body.message || '')}</span>`, 'err');
        return;
    }
    output('job-id').value = body.jobId;
    await pollJob(body.jobId, 'reconstruct-output');
}

async function doInspectJob() {
    const jobId = output('job-id').value.trim();
    if (!jobId) {
        show('reconstruct-output', '<span class="err">enter a job id</span>', 'err');
        return;
    }
    const {status, body} = await api('GET', '/api/v1/reconstructions/'
        + encodeURIComponent(jobId));
    if (status !== 200) {
        show('reconstruct-output', `<span class="err">${esc(body.message || status)}</span>`, 'err');
        return;
    }
    await renderJob(jobId, body, 'reconstruct-output');
}

function gauge(name, score, critical) {
    const percent = Math.round(score * 100);
    const kind = critical && percent < 100 ? 'bad' : (percent < 60 ? 'warn' : '');
    return `<div class="gauge"><div class="label"><span>${esc(name)}</span>`
        + `<span class="value">${percent}%</span></div>`
        + `<div class="track"><div class="fill ${kind}" style="width:${percent}%"></div></div></div>`;
}

async function doEvaluate() {
    const jobId = (output('evaluate-job').value.trim()
        || output('job-id').value.trim());
    if (!jobId) {
        show('evaluate-output', '<span class="err">enter a job id</span>', 'err');
        return;
    }
    show('evaluate-output', '<span class="dim">measuring…</span>');
    const {status, body} = await api('GET', '/api/v1/evaluations/'
        + encodeURIComponent(jobId));
    if (status !== 200) {
        show('evaluate-output', `<span class="err">${esc(body.message || status)}</span>`, 'err');
        output('evaluation-widgets').innerHTML = '';
        return;
    }
    if (body.availability !== 'AVAILABLE') {
        show('evaluate-output',
            `<span class="dim">${esc(body.availabilityLabel || body.availability)}</span>\n`
            + `<span class="dim">${esc(body.reason || '')}</span>\n`
            + `<span class="dim">no score is estimated; nothing is assumed.</span>`);
        output('evaluation-widgets').innerHTML = '';
        return;
    }
    const widgets = (body.dimensions || []).map(dimension =>
        gauge(dimension.label || dimension.dimension, dimension.score,
            dimension.correctnessCritical)).join('');
    output('evaluation-widgets').innerHTML = widgets
        + gauge(`critical facts ${body.criticalFactsPreserved}/${body.criticalFactsTotal}`,
            body.criticalFactsTotal === 0 ? 1 : body.criticalFactsPreserved
            / body.criticalFactsTotal, true);
    const findings = (body.findings || []).map(finding =>
        `<div class="finding ${finding.preserved === false ? 'bad' : 'good'}">`
        + `<div class="dimension">${esc(finding.dimension)}</div>${esc(finding.detail)}</div>`)
        .join('');
    show('evaluate-output',
        `<span class="ok">measured fidelity for ${esc(jobId)}</span>`
        + `${findings || '<span class="dim">no findings</span>'}`);
}

function requireConfirmation(inputId, objectId) {
    const confirmation = output(inputId).value.trim();
    if (confirmation !== objectId) {
        show('object-output',
            '<span class="err">type the object id into the confirmation field first — exactly</span>', 'err');
        return false;
    }
    return true;
}

async function loadObject() {
    const objectId = output('object-id').value.trim();
    if (!objectId) {
        show('object-output', '<span class="err">enter an object id</span>', 'err');
        return;
    }
    const {status, body} = await api('GET', '/api/v1/files/' + encodeURIComponent(objectId));
    if (status !== 200) {
        show('object-output', `<span class="err">${esc(body.message || status)}</span>`, 'err');
        return;
    }
    show('object-output',
        `${esc(body.objectId)} ${badge(body.status)}\n`
        + `<span class="dim">file ${esc(body.fileName)} · size ${body.sizeBytes} B`
        + ` · raw removed: ${body.rawDataRemoved}</span>`);
}

async function objectAction(name, method, path, needsConfirmation) {
    const objectId = output('object-id').value.trim();
    if (!objectId) {
        show('object-output', '<span class="err">enter an object id</span>', 'err');
        return;
    }
    if (needsConfirmation && !requireConfirmation('confirm-id', objectId)) {
        return;
    }
    let body;
    if (needsConfirmation) {
        body = {confirmObjectId: objectId};
    }
    const {status, body: response} = await api(method, path, body);
    if (status >= 300) {
        show('object-output', `<span class="err">${esc(response.message || status)}</span>`, 'err');
        return;
    }
    show('object-output', `<span class="ok">${esc(name)}: ${esc(response.message || 'done')}</span>`);
    await loadObject();
}

async function downloadSemanticFile() {
    const objectId = output('object-id').value.trim();
    if (!objectId) {
        show('object-output', '<span class="err">enter an object id</span>', 'err');
        return;
    }
    const {status, text} = await api('GET',
        '/api/v1/objects/' + encodeURIComponent(objectId) + '/semantic-file');
    if (status !== 200) {
        let message = status;
        try {
            message = JSON.parse(text).message || message;
        } catch (ignored) {
        }
        show('object-output', `<span class="err">download failed: ${esc(message)}</span>`, 'err');
        return;
    }
    const blob = new Blob([text], {type: 'application/json'});
    const link = document.createElement('a');
    link.href = URL.createObjectURL(blob);
    link.download = objectId + '.sfs';
    link.click();
    URL.revokeObjectURL(link.href);
    show('object-output', `<span class="ok">semantic file downloaded (${text.length} bytes)</span>`);
}

function wire() {
    document.getElementById('btn-import').addEventListener('click', doImport);
    document.getElementById('btn-import-file').addEventListener('click', () => {
        document.getElementById('import-file').click();
    });
    document.getElementById('import-file').addEventListener('change', event => {
        const file = event.target.files[0];
        if (!file) {
            return;
        }
        const reader = new FileReader();
        reader.onload = () => {
            output('import-content').value = reader.result;
            output('import-name').value = file.name.replace(/\.sfs$/, '') + (file.name.endsWith('.sfs') ? '' : '');
        };
        reader.readAsText(file);
    });
    document.getElementById('btn-search').addEventListener('click', doSearch);
    document.getElementById('btn-reconstruct').addEventListener('click', doReconstruct);
    document.getElementById('btn-job').addEventListener('click', doInspectJob);
    document.getElementById('btn-evaluate').addEventListener('click', doEvaluate);
    document.getElementById('btn-object').addEventListener('click', loadObject);
    document.getElementById('btn-memorize').addEventListener('click', () =>
        objectAction('memorize', 'POST', '/api/v1/files/'
            + encodeURIComponent(output('object-id').value.trim()) + '/memorize', false));
    document.getElementById('btn-delete').addEventListener('click', () =>
        objectAction('delete', 'DELETE', '/api/v1/files/'
            + encodeURIComponent(output('object-id').value.trim()), true));
    document.getElementById('btn-restore').addEventListener('click', () =>
        objectAction('restore', 'POST', '/api/v1/files/'
            + encodeURIComponent(output('object-id').value.trim()) + '/undo-delete', false));
    document.getElementById('btn-purge').addEventListener('click', () =>
        objectAction('purge', 'POST', '/api/v1/files/'
            + encodeURIComponent(output('object-id').value.trim()) + '/purge', true));
    document.getElementById('btn-semantic-file').addEventListener('click', downloadSemanticFile);
    document.getElementById('search-text').addEventListener('keydown', event => {
        if (event.key === 'Enter') {
            doSearch();
        }
    });
}

wire();
loadVersion();
