import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { GithubAPI } from './github.js';

function ok(body) {
  return { ok: true, status: 200, json: () => Promise.resolve(body), text: () => Promise.resolve('') };
}
function notOk(status, text) {
  return { ok: false, status, statusText: text, json: () => Promise.reject(new Error()), text: () => Promise.resolve(text) };
}

beforeEach(() => {
  vi.stubGlobal('window', { location: { origin: 'http://localhost' } });
  vi.stubGlobal('sessionStorage', { getItem: vi.fn().mockReturnValue('test-jwt') });
});
afterEach(() => vi.unstubAllGlobals());

describe('GithubAPI.workflows', () => {
  it('returns workflows array from response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(ok({ workflows: [{ id: 1, name: 'CI' }] })));
    const result = await GithubAPI.workflows('org/repo');
    expect(result).toEqual([{ id: 1, name: 'CI' }]);
  });

  it('returns empty array when workflows field is missing', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(ok({})));
    const result = await GithubAPI.workflows('org/repo');
    expect(result).toEqual([]);
  });

  it('calls correct proxy URL', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok({ workflows: [] }));
    vi.stubGlobal('fetch', fetchMock);
    await GithubAPI.workflows('my-org/my-repo');
    const calledUrl = fetchMock.mock.calls[0][0];
    expect(calledUrl).toContain('/api/github/my-org/my-repo/workflows');
  });

  it('throws on non-ok response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(notOk(403, 'Forbidden')));
    await expect(GithubAPI.workflows('org/repo')).rejects.toThrow('403');
  });

  it('sends Authorization header with JWT', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok({ workflows: [] }));
    vi.stubGlobal('fetch', fetchMock);
    await GithubAPI.workflows('org/repo');
    const opts = fetchMock.mock.calls[0][1];
    expect(opts.headers['Authorization']).toBe('Bearer test-jwt');
  });
});

describe('GithubAPI.pipelineSummary', () => {
  it('calls correct URL and returns response', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok({ total: 5, success: 4 }));
    vi.stubGlobal('fetch', fetchMock);
    const result = await GithubAPI.pipelineSummary('acme/backend');
    expect(result).toEqual({ total: 5, success: 4 });
    expect(fetchMock.mock.calls[0][0]).toContain('/api/github/acme/backend/pipeline-summary');
  });
});

describe('GithubAPI.branches', () => {
  it('extracts branch names from response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      ok([{ name: 'main' }, { name: 'develop' }])
    ));
    const result = await GithubAPI.branches('org/repo');
    expect(result).toEqual(['main', 'develop']);
  });
});

describe('GithubAPI.rateLimitAll', () => {
  it('calls rate-limit-all endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(ok({ remaining: 59 }));
    vi.stubGlobal('fetch', fetchMock);
    const result = await GithubAPI.rateLimitAll();
    expect(result).toEqual({ remaining: 59 });
    expect(fetchMock.mock.calls[0][0]).toContain('/api/github/rate-limit-all');
  });
});
