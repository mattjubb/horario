function showToast(msg) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.classList.remove('hidden');
  setTimeout(() => el.classList.add('hidden'), 3000);
}

function encodeId(id) {
  const trimmed = id.startsWith('/') ? id.slice(1) : id;
  return encodeURIComponent(trimmed);
}

async function api(path, options = {}) {
  const res = await fetch(path, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({}));
    throw new Error(err.error || res.statusText);
  }
  return res.json();
}

function stateBadge(state) {
  return `<span class="state state-${state}">${state}</span>`;
}

function renderActions(type, id) {
  const enc = encodeId(id);
  return `<div class="actions">
    <button data-url="/api/v1/${type}/${enc}/start">Start</button>
    <button data-url="/api/v1/${type}/${enc}/stop">Stop</button>
    <button data-url="/api/v1/${type}/${enc}/restart">Restart</button>
  </div>`;
}

async function loadServices() {
  const rows = await api('/api/v1/services');
  document.getElementById('services-body').innerHTML = rows.map(r => `
    <tr>
      <td><code>${r.id}</code></td>
      <td>${stateBadge(r.state)}</td>
      <td>${r.observedReplicas}/${r.desiredReplicas}</td>
      <td>${r.updatedAt || '-'}</td>
      <td>${renderActions('services', r.id)}</td>
    </tr>
  `).join('');
}

async function loadJobs() {
  const rows = await api('/api/v1/jobs');
  document.getElementById('jobs-body').innerHTML = rows.map(r => `
    <tr>
      <td><code>${r.id}</code></td>
      <td>${stateBadge(r.state)}</td>
      <td>${r.runId || '-'}</td>
      <td>${r.updatedAt || '-'}</td>
      <td>${renderActions('jobs', r.id)}</td>
    </tr>
  `).join('');
}

async function loadTasks() {
  const rows = await api('/api/v1/tasks');
  document.getElementById('tasks-body').innerHTML = rows.map(r => `
    <tr>
      <td><code>${r.id}</code></td>
      <td>${stateBadge(r.state)}</td>
      <td>${r.updatedAt || '-'}</td>
      <td>${renderActions('tasks', r.id)}</td>
    </tr>
  `).join('');
}

document.querySelectorAll('.tab').forEach(tab => {
  tab.addEventListener('click', () => {
    document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
    document.querySelectorAll('.panel').forEach(p => p.classList.remove('active'));
    tab.classList.add('active');
    document.getElementById(`panel-${tab.dataset.tab}`).classList.add('active');
  });
});

document.body.addEventListener('click', async e => {
  const btn = e.target.closest('button[data-url]');
  if (!btn) return;
  try {
    await api(btn.dataset.url, { method: 'POST' });
    showToast(`Action sent`);
    refreshAll();
  } catch (err) {
    showToast(err.message);
  }
});

document.getElementById('refresh-services').addEventListener('click', loadServices);
document.getElementById('refresh-jobs').addEventListener('click', loadJobs);
document.getElementById('refresh-tasks').addEventListener('click', loadTasks);

document.getElementById('submit-sample-task').addEventListener('click', async () => {
  try {
    const result = await api('/api/v1/tasks', {
      method: 'POST',
      body: JSON.stringify({
        workloadClass: 'com.example.SampleWorkload',
        jar: 'file:/workloads/sample.jar',
        subtasks: [
          { id: 'a', workloadClass: 'com.example.SubA', jar: 'file:/workloads/sample.jar', args: [] },
          { id: 'b', workloadClass: 'com.example.SubB', jar: 'file:/workloads/sample.jar', args: [] }
        ]
      })
    });
    showToast(`Task submitted: ${result.taskId}`);
    loadTasks();
  } catch (err) {
    showToast(err.message);
  }
});

function refreshAll() {
  loadServices();
  loadJobs();
  loadTasks();
}

refreshAll();
setInterval(refreshAll, 5000);
