// Backend API — all calls require JWT (Authorization: Bearer <token>)
// API_BASE: empty string uses Vite's proxy (/api/* → backend). Set VITE_API_BASE for production direct calls.
export const API_BASE = import.meta.env.VITE_API_BASE || '';

function _jwt() {
  return sessionStorage.getItem('pd_jwt') || '';
}

function _headers(json = true) {
  const h = { 'Authorization': `Bearer ${_jwt()}` };
  if (json) h['Content-Type'] = 'application/json';
  return h;
}

// ── Auth ─────────────────────────────────────────────────────────────────────

export async function apiLogin(username, password) {
  const r = await fetch(`${API_BASE}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  });
  if (!r.ok) {
    let msg = 'Login failed.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(r.status === 401 ? 'Invalid username or password.' : msg);
  }
  return r.json();
}

export async function apiRefreshToken() {
  const r = await fetch(`${API_BASE}/api/auth/refresh`, { headers: _headers(false) });
  if (!r.ok) throw new Error('Session expired.');
  return r.json();
}

export async function apiChangePassword(oldPassword, newPassword) {
  const r = await fetch(`${API_BASE}/api/auth/change-password`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify({ currentPassword: oldPassword, newPassword }),
  });
  if (!r.ok) {
    let msg = 'Failed to update password.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

// ── Releases ─────────────────────────────────────────────────────────────────

export async function apiGetReleases() {
  const r = await fetch(`${API_BASE}/api/releases`, { headers: _headers(false) });
  if (!r.ok) throw new Error(`Failed to load releases (${r.status})`);
  const data = await r.json();
  const groups = Array.isArray(data) ? data : (data.value || []);
  // H2 JDBC returns uppercase column names (ID, NAME, NOTE); normalise to lowercase
  return groups.map(g => ({
    id: g.id ?? g.ID,
    name: g.name ?? g.NAME,
    note: g.note ?? g.NOTE ?? '',
    pipelineCount: g.PIPELINE_COUNT ?? g.pipelineCount ?? 0,
  }));
}

export async function apiCreateRelease(name) {
  const r = await fetch(`${API_BASE}/api/releases`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify({ name, createdBy: sessionStorage.getItem('pd_username') || 'Admin' }),
  });
  if (!r.ok) {
    let msg = 'Failed to create release group.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
  return r.json();
}

export async function apiDeleteRelease(id) {
  const r = await fetch(`${API_BASE}/api/releases/${id}`, {
    method: 'DELETE',
    headers: _headers(false),
  });
  if (!r.ok) {
    let msg = 'Failed to delete release group.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiGetReleasePipelines(id) {
  const r = await fetch(`${API_BASE}/api/releases/${id}/pipelines`, { headers: _headers(false) });
  if (!r.ok) throw new Error(`Failed to load pipelines (${r.status})`);
  const data = await r.json();
  const rows = Array.isArray(data) ? data : (data.value || []);
  // H2 JDBC returns uppercase column names; normalise to camelCase
  return rows.map(p => ({
    id:          p.id          ?? p.ID,
    groupId:     p.groupId     ?? p.GROUPID,
    runId:       p.runId       ?? p.RUNID,
    repo:        p.repo        ?? p.REPO,
    branch:      p.branch      ?? p.BRANCH,
    runNumber:   p.runNumber   ?? p.RUNNUMBER,
    message:     p.message     ?? p.MESSAGE,
    note:        p.note        ?? p.NOTE,
    addedBy:     p.addedBy     ?? p.ADDEDBY,
    addedAt:     p.addedAt     ?? p.ADDEDAT,
    displayOrder:p.displayOrder?? p.DISPLAYORDER,
    iNumber:     p.iNumber     ?? p.INUMBER,
  }));
}

export async function apiAddPipeline(releaseId, payload) {
  const r = await fetch(`${API_BASE}/api/releases/${releaseId}/pipelines`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify(payload),
  });
  if (!r.ok) {
    let msg = 'Failed to add pipeline.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
  return r.json();
}

export async function apiRemovePipeline(releaseId, pipelineId) {
  const r = await fetch(`${API_BASE}/api/releases/${releaseId}/pipelines/${pipelineId}`, {
    method: 'DELETE',
    headers: _headers(false),
  });
  if (!r.ok) {
    let msg = 'Failed to remove pipeline.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

// ── Admin: Teams ─────────────────────────────────────────────────────────────

export async function apiGetTeams() {
  const r = await fetch(`${API_BASE}/api/teams`, { headers: _headers(false) });
  if (!r.ok) throw new Error(`Failed to load teams (${r.status})`);
  const data = await r.json();
  const teams = Array.isArray(data) ? data : (data.value || []);
  // H2 JDBC returns uppercase column names (ID, NAME); normalise to lowercase
  return teams.map(t => ({ id: t.id ?? t.ID, name: t.name ?? t.NAME, repos: t.repos || [] }));
}

export async function apiCreateTeam(name, repos) {
  const r = await fetch(`${API_BASE}/api/teams`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify({ name }),
  });
  if (!r.ok) {
    let msg = 'Failed to create team.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
  const team = await r.json();
  for (const repo of (repos || [])) {
    await apiAddRepo(team.id, repo);
  }
  return team;
}

export async function apiUpdateTeam(id, payload) {
  const r = await fetch(`${API_BASE}/api/teams/${id}`, {
    method: 'PUT',
    headers: _headers(),
    body: JSON.stringify({ name: payload.name }),
  });
  if (!r.ok) {
    let msg = 'Failed to update team.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
  if (payload.repos !== undefined) {
    const current = (await apiGetTeams()).find(t => t.id == id)?.repos || [];
    const desired = payload.repos;
    await Promise.all([
      ...desired.filter(r => !current.includes(r)).map(r => apiAddRepo(id, r)),
      ...current.filter(r => !desired.includes(r)).map(r => apiRemoveRepo(id, r)),
    ]);
  }
}

async function apiAddRepo(id, repo) {
  const r = await fetch(`${API_BASE}/api/teams/${id}/repos`, {
    method: 'POST', headers: _headers(), body: JSON.stringify({ repo }),
  });
  if (!r.ok) {
    let msg = 'Failed to add repository.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

async function apiRemoveRepo(id, repo) {
  const r = await fetch(`${API_BASE}/api/teams/${id}/repos`, {
    method: 'DELETE', headers: _headers(), body: JSON.stringify({ repo }),
  });
  if (!r.ok) {
    let msg = 'Failed to remove repository.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiDeleteTeam(id) {
  const r = await fetch(`${API_BASE}/api/teams/${id}`, {
    method: 'DELETE',
    headers: _headers(false),
  });
  if (!r.ok) {
    let msg = 'Failed to delete team.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

// ── Admin: Users ─────────────────────────────────────────────────────────────

export async function apiGetUsers() {
  const r = await fetch(`${API_BASE}/api/auth/users`, { headers: _headers(false) });
  if (!r.ok) throw new Error(`Failed to load users (${r.status})`);
  const data = await r.json();
  // H2 returns uppercase column names (USERNAME, ROLE); normalize to lowercase
  return data.map(u => ({
    username: u.USERNAME ?? u.username,
    role: (u.ROLE ?? u.role)?.toLowerCase(),
  }));
}

export async function apiCreateUser(username, password, role = 'viewer') {
  const r = await fetch(`${API_BASE}/api/auth/register`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify({ username, password, role }),
  });
  if (!r.ok) {
    let msg = 'Failed to create user.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiDeleteUser(username) {
  const r = await fetch(`${API_BASE}/api/auth/users/${encodeURIComponent(username)}`, {
    method: 'DELETE',
    headers: _headers(false),
  });
  if (!r.ok) {
    let msg = 'Failed to delete user.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiResetUserPassword(username, password) {
  const r = await fetch(`${API_BASE}/api/auth/users/${encodeURIComponent(username)}/reset-password`, {
    method: 'POST',
    headers: _headers(),
    body: JSON.stringify({ password }),
  });
  if (!r.ok) {
    let msg = 'Failed to reset password.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiChangeUserRole(username, role) {
  const r = await fetch(`${API_BASE}/api/auth/users/${encodeURIComponent(username)}/role`, {
    method: 'PATCH',
    headers: _headers(),
    body: JSON.stringify({ role }),
  });
  if (!r.ok) {
    let msg = 'Failed to change role.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}

export async function apiReorderPipelines(releaseId, orderedIds) {
  const r = await fetch(`${API_BASE}/api/releases/${releaseId}/pipelines/order`, {
    method: 'PATCH',
    headers: _headers(),
    body: JSON.stringify({ order: orderedIds }),
  });
  if (!r.ok) {
    let msg = 'Failed to save order.';
    try { const d = await r.json(); msg = d.message || d.error || msg; } catch {}
    throw new Error(msg);
  }
}
