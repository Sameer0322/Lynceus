import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { apiLogin, apiGetTeams, apiGetReleases, apiGetUsers, apiDeleteTeam } from './api.js';

function ok(body) {
  return { ok: true, status: 200, json: () => Promise.resolve(body), text: () => Promise.resolve('') };
}
function err(status, body) {
  return {
    ok: false, status,
    json: () => Promise.resolve(body),
    text: () => Promise.resolve(JSON.stringify(body)),
  };
}

beforeEach(() => {
  vi.stubGlobal('sessionStorage', {
    getItem: vi.fn().mockReturnValue('test-jwt'),
    setItem: vi.fn(),
    removeItem: vi.fn(),
  });
});
afterEach(() => vi.unstubAllGlobals());

describe('apiLogin', () => {
  it('returns token and role on success', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(ok({ token: 'abc123', role: 'ADMIN' })));
    const result = await apiLogin('admin', 'pass');
    expect(result).toEqual({ token: 'abc123', role: 'ADMIN' });
  });

  it('throws specific message on 401', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(err(401, { message: 'bad credentials' })));
    await expect(apiLogin('x', 'y')).rejects.toThrow('Invalid username or password.');
  });

  it('throws server message on 500', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(err(500, { message: 'Server error' })));
    await expect(apiLogin('x', 'y')).rejects.toThrow('Server error');
  });

  it('calls correct endpoint with POST', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok({ token: 't', role: 'ADMIN' }));
    vi.stubGlobal('fetch', fetchMock);
    await apiLogin('alice', 'secret');
    expect(fetchMock).toHaveBeenCalledOnce();
    const [url, opts] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/auth/login');
    expect(opts.method).toBe('POST');
    expect(JSON.parse(opts.body)).toEqual({ username: 'alice', password: 'secret' });
  });
});

describe('apiGetTeams', () => {
  it('normalizes uppercase H2 column names to lowercase', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok([{ ID: 1, NAME: 'Backend', repos: ['a/b'] }])
    ));
    const teams = await apiGetTeams();
    expect(teams[0]).toMatchObject({ id: 1, name: 'Backend', repos: ['a/b'] });
  });

  it('handles lowercase column names from non-H2 source', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok([{ id: 2, name: 'Frontend', repos: [] }])
    ));
    const teams = await apiGetTeams();
    expect(teams[0]).toMatchObject({ id: 2, name: 'Frontend', repos: [] });
  });

  it('unwraps data.value wrapper', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok({ value: [{ ID: 3, NAME: 'DevOps' }] })
    ));
    const teams = await apiGetTeams();
    expect(teams[0]).toMatchObject({ id: 3, name: 'DevOps' });
  });

  it('defaults repos to empty array when missing', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok([{ ID: 4, NAME: 'QA' }])
    ));
    const teams = await apiGetTeams();
    expect(teams[0].repos).toEqual([]);
  });

  it('throws on non-ok response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(err(500, {})));
    await expect(apiGetTeams()).rejects.toThrow('500');
  });
});

describe('apiGetReleases', () => {
  it('returns array directly', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(ok([{ id: 1, name: 'v1' }])));
    const releases = await apiGetReleases();
    expect(releases).toEqual([{ id: 1, name: 'v1', note: '', pipelineCount: 0 }]);
  });

  it('unwraps data.value wrapper', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(ok({ value: [{ id: 2, name: 'v2' }] })));
    const releases = await apiGetReleases();
    expect(releases).toEqual([{ id: 2, name: 'v2', note: '', pipelineCount: 0 }]);
  });
});

describe('apiGetUsers', () => {
  it('lowercases the role field', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok([{ username: 'alice', role: 'ADMIN' }])
    ));
    const users = await apiGetUsers();
    expect(users[0].role).toBe('admin');
  });
});

describe('apiDeleteTeam', () => {
  it('calls DELETE on the correct endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok(null));
    vi.stubGlobal('fetch', fetchMock);
    await apiDeleteTeam(42);
    const [url, opts] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/teams/42');
    expect(opts.method).toBe('DELETE');
  });

  it('throws on failure', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(err(404, { message: 'Not found' })));
    await expect(apiDeleteTeam(99)).rejects.toThrow('Not found');
  });
});
